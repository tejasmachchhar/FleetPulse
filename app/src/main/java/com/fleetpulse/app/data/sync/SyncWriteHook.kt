package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.FleetDatabase
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.SyncStates
import java.util.UUID

/**
 * Called by [com.fleetpulse.app.data.repo.FleetRepository] inside the same
 * Room transaction as the entity change. Local saves are therefore committed
 * atomically with their pending-sync marker and never block on the network.
 */
interface SyncWriteHook {
    /** UID to stamp on new writes, or null while guest/sync-disabled/not ready. */
    fun activeOwnerUid(): String?

    suspend fun onSaved(entityType: String, localId: String, now: Long)

    suspend fun onDeleted(entityType: String, localId: String, now: Long)

    /** Marks all children and the vehicle itself before the FK cascade runs. */
    suspend fun onVehicleDeleting(vehicleId: String, now: Long)
}

class RoomSyncWriteHook(
    private val db: FleetDatabase,
    /** UID only when signed in, sync enabled and initial setup has completed. */
    private val ownerUidProvider: () -> String?,
    /** Schedules durable background work after the local write; no network here. */
    private val onLocalChange: () -> Unit = {},
) : SyncWriteHook {

    override fun activeOwnerUid(): String? = ownerUidProvider()

    override suspend fun onSaved(entityType: String, localId: String, now: Long) {
        var existing = db.syncDao().getForLocal(entityType, localId)
        if (existing?.deleted == true) {
            if (entityType == SyncEntityTypes.SETTINGS) {
                // The settings document has one fixed cloud ID, so a recreated
                // settings row must continue from the tombstone revision rather
                // than trying to create a second row with the same primary key.
                val activeUid = ownerUidProvider()
                val owner = existing.ownerUid ?: activeUid
                db.syncDao().upsert(
                    existing.copy(
                        ownerUid = owner,
                        updatedAt = now,
                        createdBy = existing.createdBy ?: owner,
                        lastModifiedBy = owner ?: existing.lastModifiedBy,
                        syncState = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
                        deleted = false,
                        deletedAt = null,
                        basePayloadJson = null,
                        payloadHash = null,
                        lastError = null,
                    ),
                )
                onLocalChange()
                return
            }
            // Reusing a local primary key after deletion must never resurrect a
            // cloud tombstone. Keep the tombstone under a free local key so it
            // still propagates, and give the new row a brand-new stable syncId.
            db.syncDao().upsert(
                existing.copy(localId = "${existing.localId}#tombstone#${existing.syncId}"),
            )
            existing = null
        }
        val activeUid = ownerUidProvider()
        val sharedId = resolveSharedVehicleId(entityType, localId)
        if (existing == null) {
            val owner = activeUid
            val syncId = if (entityType == SyncEntityTypes.SETTINGS) {
                SyncEntityTypes.SETTINGS_SYNC_ID
            } else {
                UUID.randomUUID().toString()
            }
            val record = SyncRecord(
                syncId = syncId,
                entityType = entityType,
                localId = if (entityType == SyncEntityTypes.SETTINGS) {
                    SyncEntityTypes.SETTINGS_LOCAL_ID
                } else {
                    localId
                },
                ownerUid = owner,
                createdAt = now,
                updatedAt = now,
                createdBy = owner,
                lastModifiedBy = owner,
                syncState = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
                deleted = false,
                deletedAt = null,
                schemaVersion = 1,
                remoteRevision = 0L,
                basePayloadJson = null,
                payloadHash = null,
                lastError = null,
                sharedVehicleId = sharedId,
            )
            db.syncDao().upsert(record)
            onLocalChange()
            return
        }

        // A member editing a shared record keeps its shared routing and original
        // creator; the current account becomes the local sync owner and
        // lastModifiedBy for attribution. On a shared device, switching
        // accounts transfers pending ownership to the acting account so the
        // change uploads under the right identity (and is hidden from others
        // until synced).
        val resolvedShared = existing.sharedVehicleId ?: sharedId
        val owner = if (resolvedShared != null && activeUid != null) {
            activeUid
        } else {
            existing.ownerUid ?: activeUid
        }
        val actor = activeUid ?: owner
        val state = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL
        db.syncDao().upsert(
            existing.copy(
                ownerUid = owner,
                updatedAt = now,
                createdBy = existing.createdBy ?: owner,
                lastModifiedBy = actor ?: existing.lastModifiedBy,
                syncState = state,
                deleted = false,
                deletedAt = null,
                schemaVersion = 1,
                lastError = null,
                sharedVehicleId = resolvedShared,
            ),
        )
        onLocalChange()
    }

    /**
     * Resolves the canonical shared vehicle for a local row using the vehicle
     * sync record. Price history and settings are account-level and never shared.
     */
    private suspend fun resolveSharedVehicleId(entityType: String, localId: String): String? {
        if (!SharedEntityTypes.isShared(entityType)) return null
        if (entityType == SyncEntityTypes.VEHICLE) {
            return db.syncDao().getForLocal(entityType, localId)?.sharedVehicleId
        }
        val vehicleLocalId = when (entityType) {
            SyncEntityTypes.USAGE -> db.usageDao().getAll().firstOrNull { it.id == localId }?.vehicleId
            SyncEntityTypes.MAINTENANCE ->
                db.maintenanceDao().getAll().firstOrNull { it.id == localId }?.vehicleId
            SyncEntityTypes.CALIBRATION ->
                db.calibrationDao().getAll().firstOrNull { it.id == localId }?.vehicleId
            SyncEntityTypes.BATTERY_REPLACEMENTS ->
                db.batteryReplacementDao().getById(localId)?.vehicleId
            SyncEntityTypes.RESERVE ->
                db.reserveEventDao().getAll().firstOrNull { it.id == localId }?.vehicleId
            SyncEntityTypes.SCHEDULE -> localId
            else -> null
        } ?: return null
        return db.syncDao().getForLocal(SyncEntityTypes.VEHICLE, vehicleLocalId)?.sharedVehicleId
    }

    override suspend fun onDeleted(entityType: String, localId: String, now: Long) {
        val existing = db.syncDao().getForLocal(entityType, localId) ?: return
        if (existing.deleted) return
        val activeUid = ownerUidProvider()
        val shared = existing.sharedVehicleId != null
        val owner = if (shared && activeUid != null) {
            activeUid
        } else {
            existing.ownerUid ?: activeUid
        }
        if (owner == null) {
            // Guest-only record that never reached the cloud: no tombstone needed.
            db.syncDao().deleteBySyncId(existing.syncId)
            onLocalChange()
            return
        }
        db.syncDao().upsert(
            existing.copy(
                ownerUid = owner,
                updatedAt = now,
                lastModifiedBy = activeUid ?: owner,
                syncState = SyncStates.PENDING,
                deleted = true,
                deletedAt = now,
                lastError = null,
            ),
        )
        onLocalChange()
    }

    override suspend fun onVehicleDeleting(vehicleId: String, now: Long) {
        val schedule = db.maintenanceScheduleDao().getAll().firstOrNull { it.vehicleId == vehicleId }
        if (schedule != null) {
            onDeleted(SyncEntityTypes.SCHEDULE, vehicleId, now)
        }
        db.usageDao().getAll().filter { it.vehicleId == vehicleId }.forEach {
            onDeleted(SyncEntityTypes.USAGE, it.id, now)
        }
        db.maintenanceDao().getAll().filter { it.vehicleId == vehicleId }.forEach {
            onDeleted(SyncEntityTypes.MAINTENANCE, it.id, now)
        }
        db.calibrationDao().getAll().filter { it.vehicleId == vehicleId }.forEach {
            onDeleted(SyncEntityTypes.CALIBRATION, it.id, now)
        }
        db.reserveEventDao().getAll().filter { it.vehicleId == vehicleId }.forEach {
            onDeleted(SyncEntityTypes.RESERVE, it.id, now)
        }
        db.batteryReplacementDao().getAll().filter { it.vehicleId == vehicleId }.forEach {
            onDeleted(SyncEntityTypes.BATTERY_REPLACEMENTS, it.id, now)
        }
        onDeleted(SyncEntityTypes.VEHICLE, vehicleId, now)
    }
}
