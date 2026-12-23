package com.fleetpulse.app

import android.app.Application
import androidx.room.Room
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.fleetpulse.app.auth.AuthRepository
import com.fleetpulse.app.auth.CredentialManagerGoogleIdTokenProvider
import com.fleetpulse.app.auth.FirebaseAuthGateway
import com.fleetpulse.app.auth.FirebaseAuthRepository
import com.fleetpulse.app.auth.FirebaseConfig
import com.fleetpulse.app.auth.PreferencesAccountLinkStore
import com.fleetpulse.app.auth.PreferencesLocalDatasetIdStore
import com.fleetpulse.app.auth.UnavailableAuthRepository
import com.fleetpulse.app.data.cloud.NoCloudDataCleaner
import com.fleetpulse.app.data.db.FleetDatabase
import com.fleetpulse.app.data.prefs.AppPreferences
import com.fleetpulse.app.data.repo.FleetRepository
import com.fleetpulse.app.notifications.ReminderWorker
import com.fleetpulse.app.support.DiagnosticsLogger
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

class FleetPulseApp : Application() {

    lateinit var database: FleetDatabase
        private set
    lateinit var repository: FleetRepository
        private set
    lateinit var preferences: AppPreferences
        private set
    lateinit var authRepository: AuthRepository
        private set

    override fun onCreate() {
        super.onCreate()
        DiagnosticsLogger.install(this)
        database = Room.databaseBuilder(this, FleetDatabase::class.java, FleetDatabase.NAME)
            .addMigrations(
                FleetDatabase.MIGRATION_1_2,
                FleetDatabase.MIGRATION_2_3,
                FleetDatabase.MIGRATION_3_4,
                FleetDatabase.MIGRATION_4_5,
                FleetDatabase.MIGRATION_5_6,
                FleetDatabase.MIGRATION_6_7,
                FleetDatabase.MIGRATION_7_8,
            )
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()
        repository = FleetRepository(database)
        preferences = AppPreferences(this)
        authRepository = buildAuthRepository()
        ReminderWorker.ensureChannel(this)
        ReminderWorker.schedulePeriodic(this)
    }

    /**
     * Firebase is optional: without app/google-services.json the app falls back
     * to guest-only mode and never calls Firebase initialization. With valid
     * Google Services resources, Credential Manager Google sign-in is wired in.
     */
    private fun buildAuthRepository(): AuthRepository {
        if (!FirebaseConfig.isConfigured(this)) return UnavailableAuthRepository()
        val firebaseApp = runCatching { FirebaseApp.initializeApp(this) }.getOrNull()
            ?: return UnavailableAuthRepository()
        val auth = runCatching { FirebaseAuth.getInstance(firebaseApp) }.getOrNull()
            ?: return UnavailableAuthRepository()
        return FirebaseAuthRepository(
            gateway = FirebaseAuthGateway(auth),
            tokenProvider = CredentialManagerGoogleIdTokenProvider(),
            linkStore = PreferencesAccountLinkStore(this),
            localDatasetIdStore = PreferencesLocalDatasetIdStore(this),
            cloudDataCleaner = NoCloudDataCleaner(),
            serverClientIdProvider = { FirebaseConfig.webClientId(this) },
        )
    }

    /** Used by tests / diagnostics to verify the reminder job is enqueued. */
    fun scheduleReminderWorkNow() {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(this)
            .enqueueUniquePeriodicWork("fleetpulse-service-check", ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}
