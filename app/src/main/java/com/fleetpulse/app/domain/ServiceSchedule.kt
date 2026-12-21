package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.MaintenanceSchedule
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.Vehicle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** A service interval published by the reference database or set by the user. */
data class ServiceInterval(
    val everyKm: Double? = null,
    val everyHours: Double? = null,
    val everyDays: Int? = null,
    val everyMonths: Int? = null,
    val summary: String? = null,
    val conversionNote: String? = null,
) {
    val hasDistance: Boolean get() = (everyKm ?: 0.0) > 0
    val hasHours: Boolean get() = (everyHours ?: 0.0) > 0
    val hasDays: Boolean get() = (everyDays ?: 0) > 0
    val hasMonths: Boolean get() = (everyMonths ?: 0) > 0
    val hasTime: Boolean get() = hasDays || hasMonths
    val isEmpty: Boolean get() = !hasDistance && !hasHours && !hasTime

    val label: String
        get() = buildList {
            everyKm?.takeIf { it > 0 }?.let { add("Every ${num(it)} km") }
            everyHours?.takeIf { it > 0 }?.let { add("Every ${num(it)} h") }
            everyDays?.takeIf { it > 0 }?.let { add("Every $it days") }
            everyMonths?.takeIf { it > 0 }?.let { add("$it months") }
        }.joinToString(" / ").ifBlank { "Not published" }

    companion object {
        private fun num(value: Double): String =
            if (value == kotlin.math.floor(value)) value.toLong().toString()
            else "%.1f".format(Locale.US, value)
    }
}

/**
 * Derives the next service due point for one vehicle.
 *
 * The interval comes from the user's saved schedule when one exists, otherwise
 * from the vehicle's own reference record. The baseline is the latest service
 * record in the bound category (or a user-set baseline). Nothing is assumed:
 * without an interval or a baseline the plan explains what is missing instead
 * of inventing a due date.
 */
object ServiceSchedule {

    const val CATEGORY_OIL = "Oil Change"
    const val CATEGORY_ROUTINE = "Routine service"

    const val STATUS_OVERDUE = "Overdue"
    const val STATUS_DUE_SOON = "Due Soon"
    const val STATUS_OK = "OK"

    data class Plan(
        val vehicleId: String,
        val vehicleName: String,
        val category: String,
        val interval: ServiceInterval?,
        val intervalSource: String,
        val baselineDate: LocalDate?,
        val baselineOdometer: Double?,
        val nextDueDate: LocalDate?,
        val nextDueKm: Double?,
        val nextDueHours: Double?,
        val daysLeft: Long?,
        val kmLeft: Double?,
        val hoursLeft: Double?,
        val status: String,
        val started: Boolean,
        val unavailableReason: String?,
        /** True when the user saved an interval that differs from the reference. */
        val isUserSchedule: Boolean,
    ) {
        /** A live reminder that deserves attention (or will soon). */
        val trackable: Boolean get() = started && (daysLeft != null || kmLeft != null || hoursLeft != null)

        fun nextAfter(date: LocalDate, odometer: Double?, hours: Double?): CompletionNext {
            val interval = interval ?: return CompletionNext()
            return CompletionNext(
                date = when {
                    interval.hasDays -> date.plusDays(interval.everyDays!!.toLong())
                    interval.hasMonths -> date.plusMonths(interval.everyMonths!!.toLong())
                    else -> null
                },
                odometerKm = interval.everyKm?.let { km -> odometer?.let { it + km } },
                odometerHours = interval.everyHours?.let { h -> hours?.let { it + h } },
            )
        }
    }

    data class CompletionNext(
        val date: LocalDate? = null,
        val odometerKm: Double? = null,
        val odometerHours: Double? = null,
    )

