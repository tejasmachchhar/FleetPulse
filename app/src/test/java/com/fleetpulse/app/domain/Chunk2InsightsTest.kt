package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.BASIS_MEASURED
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.FILL_PARTIAL_REFILL
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * JVM coverage for the Chunk 2 dashboard insights: battery SoH, reserve-to-
 * reserve mileage, low-efficiency hints, next refuel/charge estimates and the
 * break-even explainer's stated formula.
 */
class Chunk2InsightsTest {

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

    private fun petrol(
        ratedKmL: Double? = null,
        id: String = "P1",
    ) = Vehicle(
        id = id,
        name = "Test Petrol",
        type = "Bike",
        energySource = SOURCE_PETROL,
        tankCapacityLiters = 11.0,
        referenceRawJson = ratedKmL?.let { reference(it) },
    )

    private fun reference(kmL: Double): String {
        val metric = JSONObject()
            .put("metric_type", "fuel_economy")
            .put("unit", "km_per_liter")
            .put("value", kmL)
            .put("source_type", "test")
            .put("source_url", "test")
        val metrics = JSONArray().put(metric)
        return JSONObject()
            .put("energy_storage", JSONObject().put("fuel_tank_liters", 11.0))
            .put("efficiency", JSONObject().put("metrics", metrics))
            .toString()
    }

    private fun state(
        vehicles: List<Vehicle>,
        usage: List<UsageEntry>,
        calibration: List<CalibrationPoint> = emptyList(),
        reserve: List<ReserveEvent> = emptyList(),
        settings: SettingsEntity = SettingsEntity(),
    ) = EngineState(
        vehicles = vehicles,
        usageEntries = usage,
        maintenanceEntries = emptyList(),
        priceHistory = emptyList(),
        calibration = calibration,
        settings = settings,
        reserveEvents = reserve,
    )

    private fun evaluate(state: EngineState) =
        CalcEngine.evaluate(state, EvalOptions(referenceDate = today))

    /* --------------------------------------------------------------------- */
    /* Battery health                                                        */
    /* --------------------------------------------------------------------- */

    @Test
    fun `wide metered charges produce a high confidence SoH estimate`() {
        // 20% → 100% (full charge) needs 3.0 × 0.89 × 0.8 = 2.136 kWh at the wall
        // for a perfect 3.0 kWh pack, so this cycle estimates 100% SoH.
        val wallKwh = 3.0 * 0.8 / 0.89
        val usage = (0 until 5).map { i ->
            UsageEntry(
                id = "c$i",
                date = "2026-11-${(i + 1).toString().padStart(2, '0')}",
                vehicleId = "E1",
                odometer = 1000.0 + i * 200,
                fillType = FILL_FULL_CHARGE,
                energyAdded = wallKwh,
                socBefore = 20.0,
            )
        }
        val estimate = evaluate(state(listOf(ev()), usage)).batteryHealthByVehicle.getValue("E1")

        assertEquals(100.0, estimate.sohPercent!!, 0.01)
        assertEquals(BatteryHealth.Confidence.HIGH, estimate.confidence)
        assertEquals(5, estimate.sessionsUsed)
        assertEquals(3.0, estimate.capacityKwh!!, 0.01)
        assertTrue(estimate.basisLabel.contains("Estimated"))
    }

    @Test
    fun `narrow charges are ignored and SoH stays unavailable`() {
        val usage = (0 until 5).map { i ->
            UsageEntry(
                id = "n$i",
                date = "2026-11-${(i + 1).toString().padStart(2, '0')}",
                vehicleId = "E1",
                odometer = 1000.0 + i * 20,
                fillType = FILL_FULL_CHARGE,
                energyAdded = 1.0,
                socBefore = 70.0,
            )
        }
        val estimate = evaluate(state(listOf(ev()), usage)).batteryHealthByVehicle.getValue("E1")

        assertNull(estimate.sohPercent)
        assertEquals(BatteryHealth.Confidence.INSUFFICIENT, estimate.confidence)
        assertEquals(0, estimate.sessionsUsed)
        assertTrue(estimate.explanation.contains("wide metered charge"))
    }

