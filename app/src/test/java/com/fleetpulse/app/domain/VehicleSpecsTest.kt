package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.FILL_PARTIAL_REFILL
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VehicleSpecsTest {

    private fun reference(
        fuelTankLiters: Double? = null,
        fuelEconomyKmL: Double? = null,
        electricRangeKm: Double? = null,
    ): String {
        val root = JSONObject()
        if (fuelTankLiters != null) {
            root.put("energy_storage", JSONObject().put("fuel_tank_liters", fuelTankLiters))
        }
        val metrics = org.json.JSONArray()
        if (fuelEconomyKmL != null) {
            metrics.put(
                JSONObject()
                    .put("metric_type", "fuel_economy")
                    .put("unit", "km_per_liter")
                    .put("value", fuelEconomyKmL)
                    .put("source_type", "test")
                    .put("source_url", "test"),
            )
        }
        if (electricRangeKm != null) {
            metrics.put(
                JSONObject()
                    .put("metric_type", "electric_range")
                    .put("unit", "km")
                    .put("value", electricRangeKm)
                    .put("source_type", "test")
                    .put("source_url", "test"),
            )
        }
        root.put("efficiency", JSONObject().put("metrics", metrics))
        return root.toString()
    }

    private fun petrol(
        tankLiters: Double? = null,
        referenceJson: String? = null,
    ) = Vehicle(
        id = "P1",
        name = "Petrol",
        type = "Petrol Bike",
        energySource = "Petrol",
        tankCapacityLiters = tankLiters,
        referenceRawJson = referenceJson,
    )

    private fun electric(referenceJson: String? = null) = Vehicle(
        id = "E1",
        name = "EV",
        type = "Electric Bike",
        energySource = "Electricity",
        referenceRawJson = referenceJson,
    )

    @Test
    fun `petrol range comes from tank capacity times rated km per litre`() {
        val range = VehicleSpecs.plausibleRange(
            petrol(referenceJson = reference(fuelTankLiters = 11.0, fuelEconomyKmL = 50.0)),
            SettingsEntity(),
        )
        assertFalse(range.isFallback)
        assertEquals(11.0 * 50.0 * VehicleSpecs.SPEC_RANGE_MARGIN, range.km, 1e-9)
        assertTrue(range.basis.contains("11 L tank × 50 km/L"))
    }

    @Test
    fun `each partial refill widens the allowed gap`() {
        val vehicle = petrol(referenceJson = reference(fuelTankLiters = 11.0, fuelEconomyKmL = 50.0))
        val base = VehicleSpecs.plausibleRange(vehicle, SettingsEntity(), 0).km
        assertEquals(base * 6.0, VehicleSpecs.plausibleRange(vehicle, SettingsEntity(), 5).km, 1e-9)
        assertEquals(base * 11.0, VehicleSpecs.plausibleRange(vehicle, SettingsEntity(), 10).km, 1e-9)
        assertTrue(VehicleSpecs.plausibleRange(vehicle, SettingsEntity(), 10).basis.contains("10 partial refills"))
    }

    @Test
    fun `saved tank capacity wins and electric range comes from the wizard field`() {
        val savedTank = VehicleSpecs.plausibleRange(
            petrol(tankLiters = 20.0, referenceJson = reference(fuelTankLiters = 11.0, fuelEconomyKmL = 50.0)),
            SettingsEntity(),
        )
        assertEquals(20.0 * 50.0 * VehicleSpecs.SPEC_RANGE_MARGIN, savedTank.km, 1e-9)

        val ev = VehicleSpecs.plausibleRange(
            electric(referenceJson = reference(electricRangeKm = 120.0)),
            SettingsEntity(),
        )
        assertEquals(120.0 * VehicleSpecs.SPEC_RANGE_MARGIN, ev.km, 1e-9)
        assertTrue(ev.basis.contains("rated 120 km per full charge"))
    }

    @Test
    fun `missing specifications fall back to the configured limit and say so`() {
        val range = VehicleSpecs.plausibleRange(petrol(), SettingsEntity(maxPlausibleDistance = 400.0))
        assertTrue(range.isFallback)
        assertEquals(400.0, range.km, 1e-9)
        assertTrue(range.basis.contains("no tank capacity"))
        assertNull(VehicleSpecs.tankLiters(petrol()))
        assertNull(VehicleSpecs.ratedKmL(petrol()))
    }

    @Test
    fun `five to ten partial refills never look like a distance error`() {
        val vehicle = petrol(referenceJson = reference(fuelTankLiters = 11.0, fuelEconomyKmL = 50.0))
        val entries = mutableListOf<UsageEntry>()
        entries.add(UsageEntry("f0", "2026-01-01", "P1", 0.0, FILL_FULL_TANK, 5.0))
        for (i in 1..10) {
            entries.add(
                UsageEntry(
                    "p$i",
                    "2026-01-${(i * 2).toString().padStart(2, '0')}",
                    "P1",
                    i * 250.0,
                    FILL_PARTIAL_REFILL,
                    4.0,
                ),
            )
        }
        entries.add(UsageEntry("f1", "2026-01-25", "P1", 3000.0, FILL_FULL_TANK, 3.0))

        val result = CalcEngine.evaluate(
            EngineState(
                vehicles = listOf(vehicle),
                usageEntries = entries,
                maintenanceEntries = emptyList(),
                priceHistory = emptyList(),
                calibration = emptyList(),
                settings = SettingsEntity(excludeImplausible = true),
            ),
            EvalOptions(referenceDate = LocalDate.parse("2026-02-01")),
        )

        val allChecks = result.evaluatedUsage.flatMap { it.checks }
        assertTrue(
            "No gap should be reported as implausible: $allChecks",
            allChecks.none { it.contains("exceeds the plausible range") },
        )
        assertTrue(result.evaluatedUsage.none { it.status == "ERROR" })
        // 3000 km on 10×4 + 3 = 43 L ≈ 69.8 km/L, inside the petrol band.
        val closing = result.evaluatedUsage.first { it.entry.id == "f1" }
        assertEquals(3000.0, closing.stretchDistance!!, 1e-9)
        assertEquals(3000.0 / 43.0, closing.stretchEfficiency!!, 1e-9)
    }

    @Test
    fun `missing specs produce the fallback message instead of a silent drop`() {
        val vehicle = petrol()
        val result = CalcEngine.evaluate(
            EngineState(
                vehicles = listOf(vehicle),
                usageEntries = listOf(
                    UsageEntry("a", "2026-11-01", "P1", 0.0, FILL_FULL_TANK, 5.0),
                    UsageEntry("b", "2026-11-02", "P1", 400.0, FILL_PARTIAL_REFILL, 2.0),
                ),
                maintenanceEntries = emptyList(),
                priceHistory = emptyList(),
                calibration = emptyList(),
                settings = SettingsEntity(maxPlausibleDistance = 250.0),
            ),
            EvalOptions(referenceDate = LocalDate.parse("2026-11-17")),
        )
        val row = result.evaluatedUsage.first { it.entry.id == "b" }
        assertTrue(row.checks.any { it.contains("no tank capacity") })
        assertEquals(400.0, row.distance, 1e-9)
        assertEquals("CHECK", row.status)
    }
}
