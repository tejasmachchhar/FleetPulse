package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.FILL_PARTIAL_CHARGE
import com.fleetpulse.app.data.db.FILL_RIDE_ONLY
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Ride-only records are odometer observations: they stay visible in history and
 * keep total distance honest, but they are not efficiency inputs.
 */
class RideOnlyExclusionTest {

    private val ref = LocalDate.parse("2026-11-17")

    private fun ev(id: String = "E1") = Vehicle(
        id = id,
        name = "EV",
        type = "Electric Bike",
        energySource = SOURCE_ELECTRICITY,
        initialOdometer = 0.0,
        batteryCapacity = 3.0,
        batteryRate = 20_000.0,
        batteryLifeYears = 7.0,
        chargeCycles = 2500,
        ratedKmPerCharge = 100.0,
        dailyKmPlan = 15.0,
    )

    private fun petrol(id: String = "P1") = Vehicle(
        id = id,
        name = "Petrol",
        type = "Petrol Bike",
        energySource = SOURCE_PETROL,
        initialOdometer = 0.0,
        tankCapacity = 11.0,
    )

    private fun state(
        vehicles: List<Vehicle>,
        usage: List<UsageEntry>,
        prices: List<PriceEntry> = listOf(
            PriceEntry("e", SOURCE_ELECTRICITY, "2026-01-01", 10.0),
            PriceEntry("p", SOURCE_PETROL, "2026-01-01", 100.0),
        ),
    ) = EngineState(
        vehicles = vehicles,
        usageEntries = usage,
        maintenanceEntries = emptyList(),
        priceHistory = prices,
        calibration = emptyList(),
        settings = SettingsEntity(),
    )

    @Test
    fun `ride-only row has zero energy and no mileage-eligible distance`() {
        val result = CalcEngine.evaluate(
            state(
                listOf(ev()),
                listOf(
                    UsageEntry("a", "2026-11-01", "E1", 0.0, FILL_FULL_CHARGE, 2.0),
                    UsageEntry("r", "2026-11-02", "E1", 60.0, FILL_RIDE_ONLY, null),
                ),
            ),
            EvalOptions(referenceDate = ref),
        )
        val ride = result.evaluatedUsage.first { it.entry.id == "r" }
        assertEquals(60.0, ride.distance, 1e-9)
        assertEquals(0.0, ride.mileageDistance, 1e-9)
        assertEquals(0.0, ride.energyUsed, 1e-9)
        assertNull(ride.basis)
        assertNull(ride.stretchEfficiency)

        val stats = result.periodStatsByVehicle.getValue("E1")
        assertEquals(60.0, stats.distance, 1e-9)
        assertEquals(0.0, stats.mileageDistance, 1e-9)
        assertNull(stats.provisionalEfficiency)
        assertNull(stats.runningCostPerKm)
        assertEquals("Not enough data", stats.efficiencyBasis)
    }

    @Test
    fun `a later reading absorbs the ride-only odometer gap`() {
        val result = CalcEngine.evaluate(
            state(
                listOf(ev()),
                listOf(
                    UsageEntry("a", "2026-11-01", "E1", 0.0, FILL_FULL_CHARGE, 2.0),
                    UsageEntry("r", "2026-11-02", "E1", 60.0, FILL_RIDE_ONLY, null),
                    UsageEntry("b", "2026-11-03", "E1", 100.0, FILL_FULL_CHARGE, 2.0),
                ),
            ),
            EvalOptions(referenceDate = ref),
        )
        val closing = result.evaluatedUsage.first { it.entry.id == "b" }
        assertEquals(100.0, closing.mileageDistance, 1e-9)
        assertEquals(100.0, closing.stretchDistance!!, 1e-9)
        assertEquals(50.0, closing.stretchEfficiency!!, 1e-9)
    }

    @Test
    fun `EV versus petrol savings ignore ride-only distance`() {
        val result = CalcEngine.evaluate(
            state(
                listOf(ev(), petrol()),
                listOf(
                    UsageEntry("e1", "2026-11-01", "E1", 0.0, FILL_FULL_CHARGE, 2.0),
                    UsageEntry("e2", "2026-11-05", "E1", 100.0, FILL_FULL_CHARGE, 2.0),
                    UsageEntry("er", "2026-11-06", "E1", 150.0, FILL_RIDE_ONLY, null),
                    UsageEntry("p1", "2026-11-01", "P1", 0.0, FILL_FULL_TANK, 1.0),
                    UsageEntry("p2", "2026-11-05", "P1", 100.0, FILL_FULL_TANK, 2.0),
                ),
            ),
            EvalOptions(referenceDate = ref),
        )
        val evStats = result.periodStatsByVehicle.getValue("E1")
        assertEquals(150.0, evStats.distance, 1e-9)
        assertEquals(100.0, evStats.mileageDistance, 1e-9)
        assertEquals(50.0, evStats.verifiedEfficiency!!, 1e-9)

        val totals = CalcEngine.fleetTotals(result.periodStatsByVehicle.values.toList())
        assertEquals(100.0, totals.evDistance, 1e-9)
        assertEquals(100.0, totals.petrolDistance, 1e-9)
        assertNotNull(totals.evSavings)
        val expected = (totals.petrolCostPerKm!! - totals.evCostPerKm!!) * 100.0
        assertEquals(expected, totals.evSavings!!, 1e-9)
    }

    @Test
    fun `ride-only history cannot create a break-even efficiency`() {
        val result = CalcEngine.evaluate(
            state(
                listOf(ev().copy(acquisitionPriceInr = 60_000.0, comparablePetrolKmL = 40.0)),
                listOf(
                    UsageEntry("a", "2026-11-01", "E1", 0.0, FILL_FULL_CHARGE, 2.0),
                    UsageEntry("r", "2026-11-02", "E1", 200.0, FILL_RIDE_ONLY, null),
                    UsageEntry("b", "2026-11-11", "E1", 210.0, FILL_PARTIAL_CHARGE, 0.5),
                ),
            ),
            EvalOptions(referenceDate = ref),
        )
        val allTime = result.vehicleAllTimeStats.getValue("E1")
        assertEquals(0, allTime.validStretchesCount)
        assertNull(allTime.allTimeAvgKmPerCharge)

        val plan = CalcEngine.breakEvenPlan(
            vehicle = allTime.vehicle,
            allTime = allTime,
            electricityPrice = 10.0,
            petrolPrice = 100.0,
        )
        assertTrue(plan is BreakEvenResult.Plan)
        assertEquals(
            "Rated (no valid charge yet)",
            (plan as BreakEvenResult.Plan).plan.evEfficiencyBasis,
        )
    }
}
