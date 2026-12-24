package com.fleetpulse.app.data.cloud

import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.sync.CloudPermanentException
import com.fleetpulse.app.data.sync.CloudAccessRevokedException
import com.fleetpulse.app.data.sync.CloudSyncGateway
import com.fleetpulse.app.data.sync.CloudTransientException
import com.fleetpulse.app.data.sync.RemoteInvitation
import com.fleetpulse.app.data.sync.RemoteMembership
import com.fleetpulse.app.data.sync.RemoteSharedVehicleInfo
import com.fleetpulse.app.data.sync.RemoteSyncDocument
import com.fleetpulse.app.data.sync.RemoteWriteRequest
import com.fleetpulse.app.data.sync.RemoteWriteResult
import com.fleetpulse.app.data.sync.ShareVehicleRequest
import com.fleetpulse.app.data.sync.SharedAuditActions
import com.fleetpulse.app.data.sync.SharedEntityTypes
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

    // Release 3: shared vehicle sync ---------------------------------------

    override suspend fun writeSharedDocument(
        uid: String,
        vehicleId: String,
        request: RemoteWriteRequest,
    ): RemoteWriteResult = sharedCall {
        if (request.entityType == SyncEntityTypes.VEHICLE) {
            writeSharedVehicleRoot(uid, vehicleId, request)
        } else {
            writeSharedChild(uid, vehicleId, request)
        }
    }

    private suspend fun writeSharedVehicleRoot(
        uid: String,
        vehicleId: String,
        request: RemoteWriteRequest,
    ): RemoteWriteResult {
        val ref = sharedRoot(vehicleId)
        return firestore.runTransaction { tx ->
            val snap = tx.get(ref)
            val existing = if (snap.exists()) {
                snap.toRemote(SyncEntityTypes.VEHICLE, sharedVehicleId = vehicleId)
            } else {
                null
            }
            val sharingActive = snap.getBoolean("sharingActive") ?: true
            if (existing == null) {
                if (request.deleted) return@runTransaction RemoteWriteResult.Applied(null)
                if (request.expectedRemoteRevision != 0L) {
                    return@runTransaction RemoteWriteResult.Conflict(
                        RemoteSyncDocument(
                            id = vehicleId,
                            entityType = SyncEntityTypes.VEHICLE,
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
                            sharedVehicleId = vehicleId,
                            sharingActive = sharingActive,
                        ),
                    )
                }
                tx.set(ref, sharedRootMap(uid, request, revision = 1L, existingSnap = null, sharingActive = true))
                return@runTransaction RemoteWriteResult.Applied(
                    request.toRemoteDocument(uid, revision = 1L).copy(
                        sharedVehicleId = vehicleId,
                        sharingActive = true,
                    ),
                )
            }
            if (request.deleted) {
                throw CloudPermanentException(
                    "Shared vehicles cannot be deleted while shared. Stop sharing first.",
                )
            }
            if (existing.contentHash == request.contentHash && existing.deleted == request.deleted) {
                return@runTransaction RemoteWriteResult.Applied(
                    existing.copy(sharingActive = sharingActive),
                )
            }
            if (existing.revision != request.expectedRemoteRevision) {
                return@runTransaction RemoteWriteResult.Conflict(
                    existing.copy(sharingActive = sharingActive),
                )
            }
            val newRevision = existing.revision + 1L
            tx.set(
                ref,
                sharedRootMap(uid, request, revision = newRevision, existingSnap = snap, sharingActive = sharingActive),
            )
            RemoteWriteResult.Applied(
                request.toRemoteDocument(uid, revision = newRevision).copy(
                    sharedVehicleId = vehicleId,
                    sharingActive = sharingActive,
                ),
            )
        }.await()
    }

    private suspend fun writeSharedChild(
        uid: String,
        vehicleId: String,
        request: RemoteWriteRequest,
    ): RemoteWriteResult {
        val ref = sharedRoot(vehicleId).collection(request.entityType).document(request.syncId)
        return firestore.runTransaction { tx ->
            val snap = tx.get(ref)
            val existing = if (snap.exists()) {
                snap.toRemote(request.entityType, sharedVehicleId = vehicleId)
            } else {
                null
            }
            if (existing == null) {
                if (request.deleted) return@runTransaction RemoteWriteResult.Applied(null)
                if (request.expectedRemoteRevision != 0L) {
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
                            sharedVehicleId = vehicleId,
                        ),
                    )
                }
                tx.set(ref, sharedChildMap(uid, request, revision = 1L))
                return@runTransaction RemoteWriteResult.Applied(
                    request.toRemoteDocument(uid, revision = 1L).copy(sharedVehicleId = vehicleId),
                )
            }
            if (existing.contentHash == request.contentHash && existing.deleted == request.deleted) {
                return@runTransaction RemoteWriteResult.Applied(existing)
            }
            if (existing.revision != request.expectedRemoteRevision) {
                return@runTransaction RemoteWriteResult.Conflict(existing)
            }
            val newRevision = existing.revision + 1L
            tx.set(ref, sharedChildMap(uid, request, revision = newRevision))
            val auditRef = sharedRoot(vehicleId).collection("auditLog").document()
            tx.set(
                auditRef,
                auditMap(
                    uid = uid,
                    vehicleId = vehicleId,
                    action = if (request.deleted) {
                        SharedAuditActions.RECORD_DELETED
                    } else {
                        SharedAuditActions.RECORD_UPDATED
                    },
                    targetId = request.syncId,
                    detail = request.entityType,
                ),
            )
            RemoteWriteResult.Applied(
                request.toRemoteDocument(uid, revision = newRevision).copy(sharedVehicleId = vehicleId),
            )
        }.await()
    }

    override suspend fun fetchSharedVehicle(uid: String, vehicleId: String): RemoteSyncDocument? =
        sharedCall {
            val snap = sharedRoot(vehicleId).get(Source.SERVER).await()
            if (!snap.exists()) null else snap.toRemote(SyncEntityTypes.VEHICLE, sharedVehicleId = vehicleId)
        }

    override suspend fun fetchSharedAll(
        uid: String,
        vehicleId: String,
        entityType: String,
    ): List<RemoteSyncDocument> = sharedCall {
        val collection = sharedRoot(vehicleId).collection(entityType)
        val out = mutableListOf<RemoteSyncDocument>()
        var last: DocumentSnapshot? = null
        while (true) {
            var query: Query = collection.orderBy(FieldPath.documentId()).limit(PAGE_SIZE)
            if (last != null) query = query.startAfter(last)
            val snapshot = query.get(Source.SERVER).await()
            if (snapshot.isEmpty) break
            out += snapshot.documents.map { it.toRemote(entityType, sharedVehicleId = vehicleId) }
            last = snapshot.documents.last()
            if (snapshot.size() < PAGE_SIZE) break
        }
        out
    }

    override suspend fun fetchSharedChangesSince(
        uid: String,
        vehicleId: String,
        entityType: String,
        sinceServerMs: Long,
    ): List<RemoteSyncDocument> = sharedCall {
        val collection = sharedRoot(vehicleId).collection(entityType)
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
            out += snapshot.documents.map { it.toRemote(entityType, sharedVehicleId = vehicleId) }
            last = snapshot.documents.last()
            if (snapshot.size() < PAGE_SIZE) break
        }
        out
    }

    @OptIn(FlowPreview::class)
    override fun observeSharedChanges(
        uid: String,
        vehicleIds: Set<String>,
        sinceServerMs: Long,
    ): Flow<Unit> = callbackFlow {
        if (sinceServerMs <= 0L || vehicleIds.isEmpty()) {
            awaitClose { }
            return@callbackFlow
        }
        val registrations = mutableListOf<ListenerRegistration>()
        val timestamp = Timestamp(Date(sinceServerMs))
        for (vehicleId in vehicleIds) {
            val root = sharedRoot(vehicleId)
            var rootInitial = true
            registrations += root.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                if (rootInitial) {
                    rootInitial = false
                    return@addSnapshotListener
                }
                trySend(Unit)
            }
            for (type in SharedEntityTypes.COLLECTIONS) {
                var initial = true
                registrations += root.collection(type)
                    .whereGreaterThan("serverUpdatedAt", timestamp)
                    .orderBy("serverUpdatedAt", Query.Direction.DESCENDING)
                    .limit(OBSERVER_LIMIT)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            close(error)
                            return@addSnapshotListener
                        }
                        if (snapshot == null) return@addSnapshotListener
                        if (initial) {
                            initial = false
                            return@addSnapshotListener
                        }
                        trySend(Unit)
                    }
            }
        }
        awaitClose { registrations.forEach { it.remove() } }
    }.debounce(1_500L)

    override fun observeSharedMemberships(uid: String): Flow<Unit> = callbackFlow {
        if (uid.isBlank()) {
            awaitClose { }
            return@callbackFlow
        }
        var initial = true
        val registration = firestore.collectionGroup("members")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                if (initial) {
                    initial = false
                    return@addSnapshotListener
                }
                trySend(Unit)
            }
        awaitClose { registration.remove() }
    }.debounce(1_500L)

    override suspend fun fetchMemberships(uid: String): List<RemoteMembership> = sharedCall {
        val snapshot = firestore.collectionGroup("members")
            .whereEqualTo("uid", uid)
            .get(Source.SERVER)
            .await()
        snapshot.documents.mapNotNull { doc -> doc.toRemoteMembership() }
    }

    override suspend fun fetchSharedVehicleInfo(
        uid: String,
        vehicleId: String,
    ): RemoteSharedVehicleInfo? = sharedCall {
        val snap = sharedRoot(vehicleId).get(Source.SERVER).await()
        if (!snap.exists()) return@sharedCall null
        RemoteSharedVehicleInfo(
            vehicleId = vehicleId,
            ownerUid = snap.getString("ownerUid").orEmpty(),
            sharingActive = snap.getBoolean("sharingActive") ?: false,
            deleted = snap.getBoolean("deleted") ?: false,
            ownerDisplayName = null,
        )
    }

    override suspend fun fetchMembers(uid: String, vehicleId: String): List<RemoteMembership> =
        sharedCall {
            val snapshot = sharedRoot(vehicleId).collection("members")
                .get(Source.SERVER)
                .await()
            snapshot.documents.mapNotNull { doc -> doc.toRemoteMembership(vehicleId) }
        }

    override suspend fun fetchInvitations(uid: String, vehicleId: String): List<RemoteInvitation> =
        sharedCall {
            val snapshot = sharedRoot(vehicleId).collection("invitations")
                .get(Source.SERVER)
                .await()
            snapshot.documents.mapNotNull { doc -> doc.toRemoteInvitation(vehicleId) }
        }

    override suspend fun fetchInvitation(
        uid: String,
        vehicleId: String,
        token: String,
    ): RemoteInvitation? = sharedCall {
        val snap = sharedRoot(vehicleId).collection("invitations").document(token)
            .get(Source.SERVER)
            .await()
        if (!snap.exists()) null else snap.toRemoteInvitation(vehicleId)
    }

    override suspend fun shareVehicle(uid: String, request: ShareVehicleRequest) {
        sharedCall {
            val rootRef = sharedRoot(request.vehicleId)
            val ownerMemberRef = rootRef.collection("members").document(uid)
            val canonicalVehicle = SyncEntityMapper.canonicalJsonFromJson(request.vehiclePayloadJson)
            val vehicleHash = SyncEntityMapper.contentHash(false, canonicalVehicle)
            firestore.runTransaction { tx ->
                val rootSnap = tx.get(rootRef)
                val memberSnap = tx.get(ownerMemberRef)
                val revision = if (rootSnap.exists()) {
                    (rootSnap.getLong("revision") ?: 1L) + 1L
                } else {
                    1L
                }
                val rootRequest = RemoteWriteRequest(
                    syncId = request.vehicleId,
                    entityType = SyncEntityTypes.VEHICLE,
                    payloadJson = canonicalVehicle,
                    contentHash = vehicleHash,
                    deleted = false,
                    createdAtMillis = rootSnap.getLong("createdAt") ?: request.now,
                    updatedAtMillis = request.now,
                    createdBy = rootSnap.getString("createdBy") ?: uid,
                    lastModifiedBy = uid,
                    deviceId = request.deviceId,
                    expectedRemoteRevision = if (rootSnap.exists()) {
                        (rootSnap.getLong("revision") ?: 1L) - 1L
                    } else {
                        0L
                    },
                    schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
                )
                tx.set(
                    rootRef,
                    sharedRootMap(
                        uid = uid,
                        request = rootRequest,
                        revision = revision,
                        existingSnap = if (rootSnap.exists()) rootSnap else null,
                        sharingActive = true,
                    ),
                )
                val needOwnerDoc = !memberSnap.exists() ||
                    memberSnap.getString("role") != "owner" ||
                    memberSnap.getBoolean("active") != true
                if (needOwnerDoc) {
                    tx.set(
                        ownerMemberRef,
                        mapOf(
                            "uid" to uid,
                            "vehicleId" to request.vehicleId,
                            "role" to "owner",
                            "displayName" to request.displayName.ifBlank { "Owner" }.take(80),
                            "active" to true,
                            "joinedAt" to (memberSnap.getLong("joinedAt") ?: request.now),
                            "updatedAt" to request.now,
                            "invitedBy" to "",
                            "invitationId" to "",
                        ),
                    )
                }
                tx.set(
                    rootRef.collection("auditLog").document(),
                    auditMap(
                        uid = uid,
                        vehicleId = request.vehicleId,
                        action = SharedAuditActions.SHARE_VEHICLE,
                        targetId = request.vehicleId,
                        detail = request.displayName.take(120),
                    ),
                )
            }.await()

            // Copy every local record into the canonical shared collections.
            for (child in request.children) {
                copySharedChildIdempotent(uid, request.vehicleId, child)
            }
            // Clean old personal cloud copies last so a partial failure can be
            // retried without creating a second vehicle identity.
            deletePersonalDocuments(uid, request.personalChildIdsByType)
        }
    }

    private suspend fun copySharedChildIdempotent(
        uid: String,
        vehicleId: String,
        request: RemoteWriteRequest,
    ) {
        val ref = sharedRoot(vehicleId).collection(request.entityType).document(request.syncId)
        firestore.runTransaction { tx ->
            val snap = tx.get(ref)
            val existing = if (snap.exists()) {
                snap.toRemote(request.entityType, sharedVehicleId = vehicleId)
            } else {
                null
            }
            if (existing != null &&
                existing.contentHash == request.contentHash &&
                existing.deleted == request.deleted
            ) {
                return@runTransaction
            }
            val revision = if (existing == null) 1L else existing.revision + 1L
            val writerRequest = if (existing != null) {
                request.copy(createdBy = existing.createdBy.ifBlank { request.createdBy })
            } else {
                request
            }
            tx.set(ref, sharedChildMap(uid, writerRequest, revision = revision))
        }.await()
    }

    private suspend fun deletePersonalDocuments(uid: String, idsByType: Map<String, List<String>>) {
        for ((type, ids) in idsByType) {
            if (type !in SyncEntityTypes.ALL || ids.isEmpty()) continue
            for (chunk in ids.distinct().chunked(400)) {
                val batch = firestore.batch()
                for (id in chunk) {
                    batch.delete(
                        firestore.collection("users").document(uid).collection(type).document(id),
                    )
                }
                batch.commit().await()
            }
        }
    }

    override suspend fun stopSharing(uid: String, vehicleId: String) {
        sharedCall {
            val rootRef = sharedRoot(vehicleId)
            firestore.runTransaction { tx ->
                val snap = tx.get(rootRef)
                if (!snap.exists()) {
                    throw CloudPermanentException("This shared vehicle no longer exists.")
                }
                if (snap.getString("ownerUid") != uid) {
                    throw CloudPermanentException("Only the owner can stop sharing.")
                }
                val alreadyStopped = snap.getBoolean("sharingActive") == false
                if (!alreadyStopped) {
                    val revision = (snap.getLong("revision") ?: 1L) + 1L
                    tx.update(
                        rootRef,
                        mapOf(
                            "sharingActive" to false,
                            "lastModifiedBy" to uid,
                            "updatedAt" to System.currentTimeMillis(),
                            "revision" to revision,
                            "serverUpdatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                tx.set(
                    rootRef.collection("auditLog").document(),
                    auditMap(
                        uid = uid,
                        vehicleId = vehicleId,
                        action = SharedAuditActions.STOP_SHARING,
                        targetId = vehicleId,
                        detail = "",
                    ),
                )
            }.await()
            // Best-effort cleanup; security no longer depends on these docs
            // because access rules require root.sharingActive == true.
            runCatching {
                val members = rootRef.collection("members").get(Source.SERVER).await()
                val invites = rootRef.collection("invitations").get(Source.SERVER).await()
                val docs = members.documents + invites.documents
                for (chunk in docs.chunked(400)) {
                    val batch = firestore.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
        }
    }

    override suspend fun createInvitation(
        uid: String,
        vehicleId: String,
        token: String,
        role: String,
        invitedEmail: String,
        expiresAtMillis: Long,
        nowMillis: Long,
    ) {
        sharedCall {
            val rootRef = sharedRoot(vehicleId)
            val inviteRef = rootRef.collection("invitations").document(token)
            firestore.runTransaction { tx ->
                val rootSnap = tx.get(rootRef)
                if (!rootSnap.exists()) throw CloudPermanentException("Shared vehicle not found.")
                if (rootSnap.getString("ownerUid") != uid) {
                    throw CloudPermanentException("Only the owner can invite members.")
                }
                if (rootSnap.getBoolean("sharingActive") != true) {
                    throw CloudPermanentException("Turn on sharing before inviting members.")
                }
                if (!tx.get(inviteRef).exists()) {
                    // The token is a capability; writing the same token again is
                    // forbidden so a consumed/revoked link can never be revived.
                    tx.set(
                        inviteRef,
                        mapOf(
                            "token" to token,
                            "vehicleId" to vehicleId,
                            "role" to role,
                            "invitedEmail" to invitedEmail.trim().lowercase(),
                            "createdBy" to uid,
                            "createdAt" to nowMillis,
                            "expiresAt" to expiresAtMillis,
                            "status" to "pending",
                            "acceptedBy" to "",
                            "acceptedAt" to 0L,
                        ),
                    )
                }
                tx.set(
                    rootRef.collection("auditLog").document(),
                    auditMap(
                        uid = uid,
                        vehicleId = vehicleId,
                        action = SharedAuditActions.INVITE_CREATED,
                        targetId = token.take(12),
                        detail = role,
                    ),
                )
            }.await()
        }
    }

    override suspend fun revokeInvitation(uid: String, vehicleId: String, token: String) {
        sharedCall {
            val rootRef = sharedRoot(vehicleId)
            val inviteRef = rootRef.collection("invitations").document(token)
            firestore.runTransaction { tx ->
                val rootSnap = tx.get(rootRef)
                if (!rootSnap.exists() || rootSnap.getString("ownerUid") != uid) {
                    throw CloudPermanentException("Only the owner can revoke invitations.")
                }
                val inviteSnap = tx.get(inviteRef)
                if (!inviteSnap.exists()) return@runTransaction
                if (inviteSnap.getString("status") != "pending") {
                    throw CloudPermanentException("This invitation is no longer pending.")
                }
                tx.update(
                    inviteRef,
                    mapOf(
                        "status" to "revoked",
                        "acceptedBy" to "",
                        "acceptedAt" to 0L,
                    ),
                )
                tx.set(
                    rootRef.collection("auditLog").document(),
                    auditMap(
                        uid = uid,
                        vehicleId = vehicleId,
                        action = SharedAuditActions.INVITE_REVOKED,
                        targetId = token.take(12),
                        detail = "",
                    ),
                )
            }.await()
        }
    }

    override suspend fun acceptInvitation(
        uid: String,
        vehicleId: String,
        token: String,
        displayName: String,
        email: String,
        nowMillis: Long,
    ): RemoteMembership = sharedCall {
        val rootRef = sharedRoot(vehicleId)
        val inviteRef = rootRef.collection("invitations").document(token)
        val memberRef = rootRef.collection("members").document(uid)
        firestore.runTransaction { tx ->
            val rootSnap = tx.get(rootRef)
            if (!rootSnap.exists() || rootSnap.getBoolean("deleted") == true) {
                throw CloudPermanentException("This shared vehicle is no longer available.")
            }
            if (rootSnap.getBoolean("sharingActive") != true) {
                throw CloudPermanentException("Sharing has been stopped for this vehicle.")
            }
            val inviteSnap = tx.get(inviteRef)
            if (!inviteSnap.exists()) {
                throw CloudPermanentException("This invitation code is not valid.")
            }
            val status = inviteSnap.getString("status")
            if (status != "pending") {
                throw CloudPermanentException(
                    if (status == "accepted") {
                        "This invitation has already been used."
                    } else {
                        "This invitation was revoked."
                    },
                )
            }
            val expiresAt = inviteSnap.getLong("expiresAt") ?: 0L
            if (expiresAt <= nowMillis) {
                throw CloudPermanentException("This invitation has expired. Ask the owner for a new one.")
            }
            val invitedEmail = inviteSnap.getString("invitedEmail").orEmpty()
            if (invitedEmail.isNotBlank() && !invitedEmail.equals(email.trim(), ignoreCase = true)) {
                throw CloudPermanentException("This invitation was sent to a different email address.")
            }
            val memberSnap = tx.get(memberRef)
            if (memberSnap.exists()) {
                throw CloudPermanentException("You are already a member of this shared vehicle.")
            }
            val role = inviteSnap.getString("role").orEmpty()
            if (role != "editor" && role != "viewer") {
                throw CloudPermanentException("This invitation has an invalid role.")
            }
            val createdBy = inviteSnap.getString("createdBy").orEmpty()
            val safeName = displayName.trim().ifBlank { "Member" }.take(80)
            tx.update(
                inviteRef,
                mapOf(
                    "status" to "accepted",
                    "acceptedBy" to uid,
                    "acceptedAt" to nowMillis,
                ),
            )
            tx.set(
                memberRef,
                mapOf(
                    "uid" to uid,
                    "vehicleId" to vehicleId,
                    "role" to role,
                    "displayName" to safeName,
                    "active" to true,
                    "joinedAt" to nowMillis,
                    "updatedAt" to nowMillis,
                    "invitedBy" to createdBy,
                    "invitationId" to token,
                ),
            )
            tx.set(
                rootRef.collection("auditLog").document(),
                auditMap(
                    uid = uid,
                    vehicleId = vehicleId,
                    action = SharedAuditActions.INVITE_ACCEPTED,
                    targetId = token.take(12),
                    detail = role,
                ),
            )
            RemoteMembership(
                vehicleId = vehicleId,
                uid = uid,
                role = role,
                displayName = safeName,
                active = true,
                joinedAt = nowMillis,
                updatedAt = nowMillis,
                invitedBy = createdBy,
                invitationId = token,
            )
        }.await()
    }

    override suspend fun removeMember(uid: String, vehicleId: String, memberUid: String) {
        sharedCall {
            val rootRef = sharedRoot(vehicleId)
            val memberRef = rootRef.collection("members").document(memberUid)
            firestore.runTransaction { tx ->
                val rootSnap = tx.get(rootRef)
                if (!rootSnap.exists() || rootSnap.getString("ownerUid") != uid) {
                    throw CloudPermanentException("Only the owner can remove members.")
                }
                if (memberUid == uid) {
                    throw CloudPermanentException("Use Stop sharing to leave your own vehicle.")
                }
                val memberSnap = tx.get(memberRef)
                if (memberSnap.exists()) {
                    if (memberSnap.getString("role") == "owner") {
                        throw CloudPermanentException("Transfer ownership before removing this member.")
                    }
                    tx.delete(memberRef)
                }
                tx.set(
                    rootRef.collection("auditLog").document(),
                    auditMap(
                        uid = uid,
                        vehicleId = vehicleId,
                        action = SharedAuditActions.MEMBER_REMOVED,
                        targetId = memberUid.take(128),
                        detail = memberSnap.getString("role").orEmpty(),
                    ),
                )
            }.await()
        }
    }

    override suspend fun updateMemberRole(
        uid: String,
        vehicleId: String,
        memberUid: String,
        role: String,
    ) {
        if (role != "editor" && role != "viewer") {
            throw CloudPermanentException("Only editor or viewer roles can be assigned.")
        }
        sharedCall {
            val rootRef = sharedRoot(vehicleId)
            val memberRef = rootRef.collection("members").document(memberUid)
            firestore.runTransaction { tx ->
                val rootSnap = tx.get(rootRef)
                if (!rootSnap.exists() || rootSnap.getString("ownerUid") != uid) {
                    throw CloudPermanentException("Only the owner can change member roles.")
                }
                if (memberUid == uid) {
                    throw CloudPermanentException("The owner's role cannot be changed.")
                }
                val memberSnap = tx.get(memberRef)
                if (!memberSnap.exists() || memberSnap.getBoolean("active") != true) {
                    throw CloudPermanentException("This member is no longer active.")
                }
                if (memberSnap.getString("role") == "owner") {
                    throw CloudPermanentException("Use Transfer ownership to change the owner.")
                }
                tx.update(
                    memberRef,
                    mapOf(
                        "role" to role,
                        "updatedAt" to System.currentTimeMillis(),
                    ),
                )
                tx.set(
                    rootRef.collection("auditLog").document(),
                    auditMap(
                        uid = uid,
                        vehicleId = vehicleId,
                        action = SharedAuditActions.ROLE_CHANGED,
                        targetId = memberUid.take(128),
                        detail = role,
                    ),
                )
            }.await()
        }
    }

    override suspend fun transferOwnership(uid: String, vehicleId: String, newOwnerUid: String) {
        if (newOwnerUid == uid) return
        sharedCall {
            val rootRef = sharedRoot(vehicleId)
            val oldMemberRef = rootRef.collection("members").document(uid)
            val newMemberRef = rootRef.collection("members").document(newOwnerUid)
            firestore.runTransaction { tx ->
                val rootSnap = tx.get(rootRef)
                if (!rootSnap.exists() || rootSnap.getString("ownerUid") != uid) {
                    throw CloudPermanentException("Only the owner can transfer ownership.")
                }
                if (rootSnap.getBoolean("sharingActive") != true) {
                    throw CloudPermanentException("Sharing is not active for this vehicle.")
                }
                val oldMember = tx.get(oldMemberRef)
                val newMember = tx.get(newMemberRef)
                if (!oldMember.exists() || oldMember.getString("role") != "owner") {
                    throw CloudPermanentException("Owner membership record is missing.")
                }
                if (!newMember.exists() || newMember.getBoolean("active") != true) {
                    throw CloudPermanentException("Choose an active member to become the new owner.")
                }
                if (newMember.getString("role") == "owner") {
                    throw CloudPermanentException("This member is already the owner.")
                }
                val now = System.currentTimeMillis()
                val revision = (rootSnap.getLong("revision") ?: 1L) + 1L
                tx.update(
                    rootRef,
                    mapOf(
                        "ownerUid" to newOwnerUid,
                        "lastModifiedBy" to uid,
                        "updatedAt" to now,
                        "revision" to revision,
                        "serverUpdatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                tx.update(
                    oldMemberRef,
                    mapOf("role" to "editor", "updatedAt" to now),
                )
                tx.update(
                    newMemberRef,
                    mapOf("role" to "owner", "updatedAt" to now),
                )
                tx.set(
                    rootRef.collection("auditLog").document(),
                    auditMap(
                        uid = uid,
                        vehicleId = vehicleId,
                        action = SharedAuditActions.OWNERSHIP_TRANSFERRED,
                        targetId = newOwnerUid.take(128),
                        detail = "",
                    ),
                )
            }.await()
        }
    }

    override suspend fun writeAuditLog(
        uid: String,
        vehicleId: String,
        action: String,
        targetId: String,
        detail: String,
    ) {
        sharedCall {
            sharedRoot(vehicleId).collection("auditLog").document().set(
                auditMap(uid, vehicleId, action, targetId, detail),
            ).await()
        }
    }

    private fun sharedRoot(vehicleId: String) =
        firestore.collection("sharedVehicles").document(vehicleId)

    private fun sharedRootMap(
        uid: String,
        request: RemoteWriteRequest,
        revision: Long,
        existingSnap: DocumentSnapshot?,
        sharingActive: Boolean,
    ): Map<String, Any?> {
        val payload = SyncEntityMapper.jsonToMap(JSONObject(request.payloadJson))
        val ownerUid = existingSnap?.getString("ownerUid")?.takeIf { it.isNotBlank() } ?: uid
        return mapOf(
            "ownerUid" to ownerUid,
            "entityType" to SyncEntityTypes.VEHICLE,
            "payload" to payload,
            "createdAt" to (existingSnap?.getLong("createdAt") ?: request.createdAtMillis),
            "updatedAt" to request.updatedAtMillis,
            "createdBy" to (existingSnap?.getString("createdBy") ?: uid),
            "lastModifiedBy" to uid,
            "deleted" to false,
            "deletedAt" to null,
            "revision" to revision,
            "schemaVersion" to request.schemaVersion,
            "contentHash" to request.contentHash,
            "deviceId" to request.deviceId,
            "serverUpdatedAt" to FieldValue.serverTimestamp(),
            "sharingActive" to sharingActive,
        )
    }

    private fun sharedChildMap(
        writerUid: String,
        request: RemoteWriteRequest,
        revision: Long,
    ): Map<String, Any?> {
        val payload = if (request.deleted) {
            emptyMap<String, Any?>()
        } else {
            SyncEntityMapper.jsonToMap(JSONObject(request.payloadJson))
        }
        return mapOf(
            "ownerUid" to request.createdBy,
            "entityType" to request.entityType,
            "payload" to payload,
            "createdAt" to request.createdAtMillis,
            "updatedAt" to request.updatedAtMillis,
            "createdBy" to request.createdBy,
            "lastModifiedBy" to writerUid,
            "deleted" to request.deleted,
            "deletedAt" to if (request.deleted) request.updatedAtMillis else null,
            "revision" to revision,
            "schemaVersion" to request.schemaVersion,
            "contentHash" to request.contentHash,
            "deviceId" to request.deviceId,
            "serverUpdatedAt" to FieldValue.serverTimestamp(),
        )
    }

    private fun auditMap(
        uid: String,
        vehicleId: String,
        action: String,
        targetId: String,
        detail: String,
    ): Map<String, Any?> = mapOf(
        "actorUid" to uid,
        "vehicleId" to vehicleId,
        "action" to action,
        "targetId" to targetId.take(128),
        "detail" to detail.take(200),
        "createdAt" to System.currentTimeMillis(),
        "serverUpdatedAt" to FieldValue.serverTimestamp(),
    )

    private fun DocumentSnapshot.toRemoteMembership(
        fallbackVehicleId: String? = null,
    ): RemoteMembership? {
        val vehicleId = fallbackVehicleId
            ?: reference.parent?.parent?.id
            ?: return null
        val uid = getString("uid") ?: return null
        val role = getString("role") ?: return null
        return RemoteMembership(
            vehicleId = vehicleId,
            uid = uid,
            role = role,
            displayName = getString("displayName").orEmpty(),
            active = getBoolean("active") ?: true,
            joinedAt = getLong("joinedAt") ?: 0L,
            updatedAt = getLong("updatedAt") ?: 0L,
            invitedBy = getString("invitedBy").orEmpty(),
            invitationId = getString("invitationId").orEmpty(),
        )
    }

    private fun DocumentSnapshot.toRemoteInvitation(vehicleId: String): RemoteInvitation =
        RemoteInvitation(
            token = id,
            vehicleId = getString("vehicleId")?.takeIf { it.isNotBlank() } ?: vehicleId,
            role = getString("role").orEmpty(),
            invitedEmail = getString("invitedEmail").orEmpty(),
            createdBy = getString("createdBy").orEmpty(),
            createdAt = getLong("createdAt") ?: 0L,
            expiresAt = getLong("expiresAt") ?: 0L,
            status = getString("status").orEmpty(),
            acceptedBy = getString("acceptedBy").orEmpty(),
            acceptedAt = getLong("acceptedAt") ?: 0L,
        )

    private suspend fun <T> sharedCall(block: suspend () -> T): T = try {
        cloudCall(block)
    } catch (e: CloudAccessRevokedException) {
        throw e
    } catch (e: CloudPermanentException) {
        val cause = e.cause
        if (cause is FirebaseFirestoreException &&
            (cause.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                cause.code == FirebaseFirestoreException.Code.UNAUTHENTICATED)
        ) {
            throw CloudAccessRevokedException(
                "You no longer have permission to access this shared vehicle. Local changes were kept for review or export.",
                cause,
            )
        }
        throw e
    }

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

    private fun RemoteWriteRequest.toRemoteDocument(
        uid: String,
        revision: Long,
        sharedVehicleId: String? = null,
        sharingActive: Boolean = true,
    ): RemoteSyncDocument =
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
            sharedVehicleId = sharedVehicleId,
            sharingActive = sharingActive,
        )

    private fun DocumentSnapshot.toRemote(
        collectionEntityType: String,
        sharedVehicleId: String? = null,
    ): RemoteSyncDocument {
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
            sharedVehicleId = sharedVehicleId,
            sharingActive = getBoolean("sharingActive") ?: true,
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
