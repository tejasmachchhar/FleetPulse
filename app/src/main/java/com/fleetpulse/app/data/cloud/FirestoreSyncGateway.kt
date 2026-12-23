package com.fleetpulse.app.data.cloud

import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.sync.CloudPermanentException
import com.fleetpulse.app.data.sync.CloudSyncGateway
import com.fleetpulse.app.data.sync.CloudTransientException
import com.fleetpulse.app.data.sync.RemoteSyncDocument
import com.fleetpulse.app.data.sync.RemoteWriteRequest
import com.fleetpulse.app.data.sync.RemoteWriteResult
import com.fleetpulse.app.data.sync.SyncEntityMapper
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.Timestamp
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.io.IOException
import java.util.Date

/**
 * Firestore implementation of [CloudSyncGateway]. All document paths are
 * strictly `/users/{authUid}/{entityType}/{syncId}`; authentication is handled
 * by FirebaseAuth and enforced independently by `firestore.rules`.
 */
class FirestoreSyncGateway(
    private val firestore: FirebaseFirestore,
) : CloudSyncGateway {

    override suspend fun writeDocument(
        uid: String,
        request: RemoteWriteRequest,
    ): RemoteWriteResult {
        val ref = collection(uid, request.entityType).document(request.syncId)
        return cloudCall {
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(ref)
                val existing = if (snapshot.exists()) snapshot.toRemote(request.entityType) else null
                if (existing == null) {
                    if (request.deleted) {
                        return@runTransaction RemoteWriteResult.Applied(null)
                    }
                    if (request.expectedRemoteRevision != 0L) {
                        // The cloud document vanished without a local tombstone.
                        // Return a synthetic tombstone so the stale device does
                        // not recreate a deleted record.
                        return@runTransaction RemoteWriteResult.Conflict(
                            RemoteSyncDocument(
                                id = request.syncId,
                                entityType = request.entityType,
                                ownerUid = uid,
                                payloadJson = "{}",
                                createdAtMillis = request.createdAtMillis,
                                updatedAtMillis = request.updatedAtMillis,
                                createdBy = request.createdBy,
                                lastModifiedBy = request.lastModifiedBy,
                                deleted = true,
                                deletedAtMillis = request.updatedAtMillis,
                                revision = request.expectedRemoteRevision + 1,
                                serverUpdatedAtMs = System.currentTimeMillis(),
                                contentHash = SyncEntityMapper.contentHash(true, "{}"),
                                schemaVersion = request.schemaVersion,
                                deviceId = request.deviceId,
                            ),
                        )
                    }
                    transaction.set(ref, documentMap(uid, request, revision = 1L))
                    return@runTransaction RemoteWriteResult.Applied(
                        request.toRemoteDocument(uid, revision = 1L),
                    )
                }

                // Exact retry after a lost response: idempotent, no second write.
                if (existing.contentHash == request.contentHash && existing.deleted == request.deleted) {
                    return@runTransaction RemoteWriteResult.Applied(existing)
                }
                if (existing.revision != request.expectedRemoteRevision) {
                    return@runTransaction RemoteWriteResult.Conflict(existing)
                }
                val newRevision = existing.revision + 1L
                transaction.set(ref, documentMap(uid, request, revision = newRevision))
                RemoteWriteResult.Applied(request.toRemoteDocument(uid, revision = newRevision))
            }.await()
        }
    }

    override suspend fun fetchAll(uid: String, entityType: String): List<RemoteSyncDocument> =
        cloudCall {
            val collection = collection(uid, entityType)
            val out = mutableListOf<RemoteSyncDocument>()
            var last: DocumentSnapshot? = null
            while (true) {
                var query: Query = collection.orderBy(FieldPath.documentId()).limit(PAGE_SIZE)
                if (last != null) query = query.startAfter(last)
                val snapshot = query.get(Source.SERVER).await()
                if (snapshot.isEmpty) break
                out += snapshot.documents.map { it.toRemote(entityType) }
                last = snapshot.documents.last()
                if (snapshot.size() < PAGE_SIZE) break
            }
            out
        }

    override suspend fun fetchChangesSince(
        uid: String,
        entityType: String,
        sinceServerMs: Long,
    ): List<RemoteSyncDocument> = cloudCall {
        val collection = collection(uid, entityType)
        val out = mutableListOf<RemoteSyncDocument>()
        var last: DocumentSnapshot? = null
        while (true) {
            var query: Query = collection
                .whereGreaterThan("serverUpdatedAt", Timestamp(Date(sinceServerMs)))
                .orderBy("serverUpdatedAt")
                .limit(PAGE_SIZE)
            if (last != null) query = query.startAfter(last)
            val snapshot = query.get(Source.SERVER).await()
            if (snapshot.isEmpty) break
            out += snapshot.documents.map { it.toRemote(entityType) }
            last = snapshot.documents.last()
            if (snapshot.size() < PAGE_SIZE) break
        }
        out
    }

    override suspend fun countDocuments(uid: String): Int = cloudCall {
        var total = 0L
        for (type in SyncEntityTypes.ALL) {
            total += collection(uid, type)
                .whereEqualTo("deleted", false)
                .count()
                .get(AggregateSource.SERVER)
                .await()
                .count
        }
        total.toInt()
    }

    override suspend fun deleteAllForAccount(uid: String): Int = cloudCall {
        var deleted = 0
        for (type in SyncEntityTypes.ALL) {
            val collection = collection(uid, type)
            while (true) {
                val snapshot = collection.limit(400).get(Source.SERVER).await()
                if (snapshot.isEmpty) break
                val batch = firestore.batch()
                snapshot.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
                deleted += snapshot.size()
                if (snapshot.size() < 400) break
            }
        }
        deleted
    }

    @OptIn(FlowPreview::class)
    override fun observeChanges(uid: String, sinceServerMs: Long): Flow<Unit> = callbackFlow {
        if (sinceServerMs <= 0L) {
            awaitClose { }
            return@callbackFlow
        }
        val registrations = mutableListOf<ListenerRegistration>()
        val timestamp = Timestamp(Date(sinceServerMs))
        for (type in SyncEntityTypes.ALL) {
            var initialSnapshot = true
            val registration = collection(uid, type)
                .whereGreaterThan("serverUpdatedAt", timestamp)
                .orderBy("serverUpdatedAt", Query.Direction.DESCENDING)
                .limit(OBSERVER_LIMIT)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    if (initialSnapshot) {
                        // Startup already performs a sync; only later changes
                        // should trigger a foreground sync request.
                        initialSnapshot = false
                        return@addSnapshotListener
                    }
                    trySend(Unit)
                }
            registrations += registration
        }
        awaitClose { registrations.forEach { it.remove() } }
    }.debounce(1_500L)

    private fun collection(uid: String, entityType: String) =
        firestore.collection("users").document(uid).collection(entityType)

    private fun documentMap(
        uid: String,
        request: RemoteWriteRequest,
        revision: Long,
    ): Map<String, Any?> {
        val payload = if (request.deleted) {
            emptyMap<String, Any?>()
        } else {
            SyncEntityMapper.jsonToMap(JSONObject(request.payloadJson))
        }
        return mapOf(
            "ownerUid" to uid,
            "entityType" to request.entityType,
            "payload" to payload,
            "createdAt" to request.createdAtMillis,
            "updatedAt" to request.updatedAtMillis,
            "createdBy" to request.createdBy,
            "lastModifiedBy" to request.lastModifiedBy,
            "deleted" to request.deleted,
            "deletedAt" to if (request.deleted) request.updatedAtMillis else null,
            "revision" to revision,
            "schemaVersion" to request.schemaVersion,
            "contentHash" to request.contentHash,
            "deviceId" to request.deviceId,
            "serverUpdatedAt" to FieldValue.serverTimestamp(),
        )
    }

    private fun RemoteWriteRequest.toRemoteDocument(uid: String, revision: Long): RemoteSyncDocument =
        RemoteSyncDocument(
            id = syncId,
            entityType = entityType,
            ownerUid = uid,
            payloadJson = if (deleted) "{}" else payloadJson,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis,
            createdBy = createdBy,
            lastModifiedBy = lastModifiedBy,
            deleted = deleted,
            deletedAtMillis = if (deleted) updatedAtMillis else null,
            revision = revision,
            serverUpdatedAtMs = System.currentTimeMillis(),
            contentHash = contentHash,
            schemaVersion = schemaVersion,
            deviceId = deviceId,
        )

    private fun DocumentSnapshot.toRemote(collectionEntityType: String): RemoteSyncDocument {
        val payloadMap = get("payload") as? Map<*, *> ?: emptyMap<String, Any?>()
        val payloadJson = if (getBoolean("deleted") == true) {
            "{}"
        } else {
            SyncEntityMapper.canonicalJson(
                SyncEntityMapper.mapToJsonObject(
                    payloadMap.entries.associate { (k, v) -> k.toString() to normalizeFirestoreValue(v) },
                ),
            )
        }
        return RemoteSyncDocument(
            id = id,
            entityType = getString("entityType")?.takeIf { it.isNotBlank() } ?: collectionEntityType,
            ownerUid = getString("ownerUid").orEmpty(),
            payloadJson = payloadJson,
            createdAtMillis = getLong("createdAt") ?: 0L,
            updatedAtMillis = getLong("updatedAt") ?: 0L,
            createdBy = getString("createdBy").orEmpty(),
            lastModifiedBy = getString("lastModifiedBy").orEmpty(),
            deleted = getBoolean("deleted") ?: false,
            deletedAtMillis = getLong("deletedAt"),
            revision = getLong("revision") ?: 0L,
            serverUpdatedAtMs = getTimestamp("serverUpdatedAt")?.toDate()?.time ?: 0L,
            contentHash = getString("contentHash").orEmpty(),
            schemaVersion = (getLong("schemaVersion") ?: 1L).toInt(),
            deviceId = getString("deviceId").orEmpty(),
        )
    }

    private fun normalizeFirestoreValue(value: Any?): Any? = when (value) {
        is Map<*, *> -> value.entries.associate { (k, v) -> k.toString() to normalizeFirestoreValue(v) }
        is List<*> -> value.map { normalizeFirestoreValue(it) }
        else -> value
    }

    private suspend fun <T> cloudCall(block: suspend () -> T): T {
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: CloudTransientException) {
            throw e
        } catch (e: CloudPermanentException) {
            throw e
        } catch (e: Exception) {
            throw e.toCloudException()
        }
    }

    private fun Exception.toCloudException(): Exception = when (this) {
        is FirebaseNetworkException, is IOException ->
            CloudTransientException("No connection. Changes will retry.", this)
        is FirebaseTooManyRequestsException ->
            CloudTransientException("Cloud is busy. Changes will retry.", this)
        is FirebaseFirestoreException -> when (code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
            FirebaseFirestoreException.Code.ABORTED,
            -> CloudTransientException("Cloud temporarily unavailable. Changes will retry.", this)
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            FirebaseFirestoreException.Code.UNAUTHENTICATED,
            -> CloudPermanentException("Cloud access was denied by security rules.", this)
            FirebaseFirestoreException.Code.INVALID_ARGUMENT,
            FirebaseFirestoreException.Code.FAILED_PRECONDITION,
            -> CloudPermanentException("Cloud rejected this change (${code.name}).", this)
            else -> CloudTransientException("Cloud request failed. Changes will retry.", this)
        }
        else -> CloudTransientException("Cloud request failed. Changes will retry.", this)
    }

    private companion object {
        const val PAGE_SIZE = 400L
        // Only the newest matching document is needed to trigger a pull.
        const val OBSERVER_LIMIT = 1L
    }
}
