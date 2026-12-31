package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.MaintenanceSchedule
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.SharedInvitationEntity
import com.fleetpulse.app.data.db.SharedInvitationStatus
import com.fleetpulse.app.data.db.SharedMemberEntity
import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SharedRoles
import com.fleetpulse.app.data.db.SharedVehicleEntity
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.SyncStates
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.util.UUID

/**
 * In-memory test double with the same semantics as [RoomSyncLocalStore],
 * including stable sync IDs, payload materialisation and tombstones. Used only
 * by JVM tests; production always uses Room.
 */
class InMemorySyncStore : SyncLocalStore {

    val vehicles = LinkedHashMap<String, Vehicle>()
    val usages = LinkedHashMap<String, UsageEntry>()
    val maintenance = LinkedHashMap<String, MaintenanceEntry>()
    val prices = LinkedHashMap<String, PriceEntry>()
    val calibrations = LinkedHashMap<String, CalibrationPoint>()
    val reserves = LinkedHashMap<String, ReserveEvent>()
    val replacements = LinkedHashMap<String, BatteryReplacement>()
    val schedules = LinkedHashMap<String, MaintenanceSchedule>()
    var settings: SettingsEntity? = SettingsEntity()

    private val metadata = LinkedHashMap<String, SyncRecord>()
    /** Mirrors RoomSyncWriteHook's active signed-in account for local edits. */
    var activeUid: String? = null
    private val version = MutableStateFlow(0)
    private var localClock = 1_000L

    fun tick(): Long {
        localClock += 1
        return localClock
    }

    private fun changed() {
        version.value += 1
    }

    private fun upsertMeta(record: SyncRecord) {
        metadata[record.syncId] = record
        changed()
    }

    fun metadataSnapshot(): List<SyncRecord> = metadata.values.toList()

    fun metaFor(entityType: String, localId: String): SyncRecord? =
        metadata.values.firstOrNull { it.entityType == entityType && it.localId == localId }

    fun metaBySyncId(syncId: String): SyncRecord? = metadata[syncId]

    // Local-mutation helpers mirroring RoomSyncWriteHook + FleetRepository.

    fun addVehicle(
        vehicle: Vehicle,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
        sharedVehicleId: String? = null,
        createdBy: String? = owner,
    ): SyncRecord {
        vehicles[vehicle.id] = vehicle
        val now = tick()
        val record = SyncRecord(
            syncId = syncId,
            entityType = SyncEntityTypes.VEHICLE,
            localId = vehicle.id,
            ownerUid = owner,
            createdAt = now,
            updatedAt = now,
            createdBy = createdBy,
            lastModifiedBy = owner,
            syncState = state,
            remoteRevision = remoteRevision,
            basePayloadJson = basePayloadJson,
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
            sharedVehicleId = sharedVehicleId,
        )
        upsertMeta(record)
        return record
    }

    fun addUsage(
        usage: UsageEntry,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
        sharedVehicleId: String? = resolveSharedId(usage.vehicleId),
        createdBy: String? = owner,
    ): SyncRecord {
        usages[usage.id] = usage
        val now = tick()
        val record = SyncRecord(
            syncId = syncId,
            entityType = SyncEntityTypes.USAGE,
            localId = usage.id,
            ownerUid = owner,
            createdAt = now,
            updatedAt = now,
            createdBy = createdBy,
            lastModifiedBy = owner,
            syncState = state,
            remoteRevision = remoteRevision,
            basePayloadJson = basePayloadJson,
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
            sharedVehicleId = sharedVehicleId,
        )
        upsertMeta(record)
        return record
    }

    private fun resolveSharedId(vehicleLocalId: String): String? =
        metaFor(SyncEntityTypes.VEHICLE, vehicleLocalId)?.sharedVehicleId

    fun addMaintenance(
        entry: MaintenanceEntry,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
        sharedVehicleId: String? = resolveSharedId(entry.vehicleId),
        createdBy: String? = owner,
    ): SyncRecord {
        maintenance[entry.id] = entry
        val now = tick()
        val record = SyncRecord(
            syncId = syncId,
            entityType = SyncEntityTypes.MAINTENANCE,
            localId = entry.id,
            ownerUid = owner,
            createdAt = now,
            updatedAt = now,
            createdBy = createdBy,
            lastModifiedBy = owner,
            syncState = state,
            remoteRevision = remoteRevision,
            basePayloadJson = basePayloadJson,
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
            sharedVehicleId = sharedVehicleId,
        )
        upsertMeta(record)
        return record
    }

    fun addPrice(
        entry: PriceEntry,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
    ): SyncRecord {
        prices[entry.id] = entry
        val now = tick()
        val record = SyncRecord(
            syncId = syncId,
            entityType = SyncEntityTypes.PRICE,
            localId = entry.id,
            ownerUid = owner,
            createdAt = now,
            updatedAt = now,
            createdBy = owner,
            lastModifiedBy = owner,
            syncState = state,
            remoteRevision = remoteRevision,
            basePayloadJson = basePayloadJson,
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
        )
        upsertMeta(record)
        return record
    }

    fun addCalibration(
        point: CalibrationPoint,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
        sharedVehicleId: String? = resolveSharedId(point.vehicleId),
        createdBy: String? = owner,
    ): SyncRecord {
        calibrations[point.id] = point
        val now = tick()
        val record = SyncRecord(
            syncId = syncId,
            entityType = SyncEntityTypes.CALIBRATION,
            localId = point.id,
            ownerUid = owner,
            createdAt = now,
            updatedAt = now,
            createdBy = createdBy,
            lastModifiedBy = owner,
            syncState = state,
            remoteRevision = remoteRevision,
            basePayloadJson = basePayloadJson,
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
            sharedVehicleId = sharedVehicleId,
        )
        upsertMeta(record)
        return record
    }

    fun addReserve(
        event: ReserveEvent,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
        sharedVehicleId: String? = resolveSharedId(event.vehicleId),
        createdBy: String? = owner,
    ): SyncRecord {
        reserves[event.id] = event
        val now = tick()
        val record = SyncRecord(
            syncId = syncId,
            entityType = SyncEntityTypes.RESERVE,
            localId = event.id,
            ownerUid = owner,
            createdAt = now,
            updatedAt = now,
            createdBy = createdBy,
            lastModifiedBy = owner,
            syncState = state,
            remoteRevision = remoteRevision,
            basePayloadJson = basePayloadJson,
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
            sharedVehicleId = sharedVehicleId,
        )
        upsertMeta(record)
        return record
    }

    fun addBatteryReplacement(
        replacement: BatteryReplacement,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
        sharedVehicleId: String? = resolveSharedId(replacement.vehicleId),
        createdBy: String? = owner,
    ): SyncRecord {
        replacements[replacement.id] = replacement
        val now = tick()
        val record = SyncRecord(
            syncId = syncId,
            entityType = SyncEntityTypes.BATTERY_REPLACEMENTS,
            localId = replacement.id,
            ownerUid = owner,
            createdAt = now,
            updatedAt = now,
            createdBy = createdBy,
            lastModifiedBy = owner,
            syncState = state,
            remoteRevision = remoteRevision,
            basePayloadJson = basePayloadJson,
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
            sharedVehicleId = sharedVehicleId,
        )
        upsertMeta(record)
        return record
    }

