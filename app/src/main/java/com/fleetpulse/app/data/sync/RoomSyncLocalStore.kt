package com.fleetpulse.app.data.sync

import androidx.room.withTransaction
import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FleetDatabase
import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.MaintenanceSchedule
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.SyncStates
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

/** Room-backed [SyncLocalStore]. Room remains the only local source of truth. */
class RoomSyncLocalStore(
    private val db: FleetDatabase,
) : SyncLocalStore {

    override suspend fun allRecords(): List<LocalSyncRecord> {
        val metas = db.syncDao().getAll()
        if (metas.isEmpty()) return emptyList()
        val vehicles = db.vehicleDao().getAll().associateBy { it.id }
        val vehicleSyncIds = metas
            .filter { it.entityType == SyncEntityTypes.VEHICLE }
            .associate { it.localId to it.syncId }
        val usage = db.usageDao().getAll().associateBy { it.id }
        val maintenance = db.maintenanceDao().getAll().associateBy { it.id }
        val prices = db.priceDao().getAll().associateBy { it.id }
        val calibration = db.calibrationDao().getAll().associateBy { it.id }
        val reserve = db.reserveEventDao().getAll().associateBy { it.id }
        val replacements = db.batteryReplacementDao().getAll().associateBy { it.id }
        val schedules = db.maintenanceScheduleDao().getAll().associateBy { it.vehicleId }
        val settings = db.settingsDao().get()
        return metas.map { meta ->
            meta.toLocal(
                payload = payloadFor(
                    meta = meta,
                    vehicles = vehicles,
                    vehicleSyncIds = vehicleSyncIds,
                    usage = usage,
                    maintenance = maintenance,
                    prices = prices,
                    calibration = calibration,
                    reserve = reserve,
                    replacements = replacements,
                    schedules = schedules,
                    settings = settings,
                ),
            )
        }
    }

    override suspend fun recordBySyncId(syncId: String): LocalSyncRecord? {
        val meta = db.syncDao().getBySyncId(syncId) ?: return null
        return allRecords().firstOrNull { it.syncId == meta.syncId }
    }

    override suspend fun recordForEntity(entityType: String, localId: String): LocalSyncRecord? {
        val meta = db.syncDao().getForLocal(entityType, localId) ?: return null
        return allRecords().firstOrNull { it.syncId == meta.syncId }
    }

    override suspend fun countEligibleLocal(uid: String): Int =
        allRecords().count { record ->
            record.entityType != SyncEntityTypes.SETTINGS &&
                record.sharedVehicleId == null && !record.deleted && record.payloadJson != null &&
                (record.ownerUid == null || record.ownerUid == uid)
        }

    override suspend fun unownedLocalRecords(): List<LocalSyncRecord> =
        allRecords().filter {
            it.ownerUid == null && it.sharedVehicleId == null && !it.deleted && it.payloadJson != null
        }

    override suspend fun saveMetadata(record: SyncRecord) {
        db.syncDao().upsert(record)
    }

    override suspend fun replaceMetadata(oldSyncId: String, newRecord: SyncRecord) {
        db.withTransaction {
            db.syncDao().deleteBySyncId(oldSyncId)
            db.syncDao().upsert(newRecord)
        }
    }

    override suspend fun deleteMetadata(syncId: String) {
        db.syncDao().deleteBySyncId(syncId)
    }

    override suspend fun materializeEntity(
        entityType: String,
        syncId: String,
        preferredLocalId: String?,
        payloadJson: String,
    ): String {
        val o = JSONObject(payloadJson)
        return when (entityType) {
            SyncEntityTypes.SETTINGS -> {
                db.settingsDao().upsert(SyncEntityMapper.decodeSettings(o))
                SyncEntityTypes.SETTINGS_LOCAL_ID
            }

            SyncEntityTypes.VEHICLE -> {
                val localId = preferredLocalId ?: syncId
                db.vehicleDao().upsert(SyncEntityMapper.decodeVehicle(localId, o))
                localId
            }

            SyncEntityTypes.PRICE -> {
                val localId = preferredLocalId ?: syncId
                db.priceDao().upsert(SyncEntityMapper.decodePrice(localId, o))
                localId
            }

            SyncEntityTypes.SCHEDULE -> {
                val localVehicleId = resolveVehicleLocalId(o)
                db.maintenanceScheduleDao().upsert(
                    SyncEntityMapper.decodeSchedule(localVehicleId, o),
                )
                localVehicleId
            }

            SyncEntityTypes.USAGE -> {
                val localVehicleId = resolveVehicleLocalId(o)
                val localId = preferredLocalId ?: syncId
                db.usageDao().upsert(SyncEntityMapper.decodeUsage(localId, localVehicleId, o))
                localId
            }

            SyncEntityTypes.MAINTENANCE -> {
                val localVehicleId = resolveVehicleLocalId(o)
                val localId = preferredLocalId ?: syncId
                db.maintenanceDao().upsert(
                    SyncEntityMapper.decodeMaintenance(localId, localVehicleId, o),
                )
                localId
            }

            SyncEntityTypes.CALIBRATION -> {
                val localVehicleId = resolveVehicleLocalId(o)
                val localId = preferredLocalId ?: syncId
                db.calibrationDao().upsert(
                    SyncEntityMapper.decodeCalibration(localId, localVehicleId, o),
                )
                localId
            }

            SyncEntityTypes.RESERVE -> {
                val localVehicleId = resolveVehicleLocalId(o)
                val localId = preferredLocalId ?: syncId
                db.reserveEventDao().upsert(
                    SyncEntityMapper.decodeReserve(localId, localVehicleId, o),
                )
                localId
            }

            SyncEntityTypes.BATTERY_REPLACEMENTS -> {
                val localVehicleId = resolveVehicleLocalId(o)
                val localId = preferredLocalId ?: syncId
                db.batteryReplacementDao().upsert(
                    SyncEntityMapper.decodeBatteryReplacement(localId, localVehicleId, o),
                )
                localId
            }

            else -> throw IllegalArgumentException("Unknown sync entity type: $entityType")
        }
    }

    private suspend fun resolveVehicleLocalId(o: JSONObject): String {
        val vehicleSyncId = o.optString("vehicleSyncId")
        if (vehicleSyncId.isBlank()) {
            throw SyncParentMissingException("Child record has no vehicleSyncId")
        }
        val vehicleMeta = db.syncDao().getBySyncId(vehicleSyncId)
            ?: throw SyncParentMissingException("Parent vehicle $vehicleSyncId not local")
        if (vehicleMeta.entityType != SyncEntityTypes.VEHICLE || vehicleMeta.deleted) {
            throw SyncParentMissingException("Parent vehicle $vehicleSyncId is deleted")
        }
        val exists = db.vehicleDao().getById(vehicleMeta.localId) != null
        if (!exists) {
            throw SyncParentMissingException("Parent vehicle row ${vehicleMeta.localId} missing")
        }
        return vehicleMeta.localId
    }

    override suspend fun deleteEntity(entityType: String, localId: String) {
        when (entityType) {
            SyncEntityTypes.VEHICLE -> db.vehicleDao().deleteById(localId)
            SyncEntityTypes.USAGE -> db.usageDao().deleteById(localId)
            SyncEntityTypes.MAINTENANCE -> db.maintenanceDao().deleteById(localId)
            SyncEntityTypes.SCHEDULE -> db.maintenanceScheduleDao().deleteForVehicle(localId)
            SyncEntityTypes.PRICE -> db.priceDao().deleteById(localId)
            SyncEntityTypes.CALIBRATION -> db.calibrationDao().deleteById(localId)
            SyncEntityTypes.RESERVE -> db.reserveEventDao().deleteById(localId)
            SyncEntityTypes.BATTERY_REPLACEMENTS -> db.batteryReplacementDao().deleteById(localId)
            SyncEntityTypes.SETTINGS -> Unit
        }
    }

    override suspend fun detachOwner(uid: String) {
        db.withTransaction {
            db.syncDao().deleteTombstonesForOwner(uid)
            db.syncDao().detachActiveOwner(uid)
        }
    }

    override fun observePendingCount(uid: String): Flow<Int> =
        db.syncDao().observeAll().map { records ->
            records.count {
                it.ownerUid == uid &&
                    (it.syncState == SyncStates.PENDING || it.syncState == SyncStates.FAILED)
            }
        }

    private suspend fun payloadFor(
        meta: SyncRecord,
        vehicles: Map<String, Vehicle>,
        vehicleSyncIds: Map<String, String>,
        usage: Map<String, UsageEntry>,
        maintenance: Map<String, MaintenanceEntry>,
        prices: Map<String, PriceEntry>,
        calibration: Map<String, CalibrationPoint>,
        reserve: Map<String, ReserveEvent>,
        replacements: Map<String, BatteryReplacement>,
        schedules: Map<String, MaintenanceSchedule>,
        settings: SettingsEntity?,
    ): String? {
        if (meta.deleted) return null
        return when (meta.entityType) {
            SyncEntityTypes.VEHICLE -> vehicles[meta.localId]?.let {
                SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeVehicle(it))
            }

            SyncEntityTypes.USAGE -> usage[meta.localId]?.let {
                val vehicleSyncId = vehicleSyncIds[it.vehicleId].orEmpty()
                SyncEntityMapper.canonicalJson(
                    SyncEntityMapper.encodeUsage(it, vehicleSyncId),
                )
            }

            SyncEntityTypes.MAINTENANCE -> maintenance[meta.localId]?.let {
                val vehicleSyncId = vehicleSyncIds[it.vehicleId].orEmpty()
                SyncEntityMapper.canonicalJson(
                    SyncEntityMapper.encodeMaintenance(it, vehicleSyncId),
                )
            }

            SyncEntityTypes.SCHEDULE -> schedules[meta.localId]?.let {
                val vehicleSyncId = vehicleSyncIds[it.vehicleId].orEmpty()
                SyncEntityMapper.canonicalJson(
                    SyncEntityMapper.encodeSchedule(it, vehicleSyncId),
                )
            }

            SyncEntityTypes.PRICE -> prices[meta.localId]?.let {
                SyncEntityMapper.canonicalJson(SyncEntityMapper.encodePrice(it))
            }

            SyncEntityTypes.CALIBRATION -> calibration[meta.localId]?.let {
                val vehicleSyncId = vehicleSyncIds[it.vehicleId].orEmpty()
                SyncEntityMapper.canonicalJson(
                    SyncEntityMapper.encodeCalibration(it, vehicleSyncId),
                )
            }

            SyncEntityTypes.RESERVE -> reserve[meta.localId]?.let {
                val vehicleSyncId = vehicleSyncIds[it.vehicleId].orEmpty()
                SyncEntityMapper.canonicalJson(
                    SyncEntityMapper.encodeReserve(it, vehicleSyncId),
                )
            }

            SyncEntityTypes.BATTERY_REPLACEMENTS -> replacements[meta.localId]?.let {
                val vehicleSyncId = vehicleSyncIds[it.vehicleId].orEmpty()
                SyncEntityMapper.canonicalJson(
                    SyncEntityMapper.encodeBatteryReplacement(it, vehicleSyncId),
                )
            }

            SyncEntityTypes.SETTINGS -> settings?.let {
                SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeSettings(it))
            }

            else -> null
        }
    }

    private fun SyncRecord.toLocal(payload: String?): LocalSyncRecord = LocalSyncRecord(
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
        payloadJson = payload,
        sharedVehicleId = sharedVehicleId,
    )
}
