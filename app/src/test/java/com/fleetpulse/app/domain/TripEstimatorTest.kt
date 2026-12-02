package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripEstimatorTest {

    private fun vehicle(
        id: String = "v1",
        source: String = SOURCE_ELECTRICITY,
        capacity: Double? = 2.0,
        ratedKmPerCharge: Double? = null,
        ratedKmL: Double? = null,
    ) = Vehicle(
        id = id,
        name = "Test",
        type = "Two-Wheeler",
        energySource = source,
        batteryCapacity = if (source == SOURCE_ELECTRICITY) capacity else null,
        ratedKmPerCharge = if (source == SOURCE_ELECTRICITY) ratedKmPerCharge else ratedKmL,
    )

    private fun stats(
        vehicle: Vehicle,
        latestEfficiency: Double? = null,
        allTimeKmPerCharge: Double? = null,
        validStretches: Int = 0,
    ) = VehicleAllTimeStats(
        vehicle = vehicle,
        currentOdometer = 0.0,
        validStretchesCount = validStretches,
        latestValidMileage = null,
        latestValidEfficiency = latestEfficiency,
        latestValidBasis = null,
        avgLast5Mileage = null,
        last5Count = 0,
        allTimeAvgKmPerCharge = allTimeKmPerCharge,
        batteryPrice = 0.0,
        kmPerChargeUsed = 0.0,
        kmPerChargeSource = "",
        maxRunningCapacityKm = 0.0,
        distanceOverBatteryLifeKm = 0.0,
        distanceConsideredKm = 0.0,
        batteryWearCostPerKm = 0.0,
    )

    private fun price(value: Double, source: String = SOURCE_ELECTRICITY) =
        listOf(PriceEntry(id = "p1", energySource = source, effectiveFrom = "2026-01-01", price = value))

    private fun curve(vehicleId: String = "v1") = listOf(
        CalibrationPoint(id = "c1", vehicleId = vehicleId, voltage = 42.0, percent = 0.0),
        CalibrationPoint(id = "c2", vehicleId = vehicleId, voltage = 54.0, percent = 100.0),
    )

    private fun input(
        vehicle: Vehicle,
        distanceKm: Double,
        voltage: Double? = null,
        stats: VehicleAllTimeStats? = null,
        prices: List<PriceEntry> = price(8.0, vehicle.energySource),
        calibration: List<CalibrationPoint> = curve(vehicle.id),
        chargerEfficiency: Double = 89.0,
    ) = TripEstimateInputs(
        vehicle = vehicle,
        distanceKm = distanceKm,
        currentVoltage = voltage,
        calibration = calibration,
        allTimeStats = stats,
        priceHistory = prices,
        date = "2026-05-01",
        chargerEfficiencyPercent = chargerEfficiency,
    )

    @Test
    fun `verified efficiency and a low charge asks for a charge`() {
        val v = vehicle()
        val result = TripEstimator.estimate(
            input(v, distanceKm = 60.0, voltage = 48.0, stats = stats(v, latestEfficiency = 30.0)),
        ) as TripEstimateResult.Estimate

        assertEquals(2.0, result.energyNeeded, 0.001)
        assertEquals(16.0, result.cost!!, 0.001)
        assertEquals(30.0, result.efficiency, 0.001)
        assertEquals("verified last charge", result.efficiencyBasis)
        assertEquals(50.0, result.startSocPercent!!, 0.001)
        assertEquals(1.0, result.remainingEnergy!!, 0.001)
        assertEquals(TripStatus.CHARGE_NEEDED, result.status)
    }

    @Test
    fun `a short trip fits in the remaining charge`() {
        val v = vehicle()
        val result = TripEstimator.estimate(
            input(v, distanceKm = 15.0, voltage = 48.0, stats = stats(v, latestEfficiency = 30.0)),
        ) as TripEstimateResult.Estimate

        assertEquals(TripStatus.ENOUGH_CHARGE, result.status)
        assertEquals(0.5, result.energyNeeded, 0.001)
    }

    @Test
    fun `all-time average is used when no verified stretch exists`() {
        val v = vehicle()
        val result = TripEstimator.estimate(
            input(v, distanceKm = 60.0, stats = stats(v, allTimeKmPerCharge = 60.0, validStretches = 3)),
        ) as TripEstimateResult.Estimate

        // 60 km/charge × 0.89 charger efficiency ÷ 2 kWh = 26.7 km/kWh.
        assertEquals(60.0 * 0.89 / 2.0, result.efficiency, 0.001)
        assertEquals(60.0 / (60.0 * 0.89 / 2.0), result.energyNeeded, 0.001)
        assertEquals("all-time average of 3 charges", result.efficiencyBasis)
    }

    @Test
    fun `rated range is the last fallback`() {
        val v = vehicle(ratedKmPerCharge = 50.0)
        val result = TripEstimator.estimate(
            input(v, distanceKm = 25.0, stats = stats(v)),
        ) as TripEstimateResult.Estimate

        assertEquals(50.0 * 0.89 / 2.0, result.efficiency, 0.001)
        assertEquals("rated range (no verified charge yet)", result.efficiencyBasis)
    }

    @Test
    fun `electric vehicle without any range basis names the missing input`() {
        val v = vehicle()
        val result = TripEstimator.estimate(
            input(v, distanceKm = 20.0, stats = stats(v)),
        ) as TripEstimateResult.Insufficient

        assertTrue(result.missing.contains("a rated range or a verified charge"))
    }

    @Test
    fun `electric vehicle without capacity names the battery capacity`() {
        val v = vehicle(capacity = null, ratedKmPerCharge = 80.0)
        val result = TripEstimator.estimate(
            input(v, distanceKm = 20.0, stats = stats(v)),
        ) as TripEstimateResult.Insufficient

        assertTrue(result.missing.contains("battery capacity"))
    }

    @Test
    fun `zero or missing distance is named before anything is estimated`() {
        val v = vehicle()
        val result = TripEstimator.estimate(
            input(v, distanceKm = 0.0, stats = stats(v, latestEfficiency = 30.0)),
        ) as TripEstimateResult.Insufficient

        assertEquals(listOf("a trip distance"), result.missing)
    }

    @Test
    fun `no tariff leaves cost empty and says so`() {
        val v = vehicle()
        val result = TripEstimator.estimate(
            input(
                v,
                distanceKm = 30.0,
                stats = stats(v, latestEfficiency = 30.0),
                prices = emptyList(),
            ),
        ) as TripEstimateResult.Estimate

        assertNull(result.cost)
        assertTrue(result.assumptions.any { it.contains("No electricity tariff") })
    }

    @Test
    fun `voltage without a calibration curve leaves the charge unknown`() {
        val v = vehicle()
        val result = TripEstimator.estimate(
            input(
                v,
                distanceKm = 30.0,
                voltage = 48.0,
                stats = stats(v, latestEfficiency = 30.0),
                calibration = emptyList(),
            ),
        ) as TripEstimateResult.Estimate

        assertNull(result.startSocPercent)
        assertNull(result.remainingEnergy)
        assertEquals(TripStatus.UNKNOWN, result.status)
        assertTrue(result.assumptions.any { it.contains("calibration points") })
    }

    @Test
    fun `petrol uses the verified efficiency and the fuel tariff`() {
        val v = vehicle(source = SOURCE_PETROL)
        val result = TripEstimator.estimate(
            input(v, distanceKm = 80.0, stats = stats(v, latestEfficiency = 40.0)),
        ) as TripEstimateResult.Estimate

        assertEquals("L", result.energyUnit)
        assertEquals(2.0, result.energyNeeded, 0.001)
        assertEquals(2.0 * 8.0, result.cost!!, 0.001)
        assertEquals("verified last refill", result.efficiencyBasis)
        assertEquals(TripStatus.UNKNOWN, result.status)
    }

    @Test
    fun `petrol without a verified refill is insufficient`() {
        val v = vehicle(source = SOURCE_PETROL)
        val result = TripEstimator.estimate(
            input(v, distanceKm = 80.0, stats = stats(v)),
        ) as TripEstimateResult.Insufficient

        assertEquals(listOf("a verified full-to-full refill"), result.missing)
    }

    @Test
    fun `petrol all-time average is used when the latest stretch is missing`() {
        val v = vehicle(source = SOURCE_PETROL)
        val result = TripEstimator.estimate(
            input(v, distanceKm = 70.0, stats = stats(v, allTimeKmPerCharge = 35.0, validStretches = 4)),
        ) as TripEstimateResult.Estimate

        assertEquals(35.0, result.efficiency, 0.001)
        assertEquals("all-time average refill", result.efficiencyBasis)
    }
}
