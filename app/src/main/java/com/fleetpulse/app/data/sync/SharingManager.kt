package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.SharedInvitationEntity
import com.fleetpulse.app.data.db.SharedInvitationStatus
import com.fleetpulse.app.data.db.SharedMemberEntity
import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SharedRoles
import com.fleetpulse.app.data.db.SharedVehicleEntity
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.SyncStates
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

/** Result of creating an invitation link/code. The token is capability data. */
data class ShareInvite(
    val vehicleId: String,
    val token: String,
    val role: String,
    val expiresAt: Long,
    val link: String,
    val code: String,
)

/**
 * Implements Release 3 sharing operations on top of the narrow cloud gateway
 * and the local Room sync/sharing stores. Firestore rules remain the source of
 * truth for authorization; this class only performs the client transaction
 * steps and keeps local metadata consistent after the server accepts them.
 */
class SharingManager(
    private val gateway: CloudSyncGateway?,
    private val syncStore: SyncLocalStore,
    private val sharingStore: SharingStore,
    private val deviceId: String,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val randomToken: () -> String = { generateToken() },
) {
    val isSupported: Boolean get() = gateway != null

    fun observeSharedVehicles(): Flow<List<SharedVehicleEntity>> = sharingStore.observeSharedVehicles()
    fun observeMembers(): Flow<List<SharedMemberEntity>> = sharingStore.observeMembers()
    fun observeInvitations(): Flow<List<SharedInvitationEntity>> = sharingStore.observeInvitations()

    suspend fun sharedVehicleForLocalId(vehicleLocalId: String, uid: String): SharedVehicleEntity? {
        val record = syncStore.recordForEntity(SyncEntityTypes.VEHICLE, vehicleLocalId) ?: return null
        if (record.ownerUid != null && record.ownerUid != uid) return null
        val sharedId = record.sharedVehicleId ?: return null
        return sharingStore.sharedVehicle(sharedId, uid)
    }

    suspend fun sharedVehicle(vehicleSyncId: String, uid: String): SharedVehicleEntity? =
        sharingStore.sharedVehicle(vehicleSyncId, uid)

    suspend fun pendingSharedCount(uid: String, vehicleSyncId: String): Int =
        syncStore.allRecords().count {
            it.ownerUid == uid && it.sharedVehicleId == vehicleSyncId &&
                (it.syncState == SyncStates.PENDING || it.syncState == SyncStates.FAILED)
        }

    suspend fun failedSharedCount(uid: String, vehicleSyncId: String): Int =
        syncStore.allRecords().count {
            it.ownerUid == uid && it.sharedVehicleId == vehicleSyncId &&
                it.syncState == SyncStates.FAILED
        }

    suspend fun lastSharedError(uid: String, vehicleSyncId: String): String? =
        syncStore.allRecords()
            .filter {
                it.ownerUid == uid && it.sharedVehicleId == vehicleSyncId &&
                    it.syncState == SyncStates.FAILED
            }
            .mapNotNull { it.lastError }
            .lastOrNull()

    /**
     * Turns an existing local vehicle into the canonical shared vehicle with
     * the same stable sync ID, copies all in-scope history once, then switches
     * local metadata to the shared route. Personal tariffs/settings and other
     * vehicles are untouched. Failure leaves the local data private and safe.
     */
    suspend fun shareExistingVehicle(
        uid: String,
        vehicleLocalId: String,
        ownerDisplayName: String,
    ): Result<SharedVehicleEntity> = runCatching {
        val gw = gateway ?: error("Cloud sync isn't configured, so sharing isn't available.")
        val all = syncStore.allRecords()
        val vehicleRecord = all.firstOrNull {
            it.entityType == SyncEntityTypes.VEHICLE && it.localId == vehicleLocalId
        } ?: error("Vehicle not found on this device.")
        if (vehicleRecord.deleted) error("This vehicle has been deleted.")
        if (vehicleRecord.ownerUid != uid) {
            error("Finish setting up cloud sync for this account before sharing this vehicle.")
        }
        if (vehicleRecord.sharedVehicleId != null) {
            sharingStore.sharedVehicle(vehicleRecord.sharedVehicleId, uid)?.let { existing ->
                if (existing.status == SharedMembershipStatus.ACTIVE) {
                    error("This vehicle is already shared.")
                }
            }
        }
        val vehicleId = vehicleRecord.syncId
        val vehiclePayload = vehicleRecord.payloadJson
            ?: error("The vehicle record isn't available locally.")
        val canonicalVehicle = SyncEntityMapper.canonicalJsonFromJson(vehiclePayload)
        val timestamp = now()

        val childRecords = all.filter { record ->
            record.ownerUid == uid &&
                record.sharedVehicleId == null &&
                !record.deleted &&
                record.payloadJson != null &&
                record.entityType in SharedEntityTypes.COLLECTIONS &&
                belongsToVehicle(record, vehicleId)
        }
        val children = childRecords.map { record ->
            val canonical = SyncEntityMapper.canonicalJsonFromJson(record.payloadJson!!)
            RemoteWriteRequest(
                syncId = record.syncId,
                entityType = record.entityType,
                payloadJson = canonical,
                contentHash = SyncEntityMapper.contentHash(false, canonical),
                deleted = false,
                createdAtMillis = record.createdAt.takeIf { it > 0L } ?: timestamp,
                updatedAtMillis = record.updatedAt.takeIf { it > 0L } ?: timestamp,
                createdBy = record.createdBy?.takeIf { it.isNotBlank() } ?: uid,
                lastModifiedBy = uid,
                deviceId = deviceId,
                expectedRemoteRevision = 0L,
                schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
            )
        }
        val personalIds = linkedMapOf<String, MutableList<String>>()
        personalIds.getOrPut(SyncEntityTypes.VEHICLE) { mutableListOf() } += vehicleId
        for (record in childRecords) {
            personalIds.getOrPut(record.entityType) { mutableListOf() } += record.syncId
        }
        val request = ShareVehicleRequest(
            vehicleId = vehicleId,
            vehiclePayloadJson = canonicalVehicle,
            displayName = ownerDisplayName,
            now = timestamp,
            children = children,
            personalChildIdsByType = personalIds,
            deviceId = deviceId,
        )
        try {
            gw.shareVehicle(uid, request)
        } catch (e: Exception) {
            throw IllegalStateException(userMessage(e, "share this vehicle"), e)
        }

        // Shared cloud copies are durable. Read the canonical root/children to
        // stamp local metadata, then flip local rows to the shared route.
        val rootDoc = runCatching { gw.fetchSharedVehicle(uid, vehicleId) }.getOrNull()
        val rootCanonical = rootDoc?.payloadJson?.let {
            runCatching { SyncEntityMapper.canonicalJsonFromJson(it) }.getOrNull()
        } ?: canonicalVehicle
        val rootRevision = rootDoc?.revision ?: 1L
        val rootHash = rootDoc?.contentHash?.takeIf { it.isNotBlank() }
            ?: SyncEntityMapper.contentHash(false, rootCanonical)
        syncStore.saveMetadata(
            vehicleRecord.copy(
                ownerUid = uid,
                sharedVehicleId = vehicleId,
                syncState = SyncStates.SYNCED,
                deleted = false,
                deletedAt = null,
                remoteRevision = rootRevision,
                basePayloadJson = rootCanonical,
                payloadHash = rootHash,
                createdAt = rootDoc?.createdAtMillis?.takeIf { it > 0L } ?: vehicleRecord.createdAt,
                updatedAt = rootDoc?.updatedAtMillis?.takeIf { it > 0L } ?: vehicleRecord.updatedAt,
                createdBy = rootDoc?.createdBy?.takeIf { it.isNotBlank() } ?: (vehicleRecord.createdBy ?: uid),
                lastModifiedBy = rootDoc?.lastModifiedBy?.takeIf { it.isNotBlank() } ?: uid,
                lastError = null,
            ).toSyncRecord(),
        )
        val remoteChildren = linkedMapOf<String, Map<String, RemoteSyncDocument>>()
        for (type in SharedEntityTypes.COLLECTIONS) {
            val docs = runCatching { gw.fetchSharedAll(uid, vehicleId, type) }.getOrNull().orEmpty()
            remoteChildren[type] = docs.associateBy { it.id }
        }
        for (record in childRecords) {
            val doc = remoteChildren[record.entityType]?.get(record.syncId)
            val canonical = SyncEntityMapper.canonicalJsonFromJson(record.payloadJson!!)
            syncStore.saveMetadata(
                record.copy(
                    ownerUid = uid,
                    sharedVehicleId = vehicleId,
                    syncState = SyncStates.SYNCED,
                    deleted = false,
                    deletedAt = null,
                    remoteRevision = doc?.revision ?: 1L,
                    basePayloadJson = canonical,
                    payloadHash = doc?.contentHash?.takeIf { it.isNotBlank() }
                        ?: SyncEntityMapper.contentHash(false, canonical),
                    createdBy = doc?.createdBy?.takeIf { it.isNotBlank() } ?: (record.createdBy ?: uid),
                    lastModifiedBy = doc?.lastModifiedBy?.takeIf { it.isNotBlank() } ?: uid,
                    lastError = null,
                ).toSyncRecord(),
            )
        }
        val entity = SharedVehicleEntity(
            vehicleSyncId = vehicleId,
            memberUid = uid,
            ownerUid = uid,
            ownerDisplayName = ownerDisplayName.trim().take(80),
            role = SharedRoles.OWNER,
            status = SharedMembershipStatus.ACTIVE,
            sharingActive = true,
            joinedAt = timestamp,
            updatedAt = timestamp,
            lastError = null,
        )
        sharingStore.saveSharedVehicle(entity)
        sharingStore.replaceMembers(
            vehicleId,
            listOf(
                SharedMemberEntity(
                    vehicleSyncId = vehicleId,
                    uid = uid,
                    role = SharedRoles.OWNER,
                    displayName = entity.ownerDisplayName.ifBlank { "Owner" },
                    active = true,
                    joinedAt = timestamp,
                    updatedAt = timestamp,
                    invitedBy = "",
                ),
            ),
        )
        sharingStore.replaceInvitations(vehicleId, emptyList())
        sharingStore.clearCursors(vehicleId)
        entity
    }

    private fun belongsToVehicle(record: LocalSyncRecord, vehicleId: String): Boolean {
        val payload = record.payloadJson ?: return false
        val ownerVehicle = runCatching {
            SyncEntityMapper.payloadObject(payload).optString("vehicleSyncId")
        }.getOrDefault("")
        return ownerVehicle == vehicleId
    }

    suspend fun createInvitation(
        uid: String,
        vehicleSyncId: String,
        role: String,
        invitedEmail: String = "",
    ): Result<ShareInvite> = runCatching {
        validateEmail(invitedEmail)
        if (role != SharedRoles.EDITOR && role != SharedRoles.VIEWER) {
            error("Choose editor or viewer access for the invitation.")
        }
        val gw = gateway ?: error("Cloud sync isn't configured, so sharing isn't available.")
        val token = randomToken()
        if (token.length < 24) error("Could not generate a secure invitation token.")
        val createdAt = now()
        val expiresAt = createdAt + INVITATION_TTL_MS
        val email = invitedEmail.trim().lowercase()
        try {
            gw.createInvitation(
                uid = uid,
                vehicleId = vehicleSyncId,
                token = token,
                role = role,
                invitedEmail = email,
                expiresAtMillis = expiresAt,
                nowMillis = createdAt,
            )
        } catch (e: Exception) {
            throw IllegalStateException(userMessage(e, "create an invitation"), e)
        }
        val local = SharedInvitationEntity(
            token = token,
            vehicleSyncId = vehicleSyncId,
            role = role,
            invitedEmail = email,
            createdBy = uid,
            createdAt = createdAt,
            expiresAt = expiresAt,
            status = SharedInvitationStatus.PENDING,
            acceptedBy = "",
            acceptedAt = 0L,
        )
        sharingStore.saveInvitation(local)
        ShareInvite(
            vehicleId = vehicleSyncId,
            token = token,
            role = role,
            expiresAt = expiresAt,
            link = InvitationCodec.link(vehicleSyncId, token),
            code = InvitationCodec.code(vehicleSyncId, token),
        )
    }

    suspend fun revokeInvitation(
        uid: String,
        vehicleSyncId: String,
        token: String,
    ): Result<Unit> = runCatching {
        val gw = gateway ?: error("Cloud sync isn't configured, so sharing isn't available.")
        try {
            gw.revokeInvitation(uid, vehicleSyncId, token)
        } catch (e: Exception) {
            throw IllegalStateException(userMessage(e, "revoke this invitation"), e)
        }
        val local = sharingStore.invitations(vehicleSyncId).firstOrNull { it.token == token }
        if (local != null) {
            sharingStore.saveInvitation(
                local.copy(
                    status = SharedInvitationStatus.REVOKED,
                    acceptedBy = "",
                    acceptedAt = 0L,
                ),
            )
        }
    }

    suspend fun previewInvitation(
        uid: String,
        vehicleId: String,
        token: String,
    ): Result<RemoteInvitation?> = runCatching {
        val gw = gateway ?: error("Cloud sync isn't configured, so sharing isn't available.")
        try {
            gw.fetchInvitation(uid, vehicleId, token)
        } catch (e: Exception) {
            throw IllegalStateException(userMessage(e, "check this invitation"), e)
        }
    }

    suspend fun acceptInvitation(
        uid: String,
        vehicleId: String,
        token: String,
        displayName: String,
        email: String,
    ): Result<RemoteMembership> = runCatching {
        if (token.length < 16) error("Enter a valid invitation code or link.")
        val gw = gateway ?: error("Cloud sync isn't configured, so sharing isn't available.")
        val timestamp = now()
        val member = try {
            gw.acceptInvitation(
                uid = uid,
                vehicleId = vehicleId,
                token = token,
                displayName = displayName,
                email = email,
                nowMillis = timestamp,
            )
        } catch (e: Exception) {
            throw IllegalStateException(
                userMessage(e, "accept this invitation"),
                e,
            )
        }
        val info = runCatching { gw.fetchSharedVehicleInfo(uid, vehicleId) }.getOrNull()
        val existing = sharingStore.sharedVehicle(vehicleId, uid)
        val entity = SharedVehicleEntity(
            vehicleSyncId = vehicleId,
            memberUid = uid,
            ownerUid = info?.ownerUid ?: existing?.ownerUid.orEmpty(),
            ownerDisplayName = existing?.ownerDisplayName.orEmpty(),
            role = member.role,
            status = SharedMembershipStatus.ACTIVE,
            sharingActive = info?.sharingActive ?: true,
            joinedAt = member.joinedAt,
            updatedAt = timestamp,
            lastError = null,
        )
        sharingStore.saveSharedVehicle(entity)
        val tokens = sharingStore.invitations(vehicleId).toMutableList()
        tokens.removeAll { it.token == token }
        tokens += SharedInvitationEntity(
            token = token,
            vehicleSyncId = vehicleId,
            role = member.role,
            invitedEmail = "",
            createdBy = member.invitedBy,
            createdAt = member.joinedAt,
            expiresAt = 0L,
            status = SharedInvitationStatus.ACCEPTED,
            acceptedBy = uid,
            acceptedAt = timestamp,
        )
        sharingStore.replaceInvitations(vehicleId, tokens)
        member
    }

    suspend fun removeMember(
        uid: String,
        vehicleSyncId: String,
        memberUid: String,
    ): Result<Unit> = runCatching {
        val gw = gateway ?: error("Cloud sync isn't configured, so sharing isn't available.")
        try {
            gw.removeMember(uid, vehicleSyncId, memberUid)
        } catch (e: Exception) {
            throw IllegalStateException(userMessage(e, "remove this member"), e)
        }
        sharingStore.replaceMembers(
            vehicleSyncId,
            sharingStore.members(vehicleSyncId).filterNot { it.uid == memberUid },
        )
    }

    suspend fun updateMemberRole(
        uid: String,
        vehicleSyncId: String,
        memberUid: String,
        role: String,
    ): Result<Unit> = runCatching {
        if (role != SharedRoles.EDITOR && role != SharedRoles.VIEWER) {
            error("Choose editor or viewer access.")
        }
        val gw = gateway ?: error("Cloud sync isn't configured, so sharing isn't available.")
        try {
            gw.updateMemberRole(uid, vehicleSyncId, memberUid, role)
        } catch (e: Exception) {
            throw IllegalStateException(userMessage(e, "change this member's role"), e)
        }
        val members = sharingStore.members(vehicleSyncId).map {
            if (it.uid == memberUid) it.copy(role = role, updatedAt = now()) else it
        }
        sharingStore.replaceMembers(vehicleSyncId, members)
    }

    suspend fun transferOwnership(
        uid: String,
        vehicleSyncId: String,
        newOwnerUid: String,
    ): Result<Unit> = runCatching {
        if (newOwnerUid == uid) error("This member is already the owner.")
        val gw = gateway ?: error("Cloud sync isn't configured, so sharing isn't available.")
        val existing = sharingStore.sharedVehicle(vehicleSyncId, uid)
        val members = sharingStore.members(vehicleSyncId)
        val newOwner = members.firstOrNull { it.uid == newOwnerUid && it.active }
            ?: error("Choose an active member to become the new owner.")
        try {
            gw.transferOwnership(uid, vehicleSyncId, newOwnerUid)
        } catch (e: Exception) {
            throw IllegalStateException(userMessage(e, "transfer ownership"), e)
        }
        val timestamp = now()
        if (existing != null) {
            sharingStore.saveSharedVehicle(
                existing.copy(
                    ownerUid = newOwnerUid,
                    ownerDisplayName = newOwner.displayName,
                    role = SharedRoles.EDITOR,
                    sharingActive = true,
                    updatedAt = timestamp,
                    lastError = null,
                ),
            )
        }
        sharingStore.replaceMembers(
            vehicleSyncId,
            members.map {
                when (it.uid) {
                    uid -> it.copy(role = SharedRoles.EDITOR, updatedAt = timestamp)
                    newOwnerUid -> it.copy(role = SharedRoles.OWNER, updatedAt = timestamp)
                    else -> it
                }
            },
        )
    }

    /**
     * Owner stops sharing. Server-side revocation happens first (members lose
     * access immediately); then the owner's local records return to the normal
     * personal sync route so nothing is lost or duplicated.
     */
    suspend fun stopSharing(uid: String, vehicleSyncId: String): Result<Unit> = runCatching {
        val gw = gateway ?: error("Cloud sync isn't configured, so sharing isn't available.")
        try {
            gw.stopSharing(uid, vehicleSyncId)
        } catch (e: Exception) {
            throw IllegalStateException(userMessage(e, "stop sharing"), e)
        }
        val timestamp = now()
        val records = syncStore.allRecords().filter {
            it.sharedVehicleId == vehicleSyncId &&
                (it.ownerUid == uid || it.ownerUid == null || it.syncState == SyncStates.SYNCED)
        }
        for (record in records) {
            val personal = record.copy(
                ownerUid = uid,
                sharedVehicleId = null,
                syncState = SyncStates.PENDING,
                remoteRevision = 0L,
                basePayloadJson = null,
                payloadHash = null,
                lastError = null,
            ).toSyncRecord()
            syncStore.saveMetadata(personal)
        }
        val existing = sharingStore.sharedVehicle(vehicleSyncId, uid)
        sharingStore.saveSharedVehicle(
            (existing ?: SharedVehicleEntity(
                vehicleSyncId = vehicleSyncId,
                memberUid = uid,
                ownerUid = uid,
                role = SharedRoles.OWNER,
            )).copy(
                status = SharedMembershipStatus.STOPPED,
                sharingActive = false,
                updatedAt = timestamp,
                lastError = null,
            ),
        )
        sharingStore.replaceMembers(vehicleSyncId, emptyList())
        sharingStore.replaceInvitations(vehicleSyncId, emptyList())
        sharingStore.clearCursors(vehicleSyncId)
    }

    /** Refreshes cached members/invitations for the Manage Members sheet. */
    suspend fun refresh(
        uid: String,
        vehicleSyncId: String,
    ): Result<Unit> = runCatching {
        val gw = gateway ?: error("Cloud sync isn't configured, so sharing isn't available.")
        val existing = sharingStore.sharedVehicle(vehicleSyncId, uid)
        try {
            val members = gw.fetchMembers(uid, vehicleSyncId)
            sharingStore.replaceMembers(
                vehicleSyncId,
                members.filter { it.active }.map {
                    SharedMemberEntity(
                        vehicleSyncId = vehicleSyncId,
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
            val ownerName = (members.firstOrNull { it.uid == existing?.ownerUid }
                ?: members.firstOrNull { it.role == SharedRoles.OWNER })
                ?.displayName
                ?.trim()
                .orEmpty()
            if (existing != null && ownerName.isNotBlank() && ownerName != existing.ownerDisplayName) {
                sharingStore.saveSharedVehicle(existing.copy(ownerDisplayName = ownerName))
            }
            if (existing?.role == SharedRoles.OWNER) {
                val invites = gw.fetchInvitations(uid, vehicleSyncId)
                sharingStore.replaceInvitations(
                    vehicleSyncId,
                    invites.map {
                        SharedInvitationEntity(
                            token = it.token,
                            vehicleSyncId = vehicleSyncId,
                            role = it.role,
                            invitedEmail = it.invitedEmail,
                            createdBy = it.createdBy,
                            createdAt = it.createdAt,
                            expiresAt = it.expiresAt,
                            status = it.status,
                            acceptedBy = it.acceptedBy,
                            acceptedAt = it.acceptedAt,
                        )
                    },
                )
            }
        } catch (e: Exception) {
            throw IllegalStateException(userMessage(e, "refresh sharing details"), e)
        }
    }

    private fun validateEmail(value: String) {
        val email = value.trim()
        if (email.isEmpty()) return
        if (email.length > 254 || !email.matches(EMAIL_REGEX)) {
            error("Enter a valid email address, or leave it blank for a link-only invitation.")
        }
    }

    private fun userMessage(e: Throwable, action: String): String = when (e) {
        is CloudAccessRevokedException ->
            e.message?.takeIf { it.isNotBlank() }
                ?: "You no longer have access to this shared vehicle."
        is CloudTransientException ->
            "You're offline or the connection dropped. Connect to the internet to $action."
        is CloudPermanentException ->
            e.message?.takeIf { it.isNotBlank() } ?: "Cloud rejected the request."
        else -> e.message?.takeIf { it.isNotBlank() } ?: "Could not $action."
    }

    companion object {
        const val INVITATION_TTL_MS = 7L * 24L * 60L * 60L * 1000L
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        /** 256-bit URL-safe random capability token; never derived from vehicle/user IDs. */
        fun generateToken(): String {
            val bytes = ByteArray(32)
            SecureRandom().nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }
}
