package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.FILL_PARTIAL_CHARGE
import com.fleetpulse.app.data.db.FILL_PARTIAL_REFILL
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.roundToInt

class RangeRecommendationTest {

    private val today = LocalDate.parse("2026-11-17")

    private fun ev(
        id: String = "E1",
        capacity: Double? = 3.0,
        ratedRange: Double? = 100.0,
    ) = Vehicle(
        id = id,
        name = "Test EV",
        type = "Electric Bike",
        energySource = SOURCE_ELECTRICITY,
        batteryCapacity = capacity,
        ratedKmPerCharge = ratedRange,
        batteryRate = 20_000.0,
        chargeCycles = 1_000,
        batteryLifeYears = 5.0,
        dailyKmPlan = 30.0,
    )

    private fun petrol() = Vehicle(
        id = "P1",
        name = "Test Petrol",
        type = "Bike",
        energySource = SOURCE_PETROL,
        tankCapacityLiters = 10.0,
    )

    private fun state(
        vehicles: List<Vehicle>,
        usage: List<UsageEntry>,
        calibration: List<CalibrationPoint> = emptyList(),
        settings: SettingsEntity = SettingsEntity(),
    ) = EngineState(
        vehicles = vehicles,
        usageEntries = usage,
        maintenanceEntries = emptyList(),
        priceHistory = emptyList(),
        calibration = calibration,
        settings = settings,
    )

    private fun evaluate(state: EngineState) =
        CalcEngine.evaluate(state, EvalOptions(referenceDate = today))

    @Test
    fun `default reserve is 15 percent and exact reserve math applies once`() {
        assertEquals(15.0, SettingsEntity().reservePercent, 0.0)
        assertEquals(15.0, RangeRecommendation.DEFAULT_RESERVE_PERCENT, 0.0)

        val result = RangeRecommendation.compute(
            kind = NextEventPrediction.Kind.CHARGE,
            fullRangeKm = 240.0,
            remainingRangeKm = 120.0,
            reservePercent = 15.0,
            currentOdometerKm = 1_000.0,
            usedRatedEfficiency = false,
            estimatedLevel = false,
            basis = "test",
        ) as RangeRecommendation.Result.Available

        assertEquals(240.0, result.fullRangeKm, 1e-9)
        assertEquals(120.0, result.remainingRangeKm, 1e-9)
        assertEquals(18.0, result.reservedRangeKm, 1e-9)
        assertEquals(102.0, result.usableRangeKm, 1e-9)
        assertEquals(1_102.0, result.recommendedOdometerKm!!, 1e-9)
        assertEquals(result.remainingRangeKm, result.reservedRangeKm + result.usableRangeKm, 1e-9)
        // 15% was subtracted exactly once, not twice.
        assertEquals(result.remainingRangeKm * 0.85, result.usableRangeKm, 1e-9)
    }

    @Test
    fun `reserve is validated and clamped to zero through fifty percent`() {
        assertEquals(15.0, RangeRecommendation.sanitizeReservePercent(Double.NaN), 0.0)
        assertEquals(0.0, RangeRecommendation.sanitizeReservePercent(-10.0), 0.0)
        assertEquals(50.0, RangeRecommendation.sanitizeReservePercent(90.0), 0.0)
        assertEquals(0.0, RangeRecommendation.reserveFraction(0.0), 0.0)
        assertEquals(0.5, RangeRecommendation.reserveFraction(50.0), 0.0)
    }

    @Test
    fun `invalid range inputs do not invent a recommendation`() {
        val zero = RangeRecommendation.compute(
            kind = NextEventPrediction.Kind.CHARGE,
            fullRangeKm = 0.0,
            remainingRangeKm = 0.0,
            reservePercent = 15.0,
            currentOdometerKm = 1_000.0,
            usedRatedEfficiency = false,
            estimatedLevel = false,
            basis = "test",
        )
        assertTrue(zero is RangeRecommendation.Result.Unavailable)

        val noData = evaluate(state(listOf(ev()), emptyList()))
            .rangeByVehicle.getValue("E1")
        val unavailable = noData as RangeRecommendation.Result.Unavailable
        assertTrue(unavailable.reason.contains("Battery %") || unavailable.reason.contains("No recent"))
        assertEquals(15.0, unavailable.reservePercent, 0.0)
    }

