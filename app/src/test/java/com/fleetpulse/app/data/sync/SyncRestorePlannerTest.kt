package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SharedRoles
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.SyncStates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncRestorePlannerTest {

    private fun record(
        syncId: String,
        entityType: String,
        localId: String,
        owner: String? = "uid-a",
        deleted: Boolean = false,
        remoteRevision: Long = 3L,
        base: String? = "{\"a\":1}",
        sharedVehicleId: String? = null,
    ) = SyncRecord(
        syncId = syncId,
        entityType = entityType,
        localId = localId,
        ownerUid = owner,
        createdAt = 10L,
        updatedAt = 20L,
        createdBy = owner,
        lastModifiedBy = owner,
        syncState = SyncStates.SYNCED,
        deleted = deleted,
        schemaVersion = 1,
        remoteRevision = remoteRevision,
        basePayloadJson = base,
        payloadHash = "hash",
        sharedVehicleId = sharedVehicleId,
    )

    @Test
    fun `restored rows keep sync IDs and conflict bases and become pending for their owner`() {
        val old = listOf(
            record("veh-a", SyncEntityTypes.VEHICLE, "Vh1"),
            record("usage-a", SyncEntityTypes.USAGE, "U1"),
        )
        val supplied = listOf(
            record("veh-a", SyncEntityTypes.VEHICLE, "Vh1", remoteRevision = 4L),
        )
        val keys = setOf(
            SyncEntityTypes.VEHICLE to "Vh1",
            SyncEntityTypes.USAGE to "U2",
            SyncEntityTypes.SETTINGS to SyncEntityTypes.SETTINGS_LOCAL_ID,
        )

        val plan = SyncRestorePlanner.plan(
            oldMetadata = old,
            restoredKeys = keys,
            suppliedRecords = supplied,
            activeOwnerUid = "uid-a",
            now = 100L,
            newId = { "new-id-1" },
        )

        val vehicle = plan.restored.single { it.entityType == SyncEntityTypes.VEHICLE }
        assertEquals("veh-a", vehicle.syncId)
        assertEquals("uid-a", vehicle.ownerUid)
        assertEquals(SyncStates.PENDING, vehicle.syncState)
        assertEquals(4L, vehicle.remoteRevision)
        assertNotNull(vehicle.basePayloadJson)

        val newUsage = plan.restored.single { it.entityType == SyncEntityTypes.USAGE }
        assertEquals("new-id-1", newUsage.syncId)
        assertEquals("uid-a", newUsage.ownerUid)
        assertEquals(0L, newUsage.remoteRevision)
        assertNull(newUsage.basePayloadJson)

        // Old usage U1 was dropped by the restore and had synchronised remote
        // state, so its cloud copy must be tombstoned.
        val tombstone = plan.tombstones.single()
        assertEquals("usage-a", tombstone.syncId)
        assertTrue(tombstone.deleted)
        assertEquals(SyncStates.PENDING, tombstone.syncState)
        assertEquals("uid-a", tombstone.ownerUid)
        assertEquals(100L, tombstone.deletedAt)
    }

    @Test
    fun `guest rows without owner are dropped locally without tombstones`() {
        val old = listOf(record("guest-row", SyncEntityTypes.USAGE, "U1", owner = null))

        val plan = SyncRestorePlanner.plan(
            oldMetadata = old,
            restoredKeys = emptySet(),
            suppliedRecords = emptyList(),
            activeOwnerUid = "uid-a",
            now = 100L,
        )

        assertTrue(plan.tombstones.isEmpty())
        assertTrue(plan.restored.isEmpty())
    }

    @Test
    fun `settings uses the fixed sync id and is never tombstoned`() {
        val old = listOf(
            record(SyncEntityTypes.SETTINGS_SYNC_ID, SyncEntityTypes.SETTINGS, "1", remoteRevision = 7L, base = "{\"warnDays\":14}"),
        )
        val plan = SyncRestorePlanner.plan(
            oldMetadata = old,
            restoredKeys = setOf(SyncEntityTypes.SETTINGS to SyncEntityTypes.SETTINGS_LOCAL_ID),
            suppliedRecords = emptyList(),
            activeOwnerUid = "uid-a",
            now = 50L,
        )

        assertTrue(plan.tombstones.isEmpty())
        val settings = plan.restored.single()
        assertEquals(SyncEntityTypes.SETTINGS_SYNC_ID, settings.syncId)
        assertEquals("uid-a", settings.ownerUid)
        assertEquals(SyncStates.PENDING, settings.syncState)
        assertEquals(7L, settings.remoteRevision)
        assertEquals("{\"warnDays\":14}", settings.basePayloadJson)
    }

    @Test
    fun `restored record owned by another account is not queued for the active account`() {
        val supplied = listOf(
            record("veh-b", SyncEntityTypes.VEHICLE, "Vh1", owner = "uid-b", remoteRevision = 2L),
        )
        val plan = SyncRestorePlanner.plan(
            oldMetadata = emptyList(),
            restoredKeys = setOf(SyncEntityTypes.VEHICLE to "Vh1"),
            suppliedRecords = supplied,
            activeOwnerUid = "uid-a",
            now = 50L,
        )

        val restored = plan.restored.single()
        assertEquals("uid-b", restored.ownerUid)
        assertEquals(SyncStates.PENDING, restored.syncState)
        assertEquals("uid-b", restored.lastModifiedBy)

        val ownerNull = SyncRestorePlanner.plan(
            oldMetadata = emptyList(),
            restoredKeys = setOf(SyncEntityTypes.USAGE to "U1"),
            suppliedRecords = listOf(record("usage-b", SyncEntityTypes.USAGE, "U1", owner = "uid-b")),
            activeOwnerUid = null,
            now = 50L,
        ).restored.single()
        assertEquals("uid-b", ownerNull.ownerUid)
    }

    @Test
    fun `supplied metadata without an owner adopts the active account`() {
        val restored = SyncRestorePlanner.plan(
            oldMetadata = emptyList(),
            restoredKeys = setOf(SyncEntityTypes.USAGE to "U1"),
            suppliedRecords = listOf(record("usage-x", SyncEntityTypes.USAGE, "U1", owner = null)),
            activeOwnerUid = "uid-a",
            now = 10L,
        ).restored.single()
        assertEquals("uid-a", restored.ownerUid)
        assertEquals(SyncStates.PENDING, restored.syncState)
    }

    @Test
    fun `legacy v8 shared rows restore with a read-only unverified membership for their owner`() {
        val sharedId = "shared-vehicle-1"
        val supplied = listOf(
            record("private-v", SyncEntityTypes.VEHICLE, "VhPrivate", remoteRevision = 4L),
            record(
                sharedId,
                SyncEntityTypes.VEHICLE,
                "VhShared",
                sharedVehicleId = sharedId,
                remoteRevision = 5L,
                base = "{\"name\":\"Shared bike\"}",
            ),
            record(
                "shared-usage-1",
                SyncEntityTypes.USAGE,
                "U1",
                sharedVehicleId = sharedId,
                remoteRevision = 2L,
            ),
        )
        val keys = setOf(
            SyncEntityTypes.VEHICLE to "VhPrivate",
            SyncEntityTypes.VEHICLE to "VhShared",
            SyncEntityTypes.USAGE to "U1",
        )

        val plan = SyncRestorePlanner.plan(
            oldMetadata = emptyList(),
            restoredKeys = keys,
            suppliedRecords = supplied,
            activeOwnerUid = null, // restored while signed out (guest)
            now = 500L,
        )

        assertEquals(3, plan.restored.size)
        val sharedVehicle = plan.restored.single { it.syncId == sharedId }
        assertEquals(sharedId, sharedVehicle.sharedVehicleId)
        assertEquals(5L, sharedVehicle.remoteRevision)
        assertEquals("{\"name\":\"Shared bike\"}", sharedVehicle.basePayloadJson)
        assertEquals(SyncStates.PENDING, sharedVehicle.syncState)
        val sharedUsage = plan.restored.single { it.syncId == "shared-usage-1" }
        assertEquals(sharedId, sharedUsage.sharedVehicleId)

        val membership = plan.unverifiedSharedMemberships.single()
        assertEquals(sharedId, membership.vehicleSyncId)
        assertEquals("uid-a", membership.memberUid)
        assertEquals(SharedRoles.VIEWER, membership.role)
        assertEquals(SharedMembershipStatus.UNVERIFIED, membership.status)
        assertFalse(membership.sharingActive)

        // Both vehicles become visible to the owning account after sign-in;
        // the shared row stays isolated from any other account's membership set.
        val visibility = plan.restored.associateBy { it.syncId }
        val visibleSharedIds = setOf(sharedId)
        assertTrue(SyncVisibility.isVisible("uid-a", visibility[sharedId], visibleSharedIds))
        assertTrue(SyncVisibility.isVisible("uid-a", visibility["private-v"], visibleSharedIds))
        assertFalse(SyncVisibility.isVisible("uid-b", visibility[sharedId], emptySet()))
        assertTrue(plan.unverifiedSharedMemberships.none { it.memberUid == "uid-b" })
    }

    @Test
    fun `restored non-shared rows do not create sharing placeholders`() {
        val plan = SyncRestorePlanner.plan(
            oldMetadata = emptyList(),
            restoredKeys = setOf(SyncEntityTypes.VEHICLE to "Vh1"),
            suppliedRecords = listOf(record("veh-1", SyncEntityTypes.VEHICLE, "Vh1")),
            activeOwnerUid = "uid-a",
            now = 10L,
        )

        assertTrue(plan.unverifiedSharedMemberships.isEmpty())
        assertNull(plan.restored.single().sharedVehicleId)
    }

    @Test
    fun `duplicate supplied sync ids are ignored and tombstones keep cloud identity reserved`() {
        val supplied = listOf(
            record("same", SyncEntityTypes.USAGE, "U1"),
            record("same", SyncEntityTypes.USAGE, "U2"),
        )
        val plan = SyncRestorePlanner.plan(
            oldMetadata = emptyList(),
            restoredKeys = setOf(
                SyncEntityTypes.USAGE to "U1",
                SyncEntityTypes.USAGE to "U2",
            ),
            suppliedRecords = supplied,
            activeOwnerUid = "uid-a",
            now = 10L,
            newId = { "fresh" },
        )

        assertEquals(2, plan.restored.size)
        assertEquals(setOf("same", "fresh"), plan.restored.map { it.syncId }.toSet())
        assertFalse(plan.restored.any { it.entityType == SyncEntityTypes.SETTINGS })
    }
}
