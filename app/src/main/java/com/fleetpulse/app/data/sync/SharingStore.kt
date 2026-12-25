package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.SharedInvitationEntity
import com.fleetpulse.app.data.db.SharedMemberEntity
import com.fleetpulse.app.data.db.SharedSyncCursorEntity
import com.fleetpulse.app.data.db.SharedVehicleEntity
import com.fleetpulse.app.data.db.SharedVehicleDao
import com.fleetpulse.app.data.db.SharedMemberDao
import com.fleetpulse.app.data.db.SharedInvitationDao
import com.fleetpulse.app.data.db.SharedSyncCursorDao
import kotlinx.coroutines.flow.Flow

/** Local persistence boundary for shared-vehicle metadata (Room in production). */
interface SharingStore {
    fun observeSharedVehicles(): Flow<List<SharedVehicleEntity>>
    fun observeMembers(): Flow<List<SharedMemberEntity>>
    fun observeInvitations(): Flow<List<SharedInvitationEntity>>

    suspend fun sharedVehiclesFor(uid: String): List<SharedVehicleEntity>
    suspend fun sharedVehicle(vehicleSyncId: String, uid: String): SharedVehicleEntity?
    suspend fun saveSharedVehicle(vehicle: SharedVehicleEntity)
    suspend fun deleteSharedVehicle(vehicleSyncId: String, uid: String)

    suspend fun members(vehicleSyncId: String): List<SharedMemberEntity>
    suspend fun replaceMembers(vehicleSyncId: String, members: List<SharedMemberEntity>)

    suspend fun invitations(vehicleSyncId: String): List<SharedInvitationEntity>
    suspend fun replaceInvitations(vehicleSyncId: String, invitations: List<SharedInvitationEntity>)
    suspend fun saveInvitation(invitation: SharedInvitationEntity)

    suspend fun cursor(vehicleSyncId: String, entityType: String): Long
    suspend fun setCursor(vehicleSyncId: String, entityType: String, millis: Long, error: String? = null)
    suspend fun clearCursors(vehicleSyncId: String)
}

class RoomSharingStore(
    private val vehicleDao: SharedVehicleDao,
    private val memberDao: SharedMemberDao,
    private val invitationDao: SharedInvitationDao,
    private val cursorDao: SharedSyncCursorDao,
) : SharingStore {

    override fun observeSharedVehicles(): Flow<List<SharedVehicleEntity>> = vehicleDao.observeAll()
    override fun observeMembers(): Flow<List<SharedMemberEntity>> = memberDao.observeAll()
    override fun observeInvitations(): Flow<List<SharedInvitationEntity>> = invitationDao.observeAll()

    override suspend fun sharedVehiclesFor(uid: String): List<SharedVehicleEntity> = vehicleDao.getForMember(uid)
    override suspend fun sharedVehicle(vehicleSyncId: String, uid: String): SharedVehicleEntity? =
        vehicleDao.getForVehicleMember(vehicleSyncId, uid)
    override suspend fun saveSharedVehicle(vehicle: SharedVehicleEntity) = vehicleDao.upsert(vehicle)
    override suspend fun deleteSharedVehicle(vehicleSyncId: String, uid: String) =
        vehicleDao.deleteForMember(vehicleSyncId, uid)

    override suspend fun members(vehicleSyncId: String): List<SharedMemberEntity> = memberDao.getForVehicle(vehicleSyncId)
    override suspend fun replaceMembers(vehicleSyncId: String, members: List<SharedMemberEntity>) {
        memberDao.deleteForVehicle(vehicleSyncId)
        if (members.isNotEmpty()) memberDao.upsertAll(members)
    }

    override suspend fun invitations(vehicleSyncId: String): List<SharedInvitationEntity> =
        invitationDao.getForVehicle(vehicleSyncId)
    override suspend fun replaceInvitations(vehicleSyncId: String, invitations: List<SharedInvitationEntity>) {
        invitationDao.deleteForVehicle(vehicleSyncId)
        if (invitations.isNotEmpty()) invitationDao.upsertAll(invitations)
    }
    override suspend fun saveInvitation(invitation: SharedInvitationEntity) = invitationDao.upsert(invitation)

    override suspend fun cursor(vehicleSyncId: String, entityType: String): Long =
        cursorDao.get(vehicleSyncId, entityType)?.cursorMs ?: 0L

    override suspend fun setCursor(vehicleSyncId: String, entityType: String, millis: Long, error: String?) {
        cursorDao.upsert(SharedSyncCursorEntity(vehicleSyncId, entityType, millis, error))
    }

    override suspend fun clearCursors(vehicleSyncId: String) = cursorDao.deleteForVehicle(vehicleSyncId)
}
