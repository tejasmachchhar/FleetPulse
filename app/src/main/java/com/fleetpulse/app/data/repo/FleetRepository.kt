package com.fleetpulse.app.data.repo

import androidx.room.withTransaction
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FleetDatabase
import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.MaintenanceSchedule
import com.fleetpulse.app.data.db.MetaEntity
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.domain.EngineState
import com.fleetpulse.app.domain.SampleData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FleetRepository(private val db: FleetDatabase) {

    val vehicles: Flow<List<Vehicle>> = db.vehicleDao().observeAll()
    val usageEntries: Flow<List<UsageEntry>> = db.usageDao().observeAll()
    val maintenanceEntries: Flow<List<MaintenanceEntry>> = db.maintenanceDao().observeAll()
    val priceHistory: Flow<List<PriceEntry>> = db.priceDao().observeAll()
    val calibration: Flow<List<CalibrationPoint>> = db.calibrationDao().observeAll()
    val reserveEvents: Flow<List<ReserveEvent>> = db.reserveEventDao().observeAll()
    val maintenanceSchedules: Flow<List<MaintenanceSchedule>> = db.maintenanceScheduleDao().observeAll()
    val settings: Flow<SettingsEntity> = db.settingsDao().observe().map { it ?: SettingsEntity() }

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
    )

    val state: Flow<EngineState> = combine(
        combine(vehicles, usageEntries, maintenanceEntries, reserveEvents, maintenanceSchedules) { v, u, m, r, s ->
            CoreData(v, u, m, r, s)
        },
        combine(priceHistory, calibration, settings) { p, c, s -> ConfigData(p, c, s) },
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
        )
    }

    suspend fun ensureSettings(default: SettingsEntity = SettingsEntity()) {
        if (db.settingsDao().get() == null) db.settingsDao().upsert(default)
    }

    suspend fun saveSettings(settings: SettingsEntity) = db.settingsDao().upsert(settings)

    // Vehicles -----------------------------------------------------------
    suspend fun saveVehicle(vehicle: Vehicle) = db.vehicleDao().upsert(vehicle)
    suspend fun setVehicleArchived(id: String, archived: Boolean) = db.vehicleDao().setArchived(id, archived)
    suspend fun deleteVehicle(id: String) = db.withTransaction { db.vehicleDao().deleteById(id) }
    suspend fun vehicleCount(): Int = db.vehicleDao().count()

    // Usage --------------------------------------------------------------
    suspend fun saveUsage(entry: UsageEntry) = db.usageDao().upsert(entry)

    /**
     * Appends a whole import in one transaction. Existing rows are never
     * touched; a partial write cannot happen because either every entry in
     * this list is stored or the transaction rolls back.
     */
    suspend fun appendUsage(entries: List<UsageEntry>) {
        if (entries.isEmpty()) return
        db.withTransaction { db.usageDao().upsertAll(entries) }
    }

    suspend fun deleteUsage(id: String) = db.usageDao().deleteById(id)
    suspend fun sampleUsageCount(): Int = db.usageDao().sampleCount()

    // Maintenance --------------------------------------------------------
    suspend fun saveMaintenance(entry: MaintenanceEntry) = db.maintenanceDao().upsert(entry)
    suspend fun deleteMaintenance(id: String) = db.maintenanceDao().deleteById(id)

    // Service schedules --------------------------------------------------
    suspend fun saveMaintenanceSchedule(schedule: MaintenanceSchedule) =
        db.maintenanceScheduleDao().upsert(schedule)

    suspend fun deleteMaintenanceSchedule(vehicleId: String) =
        db.maintenanceScheduleDao().deleteForVehicle(vehicleId)

    // Prices -------------------------------------------------------------
    suspend fun savePrice(entry: PriceEntry) = db.priceDao().upsert(entry)
    suspend fun deletePrice(id: String) = db.priceDao().deleteById(id)

    // Calibration --------------------------------------------------------
    suspend fun saveCalibration(point: CalibrationPoint) = db.calibrationDao().upsert(point)
    suspend fun saveCalibrationBatch(points: List<CalibrationPoint>) =
        db.calibrationDao().upsertAll(points)

    suspend fun deleteCalibration(id: String) = db.calibrationDao().deleteById(id)

    /**
     * Replaces a vehicle's whole curve in one transaction, so an interrupted
     * template apply or import can never leave a half-copied curve.
     */
    suspend fun replaceCalibration(vehicleId: String, points: List<CalibrationPoint>) =
        db.withTransaction {
            db.calibrationDao().deleteForVehicle(vehicleId)
            db.calibrationDao().upsertAll(points)
        }

    suspend fun clearCalibration(vehicleId: String) =
        db.calibrationDao().deleteForVehicle(vehicleId)

    // Reserve events -----------------------------------------------------
    suspend fun saveReserveEvent(event: ReserveEvent) = db.reserveEventDao().upsert(event)

    suspend fun deleteReserveEvent(id: String) = db.reserveEventDao().deleteById(id)

    /**
     * Loads the reference workbook demo data. Only inserts records; existing
     * user records with the same IDs are never overwritten.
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

        if (db.settingsDao().get() == null) db.settingsDao().upsert(SampleData.settings())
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
        db.vehicleDao().deleteSampleVehiclesWithoutUserData()
        // Sample tariffs are kept while genuine usage still depends on them so
        // historical costs never change retroactively.
        if (db.usageDao().getAll().isEmpty()) {
            db.priceDao().deleteSamples()
        }
    }

    // Full backup / restore ---------------------------------------------
    suspend fun snapshotUsage(): List<UsageEntry> = db.usageDao().getAll()
    suspend fun snapshotMaintenance(): List<MaintenanceEntry> = db.maintenanceDao().getAll()
    suspend fun snapshotPrices(): List<PriceEntry> = db.priceDao().getAll()
    suspend fun snapshotCalibration(): List<CalibrationPoint> = db.calibrationDao().getAll()
    suspend fun snapshotReserveEvents(): List<ReserveEvent> = db.reserveEventDao().getAll()
    suspend fun snapshotMaintenanceSchedules(): List<MaintenanceSchedule> = db.maintenanceScheduleDao().getAll()
    suspend fun snapshotVehicles(): List<Vehicle> = db.vehicleDao().getAll()
    suspend fun snapshotSettings(): SettingsEntity = db.settingsDao().get() ?: SettingsEntity()

    /** Replaces the entire local dataset in a single transaction. */
    suspend fun restoreAll(
        vehicles: List<Vehicle>,
        usage: List<UsageEntry>,
        maintenance: List<MaintenanceEntry>,
        prices: List<PriceEntry>,
        calibration: List<CalibrationPoint>,
        reserveEvents: List<ReserveEvent>,
        maintenanceSchedules: List<MaintenanceSchedule>,
        settings: SettingsEntity,
    ) = db.withTransaction {
        db.usageDao().deleteAll()
        db.maintenanceDao().deleteAll()
        db.priceDao().deleteAll()
        db.calibrationDao().deleteAll()
        db.reserveEventDao().deleteAll()
        db.maintenanceScheduleDao().deleteAll()
        db.vehicleDao().deleteAll()
        db.vehicleDao().upsertAll(vehicles)
        db.usageDao().upsertAll(usage)
        db.maintenanceDao().upsertAll(maintenance)
        db.priceDao().upsertAll(prices)
        db.calibrationDao().upsertAll(calibration)
        db.reserveEventDao().upsertAll(reserveEvents)
        db.maintenanceScheduleDao().upsertAll(maintenanceSchedules)
        db.settingsDao().upsert(settings)
        db.metaDao().upsert(MetaEntity("restoredAt", System.currentTimeMillis().toString()))
    }
}