    fun addSchedule(
        schedule: MaintenanceSchedule,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
        sharedVehicleId: String? = resolveSharedId(schedule.vehicleId),
        createdBy: String? = owner,
    ): SyncRecord {
        schedules[schedule.vehicleId] = schedule
        val now = tick()
        val record = SyncRecord(
            syncId = syncId,
            entityType = SyncEntityTypes.SCHEDULE,
            localId = schedule.vehicleId,
            ownerUid = owner,
            createdAt = now,
            updatedAt = now,
            createdBy = createdBy,
            lastModifiedBy = owner,
            syncState = state,
            remoteRevision = remoteRevision,
            basePayloadJson = basePayloadJson,
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
            sharedVehicleId = sharedVehicleId,
        )
        upsertMeta(record)
        return record
    }

    fun addSettings(
        value: SettingsEntity = SettingsEntity(),
        owner: String? = null,
        syncId: String = SyncEntityTypes.SETTINGS_SYNC_ID,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
    ): SyncRecord {
        settings = value
        val now = tick()
        val record = SyncRecord(
            syncId = syncId,
            entityType = SyncEntityTypes.SETTINGS,
            localId = SyncEntityTypes.SETTINGS_LOCAL_ID,
            ownerUid = owner,
            createdAt = now,
            updatedAt = now,
            createdBy = owner,
            lastModifiedBy = owner,
            syncState = state,
            remoteRevision = remoteRevision,
            basePayloadJson = basePayloadJson,
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
        )
        upsertMeta(record)
        return record
    }

    private fun markPending(entityType: String, localId: String) {
        val existing = metaFor(entityType, localId) ?: return
        val active = activeUid
        val owner = if (existing.sharedVehicleId != null && active != null) {
            active
        } else {
            existing.ownerUid
        }
        upsertMeta(
            existing.copy(
                ownerUid = owner,
                updatedAt = tick(),
                createdBy = existing.createdBy ?: owner,
                lastModifiedBy = active ?: existing.lastModifiedBy,
                syncState = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
                deleted = false,
                deletedAt = null,
                lastError = null,
            ),
        )
    }

    fun updateVehicle(vehicle: Vehicle) {
        vehicles[vehicle.id] = vehicle
        markPending(SyncEntityTypes.VEHICLE, vehicle.id)
    }

    fun updateUsage(entry: UsageEntry) {
        usages[entry.id] = entry
        markPending(SyncEntityTypes.USAGE, entry.id)
    }

    fun updateMaintenance(entry: MaintenanceEntry) {
        maintenance[entry.id] = entry
        markPending(SyncEntityTypes.MAINTENANCE, entry.id)
    }

    fun updateSettings(value: SettingsEntity) {
        settings = value
        markPending(SyncEntityTypes.SETTINGS, SyncEntityTypes.SETTINGS_LOCAL_ID)
    }

    fun deleteLocalUsage(id: String) {
        val existing = metaFor(SyncEntityTypes.USAGE, id)
        usages.remove(id)
        if (existing != null) markDeleted(existing, tick())
    }

    fun deleteLocalCalibration(id: String) {
        val existing = metaFor(SyncEntityTypes.CALIBRATION, id)
        calibrations.remove(id)
        if (existing != null) markDeleted(existing, tick())
    }

    fun deleteLocalVehicle(id: String) {
        val vehicleMeta = metaFor(SyncEntityTypes.VEHICLE, id)
        val vehicleSyncId = vehicleMeta?.syncId
        val childMetas = metadata.values.filter { meta ->
            meta.entityType != SyncEntityTypes.VEHICLE && !meta.deleted && when (meta.entityType) {
                SyncEntityTypes.SCHEDULE -> meta.localId == id
                SyncEntityTypes.USAGE -> usages[meta.localId]?.vehicleId == id
                SyncEntityTypes.MAINTENANCE -> maintenance[meta.localId]?.vehicleId == id
                SyncEntityTypes.CALIBRATION -> calibrations[meta.localId]?.vehicleId == id
                SyncEntityTypes.RESERVE -> reserves[meta.localId]?.vehicleId == id
                SyncEntityTypes.BATTERY_REPLACEMENTS -> replacements[meta.localId]?.vehicleId == id
                else -> false
            }
        }
        val now = tick()
        for (meta in childMetas) {
            if (meta.ownerUid == null || (meta.remoteRevision == 0L && meta.syncState != SyncStates.SYNCED)) {
                metadata.remove(meta.syncId)
            } else {
                markDeleted(meta, now)
            }
        }
        if (vehicleMeta != null) markDeleted(vehicleMeta, now)
        vehicles.remove(id)
        usages.entries.removeAll { it.value.vehicleId == id }
        maintenance.entries.removeAll { it.value.vehicleId == id }
        calibrations.entries.removeAll { it.value.vehicleId == id }
        reserves.entries.removeAll { it.value.vehicleId == id }
        replacements.entries.removeAll { it.value.vehicleId == id }
        schedules.remove(id)
        changed()
    }

    private fun markDeleted(existing: SyncRecord, now: Long) {
        val active = activeUid
        val owner = if (existing.sharedVehicleId != null && active != null) {
            active
        } else {
            existing.ownerUid
        }
        if (owner == null) {
            metadata.remove(existing.syncId)
            changed()
        } else {
            upsertMeta(
                existing.copy(
                    ownerUid = owner,
                    updatedAt = now,
                    lastModifiedBy = active ?: owner,
                    syncState = SyncStates.PENDING,
                    deleted = true,
                    deletedAt = now,
                    lastError = null,
                ),
            )
        }
    }

    // SyncLocalStore -----------------------------------------------------