    @Test
    fun `voltage and OCV cannot fabricate a health percentage`() {
        val calibration = listOf(
            CalibrationPoint(id = "c1", vehicleId = "E1", voltage = 40.0, percent = 0.0),
            CalibrationPoint(id = "c2", vehicleId = "E1", voltage = 60.0, percent = 100.0),
        )
        val usage = listOf(
            UsageEntry(
                id = "v1",
                date = "2026-11-01",
                vehicleId = "E1",
                odometer = 1000.0,
                fillType = FILL_FULL_CHARGE,
                voltsBefore = 45.0,
                voltsAfter = 60.0,
            ),
        )
        val estimate = evaluate(state(listOf(ev()), usage, calibration))
            .batteryHealthByVehicle.getValue("E1")

        assertNull(estimate.sohPercent)
        assertEquals(BatteryHealth.Confidence.INSUFFICIENT, estimate.confidence)
        assertEquals(1, estimate.voltageOnlySessions)
        assertTrue(estimate.explanation.contains("cannot measure capacity"))
    }

    @Test
    fun `calibration timestamp is reported honestly`() {
        val calibration = listOf(
            CalibrationPoint(
                id = "c1", vehicleId = "E1", voltage = 40.0, percent = 0.0,
                recordedAt = 1_700_000_000_000,
            ),
            CalibrationPoint(
                id = "c2", vehicleId = "E1", voltage = 60.0, percent = 100.0,
                recordedAt = 1_710_000_000_000,
            ),
        )
        val estimate = evaluate(state(listOf(ev()), emptyList(), calibration))
            .batteryHealthByVehicle.getValue("E1")

        assertEquals(1_710_000_000_000, estimate.lastCalibratedAt)
    }

    /* --------------------------------------------------------------------- */
    /* Reserve-to-reserve                                                    */
    /* --------------------------------------------------------------------- */

    private fun reserveState(): EngineState {
        val usage = listOf(
            UsageEntry("f1", "2026-11-01", "P1", 0.0, FILL_FULL_TANK, 5.0, unitPrice = 100.0),
            UsageEntry("f2", "2026-11-03", "P1", 300.0, FILL_FULL_TANK, 4.0, unitPrice = 100.0),
            UsageEntry("f3", "2026-11-08", "P1", 500.0, FILL_FULL_TANK, 5.0, unitPrice = 100.0),
        )
        val reserve = listOf(
            ReserveEvent("r1", "P1", "2026-11-01", 0.0),
            ReserveEvent("r2", "P1", "2026-11-10", 400.0),
        )
        return state(
            listOf(petrol()),
            usage,
            reserve = reserve,
            settings = SettingsEntity(maxPlausibleDistance = 600.0),
        )
    }

    @Test
    fun `reserve to reserve uses only refills between its own readings`() {
        val eval = evaluate(reserveState())
        val summary = eval.reserveByVehicle.getValue("P1")

        assertEquals(ReserveMileage.State.AVAILABLE, summary.state)
        assertEquals(400.0, summary.distanceKm, 1e-9)
        assertEquals(9.0, summary.fuelLiters, 1e-9)
        assertEquals(400.0 / 9.0, summary.efficiencyKmL!!, 1e-9)
        assertEquals(1, summary.validIntervals)
    }

    @Test
    fun `reserve data never changes verified full-to-full totals`() {
        val withReserve = evaluate(reserveState())
        val withoutReserve = evaluate(reserveState().copy(reserveEvents = emptyList()))

        val a = withReserve.periodStatsByVehicle.getValue("P1")
        val b = withoutReserve.periodStatsByVehicle.getValue("P1")
        assertEquals(b.verifiedDistance, a.verifiedDistance, 1e-9)
        assertEquals(b.verifiedEnergy, a.verifiedEnergy, 1e-9)
        assertEquals(b.verifiedEfficiency!!, a.verifiedEfficiency!!, 1e-9)
        assertEquals(500.0, a.verifiedDistance, 1e-9)
        assertEquals(500.0 / 9.0, a.verifiedEfficiency!!, 1e-9)
        assertEquals(400.0 / 9.0, a.reserveEfficiency!!, 1e-9)
        // A verified basis always wins for per-km cost.
        assertEquals(a.verifiedEnergyCostPerKm!!, a.energyCostPerKmUsed!!, 1e-9)
    }

