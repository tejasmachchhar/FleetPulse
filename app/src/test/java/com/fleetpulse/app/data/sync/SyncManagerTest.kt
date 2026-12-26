package com.fleetpulse.app.data.sync

import com.fleetpulse.app.auth.AccountIdentity
import com.fleetpulse.app.auth.AuthSessionState
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SharedRoles
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncStates
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SyncManagerTest {

    private val accountA = AuthSessionState.SignedIn(AccountIdentity("uid-a", "Account A"))
    private val accountB = AuthSessionState.SignedIn(AccountIdentity("uid-b", "Account B"))

    private fun vehicle(id: String = "Vh1", name: String = "Bike") = Vehicle(
        id = id,
        name = name,
        type = "Motorcycle",
        energySource = "Petrol",
        regNo = "KA01AB1234",
        purchaseDate = "2025-01-01",
        initialOdometer = 1_000.0,
    )

    private class Harness(
        val store: InMemorySyncStore,
        val cloud: InMemoryCloudGateway,
        val settings: FakeSyncSettings,
        val session: SyncSession,
        val auth: MutableStateFlow<AuthSessionState>,
        val manager: SyncManager,
        val scheduledBackground: () -> Int,
    )

    private fun kotlinx.coroutines.test.TestScope.harness(
        initial: AuthSessionState,
        cloud: InMemoryCloudGateway = InMemoryCloudGateway(),
        store: InMemorySyncStore = InMemorySyncStore(),
        settings: FakeSyncSettings = FakeSyncSettings(),
    ): Harness {
        val session = SyncSession()
        val auth = MutableStateFlow(initial)
        var schedules = 0
        val engine = SyncEngine(
            store = store,
            gateway = cloud,
            settings = settings,
            deviceId = "test-device",
        )
        val manager = SyncManager(
            gateway = cloud,
            store = store,
            settings = settings,
            session = session,
            engine = engine,
            scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler)),
            now = { 1_700_000_000_000L },
            scheduleBackground = { schedules++ },
        )
        manager.start(auth)
        return Harness(store, cloud, settings, session, auth, manager, { schedules })
    }

    @Test
    fun `guest upload decision syncs and resolves to synced state`() = runTest {
        val h = harness(AuthSessionState.SignedOut)
        h.store.addVehicle(vehicle())
        h.auth.value = accountA
        advanceUntilIdle()

        assertEquals(SyncPhase.NEEDS_DECISION, h.manager.state.value.phase)
        assertEquals(InitialSyncSituation.LOCAL_ONLY, h.manager.state.value.situation)
        assertEquals(1, h.manager.state.value.localEligibleCount)
        assertEquals(0, h.manager.state.value.cloudCount)
        assertNull(h.session.activeOwnerUid.value)
        assertTrue(h.cloud.documentCount("uid-a", SyncEntityTypes.VEHICLE) == 0)

        h.manager.resolveInitialChoice(InitialSyncChoice.UPLOAD_LOCAL)
        advanceUntilIdle()

        assertEquals(SyncPhase.SYNCED, h.manager.state.value.phase)
        assertEquals("uid-a", h.session.activeOwnerUid.value)
        assertEquals(1_700_000_000_000L, h.manager.state.value.lastSuccessAt)
        assertEquals(1, h.cloud.documentCount("uid-a", SyncEntityTypes.VEHICLE))
        assertTrue(h.settings.isReady("uid-a"))
    }

    @Test
    fun `both local and cloud requires an explicit merge decision`() = runTest {
        val cloud = InMemoryCloudGateway()
        cloud.seed(
            "uid-a",
            SyncEntityTypes.VEHICLE,
            "cloud-vehicle",
            SyncEntityMapper.canonicalJson(
                SyncEntityMapper.encodeVehicle(vehicle(id = "cloud", name = "Cloud Bike")),
            ),
        )
        val h = harness(AuthSessionState.SignedOut, cloud = cloud)
        h.store.addVehicle(vehicle())
        h.auth.value = accountA
        advanceUntilIdle()

        assertEquals(SyncPhase.NEEDS_DECISION, h.manager.state.value.phase)
        assertEquals(InitialSyncSituation.BOTH_LOCAL_AND_CLOUD, h.manager.state.value.situation)
        assertEquals(1, h.manager.state.value.localEligibleCount)
        assertEquals(1, h.manager.state.value.cloudCount)
        // Nothing uploaded or changed before the user decides.
        assertEquals(1, cloud.documentCount("uid-a", SyncEntityTypes.VEHICLE))

        h.manager.resolveInitialChoice(InitialSyncChoice.MERGE)
        advanceUntilIdle()

        assertEquals(SyncPhase.SYNCED, h.manager.state.value.phase)
        assertEquals(2, cloud.documentCount("uid-a", SyncEntityTypes.VEHICLE))
        assertEquals(2, h.store.vehicles.size)
        assertTrue(h.manager.state.value.situation == InitialSyncSituation.NONE)
    }

    @Test
    fun `sign-out clears active ownership but keeps local records and sync state`() = runTest {
        val h = harness(accountA)
        h.store.addVehicle(vehicle())
        advanceUntilIdle()
        h.manager.resolveInitialChoice(InitialSyncChoice.UPLOAD_LOCAL)
        advanceUntilIdle()
        assertEquals("uid-a", h.session.activeOwnerUid.value)

        h.auth.value = AuthSessionState.SignedOut
        advanceUntilIdle()

        assertNull(h.session.activeOwnerUid.value)
        assertFalse(h.manager.state.value.signedIn)
        assertEquals("Bike", h.store.vehicles["Vh1"]?.name)
        assertEquals("uid-a", h.store.metaFor(SyncEntityTypes.VEHICLE, "Vh1")?.ownerUid)
        assertEquals(SyncStates.SYNCED, h.store.metaFor(SyncEntityTypes.VEHICLE, "Vh1")?.syncState)
        assertEquals(1, h.cloud.documentCount("uid-a", SyncEntityTypes.VEHICLE))
    }

    @Test
    fun `switching accounts keeps each account cloud data isolated`() = runTest {
        val cloud = InMemoryCloudGateway()
        val h = harness(AuthSessionState.SignedOut, cloud = cloud)
        h.store.addVehicle(vehicle())
        h.auth.value = accountA
        advanceUntilIdle()
        h.manager.resolveInitialChoice(InitialSyncChoice.UPLOAD_LOCAL)
        advanceUntilIdle()
        val aVehicleSyncId = h.store.metaFor(SyncEntityTypes.VEHICLE, "Vh1")!!.syncId

        h.auth.value = AuthSessionState.SignedOut
        advanceUntilIdle()
        h.auth.value = accountB
        advanceUntilIdle()

        // Account B sees no eligible local rows (A's row is owner-scoped) and
        // has an empty cloud, so its first sync is a no-op.
        assertEquals(SyncPhase.SYNCED, h.manager.state.value.phase)
        assertEquals("uid-b", h.session.activeOwnerUid.value)
        assertEquals(0, cloud.documentCount("uid-b", SyncEntityTypes.VEHICLE))
        assertEquals(1, cloud.documentCount("uid-a", SyncEntityTypes.VEHICLE))
        assertNotNull(cloud.document("uid-a", SyncEntityTypes.VEHICLE, aVehicleSyncId))
        assertEquals("uid-a", h.store.metaBySyncId(aVehicleSyncId)?.ownerUid)
        assertEquals("Bike", h.store.vehicles["Vh1"]?.name)
        assertTrue(h.settings.isReady("uid-a"))
        assertTrue(h.settings.isReady("uid-b"))
    }

    @Test
    fun `empty personal account discovers shared memberships during first sync`() = runTest {
        val cloud = InMemoryCloudGateway()
        val now = { 1_700_000_000_000L }

        // Owner shares an existing vehicle and invites B; B's membership
        // exists in Firestore, but B has no personal documents on either side.
        val ownerStore = InMemorySyncStore()
        val ownerSharing = InMemorySharingStore()
        val ownerSettings = FakeSyncSettings()
        val ownerEngine = SyncEngine(ownerStore, cloud, ownerSettings, "owner-device", now = now)
        val ownerManager = SharingManager(
            gateway = cloud,
            syncStore = ownerStore,
            sharingStore = ownerSharing,
            deviceId = "owner-device",
            now = now,
            randomToken = { "TOKEN_OWNER_DEVICE_0123456789abcdef" },
        )
        ownerStore.addVehicle(vehicle(), syncId = "owner-vehicle-1", owner = "uid-a")
        ownerEngine.syncIncremental("uid-a")
        val shared = ownerManager.shareExistingVehicle("uid-a", "Vh1", "Owner A").getOrThrow()
        val invite = ownerManager.createInvitation(
            "uid-a", shared.vehicleSyncId, SharedRoles.EDITOR, "",
        ).getOrThrow()
        cloud.acceptInvitation("uid-b", invite.vehicleId, invite.token, "Rahul", "", now())

        val bStore = InMemorySyncStore()
        val bSharing = InMemorySharingStore()
        val bSettings = FakeSyncSettings()
        val session = SyncSession()
        val bEngine = SyncEngine(
            store = bStore,
            gateway = cloud,
            settings = bSettings,
            deviceId = "device-b",
            now = now,
            sharingStore = bSharing,
        )
        val manager = SyncManager(
            gateway = cloud,
            store = bStore,
            settings = bSettings,
            session = session,
            engine = bEngine,
            scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler)),
            now = now,
            sharingStore = bSharing,
        )
        manager.start(MutableStateFlow(accountB))
        advanceUntilIdle()

        assertEquals(SyncPhase.SYNCED, manager.state.value.phase)
        assertEquals("uid-b", session.activeOwnerUid.value)
        assertTrue(bSettings.isReady("uid-b"))
        val membership = bSharing.sharedVehicle(shared.vehicleSyncId, "uid-b")
        assertEquals(SharedMembershipStatus.ACTIVE, membership?.status)
        assertEquals(SharedRoles.EDITOR, membership?.role)
        assertEquals("uid-a", membership?.ownerUid)
        assertEquals(1, bStore.vehicles.size)
        assertEquals("Bike", bStore.vehicles.values.single().name)
    }

    @Test
    fun `account deletion detaches ownership without deleting local rows`() = runTest {
        val h = harness(accountA)
        h.store.addVehicle(vehicle())
        h.store.addUsage(
            UsageEntry(
                id = "U1",
                date = "2026-01-10",
                vehicleId = "Vh1",
                odometer = 1_100.0,
                fillType = "Full tank",
                energyAdded = 8.0,
                createdAt = 5L,
            ),
        )
        advanceUntilIdle()
        h.manager.resolveInitialChoice(InitialSyncChoice.UPLOAD_LOCAL)
        advanceUntilIdle()
        assertEquals(1, h.cloud.documentCount("uid-a", SyncEntityTypes.USAGE))
        // Create a tombstone too; deletion cleanup must drop obsolete tombstones.
        val usageSyncId = h.store.metaFor(SyncEntityTypes.USAGE, "U1")!!.syncId
        h.store.deleteLocalUsage("U1")
        h.manager.syncNow()
        advanceUntilIdle()
        assertTrue(h.cloud.document("uid-a", SyncEntityTypes.USAGE, usageSyncId)!!.deleted)

        h.manager.detachDeletedAccount("uid-a")
        advanceUntilIdle()

        assertNull(h.session.activeOwnerUid.value)
        assertEquals("Bike", h.store.vehicles["Vh1"]?.name)
        val vehicleMeta = h.store.metaBySyncId(h.store.metaFor(SyncEntityTypes.VEHICLE, "Vh1")!!.syncId)!!
        assertNull(vehicleMeta.ownerUid)
        assertEquals(SyncStates.LOCAL, vehicleMeta.syncState)
        assertEquals(0L, vehicleMeta.remoteRevision)
        assertNull(h.store.metaBySyncId("U1"))
    }

    @Test
    fun `disabling sync clears active owner and stops pending sync while keeping data`() = runTest {
        val h = harness(accountA)
        h.store.addVehicle(vehicle())
        advanceUntilIdle()
        h.manager.resolveInitialChoice(InitialSyncChoice.UPLOAD_LOCAL)
        advanceUntilIdle()
        assertEquals("uid-a", h.session.activeOwnerUid.value)

        h.manager.setEnabled(false)
        advanceUntilIdle()

        assertEquals(SyncPhase.DISABLED, h.manager.state.value.phase)
        assertFalse(h.manager.state.value.enabled)
        assertNull(h.session.activeOwnerUid.value)
        assertFalse(h.settings.isEnabled())
        assertEquals("Bike", h.store.vehicles["Vh1"]?.name)

        val docsBefore = h.cloud.documentCount("uid-a", SyncEntityTypes.VEHICLE)
        h.store.addVehicle(vehicle(id = "Vh2", name = "Second"))
        assertNull(h.manager.syncNow())
        assertEquals(docsBefore, h.cloud.documentCount("uid-a", SyncEntityTypes.VEHICLE))
    }

    @Test
    fun `failed background sync reports retryable failure and retry recovers`() = runTest {
        val h = harness(accountA)
        h.store.addVehicle(vehicle())
        advanceUntilIdle()
        h.manager.resolveInitialChoice(InitialSyncChoice.UPLOAD_LOCAL)
        advanceUntilIdle()
        h.store.addUsage(
            UsageEntry(
                id = "U1",
                date = "2026-01-10",
                vehicleId = "Vh1",
                odometer = 1_100.0,
                fillType = "Full tank",
                energyAdded = 8.0,
                createdAt = 5L,
            ),
        )
        h.cloud.transientFailures = 1

        val shouldRetry = h.manager.syncFromWorker("uid-a")

        assertTrue(shouldRetry)
        assertEquals(SyncPhase.FAILED, h.manager.state.value.phase)
        assertNotNull(h.manager.state.value.errorMessage)
        assertNotNull(h.manager.state.value.lastSuccessAt)
        assertTrue(h.cloud.documentCount("uid-a", SyncEntityTypes.USAGE) == 0)

        h.manager.retry()
        advanceUntilIdle()

        assertEquals(SyncPhase.SYNCED, h.manager.state.value.phase)
        assertEquals(1, h.cloud.documentCount("uid-a", SyncEntityTypes.USAGE))
    }

    @Test
    fun `singleton settings are synchronised but excluded from fresh-install counts`() = runTest {
        val cloud = InMemoryCloudGateway()
        cloud.seed(
            "uid-a",
            SyncEntityTypes.SETTINGS,
            SyncEntityTypes.SETTINGS_SYNC_ID,
            SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeSettings(SettingsEntity(warnDays = 21))),
        )
        val h = harness(AuthSessionState.SignedOut, cloud = cloud)
        // A fresh guest install stores the settings singleton locally before sign-in.
        h.store.addSettings(SettingsEntity(warnDays = 9))
        h.auth.value = accountA
        advanceUntilIdle()

        // Neither side counts settings as a user record, so no conflict prompt appears.
        assertEquals(SyncPhase.SYNCED, h.manager.state.value.phase)
        assertEquals(InitialSyncSituation.NONE, h.manager.state.value.situation)
        assertEquals(0, h.manager.state.value.localEligibleCount)
        assertEquals(0, h.manager.state.value.cloudCount)
        val meta = h.store.metaFor(SyncEntityTypes.SETTINGS, SyncEntityTypes.SETTINGS_LOCAL_ID)!!
        assertEquals("uid-a", meta.ownerUid)
        assertEquals(SyncStates.SYNCED, meta.syncState)
        assertEquals(21, h.store.settings?.warnDays)
    }

    @Test
    fun `fresh install with cloud records counts only user collections not settings`() = runTest {
        val cloud = InMemoryCloudGateway()
        cloud.seed(
            "uid-a",
            SyncEntityTypes.SETTINGS,
            SyncEntityTypes.SETTINGS_SYNC_ID,
            SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeSettings(SettingsEntity(warnDays = 21))),
        )
        cloud.seed(
            "uid-a",
            SyncEntityTypes.VEHICLE,
            "cloud-v1",
            SyncEntityMapper.canonicalJson(
                SyncEntityMapper.encodeVehicle(vehicle(id = "cloud-v1", name = "Cloud One")),
            ),
        )
        cloud.seed(
            "uid-a",
            SyncEntityTypes.VEHICLE,
            "cloud-v2",
            SyncEntityMapper.canonicalJson(
                SyncEntityMapper.encodeVehicle(vehicle(id = "cloud-v2", name = "Cloud Two")),
            ),
        )
        val h = harness(AuthSessionState.SignedOut, cloud = cloud)
        h.store.addSettings(SettingsEntity(warnDays = 9))
        h.auth.value = accountA
        advanceUntilIdle()

        assertEquals(SyncPhase.NEEDS_DECISION, h.manager.state.value.phase)
        assertEquals(InitialSyncSituation.CLOUD_ONLY, h.manager.state.value.situation)
        assertEquals(0, h.manager.state.value.localEligibleCount)
        assertEquals(2, h.manager.state.value.cloudCount)

        h.manager.resolveInitialChoice(InitialSyncChoice.DOWNLOAD_CLOUD)
        advanceUntilIdle()

        assertEquals(SyncPhase.SYNCED, h.manager.state.value.phase)
        assertEquals(2, h.store.vehicles.size)
        assertEquals(21, h.store.settings?.warnDays)
        assertEquals(2, h.cloud.countDocuments("uid-a"))
    }

    @Test
    fun `pending edits update count and retry triggers background work`() = runTest {
        val store = InMemorySyncStore().apply { addVehicle(vehicle()) }
        val h = harness(accountA, store = store)
        advanceUntilIdle()
        assertEquals(SyncPhase.NEEDS_DECISION, h.manager.state.value.phase)
        val schedulesBefore = h.scheduledBackground()
        h.manager.requestBackgroundSyncIfActive()
        advanceUntilIdle()
        // Not active owner until the first sync decision completes.
        assertEquals(schedulesBefore, h.scheduledBackground())
        h.manager.resolveInitialChoice(InitialSyncChoice.UPLOAD_LOCAL)
        advanceUntilIdle()
        h.manager.setForeground(true)
        h.store.updateVehicle(vehicle(name = "Edited"))
        h.manager.requestBackgroundSyncIfActive()
        advanceUntilIdle()
        assertTrue(h.scheduledBackground() > schedulesBefore)
        assertTrue(h.manager.state.value.pendingCount >= 1)
    }
}