    override suspend fun allRecords(): List<LocalSyncRecord> {
        val vehicleSyncIds = metadata.values
            .filter { it.entityType == SyncEntityTypes.VEHICLE }
            .associate { it.localId to it.syncId }
        return metadata.values.map { meta ->
            val payload = if (meta.deleted) null else when (meta.entityType) {
                SyncEntityTypes.VEHICLE -> vehicles[meta.localId]?.let {
                    SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeVehicle(it))
                }

                SyncEntityTypes.USAGE -> usages[meta.localId]?.let {
                    SyncEntityMapper.canonicalJson(
                        SyncEntityMapper.encodeUsage(it, vehicleSyncIds[it.vehicleId].orEmpty()),
                    )
                }

                SyncEntityTypes.MAINTENANCE -> maintenance[meta.localId]?.let {
                    SyncEntityMapper.canonicalJson(
                        SyncEntityMapper.encodeMaintenance(it, vehicleSyncIds[it.vehicleId].orEmpty()),
                    )
                }

                SyncEntityTypes.SCHEDULE -> schedules[meta.localId]?.let {
                    SyncEntityMapper.canonicalJson(
                        SyncEntityMapper.encodeSchedule(it, vehicleSyncIds[it.vehicleId].orEmpty()),
                    )
                }

                SyncEntityTypes.PRICE -> prices[meta.localId]?.let {
                    SyncEntityMapper.canonicalJson(SyncEntityMapper.encodePrice(it))
                }

                SyncEntityTypes.CALIBRATION -> calibrations[meta.localId]?.let {
                    SyncEntityMapper.canonicalJson(
                        SyncEntityMapper.encodeCalibration(it, vehicleSyncIds[it.vehicleId].orEmpty()),
                    )
                }

                SyncEntityTypes.RESERVE -> reserves[meta.localId]?.let {
                    SyncEntityMapper.canonicalJson(
                        SyncEntityMapper.encodeReserve(it, vehicleSyncIds[it.vehicleId].orEmpty()),
                    )
                }

                SyncEntityTypes.BATTERY_REPLACEMENTS -> replacements[meta.localId]?.let {
                    SyncEntityMapper.canonicalJson(
                        SyncEntityMapper.encodeBatteryReplacement(it, vehicleSyncIds[it.vehicleId].orEmpty()),
                    )
                }

                SyncEntityTypes.SETTINGS -> settings?.let {
                    SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeSettings(it))
                }

                else -> null
            }
            meta.toLocal(payload)
        }
    }

    override suspend fun recordBySyncId(syncId: String): LocalSyncRecord? =
        allRecords().firstOrNull { it.syncId == syncId }

    override suspend fun recordForEntity(entityType: String, localId: String): LocalSyncRecord? =
        allRecords().firstOrNull { it.entityType == entityType && it.localId == localId }

    override suspend fun countEligibleLocal(uid: String): Int =
        allRecords().count {
            it.entityType != SyncEntityTypes.SETTINGS &&
                it.sharedVehicleId == null && !it.deleted && it.payloadJson != null &&
                (it.ownerUid == null || it.ownerUid == uid)
        }

    override suspend fun unownedLocalRecords(): List<LocalSyncRecord> =
        allRecords().filter {
            it.ownerUid == null && it.sharedVehicleId == null && !it.deleted && it.payloadJson != null
        }

    override suspend fun saveMetadata(record: SyncRecord) {
        upsertMeta(record)
    }

    override suspend fun replaceMetadata(oldSyncId: String, newRecord: SyncRecord) {
        metadata.remove(oldSyncId)
        metadata[newRecord.syncId] = newRecord
        changed()
    }

    override suspend fun deleteMetadata(syncId: String) {
        metadata.remove(syncId)
        changed()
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
                settings = SyncEntityMapper.decodeSettings(o)
                SyncEntityTypes.SETTINGS_LOCAL_ID
            }

            SyncEntityTypes.VEHICLE -> {
                val localId = preferredLocalId ?: syncId
                vehicles[localId] = SyncEntityMapper.decodeVehicle(localId, o)
                localId
            }

            SyncEntityTypes.PRICE -> {
                val localId = preferredLocalId ?: syncId
                prices[localId] = SyncEntityMapper.decodePrice(localId, o)
                localId
            }

            SyncEntityTypes.SCHEDULE -> {
                val localVehicleId = resolveVehicleLocalId(o)
                schedules[localVehicleId] =
                    SyncEntityMapper.decodeSchedule(localVehicleId, o)
                localVehicleId
            }

            SyncEntityTypes.USAGE -> {
                val localVehicleId = resolveVehicleLocalId(o)
                val localId = preferredLocalId ?: syncId
                usages[localId] = SyncEntityMapper.decodeUsage(localId, localVehicleId, o)
                localId
            }

            SyncEntityTypes.MAINTENANCE -> {
                val localVehicleId = resolveVehicleLocalId(o)
                val localId = preferredLocalId ?: syncId
                maintenance[localId] =
                    SyncEntityMapper.decodeMaintenance(localId, localVehicleId, o)
                localId
            }

            SyncEntityTypes.CALIBRATION -> {
                val localVehicleId = resolveVehicleLocalId(o)
                val localId = preferredLocalId ?: syncId
                calibrations[localId] =
                    SyncEntityMapper.decodeCalibration(localId, localVehicleId, o)
                localId
            }

            SyncEntityTypes.RESERVE -> {
                val localVehicleId = resolveVehicleLocalId(o)
                val localId = preferredLocalId ?: syncId
                reserves[localId] = SyncEntityMapper.decodeReserve(localId, localVehicleId, o)
                localId
            }

            SyncEntityTypes.BATTERY_REPLACEMENTS -> {
                val localVehicleId = resolveVehicleLocalId(o)
                val localId = preferredLocalId ?: syncId
                replacements[localId] = SyncEntityMapper.decodeBatteryReplacement(localId, localVehicleId, o)
                localId
            }

            else -> throw IllegalArgumentException("Unknown entity type: $entityType")
        }
    }

    private fun resolveVehicleLocalId(o: JSONObject): String {
        val vehicleSyncId = o.optString("vehicleSyncId")
        if (vehicleSyncId.isBlank()) {
            throw SyncParentMissingException("Missing vehicleSyncId")
        }
        val vehicleMeta = metadata.values.firstOrNull {
            it.syncId == vehicleSyncId && it.entityType == SyncEntityTypes.VEHICLE
        } ?: throw SyncParentMissingException("Parent vehicle not local")
        if (vehicleMeta.deleted || vehicles[vehicleMeta.localId] == null) {
            throw SyncParentMissingException("Parent vehicle deleted or missing")
        }
        return vehicleMeta.localId
    }

    override suspend fun deleteEntity(entityType: String, localId: String) {
        when (entityType) {
            SyncEntityTypes.VEHICLE -> {
                vehicles.remove(localId)
                usages.entries.removeAll { it.value.vehicleId == localId }
                maintenance.entries.removeAll { it.value.vehicleId == localId }
                calibrations.entries.removeAll { it.value.vehicleId == localId }
                reserves.entries.removeAll { it.value.vehicleId == localId }
                replacements.entries.removeAll { it.value.vehicleId == localId }
                schedules.remove(localId)
            }

            SyncEntityTypes.USAGE -> usages.remove(localId)
            SyncEntityTypes.MAINTENANCE -> maintenance.remove(localId)
            SyncEntityTypes.SCHEDULE -> schedules.remove(localId)
            SyncEntityTypes.PRICE -> prices.remove(localId)
            SyncEntityTypes.CALIBRATION -> calibrations.remove(localId)
            SyncEntityTypes.RESERVE -> reserves.remove(localId)
            SyncEntityTypes.BATTERY_REPLACEMENTS -> replacements.remove(localId)
            SyncEntityTypes.SETTINGS -> Unit
            else -> Unit
        }
    }

    override suspend fun detachOwner(uid: String) {
        val toRemove = metadata.values
            .filter { it.ownerUid == uid && it.deleted && it.sharedVehicleId == null }
            .map { it.syncId }
        toRemove.forEach { metadata.remove(it) }
        metadata.values
            .filter { it.ownerUid == uid && !it.deleted && it.sharedVehicleId == null }
            .forEach { record ->
            metadata[record.syncId] = record.copy(
                ownerUid = null,
                syncState = SyncStates.LOCAL,
                remoteRevision = 0L,
                basePayloadJson = null,
                payloadHash = null,
                lastError = null,
                deleted = false,
                deletedAt = null,
            )
        }
        changed()
    }

    override fun observePendingCount(uid: String): Flow<Int> =
        version.map { current ->
            check(current >= 0)
            metadata.values.count {
                it.ownerUid == uid &&
                    (it.syncState == SyncStates.PENDING || it.syncState == SyncStates.FAILED)
            }
        }.distinctUntilChanged()

    private fun SyncRecord.toLocal(payload: String?) = LocalSyncRecord(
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

/** Shared in-memory Firestore double with optimistic concurrency semantics. */
class InMemoryCloudGateway : CloudSyncGateway {
    private val docs = LinkedHashMap<String, LinkedHashMap<String, LinkedHashMap<String, RemoteSyncDocument>>>()
    private val changeEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 128)

    var clock: Long = 1_700_000_000_000L
    var transientFailures: Int = 0
    var fetchFailures: Int = 0
    var permanentFailure: CloudPermanentException? = null
    var permanentFailureFor: ((RemoteWriteRequest) -> Boolean)? = null
    var applyThenThrowTransientOnce: Boolean = false
    var writeCalls: Int = 0

    // Release 3 shared-vehicle state --------------------------------------
    private data class SharedRootState(
        val ownerUid: String,
        var sharingActive: Boolean,
        var doc: RemoteSyncDocument,
    )

    private val sharedRoots = LinkedHashMap<String, SharedRootState>()
    private val sharedChildren =
        LinkedHashMap<String, LinkedHashMap<String, LinkedHashMap<String, RemoteSyncDocument>>>()
    private val sharedMembers = LinkedHashMap<String, LinkedHashMap<String, RemoteMembership>>()
    private val sharedInvitations = LinkedHashMap<String, LinkedHashMap<String, RemoteInvitation>>()
    val sharedAudit = mutableListOf<Triple<String, String, String>>()

    fun sharedChildrenSnapshot(vehicleId: String, entityType: String): List<RemoteSyncDocument> =
        sharedChildren[vehicleId]?.get(entityType)?.values?.toList().orEmpty()

    fun sharedChild(vehicleId: String, entityType: String, syncId: String): RemoteSyncDocument? =
        sharedChildren[vehicleId]?.get(entityType)?.get(syncId)

    fun sharedMembersSnapshot(vehicleId: String): List<RemoteMembership> =
        sharedMembers[vehicleId]?.values?.toList().orEmpty()

    fun sharedInvitation(vehicleId: String, token: String): RemoteInvitation? =
        sharedInvitations[vehicleId]?.get(token)

    fun rootSharingActive(vehicleId: String): Boolean? = sharedRoots[vehicleId]?.sharingActive

    fun rootOwner(vehicleId: String): String? = sharedRoots[vehicleId]?.ownerUid

    private fun requireSharedActiveMember(uid: String, vehicleId: String): RemoteMembership {
        val root = sharedRoots[vehicleId]
        if (root == null || !root.sharingActive) {
            throw CloudAccessRevokedException("This shared vehicle is no longer available.")
        }
        val member = sharedMembers[vehicleId]?.get(uid)
        if (member == null || !member.active) {
            throw CloudAccessRevokedException("You no longer have access to this shared vehicle.")
        }
        return member
    }

    private fun requireSharedOwner(uid: String, vehicleId: String): SharedRootState {
        val root = sharedRoots[vehicleId]
            ?: throw CloudPermanentException("Shared vehicle not found.")
        if (root.ownerUid != uid) {
            throw CloudPermanentException("Only the vehicle owner can do that.")
        }
        return root
    }

    private fun sharedChildMutable(
        vehicleId: String,
        entityType: String,
    ): LinkedHashMap<String, RemoteSyncDocument> =
        sharedChildren.getOrPut(vehicleId) { LinkedHashMap() }
            .getOrPut(entityType) { LinkedHashMap() }

    private fun sharedRootMap(
        uid: String,
        request: RemoteWriteRequest,
        revision: Long,
        existing: SharedRootState?,
        sharingActive: Boolean,
    ): RemoteSyncDocument {
        val canonical = if (request.deleted) "{}" else SyncEntityMapper.canonicalJsonFromJson(request.payloadJson)
        return RemoteSyncDocument(
            id = request.syncId,
            entityType = SyncEntityTypes.VEHICLE,
            ownerUid = existing?.ownerUid ?: uid,
            payloadJson = canonical,
            createdAtMillis = existing?.doc?.createdAtMillis ?: request.createdAtMillis,
            updatedAtMillis = request.updatedAtMillis,
            createdBy = existing?.doc?.createdBy ?: uid,
            lastModifiedBy = uid,
            deleted = false,
            deletedAtMillis = null,
            revision = revision,
            serverUpdatedAtMs = nextServerTime(),
            contentHash = request.contentHash,
            schemaVersion = request.schemaVersion,
            deviceId = request.deviceId,
            sharedVehicleId = request.syncId,
            sharingActive = sharingActive,
        )
    }

    override suspend fun writeSharedDocument(
        uid: String,
        vehicleId: String,
        request: RemoteWriteRequest,
    ): RemoteWriteResult {
        writeCalls++
        permanentFailure?.let { throw it }
        if (transientFailures > 0) {
            transientFailures--
            throw CloudTransientException("Simulated offline")
        }
        if (fetchFailures > 0) {
            // Shared writes consult the network too; tests may simulate a
            // dropped connection at the start of a shared operation.
        }
        if (request.entityType == SyncEntityTypes.VEHICLE) {
            val existing = sharedRoots[vehicleId]
            if (request.deleted) {
                throw CloudPermanentException(
                    "Shared vehicles cannot be deleted while shared. Stop sharing first.",
                )
            }
            if (existing == null) {
                if (request.expectedRemoteRevision != 0L) {
                    throw CloudPermanentException("Shared vehicle missing.")
                }
                val doc = sharedRootMap(uid, request, 1L, null, sharingActive = true)
                sharedRoots[vehicleId] = SharedRootState(uid, true, doc)
                sharedMembers.getOrPut(vehicleId) { LinkedHashMap() }[uid] = RemoteMembership(
                    vehicleId = vehicleId,
                    uid = uid,
                    role = SharedRoles.OWNER,
                    displayName = "Owner",
                    active = true,
                    joinedAt = request.createdAtMillis,
                    updatedAt = request.createdAtMillis,
                )
                return RemoteWriteResult.Applied(doc)
            }
            if (existing.ownerUid != uid) {
                throw CloudPermanentException("Only the vehicle owner can edit its configuration.")
            }
            if (existing.doc.contentHash == request.contentHash && !existing.doc.deleted) {
                return RemoteWriteResult.Applied(existing.doc)
            }
            if (existing.doc.revision != request.expectedRemoteRevision) {
                return RemoteWriteResult.Conflict(existing.doc)
            }
            val doc = sharedRootMap(
                uid, request, existing.doc.revision + 1L, existing, existing.sharingActive,
            )
            existing.doc = doc
            return RemoteWriteResult.Applied(doc)
        }
        val member = requireSharedActiveMember(uid, vehicleId)
        if (!SharedEntityTypes.isShared(request.entityType)) {
            throw CloudPermanentException("This record type is private and cannot be shared.")
        }
        if (member.role == SharedRoles.VIEWER) {
            throw CloudPermanentException("Viewers have read-only access.")
        }
        if (request.entityType in listOf(SyncEntityTypes.SCHEDULE, SyncEntityTypes.CALIBRATION) &&
            member.role != SharedRoles.OWNER
        ) {
            throw CloudPermanentException("Only the owner can change shared vehicle settings.")
        }
        val bucket = sharedChildMutable(vehicleId, request.entityType)
        val existing = bucket[request.syncId]
        if (existing == null) {
            if (request.deleted) return RemoteWriteResult.Applied(null)
            if (request.expectedRemoteRevision != 0L) {
                return RemoteWriteResult.Conflict(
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
                        serverUpdatedAtMs = nextServerTime(),
                        contentHash = SyncEntityMapper.contentHash(true, "{}"),
                        schemaVersion = request.schemaVersion,
                        deviceId = request.deviceId,
                        sharedVehicleId = vehicleId,
                    ),
                )
            }
            if (request.createdBy != uid) {
                throw CloudPermanentException("New shared records must be created by their author.")
            }
            val canonical = SyncEntityMapper.canonicalJsonFromJson(request.payloadJson)
            val doc = RemoteSyncDocument(
                id = request.syncId,
                entityType = request.entityType,
                ownerUid = request.createdBy,
                payloadJson = canonical,
                createdAtMillis = request.createdAtMillis,
                updatedAtMillis = request.updatedAtMillis,
                createdBy = request.createdBy,
                lastModifiedBy = uid,
                deleted = false,
                deletedAtMillis = null,
                revision = 1L,
                serverUpdatedAtMs = nextServerTime(),
                contentHash = request.contentHash,
                schemaVersion = request.schemaVersion,
                deviceId = request.deviceId,
                sharedVehicleId = vehicleId,
            )
            bucket[request.syncId] = doc
            return RemoteWriteResult.Applied(doc)
        }
        if (member.role != SharedRoles.OWNER && existing.createdBy != uid) {
            throw CloudPermanentException("Editors can only edit or delete entries they added.")
        }
        if (existing.contentHash == request.contentHash && existing.deleted == request.deleted) {
            return RemoteWriteResult.Applied(existing)
        }
        if (existing.revision != request.expectedRemoteRevision) {
            return RemoteWriteResult.Conflict(existing)
        }
        val canonical = if (request.deleted) "{}" else {
            SyncEntityMapper.canonicalJsonFromJson(request.payloadJson)
        }
        val doc = existing.copy(
            ownerUid = existing.ownerUid,
            payloadJson = canonical,
            createdAtMillis = existing.createdAtMillis,
            updatedAtMillis = request.updatedAtMillis,
            createdBy = existing.createdBy,
            lastModifiedBy = uid,
            deleted = request.deleted,
            deletedAtMillis = if (request.deleted) request.updatedAtMillis else null,
            revision = existing.revision + 1L,
            serverUpdatedAtMs = nextServerTime(),
            contentHash = request.contentHash,
            schemaVersion = request.schemaVersion,
            deviceId = request.deviceId,
            sharedVehicleId = vehicleId,
        )
        bucket[request.syncId] = doc
        sharedAudit += Triple(
            vehicleId,
            if (request.deleted) SharedAuditActions.RECORD_DELETED else SharedAuditActions.RECORD_UPDATED,
            uid,
        )
        return RemoteWriteResult.Applied(doc)
    }

    override suspend fun fetchSharedVehicle(uid: String, vehicleId: String): RemoteSyncDocument? {
        val root = sharedRoots[vehicleId] ?: return null
        val isOwner = root.ownerUid == uid
        val member = sharedMembers[vehicleId]?.get(uid)
        if (!isOwner && (member == null || !member.active)) {
            throw CloudAccessRevokedException("You no longer have access to this shared vehicle.")
        }
        return root.doc.copy(sharingActive = root.sharingActive)
    }

    override suspend fun fetchSharedAll(
        uid: String,
        vehicleId: String,
        entityType: String,
    ): List<RemoteSyncDocument> {
        requireSharedActiveMember(uid, vehicleId)
        if (!SharedEntityTypes.isShared(entityType) || entityType == SyncEntityTypes.VEHICLE) {
            throw CloudPermanentException("This record type is private and cannot be shared.")
        }
        return sharedChildren[vehicleId]?.get(entityType)?.values?.toList().orEmpty()
    }

    override suspend fun fetchSharedChangesSince(
        uid: String,
        vehicleId: String,
        entityType: String,
        sinceServerMs: Long,
    ): List<RemoteSyncDocument> {
        requireSharedActiveMember(uid, vehicleId)
        return sharedChildren[vehicleId]?.get(entityType)?.values
            ?.filter { it.serverUpdatedAtMs > sinceServerMs }
            ?.toList()
            .orEmpty()
    }

    override suspend fun fetchMemberships(uid: String): List<RemoteMembership> =
        sharedMembers.values.mapNotNull { it[uid] }

    override suspend fun fetchSharedVehicleInfo(
        uid: String,
        vehicleId: String,
    ): RemoteSharedVehicleInfo? {
        val root = sharedRoots[vehicleId] ?: return null
        val member = sharedMembers[vehicleId]?.get(uid)
        if (root.ownerUid != uid && (member == null || !member.active)) {
            throw CloudAccessRevokedException("You no longer have access to this shared vehicle.")
        }
        return RemoteSharedVehicleInfo(
            vehicleId = vehicleId,
            ownerUid = root.ownerUid,
            sharingActive = root.sharingActive,
            deleted = root.doc.deleted,
        )
    }

    override suspend fun fetchMembers(uid: String, vehicleId: String): List<RemoteMembership> {
        requireSharedActiveMember(uid, vehicleId)
        return sharedMembers[vehicleId]?.values?.toList().orEmpty()
    }

    override suspend fun fetchInvitations(uid: String, vehicleId: String): List<RemoteInvitation> {
        requireSharedActiveMember(uid, vehicleId)
        if (sharedRoots[vehicleId]?.ownerUid != uid) {
            throw CloudPermanentException("Only the owner can list invitations.")
        }
        return sharedInvitations[vehicleId]?.values?.toList().orEmpty()
    }

    override suspend fun fetchInvitation(
        uid: String,
        vehicleId: String,
        token: String,
    ): RemoteInvitation? = sharedInvitations[vehicleId]?.get(token)

    override suspend fun shareVehicle(uid: String, request: ShareVehicleRequest) {
        val existing = sharedRoots[request.vehicleId]
        if (existing != null && existing.ownerUid != uid) {
            throw CloudPermanentException("Only the owner can share this vehicle.")
        }
        val rootDoc = RemoteSyncDocument(
            id = request.vehicleId,
            entityType = SyncEntityTypes.VEHICLE,
            ownerUid = existing?.ownerUid ?: uid,
            payloadJson = SyncEntityMapper.canonicalJsonFromJson(request.vehiclePayloadJson),
            createdAtMillis = existing?.doc?.createdAtMillis ?: request.now,
            updatedAtMillis = request.now,
            createdBy = existing?.doc?.createdBy ?: uid,
            lastModifiedBy = uid,
            deleted = false,
            deletedAtMillis = null,
            revision = (existing?.doc?.revision ?: 0L) + 1L,
            serverUpdatedAtMs = nextServerTime(),
            contentHash = SyncEntityMapper.contentHash(
                false, SyncEntityMapper.canonicalJsonFromJson(request.vehiclePayloadJson),
            ),
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
            deviceId = request.deviceId,
            sharedVehicleId = request.vehicleId,
            sharingActive = true,
        )
        sharedRoots[request.vehicleId] = SharedRootState(uid, true, rootDoc)
        val members = sharedMembers.getOrPut(request.vehicleId) { LinkedHashMap() }
        val ownerMember = members[uid]
        if (ownerMember == null || ownerMember.role != SharedRoles.OWNER || !ownerMember.active) {
            members[uid] = RemoteMembership(
                vehicleId = request.vehicleId,
                uid = uid,
                role = SharedRoles.OWNER,
                displayName = request.displayName.ifBlank { "Owner" }.take(80),
                active = true,
                joinedAt = ownerMember?.joinedAt ?: request.now,
                updatedAt = request.now,
            )
        }
        sharedAudit += Triple(request.vehicleId, SharedAuditActions.SHARE_VEHICLE, uid)
        for (child in request.children) {
            val bucket = sharedChildMutable(request.vehicleId, child.entityType)
            val prev = bucket[child.syncId]
            if (prev != null && prev.contentHash == child.contentHash && !prev.deleted) continue
            val canonical = SyncEntityMapper.canonicalJsonFromJson(child.payloadJson)
            bucket[child.syncId] = RemoteSyncDocument(
                id = child.syncId,
                entityType = child.entityType,
                ownerUid = prev?.createdBy ?: child.createdBy,
                payloadJson = canonical,
                createdAtMillis = prev?.createdAtMillis ?: child.createdAtMillis,
                updatedAtMillis = child.updatedAtMillis,
                createdBy = prev?.createdBy ?: child.createdBy,
                lastModifiedBy = uid,
                deleted = false,
                deletedAtMillis = null,
                revision = (prev?.revision ?: 0L) + 1L,
                serverUpdatedAtMs = nextServerTime(),
                contentHash = child.contentHash,
                schemaVersion = child.schemaVersion,
                deviceId = child.deviceId,
                sharedVehicleId = request.vehicleId,
            )
        }
        for ((type, ids) in request.personalChildIdsByType) {
            val typeMap = docs[uid]?.get(type) ?: continue
            ids.forEach { typeMap.remove(it) }
        }
    }

    override suspend fun stopSharing(uid: String, vehicleId: String) {
        val root = requireSharedOwner(uid, vehicleId)
        if (root.sharingActive) {
            root.sharingActive = false
            root.doc = root.doc.copy(
                revision = root.doc.revision + 1L,
                serverUpdatedAtMs = nextServerTime(),
                lastModifiedBy = uid,
                sharingActive = false,
            )
        }
        sharedAudit += Triple(vehicleId, SharedAuditActions.STOP_SHARING, uid)
        sharedMembers[vehicleId] = LinkedHashMap()
        sharedInvitations[vehicleId] = LinkedHashMap()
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
        val root = requireSharedOwner(uid, vehicleId)
        if (!root.sharingActive) throw CloudPermanentException("Sharing is not active.")
        if (role != SharedRoles.EDITOR && role != SharedRoles.VIEWER) {
            throw CloudPermanentException("Invalid invitation role.")
        }
        val invites = sharedInvitations.getOrPut(vehicleId) { LinkedHashMap() }
        if (!invites.containsKey(token)) {
            invites[token] = RemoteInvitation(
                token = token,
                vehicleId = vehicleId,
                role = role,
                invitedEmail = invitedEmail.trim().lowercase(),
                createdBy = uid,
                createdAt = nowMillis,
                expiresAt = expiresAtMillis,
                status = "pending",
                acceptedBy = "",
                acceptedAt = 0L,
            )
        }
        sharedAudit += Triple(vehicleId, SharedAuditActions.INVITE_CREATED, uid)
    }

    override suspend fun revokeInvitation(uid: String, vehicleId: String, token: String) {
        requireSharedOwner(uid, vehicleId)
        val invites = sharedInvitations[vehicleId] ?: return
        val invite = invites[token] ?: return
        if (invite.status != "pending") {
            throw CloudPermanentException("This invitation is no longer pending.")
        }
        invites[token] = invite.copy(status = "revoked", acceptedBy = "", acceptedAt = 0L)
        sharedAudit += Triple(vehicleId, SharedAuditActions.INVITE_REVOKED, uid)
    }

    override suspend fun acceptInvitation(
        uid: String,
        vehicleId: String,
        token: String,
        displayName: String,
        email: String,
        nowMillis: Long,
    ): RemoteMembership {
        val root = sharedRoots[vehicleId]
        if (root == null || !root.sharingActive) {
            throw CloudPermanentException("Sharing has been stopped for this vehicle.")
        }
        val invites = sharedInvitations[vehicleId]
        val invite = invites?.get(token)
            ?: throw CloudPermanentException("This invitation code is not valid.")
        if (invite.status != "pending") {
            throw CloudPermanentException(
                if (invite.status == "accepted") "This invitation has already been used."
                else "This invitation was revoked.",
            )
        }
        if (invite.expiresAt <= nowMillis) {
            throw CloudPermanentException("This invitation has expired. Ask the owner for a new one.")
        }
        if (invite.invitedEmail.isNotBlank() &&
            !invite.invitedEmail.equals(email.trim(), ignoreCase = true)
        ) {
            throw CloudPermanentException("This invitation was sent to a different email address.")
        }
        val members = sharedMembers.getOrPut(vehicleId) { LinkedHashMap() }
        if (members.containsKey(uid)) {
            throw CloudPermanentException("You are already a member of this shared vehicle.")
        }
        if (invite.role != SharedRoles.EDITOR && invite.role != SharedRoles.VIEWER) {
            throw CloudPermanentException("This invitation has an invalid role.")
        }
        invites[token] = invite.copy(status = "accepted", acceptedBy = uid, acceptedAt = nowMillis)
        val member = RemoteMembership(
            vehicleId = vehicleId,
            uid = uid,
            role = invite.role,
            displayName = displayName.trim().ifBlank { "Member" }.take(80),
            active = true,
            joinedAt = nowMillis,
            updatedAt = nowMillis,
            invitedBy = invite.createdBy,
            invitationId = token,
        )
        members[uid] = member
        sharedAudit += Triple(vehicleId, SharedAuditActions.INVITE_ACCEPTED, uid)
        return member
    }

    override suspend fun removeMember(uid: String, vehicleId: String, memberUid: String) {
        requireSharedOwner(uid, vehicleId)
        if (memberUid == uid) {
            throw CloudPermanentException("Use Stop sharing to leave your own vehicle.")
        }
        val members = sharedMembers[vehicleId] ?: return
        val existing = members[memberUid]
        if (existing != null && existing.role == SharedRoles.OWNER) {
            throw CloudPermanentException("Transfer ownership before removing this member.")
        }
        if (existing != null) {
            members.remove(memberUid)
            sharedAudit += Triple(vehicleId, SharedAuditActions.MEMBER_REMOVED, uid)
        }
    }

    override suspend fun updateMemberRole(
        uid: String,
        vehicleId: String,
        memberUid: String,
        role: String,
    ) {
        if (role != SharedRoles.EDITOR && role != SharedRoles.VIEWER) {
            throw CloudPermanentException("Only editor or viewer roles can be assigned.")
        }
        requireSharedOwner(uid, vehicleId)
        if (memberUid == uid) throw CloudPermanentException("Owner role cannot be changed.")
        val members = sharedMembers[vehicleId] ?: throw CloudPermanentException("Member not found.")
        val member = members[memberUid]
        if (member == null || !member.active) throw CloudPermanentException("Member not active.")
        if (member.role == SharedRoles.OWNER) {
            throw CloudPermanentException("Use Transfer ownership to change the owner.")
        }
        members[memberUid] = member.copy(role = role, updatedAt = nextServerTime())
        sharedAudit += Triple(vehicleId, SharedAuditActions.ROLE_CHANGED, uid)
    }

    override suspend fun transferOwnership(uid: String, vehicleId: String, newOwnerUid: String) {
        if (newOwnerUid == uid) return
        val root = requireSharedOwner(uid, vehicleId)
        if (!root.sharingActive) throw CloudPermanentException("Sharing is not active.")
        val members = sharedMembers[vehicleId] ?: throw CloudPermanentException("Members missing.")
        val oldMember = members[uid]
        val newMember = members[newOwnerUid]
        if (oldMember == null || oldMember.role != SharedRoles.OWNER) {
            throw CloudPermanentException("Owner membership record is missing.")
        }
        if (newMember == null || !newMember.active) {
            throw CloudPermanentException("Choose an active member to become the new owner.")
        }
        if (newMember.role == SharedRoles.OWNER) {
            throw CloudPermanentException("This member is already the owner.")
        }
        val now = nextServerTime()
        sharedRoots[vehicleId] = SharedRootState(
            ownerUid = newOwnerUid,
            sharingActive = true,
            doc = root.doc.copy(
                ownerUid = newOwnerUid,
                lastModifiedBy = uid,
                updatedAtMillis = now,
                revision = root.doc.revision + 1L,
                serverUpdatedAtMs = now,
            ),
        )
        members[uid] = oldMember.copy(role = SharedRoles.EDITOR, updatedAt = now)
        members[newOwnerUid] = newMember.copy(role = SharedRoles.OWNER, updatedAt = now)
        sharedAudit += Triple(vehicleId, SharedAuditActions.OWNERSHIP_TRANSFERRED, uid)
    }

    override suspend fun writeAuditLog(
        uid: String,
        vehicleId: String,
        action: String,
        targetId: String,
        detail: String,
    ) {
        sharedAudit += Triple(vehicleId, action, uid)
    }

    override fun observeSharedMemberships(uid: String): Flow<Unit> = changeEvents.map { }

    override fun observeSharedChanges(
        uid: String,
        vehicleIds: Set<String>,
        sinceServerMs: Long,
    ): Flow<Unit> = changeEvents.map { }

    private fun nextServerTime(): Long {
        clock += 1_000L
        return clock
    }

    private fun typeMap(uid: String, entityType: String): LinkedHashMap<String, RemoteSyncDocument> =
        docs.getOrPut(uid) { LinkedHashMap() }
            .getOrPut(entityType) { LinkedHashMap() }

    fun seed(
        uid: String,
        entityType: String,
        id: String,
        payloadJson: String,
        deleted: Boolean = false,
        revision: Long = 1L,
        createdAtMillis: Long = 1_600_000_000_000L,
        updatedAtMillis: Long = 1_600_000_000_000L,
    ): RemoteSyncDocument {
        val canonical = if (deleted) "{}" else SyncEntityMapper.canonicalJsonFromJson(payloadJson)
        val doc = RemoteSyncDocument(
            id = id,
            entityType = entityType,
            ownerUid = uid,
            payloadJson = canonical,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis,
            createdBy = uid,
            lastModifiedBy = uid,
            deleted = deleted,
            deletedAtMillis = if (deleted) updatedAtMillis else null,
            revision = revision,
            serverUpdatedAtMs = nextServerTime(),
            contentHash = SyncEntityMapper.contentHash(deleted, canonical),
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
            deviceId = "seed-device",
        )
        typeMap(uid, entityType)[id] = doc
        return doc
    }

    fun documents(uid: String, entityType: String, includeDeleted: Boolean = false): List<RemoteSyncDocument> =
        typeMap(uid, entityType).values.filter { includeDeleted || !it.deleted }

    fun document(uid: String, entityType: String, id: String): RemoteSyncDocument? =
        typeMap(uid, entityType)[id]

    fun removeDocument(uid: String, entityType: String, id: String) {
        typeMap(uid, entityType).remove(id)
        changeEvents.tryEmit(Unit)
    }

    fun putDocument(uid: String, doc: RemoteSyncDocument) {
        typeMap(uid, doc.entityType)[doc.id] = doc
        changeEvents.tryEmit(Unit)
    }

    fun documentCount(uid: String, entityType: String, includeDeleted: Boolean = false): Int =
        documents(uid, entityType, includeDeleted).size

    override suspend fun writeDocument(uid: String, request: RemoteWriteRequest): RemoteWriteResult {
        writeCalls++
        permanentFailure?.let { throw it }
        if (permanentFailureFor?.invoke(request) == true) {
            throw CloudPermanentException("Rejected by test rules")
        }
        if (transientFailures > 0) {
            transientFailures--
            throw CloudTransientException("Simulated offline")
        }
        val result = applyWrite(uid, request)
        if (applyThenThrowTransientOnce) {
            applyThenThrowTransientOnce = false
            throw CloudTransientException("Simulated lost response")
        }
        return result
    }

    private fun applyWrite(uid: String, request: RemoteWriteRequest): RemoteWriteResult {
        val type = typeMap(uid, request.entityType)
        val existing = type[request.syncId]
        if (existing == null) {
            if (request.deleted) return RemoteWriteResult.Applied(null)
            if (request.expectedRemoteRevision != 0L) {
                return RemoteWriteResult.Conflict(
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
                        serverUpdatedAtMs = nextServerTime(),
                        contentHash = SyncEntityMapper.contentHash(true, "{}"),
                        schemaVersion = request.schemaVersion,
                        deviceId = request.deviceId,
                    ),
                )
            }
            val doc = request.toDocument(uid, revision = 1L, serverTime = nextServerTime())
            type[request.syncId] = doc
            changeEvents.tryEmit(Unit)
            return RemoteWriteResult.Applied(doc)
        }
        if (existing.contentHash == request.contentHash && existing.deleted == request.deleted) {
            return RemoteWriteResult.Applied(existing)
        }
        if (existing.revision != request.expectedRemoteRevision) {
            return RemoteWriteResult.Conflict(existing)
        }
        val doc = request.toDocument(
            uid,
            revision = existing.revision + 1,
            serverTime = nextServerTime(),
        )
        type[request.syncId] = doc
        changeEvents.tryEmit(Unit)
        return RemoteWriteResult.Applied(doc)
    }

    private fun RemoteWriteRequest.toDocument(
        uid: String,
        revision: Long,
        serverTime: Long,
    ): RemoteSyncDocument {
        val canonical = if (deleted) "{}" else SyncEntityMapper.canonicalJsonFromJson(payloadJson)
        return RemoteSyncDocument(
            id = syncId,
            entityType = entityType,
            ownerUid = uid,
            payloadJson = canonical,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis,
            createdBy = createdBy,
            lastModifiedBy = lastModifiedBy,
            deleted = deleted,
            deletedAtMillis = if (deleted) updatedAtMillis else null,
            revision = revision,
            serverUpdatedAtMs = serverTime,
            contentHash = contentHash,
            schemaVersion = schemaVersion,
            deviceId = deviceId,
        )
    }

    override suspend fun fetchAll(uid: String, entityType: String): List<RemoteSyncDocument> {
        if (fetchFailures > 0) {
            fetchFailures--
            throw CloudTransientException("Simulated offline fetch")
        }
        return typeMap(uid, entityType).values.filter { it.ownerUid == uid }
    }

    override suspend fun fetchChangesSince(
        uid: String,
        entityType: String,
        sinceServerMs: Long,
    ): List<RemoteSyncDocument> {
        if (fetchFailures > 0) {
            fetchFailures--
            throw CloudTransientException("Simulated offline fetch")
        }
        return typeMap(uid, entityType).values
            .filter { it.ownerUid == uid && it.serverUpdatedAtMs > sinceServerMs }
    }

    override suspend fun countDocuments(uid: String): Int {
        var total = 0
        for (type in SyncEntityTypes.USER_COLLECTIONS) {
            total += documents(uid, type).size
        }
        return total
    }

    override suspend fun deleteAllForAccount(uid: String): Int {
        var deleted = 0
        for (type in SyncEntityTypes.ALL) {
            deleted += typeMap(uid, type).size
            typeMap(uid, type).clear()
        }
        return deleted
    }

    override fun observeChanges(uid: String, sinceServerMs: Long): Flow<Unit> =
        if (sinceServerMs <= 0L) emptyFlow() else changeEvents
}

