package com.fleetpulse.app.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fleetpulse.app.FleetPulseApp
import com.fleetpulse.app.auth.AuthSessionState
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Durable background sync recovery. WorkManager owns retry/backoff and wakes
 * the worker when connectivity returns, so pending changes survive app exit,
 * process death and device reboots without polling. Local writes only enqueue
 * work; they never wait for this worker or the network.
 */
class SyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FleetPulseApp ?: return Result.success()
        if (!app.syncManager.isConfigured) return Result.success()
        val session = app.authRepository.session.first()
        val uid = (session as? AuthSessionState.SignedIn)?.account?.uid
            ?: return Result.success()
        val shouldRetry = app.syncManager.syncFromWorker(uid)
        return if (shouldRetry) Result.retry() else Result.success()
    }
}

object SyncScheduler {
    private const val PERIODIC_WORK = "fleetpulse-cloud-sync-periodic"
    private const val IMMEDIATE_WORK = "fleetpulse-cloud-sync-now"

    private val onlineConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(onlineConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /**
     * Coalesces bursts of local edits into one immediate sync request. The
     * network constraint means an offline edit waits durably until connectivity
     * returns rather than failing repeatedly while the user is offline.
     */
    fun scheduleImmediate(context: Context) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(onlineConstraints)
            .setInitialDelay(2, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(IMMEDIATE_WORK, ExistingWorkPolicy.REPLACE, request)
    }
}
