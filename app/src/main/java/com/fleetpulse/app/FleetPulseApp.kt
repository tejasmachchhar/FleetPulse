package com.fleetpulse.app

import android.app.Application
import android.content.Context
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
import com.fleetpulse.app.data.cloud.CloudDataCleaner
import com.fleetpulse.app.data.cloud.FirestoreCloudDataCleaner
import com.fleetpulse.app.data.cloud.FirestoreSyncGateway
import com.fleetpulse.app.data.cloud.NoCloudDataCleaner
import com.fleetpulse.app.data.db.FleetDatabase
import com.fleetpulse.app.data.prefs.AppPreferences
import com.fleetpulse.app.data.repo.FleetRepository
import com.fleetpulse.app.data.sync.CloudSyncGateway
import com.fleetpulse.app.data.sync.PreferencesSyncSettings
import com.fleetpulse.app.data.sync.RoomSharingStore
import com.fleetpulse.app.data.sync.RoomSyncLocalStore
import com.fleetpulse.app.data.sync.RoomSyncWriteHook
import com.fleetpulse.app.data.sync.SharingManager
import com.fleetpulse.app.data.sync.SyncEngine
import com.fleetpulse.app.data.sync.SyncManager
import com.fleetpulse.app.data.sync.SyncScheduler
import com.fleetpulse.app.data.sync.SyncSession
import com.fleetpulse.app.data.update.UpdateCheckScheduler
import com.fleetpulse.app.notifications.ReminderWorker
import com.fleetpulse.app.support.DiagnosticsLogger
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.UUID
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
    lateinit var syncManager: SyncManager
        private set
    lateinit var sharingStore: RoomSharingStore
        private set
    lateinit var sharingManager: SharingManager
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
                FleetDatabase.MIGRATION_8_9,
                FleetDatabase.MIGRATION_9_10,
                FleetDatabase.MIGRATION_10_11,
                FleetDatabase.MIGRATION_11_12,
                FleetDatabase.MIGRATION_12_13,
                FleetDatabase.MIGRATION_13_14,
                FleetDatabase.MIGRATION_14_15,
            )
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()
        preferences = AppPreferences(this)
        val syncSettings = PreferencesSyncSettings(this)
        val syncSession = SyncSession()
        val syncStore = RoomSyncLocalStore(database)
        sharingStore = RoomSharingStore(
            vehicleDao = database.sharedVehicleDao(),
            memberDao = database.sharedMemberDao(),
            invitationDao = database.sharedInvitationDao(),
            cursorDao = database.sharedSyncCursorDao(),
        )
        repository = FleetRepository(
            db = database,
            syncHook = RoomSyncWriteHook(
                db = database,
                ownerUidProvider = { syncSession.activeOwnerUid.value },
                onLocalChange = { syncManager.requestBackgroundSyncIfActive() },
            ),
            visibleOwnerUid = syncSession.signedInUid,
        )

        val firebase = buildFirebase()
        val gateway = firebase?.let { FirestoreSyncGateway(it.firestore) }
        syncManager = SyncManager(
            gateway = gateway,
            store = syncStore,
            settings = syncSettings,
            session = syncSession,
            engine = gateway?.let {
                SyncEngine(
                    store = syncStore,
                    gateway = it,
                    settings = syncSettings,
                    deviceId = deviceId(),
                    sharingStore = sharingStore,
                )
            },
            sharingStore = sharingStore,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            scheduleBackground = { SyncScheduler.scheduleImmediate(this) },
        )
        sharingManager = SharingManager(
            gateway = gateway,
            syncStore = syncStore,
            sharingStore = sharingStore,
            deviceId = deviceId(),
        )
        authRepository = buildAuthRepository(firebase, gateway)
        syncManager.start(authRepository.session)
        if (gateway != null) {
            SyncScheduler.schedulePeriodic(this)
        }
        ReminderWorker.ensureChannel(this)
        ReminderWorker.schedulePeriodic(this)
        UpdateCheckScheduler.schedulePeriodic(this)
    }

    private data class FirebaseComponents(
        val auth: FirebaseAuth,
        val firestore: FirebaseFirestore,
    )

    /**
     * Firebase is optional: without app/google-services.json the app falls back
     * to guest-only mode and never calls Firebase initialization.
     */
    private fun buildFirebase(): FirebaseComponents? {
        if (!FirebaseConfig.isConfigured(this)) return null
        val firebaseApp = runCatching { FirebaseApp.initializeApp(this) }.getOrNull() ?: return null
        val auth = runCatching { FirebaseAuth.getInstance(firebaseApp) }.getOrNull() ?: return null
        val firestore = runCatching { FirebaseFirestore.getInstance(firebaseApp) }.getOrNull() ?: return null
        return FirebaseComponents(auth, firestore)
    }

    private fun buildAuthRepository(
        firebase: FirebaseComponents?,
        gateway: CloudSyncGateway?,
    ): AuthRepository {
        val auth = firebase?.auth ?: return UnavailableAuthRepository()
        val cleaner: CloudDataCleaner = gateway?.let { FirestoreCloudDataCleaner(it) } ?: NoCloudDataCleaner()
        return FirebaseAuthRepository(
            gateway = FirebaseAuthGateway(auth),
            tokenProvider = CredentialManagerGoogleIdTokenProvider(),
            linkStore = PreferencesAccountLinkStore(this),
            localDatasetIdStore = PreferencesLocalDatasetIdStore(this),
            cloudDataCleaner = cleaner,
            serverClientIdProvider = { FirebaseConfig.webClientId(this) },
        )
    }

    /** Stable random per-install device label; not a hardware identifier. */
    private fun deviceId(): String {
        val prefs = getSharedPreferences("fleetpulse_sync_device", Context.MODE_PRIVATE)
        prefs.getString("device_id", null)?.let { return it }
        val id = UUID.randomUUID().toString()
        prefs.edit().putString("device_id", id).apply()
        return id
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
