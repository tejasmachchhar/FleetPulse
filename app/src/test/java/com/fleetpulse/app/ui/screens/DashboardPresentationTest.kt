package com.fleetpulse.app.ui.screens

import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.domain.EfficiencyAlert
import com.fleetpulse.app.domain.EvalResult
import com.fleetpulse.app.domain.EvaluatedMaintenance
import com.fleetpulse.app.domain.EvaluatedUsage
import com.fleetpulse.app.domain.NextEventPrediction
import com.fleetpulse.app.domain.PeriodFilter
import com.fleetpulse.app.domain.VehicleAllTimeStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardPresentationTest {

    private val bounds = PeriodFilter("all", "All time", "2026-01-01", "2026-12-31")

    @Test
    fun `usage detection ignores error rows`() {
        val v = vehicle("v1")
        assertFalse(
            DashboardPresentation.hasAnyUsage(
                listOf(usage("u1", v.id, "ERROR")),
                setOf(v.id),
            ),
        )
        assertTrue(
            DashboardPresentation.hasAnyUsage(
                listOf(usage("u2", v.id, "CHECK")),
                setOf(v.id),
            ),
        )
    }

    @Test
    fun `attention puts overdue service first and includes warnings`() {
        val v = vehicle("v1", tank = 12.0)
        val reminder = maintenance(v.id, status = "Overdue", daysLeft = -3)
        val evaluation = baseEval(
            vehicles = listOf(v),
            usage = listOf(usage("u1", v.id, "CHECK")),
            maintenance = listOf(reminder),
            reminders = mapOf(v.id to reminder),
            alerts = mapOf(v.id to alert(v.id)),
        )

        val items = DashboardPresentation.attentionItems(
            vehicles = listOf(v),
            evaluation = evaluation,
        )

        assertEquals(DashboardPresentation.Severity.CRITICAL, items.first().severity)
        assertTrue(items.first().title.startsWith("Service overdue"))
        assertTrue(items.any { it.action == DashboardPresentation.Action.REVIEW_DATA })
        assertTrue(items.any { it.title.startsWith("Mileage lower than expected") })
        assertTrue(
            items.indexOfFirst { it.severity == DashboardPresentation.Severity.CRITICAL } <
                items.indexOfFirst { it.severity == DashboardPresentation.Severity.WARNING },
        )
    }

    @Test
    fun `no attention rows when there is nothing actionable`() {
        val v = vehicle("v1", electric = true, battery = 2.5)
        val evaluation = baseEval(
            vehicles = listOf(v),
            predictions = mapOf(
                v.id to unavailablePrediction(NextEventPrediction.Kind.CHARGE),
            ),
        )

        val items = DashboardPresentation.attentionItems(
            vehicles = listOf(v),
            evaluation = evaluation,
        )

        assertTrue(items.isEmpty())
    }

    @Test
    fun `unavailable predictions never become repeated attention rows`() {
        val a = vehicle("v1", tank = 12.0)
        val b = vehicle("v2", tank = 10.0)
        val evaluation = baseEval(
            vehicles = listOf(a, b),
            usage = listOf(usage("u1", a.id, "OK")),
            predictions = mapOf(
                a.id to unavailablePrediction(NextEventPrediction.Kind.REFUEL),
                b.id to unavailablePrediction(NextEventPrediction.Kind.REFUEL),
            ),
        )

        val items = DashboardPresentation.attentionItems(
            vehicles = listOf(a, b),
            evaluation = evaluation,
        )

        assertTrue(items.none { it.title.contains("not estimated") })
    }

    @Test
    fun `mileage guidance explains the next record and disappears when verified`() {
        val ev = vehicle("ev", electric = true, battery = 2.5)
        val fuel = vehicle("fuel", tank = 12.0)

        assertTrue(
            DashboardPresentation.mileageGuidance(ev, null)!!.contains("full charge"),
        )
        assertTrue(
            DashboardPresentation.mileageGuidance(fuel, null)!!.contains("full-tank"),
        )
        assertNull(DashboardPresentation.mileageGuidance(fuel, allTimeWithResult(fuel)))
    }

    // ---------------------------------------------------------------------
    // Fixtures
    // ---------------------------------------------------------------------

    private fun vehicle(
        id: String,
        electric: Boolean = false,
        battery: Double? = null,
        tank: Double? = null,
    ) = Vehicle(
        id = id,
        name = "Vehicle $id",
        type = if (electric) "Electric Bike" else "Petrol Bike",
        energySource = if (electric) SOURCE_ELECTRICITY else SOURCE_PETROL,
        batteryCapacity = battery,
        tankCapacity = tank,
        color = "#2563EB",
    )

    private fun usage(id: String, vehicleId: String, status: String) = EvaluatedUsage(
        entry = UsageEntry(
            id = id,
            date = "2026-12-01",
            vehicleId = vehicleId,
            odometer = 1_000.0,
            fillType = FILL_FULL_TANK,
        ),
        vehicleName = "Vehicle $vehicleId",
        energySource = SOURCE_PETROL,
        pctBefore = null,
        pctAfter = null,
        distance = 100.0,
        energyUsed = 5.0,
        basis = null,
        applicablePrice = null,
        totalCost = 500.0,
        stretchEfficiency = null,
        kmPerCharge = null,
        isVerifiedStretch = false,
        isPlausibleStretch = true,
        isValidForAverage = false,
        stretchDistance = null,
        stretchEnergy = null,
        stretchCost = null,
        stretchBasis = null,
        status = status,
        checkMessage = "Flagged",
        errors = emptyList(),
        checks = emptyList(),
    )

    private fun maintenance(
        vehicleId: String,
        status: String,
        daysLeft: Long?,
    ) = EvaluatedMaintenance(
        entry = MaintenanceEntry(
            id = "m-$vehicleId",
            date = "2026-11-01",
            vehicleId = vehicleId,
            odometer = 1_000.0,
            category = "Routine service",
            description = "Service",
            amount = 500.0,
            nextDueDate = "2026-12-20",
        ),
        vehicleName = "Vehicle $vehicleId",
        currentOdo = 1_000.0,
        daysLeft = daysLeft,
        kmLeft = null,
        status = status,
        pending = true,
    )

    private fun alert(vehicleId: String) = EfficiencyAlert.Result(
        vehicleId = vehicleId,
        triggered = true,
        actualEfficiency = 20.0,
        ratedEfficiency = 30.0,
        shortfallPercent = 33.3,
        thresholdPercent = 20.0,
        recordsUsed = 3,
        unit = "km/L",
        basis = "Last 3 verified stretches",
        message = "Check the vehicle.",
        canEvaluate = true,
    )

    private fun unavailablePrediction(kind: NextEventPrediction.Kind) =
        NextEventPrediction.Prediction(
            kind = kind,
            status = NextEventPrediction.Status.UNAVAILABLE,
            days = null,
            earliestDays = null,
            latestDays = null,
            date = null,
            remainingRangeKm = null,
            avgDailyKm = null,
            basis = "Unavailable",
            detail = "Needs at least 3 recent distance readings.",
        )

    private fun allTimeWithResult(vehicle: Vehicle) = VehicleAllTimeStats(
        vehicle = vehicle,
        currentOdometer = 1_000.0,
        validStretchesCount = 1,
        latestValidMileage = 42.0,
        latestValidEfficiency = 42.0,
        latestValidBasis = "Verified",
        avgLast5Mileage = 42.0,
        last5Count = 1,
        allTimeAvgKmPerCharge = 42.0,
        batteryPrice = 0.0,
        kmPerChargeUsed = 42.0,
        kmPerChargeSource = "Verified",
        maxRunningCapacityKm = 0.0,
        distanceOverBatteryLifeKm = 0.0,
        distanceConsideredKm = 0.0,
        batteryWearCostPerKm = 0.0,
    )

    private fun baseEval(
        vehicles: List<Vehicle>,
        usage: List<EvaluatedUsage> = emptyList(),
        maintenance: List<EvaluatedMaintenance> = emptyList(),
        reminders: Map<String, EvaluatedMaintenance?> = emptyMap(),
        alerts: Map<String, EfficiencyAlert.Result> = emptyMap(),
        predictions: Map<String, NextEventPrediction.Prediction> = emptyMap(),
    ) = EvalResult(
        evaluatedUsage = usage,
        evaluatedMaintenance = maintenance,
        vehicleAllTimeStats = emptyMap(),
        periodStatsByVehicle = emptyMap(),
        nearestReminderByVehicle = reminders,
        periodBounds = bounds,
        calibrationChecks = emptyList(),
        efficiencyAlertsByVehicle = alerts,
        nextEventByVehicle = predictions,
    )
}