class InMemorySharingStore : SharingStore {
    private val vehicles = LinkedHashMap<Pair<String, String>, SharedVehicleEntity>()
    private val members = LinkedHashMap<String, LinkedHashMap<String, SharedMemberEntity>>()
    private val invitations = LinkedHashMap<String, LinkedHashMap<String, SharedInvitationEntity>>()
    private val cursors = LinkedHashMap<Pair<String, String>, Pair<Long, String?>>()

    private val vehiclesFlow = MutableStateFlow<List<SharedVehicleEntity>>(emptyList())
    private val membersFlow = MutableStateFlow<List<SharedMemberEntity>>(emptyList())
    private val invitationsFlow = MutableStateFlow<List<SharedInvitationEntity>>(emptyList())

    private fun refresh() {
        vehiclesFlow.value = vehicles.values.toList()
        membersFlow.value = members.values.flatMap { it.values }
        invitationsFlow.value = invitations.values.flatMap { it.values }
    }

    override fun observeSharedVehicles(): Flow<List<SharedVehicleEntity>> = vehiclesFlow
    override fun observeMembers(): Flow<List<SharedMemberEntity>> = membersFlow
    override fun observeInvitations(): Flow<List<SharedInvitationEntity>> = invitationsFlow

    override suspend fun sharedVehiclesFor(uid: String): List<SharedVehicleEntity> =
        vehicles.values.filter { it.memberUid == uid }

