package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.SharedMemberEntity
import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SharedRoles
import com.fleetpulse.app.data.db.SharedVehicleEntity
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.SyncStates
import kotlinx.coroutines.CancellationException
import java.util.UUID

/**
 * Pull/push engine with explicit conflict policies.
 *
 * Identity and conflict decisions never depend on device wall clocks:
 *  - Every record has a stable UUID `syncId`, independent of local primary keys.
 *  - Every write is optimistic-concurrency controlled by the server document's
 *    integer `revision`; a retry whose content hash already matches is
 *    idempotent and never writes twice.
 *  - Append-oriented logs/expenses (usage, maintenance, tariffs, calibration,
 *    reserve events) use a three-way field merge from the last synced base. A
 *    true same-field conflict keeps the cloud revision as canonical and
 *    preserves the local edited record as a new record so valid fuel/charging/
 *    maintenance/expense data is never silently discarded.
 *  - Structural records (vehicle, service schedule, settings) use three-way
 *    field merge; non-overlapping local edits survive and true same-field
 *    conflicts keep the cloud value.
 *  - Deletion is a tombstone and wins over a stale offline edit of that same
 *    record. A freshly edited log that collides with a tombstone is preserved
 *    as a new record; the deleted cloud identity is never resurrected.
 */
class SyncEngine(
    private val store: SyncLocalStore,
    private val gateway: CloudSyncGateway,
    private val settings: SyncSettingsStore,
    private val deviceId: String,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val sharingStore: SharingStore? = null,
) {

    suspend fun syncIncremental(uid: String): SyncRunResult {
        val counters = Counters()
        // Local guest rows created while signed out belong to this device; once
        // this account's initial decision is complete, uploading them is the
        // normal ongoing sync. Rows owned by a different account are excluded.
        sharingStore?.let { adoptUnownedSharedRows(uid, it) }
        val timestamp = now()
        for (record in store.unownedLocalRecords()) {
            store.saveMetadata(
                record.copy(
                    ownerUid = uid,
                    syncState = SyncStates.PENDING,
                    createdAt = record.createdAt.takeIf { it > 0L } ?: timestamp,
                    updatedAt = record.updatedAt.takeIf { it > 0L } ?: timestamp,
                    createdBy = record.createdBy ?: uid,
                    lastModifiedBy = uid,
                    lastError = null,
                ).toSyncRecord(),
            )
        }
        pullIncremental(uid, counters)
        sharingStore?.let { syncShared(uid, it, counters) }
        pushPending(uid, counters)
        return counters.result()
    }

    /**
     * First account sync. Fetches the account's existing cloud documents once
     * (paginated), claims eligible guest rows for this account (except pure
     * download), adopts exact-content duplicates instead of uploading copies,
     * then merges and pushes. Every step is idempotent so a retry after an
     * interruption is safe.
     */
    suspend fun initialSync(uid: String, choice: InitialSyncChoice): SyncRunResult {
        val counters = Counters()
        // Restored/unowned shared rows need a read-only membership placeholder
        // for visibility under every first-sync choice, including pure download.
        sharingStore?.let { adoptUnownedSharedRows(uid, it) }
        val remoteByType = LinkedHashMap<String, List<RemoteSyncDocument>>()
        for (type in PULL_ORDER) {
            remoteByType[type] = gateway.fetchAll(uid, type)
        }

        val claimed = mutableSetOf<String>()
        if (choice != InitialSyncChoice.DOWNLOAD_CLOUD) {
            val unowned = store.unownedLocalRecords()
            val timestamp = now()
            for (record in unowned) {
                store.saveMetadata(
                    record.copy(
                        ownerUid = uid,
                        syncState = SyncStates.PENDING,
                        createdAt = record.createdAt.takeIf { it > 0L } ?: timestamp,
                        updatedAt = record.updatedAt.takeIf { it > 0L } ?: timestamp,
                        createdBy = record.createdBy ?: uid,
                        lastModifiedBy = uid,
                        lastError = null,
                    ).toSyncRecord(),
                )
                claimed += record.syncId
            }
        }

        // Include already-claimed pending rows so a retry after an interrupted
        // first sync still adopts their cloud duplicates instead of uploading
        // a second copy.
        val duplicateCandidates = store.allRecords()
            .filter {
                it.ownerUid == uid && it.sharedVehicleId == null && !it.deleted && it.payloadJson != null &&
                    (it.syncId in claimed ||
                        ((it.syncState == SyncStates.PENDING || it.syncState == SyncStates.FAILED) &&
                            it.remoteRevision == 0L))
            }
            .map { it.syncId }
            .toMutableSet()
        if (duplicateCandidates.isNotEmpty()) {
            adoptExactDuplicates(uid, duplicateCandidates, remoteByType, counters)
        }

        for (type in PULL_ORDER) {
            val docs = remoteByType[type].orEmpty()
                .filter { it.entityType.isBlank() || it.entityType == type }
                .sortedBy { it.serverUpdatedAtMs }
            var maxServer = 0L
            val skippedBefore = counters.skippedOrphans
            for (doc in docs) {
                if (doc.ownerUid != uid) continue
                maxServer = maxOf(maxServer, doc.serverUpdatedAtMs)
                applyRemoteDocument(uid, doc, counters)
            }
            // If a child document arrived without its parent, keep the cursor
            // before this batch so it can be materialised once the parent is
            // available rather than silently dropping a valid record.
            if (maxServer > settings.cursor(uid, type) && counters.skippedOrphans == skippedBefore) {
                settings.setCursor(uid, type, maxServer)
            }
        }

        sharingStore?.let { syncShared(uid, it, counters) }
        pushPending(uid, counters)
        return counters.result()
    }

    // Pull -----------------------------------------------------------------

    private suspend fun pullIncremental(uid: String, counters: Counters) {
        for (type in PULL_ORDER) {
            val cursor = settings.cursor(uid, type)
            val since = if (cursor > 0L) maxOf(0L, cursor - CURSOR_OVERLAP_MS) else 0L
            val docs = gateway.fetchChangesSince(uid, type, since)
                .filter { it.ownerUid == uid }
                .sortedBy { it.serverUpdatedAtMs }
            var maxServer = cursor
            val skippedBefore = counters.skippedOrphans
            for (doc in docs) {
                maxServer = maxOf(maxServer, doc.serverUpdatedAtMs)
                applyRemoteDocument(uid, doc, counters)
            }
            if (maxServer > cursor && counters.skippedOrphans == skippedBefore) {
                settings.setCursor(uid, type, maxServer)
            }
        }
    }

    private suspend fun applyRemoteDocument(
        uid: String,
        doc: RemoteSyncDocument,
        counters: Counters,
        sharedVehicleId: String? = null,
    ) {
        if (doc.entityType.isNotBlank() && !SyncEntityTypes.isKnown(doc.entityType)) return
        val existing = store.recordBySyncId(doc.id)
        if (existing != null) {
            val existingShared = existing.sharedVehicleId
            val otherAccount = existing.ownerUid != null && existing.ownerUid != uid
            if (otherAccount && existingShared == null) {
                // Strict account isolation: a private record owned by another
                // account is never touched or adopted by this account.
                return
            }
            if (sharedVehicleId == null && existingShared != null) {
                // A shared record must never be overwritten by a stale personal
                // cloud copy (for example an old personal copy left after sharing).
                return
            }
            if (sharedVehicleId != null && existingShared != null &&
                existingShared != sharedVehicleId
            ) {
                // Cross-vehicle isolation: a syncId belongs to exactly one vehicle.
                return
            }
            if (sharedVehicleId != null && otherAccount &&
                existingShared == sharedVehicleId &&
                existing.syncState != SyncStates.SYNCED
            ) {
                // Same-device multi-account sharing keeps one canonical local
                // row, but another account's pending/failed shared edit is
                // isolated until that account syncs it. Never overwrite or
                // upload it under the current account.
                return
            }
        }
        val shared = sharedVehicleId ?: existing?.sharedVehicleId
        val remoteCanonical = if (doc.deleted) "{}" else runCatching {
            SyncEntityMapper.canonicalJsonFromJson(doc.payloadJson.ifBlank { "{}" })
        }.getOrNull() ?: return
        val remoteHash = doc.contentHash.ifBlank {
            SyncEntityMapper.contentHash(doc.deleted, remoteCanonical)
        }

        if (existing == null) {
            if (doc.deleted) return
            val entityType = doc.entityType
            if (!SyncEntityTypes.isKnown(entityType)) return
            try {
                val localId = store.materializeEntity(entityType, doc.id, null, remoteCanonical)
                store.saveMetadata(
                    newSyncedRecord(
                        syncId = doc.id,
                        entityType = entityType,
                        localId = localId,
                        ownerUid = uid,
                        doc = doc,
                        canonicalPayload = remoteCanonical,
                        contentHash = remoteHash,
                        sharedVehicleId = shared,
                    ),
                )
                counters.pulled++
            } catch (e: SyncParentMissingException) {
                counters.skippedOrphans++
            }
            return
        }

        if (doc.deleted) {
            if (existing.deleted) {
                store.saveMetadata(
                    existing.copy(
                        ownerUid = uid,
                        sharedVehicleId = shared,
                        syncState = SyncStates.SYNCED,
                        remoteRevision = doc.revision,
                        deletedAt = existing.deletedAt ?: doc.deletedAtMillis,
                        basePayloadJson = null,
                        payloadHash = remoteHash,
                        lastError = null,
                    ).toSyncRecord(),
                )
                return
            }
            val localChanged = hasLocalChanges(existing)
            if (localChanged && existing.entityType in SyncEntityTypes.LOG_TYPES &&
                existing.payloadJson != null
            ) {
                preserveLocalCopy(uid, existing, counters, shared)
                counters.conflictsResolved++
            }
            if (existing.entityType == SyncEntityTypes.VEHICLE && shared == null) {
                tombstoneChildrenForVehicle(uid, doc.id, existing.localId, counters)
            }
            store.deleteEntity(existing.entityType, existing.localId)
            store.saveMetadata(
                existing.copy(
                    ownerUid = uid,
                    sharedVehicleId = shared,
                    deleted = true,
                    deletedAt = doc.deletedAtMillis ?: now(),
                    lastModifiedBy = doc.lastModifiedBy.ifBlank { uid },
                    syncState = SyncStates.SYNCED,
                    schemaVersion = doc.schemaVersion,
                    remoteRevision = doc.revision,
                    basePayloadJson = null,
                    payloadHash = remoteHash,
                    lastError = null,
                ).toSyncRecord(),
            )
            counters.deletesApplied++
            return
        }

        if (existing.deleted) {
            // We deleted locally while another device edited: deletion wins and
            // the tombstone is re-pushed with the new expected revision.
            store.saveMetadata(
                existing.copy(
                    ownerUid = uid,
                    sharedVehicleId = shared,
                    deleted = true,
                    syncState = SyncStates.PENDING,
                    remoteRevision = doc.revision,
                    basePayloadJson = remoteCanonical,
                    payloadHash = remoteHash,
                    lastError = null,
                ).toSyncRecord(),
            )
            counters.conflictsResolved++
            return
        }

        val localPayload = existing.payloadJson
        if (localPayload == null) {
            // The metadata says active but the local row is missing; restore it
            // from the account copy rather than leaving an invisible record.
            try {
                store.materializeEntity(existing.entityType, existing.syncId, existing.localId, remoteCanonical)
                store.saveMetadata(
                    existing.copy(
                        ownerUid = uid,
                        sharedVehicleId = shared,
                        deleted = false,
                        syncState = SyncStates.SYNCED,
                        remoteRevision = doc.revision,
                        basePayloadJson = remoteCanonical,
                        payloadHash = remoteHash,
                        updatedAt = doc.updatedAtMillis,
                        lastModifiedBy = doc.lastModifiedBy.ifBlank { existing.lastModifiedBy ?: uid },
                        lastError = null,
                    ).toSyncRecord(),
                )
                counters.pulled++
            } catch (e: SyncParentMissingException) {
                counters.skippedOrphans++
            }
            return
        }

        val localCanonical = SyncEntityMapper.canonicalJsonFromJson(localPayload)
        val localHash = SyncEntityMapper.contentHash(false, localCanonical)
        val pending = existing.syncState == SyncStates.PENDING || existing.syncState == SyncStates.FAILED
        if (!pending) {
            if (existing.basePayloadJson == remoteCanonical && existing.payloadHash == remoteHash &&
                existing.remoteRevision == doc.revision && existing.sharedVehicleId == shared
            ) {
                return
            }
            if (localHash == remoteHash) {
                store.saveMetadata(
                    existing.copy(
                        ownerUid = uid,
                        sharedVehicleId = shared,
                        syncState = SyncStates.SYNCED,
                        remoteRevision = doc.revision,
                        basePayloadJson = remoteCanonical,
                        payloadHash = remoteHash,
                        updatedAt = doc.updatedAtMillis,
                        lastModifiedBy = doc.lastModifiedBy.ifBlank { existing.lastModifiedBy ?: uid },
                        lastError = null,
                    ).toSyncRecord(),
                )
                return
            }
            applyRemoteToExisting(uid, existing, doc, remoteCanonical, remoteHash, counters, shared)
            return
        }

        val baseCanonical = existing.basePayloadJson?.let {
            runCatching { SyncEntityMapper.canonicalJsonFromJson(it) }.getOrNull()
        }
        val baseHash = baseCanonical?.let { SyncEntityMapper.contentHash(false, it) }
        val localChanged = baseCanonical == null || localHash != baseHash
        if (!localChanged) {
            if (localHash == remoteHash) {
                store.saveMetadata(
                    existing.copy(
                        ownerUid = uid,
                        sharedVehicleId = shared,
                        syncState = SyncStates.SYNCED,
                        remoteRevision = doc.revision,
                        basePayloadJson = remoteCanonical,
                        payloadHash = remoteHash,
                        updatedAt = doc.updatedAtMillis,
                        lastModifiedBy = doc.lastModifiedBy.ifBlank { existing.lastModifiedBy ?: uid },
                        lastError = null,
                    ).toSyncRecord(),
                )
            } else {
                applyRemoteToExisting(uid, existing, doc, remoteCanonical, remoteHash, counters, shared)
            }
            return
        }
        if (baseHash != null && baseHash == remoteHash) {
            // Remote is unchanged from our base; local edit will be pushed.
            return
        }
        resolveActiveConflict(uid, existing, doc, localCanonical, remoteCanonical, remoteHash, counters, shared)
    }

    private suspend fun applyRemoteToExisting(
        uid: String,
        existing: LocalSyncRecord,
        doc: RemoteSyncDocument,
        remoteCanonical: String,
        remoteHash: String,
        counters: Counters,
        sharedVehicleId: String? = null,
    ) {
        try {
            store.materializeEntity(existing.entityType, existing.syncId, existing.localId, remoteCanonical)
            store.saveMetadata(
                existing.copy(
                    ownerUid = uid,
                    sharedVehicleId = sharedVehicleId ?: existing.sharedVehicleId,
                    deleted = false,
                    syncState = SyncStates.SYNCED,
                    remoteRevision = doc.revision,
                    basePayloadJson = remoteCanonical,
                    payloadHash = remoteHash,
                    updatedAt = doc.updatedAtMillis,
                    lastModifiedBy = doc.lastModifiedBy.ifBlank { existing.lastModifiedBy ?: uid },
                    schemaVersion = doc.schemaVersion,
                    lastError = null,
                ).toSyncRecord(),
            )
            counters.pulled++
        } catch (e: SyncParentMissingException) {
            counters.skippedOrphans++
        }
    }

    private suspend fun resolveActiveConflict(
        uid: String,
        existing: LocalSyncRecord,
        doc: RemoteSyncDocument,
        localCanonical: String,
        remoteCanonical: String,
        remoteHash: String,
        counters: Counters,
        sharedVehicleId: String? = null,
    ) {
        val merge = SyncEntityMapper.mergeFields(
            baseJson = existing.basePayloadJson,
            localJson = localCanonical,
            remoteJson = remoteCanonical,
        )
        val structural = existing.entityType == SyncEntityTypes.VEHICLE ||
            existing.entityType == SyncEntityTypes.SCHEDULE ||
            existing.entityType == SyncEntityTypes.BATTERY_REPLACEMENTS ||
            existing.entityType == SyncEntityTypes.SETTINGS
        if (structural) {
            if (merge.conflicts > 0) counters.conflictsResolved++
            if (merge.payloadJson == remoteCanonical) {
                applyRemoteToExisting(uid, existing, doc, remoteCanonical, remoteHash, counters, sharedVehicleId)
            } else {
                try {
                    store.materializeEntity(existing.entityType, existing.syncId, existing.localId, merge.payloadJson)
                    store.saveMetadata(
                        existing.copy(
                            ownerUid = uid,
                            sharedVehicleId = sharedVehicleId ?: existing.sharedVehicleId,
                            deleted = false,
                            syncState = SyncStates.PENDING,
                            remoteRevision = doc.revision,
                            basePayloadJson = remoteCanonical,
                            payloadHash = SyncEntityMapper.contentHash(false, merge.payloadJson),
                            updatedAt = now(),
                            lastModifiedBy = uid,
                            lastError = null,
                        ).toSyncRecord(),
                    )
                } catch (e: SyncParentMissingException) {
                    counters.skippedOrphans++
                }
            }
            return
        }

        if (merge.conflicts == 0) {
            if (merge.payloadJson == remoteCanonical) {
                applyRemoteToExisting(uid, existing, doc, remoteCanonical, remoteHash, counters, sharedVehicleId)
            } else {
                try {
                    store.materializeEntity(existing.entityType, existing.syncId, existing.localId, merge.payloadJson)
                    store.saveMetadata(
                        existing.copy(
                            ownerUid = uid,
                            sharedVehicleId = sharedVehicleId ?: existing.sharedVehicleId,
                            deleted = false,
                            syncState = SyncStates.PENDING,
                            remoteRevision = doc.revision,
                            basePayloadJson = remoteCanonical,
                            payloadHash = SyncEntityMapper.contentHash(false, merge.payloadJson),
                            updatedAt = now(),
                            lastModifiedBy = uid,
                            lastError = null,
                        ).toSyncRecord(),
                    )
                } catch (e: SyncParentMissingException) {
                    counters.skippedOrphans++
                }
            }
            return
        }

        // Logs/expenses: never silently discard the local valid record. Keep
        // the cloud revision canonical and save the local version as a new
        // record, which the push phase uploads with its own stable syncId.
        preserveLocalCopy(uid, existing, counters, sharedVehicleId)
        counters.conflictsResolved++
        applyRemoteToExisting(uid, existing, doc, remoteCanonical, remoteHash, counters, sharedVehicleId)
    }

    private suspend fun preserveLocalCopy(
        uid: String,
        local: LocalSyncRecord,
        counters: Counters,
        sharedVehicleId: String? = null,
    ) {
        val payload = local.payloadJson ?: return
        val canonical = runCatching { SyncEntityMapper.canonicalJsonFromJson(payload) }.getOrNull() ?: return
        val copySyncId = newId()
        try {
            val copyLocalId = store.materializeEntity(local.entityType, copySyncId, null, canonical)
            store.saveMetadata(
                SyncRecord(
                    syncId = copySyncId,
                    entityType = local.entityType,
                    localId = copyLocalId,
                    ownerUid = uid,
                    createdAt = now(),
                    updatedAt = now(),
                    createdBy = local.createdBy ?: uid,
                    lastModifiedBy = uid,
                    syncState = SyncStates.PENDING,
                    deleted = false,
                    deletedAt = null,
                    schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
                    remoteRevision = 0L,
                    basePayloadJson = null,
                    payloadHash = null,
                    lastError = null,
                    sharedVehicleId = sharedVehicleId ?: local.sharedVehicleId,
                ),
            )
            counters.conflictCopiesCreated++
        } catch (e: SyncParentMissingException) {
            counters.skippedOrphans++
        }
    }

    private suspend fun tombstoneChildrenForVehicle(
        uid: String,
        vehicleSyncId: String,
        vehicleLocalId: String,
        counters: Counters,
    ) {
        val all = store.allRecords()
        for (record in all) {
            if (record.entityType == SyncEntityTypes.VEHICLE) continue
            if (record.deleted) continue
            val belongsToVehicle = when (record.entityType) {
                SyncEntityTypes.SCHEDULE -> record.localId == vehicleLocalId
                SyncEntityTypes.USAGE,
                SyncEntityTypes.MAINTENANCE,
                SyncEntityTypes.CALIBRATION,
                SyncEntityTypes.RESERVE,
                SyncEntityTypes.BATTERY_REPLACEMENTS,
                -> record.payloadJson?.let { payload ->
                    runCatching {
                        SyncEntityMapper.payloadObject(payload).optString("vehicleSyncId") == vehicleSyncId
                    }.getOrDefault(false)
                } == true

                else -> false
            }
            if (!belongsToVehicle) continue
            if (record.ownerUid == null || (record.remoteRevision == 0L && record.syncState != SyncStates.SYNCED)) {
                // Never uploaded, so deleting the local row via FK cascade is
                // enough; no cloud tombstone is needed.
                store.deleteMetadata(record.syncId)
            } else if (record.ownerUid == uid) {
                store.saveMetadata(
                    record.copy(
                        deleted = true,
                        deletedAt = now(),
                        updatedAt = now(),
                        lastModifiedBy = uid,
                        syncState = SyncStates.PENDING,
                        lastError = null,
                    ).toSyncRecord(),
                )
                counters.deletesQueued++
            }
        }
    }

    /**
     * Read-only adoption for shared rows restored while signed out (guest) so
     * their metadata has no owner. The first account that signs in can review
     * them read-only; the shared sync immediately after either verifies the
     * membership from Firestore or downgrades them to REVOKED locally.
     */
    private suspend fun adoptUnownedSharedRows(uid: String, sharing: SharingStore) {
        val orphans = store.allRecords().filter {
            it.ownerUid == null && it.sharedVehicleId != null && !it.deleted
        }
        if (orphans.isEmpty()) return
        val timestamp = now()
        for (record in orphans) {
            val sharedId = record.sharedVehicleId ?: continue
            if (sharing.sharedVehicle(sharedId, uid) == null) {
                sharing.saveSharedVehicle(
                    SharedVehicleEntity(
                        vehicleSyncId = sharedId,
                        memberUid = uid,
                        ownerUid = "",
                        ownerDisplayName = "",
                        role = SharedRoles.VIEWER,
                        status = SharedMembershipStatus.UNVERIFIED,
                        sharingActive = false,
                        joinedAt = timestamp,
                        updatedAt = timestamp,
                        lastError = "Restored shared vehicle. Sync to verify access.",
                    ),
                )
            }
            store.saveMetadata(
                record.copy(
                    ownerUid = uid,
                    syncState = SyncStates.PENDING,
                    createdAt = record.createdAt.takeIf { it > 0L } ?: timestamp,
                    updatedAt = record.updatedAt.takeIf { it > 0L } ?: timestamp,
                    createdBy = record.createdBy ?: uid,
                    lastModifiedBy = uid,
                    lastError = null,
                ).toSyncRecord(),
            )
        }
    }

    // Shared vehicle sync --------------------------------------------------

    /**
     * Pulls membership changes, the canonical shared vehicle root and only the
     * changed records of vehicles the signed-in account belongs to. Removed
     * members and stopped sharing preserve local history and pending edits for
     * review/export instead of deleting them or uploading under another account.
     */
    private suspend fun syncShared(uid: String, sharing: SharingStore, counters: Counters) {
        val memberships = try {
            gateway.fetchMemberships(uid)
        } catch (e: CloudTransientException) {
            throw e
        } catch (e: CloudPermanentException) {
            counters.lastError = e.message ?: "Shared vehicles could not be refreshed."
            return
        }
        val activeIds = mutableSetOf<String>()
        for (m in memberships) {
            if (!m.active) {
                deactivateSharedVehicle(
                    uid, m.vehicleId, m.role == SharedRoles.OWNER, sharing, counters,
                )
                continue
            }
            val root = try {
                gateway.fetchSharedVehicle(uid, m.vehicleId)
            } catch (e: CloudTransientException) {
                throw e
            } catch (e: CloudPermanentException) {
                null
            }
            if (root == null) {
                deactivateSharedVehicle(
                    uid, m.vehicleId, m.role == SharedRoles.OWNER, sharing, counters,
                )
                continue
            }
            val role = m.role
            val active = root.sharingActive && !root.deleted
            val existing = sharing.sharedVehicle(m.vehicleId, uid)
            val status = when {
                active -> SharedMembershipStatus.ACTIVE
                role == SharedRoles.OWNER -> SharedMembershipStatus.STOPPED
                else -> SharedMembershipStatus.REVOKED
            }
            val owner = root.ownerUid.ifBlank { existing?.ownerUid ?: m.uid }
            val updated = SharedVehicleEntity(
                vehicleSyncId = m.vehicleId,
                memberUid = uid,
                ownerUid = owner,
                ownerDisplayName = existing?.ownerDisplayName.orEmpty(),
                role = role,
                status = status,
                sharingActive = active,
                joinedAt = existing?.joinedAt ?: m.joinedAt,
                updatedAt = now(),
                lastError = if (active) null else "You no longer have access to this shared vehicle.",
            )
            sharing.saveSharedVehicle(updated)
            if (!active) {
                if (role == SharedRoles.OWNER) {
                    restoreOwnerRecordsToPersonal(uid, m.vehicleId, sharing)
                } else {
                    failPendingSharedRecords(
                        uid, m.vehicleId,
                        "You no longer have access to this shared vehicle. Changes saved on this device were not uploaded.",
                    )
                }
                continue
            }
            activeIds += m.vehicleId

            val members = try {
                gateway.fetchMembers(uid, m.vehicleId)
            } catch (e: CloudTransientException) {
                throw e
            } catch (e: CloudPermanentException) {
                null
            }
            if (members != null) {
                sharing.replaceMembers(
                    m.vehicleId,
                    members.filter { it.active }.map {
                        SharedMemberEntity(
                            vehicleSyncId = m.vehicleId,
                            uid = it.uid,
                            role = it.role,
                            displayName = it.displayName,
                            active = it.active,
                            joinedAt = it.joinedAt,
                            updatedAt = it.updatedAt,
                            invitedBy = it.invitedBy,
                        )
                    },
                )
                val ownerName = members.firstOrNull { it.uid == owner }?.displayName?.trim().orEmpty()
                if (ownerName.isNotBlank() && ownerName != updated.ownerDisplayName) {
                    sharing.saveSharedVehicle(updated.copy(ownerDisplayName = ownerName))
                }
            }

            val rootDoc = root.copy(
                entityType = root.entityType.ifBlank { SyncEntityTypes.VEHICLE },
                sharedVehicleId = m.vehicleId,
                sharingActive = true,
            )
            applyRemoteDocument(uid, rootDoc, counters, sharedVehicleId = m.vehicleId)

            for (type in SharedEntityTypes.COLLECTIONS) {
                val cursor = sharing.cursor(m.vehicleId, type)
                val docs = try {
                    if (cursor <= 0L) {
                        gateway.fetchSharedAll(uid, m.vehicleId, type)
                    } else {
                        gateway.fetchSharedChangesSince(
                            uid, m.vehicleId, type, maxOf(0L, cursor - CURSOR_OVERLAP_MS),
                        )
                    }
                } catch (e: CloudTransientException) {
                    throw e
                } catch (e: CloudPermanentException) {
                    counters.lastError = e.message ?: "Shared records could not be refreshed."
                    continue
                }
                var maxServer = cursor
                val skippedBefore = counters.skippedOrphans
                for (doc in docs.sortedBy { it.serverUpdatedAtMs }) {
                    maxServer = maxOf(maxServer, doc.serverUpdatedAtMs)
                    applyRemoteDocument(
                        uid,
                        doc.copy(sharedVehicleId = m.vehicleId),
                        counters,
                        sharedVehicleId = m.vehicleId,
                    )
                }
                if (counters.skippedOrphans == skippedBefore) {
                    val next = when {
                        maxServer > cursor -> maxServer
                        cursor == 0L -> now()
                        else -> cursor
                    }
                    if (next != cursor) sharing.setCursor(m.vehicleId, type, next)
                }
            }
        }
        // Locally known active or restored-unverified memberships no longer
        // present on the server must not stay writable or invisible.
        for (sv in sharing.sharedVehiclesFor(uid)) {
            if ((sv.status == SharedMembershipStatus.ACTIVE ||
                    sv.status == SharedMembershipStatus.UNVERIFIED) &&
                sv.vehicleSyncId !in activeIds
            ) {
                deactivateSharedVehicle(
                    uid, sv.vehicleSyncId, sv.role == SharedRoles.OWNER, sharing, counters,
                )
            }
        }
        // Restored shared rows owned by this account may predate their local
        // membership row (legacy backup, guest restore). Keep them visible as
        // read-only local history instead of leaving orphan pending rows that
        // fail later with a hidden-vehicle error.
        val localSharedIds = store.allRecords().asSequence()
            .filter { it.ownerUid == uid && it.sharedVehicleId != null && !it.deleted }
            .mapNotNull { it.sharedVehicleId }
            .toSet()
        for (sharedId in localSharedIds) {
            if (sharedId in activeIds) continue
            if (sharing.sharedVehicle(sharedId, uid) != null) continue
            val message = "This shared vehicle is not available under the current account. " +
                "Local data was kept read-only for review or export."
            sharing.saveSharedVehicle(
                SharedVehicleEntity(
                    vehicleSyncId = sharedId,
                    memberUid = uid,
                    ownerUid = "",
                    ownerDisplayName = "",
                    role = SharedRoles.VIEWER,
                    status = SharedMembershipStatus.REVOKED,
                    sharingActive = false,
                    joinedAt = now(),
                    updatedAt = now(),
                    lastError = message,
                ),
            )
            failPendingSharedRecords(uid, sharedId, message)
        }
    }

    private suspend fun deactivateSharedVehicle(
        uid: String,
        vehicleId: String,
        wasOwner: Boolean,
        sharing: SharingStore,
        counters: Counters,
    ) {
        val existing = sharing.sharedVehicle(vehicleId, uid)
        val wasUnverified = existing?.status == SharedMembershipStatus.UNVERIFIED
        val message = when {
            wasUnverified ->
                "Restored shared vehicle isn't available under the current account. " +
                    "Local data was kept read-only for review or export."
            wasOwner -> "Sharing was stopped. This vehicle is private again on this device."
            else ->
                "You no longer have access to this shared vehicle. Changes saved on this device were not uploaded."
        }
        existing?.let {
            sharing.saveSharedVehicle(
                it.copy(
                    status = if (wasOwner) SharedMembershipStatus.STOPPED else SharedMembershipStatus.REVOKED,
                    sharingActive = false,
                    updatedAt = now(),
                    lastError = message,
                ),
            )
        }
        if (wasOwner) {
            restoreOwnerRecordsToPersonal(uid, vehicleId, sharing)
        } else {
            failPendingSharedRecords(uid, vehicleId, message)
        }
    }

    private suspend fun restoreOwnerRecordsToPersonal(
        uid: String,
        vehicleId: String,
        sharing: SharingStore,
    ) {
        val records = store.allRecords().filter {
            it.sharedVehicleId == vehicleId &&
                (it.ownerUid == uid || it.ownerUid == null || it.syncState == SyncStates.SYNCED)
        }
        for (record in records) {
            store.saveMetadata(
                record.copy(
                    ownerUid = uid,
                    sharedVehicleId = null,
                    syncState = SyncStates.PENDING,
                    remoteRevision = 0L,
                    basePayloadJson = null,
                    payloadHash = null,
                    lastError = null,
                ).toSyncRecord(),
            )
        }
        sharing.replaceMembers(vehicleId, emptyList())
        sharing.replaceInvitations(vehicleId, emptyList())
        sharing.clearCursors(vehicleId)
    }

    private suspend fun failPendingSharedRecords(uid: String, vehicleId: String, message: String) {
        for (record in store.allRecords()) {
            if (record.ownerUid == uid && record.sharedVehicleId == vehicleId &&
                (record.syncState == SyncStates.PENDING || record.syncState == SyncStates.FAILED)
            ) {
                store.saveMetadata(
                    record.copy(syncState = SyncStates.FAILED, lastError = message).toSyncRecord(),
                )
            }
        }
    }

    /**
     * A shared write was denied by the rules. Do not flip the local membership
     * to REVOKED here: the denial may be a policy rejection (for example an
     * editor touching someone else's entry) while membership is still valid.
     * The next membership refresh decides whether access was actually removed.
     */
    private suspend fun markSharedRevoked(uid: String, vehicleId: String, message: String) {
        val sharing = sharingStore ?: return
        val existing = sharing.sharedVehicle(vehicleId, uid) ?: return
        sharing.saveSharedVehicle(existing.copy(updatedAt = now(), lastError = message))
        failPendingSharedRecords(uid, vehicleId, message)
    }

    // Push -----------------------------------------------------------------

    private suspend fun pushPending(uid: String, counters: Counters) {
        val pending = store.allRecords()
            .filter {
                it.ownerUid == uid &&
                    (it.syncState == SyncStates.PENDING || it.syncState == SyncStates.FAILED)
            }
            .sortedWith(
                compareBy(
                    { PUSH_ORDER.indexOf(it.entityType).let { i -> if (i < 0) Int.MAX_VALUE else i } },
                    { it.updatedAt },
                ),
            )
        var queue = ArrayDeque<Pair<LocalSyncRecord, Int>>()
        val known = mutableSetOf<String>()
        for (record in pending) {
            if (known.add(record.syncId)) queue.addLast(record to 0)
        }
        val maxRetries = 3
        while (queue.isNotEmpty()) {
            val (queuedRecord, attempts) = queue.removeFirst()
            val record = store.recordBySyncId(queuedRecord.syncId) ?: continue
            if (record.ownerUid != uid) continue
            if (record.syncState != SyncStates.PENDING && record.syncState != SyncStates.FAILED) continue
            if (record.entityType !in SyncEntityTypes.ALL) continue

            val sharedId = record.sharedVehicleId
            if (sharedId != null) {
                // Shared writes are re-checked locally before touching the
                // network. The same rules are enforced server-side.
                val membership = sharingStore?.sharedVehicle(sharedId, uid)
                if (membership == null) {
                    store.saveMetadata(
                        record.copy(
                            syncState = SyncStates.FAILED,
                            lastError = "This shared vehicle is not available under the current account.",
                        ).toSyncRecord(),
                    )
                    counters.permanentFailures++
                    counters.lastError = "This shared vehicle is not available under the current account."
                    continue
                }
                if (membership.status != com.fleetpulse.app.data.db.SharedMembershipStatus.ACTIVE) {
                    val message = if (membership.status == SharedMembershipStatus.UNVERIFIED) {
                        "Shared access for this restored vehicle hasn't been verified yet. " +
                            "Connect and sync before uploading changes."
                    } else {
                        "You no longer have access to this shared vehicle. The change is kept on this device for review or export."
                    }
                    store.saveMetadata(
                        record.copy(syncState = SyncStates.FAILED, lastError = message).toSyncRecord(),
                    )
                    counters.permanentFailures++
                    counters.lastError = message
                    continue
                }
                if (membership.role == com.fleetpulse.app.data.db.SharedRoles.VIEWER) {
                    val message = "Viewers can only view shared history; this change was not uploaded."
                    store.saveMetadata(
                        record.copy(syncState = SyncStates.FAILED, lastError = message).toSyncRecord(),
                    )
                    counters.permanentFailures++
                    counters.lastError = message
                    continue
                }
                if (!SharedEntityTypes.isShared(record.entityType)) {
                    val message = "This record type stays private and cannot be shared."
                    store.saveMetadata(
                        record.copy(syncState = SyncStates.FAILED, lastError = message).toSyncRecord(),
                    )
                    counters.permanentFailures++
                    counters.lastError = message
                    continue
                }
                if (membership.ownerOnlyWrite(record.entityType)) {
                    val message = "Only the vehicle owner can change shared vehicle settings, calibration, replacement records and service schedules."
                    store.saveMetadata(
                        record.copy(syncState = SyncStates.FAILED, lastError = message).toSyncRecord(),
                    )
                    counters.permanentFailures++
                    counters.lastError = message
                    continue
                }
                if (membership.role == SharedRoles.EDITOR &&
                    record.createdBy != null && record.createdBy != uid &&
                    (record.remoteRevision > 0L || record.deleted)
                ) {
                    val message = "Editors can only edit or delete entries they added."
                    store.saveMetadata(
                        record.copy(syncState = SyncStates.FAILED, lastError = message).toSyncRecord(),
                    )
                    counters.permanentFailures++
                    counters.lastError = message
                    continue
                }
            }

            val canonical = if (record.deleted) {
                "{}"
            } else {
                val payload = record.payloadJson
                if (payload == null) {
                    // Active metadata without a local row cannot be uploaded.
                    continue
                }
                SyncEntityMapper.canonicalJsonFromJson(payload)
            }
            val hash = SyncEntityMapper.contentHash(record.deleted, canonical)
            val request = RemoteWriteRequest(
                syncId = record.syncId,
                entityType = record.entityType,
                payloadJson = canonical,
                contentHash = hash,
                deleted = record.deleted,
                createdAtMillis = record.createdAt.takeIf { it > 0L } ?: now(),
                updatedAtMillis = record.updatedAt.takeIf { it > 0L } ?: now(),
                createdBy = record.createdBy?.takeIf { it.isNotBlank() } ?: uid,
                lastModifiedBy = uid,
                deviceId = deviceId,
                expectedRemoteRevision = record.remoteRevision,
                schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
            )
            try {
                val outcome = if (sharedId != null) {
                    gateway.writeSharedDocument(uid, sharedId, request)
                } else {
                    gateway.writeDocument(uid, request)
                }
                when (outcome) {
                    is RemoteWriteResult.Applied -> {
                        val serverDoc = outcome.document
                        if (record.deleted) {
                            if (serverDoc == null) {
                                store.deleteMetadata(record.syncId)
                            } else {
                                store.saveMetadata(
                                    record.copy(
                                        ownerUid = uid,
                                        sharedVehicleId = sharedId ?: record.sharedVehicleId,
                                        deleted = true,
                                        deletedAt = serverDoc.deletedAtMillis ?: record.deletedAt,
                                        syncState = SyncStates.SYNCED,
                                        remoteRevision = serverDoc.revision,
                                        basePayloadJson = null,
                                        payloadHash = serverDoc.contentHash.ifBlank { hash },
                                        updatedAt = serverDoc.updatedAtMillis,
                                        lastError = null,
                                    ).toSyncRecord(),
                                )
                            }
                        } else if (serverDoc != null) {
                            val docCanonical = runCatching {
                                SyncEntityMapper.canonicalJsonFromJson(
                                    serverDoc.payloadJson.ifBlank { canonical },
                                )
                            }.getOrDefault(canonical)
                            store.saveMetadata(
                                record.copy(
                                    ownerUid = uid,
                                    sharedVehicleId = sharedId ?: record.sharedVehicleId,
                                    deleted = false,
                                    syncState = SyncStates.SYNCED,
                                    remoteRevision = serverDoc.revision,
                                    basePayloadJson = docCanonical,
                                    payloadHash = serverDoc.contentHash.ifBlank { hash },
                                    updatedAt = serverDoc.updatedAtMillis,
                                    schemaVersion = serverDoc.schemaVersion,
                                    lastError = null,
                                ).toSyncRecord(),
                            )
                        }
                        counters.pushed++
                    }

                    is RemoteWriteResult.Conflict -> {
                        counters.conflictsResolved++
                        val remoteDoc = if (sharedId != null && outcome.remote.sharedVehicleId == null) {
                            outcome.remote.copy(sharedVehicleId = sharedId)
                        } else {
                            outcome.remote
                        }
                        applyRemoteDocument(uid, remoteDoc, counters, sharedId)
                        // A resolution may leave the same record pending (merged
                        // edit or deletion beating an edit) or create a conflict
                        // copy. Enqueue both so this run converges when online.
                        val after = store.recordBySyncId(record.syncId)
                        if (after != null && after.ownerUid == uid &&
                            (after.syncState == SyncStates.PENDING || after.syncState == SyncStates.FAILED) &&
                            attempts < maxRetries
                        ) {
                            queue.addLast(after to (attempts + 1))
                        }
                        val newPending = store.allRecords().filter {
                            it.ownerUid == uid && it.syncId != record.syncId &&
                                it.syncState == SyncStates.PENDING && known.add(it.syncId)
                        }
                        for (newRecord in newPending) {
                            queue.addLast(newRecord to 0)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudAccessRevokedException) {
                counters.permanentFailures++
                val message = e.message?.takeIf { it.isNotBlank() }
                    ?: "You no longer have access to this shared vehicle. The change is kept on this device for review or export."
                counters.lastError = message
                if (sharedId != null) {
                    markSharedRevoked(uid, sharedId, message)
                }
                store.saveMetadata(
                    record.copy(syncState = SyncStates.FAILED, lastError = message).toSyncRecord(),
                )
            } catch (e: CloudTransientException) {
                counters.transientFailures++
                val message = e.message?.takeIf { it.isNotBlank() } ?: "Network unavailable"
                counters.lastError = message
                store.saveMetadata(
                    record.copy(syncState = SyncStates.FAILED, lastError = message).toSyncRecord(),
                )
                // Stop hammering a network that just failed; remaining records
                // stay pending for the next retry.
                break
            } catch (e: CloudPermanentException) {
                counters.permanentFailures++
                val message = e.message?.takeIf { it.isNotBlank() } ?: "Cloud rejected the change"
                counters.lastError = message
                store.saveMetadata(
                    record.copy(syncState = SyncStates.FAILED, lastError = message).toSyncRecord(),
                )
            } catch (e: Exception) {
                counters.permanentFailures++
                val message = e.message?.takeIf { it.isNotBlank() } ?: "Sync failed"
                counters.lastError = message
                store.saveMetadata(
                    record.copy(syncState = SyncStates.FAILED, lastError = message).toSyncRecord(),
                )
            }
        }
    }

    // Initial duplicate detection -----------------------------------------

    private suspend fun adoptExactDuplicates(
        uid: String,
        claimedIds: MutableSet<String>,
        remoteByType: Map<String, List<RemoteSyncDocument>>,
        counters: Counters,
    ) {
        val usedRemote = mutableSetOf<String>()
        for (type in PULL_ORDER) {
            val claimed = store.allRecords().filter {
                it.entityType == type && it.syncId in claimedIds && it.sharedVehicleId == null &&
                    !it.deleted && it.payloadJson != null
            }
            val remotes = remoteByType[type].orEmpty().filter { !it.deleted && it.ownerUid == uid }
            for (local in claimed) {
                val localCanonical = runCatching {
                    SyncEntityMapper.canonicalJsonFromJson(local.payloadJson!!)
                }.getOrNull() ?: continue
                val match = remotes.firstOrNull { doc ->
                    val key = "${doc.entityType}:${doc.id}"
                    if (key in usedRemote) return@firstOrNull false
                    val remoteCanonical = runCatching {
                        SyncEntityMapper.canonicalJsonFromJson(doc.payloadJson.ifBlank { "{}" })
                    }.getOrNull() ?: return@firstOrNull false
                    remoteCanonical == localCanonical
                } ?: continue
                val remoteCanonical = SyncEntityMapper.canonicalJsonFromJson(match.payloadJson.ifBlank { "{}" })
                if (match.id == local.syncId) {
                    // Same identity (e.g. fixed settings document or restored
                    // sync metadata) with identical content: just converge.
                    if (local.ownerUid == uid && local.syncState == SyncStates.PENDING) {
                        // Let normal conflict logic handle a same-id different
                        // payload; identical payload can be marked synced now.
                        val meta = local.copy(
                            ownerUid = uid,
                            syncState = SyncStates.SYNCED,
                            remoteRevision = match.revision,
                            basePayloadJson = remoteCanonical,
                            payloadHash = match.contentHash.ifBlank {
                                SyncEntityMapper.contentHash(false, remoteCanonical)
                            },
                            createdAt = match.createdAtMillis,
                            updatedAt = match.updatedAtMillis,
                            createdBy = match.createdBy.ifBlank { uid },
                            lastModifiedBy = match.lastModifiedBy.ifBlank { uid },
                            schemaVersion = match.schemaVersion,
                            lastError = null,
                        ).toSyncRecord()
                        store.saveMetadata(meta)
                        usedRemote += "${match.entityType}:${match.id}"
                        counters.duplicatesAdopted++
                    }
                    continue
                }
                val meta = local.copy(
                    syncId = match.id,
                    ownerUid = uid,
                    syncState = SyncStates.SYNCED,
                    remoteRevision = match.revision,
                    basePayloadJson = remoteCanonical,
                    payloadHash = match.contentHash.ifBlank {
                        SyncEntityMapper.contentHash(false, remoteCanonical)
                    },
                    createdAt = match.createdAtMillis,
                    updatedAt = match.updatedAtMillis,
                    createdBy = match.createdBy.ifBlank { uid },
                    lastModifiedBy = match.lastModifiedBy.ifBlank { uid },
                    schemaVersion = match.schemaVersion,
                    lastError = null,
                ).toSyncRecord()
                store.replaceMetadata(local.syncId, meta)
                usedRemote += "${match.entityType}:${match.id}"
                counters.duplicatesAdopted++
            }
        }
    }

    // Helpers --------------------------------------------------------------

    private suspend fun hasLocalChanges(record: LocalSyncRecord): Boolean {
        if (record.syncState != SyncStates.PENDING && record.syncState != SyncStates.FAILED) return false
        val payload = record.payloadJson ?: return false
        val localHash = SyncEntityMapper.contentHash(
            false,
            SyncEntityMapper.canonicalJsonFromJson(payload),
        )
        val base = record.basePayloadJson ?: return true
        return localHash != SyncEntityMapper.contentHash(
            false,
            SyncEntityMapper.canonicalJsonFromJson(base),
        )
    }

    private fun newSyncedRecord(
        syncId: String,
        entityType: String,
        localId: String,
        ownerUid: String,
        doc: RemoteSyncDocument,
        canonicalPayload: String,
        contentHash: String,
        sharedVehicleId: String? = null,
    ): SyncRecord = SyncRecord(
        syncId = syncId,
        entityType = entityType,
        localId = localId,
        ownerUid = ownerUid,
        createdAt = doc.createdAtMillis.takeIf { it > 0L } ?: now(),
        updatedAt = doc.updatedAtMillis.takeIf { it > 0L } ?: now(),
        createdBy = doc.createdBy.ifBlank { ownerUid },
        lastModifiedBy = doc.lastModifiedBy.ifBlank { ownerUid },
        syncState = SyncStates.SYNCED,
        deleted = false,
        deletedAt = null,
        schemaVersion = doc.schemaVersion,
        remoteRevision = doc.revision,
        basePayloadJson = canonicalPayload,
        payloadHash = contentHash,
        lastError = null,
        sharedVehicleId = sharedVehicleId,
    )

    private class Counters {
        var pushed = 0
        var pulled = 0
        var deletesApplied = 0
        var deletesQueued = 0
        var conflictsResolved = 0
        var conflictCopiesCreated = 0
        var duplicatesAdopted = 0
        var skippedOrphans = 0
        var permanentFailures = 0
        var transientFailures = 0
        var lastError: String? = null

        fun result() = SyncRunResult(
            pushed = pushed,
            pulled = pulled,
            deletesApplied = deletesApplied,
            conflictsResolved = conflictsResolved,
            duplicatesAdopted = duplicatesAdopted,
            permanentFailures = permanentFailures,
            transientFailures = transientFailures,
            lastError = lastError,
        )
    }

    private companion object {
        val PULL_ORDER = SyncEntityTypes.PULL_ORDER
        val PUSH_ORDER = SyncEntityTypes.PUSH_ORDER

        /** Re-read a small overlap to avoid missing same-millisecond writes. */
        const val CURSOR_OVERLAP_MS = 5_000L
    }
}