    @Test
    fun `ev range uses recent verified efficiency and reliable battery health once`() {
        // 80% SoH pack: 2.4 kWh actual capacity. A 20->100% metered charge
        // needs 2.4 × 0.8 ÷ 0.89 wall kWh. Five identical wide charges give a
        // HIGH-confidence 80% health estimate.
        val wallKwh = 2.4 * 0.8 / 0.89
        val usage = (0 until 5).map { i ->
            UsageEntry(
                id = "c$i",
                date = "2026-11-${(i + 1).toString().padStart(2, '0')}",
                vehicleId = "E1",
                odometer = 1_000.0 + i * 80.0,
                fillType = FILL_FULL_CHARGE,
                energyAdded = wallKwh,
                socBefore = 20.0,
            )
        }

        val eval = evaluate(state(listOf(ev()), usage))
        val health = eval.batteryHealthByVehicle.getValue("E1")
        assertEquals(80.0, health.sohPercent!!, 0.01)

        val range = eval.rangeByVehicle.getValue("E1") as RangeRecommendation.Result.Available
        // Raw verified stretch is 125 km at nominal capacity; 80% health makes
        // the real full-battery range 100 km, applied once.
        assertEquals(100.0, range.fullRangeKm, 0.05)
        assertEquals(100.0, range.remainingRangeKm, 0.05)
        assertEquals(15.0, range.reservedRangeKm, 0.05)
        assertEquals(85.0, range.usableRangeKm, 0.05)
        assertEquals(1_320.0, range.currentOdometerKm!!, 0.05)
        assertEquals(1_405.0, range.recommendedOdometerKm!!, 0.05)
        assertFalse(range.usedRatedEfficiency)
        assertTrue(range.basis.contains("80%"))
        assertTrue(range.basis.contains("estimate, not a guarantee"))
    }

    @Test
    fun `ev range falls back to calibrated voltage and marks it estimated`() {
        val calibration = listOf(
            CalibrationPoint(id = "c1", vehicleId = "E1", voltage = 42.0, percent = 0.0),
            CalibrationPoint(id = "c2", vehicleId = "E1", voltage = 54.0, percent = 100.0),
        )
        val usage = listOf(
            UsageEntry(
                id = "u1",
                date = "2026-11-10",
                vehicleId = "E1",
                odometer = 1_000.0,
                fillType = FILL_PARTIAL_CHARGE,
                energyAdded = 1.5,
                voltsAfter = 51.0,
            ),
        )
        val range = evaluate(state(listOf(ev()), usage, calibration))
            .rangeByVehicle.getValue("E1") as RangeRecommendation.Result.Available

        assertEquals(100.0, range.fullRangeKm, 0.01)
        assertEquals(75.0, range.remainingRangeKm, 0.01)
        assertEquals(11.25, range.reservedRangeKm, 0.01)
        assertEquals(63.75, range.usableRangeKm, 0.01)
        assertEquals(1_063.75, range.recommendedOdometerKm!!, 0.01)
        assertTrue(range.estimatedLevel)
        assertTrue(range.usedRatedEfficiency)
        assertTrue(range.basis.contains("calibrated 51.0 V"))
    }

    @Test
    fun `ev range without a battery percentage or usable calibration is unavailable`() {
        val usage = listOf(
            UsageEntry(
                id = "u1",
                date = "2026-11-10",
                vehicleId = "E1",
                odometer = 1_000.0,
                fillType = FILL_PARTIAL_CHARGE,
                energyAdded = 1.5,
                voltsAfter = 51.0,
            ),
        )
        val range = evaluate(state(listOf(ev()), usage)).rangeByVehicle.getValue("E1")
        assertTrue(range is RangeRecommendation.Result.Unavailable)
        assertTrue((range as RangeRecommendation.Result.Unavailable).reason.contains("No recent"))
    }

    @Test
    fun `ice range estimates fuel from last full tank plus partial refills`() {
        val usage = listOf(
            UsageEntry("f1", "2026-11-01", "P1", 1_000.0, FILL_FULL_TANK, 8.0),
            UsageEntry("f2", "2026-11-05", "P1", 1_400.0, FILL_FULL_TANK, 8.0),
            UsageEntry("f3", "2026-11-10", "P1", 1_500.0, FILL_PARTIAL_REFILL, 2.0),
        )
        val settings = SettingsEntity(maxPlausibleDistance = 600.0, reservePercent = 15.0)
        val range = evaluate(state(listOf(petrol()), usage, settings = settings))
            .rangeByVehicle.getValue("P1") as RangeRecommendation.Result.Available

        // 400 km on 8 L closed a 50 km/L stretch, so a 10 L tank holds 500 km.
        // Since the last full tank, 100 km consumed 2 L and the partial refill
        // added 2 L -> 10 L left.
        assertEquals(500.0, range.fullRangeKm, 1e-6)
        assertEquals(500.0, range.remainingRangeKm, 1e-6)
        assertEquals(75.0, range.reservedRangeKm, 1e-6)
        assertEquals(425.0, range.usableRangeKm, 1e-6)
        assertEquals(1_500.0, range.currentOdometerKm!!, 1e-6)
        assertEquals(1_925.0, range.recommendedOdometerKm!!, 1e-6)
        assertFalse(range.usedRatedEfficiency)
        assertTrue(range.basis.contains("partial refills"))
        assertTrue(range.kind == NextEventPrediction.Kind.REFUEL)
    }

