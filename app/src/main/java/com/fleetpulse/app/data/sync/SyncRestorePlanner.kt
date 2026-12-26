package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SharedRoles
import com.fleetpulse.app.data.db.SharedVehicleEntity
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.SyncStates
import java.util.UUID

data class SyncRestorePlan(
    val tombstones: List<SyncRecord>,
    val restored: List<SyncRecord>,
    /**
     * Read-only membership placeholders for restored shared-vehicle rows whose
     * backup carried no sharing metadata (all v8 backups). They keep restored
     * shared history visible under its owning account without granting write
     * access; the next shared sync replaces them with verified cloud authority.
     */
    val unverifiedSharedMemberships: List<SharedVehicleEntity> = emptyList(),
)

/**
 * Pure planning for backup restore. Kept separate from Room so JVM tests can
 * verify sync ID preservation, tombstone creation for dropped cloud rows and
 * account isolation without an Android device.
 *
 * Rules:
 *  - Restored rows keep the stable sync ID and conflict base from a v8 backup.
 *  - Rows dropped by the restore that belonged to an account are tombstoned so
 *    their cloud copies are deleted by the owner's next sync.
 *  - Guest rows that never had an owner are simply dropped locally.
 *  - Restored rows owned by another account stay owned by that account and are
 *    never queued for upload by the currently signed-in account.
 *  - The singleton settings document always keeps the fixed ID `settings`. An
 *    old settings row is reused as the conflict base when the restore replaces
 *    it without supplied metadata; a tombstone is never created with that ID.
 */
object SyncRestorePlanner {

    private val SETTINGS_KEY = SyncEntityTypes.SETTINGS to SyncEntityTypes.SETTINGS_LOCAL_ID

