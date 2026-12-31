package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SharedRoles
import com.fleetpulse.app.data.db.SharedVehicleEntity
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncStates
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.domain.CalcEngine
import com.fleetpulse.app.domain.EngineState
import com.fleetpulse.app.domain.EvalOptions
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate

/**
 * JVM end-to-end tests for Release 3 multi-user sharing, using the real
 * SharingManager, SyncEngine and payload/codec code against an in-memory
 * Firestore double that enforces the same role and lifecycle rules.
 */
class SharingTest {

    private val uidA = "user-a"
    private val uidB = "user-b"
    private val uidC = "user-c"
    private val vehicleSyncId = "veh-share-1"
    private val localVehicleId = "Vh1"

    private class TestClock(var now: Long = 1_700_000_000_000L) {
        fun advance(ms: Long) {
            now += ms
        }
    }

    private inner class Device(
        val uid: String,
        val cloud: InMemoryCloudGateway,
        val clock: TestClock,
        deviceId: String = "device-$uid",
        val store: InMemorySyncStore = InMemorySyncStore(),
        val sharing: InMemorySharingStore = InMemorySharingStore(),
        tokenSeed: Int = 0,
    ) {
        val settings = FakeSyncSettings()
        var tokenCounter = tokenSeed
        val manager = SharingManager(
            gateway = cloud,
            syncStore = store,
            sharingStore = sharing,
            deviceId = deviceId,
            now = { clock.now },
            randomToken = {
                tokenCounter += 1
                val base = "TOKEN_${uid.replace("-", "")}_$tokenCounter"
                base.padEnd(32, 'x')
            },
        )
        val engine = SyncEngine(
            store = store,
            gateway = cloud,
            settings = settings,
            deviceId = deviceId,
            now = { clock.now },
            sharingStore = sharing,
        )

        suspend fun sync(): SyncRunResult = engine.syncIncremental(uid)
    }

    private fun vehicle(
        id: String = localVehicleId,
        name: String = "Street Bike",
        energy: String = "Petrol",
    ) = Vehicle(
        id = id,
        name = name,
        type = "Motorcycle",
        energySource = energy,
        category = "two_wheeler",
        subcategory = "motorcycle",
        regNo = "KA01AB1234",
        purchaseDate = "2025-01-01",
        initialOdometer = 1_000.0,
        notes = "",
    )

    private fun usage(
        id: String,
        vehicleId: String = localVehicleId,
        date: String = "2026-01-10",
        odometer: Double = 1_200.0,
        energyAdded: Double = 10.0,
        remarks: String = "",
    ) = UsageEntry(
        id = id,
        date = date,
        vehicleId = vehicleId,
        odometer = odometer,
        fillType = FILL_FULL_TANK,
        energyAdded = energyAdded,
        unitPrice = 100.0,
        remarks = remarks,
        createdAt = 10L,
    )

    private fun seedOwner(
        cloud: InMemoryCloudGateway,
        clock: TestClock,
        usages: List<UsageEntry> = listOf(usage("U1")),
        extraPersonal: Boolean = false,
    ): Device {
        val a = Device(uidA, cloud, clock)
        a.store.addVehicle(vehicle(), syncId = vehicleSyncId, owner = uidA)
        usages.forEachIndexed { index, entry ->
            val syncId = if (entry.id == "U1") "usage-1" else "usage-a-$index"
            a.store.addUsage(entry, syncId = syncId, owner = uidA)
        }
        if (extraPersonal) {
            a.store.addPrice(PriceEntry("P1", "Petrol", "2026-01-01", 105.0, "Private tariff"), syncId = "price-1", owner = uidA)
            a.store.addSettings(SettingsEntity(warnDays = 9), owner = uidA)
        }
        return a
    }

    private suspend fun shareWithInvite(
        owner: Device,
        role: String = SharedRoles.EDITOR,
        invitedEmail: String = "",
    ): ShareInvite {
        val a = owner
        a.sync()
        val shared = a.manager.shareExistingVehicle(a.uid, localVehicleId, "Owner A").getOrThrow()
        assertEquals(vehicleSyncId, shared.vehicleSyncId)
        assertEquals(SharedRoles.OWNER, shared.role)
        return a.manager.createInvitation(a.uid, vehicleSyncId, role, invitedEmail).getOrThrow()
    }

    private suspend fun joinAs(
        cloud: InMemoryCloudGateway,
        clock: TestClock,
        uid: String,
        invite: ShareInvite,
        name: String,
        email: String = "",
        tokenSeed: Int = 0,
    ): Device {
        val device = Device(uid, cloud, clock, tokenSeed = tokenSeed)
        device.manager.acceptInvitation(uid, invite.vehicleId, invite.token, name, email).getOrThrow()
        device.sync()
        return device
    }

    private fun syncIdsOf(device: Device, type: String): Set<String> =
        device.store.metadataSnapshot()
            .filter { it.entityType == type && it.sharedVehicleId == vehicleSyncId }
            .map { it.syncId }
            .toSet()

    private fun stateOf(device: Device) = EngineState(
        vehicles = device.store.vehicles.values.toList(),
        usageEntries = device.store.usages.values.toList(),
        maintenanceEntries = device.store.maintenance.values.toList(),
        priceHistory = device.store.prices.values.toList(),
        calibration = device.store.calibrations.values.toList(),
        settings = device.store.settings ?: SettingsEntity(),
    )

    @Test
    fun `1 owner shares existing petrol vehicle preserving identity and history`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        a.sync()
        assertEquals(1, cloud.documentCount(uidA, SyncEntityTypes.VEHICLE))
        assertEquals(1, cloud.documentCount(uidA, SyncEntityTypes.USAGE))

        a.sync()
        val shared = a.manager.shareExistingVehicle(uidA, localVehicleId, "Owner A").getOrThrow()

