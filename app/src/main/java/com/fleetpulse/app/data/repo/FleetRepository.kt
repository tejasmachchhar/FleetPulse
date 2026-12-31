package com.fleetpulse.app.data.repo

import androidx.room.withTransaction
import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.DEFAULT_BATTERY_GENERATION
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FleetDatabase
import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.MaintenanceSchedule
import com.fleetpulse.app.data.db.MetaEntity
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.SharedMembershipStatus
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.sync.SyncRestorePlanner
import com.fleetpulse.app.data.sync.SyncVisibility
import com.fleetpulse.app.data.sync.SyncWriteHook
import com.fleetpulse.app.domain.AdaptiveCalibration
import com.fleetpulse.app.domain.BatteryGenerations
import com.fleetpulse.app.domain.EngineState
import com.fleetpulse.app.domain.SampleData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FleetRepository(
    private val db: FleetDatabase,
    private val syncHook: SyncWriteHook? = null,
    /**
     * UID currently signed in; null in guest mode. While non-null, rows owned
     * by a different account are hidden from flows/snapshots (never deleted).
     * The singleton settings row stays a device-level configuration row.
     */
    private val visibleOwnerUid: StateFlow<String?> = MutableStateFlow(null),
) {

    private fun visibleSharedIds(
        ownerUid: String?,
        memberships: List<com.fleetpulse.app.data.db.SharedVehicleEntity>,
    ): Set<String> = if (ownerUid == null) {
        emptySet()
    } else {
        memberships.asSequence()
            .filter { it.memberUid == ownerUid }
            .map { it.vehicleSyncId }
            .toSet()
    }

    private fun <T> Flow<List<T>>.visibleAs(
        entityType: String,
        localIdOf: (T) -> String,
    ): Flow<List<T>> = combine(
        this,
        db.syncDao().observeAll(),
        db.sharedVehicleDao().observeAll(),
        visibleOwnerUid,
    ) { rows, metadata, memberships, ownerUid ->
        if (ownerUid == null) return@combine rows
        val byLocalId = metadata.asSequence()
            .filter { it.entityType == entityType }
            .associateBy { it.localId }
        val sharedIds = visibleSharedIds(ownerUid, memberships)
        rows.filter { row ->
            SyncVisibility.isVisible(ownerUid, byLocalId[localIdOf(row)], sharedIds)
        }
    }

    val vehicles: Flow<List<Vehicle>> =
        db.vehicleDao().observeAll().visibleAs(SyncEntityTypes.VEHICLE) { it.id }
    val usageEntries: Flow<List<UsageEntry>> =
        db.usageDao().observeAll().visibleAs(SyncEntityTypes.USAGE) { it.id }
    val maintenanceEntries: Flow<List<MaintenanceEntry>> =
        db.maintenanceDao().observeAll().visibleAs(SyncEntityTypes.MAINTENANCE) { it.id }
    val priceHistory: Flow<List<PriceEntry>> =
        db.priceDao().observeAll().visibleAs(SyncEntityTypes.PRICE) { it.id }
    val calibration: Flow<List<CalibrationPoint>> =
        db.calibrationDao().observeAll().visibleAs(SyncEntityTypes.CALIBRATION) { it.id }
    val reserveEvents: Flow<List<ReserveEvent>> =
        db.reserveEventDao().observeAll().visibleAs(SyncEntityTypes.RESERVE) { it.id }
    val batteryReplacements: Flow<List<BatteryReplacement>> =
        db.batteryReplacementDao().observeAll().visibleAs(SyncEntityTypes.BATTERY_REPLACEMENTS) { it.id }
    val maintenanceSchedules: Flow<List<MaintenanceSchedule>> =
        db.maintenanceScheduleDao().observeAll().visibleAs(SyncEntityTypes.SCHEDULE) { it.vehicleId }
    val settings: Flow<SettingsEntity> = db.settingsDao().observe().map { it ?: SettingsEntity() }

    /**
     * Sync metadata visible to the current account. Shared rows keep
     * `ownerUid = current member uid` locally, so they stay visible while
     * another account's private rows remain hidden.
     */
    val syncRecords: Flow<List<SyncRecord>> =
        combine(
            db.syncDao().observeAll(),
            db.sharedVehicleDao().observeAll(),
            visibleOwnerUid,
        ) { records, memberships, ownerUid ->
            if (ownerUid == null) {
                records
            } else {
                val sharedIds = visibleSharedIds(ownerUid, memberships)
                records.filter {
                    it.entityType == SyncEntityTypes.SETTINGS ||
                        SyncVisibility.isVisible(ownerUid, it, sharedIds)
                }
            }
        }

    private data class CoreData(
        val vehicles: List<Vehicle>,
        val usage: List<UsageEntry>,
        val maintenance: List<MaintenanceEntry>,
        val reserve: List<ReserveEvent>,
        val schedules: List<MaintenanceSchedule>,
    )

    private data class ConfigData(
        val prices: List<PriceEntry>,
        val calibration: List<CalibrationPoint>,
        val settings: SettingsEntity,
        val replacements: List<BatteryReplacement>,
    )

    val state: Flow<EngineState> = combine(
        combine(vehicles, usageEntries, maintenanceEntries, reserveEvents, maintenanceSchedules) { v, u, m, r, s ->
            CoreData(v, u, m, r, s)
        },
        combine(priceHistory, calibration, settings, batteryReplacements) { p, c, s, r ->
            ConfigData(p, c, s, r)
        },
    ) { core, config ->
        EngineState(
            vehicles = core.vehicles,
            usageEntries = core.usage,
            maintenanceEntries = core.maintenance,
            reserveEvents = core.reserve,
            maintenanceSchedules = core.schedules,
            priceHistory = config.prices,
            calibration = config.calibration,
            settings = config.settings,
            batteryReplacements = config.replacements,
        )
    }

    private suspend fun saved(entityType: String, localId: String, now: Long, isSample: Boolean = false) {
        if (!isSample) syncHook?.onSaved(entityType, localId, now)
    }

    private suspend fun deleted(entityType: String, localId: String, now: Long) {
        syncHook?.onDeleted(entityType, localId, now)
    }

    suspend fun ensureSettings(default: SettingsEntity = SettingsEntity()) {
        db.withTransaction {
            if (db.settingsDao().get() == null) {
                val now = System.currentTimeMillis()
                db.settingsDao().upsert(default)
                saved(SyncEntityTypes.SETTINGS, SyncEntityTypes.SETTINGS_LOCAL_ID, now)
            }
        }
    }

    suspend fun saveSettings(settings: SettingsEntity) = db.withTransaction {
        db.settingsDao().upsert(settings)
        saved(SyncEntityTypes.SETTINGS, SyncEntityTypes.SETTINGS_LOCAL_ID, System.currentTimeMillis())
    }

    // Vehicles -----------------------------------------------------------
    suspend fun saveVehicle(vehicle: Vehicle) = db.withTransaction {
        db.vehicleDao().upsert(vehicle)
        saved(SyncEntityTypes.VEHICLE, vehicle.id, System.currentTimeMillis(), vehicle.isSample)
    }

    suspend fun setVehicleArchived(id: String, archived: Boolean) = db.withTransaction {
        db.vehicleDao().setArchived(id, archived)
        val vehicle = db.vehicleDao().getById(id)
        if (vehicle != null) {
            saved(SyncEntityTypes.VEHICLE, id, System.currentTimeMillis(), vehicle.isSample)
        }
    }

    suspend fun deleteVehicle(id: String) = db.withTransaction {
        val sharedId = db.syncDao().getForLocal(SyncEntityTypes.VEHICLE, id)?.sharedVehicleId
        if (sharedId != null) {
            val activeUid = visibleOwnerUid.value
            val memberships = db.sharedVehicleDao().getForVehicle(sharedId)
            val blocked = memberships.any {
                it.status == SharedMembershipStatus.ACTIVE ||
                    ((it.status == SharedMembershipStatus.REVOKED ||
                        it.status == SharedMembershipStatus.UNVERIFIED) &&
                        (activeUid == null || it.memberUid == activeUid))
            }
            if (blocked) {
                throw IllegalStateException("Stop sharing this vehicle before deleting it.")
            }
        }
        val now = System.currentTimeMillis()
        syncHook?.onVehicleDeleting(id, now)
        db.vehicleDao().deleteById(id)
    }

    suspend fun vehicleCount(): Int = db.vehicleDao().count()

    // Usage --------------------------------------------------------------
    suspend fun saveUsage(entry: UsageEntry) = db.withTransaction {
        val existing = db.usageDao().getAll().firstOrNull { it.id == entry.id }
        val activeGen = activeGeneration(entry.vehicleId)
        val stamped = if (existing == null &&
            activeGen > DEFAULT_BATTERY_GENERATION &&
            entry.batteryGeneration <= DEFAULT_BATTERY_GENERATION
        ) {
            entry.copy(batteryGeneration = activeGen)
        } else {
            entry
        }
        db.usageDao().upsert(stamped)
        saved(SyncEntityTypes.USAGE, stamped.id, System.currentTimeMillis(), stamped.isSample)
    }

    /**
     * Recomputes the latest confirmed full-charge voltage observation from the
     * vehicle's non-sample usage log and stores it on the vehicle row.
     *
     * Only the vehicle owner path calls this for shared vehicles; shared
     * editors' synced logs remain available to the status UI, which derives
     * observations from usage entries without writing owner-only metadata.
     */
    suspend fun refreshFullChargeObservation(
        vehicleId: String,
        now: Long = System.currentTimeMillis(),
    ) = db.withTransaction {
        val vehicle = db.vehicleDao().getById(vehicleId) ?: return@withTransaction
        val activeGen = activeGeneration(vehicle)
        val latest = db.usageDao().getAll()
            .asSequence()
            .filter {
                it.vehicleId == vehicleId &&
                    BatteryGenerations.normalize(it.batteryGeneration) == activeGen &&
                    !it.isSample &&
                    it.fillType == FILL_FULL_CHARGE &&
                    it.voltsAfter?.let { v -> v.isFinite() && v > 0.0 } == true
            }
            .maxWithOrNull(
                compareBy<UsageEntry> { it.createdAt }.thenBy { it.date }.thenBy { it.id },
            )
        val voltage = latest?.voltsAfter
        val observedAt = when {
            latest == null -> null
            latest.createdAt > 0L -> latest.createdAt
            else -> now
        }
        if (vehicle.lastObservedFullChargeVoltage == voltage &&
            vehicle.lastObservedFullChargeAt == observedAt
        ) {
            return@withTransaction
        }
        db.vehicleDao().upsert(
            vehicle.copy(
                lastObservedFullChargeVoltage = voltage,
                lastObservedFullChargeAt = observedAt,
            ),
        )
        saved(SyncEntityTypes.VEHICLE, vehicleId, now, vehicle.isSample)
    }

    /**
     * Appends a whole import in one transaction. Existing rows are never
     * touched; a partial write cannot happen because either every entry in
     * this list is stored or the transaction rolls back.
     */
    suspend fun appendUsage(entries: List<UsageEntry>) {
        if (entries.isEmpty()) return
        db.withTransaction {
            val now = System.currentTimeMillis()
            db.usageDao().upsertAll(entries)
            entries.forEach { saved(SyncEntityTypes.USAGE, it.id, now, it.isSample) }
        }
    }

    suspend fun deleteUsage(id: String) = db.withTransaction {
        deleted(SyncEntityTypes.USAGE, id, System.currentTimeMillis())
        db.usageDao().deleteById(id)
    }

    suspend fun sampleUsageCount(): Int = db.usageDao().sampleCount()

    // Maintenance --------------------------------------------------------
    suspend fun saveMaintenance(entry: MaintenanceEntry) = db.withTransaction {
        db.maintenanceDao().upsert(entry)
        saved(SyncEntityTypes.MAINTENANCE, entry.id, System.currentTimeMillis(), entry.isSample)
    }

    suspend fun deleteMaintenance(id: String) = db.withTransaction {
        deleted(SyncEntityTypes.MAINTENANCE, id, System.currentTimeMillis())
        db.maintenanceDao().deleteById(id)
    }

    // Service schedules --------------------------------------------------
    suspend fun saveMaintenanceSchedule(schedule: MaintenanceSchedule) =
        db.withTransaction {
            db.maintenanceScheduleDao().upsert(schedule)
            saved(SyncEntityTypes.SCHEDULE, schedule.vehicleId, System.currentTimeMillis())
        }

    suspend fun deleteMaintenanceSchedule(vehicleId: String) =
        db.withTransaction {
            deleted(SyncEntityTypes.SCHEDULE, vehicleId, System.currentTimeMillis())
            db.maintenanceScheduleDao().deleteForVehicle(vehicleId)
        }

    // Prices -------------------------------------------------------------
    suspend fun savePrice(entry: PriceEntry) = db.withTransaction {
        db.priceDao().upsert(entry)
        saved(SyncEntityTypes.PRICE, entry.id, System.currentTimeMillis(), entry.isSample)
    }

    suspend fun deletePrice(id: String) = db.withTransaction {
        deleted(SyncEntityTypes.PRICE, id, System.currentTimeMillis())
        db.priceDao().deleteById(id)
    }

    // Battery replacements (Milestone 8) --------------------------------
    private suspend fun activeGeneration(vehicleId: String): Int {
        val vehicle = db.vehicleDao().getById(vehicleId) ?: return DEFAULT_BATTERY_GENERATION
        val replacements = db.batteryReplacementDao().getAll().filter { it.vehicleId == vehicleId }
        return BatteryGenerations.activeGeneration(vehicle, replacements)
    }

    private fun activeGeneration(vehicle: Vehicle): Int =
        BatteryGenerations.normalize(vehicle.currentBatteryGeneration)

    /**
     * Records a battery replacement and starts the next battery generation.
     * Historical usage/calibration rows keep their existing generation; only
     * active-baseline metadata on the vehicle is reset for the new battery.
     */
    suspend fun saveBatteryReplacement(replacement: BatteryReplacement) = db.withTransaction {
        val now = System.currentTimeMillis()
        val vehicle = db.vehicleDao().getById(replacement.vehicleId)
            ?: throw IllegalArgumentException("Choose an existing vehicle for this replacement.")
        val existing = db.batteryReplacementDao().getById(replacement.id)
        val others = db.batteryReplacementDao().getAll()
            .filter { it.vehicleId == replacement.vehicleId && it.id != replacement.id }
        val nextGeneration = if (existing != null) {
            existing.generation
        } else {
            maxOf(
                BatteryGenerations.activeGeneration(vehicle, others),
                others.maxOfOrNull { it.generation } ?: DEFAULT_BATTERY_GENERATION,
            ) + 1
        }
        val stamped = replacement.copy(
            isSample = false,
            generation = nextGeneration,
            createdAt = existing?.createdAt?.takeIf { it > 0L }
                ?: replacement.createdAt.takeIf { it > 0L }
                ?: now,
        )
        BatteryGenerations.validateReplacement(stamped)?.let {
            throw IllegalArgumentException(it)
        }
        db.batteryReplacementDao().upsert(stamped)
        saved(SyncEntityTypes.BATTERY_REPLACEMENTS, stamped.id, now, stamped.isSample)

        val isCurrentGeneration = stamped.generation >= BatteryGenerations.activeGeneration(vehicle, others)
        if (existing == null || isCurrentGeneration) {
            val baselineChanged = existing == null ||
                existing.baselineFullChargeVoltage != stamped.baselineFullChargeVoltage
            val updatedVehicle = vehicle.copy(
                currentBatteryGeneration = maxOf(
                    BatteryGenerations.normalize(vehicle.currentBatteryGeneration),
                    stamped.generation,
                ),
                batteryCapacity = stamped.newCapacityKwh ?: vehicle.batteryCapacity,
                originalFullChargeVoltage = if (existing == null || baselineChanged) {
                    stamped.baselineFullChargeVoltage
                } else {
                    vehicle.originalFullChargeVoltage
                },
                lastObservedFullChargeVoltage = if (existing == null || baselineChanged) {
                    null
                } else {
                    vehicle.lastObservedFullChargeVoltage
                },
                lastObservedFullChargeAt = if (existing == null || baselineChanged) {
                    null
                } else {
                    vehicle.lastObservedFullChargeAt
                },
                calibrationRevision = if (existing == null || baselineChanged) {
                    vehicle.calibrationRevision + 1
                } else {
                    vehicle.calibrationRevision
                },
                calibrationUpdatedAt = if (existing == null || baselineChanged) {
                    now
                } else {
                    vehicle.calibrationUpdatedAt
                },
            )
            db.vehicleDao().upsert(updatedVehicle)
            saved(SyncEntityTypes.VEHICLE, vehicle.id, now, vehicle.isSample)
        }
    }

    suspend fun deleteBatteryReplacement(id: String) = db.withTransaction {
        val now = System.currentTimeMillis()
        val existing = db.batteryReplacementDao().getById(id) ?: return@withTransaction
        val vehicle = db.vehicleDao().getById(existing.vehicleId)
        deleted(SyncEntityTypes.BATTERY_REPLACEMENTS, id, now)
        db.batteryReplacementDao().deleteById(id)
        if (vehicle != null) {
            val remaining = db.batteryReplacementDao().getAll()
                .filter { it.vehicleId == existing.vehicleId }
            val active = maxOf(
                DEFAULT_BATTERY_GENERATION,
                remaining.maxOfOrNull { it.generation } ?: DEFAULT_BATTERY_GENERATION,
            )
            val latest = remaining.maxByOrNull { it.generation }
            val baselineChanged = vehicle.currentBatteryGeneration != active ||
                (existing.generation == vehicle.currentBatteryGeneration &&
                    existing.baselineFullChargeVoltage != latest?.baselineFullChargeVoltage)
            val updatedVehicle = vehicle.copy(
                currentBatteryGeneration = active,
                batteryCapacity = latest?.newCapacityKwh
                    ?: existing.previousCapacityKwh
                    ?: vehicle.batteryCapacity,
                originalFullChargeVoltage = latest?.baselineFullChargeVoltage,
                lastObservedFullChargeVoltage = if (baselineChanged) null else vehicle.lastObservedFullChargeVoltage,
                lastObservedFullChargeAt = if (baselineChanged) null else vehicle.lastObservedFullChargeAt,
                calibrationRevision = if (baselineChanged) {
                    vehicle.calibrationRevision + 1
                } else {
                    vehicle.calibrationRevision
                },
                calibrationUpdatedAt = if (baselineChanged) now else vehicle.calibrationUpdatedAt,
            )
            db.vehicleDao().upsert(updatedVehicle)
            saved(SyncEntityTypes.VEHICLE, vehicle.id, now, vehicle.isSample)
        }
    }

    // Calibration --------------------------------------------------------
    suspend fun saveCalibration(point: CalibrationPoint) = db.withTransaction {
        val now = System.currentTimeMillis()
        val vehicle = db.vehicleDao().getById(point.vehicleId)
        val activeGen = vehicle?.let { activeGeneration(it) } ?: DEFAULT_BATTERY_GENERATION
        val existing = db.calibrationDao().getAll().firstOrNull { it.id == point.id }
        val generation = existing?.batteryGeneration ?: run {
            val requested = BatteryGenerations.normalize(point.batteryGeneration)
            if (requested > DEFAULT_BATTERY_GENERATION) requested else activeGen
        }
        val stamped = point.copy(batteryGeneration = generation)
        val before = db.calibrationDao().getAll().filter {
            it.vehicleId == stamped.vehicleId &&
                BatteryGenerations.normalize(it.batteryGeneration) == generation
        }
        val previousTop = before.maxByOrNull { it.voltage }?.voltage
        db.calibrationDao().upsert(stamped)
        saved(SyncEntityTypes.CALIBRATION, stamped.id, now, stamped.isSample)
        val points = db.calibrationDao().getAll().filter {
            it.vehicleId == stamped.vehicleId &&
                BatteryGenerations.normalize(it.batteryGeneration) == generation
        }
        updateCalibrationMetadata(
            stamped.vehicleId, points, now, adaptive = false,
            previousFullVoltage = previousTop, batteryGeneration = generation,
        )
    }

    suspend fun saveCalibrationBatch(points: List<CalibrationPoint>) = db.withTransaction {
        val now = System.currentTimeMillis()
        val existingById = db.calibrationDao().getAll().associateBy { it.id }
        val vehiclesById = db.vehicleDao().getAll().associateBy { it.id }
        val stampedPoints = points.map { point ->
            val existing = existingById[point.id]
            val activeGen = vehiclesById[point.vehicleId]?.let { activeGeneration(it) }
                ?: DEFAULT_BATTERY_GENERATION
            val requested = BatteryGenerations.normalize(point.batteryGeneration)
            val generation = existing?.batteryGeneration ?: if (requested > DEFAULT_BATTERY_GENERATION) {
                requested
            } else {
                activeGen
            }
            point.copy(batteryGeneration = generation)
        }
        val previousTops = db.calibrationDao().getAll()
            .groupBy { it.vehicleId to BatteryGenerations.normalize(it.batteryGeneration) }
            .mapValues { (_, pts) -> pts.maxByOrNull { it.voltage }?.voltage }
        db.calibrationDao().upsertAll(stampedPoints)
        stampedPoints.forEach { saved(SyncEntityTypes.CALIBRATION, it.id, now, it.isSample) }
        stampedPoints.map { it.vehicleId to BatteryGenerations.normalize(it.batteryGeneration) }
            .distinct()
            .forEach { (vehicleId, generation) ->
                val all = db.calibrationDao().getAll().filter {
                    it.vehicleId == vehicleId &&
                        BatteryGenerations.normalize(it.batteryGeneration) == generation
                }
                updateCalibrationMetadata(
                    vehicleId, all, now, adaptive = false,
                    previousFullVoltage = previousTops[vehicleId to generation],
                    batteryGeneration = generation,
                )
            }
    }

    suspend fun deleteCalibration(id: String) = db.withTransaction {
        val now = System.currentTimeMillis()
        val before = db.calibrationDao().getAll()
        val point = before.firstOrNull { it.id == id }
        val generation = point?.let { BatteryGenerations.normalize(it.batteryGeneration) }
            ?: DEFAULT_BATTERY_GENERATION
        val previousTop = point?.let { p ->
            before.filter {
                it.vehicleId == p.vehicleId &&
                    BatteryGenerations.normalize(it.batteryGeneration) == generation
            }.maxByOrNull { it.voltage }?.voltage
        }
        deleted(SyncEntityTypes.CALIBRATION, id, now)
        db.calibrationDao().deleteById(id)
        if (point != null) {
            val remaining = db.calibrationDao().getAll().filter {
                it.vehicleId == point.vehicleId &&
                    BatteryGenerations.normalize(it.batteryGeneration) == generation
            }
            updateCalibrationMetadata(
                point.vehicleId, remaining, now, adaptive = false,
                previousFullVoltage = previousTop, batteryGeneration = generation,
            )
        }
    }

    /**
     * Replaces one battery generation's whole curve in one transaction, so an
     * interrupted template apply or import can never leave a half-copied curve.
     * Curves for other battery generations are preserved untouched.
     */
    suspend fun replaceCalibration(
        vehicleId: String,
        points: List<CalibrationPoint>,
        adaptive: Boolean = false,
        batteryGeneration: Int? = null,
    ) = db.withTransaction {
        val now = System.currentTimeMillis()
        val vehicle = db.vehicleDao().getById(vehicleId)
        val activeGen = vehicle?.let { activeGeneration(it) } ?: DEFAULT_BATTERY_GENERATION
        val requested = batteryGeneration?.let { BatteryGenerations.normalize(it) }
            ?: points.map { BatteryGenerations.normalize(it.batteryGeneration) }
                .filter { it > DEFAULT_BATTERY_GENERATION }
                .maxOrNull()
            ?: activeGen
        val generation = if (requested > DEFAULT_BATTERY_GENERATION) requested else activeGen
        val stampedPoints = points.map { point ->
            val pointGen = BatteryGenerations.normalize(point.batteryGeneration)
            point.copy(
                vehicleId = vehicleId,
                batteryGeneration = if (pointGen > DEFAULT_BATTERY_GENERATION) pointGen else generation,
            )
        }
        val allBefore = db.calibrationDao().getAll()
        val oldPoints = allBefore.filter {
            it.vehicleId == vehicleId &&
                BatteryGenerations.normalize(it.batteryGeneration) == generation
        }
        val oldIds = oldPoints.map { it.id }.toSet()
        val previousTop = oldPoints.maxByOrNull { it.voltage }?.voltage
        val newIds = stampedPoints.map { it.id }.toSet()
        db.calibrationDao().deleteForVehicleGeneration(vehicleId, generation)
        db.calibrationDao().upsertAll(stampedPoints)
        oldIds.filter { it !in newIds }.forEach { deleted(SyncEntityTypes.CALIBRATION, it, now) }
        stampedPoints.forEach { saved(SyncEntityTypes.CALIBRATION, it.id, now, it.isSample) }
        updateCalibrationMetadata(
            vehicleId, stampedPoints, now, adaptive, previousTop,
            batteryGeneration = generation,
        )
    }

    suspend fun clearCalibration(vehicleId: String, batteryGeneration: Int? = null) =
        db.withTransaction {
            val now = System.currentTimeMillis()
            val activeGen = activeGeneration(vehicleId)
            val generation = batteryGeneration?.let { BatteryGenerations.normalize(it) } ?: activeGen
            val before = db.calibrationDao().getAll().filter {
                it.vehicleId == vehicleId &&
                    BatteryGenerations.normalize(it.batteryGeneration) == generation
            }
            val previousTop = before.maxByOrNull { it.voltage }?.voltage
            val oldIds = before.map { it.id }
            db.calibrationDao().deleteForVehicleGeneration(vehicleId, generation)
            oldIds.forEach { deleted(SyncEntityTypes.CALIBRATION, it, now) }
            updateCalibrationMetadata(
                vehicleId, emptyList(), now, adaptive = false,
                previousFullVoltage = previousTop, batteryGeneration = generation,
            )
        }

    private suspend fun updateCalibrationMetadata(
        vehicleId: String,
        newPoints: List<CalibrationPoint>,
        now: Long,
        adaptive: Boolean,
        previousFullVoltage: Double? = null,
        batteryGeneration: Int? = null,
    ) {
        val vehicle = db.vehicleDao().getById(vehicleId) ?: return
        val activeGen = activeGeneration(vehicle)
        val generation = batteryGeneration?.let { BatteryGenerations.normalize(it) } ?: activeGen
        // Metadata describes the active battery generation only; editing a
        // historical generation's curve never rewrites the active baseline.
        if (generation != activeGen) return
        val generationPoints = newPoints.filter {
            BatteryGenerations.normalize(it.batteryGeneration) == generation
        }
        val metadata = AdaptiveCalibration.metadataAfterCalibrationChange(
            vehicle = vehicle,
            newPoints = generationPoints,
            changedAt = now,
            adaptive = adaptive,
            previousFullVoltage = previousFullVoltage,
            batteryGeneration = generation,
        )
        db.vehicleDao().upsert(
            vehicle.copy(
                originalFullChargeVoltage = metadata.originalFullChargeVoltage,
                calibrationRevision = metadata.calibrationRevision,
                calibrationUpdatedAt = metadata.calibrationUpdatedAt,
            ),
        )
        saved(SyncEntityTypes.VEHICLE, vehicleId, now, vehicle.isSample)
    }

    // Reserve events -----------------------------------------------------
    suspend fun saveReserveEvent(event: ReserveEvent) = db.withTransaction {
        db.reserveEventDao().upsert(event)
        saved(SyncEntityTypes.RESERVE, event.id, System.currentTimeMillis(), event.isSample)
    }

    suspend fun deleteReserveEvent(id: String) = db.withTransaction {
        deleted(SyncEntityTypes.RESERVE, id, System.currentTimeMillis())
        db.reserveEventDao().deleteById(id)
    }

    /**
     * Loads the reference workbook demo data. Only inserts records; existing
     * user records with the same IDs are never overwritten. Sample rows are
     * deliberately excluded from cloud sync metadata.
     */
    suspend fun loadDemoData() = db.withTransaction {
        val existingVehicles = db.vehicleDao().getAll().associateBy { it.id }.toMutableMap()
        val toInsert = SampleData.vehicles().filter { it.id !in existingVehicles }
        db.vehicleDao().upsertAll(toInsert)

        val existingUsage = db.usageDao().getAll().map { it.id }.toSet()
        db.usageDao().upsertAll(SampleData.usageEntries().filter { it.id !in existingUsage })

        val existingMaint = db.maintenanceDao().getAll().map { it.id }.toSet()
        db.maintenanceDao().upsertAll(SampleData.maintenanceEntries().filter { it.id !in existingMaint })

        val existingPrices = db.priceDao().getAll().map { it.id }.toSet()
        db.priceDao().upsertAll(SampleData.priceHistory().filter { it.id !in existingPrices })

        val existingCal = db.calibrationDao().getAll().map { it.id }.toSet()
        db.calibrationDao().upsertAll(SampleData.calibration().filter { it.id !in existingCal })

        val existingReserve = db.reserveEventDao().getAll().map { it.id }.toSet()
        db.reserveEventDao().upsertAll(SampleData.reserveEvents().filter { it.id !in existingReserve })

        if (db.settingsDao().get() == null) {
            val now = System.currentTimeMillis()
            db.settingsDao().upsert(SampleData.settings())
            saved(SyncEntityTypes.SETTINGS, SyncEntityTypes.SETTINGS_LOCAL_ID, now)
        }
    }

    /**
     * Removes only records flagged as samples. Genuine usage / service
     * records are preserved. Demo vehicles are removed only when no genuine
     * record still references them.
     */
    suspend fun removeSampleData() = db.withTransaction {
        db.usageDao().deleteSamples()
        db.maintenanceDao().deleteSamples()
        db.calibrationDao().deleteSamples()
        db.reserveEventDao().deleteSamples()
        db.batteryReplacementDao().deleteSamples()
        db.vehicleDao().deleteSampleVehiclesWithoutUserData()
        // Sample tariffs are kept while genuine usage still depends on them so
        // historical costs never change retroactively.
        if (db.usageDao().getAll().isEmpty()) {
            db.priceDao().deleteSamples()
        }
    }

    // Full backup / restore ---------------------------------------------
    private suspend fun <T> visibleSnapshot(
        entityType: String,
        rows: List<T>,
        localIdOf: (T) -> String,
    ): List<T> {
        val ownerUid = visibleOwnerUid.value ?: return rows
        val byLocalId = db.syncDao().getAll()
            .filter { it.entityType == entityType }
            .associateBy { it.localId }
        val sharedIds = visibleSharedIds(ownerUid, db.sharedVehicleDao().getForMember(ownerUid))
        return rows.filter {
            SyncVisibility.isVisible(ownerUid, byLocalId[localIdOf(it)], sharedIds)
        }
    }

    suspend fun snapshotUsage(): List<UsageEntry> =
        visibleSnapshot(SyncEntityTypes.USAGE, db.usageDao().getAll()) { it.id }
    suspend fun snapshotMaintenance(): List<MaintenanceEntry> =
        visibleSnapshot(SyncEntityTypes.MAINTENANCE, db.maintenanceDao().getAll()) { it.id }
    suspend fun snapshotPrices(): List<PriceEntry> =
        visibleSnapshot(SyncEntityTypes.PRICE, db.priceDao().getAll()) { it.id }
    suspend fun snapshotCalibration(): List<CalibrationPoint> =
        visibleSnapshot(SyncEntityTypes.CALIBRATION, db.calibrationDao().getAll()) { it.id }
    suspend fun snapshotReserveEvents(): List<ReserveEvent> =
        visibleSnapshot(SyncEntityTypes.RESERVE, db.reserveEventDao().getAll()) { it.id }
    suspend fun snapshotBatteryReplacements(): List<BatteryReplacement> =
        visibleSnapshot(SyncEntityTypes.BATTERY_REPLACEMENTS, db.batteryReplacementDao().getAll()) { it.id }
    suspend fun snapshotMaintenanceSchedules(): List<MaintenanceSchedule> =
        visibleSnapshot(SyncEntityTypes.SCHEDULE, db.maintenanceScheduleDao().getAll()) { it.vehicleId }
    suspend fun snapshotVehicles(): List<Vehicle> =
        visibleSnapshot(SyncEntityTypes.VEHICLE, db.vehicleDao().getAll()) { it.id }
    suspend fun snapshotSettings(): SettingsEntity = db.settingsDao().get() ?: SettingsEntity()
    suspend fun snapshotSyncRecords(): List<SyncRecord> {
        val ownerUid = visibleOwnerUid.value ?: return db.syncDao().getAll()
        val sharedIds = visibleSharedIds(ownerUid, db.sharedVehicleDao().getForMember(ownerUid))
        return db.syncDao().getAll().filter {
            it.entityType == SyncEntityTypes.SETTINGS ||
                SyncVisibility.isVisible(ownerUid, it, sharedIds)
        }
    }

    /**
     * Replaces the entire local dataset in a single transaction.
     *
     * When [syncRecords] came from a v8 backup, stable sync IDs and conflict
     * bases are preserved for restored rows. Rows dropped by the restore that
     * had already been synchronised are converted to tombstones so their cloud
     * copies are removed instead of resurrected later. Restored rows become
     * pending only for their own owner (or the active account if the backup had
     * no owner); another account can never upload them.
     */
    suspend fun restoreAll(
        vehicles: List<Vehicle>,
        usage: List<UsageEntry>,
        maintenance: List<MaintenanceEntry>,
        prices: List<PriceEntry>,
        calibration: List<CalibrationPoint>,
        reserveEvents: List<ReserveEvent>,
        maintenanceSchedules: List<MaintenanceSchedule>,
        settings: SettingsEntity,
        syncRecords: List<SyncRecord> = emptyList(),
        batteryReplacements: List<BatteryReplacement> = emptyList(),
    ) = db.withTransaction {
        val now = System.currentTimeMillis()
        val activeOwner = syncHook?.activeOwnerUid()

        val restoredKeys = linkedSetOf<Pair<String, String>>()
        vehicles.filter { !it.isSample }.forEach { restoredKeys += SyncEntityTypes.VEHICLE to it.id }
        usage.filter { !it.isSample }.forEach { restoredKeys += SyncEntityTypes.USAGE to it.id }
        maintenance.filter { !it.isSample }.forEach { restoredKeys += SyncEntityTypes.MAINTENANCE to it.id }
        maintenanceSchedules.forEach { restoredKeys += SyncEntityTypes.SCHEDULE to it.vehicleId }
        prices.filter { !it.isSample }.forEach { restoredKeys += SyncEntityTypes.PRICE to it.id }
        calibration.filter { !it.isSample }.forEach { restoredKeys += SyncEntityTypes.CALIBRATION to it.id }
        reserveEvents.filter { !it.isSample }.forEach { restoredKeys += SyncEntityTypes.RESERVE to it.id }
        batteryReplacements.filter { !it.isSample }.forEach {
            restoredKeys += SyncEntityTypes.BATTERY_REPLACEMENTS to it.id
        }
        restoredKeys += SyncEntityTypes.SETTINGS to SyncEntityTypes.SETTINGS_LOCAL_ID

        val plan = SyncRestorePlanner.plan(
            oldMetadata = db.syncDao().getAll(),
            restoredKeys = restoredKeys,
            suppliedRecords = syncRecords,
            activeOwnerUid = activeOwner,
            now = now,
        )

        db.usageDao().deleteAll()
        db.maintenanceDao().deleteAll()
        db.priceDao().deleteAll()
        db.calibrationDao().deleteAll()
        db.reserveEventDao().deleteAll()
        db.batteryReplacementDao().deleteAll()
        db.maintenanceScheduleDao().deleteAll()
        db.vehicleDao().deleteAll()
        db.vehicleDao().upsertAll(vehicles)
        db.usageDao().upsertAll(usage)
        db.maintenanceDao().upsertAll(maintenance)
        db.priceDao().upsertAll(prices)
        db.calibrationDao().upsertAll(calibration)
        db.reserveEventDao().upsertAll(reserveEvents)
        db.batteryReplacementDao().upsertAll(batteryReplacements)
        db.maintenanceScheduleDao().upsertAll(maintenanceSchedules)
        db.settingsDao().upsert(settings)
        db.metaDao().upsert(MetaEntity("restoredAt", now.toString()))

        db.syncDao().deleteAll()
        plan.tombstones.forEach { db.syncDao().upsert(it) }
        plan.restored.forEach { db.syncDao().upsert(it) }

        // The restore replaced the whole local dataset, so cached sharing
        // mirrors from the old dataset must not leak into the restored rows.
        // Recreate only the read-only placeholders planned for restored shared
        // rows; verified memberships and mirrors are rebuilt by the next sync.
        db.sharedVehicleDao().deleteAll()
        db.sharedMemberDao().deleteAll()
        db.sharedInvitationDao().deleteAll()
        db.sharedSyncCursorDao().deleteAll()
        plan.unverifiedSharedMemberships.forEach { db.sharedVehicleDao().upsert(it) }
    }
}
