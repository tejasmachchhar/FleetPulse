package com.fleetpulse.app.ui.screens

import com.fleetpulse.app.data.db.STATUS_OK
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.domain.EvalResult
import com.fleetpulse.app.domain.EvaluatedUsage
import com.fleetpulse.app.domain.NextEventPrediction
import com.fleetpulse.app.domain.RangeRecommendation
import com.fleetpulse.app.domain.ServiceSchedule
import com.fleetpulse.app.domain.VehicleAllTimeStats
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure presentation policy for the Home dashboard.
 *
 * Keeping the "what deserves a row" decisions here means the composable owns
 * layout only, and the rules can be unit-tested without Android. No formula is
 * duplicated: every number comes from [EvalResult].
 */
object DashboardPresentation {

    enum class Severity { CRITICAL, WARNING, INFO }

    enum class Action { REVIEW_DATA, OPEN_MAINTENANCE, LOG_ENTRY, OPEN_VEHICLE }

    data class AttentionItem(
        val severity: Severity,
        val vehicleId: String?,
        val title: String,
        val detail: String,
        val action: Action?,
        val actionLabel: String?,
    )

    private val displayDate = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)

    /** True when any record exists for the given vehicles, ignoring errors. */
    fun hasAnyUsage(usage: List<EvaluatedUsage>, vehicleIds: Set<String>): Boolean =
        usage.any { it.entry.vehicleId in vehicleIds && it.status != "ERROR" }

    fun attentionItems(
        vehicles: List<Vehicle>,
        evaluation: EvalResult,
    ): List<AttentionItem> {
        val ids = vehicles.map { it.id }.toSet()
        val items = mutableListOf<AttentionItem>()

        val flagged = evaluation.evaluatedUsage.count {
            it.entry.vehicleId in ids && it.status != STATUS_OK
        }
        if (flagged > 0) {
            items += AttentionItem(
                severity = Severity.WARNING,
                vehicleId = null,
                title = if (flagged == 1) "1 usage entry needs a check" else "$flagged usage entries need a check",
                detail = "Open the flagged entries and correct the values. Nothing is discarded automatically.",
                action = Action.REVIEW_DATA,
                actionLabel = "Review",
            )
        }

        vehicles.forEach { vehicle ->
            val reminder = evaluation.nearestReminderByVehicle[vehicle.id]
            if (reminder != null && reminder.pending &&
                (reminder.status == "Overdue" || reminder.status == "Due Soon")
            ) {
                val due = buildList {
                    reminder.entry.nextDueDate?.let { add(prettyDate(it)) }
                    reminder.entry.nextDueKm?.let { add("${fmt0(it)} km") }
                    reminder.daysLeft?.let { days ->
                        add(if (days < 0) "${-days} days overdue" else "in $days days")
                    }
                }.joinToString(" · ")
                items += AttentionItem(
                    severity = if (reminder.status == "Overdue") Severity.CRITICAL else Severity.WARNING,
                    vehicleId = vehicle.id,
                    title = if (reminder.status == "Overdue") {
                        "Service overdue · ${vehicle.name}"
                    } else {
                        "Service due soon · ${vehicle.name}"
                    },
                    detail = listOfNotNull(reminder.entry.category, due.takeIf { it.isNotBlank() })
                        .joinToString(" · "),
                    action = Action.OPEN_MAINTENANCE,
                    actionLabel = "Service",
                )
            }

            val plan = evaluation.servicePlanByVehicle[vehicle.id]
            val coveredByManual = evaluation.evaluatedMaintenance.any {
                it.pending && it.entry.vehicleId == vehicle.id &&
                    it.entry.category.equals(plan?.category ?: "", ignoreCase = true) &&
                    (it.status == "Overdue" || it.status == "Due Soon")
            }
            if (plan != null && plan.started && !coveredByManual &&
                (plan.status == "Overdue" || plan.status == "Due Soon")
            ) {
                val due = buildList {
                    plan.nextDueKm?.let { add("${fmt0(it)} km") }
                    plan.nextDueDate?.let { add(prettyDate(it.toString())) }
                    plan.daysLeft?.let { days ->
                        add(if (days < 0) "${-days} days overdue" else "in $days days")
                    }
                }.joinToString(" · ")
                items += AttentionItem(
                    severity = if (plan.status == "Overdue") Severity.CRITICAL else Severity.WARNING,
                    vehicleId = vehicle.id,
                    title = if (plan.status == "Overdue") {
                        "Service overdue · ${vehicle.name}"
                    } else {
                        "Service due soon · ${vehicle.name}"
                    },
                    detail = listOfNotNull(plan.category, due.takeIf { it.isNotBlank() })
                        .joinToString(" · "),
                    action = Action.OPEN_MAINTENANCE,
                    actionLabel = "Service",
                )
            }

            val alert = evaluation.efficiencyAlertsByVehicle[vehicle.id]
            if (alert?.triggered == true) {
                items += AttentionItem(
                    severity = Severity.WARNING,
                    vehicleId = vehicle.id,
                    title = "Mileage lower than expected · ${vehicle.name}",
                    detail = "Verified ${fmt1(alert.actualEfficiency)} ${alert.unit} vs rated " +
                        "${fmt1(alert.ratedEfficiency)} ${alert.unit}. Check tyre pressure, brakes and service.",
                    action = Action.OPEN_MAINTENANCE,
                    actionLabel = "Check",
                )
            }

            val prediction = evaluation.nextEventByVehicle[vehicle.id]
            if (prediction != null &&
                prediction.status == NextEventPrediction.Status.RELIABLE &&
                prediction.date != null
            ) {
                val noun = predictionNoun(prediction)
                items += AttentionItem(
                    severity = Severity.INFO,
                    vehicleId = vehicle.id,
                    title = "Next $noun ≈ ${prettyDate(prediction.date.toString())} · ${vehicle.name}",
                    detail = buildString {
                        append("${prediction.days} days at recent use")
                        val range = prediction.range as? RangeRecommendation.Result.Available
                        if (range != null) {
                            append(" · ≈${fmt0(range.usableRangeKm)} km usable")
                            append(" (${fmt0(range.reservedRangeKm)} km reserve held back)")
                        } else {
                            prediction.remainingRangeKm?.let { append(" · ≈${fmt0(it)} km left") }
                        }
                    },
                    action = Action.LOG_ENTRY,
                    actionLabel = "Log",
                )
            }

            if (vehicle.isElectric && (vehicle.batteryCapacity ?: 0.0) <= 0.0) {
                items += AttentionItem(
                    severity = Severity.INFO,
                    vehicleId = vehicle.id,
                    title = "Battery capacity missing · ${vehicle.name}",
                    detail = "Running cost and battery-wear estimates need the usable battery capacity.",
                    action = Action.OPEN_VEHICLE,
                    actionLabel = "Complete",
                )
            } else if (!vehicle.isElectric && (vehicle.tankCapacity ?: 0.0) <= 0.0) {
                items += AttentionItem(
                    severity = Severity.INFO,
                    vehicleId = vehicle.id,
                    title = "Tank size missing · ${vehicle.name}",
                    detail = "Add the tank capacity so remaining range can be estimated.",
                    action = Action.OPEN_VEHICLE,
                    actionLabel = "Complete",
                )
            }
        }

        return items.sortedBy { it.severity.ordinal }
    }

    /** One-line guidance shown when no verified full-to-full result exists. */
    fun mileageGuidance(vehicle: Vehicle, allTime: VehicleAllTimeStats?): String? {
        if (allTime?.latestValidMileage != null) return null
        return if (vehicle.isElectric) {
            "Log a full charge, then another full charge with the battery level. Only full-to-full charges count as verified."
        } else {
            "Log two full-tank refills. Only a full-to-full stretch counts as verified mileage."
        }
    }

    fun efficiencyUnit(vehicle: Vehicle): String = if (vehicle.isElectric) "km/charge" else "km/L"

    fun nextEventNounFor(vehicle: Vehicle): String =
        if (vehicle.energySource == SOURCE_ELECTRICITY) "charge" else "refuel"

    private fun predictionNoun(prediction: NextEventPrediction.Prediction): String =
        if (prediction.kind == NextEventPrediction.Kind.CHARGE) "charge" else "refuel"

    private fun prettyDate(iso: String): String =
        runCatching { LocalDate.parse(iso).format(displayDate) }.getOrDefault(iso)

    private fun fmt0(value: Double): String = String.format(Locale.US, "%.0f", value)

    private fun fmt1(value: Double?): String =
        value?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
}
