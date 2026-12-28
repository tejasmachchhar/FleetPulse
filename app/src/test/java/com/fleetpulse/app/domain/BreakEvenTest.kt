package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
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

class BreakEvenTest {

    private fun vehicle(
        vehicleCost: Double? = 60_000.0,
        kmL: Double? = 40.0,
        capacity: Double? = 4.0,
        rated: Double? = 100.0,
    ) = Vehicle(
        id = "v1",
        name = "Test EV",
        type = "Electric Bike",
        energySource = SOURCE_ELECTRICITY,
        batteryCapacity = capacity,
        ratedKmPerCharge = rated,
        acquisitionPriceInr = vehicleCost,
        comparablePetrolKmL = kmL,
    )

    private fun allTime(
        kmPerChargeUsed: Double = 0.0,
        wear: Double = 0.0,
        source: String = "",
        actualDailyAvgKm: Double? = 20.0,
        dailyDistanceKm: Double = 200.0,
        dailySpanDays: Long = 10,
    ) = VehicleAllTimeStats(
        vehicle = vehicle(),
        currentOdometer = 0.0,
        validStretchesCount = 0,
        latestValidMileage = null,
        latestValidEfficiency = null,
        latestValidBasis = null,
        avgLast5Mileage = null,
        last5Count = 0,
        allTimeAvgKmPerCharge = null,
        batteryPrice = 0.0,
        kmPerChargeUsed = kmPerChargeUsed,
        kmPerChargeSource = source,
        maxRunningCapacityKm = 0.0,
        distanceOverBatteryLifeKm = 0.0,
        distanceConsideredKm = 0.0,
        batteryWearCostPerKm = wear,
        actualDailyAvgKm = actualDailyAvgKm,
        actualDailyDistanceKm = dailyDistanceKm,
        actualDailySpanDays = dailySpanDays,
    )

