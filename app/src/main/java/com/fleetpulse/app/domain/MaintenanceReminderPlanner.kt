package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.Vehicle

/**
 * Builds the single list of reminders the notification worker and the
 * Maintenance screen agree on.
 *
 * Two sources exist:
 *  - manual reminders: a maintenance record where the user typed a next due
 *    date/km;
 *  - derived reminders: a service schedule computed from the reference
 *    interval and the latest record in its category.
 *
 * A derived reminder is suppressed when a manual pending reminder already
 * covers the same vehicle and category, so a user never sees two alerts for
 * one job. Each reminder carries a stable key (used as the notification id)
 * and a signature (status + due thresholds). Re-notifying only happens when
 * the signature changes, never once per daily worker run.
 */
object MaintenanceReminderPlanner {

    const val KIND_MANUAL = "manual"
    const val KIND_SCHEDULE = "schedule"

    data class Reminder(
        val key: String,
        val kind: String,
        val vehicleId: String,
        val vehicleName: String,
        val category: String,
        val status: String,
        val dueDate: String? = null,
        val dueKm: Double? = null,
        val daysLeft: Long? = null,
        val kmLeft: Double? = null,
        val hoursLeft: Double? = null,
        val entryId: String? = null,
    ) {
        /**
         * Changes only when the reminder meaningfully changes. Day counters
         * are excluded on purpose: an already-notified overdue job must not
         * notify again every morning.
         */
        val signature: String
            get() = buildString {
                append(status)
                append('|')
                append(dueDate ?: "")
                append('|')
                append(dueKm?.let { ((it * 10).toLong()).toString() } ?: "")
            }
    }

    /** Statuses that deserve an alert. OK reminders stay silent. */
    fun isAttention(status: String): Boolean =
        status == ServiceSchedule.STATUS_OVERDUE || status == ServiceSchedule.STATUS_DUE_SOON

    fun plan(
        vehicles: List<Vehicle>,
        evaluatedMaintenance: List<EvaluatedMaintenance>,
        plans: Map<String, ServiceSchedule.Plan>,
    ): List<Reminder> {
        val vehicleMap = vehicles.associateBy { it.id }
        val active = vehicles.filter { !it.archived }
        val activeIds = active.map { it.id }.toSet()

        val manual = evaluatedMaintenance
            .filter { it.pending && isAttention(it.status) }
            .filter { it.entry.vehicleId in activeIds }
            .mapNotNull { item ->
                val vehicle = vehicleMap[item.entry.vehicleId] ?: return@mapNotNull null
                Reminder(
                    key = "$KIND_MANUAL:${item.entry.id}",
                    kind = KIND_MANUAL,
                    vehicleId = vehicle.id,
                    vehicleName = vehicle.name,
                    category = item.entry.category,
                    status = item.status,
                    dueDate = item.entry.nextDueDate,
                    dueKm = item.entry.nextDueKm,
                    daysLeft = item.daysLeft,
                    kmLeft = item.kmLeft,
                    entryId = item.entry.id,
                )
            }

        val manualCategories = manual
            .groupBy({ it.vehicleId }, { it.category.lowercase() })
            .mapValues { (_, categories) -> categories.toSet() }

        val derived = plans.values
            .filter { it.vehicleId in activeIds && it.started && isAttention(it.status) }
            .filter { plan ->
                val covered = manualCategories[plan.vehicleId].orEmpty()
                plan.category.lowercase() !in covered
            }
            .map { plan ->
                Reminder(
                    key = "$KIND_SCHEDULE:${plan.vehicleId}",
                    kind = KIND_SCHEDULE,
                    vehicleId = plan.vehicleId,
                    vehicleName = plan.vehicleName,
                    category = plan.category,
                    status = plan.status,
                    dueDate = plan.nextDueDate?.toString(),
                    dueKm = plan.nextDueKm,
                    daysLeft = plan.daysLeft,
                    kmLeft = plan.kmLeft,
                    hoursLeft = plan.hoursLeft,
                )
            }

        return (manual + derived).sortedWith(
            compareBy(
                { if (it.status == ServiceSchedule.STATUS_OVERDUE) 0 else 1 },
                { it.daysLeft ?: 999999L },
                { it.vehicleName },
            ),
        )
    }

    /** Parse the encoded `key|signature` preference after a worker run. */
    fun decodeSignatures(encoded: String): Map<String, String> =
        encoded.lineSequence()
            .mapNotNull { line ->
                val at = line.indexOf('|')
                if (at <= 0) null else line.substring(0, at) to line.substring(at + 1)
            }
            .toMap()

    fun encodeSignatures(signatures: Map<String, String>): String =
        signatures.entries.joinToString("\n") { "${it.key}|${it.value}" }

    /**
     * Which notifications to post, update or cancel for one worker run.
     *
     * @param previous key → signature that was already notified.
     */
    data class Dispatch(
        val toNotify: List<Reminder>,
        val unchanged: List<Reminder>,
        val toCancel: List<String>,
        val signatures: Map<String, String>,
    )

    fun dispatch(reminders: List<Reminder>, previous: Map<String, String>): Dispatch {
        val current = reminders.associate { it.key to it.signature }
        val toNotify = reminders.filter { previous[it.key] != it.signature }
        val unchanged = reminders.filter { previous[it.key] == it.signature }
        // A key that disappeared was resolved or deleted: cancel its alert.
        val toCancel = previous.keys.filter { it !in current }
        return Dispatch(
            toNotify = toNotify,
            unchanged = unchanged,
            toCancel = toCancel,
            signatures = current,
        )
    }
}
