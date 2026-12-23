package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.CalibrationPoint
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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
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
    val schedules = LinkedHashMap<String, MaintenanceSchedule>()
    var settings: SettingsEntity? = SettingsEntity()

    private val metadata = LinkedHashMap<String, SyncRecord>()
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

    fun addUsage(
        usage: UsageEntry,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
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

    fun addMaintenance(
        entry: MaintenanceEntry,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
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
            createdBy = owner,
            lastModifiedBy = owner,
            syncState = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
            schemaVersion = SyncEntityMapper.SCHEMA_VERSION,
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

    fun addReserve(
        event: ReserveEvent,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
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

    fun addSchedule(
        schedule: MaintenanceSchedule,
        syncId: String = UUID.randomUUID().toString(),
        owner: String? = null,
        state: String = if (owner != null) SyncStates.PENDING else SyncStates.LOCAL,
        remoteRevision: Long = 0L,
        basePayloadJson: String? = null,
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
        upsertMeta(
            existing.copy(
                updatedAt = tick(),
                syncState = if (existing.ownerUid != null) SyncStates.PENDING else SyncStates.LOCAL,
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
        schedules.remove(id)
        changed()
    }

    private fun markDeleted(existing: SyncRecord, now: Long) {
        val owner = existing.ownerUid
        if (owner == null) {
            metadata.remove(existing.syncId)
            changed()
        } else {
            upsertMeta(
                existing.copy(
                    updatedAt = now,
                    lastModifiedBy = owner,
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
        allRecords().count { !it.deleted && it.payloadJson != null && (it.ownerUid == null || it.ownerUid == uid) }

    override suspend fun unownedLocalRecords(): List<LocalSyncRecord> =
        allRecords().filter { it.ownerUid == null && !it.deleted && it.payloadJson != null }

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
                schedules.remove(localId)
            }

            SyncEntityTypes.USAGE -> usages.remove(localId)
            SyncEntityTypes.MAINTENANCE -> maintenance.remove(localId)
            SyncEntityTypes.SCHEDULE -> schedules.remove(localId)
            SyncEntityTypes.PRICE -> prices.remove(localId)
            SyncEntityTypes.CALIBRATION -> calibrations.remove(localId)
            SyncEntityTypes.RESERVE -> reserves.remove(localId)
            SyncEntityTypes.SETTINGS -> Unit
            else -> Unit
        }
    }

    override suspend fun detachOwner(uid: String) {
        val toRemove = metadata.values.filter { it.ownerUid == uid && it.deleted }.map { it.syncId }
        toRemove.forEach { metadata.remove(it) }
        metadata.values.filter { it.ownerUid == uid && !it.deleted }.forEach { record ->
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
        for (type in SyncEntityTypes.ALL) {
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