    @Test
    fun `reserve is only a fallback when no verified interval exists`() {
        val usage = listOf(
            UsageEntry("p1", "2026-11-01", "P1", 100.0, FILL_PARTIAL_REFILL, 2.0, unitPrice = 100.0),
            UsageEntry("p2", "2026-11-05", "P1", 300.0, FILL_PARTIAL_REFILL, 2.0, unitPrice = 100.0),
        )
        val reserve = listOf(
            ReserveEvent("r1", "P1", "2026-11-02", 100.0),
            ReserveEvent("r2", "P1", "2026-11-10", 300.0),
        )
        val stats = evaluate(state(listOf(petrol()), usage, reserve = reserve))
            .periodStatsByVehicle.getValue("P1")

        assertNull(stats.verifiedEfficiency)
        assertEquals(1.0, stats.reserveCostPerKm!!, 1e-9)
        assertEquals(stats.reserveCostPerKm!!, stats.energyCostPerKmUsed!!, 1e-9)
    }

    @Test
    fun `one reserve reading is not enough for an estimate`() {
        val summary = ReserveMileage.evaluate(
            petrol(),
            listOf(ReserveEvent("r1", "P1", "2026-11-01", 100.0)),
            emptyList(),
        )
        assertEquals(ReserveMileage.State.NEEDS_MORE_EVENTS, summary.state)
        assertFalse(summary.hasEstimate)
        assertNull(summary.efficiencyKmL)
    }

    /* --------------------------------------------------------------------- */
    /* Low-efficiency hint                                                   */
    /* --------------------------------------------------------------------- */

    private fun alertState(stretchKm: Double, stretches: Int): EngineState {
        val usage = mutableListOf(
            UsageEntry("a0", "2026-01-01", "P1", 0.0, FILL_FULL_TANK, 5.0),
        )
        for (i in 1..stretches) {
            usage += UsageEntry(
                "a$i",
                "2026-01-${(i * 3).toString().padStart(2, '0')}",
                "P1",
                i * stretchKm,
                FILL_FULL_TANK,
                5.0,
            )
        }
        return state(listOf(petrol(ratedKmL = 50.0)), usage)
    }

    @Test
    fun `three consistently low verified stretches raise an inspection hint`() {
        val result = evaluate(alertState(stretchKm = 150.0, stretches = 3))
            .efficiencyAlertsByVehicle.getValue("P1")

        assertTrue(result.triggered)
        assertEquals(30.0, result.actualEfficiency!!, 1e-9)
        assertEquals(40.0, result.shortfallPercent!!, 1e-9)
        assertEquals(3, result.recordsUsed)
        assertTrue(result.message.contains("real-world mileage varies"))
        assertTrue(result.message.contains("not proof that a service is required"))
    }

    @Test
    fun `shortfall within the threshold does not raise a hint`() {
        val result = evaluate(alertState(stretchKm = 225.0, stretches = 3))
            .efficiencyAlertsByVehicle.getValue("P1")

        assertFalse(result.triggered)
        assertEquals(10.0, result.shortfallPercent!!, 1e-9)
    }

    @Test
    fun `insufficient verified stretches cannot trigger a hint`() {
        val result = evaluate(alertState(stretchKm = 100.0, stretches = 2))
            .efficiencyAlertsByVehicle.getValue("P1")

        assertFalse(result.triggered)
        assertFalse(result.canEvaluate)
        assertEquals(2, result.recordsUsed)
        assertTrue(result.message.contains("No warning is raised on partial data"))
    }

    /* --------------------------------------------------------------------- */
    /* Next refuel / charge                                                  */
    /* --------------------------------------------------------------------- */

    private fun regularEvUsage(): List<UsageEntry> = (0 until 12).map { i ->
        UsageEntry(
            id = "e$i",
            date = LocalDate.parse("2026-09-20").plusDays((i * 5).toLong()).toString(),
            vehicleId = "E1",
            odometer = 1000.0 + i * 30,
            fillType = FILL_FULL_CHARGE,
            energyAdded = 3.0,
        )
    }