    override suspend fun sharedVehicle(vehicleSyncId: String, uid: String): SharedVehicleEntity? =
        vehicles[vehicleSyncId to uid]

    override suspend fun saveSharedVehicle(vehicle: SharedVehicleEntity) {
        vehicles[vehicle.vehicleSyncId to vehicle.memberUid] = vehicle
        refresh()
    }

    override suspend fun deleteSharedVehicle(vehicleSyncId: String, uid: String) {
        vehicles.remove(vehicleSyncId to uid)
        refresh()
    }

    override suspend fun members(vehicleSyncId: String): List<SharedMemberEntity> =
        members[vehicleSyncId]?.values?.toList().orEmpty()

    override suspend fun replaceMembers(vehicleSyncId: String, members: List<SharedMemberEntity>) {
        this.members[vehicleSyncId] = LinkedHashMap<String, SharedMemberEntity>().also { map ->
            members.forEach { map[it.uid] = it }
        }
        refresh()
    }

    override suspend fun invitations(vehicleSyncId: String): List<SharedInvitationEntity> =
        invitations[vehicleSyncId]?.values?.toList().orEmpty()

    override suspend fun replaceInvitations(
        vehicleSyncId: String,
        invitations: List<SharedInvitationEntity>,
    ) {
        this.invitations[vehicleSyncId] = LinkedHashMap<String, SharedInvitationEntity>().also { map ->
            invitations.forEach { map[it.token] = it }
        }
        refresh()
    }

