package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BreakEvenTest {

    private fun vehicle(
        premium: Double? = 60_000.0,
        kmL: Double? = 40.0,
        months: Double? = 24.0,
        capacity: Double? = 4.0,
        rated: Double? = 100.0,
    ) = Vehicle(
        id = "v1",
        name = "Test EV",
        type = "Electric Bike",
        energySource = SOURCE_ELECTRICITY,
        batteryCapacity = capacity,
        ratedKmPerCharge = rated,
        acquisitionPriceInr = premium,
        comparablePetrolKmL = kmL,
        bepHorizonMonths = months,
    )

    private fun allTime(
        kmPerChargeUsed: Double = 0.0,
        wear: Double = 0.0,
        source: String = "",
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
    )

    @Test
    fun `plan computes costs break-even distance and suggested daily km`() {
        // 100 km rated / 4 kWh = 25 km/kWh; ₹10/kWh = ₹0.40 + ₹0.10 wear
        // = ₹0.50/km. Petrol ₹100 / 40 km/L = ₹2.50/km. Saving ₹2.00/km.
        // Premium ₹60,000 → 30,000 km → over 24 × 30.4 days ≈ 41.12 km/day.
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(),
            allTime = allTime(wear = 0.10),
            electricityPrice = 10.0,
            petrolPrice = 100.0,
        )
        assertTrue(result is BreakEvenResult.Plan)
        val p = (result as BreakEvenResult.Plan).plan
        assertEquals(0.50, p.evCostPerKm, 1e-9)
        assertEquals(2.50, p.petrolCostPerKm, 1e-9)
        assertEquals(2.00, p.savingsPerKm, 1e-9)
        assertEquals(25.0, p.evEfficiencyKmPerKwh, 1e-9)
        assertEquals(30_000.0, p.bepDistanceKm, 1e-6)
        assertEquals(41.1188, p.suggestedDailyKm, 0.001)
        assertEquals("Rated (no valid charge yet)", p.evEfficiencyBasis)
        assertEquals(0.10, p.batteryWearPerKm, 1e-9)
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
    fun `insufficient names every missing input`() {
        val result = CalcEngine.breakEvenPlan(
            vehicle = Vehicle(id = "v1", name = "EV", type = "E", energySource = SOURCE_ELECTRICITY),
            allTime = null,
            electricityPrice = null,
            petrolPrice = null,
        )
        assertTrue(result is BreakEvenResult.Insufficient)
        val missing = (result as BreakEvenResult.Insufficient).missing
        assertTrue(missing.any { it.contains("purchase price") })
        assertTrue(missing.any { it.contains("km/L") })
        assertTrue(missing.any { it.contains("horizon") })
        assertTrue(missing.any { it.contains("battery capacity") })
        assertTrue(missing.any { it.contains("electricity tariff") })
        assertTrue(missing.any { it.contains("petrol price") })
    }

    @Test
    fun `missing efficiency figure is named when everything else is present`() {
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle(rated = null),
            allTime = null,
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
            referenceDate = java.time.LocalDate.of(2026, 11, 30),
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
            vehicle = vehicle(premium = 0.0, kmL = -5.0, months = 0.0, capacity = 0.0, rated = 0.0),
            allTime = null,
            electricityPrice = -1.0,
            petrolPrice = 0.0,
        )
        assertTrue(result is BreakEvenResult.Insufficient)
        val missing = (result as BreakEvenResult.Insufficient).missing
        assertTrue(missing.any { it.contains("purchase price") })
        assertTrue(missing.any { it.contains("km/L") })
        assertTrue(missing.any { it.contains("horizon") })
        assertTrue(missing.any { it.contains("battery capacity") })
    }
}
