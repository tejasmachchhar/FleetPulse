package com.fleetpulse.app.data.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fleetpulse.app.support.BuildInfo
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/**
 * Daily background update check. It shares the same DataStore cache/throttle
 * as the in-app startup/resume check, so a recent manual or foreground check
 * avoids a duplicate network request. Network failures are silent because the
 * app remains fully usable offline and the next periodic run retries.
 */
class UpdateCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val repository = AppUpdateRepository(
                cache = DataStoreUpdateCheckCache(applicationContext),
                currentVersion = BuildInfo.VERSION_NAME,
                currentVersionCode = BuildInfo.VERSION_CODE.toInt(),
                packageName = BuildInfo.PACKAGE_NAME,
            )
            repository.check(force = false)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success()
        }
    }
}

/** Single unique periodic worker; never enqueues a second update-check job. */
object UpdateCheckScheduler {
    const val WORK_NAME = "fleetpulse-update-check"
    const val PERIOD_HOURS = 24L

    fun schedulePeriodic(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(PERIOD_HOURS, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInitialDelay(6, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
