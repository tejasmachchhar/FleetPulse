package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.SyncRecord
import kotlinx.coroutines.flow.Flow

/**
 * Local view of one synchronised record. [payloadJson] is the *current* encoded
 * Room value (or null when the local row was deleted); it is computed from the
 * local source-of-truth rows rather than trusted from cloud metadata.
 */
data class LocalSyncRecord(
    val syncId: String,
    val entityType: String,
    val localId: String,
    val ownerUid: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val createdBy: String?,
    val lastModifiedBy: String?,
    val syncState: String,
    val deleted: Boolean,
    val deletedAt: Long?,
    val schemaVersion: Int,
    val remoteRevision: Long,
    val basePayloadJson: String?,
    val payloadHash: String?,
    val lastError: String?,
    val payloadJson: String?,
    val sharedVehicleId: String? = null,
) {
    fun toSyncRecord(): SyncRecord = SyncRecord(
        syncId = syncId,
        entityType = entityType,
        localId = localId,
        ownerUid = ownerUid,
        createdAt = createdAt,
        updatedAt = updatedAt,
        createdBy = createdBy,
        lastModifiedBy = lastModifiedBy,
        syncState = syncState,
        deleted = deleted,
        deletedAt = deletedAt,
        schemaVersion = schemaVersion,
        remoteRevision = remoteRevision,
        basePayloadJson = basePayloadJson,
        payloadHash = payloadHash,
        lastError = lastError,
        sharedVehicleId = sharedVehicleId,
    )
}

/** Thrown when a child document arrives before (or without) its parent vehicle. */
class SyncParentMissingException(message: String) : Exception(message)

/**
 * Persistence boundary used by [SyncEngine]. The production implementation is
 * backed by Room; JVM tests use an in-memory implementation with identical
 * semantics. Every method that writes local entities must keep the Room row and
 * its sync metadata consistent.
 */
interface SyncLocalStore {
    /** All metadata rows, including tombstones, with current payloads materialised. */
    suspend fun allRecords(): List<LocalSyncRecord>

    suspend fun recordBySyncId(syncId: String): LocalSyncRecord?

    suspend fun recordForEntity(entityType: String, localId: String): LocalSyncRecord?

    /** Count non-deleted user records owned by [uid] or still unowned (guest); settings is excluded. */
    suspend fun countEligibleLocal(uid: String): Int

    /** Non-deleted, unowned, unsynchronised local rows. */
    suspend fun unownedLocalRecords(): List<LocalSyncRecord>

    /**
     * Persist metadata only (base payload, revision, state, tombstones, owner).
     * When replacing a row with a different syncId use [replaceMetadata].
     */
    suspend fun saveMetadata(record: SyncRecord)

    /** Atomically replaces the metadata keyed by [oldSyncId] with [newRecord]. */
    suspend fun replaceMetadata(oldSyncId: String, newRecord: SyncRecord)

    suspend fun deleteMetadata(syncId: String)

    /**
     * Decodes [payloadJson] into the matching Room entity, updating the row for
     * [preferredLocalId] or creating a new local row derived from [syncId].
     * Returns the local primary key used. For service schedules this is the
     * local vehicle ID resolved from `vehicleSyncId`.
     */
    suspend fun materializeEntity(
        entityType: String,
        syncId: String,
        preferredLocalId: String?,
        payloadJson: String,
    ): String

    /** Deletes the local Room row for the given record (cascades for vehicles). */
    suspend fun deleteEntity(entityType: String, localId: String)

    /** Detaches local data from a deleted account without deleting local rows. */
    suspend fun detachOwner(uid: String)

    /**
     * Pending + failed local sync records for [uid] as a live count. Used for
     * the subtle sync status in Account; never queried from the UI directly.
     */
    fun observePendingCount(uid: String): Flow<Int>
}