    fun plan(
        vehicle: Vehicle,
        schedule: MaintenanceSchedule?,
        entries: List<MaintenanceEntry>,
        currentOdometer: Double?,
        currentHours: Double? = null,
        settings: SettingsEntity,
        today: LocalDate = LocalDate.now(),
    ): Plan {
        val referenceInterval = ReferenceSpecs.interval(vehicle)
        val category = schedule?.category?.takeIf { it.isNotBlank() }
            ?: ReferenceSpecs.suggestedCategory(vehicle)
        val interval = if (schedule != null) {
            ServiceInterval(
                everyKm = schedule.everyKm,
                everyDays = schedule.everyDays,
                everyMonths = schedule.everyMonths,
                summary = referenceInterval?.summary,
            )
        } else {
            referenceInterval
        }
        val intervalSource = if (schedule != null) "Your interval" else "Reference database"

        val latest = entries
            .filter { it.vehicleId == vehicle.id && it.category.equals(category, ignoreCase = true) }
            .maxWithOrNull(compareBy({ it.date }, { it.createdAt }))

        val baselineDate = schedule?.baselineDate?.let(::parseDate) ?: latest?.let { parseDate(it.date) }
        val baselineOdometer = schedule?.baselineOdometer ?: latest?.odometer

        if (interval == null || interval.isEmpty) {
            return missing(
                vehicle, category, intervalSource, baselineDate, baselineOdometer,
                "This vehicle has no service interval in the reference database. Set one to start reminders.",
            )
        }
        if ((interval.hasDistance || interval.hasHours) && baselineOdometer == null) {
            return missing(
                vehicle, category, intervalSource, baselineDate, null,
                "No service odometer yet for $category. Log the last service or set a starting odometer.",
            )
        }
        if (interval.hasTime && baselineDate == null) {
            return missing(
                vehicle, category, intervalSource, null, baselineOdometer,
                "No service date yet for $category. Log the last service or set a starting date.",
            )
        }

        val nextDate = baselineDate?.let { base ->
            when {
                interval.hasDays -> base.plusDays(interval.everyDays!!.toLong())
                interval.hasMonths -> base.plusMonths(interval.everyMonths!!.toLong())
                else -> null
            }
        }
        val nextKm = baselineOdometer?.let { base -> interval.everyKm?.let { base + it } }
        val nextHours = baselineOdometer?.let { base -> interval.everyHours?.let { base + it } }
        val daysLeft = nextDate?.let { ChronoUnit.DAYS.between(today, it) }
        val kmLeft = nextKm?.let { target -> currentOdometer?.let { target - it } }
        val hoursLeft = nextHours?.let { target -> currentHours?.let { target - it } }

        val overdue = (daysLeft != null && daysLeft < 0) || (kmLeft != null && kmLeft < 0) ||
            (hoursLeft != null && hoursLeft < 0)
        val dueSoon = !overdue && (
            (daysLeft != null && daysLeft <= settings.warnDays) ||
                (kmLeft != null && kmLeft <= settings.warnKm) ||
                (hoursLeft != null && hoursLeft <= settings.warnKm.toDouble())
            )
        return Plan(
            vehicleId = vehicle.id,
            vehicleName = vehicle.name,
            category = category,
            interval = interval,
            intervalSource = intervalSource,
            baselineDate = baselineDate,
            baselineOdometer = baselineOdometer,
            nextDueDate = nextDate,
            nextDueKm = nextKm,
            nextDueHours = nextHours,
            daysLeft = daysLeft,
            kmLeft = kmLeft,
            hoursLeft = hoursLeft,
            status = if (overdue) STATUS_OVERDUE else if (dueSoon) STATUS_DUE_SOON else STATUS_OK,
            started = true,
            unavailableReason = null,
            isUserSchedule = schedule != null,
        )
    }

    /** True when a reference interval exists for the vehicle. */
    fun hasReferenceInterval(vehicle: Vehicle): Boolean =
        ReferenceSpecs.interval(vehicle)?.isEmpty == false

    private fun missing(
        vehicle: Vehicle,
        category: String,
        intervalSource: String,
        baselineDate: LocalDate?,
        baselineOdometer: Double?,
        reason: String,
    ) = Plan(
        vehicleId = vehicle.id,
        vehicleName = vehicle.name,
        category = category,
        interval = null,
        intervalSource = intervalSource,
        baselineDate = baselineDate,
        baselineOdometer = baselineOdometer,
        nextDueDate = null,
        nextDueKm = null,
        nextDueHours = null,
        daysLeft = null,
        kmLeft = null,
        hoursLeft = null,
        status = STATUS_OK,
        started = false,
        unavailableReason = reason,
        isUserSchedule = false,
    )

    private fun parseDate(value: String): LocalDate? =
        runCatching { LocalDate.parse(value) }.getOrNull()

    val displayDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)
}
