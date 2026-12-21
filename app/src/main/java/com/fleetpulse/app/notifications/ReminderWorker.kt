package com.fleetpulse.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fleetpulse.app.FleetPulseApp
import com.fleetpulse.app.MainActivity
import com.fleetpulse.app.R
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.domain.CalcEngine
import com.fleetpulse.app.domain.EngineState
import com.fleetpulse.app.domain.EvalOptions
import com.fleetpulse.app.domain.MaintenanceReminderPlanner
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Daily service-reminder check.
 *
 * Reminders come from [MaintenanceReminderPlanner]: manual next-due values and
 * derived service schedules, with the derived one suppressed when a manual
 * reminder already covers the same job. A reminder is notified once per
 * signature (status + due thresholds) and its notification is cancelled as
 * soon as it is resolved, so a daily worker run cannot stack duplicates.
 * Notifications carry a Done action that opens a fully editable, empty
 * completion form — nothing is saved until the user confirms.
 */
class ReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FleetPulseApp ?: return Result.success()
        if (!app.preferences.state.first().notificationsEnabled) return Result.success()
        // Without permission nothing can be posted; do not record signatures
        // or we would silently skip the first alert after permission is granted.
        if (!canNotify()) return Result.success()

        val db = app.database
        val state = EngineState(
            vehicles = db.vehicleDao().getAll(),
            usageEntries = db.usageDao().getAll(),
            maintenanceEntries = db.maintenanceDao().getAll(),
            priceHistory = db.priceDao().getAll(),
            calibration = db.calibrationDao().getAll(),
            settings = db.settingsDao().get() ?: SettingsEntity(),
            reserveEvents = db.reserveEventDao().getAll(),
            maintenanceSchedules = db.maintenanceScheduleDao().getAll(),
        )
        val today = LocalDate.now()
        val result = CalcEngine.evaluate(state, EvalOptions(referenceDate = today))
        val reminders = MaintenanceReminderPlanner.plan(
            vehicles = state.vehicles,
            evaluatedMaintenance = result.evaluatedMaintenance,
            plans = result.servicePlanByVehicle,
        )

        val previous = MaintenanceReminderPlanner.decodeSignatures(
            app.preferences.state.first().notifiedReminders,
        )
        val dispatch = MaintenanceReminderPlanner.dispatch(reminders, previous)

        for (reminder in dispatch.toNotify) {
            notify(reminder)
        }
        for (key in dispatch.toCancel) {
            cancel(key)
        }
        app.preferences.setNotifiedReminders(
            MaintenanceReminderPlanner.encodeSignatures(dispatch.signatures),
        )
        return Result.success()
    }

    private fun notify(reminder: MaintenanceReminderPlanner.Reminder) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val detail = when (reminder.status) {
            "Overdue" -> "is overdue"
            else -> "is due soon"
        }
        val title = "${reminder.vehicleName}: ${reminder.category} $detail"
        val body = buildString {
            append(if (reminder.status == "Overdue") "Overdue" else "Due")
            val dueParts = buildList {
                reminder.dueDate?.let { add("date $it") }
                reminder.dueKm?.let { add("${it.toInt()} km") }
            }
            if (dueParts.isNotEmpty()) append(" · ${dueParts.joinToString(" · ")}")
            reminder.daysLeft?.let {
                append(" (${abs(it)} days ${if (it < 0) "ago" else "left"})")
            }
            reminder.kmLeft?.let {
                append(" · ${it.toInt()} km ${if (it < 0) "past" else "left"}")
            }
        }

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate", "maintenance")
        }
        val openPi = PendingIntent.getActivity(
            applicationContext,
            reminder.key.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val doneIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate", "maintenance")
            putExtra("doneVehicle", reminder.vehicleId)
            putExtra("doneCategory", reminder.category)
        }
        val donePi = PendingIntent.getActivity(
            applicationContext,
            reminder.key.hashCode() xor 0x5f5f,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_splash)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .addAction(0, "Done", donePi)
            .build()
        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(notificationId(reminder.key), notification)
        }
    }

    private fun cancel(key: String) {
        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .cancel(notificationId(key))
        }
    }

    private fun notificationId(key: String): Int = key.hashCode()

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    companion object {
        const val CHANNEL_ID = "service_reminders"
        private const val WORK_NAME = "fleetpulse-service-check"

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_service),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_service_desc)
            }
            manager.createNotificationChannel(channel)
        }

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(1, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