    @Test
    fun `plan computes running-cost difference and payback days from actual daily average`() {
        // 100 km rated / 4 kWh = 25 km/kWh; ₹10/kWh = ₹0.40 + ₹0.10 wear
        // = ₹0.50/km. Petrol ₹100 / 40 km/L = ₹2.50/km. Saving ₹2.00/km.
        // Actual average 20 km/day → ₹40/day. EV vehicle cost ₹60,000 →
        // 1,500 days; distance to recover = 30,000 km.
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(),
            allTime = allTime(wear = 0.10),
            electricityPrice = 10.0,
            petrolPrice = 100.0,
        )
        assertTrue(result is BreakEvenResult.Plan)
        val p = (result as BreakEvenResult.Plan).plan
        assertEquals(0.50, p.evCostPerKm, 1e-9)
        assertEquals(0.40, p.electricityCostPerKm, 1e-9)
        assertEquals(2.50, p.petrolCostPerKm, 1e-9)
        assertEquals(2.00, p.savingsPerKm, 1e-9)
        assertEquals(60_000.0, p.evVehicleCost, 1e-9)
        assertEquals(20.0, p.actualDailyAvgKm, 1e-9)
        assertEquals(30_000.0, p.bepDistanceKm, 1e-6)
        assertEquals(1500.0, p.paybackDays, 1e-6)
        assertEquals(25.0, p.evEfficiencyKmPerKwh, 1e-9)
        assertEquals("Rated (no valid charge yet)", p.evEfficiencyBasis)
        assertEquals(0.10, p.batteryWearPerKm, 1e-9)
    }

    @Test
    fun `battery wear stays in running cost and is not added to EV vehicle cost`() {
        // EV running cost = ₹0.40 electricity + ₹0.50 battery wear = ₹0.90/km.
        // Petrol ₹2.50/km → ₹1.60/km saving → 60,000 / (1.60 × 20) = 1,875 days.
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(vehicleCost = 60_000.0),
            allTime = allTime(wear = 0.50),
            electricityPrice = 10.0,
            petrolPrice = 100.0,
        )
        assertTrue(result is BreakEvenResult.Plan)
        val p = (result as BreakEvenResult.Plan).plan
        assertEquals(60_000.0, p.evVehicleCost, 1e-9)
        assertEquals(0.50, p.batteryWearPerKm, 1e-9)
        assertEquals(0.90, p.evCostPerKm, 1e-9)
        assertEquals(1.60, p.savingsPerKm, 1e-9)
        assertEquals(37_500.0, p.bepDistanceKm, 1e-6)
        assertEquals(1875.0, p.paybackDays, 1e-6)
    }

    @Test
    fun `verified efficiency and its basis win over rated`() {
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(),
            allTime = allTime(kmPerChargeUsed = 90.0, wear = 0.0, source = "Actual (2 valid charges)"),
            electricityPrice = 10.0,
            petrolPrice = 100.0,
        )
        assertTrue(result is BreakEvenResult.Plan)
        val p = (result as BreakEvenResult.Plan).plan
        assertEquals(22.5, p.evEfficiencyKmPerKwh, 1e-9)
        assertEquals("Actual (2 valid charges)", p.evEfficiencyBasis)
        // ₹10 / 22.5 km/kWh = ₹0.444…/km
        assertEquals(0.4444, p.evCostPerKm, 0.001)
    }

    @Test
    fun `insufficient names every missing input including actual daily average`() {
        val result = CalcEngine.breakEvenPlan(
            vehicle = Vehicle(id = "v1", name = "EV", type = "E", energySource = SOURCE_ELECTRICITY),
            allTime = null,
            electricityPrice = null,
            petrolPrice = null,
        )
        assertTrue(result is BreakEvenResult.Insufficient)
        val missing = (result as BreakEvenResult.Insufficient).missing
        assertTrue(missing.any { it.contains("vehicle cost") })
        assertTrue(missing.any { it.contains("km/L") })
        assertTrue(missing.any { it.contains("battery capacity") })
        assertTrue(missing.any { it.contains("electricity tariff") })
        assertTrue(missing.any { it.contains("petrol price") })
        assertTrue(missing.any { it.contains("actual daily average") })
        assertTrue(missing.none { it.contains("horizon") || it.contains("months") })
    }

    @Test
    fun `missing efficiency figure is named when everything else is present`() {
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(rated = null),
            allTime = allTime(),
            electricityPrice = 10.0,
            petrolPrice = 100.0,
        )
        assertTrue(result is BreakEvenResult.Insufficient)
        val missing = (result as BreakEvenResult.Insufficient).missing
        assertEquals(
            listOf("an efficiency figure (valid charge history or rated km per charge)"),
            missing,
        )
    }

    @Test
    fun `missing actual daily average is named when all other inputs exist`() {
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(),
            allTime = allTime(actualDailyAvgKm = null),
            electricityPrice = 10.0,
            petrolPrice = 100.0,
        )
        assertTrue(result is BreakEvenResult.Insufficient)
        assertEquals(
            listOf("logged distance readings on at least two dates for the actual daily average"),
            (result as BreakEvenResult.Insufficient).missing,
        )
    }

    @Test
    fun `insufficient reports only what is actually missing`() {
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(),
            allTime = allTime(),
            electricityPrice = null,
            petrolPrice = null,
        )
        val missing = (result as BreakEvenResult.Insufficient).missing
        assertEquals(2, missing.size)
    }

    @Test
    fun `not viable when petrol is cheaper per km`() {
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(),
            allTime = allTime(wear = 0.10),
            electricityPrice = 10.0,
            petrolPrice = 10.0,
        )
        assertTrue(result is BreakEvenResult.NotViable)
        val n = result as BreakEvenResult.NotViable
        assertEquals(0.50, n.evCostPerKm, 1e-9)
        assertEquals(0.25, n.petrolCostPerKm, 1e-9)
    }

    @Test
    fun `not viable at an exact tie`() {
        // Petrol ₹20 / 40 km/L = ₹0.50/km = electric cost.
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(),
            allTime = allTime(wear = 0.10),
            electricityPrice = 10.0,
            petrolPrice = 20.0,
        )
        assertTrue(result is BreakEvenResult.NotViable)
    }

    @Test
    fun `tariff overload resolves effective prices as of the reference date`() {
        val prices = listOf(
            PriceEntry(id = "p1", energySource = "Electricity", effectiveFrom = "2026-01-01", price = 8.0),
            PriceEntry(id = "p2", energySource = "Petrol", effectiveFrom = "2026-01-01", price = 90.0),
            PriceEntry(id = "p3", energySource = "Petrol", effectiveFrom = "2026-06-01", price = 100.0),
        )
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(),
            allTime = allTime(wear = 0.10),
            priceHistory = prices,
            referenceDate = LocalDate.of(2026, 11, 30),
        )
        assertTrue(result is BreakEvenResult.Plan)
        val p = (result as BreakEvenResult.Plan).plan
        // Electricity 8/25 + 0.1 = 0.42; petrol uses the 2026-06-01 price.
        assertEquals(0.42, p.evCostPerKm, 1e-9)
        assertEquals(100.0, p.petrolPrice, 1e-9)
        assertEquals(2.50, p.petrolCostPerKm, 1e-9)
    }

    @Test
    fun `zero or negative inputs are treated as missing`() {
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(vehicleCost = 0.0, kmL = -5.0, capacity = 0.0, rated = 0.0),
            allTime = allTime(actualDailyAvgKm = 0.0),
            electricityPrice = -1.0,
            petrolPrice = 0.0,
        )
        assertTrue(result is BreakEvenResult.Insufficient)
        val missing = (result as BreakEvenResult.Insufficient).missing
        assertTrue(missing.any { it.contains("vehicle cost") })
        assertTrue(missing.any { it.contains("km/L") })
        assertTrue(missing.any { it.contains("battery capacity") })
        assertTrue(missing.any { it.contains("actual daily average") })
    }

    @Test
    fun `evaluation computes actual daily average from dated mileage readings`() {
        val ev = vehicle().copy(
            batteryRate = 0.0,
            ratedKmPerCharge = 100.0,
        )
        val state = EngineState(
            vehicles = listOf(ev),
            usageEntries = listOf(
                // Baseline reading anchors day one; its own distance is zero.
                UsageEntry("a", "2026-11-01", "v1", 0.0, FILL_FULL_CHARGE, 2.0),
                // 200 km over 10 days = 20 km/day.
                UsageEntry("b", "2026-11-11", "v1", 200.0, FILL_FULL_CHARGE, 2.0),
                UsageEntry("r", "2026-11-15", "v1", 250.0, FILL_RIDE_ONLY, null),
            ),
            maintenanceEntries = emptyList(),
            priceHistory = listOf(
                PriceEntry("e", SOURCE_ELECTRICITY, "2026-01-01", 10.0),
                PriceEntry("p", SOURCE_PETROL, "2026-01-01", 100.0),
            ),
            calibration = emptyList(),
            settings = SettingsEntity(),
        )
        val result = CalcEngine.evaluate(state, EvalOptions(referenceDate = LocalDate.parse("2026-11-20")))
        val stats = result.vehicleAllTimeStats.getValue("v1")
        assertEquals(200.0, stats.actualDailyDistanceKm, 1e-9)
        assertEquals(10L, stats.actualDailySpanDays)
        assertNotNull(stats.actualDailyAvgKm)
        assertEquals(20.0, stats.actualDailyAvgKm!!, 1e-9)

        val plan = CalcEngine.breakEvenPlan(
            vehicle = ev,
            allTime = stats,
            priceHistory = state.priceHistory,
            referenceDate = LocalDate.parse("2026-11-20"),
        )
        assertTrue(plan is BreakEvenResult.Plan)
        val p = (plan as BreakEvenResult.Plan).plan
        // No configured battery replacement parameters → wear 0; saving = 100/40 - 10/25 = ₹2.10/km.
        assertEquals(20.0, p.actualDailyAvgKm, 1e-9)
        assertEquals(60_000.0 / (2.10 * 20.0), p.paybackDays, 1e-6)
    }

    @Test
    fun `single dated reading yields no actual daily average`() {
        val ev = vehicle()
        val state = EngineState(
            vehicles = listOf(ev),
            usageEntries = listOf(
                UsageEntry("a", "2026-11-01", "v1", 100.0, FILL_FULL_CHARGE, 2.0),
            ),
            maintenanceEntries = emptyList(),
            priceHistory = listOf(
                PriceEntry("e", SOURCE_ELECTRICITY, "2026-01-01", 10.0),
                PriceEntry("p", SOURCE_PETROL, "2026-01-01", 100.0),
            ),
            calibration = emptyList(),
            settings = SettingsEntity(),
        )
        val stats = CalcEngine.evaluate(state, EvalOptions(referenceDate = LocalDate.parse("2026-11-20")))
            .vehicleAllTimeStats.getValue("v1")
        assertNull(stats.actualDailyAvgKm)
        assertEquals(0L, stats.actualDailySpanDays)
    }

    @Test
    fun `legacy bepHorizonMonths is ignored and does not affect payback`() {
        val withoutLegacy = CalcEngine.breakEvenPlan(
            vehicle = vehicle(),
            allTime = allTime(wear = 0.10),
            electricityPrice = 10.0,
            petrolPrice = 100.0,
        )
        val legacyVehicle = vehicle().copy(bepHorizonMonths = 24.0)
        val withLegacy = CalcEngine.breakEvenPlan(
            vehicle = legacyVehicle,
            allTime = allTime(wear = 0.10),
            electricityPrice = 10.0,
            petrolPrice = 100.0,
        )

        assertTrue(withoutLegacy is BreakEvenResult.Plan)
        assertEquals(withoutLegacy, withLegacy)
        assertEquals(1500.0, (withLegacy as BreakEvenResult.Plan).plan.paybackDays, 1e-6)
        assertEquals(24.0, legacyVehicle.copy(name = "Edited").bepHorizonMonths ?: Double.NaN, 1e-9)
    }
}