    @Test
    fun `regular recent usage yields a reliable estimated charge date`() {
        val prediction = evaluate(state(listOf(ev()), regularEvUsage()))
            .nextEventByVehicle.getValue("E1")

        assertTrue(prediction.available)
        assertEquals(NextEventPrediction.Status.RELIABLE, prediction.status)
        assertNotNull(prediction.date)
        assertTrue(prediction.days!! > 0)
        assertEquals(6.6, prediction.avgDailyKm!!, 1e-9)
    }

    @Test
    fun `too few recent readings yield no date`() {
        val usage = regularEvUsage().take(2)
        val prediction = evaluate(state(listOf(ev()), usage))
            .nextEventByVehicle.getValue("E1")

        assertEquals(NextEventPrediction.Status.UNAVAILABLE, prediction.status)
        assertNull(prediction.date)
        assertTrue(prediction.detail.contains("at least 3"))
    }

    @Test
    fun `stale logs are not projected into a precise date`() {
        val usage = regularEvUsage().map { it.copy(date = LocalDate.parse(it.date).minusDays(25).toString()) }
        val prediction = evaluate(state(listOf(ev()), usage))
            .nextEventByVehicle.getValue("E1")

        assertEquals(NextEventPrediction.Status.UNAVAILABLE, prediction.status)
        assertNull(prediction.date)
        assertTrue(prediction.detail.contains("days old"))
    }

    /* --------------------------------------------------------------------- */
    /* Break-even explainer                                                  */
    /* --------------------------------------------------------------------- */

    @Test
    fun `explainer fields reconcile with the stated formula`() {
        val vehicle = Vehicle(
            id = "B1",
            name = "BEP EV",
            type = "Electric Bike",
            energySource = SOURCE_ELECTRICITY,
            batteryCapacity = 4.0,
            ratedKmPerCharge = 100.0,
            acquisitionPriceInr = 60_000.0,
            comparablePetrolKmL = 40.0,
        )
        val stats = VehicleAllTimeStats(
            vehicle = vehicle,
            currentOdometer = 0.0,
            validStretchesCount = 0,
            latestValidMileage = null,
            latestValidEfficiency = null,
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
            actualDailyAvgKm = 20.0,
            actualDailyDistanceKm = 200.0,
            actualDailySpanDays = 10,
        )
        val result = CalcEngine.breakEvenPlan(
            vehicle = vehicle,
            allTime = stats,
            electricityPrice = 10.0,
            petrolPrice = 100.0,
        )
        val plan = (result as BreakEvenResult.Plan).plan

        assertEquals(plan.petrolCostPerKm - plan.evCostPerKm, plan.savingsPerKm, 1e-9)
        assertEquals(plan.evVehicleCost / plan.savingsPerKm, plan.bepDistanceKm, 1e-6)
        assertEquals(
            plan.evVehicleCost / (plan.savingsPerKm * plan.actualDailyAvgKm),
            plan.paybackDays,
            1e-6,
        )
        assertTrue(plan.evCostPerKm > 0)
        assertTrue(plan.petrolCostPerKm > plan.evCostPerKm)
    }

    /* --------------------------------------------------------------------- */
    /* Reactive derivation                                                   */
    /* --------------------------------------------------------------------- */

    @Test
    fun `derived insights recompute when a valid charge is added`() {
        val first = evaluate(state(listOf(ev()), regularEvUsage().take(3)))
            .nextEventByVehicle.getValue("E1")
        val second = evaluate(state(listOf(ev()), regularEvUsage()))
            .nextEventByVehicle.getValue("E1")

        assertNotNull(first)
        assertNotNull(second)
        assertTrue(
            "A new emission must change the derived estimate",
            first.days != second.days || first.avgDailyKm != second.avgDailyKm,
        )
    }

    @Test
    fun `measured charges are tagged so SoH never mixes estimated bases`() {
        val usage = listOf(
            UsageEntry(
                id = "m1", date = "2026-11-01", vehicleId = "E1", odometer = 1000.0,
                fillType = FILL_FULL_CHARGE, energyAdded = 2.5, socBefore = 20.0,
            ),
        )
        val row = evaluate(state(listOf(ev()), usage)).evaluatedUsage.first()
        assertEquals(BASIS_MEASURED, row.basis)
    }
}