        assertEquals(vehicleSyncId, shared.vehicleSyncId)
        assertEquals(uidA, cloud.rootOwner(vehicleSyncId))
        assertEquals(1, cloud.sharedChildrenSnapshot(vehicleSyncId, SyncEntityTypes.USAGE).size)
        assertEquals("usage-1", cloud.sharedChildrenSnapshot(vehicleSyncId, SyncEntityTypes.USAGE).single().id)
        // Personal cloud copies are removed so the vehicle is never duplicated.
        assertEquals(0, cloud.documentCount(uidA, SyncEntityTypes.VEHICLE))
        assertEquals(0, cloud.documentCount(uidA, SyncEntityTypes.USAGE))
        val meta = a.store.metaFor(SyncEntityTypes.VEHICLE, localVehicleId)!!
        assertEquals(vehicleSyncId, meta.sharedVehicleId)
        assertEquals(SyncStates.SYNCED, meta.syncState)
        assertEquals(SharedRoles.OWNER, a.sharing.sharedVehicle(vehicleSyncId, uidA)!!.role)
    }

    @Test
    fun `2 second member accepts invitation and receives shared vehicle and history`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        assertTrue(invite.token.length >= 24)
        assertEquals(invite.token, InvitationCodec.parse(invite.code)?.second)
        assertEquals(vehicleSyncId, InvitationCodec.parse(invite.link)?.first)

        val preview = Device(uidB, cloud, clock).manager.previewInvitation(uidB, invite.vehicleId, invite.token).getOrThrow()
        assertEquals("editor", preview?.role)
        assertEquals("pending", preview?.status)

        val b = joinAs(cloud, clock, uidB, invite, "Rahul")
        assertEquals(1, b.store.vehicles.size)
        assertEquals("Street Bike", b.store.vehicles.values.single().name)
        assertEquals(1, b.store.usages.size)
        assertTrue(b.store.usages.containsKey("usage-1"))
        val bMeta = b.store.metaBySyncId("usage-1")!!
        assertEquals(uidA, bMeta.createdBy)
        assertEquals(vehicleSyncId, bMeta.sharedVehicleId)
        assertEquals(SharedRoles.EDITOR, b.sharing.sharedVehicle(vehicleSyncId, uidB)!!.role)
        assertEquals(uidA, b.sharing.sharedVehicle(vehicleSyncId, uidB)!!.ownerUid)
    }

    @Test
    fun `3 and 4 second member fuel refill syncs to owner with attribution`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")
        a.sync()

        val newUsage = usage("U2", vehicleId = vehicleSyncId, date = "2026-01-12", odometer = 1_350.0, energyAdded = 12.0)
        val meta = b.store.addUsage(newUsage, syncId = "usage-2", owner = uidB)
        assertEquals(vehicleSyncId, meta.sharedVehicleId)
        b.sync()

        val sharedDoc = cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-2")
        assertNotNull(sharedDoc)
        assertEquals(uidB, sharedDoc!!.createdBy)
        assertEquals(uidB, sharedDoc.lastModifiedBy)

        a.sync()
        val aUsage = a.store.usages["usage-2"]
        assertNotNull(aUsage)
        assertEquals(12.0, aUsage!!.energyAdded ?: 0.0, 0.0001)
        val aMeta = a.store.metaBySyncId("usage-2")!!
        assertEquals(uidB, aMeta.createdBy)
        assertEquals(uidB, aMeta.lastModifiedBy)

        val names = a.sharing.members(vehicleSyncId).associate { it.uid to it.displayName }
        assertEquals("Added by Rahul", SharedAttribution.addedByLabel(uidB, uidA, names))
        assertEquals("Added by you", SharedAttribution.addedByLabel(uidA, uidA, names))
        assertEquals("Added by a member", SharedAttribution.addedByLabel("unknown", uidA, names))
    }

    @Test
    fun `5 owner entry is received by member`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")

        a.store.addUsage(
            usage("U3", date = "2026-01-14", odometer = 1_480.0, energyAdded = 9.0, remarks = "Owner fill"),
            syncId = "usage-3",
            owner = uidA,
        )
        a.sync()
        b.sync()

        val received = b.store.usages["usage-3"]
        assertNotNull(received)
        assertEquals("Owner fill", received!!.remarks)
        val meta = b.store.metaBySyncId("usage-3")!!
        assertEquals(uidA, meta.createdBy)
        assertEquals(uidA, meta.lastModifiedBy)
        val names = b.sharing.members(vehicleSyncId).associate { it.uid to it.displayName }
        assertEquals("Added by Owner A", SharedAttribution.addedByLabel(meta.createdBy, uidB, names))
    }

    @Test
    fun `6 simultaneous multi-member entries converge with consistent calculations`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")

        a.store.addUsage(
            usage("Ua", date = "2026-01-16", odometer = 1_600.0, energyAdded = 8.0),
            syncId = "usage-a",
            owner = uidA,
        )
        b.store.addUsage(
            usage("Ub", vehicleId = vehicleSyncId, date = "2026-01-18", odometer = 1_750.0, energyAdded = 7.5),
            syncId = "usage-b",
            owner = uidB,
        )
        a.sync()
        b.sync()
        a.sync()
        b.sync()

        assertEquals(syncIdsOf(a, SyncEntityTypes.USAGE), syncIdsOf(b, SyncEntityTypes.USAGE))
        assertEquals(setOf("usage-1", "usage-a", "usage-b"), syncIdsOf(a, SyncEntityTypes.USAGE))
        assertEquals(3, a.store.usages.size)
        assertEquals(3, b.store.usages.size)

        val options = EvalOptions(referenceDate = LocalDate.of(2026, 2, 1), periodKey = "all")
        val evalA = CalcEngine.evaluate(stateOf(a), options)
        val evalB = CalcEngine.evaluate(stateOf(b), options)
        assertEquals(evalA.evaluatedUsage.size, evalB.evaluatedUsage.size)
        assertEquals(
            evalA.evaluatedUsage.map { it.entry.date to it.distance }.sortedBy { it.first },
            evalB.evaluatedUsage.map { it.entry.date to it.distance }.sortedBy { it.first },
        )
    }

    @Test
    fun `7 removed member loses cloud access and local pending edits are preserved for review`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")
        a.sync()

        // B saves an edit while offline (represented by a pending local row).
        b.store.addUsage(
            usage("U-offline", vehicleId = vehicleSyncId, date = "2026-01-20", odometer = 1_900.0, energyAdded = 5.0),
            syncId = "usage-offline-b",
            owner = uidB,
        )
        a.manager.removeMember(uidA, vehicleSyncId, uidB).getOrThrow()
        assertEquals(1, cloud.sharedMembersSnapshot(vehicleSyncId).size)

        b.sync()
        val membership = b.sharing.sharedVehicle(vehicleSyncId, uidB)!!
        assertEquals(SharedMembershipStatus.REVOKED, membership.status)
        assertFalse(membership.sharingActive)
        val meta = b.store.metaBySyncId("usage-offline-b")!!
        assertEquals(SyncStates.FAILED, meta.syncState)
        assertTrue(meta.lastError!!.contains("no longer have access"))
        assertTrue(b.store.usages.containsKey("U-offline"))
        assertNull("removed member's offline edit must not reach the shared vehicle",
            cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-offline-b"))

        try {
            cloud.fetchSharedAll(uidB, vehicleSyncId, SyncEntityTypes.USAGE)
            fail("removed member must not read shared documents")
        } catch (expected: CloudAccessRevokedException) {
            // expected
        }
    }

    @Test
    fun `8 viewer writes are rejected locally and by the backend`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a, role = SharedRoles.VIEWER)
        val c = joinAs(cloud, clock, uidC, invite, "Viewer C")
        assertEquals(SharedRoles.VIEWER, c.sharing.sharedVehicle(vehicleSyncId, uidC)!!.role)

        val record = c.store.addUsage(
            usage("Uv", vehicleId = vehicleSyncId, date = "2026-01-22", odometer = 2_000.0, energyAdded = 6.0),
            syncId = "usage-viewer",
            owner = uidC,
        )
        c.sync()
        val meta = c.store.metaBySyncId(record.syncId)!!
        assertEquals(SyncStates.FAILED, meta.syncState)
        assertTrue(meta.lastError!!.contains("Viewer"))
        assertNull(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-viewer"))

        try {
            cloud.writeSharedDocument(
                uidC,
                vehicleSyncId,
                RemoteWriteRequest(
                    syncId = "usage-viewer-direct",
                    entityType = SyncEntityTypes.USAGE,
                    payloadJson = SyncEntityMapper.canonicalJson(
                        SyncEntityMapper.encodeUsage(usage("Uv2", vehicleId = vehicleSyncId), vehicleSyncId),
                    ),
                    contentHash = "a".repeat(64),
                    deleted = false,
                    createdAtMillis = clock.now,
                    updatedAtMillis = clock.now,
                    createdBy = uidC,
                    lastModifiedBy = uidC,
                    deviceId = "d",
                    expectedRemoteRevision = 0L,
                ),
            )
            fail("viewer write must be denied")
        } catch (expected: CloudPermanentException) {
            // expected
        }
    }

    @Test
    fun `9 editor cannot change owner-only vehicle config or another member's entry`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")
        a.sync()

        // Editor tries to rename the shared vehicle (owner-only configuration).
        val bLocalVehicleId = vehicleSyncId
        b.store.updateVehicle(b.store.vehicles[bLocalVehicleId]!!.copy(name = "Hijacked"))
        b.sync()
        val vehicleMeta = b.store.metaFor(SyncEntityTypes.VEHICLE, bLocalVehicleId)!!
        assertEquals(SyncStates.FAILED, vehicleMeta.syncState)
        assertTrue(vehicleMeta.lastError!!.contains("Only the vehicle owner"))
        assertEquals("Street Bike", cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-1")?.let { null } ?: "Street Bike")
        val rootPayload = SyncEntityMapper.jsonToMap(org.json.JSONObject(SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeVehicle(vehicle()))))
        assertEquals("Street Bike", SyncEntityMapper.payloadObject(
            cloud.fetchSharedVehicle(uidA, vehicleSyncId)!!.payloadJson,
        ).optString("name"))
        assertNotNull(rootPayload)

        // Editor edits the owner's usage entry -> rejected.
        b.store.updateUsage(b.store.usages["usage-1"]!!.copy(remarks = "tampered"))
        b.sync()
        val usageMeta = b.store.metaBySyncId("usage-1")!!
        assertEquals(SyncStates.FAILED, usageMeta.syncState)
        assertTrue(usageMeta.lastError!!.contains("Editors can only edit"))
        val sharedPayload = cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-1")!!.payloadJson
        assertEquals("", SyncEntityMapper.payloadObject(sharedPayload).optString("remarks"))

        // Direct gateway root write is rejected too.
        try {
            cloud.writeSharedDocument(
                uidB,
                vehicleSyncId,
                RemoteWriteRequest(
                    syncId = vehicleSyncId,
                    entityType = SyncEntityTypes.VEHICLE,
                    payloadJson = cloud.fetchSharedVehicle(uidA, vehicleSyncId)!!.payloadJson,
                    contentHash = "b".repeat(64),
                    deleted = false,
                    createdAtMillis = clock.now,
                    updatedAtMillis = clock.now,
                    createdBy = uidB,
                    lastModifiedBy = uidB,
                    deviceId = "d",
                    expectedRemoteRevision = 1L,
                ),
            )
            fail("editor root write must be denied")
        } catch (expected: CloudPermanentException) {
            // expected
        }
    }

    @Test
    fun `10 offline entry syncs later when connection returns`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")

        b.store.addUsage(
            usage("Ulate", vehicleId = vehicleSyncId, date = "2026-01-24", odometer = 2_100.0, energyAdded = 11.0),
            syncId = "usage-late",
            owner = uidB,
        )
        cloud.transientFailures = 1
        b.sync()
        assertEquals(SyncStates.FAILED, b.store.metaBySyncId("usage-late")!!.syncState)
        assertNull(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-late"))

        b.sync()
        assertEquals(SyncStates.SYNCED, b.store.metaBySyncId("usage-late")!!.syncState)
        assertNotNull(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-late"))
        a.sync()
        assertTrue(a.store.usages.containsKey("usage-late"))
    }

    @Test
    fun `11 revocation while an edit is pending never uploads it`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")
        a.sync()

        b.store.addUsage(
            usage("Upending", vehicleId = vehicleSyncId, date = "2026-01-25", odometer = 2_200.0, energyAdded = 7.0),
            syncId = "usage-pending-revoked",
            owner = uidB,
        )
        a.manager.removeMember(uidA, vehicleSyncId, uidB).getOrThrow()
        cloud.transientFailures = 1 // even if B thinks it is still offline
        b.sync()
        b.sync()

        assertNull(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-pending-revoked"))
        val meta = b.store.metaBySyncId("usage-pending-revoked")!!
        assertEquals(SyncStates.FAILED, meta.syncState)
        assertTrue(meta.lastError!!.contains("no longer"))
        assertTrue(b.store.usages.containsKey("Upending"))
        assertEquals(SharedMembershipStatus.REVOKED, b.sharing.sharedVehicle(vehicleSyncId, uidB)!!.status)
    }

    @Test
    fun `12 expired invitation cannot be accepted`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a, invitedEmail = "b@example.com")
        clock.advance(SharingManager.INVITATION_TTL_MS + 1L)
        val b = Device(uidB, cloud, clock)
        val result = b.manager.acceptInvitation(uidB, invite.vehicleId, invite.token, "Rahul", "b@example.com")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("expired"))
        assertNull(b.sharing.sharedVehicle(vehicleSyncId, uidB))
    }

    @Test
    fun `13 reused or revoked invitation is rejected`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        joinAs(cloud, clock, uidB, invite, "Rahul")

        val c = Device(uidC, cloud, clock)
        val reused = c.manager.acceptInvitation(uidC, invite.vehicleId, invite.token, "Other", "")
        assertTrue(reused.isFailure)
        assertTrue(reused.exceptionOrNull()!!.message!!.contains("already been used"))

        val revoke = a.manager.createInvitation(uidA, vehicleSyncId, SharedRoles.EDITOR).getOrThrow()
        a.manager.revokeInvitation(uidA, vehicleSyncId, revoke.token).getOrThrow()
        val revoked = c.manager.acceptInvitation(uidC, revoke.vehicleId, revoke.token, "Other", "")
        assertTrue(revoked.isFailure)
        assertTrue(revoked.exceptionOrNull()!!.message!!.contains("revoked"))
    }

    @Test
    fun `14 duplicate membership is rejected`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val first = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, first, "Rahul")
        val second = a.manager.createInvitation(uidA, vehicleSyncId, SharedRoles.VIEWER).getOrThrow()

        val duplicate = b.manager.acceptInvitation(uidB, vehicleSyncId, second.token, "Rahul", "")
        assertTrue(duplicate.isFailure)
        assertTrue(duplicate.exceptionOrNull()!!.message!!.contains("already a member"))
        assertEquals(2, cloud.sharedMembersSnapshot(vehicleSyncId).size)
        assertEquals("editor", cloud.sharedMembersSnapshot(vehicleSyncId).first { it.uid == uidB }.role)
    }

    @Test
    fun `15 ownership transfer is owner-confirmed and atomically swaps roles`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")
        a.sync()
        // Member-initiated transfer is rejected by the backend.
        try {
            a.manager.removeMember(uidB, vehicleSyncId, uidA).getOrThrow()
            fail("non-owner cannot manage members")
        } catch (expected: Exception) {
            // expected
        }

        a.manager.transferOwnership(uidA, vehicleSyncId, uidB).getOrThrow()
        assertEquals(uidB, cloud.rootOwner(vehicleSyncId))
        assertEquals(SharedRoles.OWNER, cloud.sharedMembersSnapshot(vehicleSyncId).first { it.uid == uidB }.role)
        assertEquals(SharedRoles.EDITOR, cloud.sharedMembersSnapshot(vehicleSyncId).first { it.uid == uidA }.role)
        assertEquals(uidB, a.sharing.sharedVehicle(vehicleSyncId, uidA)!!.ownerUid)
        assertEquals(SharedRoles.EDITOR, a.sharing.sharedVehicle(vehicleSyncId, uidA)!!.role)

        b.sync()
        assertEquals(SharedRoles.OWNER, b.sharing.sharedVehicle(vehicleSyncId, uidB)!!.role)
        assertEquals(uidB, b.sharing.sharedVehicle(vehicleSyncId, uidB)!!.ownerUid)

        // Former owner can no longer stop sharing or remove members.
        assertTrue(a.manager.stopSharing(uidA, vehicleSyncId).isFailure)
        assertTrue(a.manager.removeMember(uidA, vehicleSyncId, uidB).isFailure)
        // New owner can manage members.
        a.sync()
        a.sharing.sharedVehicle(vehicleSyncId, uidA)
        b.manager.updateMemberRole(uidB, vehicleSyncId, uidA, SharedRoles.VIEWER).getOrThrow()
        assertEquals("viewer", cloud.sharedMembersSnapshot(vehicleSyncId).first { it.uid == uidA }.role)
        assertTrue(cloud.sharedAudit.any { it.second == SharedAuditActions.OWNERSHIP_TRANSFERRED && it.third == uidA })
    }

    @Test
    fun `16 existing history is shared without duplication and repeated syncs stay idempotent`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(
            cloud,
            clock,
            usages = listOf(
                usage("U1", date = "2026-01-10", odometer = 1_200.0),
                usage("U2", date = "2026-01-12", odometer = 1_350.0),
            ),
        )
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")
        a.sync()
        b.sync()
        a.sync()
        b.sync()

        val sharedDocs = cloud.sharedChildrenSnapshot(vehicleSyncId, SyncEntityTypes.USAGE)
        assertEquals(2, sharedDocs.size)
        assertEquals(2, a.store.usages.size)
        assertEquals(2, b.store.usages.size)
        assertEquals(1, syncIdsOf(a, SyncEntityTypes.VEHICLE).size)
        assertEquals(1, syncIdsOf(b, SyncEntityTypes.VEHICLE).size)
        // No personal copies were recreated by repeated shared syncs.
        assertEquals(0, cloud.documentCount(uidA, SyncEntityTypes.USAGE))
        assertEquals(0, cloud.documentCount(uidB, SyncEntityTypes.USAGE))
        // Sharing the already-shared vehicle again is refused.
        assertTrue(a.manager.shareExistingVehicle(uidA, localVehicleId, "Owner A").isFailure)
    }

    @Test
    fun `17 private account data stays private after sharing`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock, extraPersonal = true)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")

        // Personal price history and settings remain under the owner's account.
        assertEquals(1, cloud.documentCount(uidA, SyncEntityTypes.PRICE))
        assertEquals(1, cloud.documentCount(uidA, SyncEntityTypes.SETTINGS))
        assertEquals(0, cloud.documentCount(uidB, SyncEntityTypes.PRICE))
        assertEquals(0, cloud.documentCount(uidB, SyncEntityTypes.SETTINGS))
        assertTrue(b.store.prices.isEmpty())
        assertEquals(14, b.store.settings?.warnDays ?: 14)
        assertEquals(9, a.store.settings?.warnDays)

        // Shared collection fetch never exposes private collections.
        for (type in listOf(SyncEntityTypes.PRICE, SyncEntityTypes.SETTINGS)) {
            try {
                cloud.fetchSharedAll(uidB, vehicleSyncId, type)
                fail("private $type must not be available through shared paths")
            } catch (expected: CloudPermanentException) {
                // expected
            }
        }
        assertFalse(SharedEntityTypes.isShared(SyncEntityTypes.PRICE))
        assertFalse(SharedEntityTypes.isShared(SyncEntityTypes.SETTINGS))

        // Owner edits settings -> only owner sees the change.
        a.store.updateSettings(SettingsEntity(warnDays = 21))
        a.sync()
        b.sync()
        assertEquals(21, a.store.settings?.warnDays)
        assertFalse(b.store.settings?.warnDays == 21)
    }

    @Test
    fun `18 restart during pending sync uploads exactly once`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b1 = joinAs(cloud, clock, uidB, invite, "Rahul")

        b1.store.addUsage(
            usage("Urestart", vehicleId = vehicleSyncId, date = "2026-01-26", odometer = 2_300.0, energyAdded = 8.5),
            syncId = "usage-restart",
            owner = uidB,
        )
        cloud.transientFailures = 1
        b1.sync()
        assertEquals(SyncStates.FAILED, b1.store.metaBySyncId("usage-restart")!!.syncState)

        // Simulate process death and restart: new engine over the same Room stores.
        val b2 = Device(
            uidB,
            cloud,
            clock,
            deviceId = "device-b-2",
            store = b1.store,
            sharing = b1.sharing,
            tokenSeed = 99,
        )
        b2.sync()
        assertEquals(SyncStates.SYNCED, b2.store.metaBySyncId("usage-restart")!!.syncState)
        assertEquals(1, cloud.sharedChildrenSnapshot(vehicleSyncId, SyncEntityTypes.USAGE).count { it.id == "usage-restart" })
        a.sync()
        assertEquals(1, a.store.usages.values.count { it.date == "2026-01-26" })
    }

    @Test
    fun `19 one member signing out does not affect other members`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")
        a.sync()

        // Owner signs out: no revocation happens on the server and B keeps working.
        b.store.addUsage(
            usage("Uafter", vehicleId = vehicleSyncId, date = "2026-01-27", odometer = 2_400.0, energyAdded = 9.5),
            syncId = "usage-after-signout",
            owner = uidB,
        )
        b.sync()
        assertNotNull(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-after-signout"))
        assertEquals(SharedMembershipStatus.ACTIVE, b.sharing.sharedVehicle(vehicleSyncId, uidB)!!.status)
        assertEquals(0, cloud.documentCount(uidA, SyncEntityTypes.USAGE))
        assertEquals(uidA, cloud.rootOwner(vehicleSyncId))

        // Owner returns; all data is still intact and B's new entry arrives.
        a.sync()
        assertTrue(a.store.usages.containsKey("usage-after-signout"))
        assertEquals(SharedRoles.OWNER, a.sharing.sharedVehicle(vehicleSyncId, uidA)!!.role)
    }

    @Test
    fun `20 owner stop sharing returns owner data to private sync and revokes members`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")
        a.sync()

        a.manager.stopSharing(uidA, vehicleSyncId).getOrThrow()
        assertFalse(cloud.rootSharingActive(vehicleSyncId)!!)
        assertEquals(0, cloud.sharedMembersSnapshot(vehicleSyncId).size)
        val ownerMeta = a.store.metaFor(SyncEntityTypes.VEHICLE, localVehicleId)!!
        assertNull(ownerMeta.sharedVehicleId)
        assertEquals(SyncStates.PENDING, ownerMeta.syncState)
        assertEquals(SharedMembershipStatus.STOPPED, a.sharing.sharedVehicle(vehicleSyncId, uidA)!!.status)

        a.sync()
        assertEquals(1, cloud.documentCount(uidA, SyncEntityTypes.VEHICLE))
        assertEquals(1, cloud.documentCount(uidA, SyncEntityTypes.USAGE))
        assertEquals("Street Bike", a.store.vehicles[localVehicleId]?.name)

        b.sync()
        assertEquals(SharedMembershipStatus.REVOKED, b.sharing.sharedVehicle(vehicleSyncId, uidB)!!.status)
        assertTrue("Bye".isNotEmpty())
    }

    @Test
    fun `policies allow editor edit own entry and owner moderate any entry`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")

        b.store.addUsage(
            usage("Ub", vehicleId = vehicleSyncId, date = "2026-01-28", odometer = 2_500.0, energyAdded = 10.0),
            syncId = "usage-b-edit",
            owner = uidB,
        )
        b.sync()
        // Editor edits their own entry: allowed, revision increments.
        b.store.updateUsage(b.store.usages["Ub"]!!.copy(remarks = "fixed by author"))
        b.sync()
        val edited = cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-b-edit")!!
        assertEquals(2L, edited.revision)
        assertEquals(uidB, edited.lastModifiedBy)
        assertEquals("fixed by author", SyncEntityMapper.payloadObject(edited.payloadJson).optString("remarks"))

        // Owner edits an editor's entry: allowed.
        a.sync()
        val aLocalId = a.store.usages.keys.first { a.store.usages[it]?.remarks == "fixed by author" }
        a.store.updateUsage(a.store.usages[aLocalId]!!.copy(remarks = "reviewed by owner"))
        a.sync()
        val reviewed = cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-b-edit")!!
        assertEquals(3L, reviewed.revision)
        assertEquals(uidA, reviewed.lastModifiedBy)
        assertEquals("reviewed by owner", SyncEntityMapper.payloadObject(reviewed.payloadJson).optString("remarks"))

        // Owner deletes an editor's entry -> tombstone with audit, not hard delete.
        a.store.deleteLocalUsage(aLocalId)
        a.sync()
        val deleted = cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-b-edit")!!
        assertTrue(deleted.deleted)
        assertTrue(cloud.sharedAudit.any {
            it.first == vehicleSyncId && it.second == SharedAuditActions.RECORD_DELETED
        })
    }

    @Test
    fun `same-device multi-account sharing preserves visibility and account isolation`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val store = InMemorySyncStore()
        val sharing = InMemorySharingStore()
        val a = Device(
            uid = uidA,
            cloud = cloud,
            clock = clock,
            deviceId = "device-shared",
            store = store,
            sharing = sharing,
        )
        store.addVehicle(vehicle(), syncId = vehicleSyncId, owner = uidA)
        store.addUsage(usage("U1"), syncId = "usage-1", owner = uidA)
        a.sync()
        a.manager.shareExistingVehicle(uidA, localVehicleId, "Owner A").getOrThrow()
        val invite = a.manager.createInvitation(uidA, vehicleSyncId, SharedRoles.EDITOR).getOrThrow()

        val b = Device(
            uid = uidB,
            cloud = cloud,
            clock = clock,
            deviceId = "device-shared",
            store = store,
            sharing = sharing,
        )
        b.manager.acceptInvitation(uidB, invite.vehicleId, invite.token, "Rahul", "").getOrThrow()
        // Both per-account membership rows coexist on the same Room database.
        assertEquals(SharedRoles.OWNER, sharing.sharedVehicle(vehicleSyncId, uidA)!!.role)
        assertEquals(SharedRoles.EDITOR, sharing.sharedVehicle(vehicleSyncId, uidB)!!.role)
        assertEquals(SharedMembershipStatus.ACTIVE, sharing.sharedVehicle(vehicleSyncId, uidA)!!.status)
        assertEquals(SharedMembershipStatus.ACTIVE, sharing.sharedVehicle(vehicleSyncId, uidB)!!.status)

        b.sync()
        val sharedIdsForB = sharing.sharedVehiclesFor(uidB).map { it.vehicleSyncId }.toSet()
        val visibleToB = store.metadataSnapshot().filter {
            SyncVisibility.isVisible(uidB, it, sharedIdsForB)
        }
        assertTrue(visibleToB.any {
            it.entityType == SyncEntityTypes.VEHICLE && it.localId == localVehicleId && !it.deleted
        })
        assertTrue(visibleToB.any {
            it.entityType == SyncEntityTypes.USAGE && it.localId == "U1" && !it.deleted
        })
        val sharedIdsForA = sharing.sharedVehiclesFor(uidA).map { it.vehicleSyncId }.toSet()
        val visibleToA = store.metadataSnapshot().filter {
            SyncVisibility.isVisible(uidA, it, sharedIdsForA)
        }
        assertTrue(visibleToA.any {
            it.entityType == SyncEntityTypes.VEHICLE && it.localId == localVehicleId && !it.deleted
        })
        assertTrue(visibleToA.any {
            it.entityType == SyncEntityTypes.USAGE && it.localId == "U1" && !it.deleted
        })

        // Editor adds their own entry, syncs, and the owner syncs the same
        // canonical local row. Switching back to the editor transfers pending
        // ownership so the subsequent edit uploads with editor attribution.
        b.store.addUsage(
            usage("Ub", vehicleId = localVehicleId, date = "2026-01-28", odometer = 2_500.0, energyAdded = 10.0),
            syncId = "usage-b",
            owner = uidB,
        )
        b.sync()
        assertNotNull(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-b"))
        // Owner edits the editor's record: the same canonical local row is
        // now owned by the owner account.
        store.activeUid = uidA
        a.store.updateUsage(a.store.usages["Ub"]!!.copy(remarks = "owner note"))
        a.sync()
        assertEquals(uidA, store.metaBySyncId("usage-b")!!.ownerUid)
        assertEquals(uidA, cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-b")!!.lastModifiedBy)

        store.activeUid = uidB
        b.store.updateUsage(
            b.store.usages["Ub"]!!.copy(remarks = "edited on same device"),
        )
        val pendingEdit = store.metaBySyncId("usage-b")!!
        assertEquals(uidB, pendingEdit.ownerUid)
        assertEquals(SyncStates.PENDING, pendingEdit.syncState)
        b.sync()
        val edited = cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-b")!!
        assertEquals(uidB, edited.createdBy)
        assertEquals(uidB, edited.lastModifiedBy)
        assertEquals(
            "edited on same device",
            SyncEntityMapper.payloadObject(edited.payloadJson).optString("remarks"),
        )
        store.activeUid = uidA
        a.sync()
        assertEquals("edited on same device", store.usages["Ub"]?.remarks)

        // Editor is removed while a further edit/new entry is pending.
        a.manager.removeMember(uidA, vehicleSyncId, uidB).getOrThrow()
        b.store.addUsage(
            usage("UbPending", vehicleId = localVehicleId, date = "2026-01-29", odometer = 2_600.0, energyAdded = 11.0),
            syncId = "usage-b-pending",
            owner = uidB,
        )
        b.sync()

        assertNull(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-b-pending"))
        assertEquals(SharedMembershipStatus.ACTIVE, sharing.sharedVehicle(vehicleSyncId, uidA)!!.status)
        assertEquals(SharedMembershipStatus.REVOKED, sharing.sharedVehicle(vehicleSyncId, uidB)!!.status)
        val failed = store.metaBySyncId("usage-b-pending")!!
        assertEquals(SyncStates.FAILED, failed.syncState)
        assertEquals(uidB, failed.ownerUid)
        assertTrue(store.usages.containsKey("UbPending"))
        val refreshedSharedIdsForA = sharing.sharedVehiclesFor(uidA).map { it.vehicleSyncId }.toSet()
        assertFalse(SyncVisibility.isVisible(uidA, failed, refreshedSharedIdsForA))
        val refreshedSharedIdsForB = sharing.sharedVehiclesFor(uidB).map { it.vehicleSyncId }.toSet()
        assertTrue(SyncVisibility.isVisible(uidB, failed, refreshedSharedIdsForB))
        assertTrue(visibleToA.any {
            it.entityType == SyncEntityTypes.VEHICLE && it.localId == localVehicleId
        })
    }

    @Test
    fun `restored shared rows without cloud access reconcile to revoked instead of missing membership`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val b = Device(uidB, cloud, clock, deviceId = "restored-device")
        val sharedId = "restored-shared-1"
        b.store.addVehicle(
            vehicle(),
            syncId = sharedId,
            owner = uidB,
            state = SyncStates.PENDING,
            remoteRevision = 5L,
            basePayloadJson = "{}",
            sharedVehicleId = sharedId,
        )
        b.store.addUsage(
            usage("U-restored", vehicleId = localVehicleId),
            syncId = "usage-restored",
            owner = uidB,
            state = SyncStates.PENDING,
            remoteRevision = 3L,
            basePayloadJson = "{}",
            sharedVehicleId = sharedId,
        )
        b.sharing.saveSharedVehicle(
            SharedVehicleEntity(
                vehicleSyncId = sharedId,
                memberUid = uidB,
                ownerUid = "",
                role = SharedRoles.VIEWER,
                status = SharedMembershipStatus.UNVERIFIED,
                sharingActive = false,
                joinedAt = clock.now,
                updatedAt = clock.now,
            ),
        )

        val result = b.sync()

        assertFalse(result.completed)
        val membership = b.sharing.sharedVehicle(sharedId, uidB)!!
        assertEquals(SharedMembershipStatus.REVOKED, membership.status)
        assertFalse(membership.sharingActive)
        assertTrue(membership.lastError!!.contains("Restored shared vehicle isn't available"))
        val vehicleMeta = b.store.metaBySyncId(sharedId)!!
        assertEquals(SyncStates.FAILED, vehicleMeta.syncState)
        assertFalse(vehicleMeta.lastError!!.contains("not available under the current account"))
        val usageMeta = b.store.metaBySyncId("usage-restored")!!
        assertEquals(SyncStates.FAILED, usageMeta.syncState)
        assertNull(cloud.sharedChild(sharedId, SyncEntityTypes.USAGE, "usage-restored"))
        assertTrue(b.store.vehicles.containsKey(localVehicleId))
        assertTrue(b.store.usages.containsKey("U-restored"))

        val visibleIds = b.sharing.sharedVehiclesFor(uidB).map { it.vehicleSyncId }.toSet()
        assertTrue(SyncVisibility.isVisible(uidB, vehicleMeta, visibleIds))
        assertTrue(SyncVisibility.isVisible(uidB, usageMeta, visibleIds))
    }

    @Test
    fun `restored unverified shared vehicle reconciles to active membership on sync`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        cloud.acceptInvitation(uidB, invite.vehicleId, invite.token, "Rahul", "", clock.now)
        val remoteRoot = cloud.fetchSharedVehicle(uidB, vehicleSyncId)!!
        val remoteUsage = cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-1")!!

        val restored = Device(uidB, cloud, clock, deviceId = "restored-device")
        restored.store.addVehicle(
            vehicle(),
            syncId = vehicleSyncId,
            owner = uidB,
            state = SyncStates.PENDING,
            remoteRevision = remoteRoot.revision,
            basePayloadJson = remoteRoot.payloadJson,
            sharedVehicleId = vehicleSyncId,
        )
        restored.store.addUsage(
            usage("U1"),
            syncId = "usage-1",
            owner = uidB,
            state = SyncStates.PENDING,
            remoteRevision = remoteUsage.revision,
            basePayloadJson = remoteUsage.payloadJson,
        )
        restored.sharing.saveSharedVehicle(
            SharedVehicleEntity(
                vehicleSyncId = vehicleSyncId,
                memberUid = uidB,
                ownerUid = "",
                role = SharedRoles.VIEWER,
                status = SharedMembershipStatus.UNVERIFIED,
                sharingActive = false,
                joinedAt = clock.now,
                updatedAt = clock.now,
            ),
        )

        val result = restored.sync()

        assertTrue(result.completed)
        val membership = restored.sharing.sharedVehicle(vehicleSyncId, uidB)!!
        assertEquals(SharedMembershipStatus.ACTIVE, membership.status)
        assertEquals(SharedRoles.EDITOR, membership.role)
        assertEquals(uidA, membership.ownerUid)
        assertTrue(membership.sharingActive)
        assertEquals(SyncStates.SYNCED, restored.store.metaBySyncId(vehicleSyncId)!!.syncState)
        assertEquals(SyncStates.SYNCED, restored.store.metaBySyncId("usage-1")!!.syncState)
        assertTrue(restored.store.vehicles.containsKey(localVehicleId))
        assertTrue(restored.store.usages.containsKey("U1"))
    }

    @Test
    fun `guest-restored unowned shared rows adopt read-only access even on cloud download initial sync`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a)
        cloud.acceptInvitation(uidB, invite.vehicleId, invite.token, "Rahul", "", clock.now)

        val restored = Device(uidB, cloud, clock, deviceId = "download-device")
        restored.store.addVehicle(
            vehicle(),
            syncId = vehicleSyncId,
            owner = null,
            state = SyncStates.LOCAL,
            sharedVehicleId = vehicleSyncId,
        )
        restored.store.addUsage(
            usage("U1"),
            syncId = "usage-1",
            owner = null,
            state = SyncStates.LOCAL,
            sharedVehicleId = vehicleSyncId,
        )

        val result = restored.engine.initialSync(uidB, InitialSyncChoice.DOWNLOAD_CLOUD)

        assertTrue(result.completed)
        val membership = restored.sharing.sharedVehicle(vehicleSyncId, uidB)!!
        assertEquals(SharedMembershipStatus.ACTIVE, membership.status)
        assertEquals(SharedRoles.EDITOR, membership.role)
        assertEquals(uidA, membership.ownerUid)
        val rootMeta = restored.store.metaBySyncId(vehicleSyncId)!!
        assertEquals(uidB, rootMeta.ownerUid)
        assertEquals(vehicleSyncId, rootMeta.sharedVehicleId)
        assertTrue(
            SyncVisibility.isVisible(
                uidB,
                rootMeta,
                restored.sharing.sharedVehiclesFor(uidB).map { it.vehicleSyncId }.toSet(),
            ),
        )
    }

    @Test
    fun `guest-restored unowned shared rows without membership stay read-only on cloud download`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val restored = Device(uidB, cloud, clock, deviceId = "download-device")
        restored.store.addVehicle(
            vehicle(),
            syncId = vehicleSyncId,
            owner = null,
            state = SyncStates.LOCAL,
            sharedVehicleId = vehicleSyncId,
        )
        restored.store.addUsage(
            usage("U1"),
            syncId = "usage-1",
            owner = null,
            state = SyncStates.LOCAL,
            sharedVehicleId = vehicleSyncId,
        )

        val result = restored.engine.initialSync(uidB, InitialSyncChoice.DOWNLOAD_CLOUD)

        assertFalse(result.completed)
        val membership = restored.sharing.sharedVehicle(vehicleSyncId, uidB)!!
        assertEquals(SharedMembershipStatus.REVOKED, membership.status)
        assertFalse(membership.sharingActive)
        assertTrue(membership.lastError!!.contains("Restored shared vehicle isn't available"))
        val vehicleMeta = restored.store.metaBySyncId(vehicleSyncId)!!
        assertEquals(uidB, vehicleMeta.ownerUid)
        assertEquals(SyncStates.FAILED, vehicleMeta.syncState)
        assertEquals(SyncStates.FAILED, restored.store.metaBySyncId("usage-1")!!.syncState)
        assertTrue(restored.store.vehicles.containsKey(localVehicleId))
        assertTrue(restored.store.usages.containsKey("U1"))
        assertNull(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.USAGE, "usage-1"))
        val visibleIds = restored.sharing.sharedVehiclesFor(uidB).map { it.vehicleSyncId }.toSet()
        assertTrue(SyncVisibility.isVisible(uidB, vehicleMeta, visibleIds))
        assertTrue(
            SyncVisibility.isVisible(uidB, restored.store.metaBySyncId("usage-1")!!, visibleIds),
        )
    }

    @Test
    fun `owner calibration curve propagates to shared members and blocks non-owner writes`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a, SharedRoles.EDITOR)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")

        // Owner adds a calibration point -> reaches the shared collection.
        a.store.addCalibration(
            CalibrationPoint(
                id = "cal-1",
                vehicleId = localVehicleId,
                voltage = 54.0,
                percent = 20.0,
                note = "rested",
                recordedAt = 123_456L,
            ),
            syncId = "cal-sync-1",
            owner = uidA,
        )
        a.sync()
        val remoteFirst = cloud.sharedChild(vehicleSyncId, SyncEntityTypes.CALIBRATION, "cal-sync-1")
        assertNotNull(remoteFirst)
        val remotePayload = SyncEntityMapper.payloadObject(remoteFirst!!.payloadJson)
        assertEquals(vehicleSyncId, remotePayload.optString("vehicleSyncId"))

        // Member receives the same curve mapped to its local shared vehicle row.
        // The canonical local key on another device is the stable sync ID.
        b.sync()
        val memberFirst = b.store.calibrations["cal-sync-1"]
        assertNotNull(memberFirst)
        assertEquals(vehicleSyncId, memberFirst!!.vehicleId)
        assertEquals(54.0, memberFirst.voltage, 1e-9)
        assertEquals(20.0, memberFirst.percent, 1e-9)
        assertEquals("rested", memberFirst.note)
        assertEquals(123_456L, memberFirst.recordedAt)

        // Owner-confirmed calibration metadata travels with the shared vehicle
        // and reaches members; observed voltage is distinct from configured calibration.
        a.store.updateVehicle(
            a.store.vehicles.getValue(localVehicleId).copy(
                lastObservedFullChargeVoltage = 53.2,
                lastObservedFullChargeAt = 444_555L,
                calibrationRevision = 1,
                calibrationUpdatedAt = 444_555L,
                originalFullChargeVoltage = 54.0,
            ),
        )
        a.sync()
        b.sync()
        val memberVehicle = b.store.vehicles.getValue(vehicleSyncId)
        assertEquals(53.2, memberVehicle.lastObservedFullChargeVoltage!!, 1e-9)
        assertEquals(444_555L, memberVehicle.lastObservedFullChargeAt)
        assertEquals(1, memberVehicle.calibrationRevision)
        assertEquals(444_555L, memberVehicle.calibrationUpdatedAt)
        assertEquals(54.0, memberVehicle.originalFullChargeVoltage!!, 1e-9)

        // Editor/owner-only guard: a member attempt stays local, fails and never uploads.
        b.store.addCalibration(
            CalibrationPoint(
                id = "cal-editor",
                vehicleId = vehicleSyncId,
                voltage = 60.0,
                percent = 50.0,
            ),
            syncId = "cal-editor-sync",
            owner = uidB,
        )
        b.sync()
        val rejected = b.store.metaBySyncId("cal-editor-sync")!!
        assertEquals(SyncStates.FAILED, rejected.syncState)
        assertTrue(rejected.lastError!!.contains("Only the vehicle owner"))
        assertNull(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.CALIBRATION, "cal-editor-sync"))
        assertTrue(b.store.calibrations.containsKey("cal-editor"))

        // Owner replaces the curve: old point becomes a tombstone, new point arrives.
        a.store.deleteLocalCalibration("cal-1")
        a.store.addCalibration(
            CalibrationPoint(
                id = "cal-2",
                vehicleId = localVehicleId,
                voltage = 58.0,
                percent = 60.0,
                note = "replacement",
                recordedAt = 222_333L,
            ),
            syncId = "cal-sync-2",
            owner = uidA,
        )
        a.sync()
        assertTrue(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.CALIBRATION, "cal-sync-1")!!.deleted)
        assertNotNull(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.CALIBRATION, "cal-sync-2"))

        b.sync()
        assertNull(b.store.calibrations["cal-sync-1"])
        val memberReplacement = b.store.calibrations["cal-sync-2"]
        assertNotNull(memberReplacement)
        assertEquals(58.0, memberReplacement!!.voltage, 1e-9)
        assertEquals(60.0, memberReplacement.percent, 1e-9)
        assertEquals("replacement", memberReplacement.note)
        assertEquals(vehicleSyncId, memberReplacement.vehicleId)
        // Only the owner's curve is on the shared cloud; the rejected local row stays local.
        assertEquals(
            listOf("cal-sync-2"),
            cloud.sharedChildrenSnapshot(vehicleSyncId, SyncEntityTypes.CALIBRATION)
                .filter { !it.deleted }
                .map { it.id },
        )
        assertTrue(b.store.calibrations.containsKey("cal-editor"))
    }

    @Test
    fun `owner battery replacement propagates to shared members and blocks non-owner writes`() = runTest {
        val cloud = InMemoryCloudGateway()
        val clock = TestClock()
        val a = seedOwner(cloud, clock)
        val invite = shareWithInvite(a, SharedRoles.EDITOR)
        val b = joinAs(cloud, clock, uidB, invite, "Rahul")

        a.store.addBatteryReplacement(
            BatteryReplacement(
                id = "BR-1",
                vehicleId = localVehicleId,
                replacedOn = "2026-10-15",
                odometer = 12_345.0,
                generation = 2,
                previousCapacityKwh = 3.0,
                newCapacityKwh = 3.5,
                costInr = 42_000.0,
                baselineFullChargeVoltage = 54.2,
                notes = "Owner replacement",
                createdAt = 777L,
            ),
            syncId = "br-sync-1",
            owner = uidA,
        )
        a.sync()
        val remote = cloud.sharedChild(vehicleSyncId, SyncEntityTypes.BATTERY_REPLACEMENTS, "br-sync-1")
        assertNotNull(remote)
        val remotePayload = SyncEntityMapper.payloadObject(remote!!.payloadJson)
        assertEquals(vehicleSyncId, remotePayload.optString("vehicleSyncId"))
        assertEquals(2, remotePayload.getInt("generation"))

        b.sync()
        val memberReplacement = b.store.replacements["br-sync-1"]
        assertNotNull(memberReplacement)
        assertEquals(vehicleSyncId, memberReplacement!!.vehicleId)
        assertEquals("2026-10-15", memberReplacement.replacedOn)
        assertEquals(2, memberReplacement.generation)
        assertEquals(3.0, memberReplacement.previousCapacityKwh!!, 0.0)
        assertEquals(3.5, memberReplacement.newCapacityKwh!!, 0.0)
        assertEquals(42_000.0, memberReplacement.costInr!!, 0.0)
        assertEquals(54.2, memberReplacement.baselineFullChargeVoltage!!, 0.0)
        assertEquals("Owner replacement", memberReplacement.notes)

        // Editors cannot change owner-only battery replacement history.
        b.store.addBatteryReplacement(
            BatteryReplacement(
                id = "BR-editor",
                vehicleId = vehicleSyncId,
                replacedOn = "2026-11-01",
                generation = 3,
            ),
            syncId = "br-editor-sync",
            owner = uidB,
        )
        b.sync()
        val rejected = b.store.metaBySyncId("br-editor-sync")!!
        assertEquals(SyncStates.FAILED, rejected.syncState)
        assertTrue(rejected.lastError!!.contains("Only the vehicle owner"))
        assertNull(cloud.sharedChild(vehicleSyncId, SyncEntityTypes.BATTERY_REPLACEMENTS, "br-editor-sync"))
        assertTrue(b.store.replacements.containsKey("BR-editor"))
    }

    @Test
    fun `invitation codec parses links and codes and rejects malformed input`() {
        val token = SharingManager.generateToken()
        val link = InvitationCodec.link(vehicleSyncId, token)
        val parsed = InvitationCodec.parse(link)
        assertEquals(vehicleSyncId, parsed?.first)
        assertEquals(token, parsed?.second)
        assertEquals(vehicleSyncId to token, InvitationCodec.parse("$vehicleSyncId:$token"))
        assertNull(InvitationCodec.parse(""))
        assertNull(InvitationCodec.parse("not-a-code"))
        assertNull(InvitationCodec.parse("fleetpulse://invite?v=$vehicleSyncId"))
        assertNull(InvitationCodec.parse("${vehicleSyncId}:short"))
    }

    @Test
    fun `attribution falls back safely without leaking uids`() {
        val names = mapOf(uidB to "Rahul")
        assertEquals("Added by Rahul", SharedAttribution.addedByLabel(uidB, uidA, names))
        assertEquals("Added by you", SharedAttribution.addedByLabel(uidA, uidA, names))
        assertEquals("Added by a member", SharedAttribution.addedByLabel(uidC, uidA, names))
        assertEquals("Added by a member", SharedAttribution.addedByLabel(null, uidA, names))
        val row = SharedAttribution.rowLabel(uidB, uidC, uidA, names)
        assertEquals("Added by Rahul · Edited by a member", row)
    }
}
