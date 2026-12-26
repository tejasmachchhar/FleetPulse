package com.fleetpulse.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Shared-vehicle role names used in Room and Firestore membership documents. */
object SharedRoles {
    const val OWNER = "owner"
    const val EDITOR = "editor"
    const val VIEWER = "viewer"

    val ASSIGNABLE = setOf(EDITOR, VIEWER)

    fun isValid(role: String): Boolean = role == OWNER || role == EDITOR || role == VIEWER
    fun canWrite(role: String?): Boolean = role == OWNER || role == EDITOR
}

/** Local sharing state for a shared vehicle relative to the current member. */
object SharedMembershipStatus {
    const val ACTIVE = "ACTIVE"
    const val REVOKED = "REVOKED"
    const val STOPPED = "STOPPED"

    /**
     * A local-only placeholder created when a backup restore brings in shared
     * rows without local membership metadata. It keeps restored history visible
     * read-only until the next shared sync verifies the account's real access.
     */
    const val UNVERIFIED = "UNVERIFIED"
}

object SharedInvitationStatus {
    const val PENDING = "pending"
    const val ACCEPTED = "accepted"
    const val REVOKED = "revoked"
}

/**
 * Local membership pointer for one canonical shared vehicle relative to one
 * account (`memberUid`). The canonical vehicle payload lives in the same Room
 * `vehicles` row as before; the composite key keeps owner/editor/viewer rows
 * separate when two accounts are used on the same device.
 */
@Entity(
    tableName = "shared_vehicles",
    primaryKeys = ["vehicleSyncId", "memberUid"],
    indices = [Index(value = ["memberUid"]), Index(value = ["status"])],
)
data class SharedVehicleEntity(
    val vehicleSyncId: String,
    val memberUid: String,
    val ownerUid: String,
    val ownerDisplayName: String = "",
    val role: String = SharedRoles.VIEWER,
    val status: String = SharedMembershipStatus.ACTIVE,
    val sharingActive: Boolean = true,
    val joinedAt: Long = 0L,
    val updatedAt: Long = 0L,
    val lastError: String? = null,
)

/** Cached member list for a shared vehicle (display names only, no emails). */
@Entity(
    tableName = "shared_members",
    primaryKeys = ["vehicleSyncId", "uid"],
    indices = [Index(value = ["vehicleSyncId"])],
)
data class SharedMemberEntity(
    val vehicleSyncId: String,
    val uid: String,
    val role: String,
    val displayName: String,
    val active: Boolean = true,
    val joinedAt: Long = 0L,
    val updatedAt: Long = 0L,
    val invitedBy: String = "",
)

/**
 * Locally cached invitation metadata. The invitation document ID is the
 * unpredictable single-use token; only the owner's device needs to keep
 * pending outgoing invitations, while accepted history is fetched when online.
 */
@Entity(
    tableName = "shared_invitations",
    indices = [Index(value = ["vehicleSyncId"])],
)
data class SharedInvitationEntity(
    @PrimaryKey val token: String,
    val vehicleSyncId: String,
    val role: String,
    val invitedEmail: String = "",
    val createdBy: String,
    val createdAt: Long,
    val expiresAt: Long,
    val status: String = SharedInvitationStatus.PENDING,
    val acceptedBy: String = "",
    val acceptedAt: Long = 0L,
)

@Entity(tableName = "shared_sync_cursors", primaryKeys = ["vehicleSyncId", "entityType"])
data class SharedSyncCursorEntity(
    val vehicleSyncId: String,
    val entityType: String,
    val cursorMs: Long,
    val lastError: String? = null,
)

@Dao
interface SharedVehicleDao {
    @Query("SELECT * FROM shared_vehicles ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SharedVehicleEntity>>

    @Query("SELECT * FROM shared_vehicles WHERE vehicleSyncId = :vehicleSyncId AND memberUid = :uid LIMIT 1")
    suspend fun getForVehicleMember(vehicleSyncId: String, uid: String): SharedVehicleEntity?

    @Query("SELECT * FROM shared_vehicles WHERE vehicleSyncId = :vehicleSyncId ORDER BY memberUid")
    suspend fun getForVehicle(vehicleSyncId: String): List<SharedVehicleEntity>

    @Query("SELECT * FROM shared_vehicles WHERE memberUid = :uid ORDER BY updatedAt DESC")
    suspend fun getForMember(uid: String): List<SharedVehicleEntity>

    @Upsert
    suspend fun upsert(vehicle: SharedVehicleEntity)

    @Query("DELETE FROM shared_vehicles WHERE vehicleSyncId = :vehicleSyncId AND memberUid = :uid")
    suspend fun deleteForMember(vehicleSyncId: String, uid: String)

    @Query("DELETE FROM shared_vehicles")
    suspend fun deleteAll()
}

@Dao
interface SharedMemberDao {
    @Query("SELECT * FROM shared_members ORDER BY vehicleSyncId, uid")
    fun observeAll(): Flow<List<SharedMemberEntity>>

    @Query("SELECT * FROM shared_members WHERE vehicleSyncId = :vehicleSyncId ORDER BY uid")
    suspend fun getForVehicle(vehicleSyncId: String): List<SharedMemberEntity>

    @Upsert
    suspend fun upsertAll(members: List<SharedMemberEntity>)

    @Query("DELETE FROM shared_members WHERE vehicleSyncId = :vehicleSyncId")
    suspend fun deleteForVehicle(vehicleSyncId: String)

    @Query("DELETE FROM shared_members")
    suspend fun deleteAll()
}

@Dao
interface SharedInvitationDao {
    @Query("SELECT * FROM shared_invitations ORDER BY vehicleSyncId, createdAt DESC")
    fun observeAll(): Flow<List<SharedInvitationEntity>>

    @Query("SELECT * FROM shared_invitations WHERE vehicleSyncId = :vehicleSyncId ORDER BY createdAt DESC")
    suspend fun getForVehicle(vehicleSyncId: String): List<SharedInvitationEntity>

    @Upsert
    suspend fun upsert(invitation: SharedInvitationEntity)

    @Upsert
    suspend fun upsertAll(invitations: List<SharedInvitationEntity>)

    @Query("DELETE FROM shared_invitations WHERE vehicleSyncId = :vehicleSyncId")
    suspend fun deleteForVehicle(vehicleSyncId: String)

    @Query("DELETE FROM shared_invitations")
    suspend fun deleteAll()
}

@Dao
interface SharedSyncCursorDao {
    @Query("SELECT * FROM shared_sync_cursors WHERE vehicleSyncId = :vehicleSyncId AND entityType = :entityType LIMIT 1")
    suspend fun get(vehicleSyncId: String, entityType: String): SharedSyncCursorEntity?

    @Upsert
    suspend fun upsert(cursor: SharedSyncCursorEntity)

    @Query("DELETE FROM shared_sync_cursors WHERE vehicleSyncId = :vehicleSyncId")
    suspend fun deleteForVehicle(vehicleSyncId: String)

    @Query("DELETE FROM shared_sync_cursors")
    suspend fun deleteAll()
}
