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
    /** Non-null for documents stored under `/sharedVehicles/{sharedVehicleId}`. */
    val sharedVehicleId: String? = null,
    /** Only meaningful for shared vehicle root documents. */
    val sharingActive: Boolean = true,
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
open class CloudPermanentException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * The signed-in account is no longer an active member of the shared vehicle
 * (removed, sharing stopped, or the vehicle was deleted). Pending local rows
 * are kept for review/export and never retried under another identity.
 */
class CloudAccessRevokedException(message: String, cause: Throwable? = null) :
    CloudPermanentException(message, cause)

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

    /** Total non-deleted user document count; the singleton settings doc is excluded. */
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

    // Release 3: shared-vehicle sync -------------------------------------

    /** Writes a document under `/sharedVehicles/{vehicleId}/{entityType}/{syncId}`. */
    suspend fun writeSharedDocument(
        uid: String,
        vehicleId: String,
        request: RemoteWriteRequest,
    ): RemoteWriteResult = throw CloudPermanentException("Sharing is not available on this backend.")

    /** Fetches the canonical shared vehicle root document, or null when awaited. */
    suspend fun fetchSharedVehicle(uid: String, vehicleId: String): RemoteSyncDocument? =
        throw CloudPermanentException("Sharing is not available on this backend.")

    suspend fun fetchSharedAll(
        uid: String,
        vehicleId: String,
        entityType: String,
    ): List<RemoteSyncDocument> = throw CloudPermanentException("Sharing is not available on this backend.")

    suspend fun fetchSharedChangesSince(
        uid: String,
        vehicleId: String,
        entityType: String,
        sinceServerMs: Long,
    ): List<RemoteSyncDocument> = throw CloudPermanentException("Sharing is not available on this backend.")

    /** Selective foreground listeners for only the active shared vehicles. */
    fun observeSharedChanges(
        uid: String,
        vehicleIds: Set<String>,
        sinceServerMs: Long,
    ): Flow<Unit> = kotlinx.coroutines.flow.emptyFlow()

    /**
     * Foreground listener for the signed-in account's own membership documents
     * only. Lets a new invitation acceptance or removal wake a targeted sync
     * without watching other accounts' data or every shared vehicle.
     */
    fun observeSharedMemberships(uid: String): Flow<Unit> =
        kotlinx.coroutines.flow.emptyFlow()

    // Release 3: membership, invitations and ownership -------------------

    suspend fun fetchMemberships(uid: String): List<RemoteMembership> =
        throw CloudPermanentException("Sharing is not available on this backend.")

    suspend fun fetchSharedVehicleInfo(uid: String, vehicleId: String): RemoteSharedVehicleInfo? =
        throw CloudPermanentException("Sharing is not available on this backend.")

    suspend fun fetchMembers(uid: String, vehicleId: String): List<RemoteMembership> =
        throw CloudPermanentException("Sharing is not available on this backend.")

    suspend fun fetchInvitations(uid: String, vehicleId: String): List<RemoteInvitation> =
        throw CloudPermanentException("Sharing is not available on this backend.")

    suspend fun fetchInvitation(uid: String, vehicleId: String, token: String): RemoteInvitation? =
        throw CloudPermanentException("Sharing is not available on this backend.")

    suspend fun shareVehicle(uid: String, request: ShareVehicleRequest) {
        throw CloudPermanentException("Sharing is not available on this backend.")
    }

    suspend fun stopSharing(uid: String, vehicleId: String) {
        throw CloudPermanentException("Sharing is not available on this backend.")
    }

    suspend fun createInvitation(
        uid: String,
        vehicleId: String,
        token: String,
        role: String,
        invitedEmail: String,
        expiresAtMillis: Long,
        nowMillis: Long,
    ) {
        throw CloudPermanentException("Sharing is not available on this backend.")
    }

    suspend fun revokeInvitation(uid: String, vehicleId: String, token: String) {
        throw CloudPermanentException("Sharing is not available on this backend.")
    }

    suspend fun acceptInvitation(
        uid: String,
        vehicleId: String,
        token: String,
        displayName: String,
        email: String,
        nowMillis: Long,
    ): RemoteMembership = throw CloudPermanentException("Sharing is not available on this backend.")

    suspend fun removeMember(uid: String, vehicleId: String, memberUid: String) {
        throw CloudPermanentException("Sharing is not available on this backend.")
    }

    suspend fun updateMemberRole(uid: String, vehicleId: String, memberUid: String, role: String) {
        throw CloudPermanentException("Sharing is not available on this backend.")
    }

    suspend fun transferOwnership(uid: String, vehicleId: String, newOwnerUid: String) {
        throw CloudPermanentException("Sharing is not available on this backend.")
    }

    suspend fun writeAuditLog(
        uid: String,
        vehicleId: String,
        action: String,
        targetId: String,
        detail: String,
    ) {
        throw CloudPermanentException("Sharing is not available on this backend.")
    }
}