    fun plan(
        oldMetadata: List<SyncRecord>,
        restoredKeys: Set<Pair<String, String>>,
        suppliedRecords: List<SyncRecord>,
        activeOwnerUid: String?,
        now: Long,
        newId: () -> String = { UUID.randomUUID().toString() },
    ): SyncRestorePlan {
        val suppliedByKey = LinkedHashMap<Pair<String, String>, SyncRecord>()
        val suppliedSyncIds = mutableSetOf<String>()
        for (record in suppliedRecords) {
            if (record.deleted || record.entityType !in SyncEntityTypes.ALL) continue
            if (record.syncId.isBlank() || record.localId.isBlank()) continue
            val key = record.entityType to record.localId
            if (key !in restoredKeys) continue
            if (record.entityType == SyncEntityTypes.SETTINGS &&
                record.syncId != SyncEntityTypes.SETTINGS_SYNC_ID
            ) continue
            if (record.syncId == SyncEntityTypes.SETTINGS_SYNC_ID &&
                record.entityType != SyncEntityTypes.SETTINGS
            ) continue
            if (!suppliedSyncIds.add(record.syncId)) continue
            suppliedByKey[key] = record
        }
        val restoredSuppliedIds = suppliedByKey.values.map { it.syncId }.toSet()
        val settingsRestored = SETTINGS_KEY in restoredKeys
        val reservedByIdentity = restoredSuppliedIds +
            if (settingsRestored) setOf(SyncEntityTypes.SETTINGS_SYNC_ID) else emptySet()

        val tombstones = oldMetadata.mapNotNull { meta ->
            if (meta.deleted) return@mapNotNull null
            if (meta.entityType !in SyncEntityTypes.ALL) return@mapNotNull null
            // Settings has a fixed document ID and is restored from restoredKeys
            // below; tombstoning it would prevent the active row from using it.
            if (meta.entityType == SyncEntityTypes.SETTINGS) return@mapNotNull null
            if (meta.ownerUid == null) return@mapNotNull null
            val key = meta.entityType to meta.localId
            val retainedByIdentity = meta.syncId in restoredSuppliedIds && key in restoredKeys
            if (retainedByIdentity) return@mapNotNull null
            // A different restored local row keeps this cloud identity; do not
            // delete a document the restore is about to keep using.
            if (meta.syncId in reservedByIdentity) return@mapNotNull null
            meta.copy(
                localId = "${meta.localId}#deleted#${meta.syncId}",
                updatedAt = now,
                lastModifiedBy = meta.ownerUid,
                syncState = SyncStates.PENDING,
                deleted = true,
                deletedAt = now,
                basePayloadJson = null,
                payloadHash = null,
                lastError = null,
            )
        }.distinctBy { it.syncId }

        val usedSyncIds = tombstones.map { it.syncId }.toMutableSet()
        val restored = mutableListOf<SyncRecord>()
        for (key in restoredKeys) {
            val (entityType, localId) = key
            val supplied = suppliedByKey[key]?.takeIf { it.syncId !in usedSyncIds }
            val syncId = when {
                supplied != null -> supplied.syncId
                entityType == SyncEntityTypes.SETTINGS -> {
                    check(SyncEntityTypes.SETTINGS_SYNC_ID !in usedSyncIds) {
                        "Settings sync ID must not collide with a tombstone"
                    }
                    SyncEntityTypes.SETTINGS_SYNC_ID
                }
                else -> {
                    var candidate = newId()
                    while (candidate in usedSyncIds || candidate.isBlank() ||
                        candidate == SyncEntityTypes.SETTINGS_SYNC_ID
                    ) {
                        candidate = newId()
                    }
                    candidate
                }
            }
            usedSyncIds += syncId

            val oldSettings = if (entityType == SyncEntityTypes.SETTINGS) {
                oldMetadata.firstOrNull {
                    it.entityType == SyncEntityTypes.SETTINGS && !it.deleted
                }
            } else {
                null
            }
            val carryOldSettings = supplied == null &&
                oldSettings != null &&
                oldSettings.ownerUid != null &&
                (activeOwnerUid == null || oldSettings.ownerUid == activeOwnerUid)
            val suppliedOwner = supplied?.ownerUid
            val owner = when {
                supplied != null -> suppliedOwner ?: activeOwnerUid
                carryOldSettings -> oldSettings?.ownerUid
                else -> activeOwnerUid
            }
            val keepSuppliedCloudBase = supplied != null && suppliedOwner != null
            val remoteRevision = when {
                keepSuppliedCloudBase -> supplied!!.remoteRevision.coerceAtLeast(0L)
                carryOldSettings -> oldSettings!!.remoteRevision.coerceAtLeast(0L)
                else -> 0L
            }
            val basePayload = when {
                keepSuppliedCloudBase -> supplied!!.basePayloadJson
                carryOldSettings -> oldSettings!!.basePayloadJson
                else -> null
            }
            restored += SyncRecord(
                syncId = syncId,
                entityType = entityType,
                localId = localId,
                ownerUid = owner,
                createdAt = supplied?.createdAt?.takeIf { it > 0L } ?: now,
                updatedAt = now,
                createdBy = supplied?.createdBy?.takeIf { it.isNotBlank() } ?: owner,
                lastModifiedBy = owner ?: supplied?.lastModifiedBy,
                syncState = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
                deleted = false,
                deletedAt = null,
                schemaVersion = supplied?.schemaVersion?.coerceAtLeast(1)
                    ?: SyncEntityMapper.SCHEMA_VERSION,
                remoteRevision = remoteRevision,
                basePayloadJson = basePayload,
                payloadHash = null,
                lastError = null,
                // Shared records remain routed to their shared vehicle on restore;
                // a pre-Release-3 backup simply has no shared rows.
                sharedVehicleId = supplied?.sharedVehicleId,
            )
        }
        // Shared rows keep their sharedVehicleId on restore, but backups omit
        // the sharing metadata tables. Add a read-only UNVERIFIED membership for
        // each restored shared vehicle/account pair so those rows stay visible
        // under the right account and cannot be edited or uploaded until the
        // next shared sync verifies membership from the server.
        val sharedOwners = linkedMapOf<String, LinkedHashSet<String>>()
        for (record in restored) {
            val sharedId = record.sharedVehicleId ?: continue
            val owners = sharedOwners.getOrPut(sharedId) { linkedSetOf() }
            record.ownerUid?.takeIf { it.isNotBlank() }?.let { owners += it }
        }
        val unverifiedShared = sharedOwners.flatMap { (sharedId, owners) ->
            owners.map { memberUid ->
                SharedVehicleEntity(
                    vehicleSyncId = sharedId,
                    memberUid = memberUid,
                    ownerUid = "",
                    ownerDisplayName = "",
                    role = SharedRoles.VIEWER,
                    status = SharedMembershipStatus.UNVERIFIED,
                    sharingActive = false,
                    joinedAt = now,
                    updatedAt = now,
                    lastError = "Restored shared vehicle. Sync to verify access.",
                )
            }
        }

        return SyncRestorePlan(
            tombstones = tombstones,
            restored = restored,
            unverifiedSharedMemberships = unverifiedShared,
        )
    }
}