    @Test
    fun `next event uses usable range without subtracting reserve twice`() {
        val regular = (0 until 12).map { i ->
            UsageEntry(
                id = "e$i",
                date = LocalDate.parse("2026-09-20").plusDays((i * 5).toLong()).toString(),
                vehicleId = "E1",
                odometer = 1_000.0 + i * 30.0,
                fillType = FILL_FULL_CHARGE,
                energyAdded = 1.0,
            )
        }
        val eval = evaluate(state(listOf(ev()), regular, settings = SettingsEntity(reservePercent = 15.0)))
        val prediction = eval.nextEventByVehicle.getValue("E1")
        val range = prediction.range as RangeRecommendation.Result.Available

        assertEquals(NextEventPrediction.Status.RELIABLE, prediction.status)
        assertEquals(range.remainingRangeKm, prediction.remainingRangeKm!!, 1e-9)
        assertEquals(range.remainingRangeKm * 0.15, range.reservedRangeKm, 1e-9)
        assertTrue(range.usableRangeKm < range.remainingRangeKm)
        assertNotNull(prediction.days)
        val expectedDays = (range.usableRangeKm / prediction.avgDailyKm!!).roundToInt()
        assertEquals(expectedDays, prediction.days)
        val doubleSubtractedDays = (range.usableRangeKm * 0.85 / prediction.avgDailyKm).roundToInt()
        assertTrue(
            "Reserve must not be applied a second time " +
                "(remaining=${range.remainingRangeKm}, usable=${range.usableRangeKm}, " +
                "avgDaily=${prediction.avgDailyKm}, days=${prediction.days}, double=$doubleSubtractedDays)",
            prediction.days!! > doubleSubtractedDays,
        )
        assertTrue(prediction.detail.contains("usable range"))
        assertTrue(prediction.detail.contains("Reserve 15%"))

        val noReserve = evaluate(state(listOf(ev()), regular, settings = SettingsEntity(reservePercent = 0.0)))
            .nextEventByVehicle.getValue("E1")
        assertTrue(noReserve.days!! > prediction.days!!)
        assertEquals(0.0, (noReserve.range as RangeRecommendation.Result.Available).reservedRangeKm, 0.0)

        val fifty = evaluate(state(listOf(ev()), regular, settings = SettingsEntity(reservePercent = 50.0)))
            .nextEventByVehicle.getValue("E1")
        val fiftyRange = fifty.range as RangeRecommendation.Result.Available
        assertEquals(fiftyRange.remainingRangeKm * 0.5, fiftyRange.usableRangeKm, 1e-9)
        assertTrue(fifty.days!! < prediction.days!!)
    }

    @Test
    fun `shared model matches calc engine range and prediction`() {
        val regular = (0 until 12).map { i ->
            UsageEntry(
                id = "e$i",
                date = LocalDate.parse("2026-09-20").plusDays((i * 5).toLong()).toString(),
                vehicleId = "E1",
                odometer = 1_000.0 + i * 30.0,
                fillType = FILL_FULL_CHARGE,
                energyAdded = 3.0,
            )
        }
        val vehicle = ev()
        val settings = SettingsEntity(reservePercent = 25.0)
        val eval = evaluate(state(listOf(vehicle), regular, settings = settings))
        val computed = eval.rangeByVehicle.getValue("E1")
        val direct = RangeRecommendation.evaluate(
            vehicle = vehicle,
            allTime = eval.vehicleAllTimeStats["E1"],
            usage = eval.evaluatedUsage,
            today = today,
            reservePercent = settings.reservePercent,
            calibration = emptyList(),
            batteryHealth = eval.batteryHealthByVehicle["E1"],
        )
        assertEquals(computed, direct)
        assertEquals(computed, eval.nextEventByVehicle.getValue("E1").range)
        assertEquals(25.0, (computed as RangeRecommendation.Result.Available).reservePercent, 0.0)
    }

