package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.SharedInvitationEntity
import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SharedRoles
import com.fleetpulse.app.data.db.SharedVehicleEntity
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.SyncStates
import org.json.JSONObject

/** Shared-vehicle collections that are synchronised; tariffs/settings stay private. */
object SharedEntityTypes {
    val COLLECTIONS: List<String> = listOf(
        SyncEntityTypes.USAGE,
        SyncEntityTypes.MAINTENANCE,
        SyncEntityTypes.SCHEDULE,
        SyncEntityTypes.CALIBRATION,
        SyncEntityTypes.RESERVE,
        SyncEntityTypes.BATTERY_REPLACEMENTS,
    )
    val ALL: List<String> = listOf(SyncEntityTypes.VEHICLE) + COLLECTIONS
    val PULL_ORDER: List<String> = listOf(
        SyncEntityTypes.VEHICLE,
        SyncEntityTypes.BATTERY_REPLACEMENTS,
        SyncEntityTypes.USAGE,
        SyncEntityTypes.MAINTENANCE,
        SyncEntityTypes.CALIBRATION,
        SyncEntityTypes.RESERVE,
        SyncEntityTypes.SCHEDULE,
    )
    val PUSH_ORDER: List<String> = listOf(
        SyncEntityTypes.VEHICLE,
        SyncEntityTypes.SCHEDULE,
        SyncEntityTypes.BATTERY_REPLACEMENTS,
        SyncEntityTypes.USAGE,
        SyncEntityTypes.MAINTENANCE,
        SyncEntityTypes.CALIBRATION,
        SyncEntityTypes.RESERVE,
    )
    /** Vehicle configuration, calibration curve, replacement history and service schedule are owner-managed. */
    val OWNER_ONLY_WRITE: Set<String> = setOf(
        SyncEntityTypes.VEHICLE,
        SyncEntityTypes.SCHEDULE,
        SyncEntityTypes.CALIBRATION,
        SyncEntityTypes.BATTERY_REPLACEMENTS,
    )
    fun isShared(type: String): Boolean = type in ALL
}

/** Firestore member doc mapped to client. */
data class RemoteMembership(
    val vehicleId: String,
    val uid: String,
    val role: String,
    val displayName: String,
    val active: Boolean,
    val joinedAt: Long,
    val updatedAt: Long,
    val invitedBy: String = "",
    val invitationId: String = "",
)

/** Current shared vehicle root metadata (without full payload). */
data class RemoteSharedVehicleInfo(
    val vehicleId: String,
    val ownerUid: String,
    val sharingActive: Boolean,
    val deleted: Boolean,
    val ownerDisplayName: String? = null,
)

data class RemoteInvitation(
    val token: String,
    val vehicleId: String,
    val role: String,
    val invitedEmail: String,
    val createdBy: String,
    val createdAt: Long,
    val expiresAt: Long,
    val status: String,
    val acceptedBy: String,
    val acceptedAt: Long,
)

/** Request passed to the gateway when an owner turns a private vehicle shared. */
data class ShareVehicleRequest(
    val vehicleId: String,
    val vehiclePayloadJson: String,
    val displayName: String,
    val now: Long,
    /** Active canonical payloads written to the shared child collections. */
    val children: List<RemoteWriteRequest>,
    /** Personal document IDs to remove after the shared copies are durable. */
    val personalChildIdsByType: Map<String, List<String>>,
    val deviceId: String = "",
)

/** Audit actions written by the client and validated by Firestore rules. */
object SharedAuditActions {
    const val SHARE_VEHICLE = "share_vehicle"
    const val STOP_SHARING = "stop_sharing"
    const val INVITE_CREATED = "invite_created"
    const val INVITE_REVOKED = "invite_revoked"
    const val INVITE_ACCEPTED = "invite_accepted"
    const val MEMBER_REMOVED = "member_removed"
    const val ROLE_CHANGED = "role_changed"
    const val OWNERSHIP_TRANSFERRED = "ownership_transferred"
    const val RECORD_DELETED = "record_deleted"
    const val RECORD_UPDATED = "record_updated"
    val ALLOWED: Set<String> = setOf(
        SHARE_VEHICLE,
        STOP_SHARING,
        INVITE_CREATED,
        INVITE_REVOKED,
        INVITE_ACCEPTED,
        MEMBER_REMOVED,
        ROLE_CHANGED,
        OWNERSHIP_TRANSFERRED,
        RECORD_DELETED,
        RECORD_UPDATED,
    )
}

/** Human-readable attribution helpers: never expose UIDs/tokens in labels. */
object SharedAttribution {
    fun labelFor(actorUid: String?, currentUid: String?, displayNames: Map<String, String>): String {
        if (actorUid.isNullOrBlank()) return "a member"
        if (currentUid != null && actorUid == currentUid) return "you"
        val name = displayNames[actorUid]?.trim().orEmpty()
        return name.ifBlank { "a member" }
    }

