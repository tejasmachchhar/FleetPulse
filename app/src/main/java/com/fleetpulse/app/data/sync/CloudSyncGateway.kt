package com.fleetpulse.app.data.sync

import kotlinx.coroutines.flow.Flow

/** Versioned Firestore document as seen by the sync engine. */
data class RemoteSyncDocument(
    val id: String,
    val entityType: String,
    val ownerUid: String,
    val payloadJson: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val createdBy: String,
    val lastModifiedBy: String,
    val deleted: Boolean,
    val deletedAtMillis: Long?,
    val revision: Long,
    val serverUpdatedAtMs: Long,
    val contentHash: String,
    val schemaVersion: Int = SyncEntityMapper.SCHEMA_VERSION,
    val deviceId: String = "",
)

data class RemoteWriteRequest(
    val syncId: String,
    val entityType: String,
    val payloadJson: String,
    val contentHash: String,
    val deleted: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val createdBy: String,
    val lastModifiedBy: String,
    val deviceId: String,
    val expectedRemoteRevision: Long,
    val schemaVersion: Int = SyncEntityMapper.SCHEMA_VERSION,
)

sealed interface RemoteWriteResult {
    /** Applied by the server. A null document means a tombstone for a never-created doc. */
    data class Applied(val document: RemoteSyncDocument?) : RemoteWriteResult
    data class Conflict(val remote: RemoteSyncDocument) : RemoteWriteResult
}

/** Temporary failure: keep the local change pending and retry with backoff. */
class CloudTransientException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Permanent rejection for one document (rules/schema), recorded as FAILED. */
class CloudPermanentException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Narrow Firestore boundary used by the sync engine. Implementations must
 * address documents at `users/{uid}/{entityType}/{syncId}` only and must
 * never expose data across accounts.
 */
interface CloudSyncGateway {
    suspend fun writeDocument(uid: String, request: RemoteWriteRequest): RemoteWriteResult

    /** Full collection fetch for initial merge/recovery, paginated internally. */
    suspend fun fetchAll(uid: String, entityType: String): List<RemoteSyncDocument>

    /** Incremental fetch ordered by server `updatedAt`; includes tombstones. */
    suspend fun fetchChangesSince(
        uid: String,
        entityType: String,
        sinceServerMs: Long,
    ): List<RemoteSyncDocument>

    /** Total document count across the user's synchronised collections. */
    suspend fun countDocuments(uid: String): Int

    /** Deletes all documents under `/users/{uid}`; used before account deletion. */
    suspend fun deleteAllForAccount(uid: String): Int

    /**
     * Foreground-only incremental observer: emits when documents newer than
     * [sinceServerMs] change. Implementations skip the initial snapshot so this
     * cannot duplicate the startup sync. Background WorkManager sync remains
     * the durable recovery path.
     */
    fun observeChanges(uid: String, sinceServerMs: Long): Flow<Unit>
}
