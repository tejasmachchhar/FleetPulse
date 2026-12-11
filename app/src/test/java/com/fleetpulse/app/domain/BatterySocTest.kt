package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BatterySocTest {

    private fun vehicle(
        source: String = "Electricity",
        referenceJson: String? = null,
    ) = Vehicle(
        id = "V1",
        name = "Vehicle",
        type = "Bike",
        energySource = source,
        initialOdometer = 0.0,
        batteryCapacity = 3.0,
        referenceRawJson = referenceJson,
    )

    @Test
    fun `dashboard percentage is offered for electric vehicles`() {
        assertTrue(BatterySoc.supportsDashboardSoc(vehicle()))
        assertFalse(BatterySoc.supportsDashboardSoc(vehicle(source = "Petrol")))

        val bev = JSONObject()
            .put("powertrain", JSONObject().put("propulsion", "bev").put("fuel_type", "electric"))
        assertTrue(BatterySoc.supportsDashboardSoc(vehicle(referenceJson = bev.toString())))

        val hybrid = JSONObject()
            .put("powertrain", JSONObject().put("propulsion", "phev").put("fuel_type", "petrol_electric"))
        assertTrue(BatterySoc.supportsDashboardSoc(vehicle(referenceJson = hybrid.toString())))
    }

    @Test
    fun `percentage bounds and transitions are validated`() {
        assertNull(BatterySoc.validate(null, null, isFullCharge = false).before)
        assertNull(BatterySoc.validate(null, null, isFullCharge = false).after)

        val valid = BatterySoc.validate(20.0, 80.0, isFullCharge = false)
        assertTrue(valid.errors.isEmpty())
        assertEquals(20.0, valid.before!!, 1e-9)
        assertEquals(80.0, valid.after!!, 1e-9)

        assertTrue(BatterySoc.validate(-1.0, 80.0, false).errors.isNotEmpty())
        assertTrue(BatterySoc.validate(20.0, 101.0, false).errors.isNotEmpty())
        assertTrue(BatterySoc.validate(80.0, 50.0, false).errors.any { it.contains("lower than before") })
    }

    @Test
    fun `full charge is hundred percent unless it contradicts itself`() {
        val implied = BatterySoc.validate(20.0, null, isFullCharge = true)
        assertTrue(implied.errors.isEmpty())
        assertEquals(100.0, implied.after!!, 1e-9)

        val contradictory = BatterySoc.validate(20.0, 80.0, isFullCharge = true)
        assertTrue(contradictory.errors.any { it.contains("full charge") })

        val inputOnly = BatterySoc.validate(120.0, 100.0, isFullCharge = true)
        assertTrue(inputOnly.errors.isNotEmpty())
    }

    @Test
    fun `dashboard reading overrides voltage estimate and warns when they disagree`() {
        assertNotNull(BatterySoc.compatibilityNote(40.0, 80.0, "before charge"))
        assertNull(BatterySoc.compatibilityNote(42.0, 45.0, "before charge"))
        assertNull(BatterySoc.compatibilityNote(null, 45.0, "before charge"))
    }

    @Test
    fun `engine derives energy from dashboard percentages without voltage`() {
        val state = EngineState(
            vehicles = listOf(vehicle()),
            usageEntries = listOf(
                UsageEntry(
                    "a", "2026-11-01", "V1", 0.0, FILL_FULL_CHARGE, null,
                    socBefore = 20.0, socAfter = 100.0,
                ),
            ),
            maintenanceEntries = emptyList(),
            priceHistory = listOf(PriceEntry("e", SOURCE_ELECTRICITY, "2026-01-01", 10.0)),
            calibration = emptyList(),
            settings = SettingsEntity(chargerEfficiency = 89.0),
        )
        val row = CalcEngine.evaluate(state, EvalOptions(referenceDate = LocalDate.parse("2026-11-17")))
            .evaluatedUsage.single()
        assertEquals("OK", row.status)
        assertEquals(20.0, row.pctBefore!!, 1e-9)
        assertEquals(100.0, row.pctAfter!!, 1e-9)
        assertEquals(0.8 * (3.0 / 0.89), row.energyUsed, 1e-9)
        assertEquals("Estimated", row.basis)
    }

    @Test
    fun `impossible dashboard percentages are reported as errors`() {
        val state = EngineState(
            vehicles = listOf(vehicle()),
            usageEntries = listOf(
                UsageEntry(
                    "a", "2026-11-01", "V1", 0.0, "Partial charge", null,
                    socBefore = 80.0, socAfter = 50.0,
                ),
            ),
            maintenanceEntries = emptyList(),
            priceHistory = emptyList(),
            calibration = emptyList(),
            settings = SettingsEntity(),
        )
        val row = CalcEngine.evaluate(state, EvalOptions(referenceDate = LocalDate.parse("2026-11-17")))
            .evaluatedUsage.single()
        assertEquals("ERROR", row.status)
        assertTrue(row.errors.any { it.contains("lower than before") })
    }
}