    @Test
    fun `trip estimate compares usable energy and exposes shared range fields`() {
        val vehicle = Vehicle(
            id = "v1",
            name = "Test",
            type = "Two-Wheeler",
            energySource = SOURCE_ELECTRICITY,
            batteryCapacity = 2.0,
        )
        val stats = VehicleAllTimeStats(
            vehicle = vehicle,
            currentOdometer = 1_000.0,
            validStretchesCount = 1,
            latestValidMileage = null,
            latestValidEfficiency = 30.0,
            latestValidBasis = null,
            avgLast5Mileage = null,
            last5Count = 0,
            allTimeAvgKmPerCharge = null,
            batteryPrice = 0.0,
            kmPerChargeUsed = 0.0,
            kmPerChargeSource = "",
            maxRunningCapacityKm = 0.0,
            distanceOverBatteryLifeKm = 0.0,
            distanceConsideredKm = 0.0,
            batteryWearCostPerKm = 0.0,
        )
        val curve = listOf(
            CalibrationPoint(id = "c1", vehicleId = "v1", voltage = 42.0, percent = 0.0),
            CalibrationPoint(id = "c2", vehicleId = "v1", voltage = 54.0, percent = 100.0),
        )
        fun estimate(distance: Double, reserve: Double = 15.0) = TripEstimator.estimate(
            TripEstimateInputs(
                vehicle = vehicle,
                distanceKm = distance,
                currentVoltage = 48.0,
                calibration = curve,
                allTimeStats = stats,
                priceHistory = emptyList(),
                date = "2026-11-17",
                chargerEfficiencyPercent = 89.0,
                reservePercent = reserve,
            ),
        ) as TripEstimateResult.Estimate

        val full = 2.0 * 30.0 / 0.89
        val remaining = full * 0.5
        val reserved = remaining * 0.15
        val usable = remaining - reserved

        val withReserve = estimate(30.0)
        assertEquals(full, withReserve.fullRangeKm!!, 1e-6)
        assertEquals(TripStatus.CHARGE_NEEDED, withReserve.status)
        val range = withReserve.range as RangeRecommendation.Result.Available
        assertEquals(full, range.fullRangeKm, 1e-6)
        assertEquals(remaining, range.remainingRangeKm, 1e-6)
        assertEquals(reserved, range.reservedRangeKm, 1e-6)
        assertEquals(usable, range.usableRangeKm, 1e-6)
        assertEquals(1_000.0 + usable, range.recommendedOdometerKm!!, 1e-6)
        assertTrue(withReserve.assumptions.any { it.contains("15% reserve") })
        assertTrue(withReserve.assumptions.any { it.contains("usable energy") })

        val withoutReserve = estimate(30.0, reserve = 0.0)
        assertEquals(TripStatus.ENOUGH_CHARGE, withoutReserve.status)
        val noReserveRange = withoutReserve.range as RangeRecommendation.Result.Available
        assertEquals(0.0, noReserveRange.reservedRangeKm, 0.0)
        assertEquals(remaining, noReserveRange.usableRangeKm, 1e-6)
    }

    @Test
    fun `trip estimate uses reliable battery health and clamps nasty reserve values`() {
        val vehicle = Vehicle(
            id = "v1",
            name = "Test",
            type = "Two-Wheeler",
            energySource = SOURCE_ELECTRICITY,
            batteryCapacity = 2.0,
        )
        val stats = VehicleAllTimeStats(
            vehicle = vehicle,
            currentOdometer = 0.0,
            validStretchesCount = 1,
            latestValidMileage = null,
            latestValidEfficiency = 30.0,
            latestValidBasis = null,
            avgLast5Mileage = null,
            last5Count = 0,
            allTimeAvgKmPerCharge = null,
            batteryPrice = 0.0,
            kmPerChargeUsed = 0.0,
            kmPerChargeSource = "",
            maxRunningCapacityKm = 0.0,
            distanceOverBatteryLifeKm = 0.0,
            distanceConsideredKm = 0.0,
            batteryWearCostPerKm = 0.0,
        )
        val health = BatteryHealth.Estimate(
            vehicleId = "v1",
            sohPercent = 80.0,
            confidence = BatteryHealth.Confidence.HIGH,
            sessionsUsed = 5,
            capacityKwh = 1.6,
            ratedCapacityKwh = 2.0,
            spreadPercentagePoints = 1.0,
            lastCalibratedAt = null,
            rangeRetentionPercent = null,
            voltageOnlySessions = 0,
            explanation = "test",
            basisLabel = "Estimated",
        )
        val curve = listOf(
            CalibrationPoint(id = "c1", vehicleId = "v1", voltage = 42.0, percent = 0.0),
            CalibrationPoint(id = "c2", vehicleId = "v1", voltage = 54.0, percent = 100.0),
        )
        val result = TripEstimator.estimate(
            TripEstimateInputs(
                vehicle = vehicle,
                distanceKm = 10.0,
                currentVoltage = 48.0,
                calibration = curve,
                allTimeStats = stats,
                priceHistory = emptyList(),
                date = "2026-11-17",
                chargerEfficiencyPercent = 89.0,
                reservePercent = 999.0,
                batteryHealth = health,
            ),
        ) as TripEstimateResult.Estimate

        assertEquals(50.0, result.reservePercent, 0.0)
        val range = result.range as RangeRecommendation.Result.Available
        assertEquals(50.0, range.reservePercent, 0.0)
        assertEquals(1.6 * 30.0 / 0.89, range.fullRangeKm, 1e-6)
        assertEquals(range.remainingRangeKm * 0.5, range.usableRangeKm, 1e-6)
        assertNotNull(result.range)
    }
}