    override suspend fun saveInvitation(invitation: SharedInvitationEntity) {
        invitations.getOrPut(invitation.vehicleSyncId) { LinkedHashMap() }[invitation.token] = invitation
        refresh()
    }

    override suspend fun cursor(vehicleSyncId: String, entityType: String): Long =
        cursors[vehicleSyncId to entityType]?.first ?: 0L

    override suspend fun setCursor(
        vehicleSyncId: String,
        entityType: String,
        millis: Long,
        error: String?,
    ) {
        cursors[vehicleSyncId to entityType] = millis to error
    }

    override suspend fun clearCursors(vehicleSyncId: String) {
        cursors.keys.removeAll { it.first == vehicleSyncId }
    }
}

class FakeSyncSettings : SyncSettingsStore {
    val enabledFlow = MutableStateFlow(true)
    private val ready = mutableMapOf<String, Boolean>()
    private val lastSync = mutableMapOf<String, Long>()
    private val cursors = mutableMapOf<Pair<String, String>, Long>()

    override val enabled: Flow<Boolean> = enabledFlow

    override suspend fun isEnabled(): Boolean = enabledFlow.value

    override suspend fun setEnabled(value: Boolean) {
        enabledFlow.value = value
    }

    override suspend fun isReady(uid: String): Boolean = ready[uid] ?: false

    override suspend fun setReady(uid: String, ready: Boolean) {
        if (ready) this.ready[uid] = true else this.ready.remove(uid)
    }

    override suspend fun lastSyncAt(uid: String): Long? = lastSync[uid]

    override suspend fun setLastSyncAt(uid: String, millis: Long) {
        lastSync[uid] = millis
    }

    override suspend fun cursor(uid: String, entityType: String): Long =
        cursors[uid to entityType] ?: 0L

    override suspend fun setCursor(uid: String, entityType: String, millis: Long) {
        cursors[uid to entityType] = millis
    }

    fun markReady(uid: String) {
        ready[uid] = true
    }
}