    fun addedByLabel(createdBy: String?, currentUid: String?, displayNames: Map<String, String>): String {
        val label = labelFor(createdBy, currentUid, displayNames)
        return if (label == "you") "Added by you" else "Added by $label"
    }

    fun lastModifiedLabel(modifiedBy: String?, currentUid: String?, displayNames: Map<String, String>): String {
        if (modifiedBy.isNullOrBlank()) return ""
        val label = labelFor(modifiedBy, currentUid, displayNames)
        return if (label == "you") "Edited by you" else "Edited by $label"
    }

    /** Combined label for a row; returns null when there is no shared attribution. */
    fun rowLabel(
        createdBy: String?,
        lastModifiedBy: String?,
        currentUid: String?,
        displayNames: Map<String, String>,
    ): String {
        val created = addedByLabel(createdBy, currentUid, displayNames)
        if (lastModifiedBy.isNullOrBlank() || lastModifiedBy == createdBy) return created
        val edited = lastModifiedLabel(lastModifiedBy, currentUid, displayNames)
        return "$created · $edited"
    }
}

/** Invitation link/code parsing without deprecated Dynamic Links. */
object InvitationCodec {
    const val SCHEME = "fleetpulse"
    const val HOST = "invite"

    fun link(vehicleId: String, token: String): String =
        "$SCHEME://$HOST?v=${encode(vehicleId)}&t=${encode(token)}"

    fun code(vehicleId: String, token: String): String = "$vehicleId:$token"

    fun parse(raw: String): Pair<String, String>? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        if (text.startsWith("$SCHEME://", ignoreCase = true)) {
            val query = text.substringAfter("?", "")
            if (query.isBlank()) return null
            val parts = query.split("&").mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null else decode(pair.substring(0, idx)) to decode(pair.substring(idx + 1))
            }.toMap()
            val token = parts["t"]?.trim().orEmpty()
            val vehicle = parts["v"]?.trim().orEmpty()
            return if (token.isNotBlank() && vehicle.isNotBlank()) vehicle to token else null
        }
        val idx = text.lastIndexOf(':')
        if (idx <= 0 || idx >= text.length - 1) return null
        val vehicle = text.substring(0, idx).trim()
        val token = text.substring(idx + 1).trim()
        if (vehicle.isBlank() || token.length < 16) return null
        return vehicle to token
    }

    private fun encode(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")
    private fun decode(value: String): String = java.net.URLDecoder.decode(value, "UTF-8")
}

/** Converts local sync records into shared remote write requests. */
object SharedPayloads {
    fun requestFor(
        record: LocalSyncRecord,
        payloadJson: String,
        uid: String,
        deviceId: String,
        now: Long,
    ): RemoteWriteRequest {
        val canonical = if (record.deleted) "{}" else SyncEntityMapper.canonicalJsonFromJson(payloadJson)
        return RemoteWriteRequest(
            syncId = record.syncId,
            entityType = record.entityType,
            payloadJson = canonical,
            contentHash = SyncEntityMapper.contentHash(record.deleted, canonical),
            deleted = record.deleted,
            createdAtMillis = record.createdAt.takeIf { it > 0L } ?: now,
            updatedAtMillis = record.updatedAt.takeIf { it > 0L } ?: now,
            createdBy = record.createdBy?.takeIf { it.isNotBlank() } ?: uid,
            lastModifiedBy = uid,
            deviceId = deviceId,
            expectedRemoteRevision = record.remoteRevision,
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
        )
    }

    fun rideRequest(record: LocalSyncRecord, payloadJson: String, uid: String): RemoteWriteRequest =
        requestFor(record, payloadJson, uid, deviceId = "", now = System.currentTimeMillis())

    fun payloadVehicleId(payloadJson: String?): String? = payloadJson?.let {
        runCatching { JSONObject(it).optString("vehicleSyncId") }.getOrNull()
    }.takeIf { !it.isNullOrBlank() }

    /** True when this shared record is a deletion or an edit of an existing row. */
    fun isModification(record: LocalSyncRecord): Boolean = record.deleted || record.remoteRevision > 0L
}

/** Local defaults to make shared membership state strongly typed. */
fun SharedVehicleEntity.isActive(): Boolean = status == SharedMembershipStatus.ACTIVE
fun SharedVehicleEntity.canWrite(): Boolean =
    status == SharedMembershipStatus.ACTIVE && SharedRoles.canWrite(role)
fun SharedVehicleEntity.isOwner(): Boolean =
    status == SharedMembershipStatus.ACTIVE && role == SharedRoles.OWNER
fun SharedVehicleEntity.ownerOnlyWrite(entityType: String): Boolean =
    entityType in SharedEntityTypes.OWNER_ONLY_WRITE && !isOwner()
fun SharedInvitationEntity.isExpired(now: Long): Boolean =
    status == "pending" && expiresAt <= now
fun LocalSyncRecord.asShared(vehicleId: String, uid: String): SyncRecord = copy(
    ownerUid = uid,
    sharedVehicleId = vehicleId,
    syncState = SyncStates.SYNCED,
).toSyncRecord()
