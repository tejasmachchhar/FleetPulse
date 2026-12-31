package com.fleetpulse.app.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles ORDER BY id")
    fun observeAll(): Flow<List<Vehicle>>

    @Query("SELECT * FROM vehicles ORDER BY id")
    suspend fun getAll(): List<Vehicle>

    @Query("SELECT * FROM vehicles WHERE id = :id")
    suspend fun getById(id: String): Vehicle?

    @Upsert
    suspend fun upsert(vehicle: Vehicle)

    @Upsert
    suspend fun upsertAll(vehicles: List<Vehicle>)

    @Query("UPDATE vehicles SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean)

    @Query("DELETE FROM vehicles WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM vehicles")
    suspend fun deleteAll()

    @Query("DELETE FROM vehicles WHERE isSample = 1 AND id NOT IN (SELECT DISTINCT vehicleId FROM usage_entries WHERE isSample = 0 UNION SELECT DISTINCT vehicleId FROM maintenance_entries WHERE isSample = 0)")
    suspend fun deleteSampleVehiclesWithoutUserData()

    @Query("SELECT COUNT(*) FROM vehicles")
    suspend fun count(): Int
}

@Dao
interface UsageDao {
    @Query("SELECT * FROM usage_entries ORDER BY date DESC, createdAt DESC")
    fun observeAll(): Flow<List<UsageEntry>>

    @Query("SELECT * FROM usage_entries ORDER BY date ASC, createdAt ASC")
    suspend fun getAll(): List<UsageEntry>

    @Query("SELECT * FROM usage_entries WHERE vehicleId = :vehicleId ORDER BY date DESC, createdAt DESC")
    fun observeForVehicle(vehicleId: String): Flow<List<UsageEntry>>

    @Upsert
    suspend fun upsert(entry: UsageEntry)

    @Upsert
    suspend fun upsertAll(entries: List<UsageEntry>)

    @Query("DELETE FROM usage_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM usage_entries WHERE isSample = 1")
    suspend fun deleteSamples()

    @Query("SELECT COUNT(*) FROM usage_entries WHERE isSample = 1")
    suspend fun sampleCount(): Int

    @Query("DELETE FROM usage_entries")
    suspend fun deleteAll()
}

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM maintenance_entries ORDER BY date DESC, createdAt DESC")
    fun observeAll(): Flow<List<MaintenanceEntry>>

    @Query("SELECT * FROM maintenance_entries ORDER BY date ASC, createdAt ASC")
    suspend fun getAll(): List<MaintenanceEntry>

    @Upsert
    suspend fun upsert(entry: MaintenanceEntry)

    @Upsert
    suspend fun upsertAll(entries: List<MaintenanceEntry>)

    @Query("DELETE FROM maintenance_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM maintenance_entries WHERE isSample = 1")
    suspend fun deleteSamples()

    @Query("SELECT COUNT(*) FROM maintenance_entries WHERE isSample = 1")
    suspend fun sampleCount(): Int

    @Query("DELETE FROM maintenance_entries")
    suspend fun deleteAll()
}

@Dao
interface MaintenanceScheduleDao {
    @Query("SELECT * FROM maintenance_schedules ORDER BY vehicleId")
    fun observeAll(): Flow<List<MaintenanceSchedule>>

    @Query("SELECT * FROM maintenance_schedules ORDER BY vehicleId")
    suspend fun getAll(): List<MaintenanceSchedule>

    @Upsert
    suspend fun upsert(schedule: MaintenanceSchedule)

    @Upsert
    suspend fun upsertAll(schedules: List<MaintenanceSchedule>)

    @Query("DELETE FROM maintenance_schedules WHERE vehicleId = :vehicleId")
    suspend fun deleteForVehicle(vehicleId: String)

    @Query("DELETE FROM maintenance_schedules")
    suspend fun deleteAll()
}

@Dao
interface PriceDao {
    @Query("SELECT * FROM price_history ORDER BY effectiveFrom ASC")
    fun observeAll(): Flow<List<PriceEntry>>

    @Query("SELECT * FROM price_history ORDER BY effectiveFrom ASC")
    suspend fun getAll(): List<PriceEntry>

    @Upsert
    suspend fun upsert(entry: PriceEntry)

    @Upsert
    suspend fun upsertAll(entries: List<PriceEntry>)

    @Query("DELETE FROM price_history WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM price_history WHERE isSample = 1")
    suspend fun deleteSamples()

    @Query("DELETE FROM price_history")
    suspend fun deleteAll()
}

@Dao
interface CalibrationDao {
    @Query("SELECT * FROM calibration_points ORDER BY vehicleId, voltage ASC")
    fun observeAll(): Flow<List<CalibrationPoint>>

    @Query("SELECT * FROM calibration_points ORDER BY vehicleId, voltage ASC")
    suspend fun getAll(): List<CalibrationPoint>

    @Upsert
    suspend fun upsert(point: CalibrationPoint)

    @Upsert
    suspend fun upsertAll(points: List<CalibrationPoint>)

    @Query("DELETE FROM calibration_points WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM calibration_points WHERE vehicleId = :vehicleId")
    suspend fun deleteForVehicle(vehicleId: String)

    @Query("DELETE FROM calibration_points WHERE vehicleId = :vehicleId AND batteryGeneration = :generation")
    suspend fun deleteForVehicleGeneration(vehicleId: String, generation: Int)

    @Query("DELETE FROM calibration_points WHERE isSample = 1")
    suspend fun deleteSamples()

    @Query("DELETE FROM calibration_points")
    suspend fun deleteAll()
}

@Dao
interface BatteryReplacementDao {
    @Query("SELECT * FROM battery_replacements ORDER BY vehicleId, generation DESC, replacedOn DESC")
    fun observeAll(): Flow<List<BatteryReplacement>>

    @Query("SELECT * FROM battery_replacements ORDER BY vehicleId, generation DESC, replacedOn DESC")
    suspend fun getAll(): List<BatteryReplacement>

    @Query("SELECT * FROM battery_replacements WHERE id = :id")
    suspend fun getById(id: String): BatteryReplacement?

    @Upsert
    suspend fun upsert(replacement: BatteryReplacement)

    @Upsert
    suspend fun upsertAll(replacements: List<BatteryReplacement>)

    @Query("DELETE FROM battery_replacements WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM battery_replacements WHERE vehicleId = :vehicleId")
    suspend fun deleteForVehicle(vehicleId: String)

    @Query("DELETE FROM battery_replacements WHERE isSample = 1")
    suspend fun deleteSamples()

    @Query("SELECT COUNT(*) FROM battery_replacements WHERE isSample = 1")
    suspend fun sampleCount(): Int

    @Query("DELETE FROM battery_replacements")
    suspend fun deleteAll()
}

@Dao
interface ReserveEventDao {
    @Query("SELECT * FROM reserve_events ORDER BY date ASC, createdAt ASC")
    fun observeAll(): Flow<List<ReserveEvent>>

    @Query("SELECT * FROM reserve_events ORDER BY date ASC, createdAt ASC")
    suspend fun getAll(): List<ReserveEvent>

    @Upsert
    suspend fun upsert(event: ReserveEvent)

    @Upsert
    suspend fun upsertAll(events: List<ReserveEvent>)

    @Query("DELETE FROM reserve_events WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM reserve_events WHERE isSample = 1")
    suspend fun deleteSamples()

    @Query("DELETE FROM reserve_events")
    suspend fun deleteAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observe(): Flow<SettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun get(): SettingsEntity?

    @Upsert
    suspend fun upsert(settings: SettingsEntity)
}

@Dao
interface MetaDao {
    @Query("SELECT * FROM app_meta WHERE `key` = :key")
    suspend fun get(key: String): MetaEntity?

    @Upsert
    suspend fun upsert(meta: MetaEntity)

    @Query("DELETE FROM app_meta")
    suspend fun clear()
}

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_records")
    fun observeAll(): Flow<List<SyncRecord>>

    @Query("SELECT * FROM sync_records")
    suspend fun getAll(): List<SyncRecord>

    @Query("SELECT * FROM sync_records WHERE syncId = :syncId LIMIT 1")
    suspend fun getBySyncId(syncId: String): SyncRecord?

    @Query("SELECT * FROM sync_records WHERE entityType = :entityType AND localId = :localId LIMIT 1")
    suspend fun getForLocal(entityType: String, localId: String): SyncRecord?

    @Query("SELECT * FROM sync_records WHERE ownerUid = :uid ORDER BY entityType, localId")
    suspend fun getForOwner(uid: String): List<SyncRecord>

    @Query("SELECT * FROM sync_records WHERE ownerUid = :uid AND syncState = 'PENDING' ORDER BY entityType, updatedAt")
    suspend fun getPending(uid: String): List<SyncRecord>

    @Upsert
    suspend fun upsert(record: SyncRecord)

    @Upsert
    suspend fun upsertAll(records: List<SyncRecord>)

    @Query("DELETE FROM sync_records WHERE syncId = :syncId")
    suspend fun deleteBySyncId(syncId: String)

    @Query("DELETE FROM sync_records")
    suspend fun deleteAll()

    @Query("UPDATE sync_records SET syncState = 'PENDING', lastError = NULL, updatedAt = :now WHERE ownerUid = :uid AND syncState = 'FAILED'")
    suspend fun resetFailed(uid: String, now: Long)

    @Query(
        "UPDATE sync_records SET ownerUid = NULL, syncState = 'LOCAL', remoteRevision = 0, " +
            "basePayloadJson = NULL, payloadHash = NULL, lastError = NULL, deleted = 0, deletedAt = NULL " +
            "WHERE ownerUid = :uid AND deleted = 0 AND sharedVehicleId IS NULL",
    )
    suspend fun detachActiveOwner(uid: String)

    @Query("DELETE FROM sync_records WHERE ownerUid = :uid AND deleted = 1 AND sharedVehicleId IS NULL")
    suspend fun deleteTombstonesForOwner(uid: String)
}

@Database(
    entities = [
        Vehicle::class,
        UsageEntry::class,
        MaintenanceEntry::class,
        PriceEntry::class,
        CalibrationPoint::class,
        ReserveEvent::class,
        MaintenanceSchedule::class,
        BatteryReplacement::class,
        SettingsEntity::class,
        MetaEntity::class,
        SyncRecord::class,
        SharedVehicleEntity::class,
        SharedMemberEntity::class,
        SharedInvitationEntity::class,
        SharedSyncCursorEntity::class,
    ],
    version = 15,
    exportSchema = true,
)
abstract class FleetDatabase : RoomDatabase() {
    abstract fun vehicleDao(): VehicleDao
    abstract fun usageDao(): UsageDao
    abstract fun maintenanceDao(): MaintenanceDao
    abstract fun priceDao(): PriceDao
    abstract fun calibrationDao(): CalibrationDao
    abstract fun batteryReplacementDao(): BatteryReplacementDao
    abstract fun reserveEventDao(): ReserveEventDao
    abstract fun maintenanceScheduleDao(): MaintenanceScheduleDao
    abstract fun settingsDao(): SettingsDao
    abstract fun metaDao(): MetaDao
    abstract fun syncDao(): SyncDao
    abstract fun sharedVehicleDao(): SharedVehicleDao
    abstract fun sharedMemberDao(): SharedMemberDao
    abstract fun sharedInvitationDao(): SharedInvitationDao
    abstract fun sharedSyncCursorDao(): SharedSyncCursorDao

    companion object {
        const val NAME = "fleetpulse.db"

        /**
         * Universal vehicle support. Existing EV/bike data is preserved; new
         * columns default to the legacy two-wheeler/petrol assumptions.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vehicles ADD COLUMN category TEXT NOT NULL DEFAULT 'two_wheeler'")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN subcategory TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN trackingBasis TEXT NOT NULL DEFAULT 'distance_km'")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN referenceRecordId TEXT")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN referenceDatabaseVersion TEXT")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN referenceRawJson TEXT")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN referenceOverridesJson TEXT")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN tankCapacityLiters REAL")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN cargoCapacityLiters REAL")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN seatingCapacity INTEGER")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN wheelCount INTEGER")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN axleConfiguration TEXT")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN powerKw REAL")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN engineDisplacementCc REAL")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN torqueNm REAL")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN engineOilGrade TEXT")
                db.execSQL("ALTER TABLE usage_entries ADD COLUMN distanceKm REAL")
                db.execSQL("ALTER TABLE usage_entries ADD COLUMN hoursUsed REAL")
            }
        }

        /**
         * Persists the wizard-collected starting operating hours for agricultural
         * and construction vehicles. Existing users default to null and continue
         * to work without changing behaviour.
         *
         * Guarded: schema 3 does not contain this column, but a database that
         * previously ran the superseded 2→3 statement (which incorrectly added
         * it) already has it, and a plain ALTER would crash with
         * "duplicate column name: initialOperatingHours".
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!columnExists(db, "vehicles", "initialOperatingHours")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN initialOperatingHours REAL")
                }
            }
        }

        /** Adds the per-entry mileage-eligibility flag. Existing records are
         * preserved and default to included, exactly matching pre-upgrade
         * calculation behaviour.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE usage_entries ADD COLUMN includeInMileage INTEGER NOT NULL DEFAULT 1",
                )
            }
        }

        /**
         * Break-even planning inputs for electric vehicles. All nullable:
         * existing vehicles keep working unchanged and the estimate only
         * appears once every input and tariff is present.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vehicles ADD COLUMN acquisitionPriceInr REAL")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN comparablePetrolKmL REAL")
                db.execSQL("ALTER TABLE vehicles ADD COLUMN bepHorizonMonths REAL")
            }
        }

        /**
         * Optional dashboard state-of-charge readings for EV charging logs.
         * Both columns are nullable so every existing record keeps its exact
         * voltage/metered-kWh behaviour and no value is invented on upgrade.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE usage_entries ADD COLUMN socBefore REAL")
                db.execSQL("ALTER TABLE usage_entries ADD COLUMN socAfter REAL")
            }
        }

        /**
         * Reserve-to-reserve tracking plus the inputs behind the Chunk 2
         * insights. Everything is additive:
         *
         * - `reserve_events` is a brand-new table, so no usage row changes.
         * - `calibration_points.recordedAt` is nullable; existing points show
         *   "Not recorded" instead of a fabricated calibration time.
         * - `lowEfficiencyWarningPct` defaults to the documented 20% so an
         *   existing settings row behaves exactly as before the upgrade.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reserve_events` (
                        `id` TEXT NOT NULL,
                        `vehicleId` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `odometer` REAL NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `isSample` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reserve_events_vehicleId` ON `reserve_events` (`vehicleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reserve_events_date` ON `reserve_events` (`date`)")
                db.execSQL("ALTER TABLE calibration_points ADD COLUMN recordedAt INTEGER")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN lowEfficiencyWarningPct REAL NOT NULL DEFAULT 20.0")
            }
        }

        /**
         * v8 adds user service schedules and the free-text parts/checklist
         * column on maintenance entries. Both are additive: existing rows keep
         * every value and `parts` stays null until the user records one.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!columnExists(db, "maintenance_entries", "parts")) {
                    db.execSQL("ALTER TABLE maintenance_entries ADD COLUMN parts TEXT")
                }
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `maintenance_schedules` (
                        `vehicleId` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `everyKm` REAL,
                        `everyDays` INTEGER,
                        `everyMonths` INTEGER,
                        `baselineDate` TEXT,
                        `baselineOdometer` REAL,
                        `source` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`vehicleId`),
                        FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_maintenance_schedules_vehicleId` " +
                        "ON `maintenance_schedules` (`vehicleId`)",
                )
            }
        }

        /**
         * v9 adds cloud-sync metadata/tombstones only. Existing local rows are
         * untouched and receive a LOCAL metadata row with a generated stable
         * sync ID; sample rows and the bundled reference database are excluded.
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_records` (
                        `syncId` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `localId` TEXT NOT NULL,
                        `ownerUid` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `createdBy` TEXT,
                        `lastModifiedBy` TEXT,
                        `syncState` TEXT NOT NULL,
                        `deleted` INTEGER NOT NULL,
                        `deletedAt` INTEGER,
                        `schemaVersion` INTEGER NOT NULL,
                        `remoteRevision` INTEGER NOT NULL,
                        `basePayloadJson` TEXT,
                        `payloadHash` TEXT,
                        `lastError` TEXT,
                        PRIMARY KEY(`syncId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_records_entityType_localId` " +
                        "ON `sync_records` (`entityType`, `localId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sync_records_syncState` " +
                        "ON `sync_records` (`syncState`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sync_records_ownerUid` " +
                        "ON `sync_records` (`ownerUid`)",
                )

                fun backfill(entityType: String, sql: String) {
                    db.execSQL(
                        """
                        INSERT INTO sync_records (
                            syncId, entityType, localId, ownerUid, createdAt, updatedAt,
                            createdBy, lastModifiedBy, syncState, deleted, deletedAt,
                            schemaVersion, remoteRevision, basePayloadJson, payloadHash, lastError
                        )
                        $sql
                        """.trimIndent(),
                    )
                }

                backfill(
                    "vehicles",
                    "SELECT lower(hex(randomblob(16))), 'vehicles', id, NULL, 0, 0, NULL, NULL, " +
                        "'LOCAL', 0, NULL, 1, 0, NULL, NULL, NULL FROM vehicles WHERE isSample = 0",
                )
                backfill(
                    "usageEntries",
                    "SELECT lower(hex(randomblob(16))), 'usageEntries', id, NULL, " +
                        "CASE WHEN createdAt > 0 THEN createdAt ELSE 0 END, " +
                        "CASE WHEN createdAt > 0 THEN createdAt ELSE 0 END, NULL, NULL, " +
                        "'LOCAL', 0, NULL, 1, 0, NULL, NULL, NULL FROM usage_entries WHERE isSample = 0",
                )
                backfill(
                    "maintenanceEntries",
                    "SELECT lower(hex(randomblob(16))), 'maintenanceEntries', id, NULL, " +
                        "CASE WHEN createdAt > 0 THEN createdAt ELSE 0 END, " +
                        "CASE WHEN createdAt > 0 THEN createdAt ELSE 0 END, NULL, NULL, " +
                        "'LOCAL', 0, NULL, 1, 0, NULL, NULL, NULL FROM maintenance_entries WHERE isSample = 0",
                )
                backfill(
                    "maintenanceSchedules",
                    "SELECT lower(hex(randomblob(16))), 'maintenanceSchedules', vehicleId, NULL, " +
                        "updatedAt, updatedAt, NULL, NULL, 'LOCAL', 0, NULL, 1, 0, NULL, NULL, NULL " +
                        "FROM maintenance_schedules",
                )
                backfill(
                    "priceHistory",
                    "SELECT lower(hex(randomblob(16))), 'priceHistory', id, NULL, 0, 0, NULL, NULL, " +
                        "'LOCAL', 0, NULL, 1, 0, NULL, NULL, NULL FROM price_history WHERE isSample = 0",
                )
                backfill(
                    "calibrationPoints",
                    "SELECT lower(hex(randomblob(16))), 'calibrationPoints', id, NULL, " +
                        "COALESCE(recordedAt, 0), COALESCE(recordedAt, 0), NULL, NULL, " +
                        "'LOCAL', 0, NULL, 1, 0, NULL, NULL, NULL FROM calibration_points WHERE isSample = 0",
                )
                backfill(
                    "reserveEvents",
                    "SELECT lower(hex(randomblob(16))), 'reserveEvents', id, NULL, " +
                        "CASE WHEN createdAt > 0 THEN createdAt ELSE 0 END, " +
                        "CASE WHEN createdAt > 0 THEN createdAt ELSE 0 END, NULL, NULL, " +
                        "'LOCAL', 0, NULL, 1, 0, NULL, NULL, NULL FROM reserve_events WHERE isSample = 0",
                )
                // Settings uses a fixed sync/document ID so every device converges
                // on one settings document.
                db.execSQL(
                    """
                    INSERT INTO sync_records (
                        syncId, entityType, localId, ownerUid, createdAt, updatedAt,
                        createdBy, lastModifiedBy, syncState, deleted, deletedAt,
                        schemaVersion, remoteRevision, basePayloadJson, payloadHash, lastError
                    )
                    SELECT 'settings', 'settings', CAST(id AS TEXT), NULL, 0, 0, NULL, NULL,
                        'LOCAL', 0, NULL, 1, 0, NULL, NULL, NULL
                    FROM app_settings WHERE id = 1
                    """.trimIndent(),
                )
            }
        }

        /**
         * v10 adds Release 3 sharing metadata. Existing personal sync records
         * are untouched and get `sharedVehicleId = NULL`; no vehicle or history
         * row is copied or rewritten. Shared-vehicle membership, member,
         * invitation and cursor tables start empty and are populated only after
         * an explicit share/accept action.
         */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sync_records ADD COLUMN sharedVehicleId TEXT")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sync_records_sharedVehicleId` " +
                        "ON `sync_records` (`sharedVehicleId`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shared_vehicles` (
                        `vehicleSyncId` TEXT NOT NULL,
                        `memberUid` TEXT NOT NULL,
                        `ownerUid` TEXT NOT NULL,
                        `ownerDisplayName` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `sharingActive` INTEGER NOT NULL,
                        `joinedAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `lastError` TEXT,
                        PRIMARY KEY(`vehicleSyncId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_shared_vehicles_memberUid` " +
                        "ON `shared_vehicles` (`memberUid`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_shared_vehicles_status` " +
                        "ON `shared_vehicles` (`status`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shared_members` (
                        `vehicleSyncId` TEXT NOT NULL,
                        `uid` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `active` INTEGER NOT NULL,
                        `joinedAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `invitedBy` TEXT NOT NULL,
                        PRIMARY KEY(`vehicleSyncId`, `uid`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_shared_members_vehicleSyncId` " +
                        "ON `shared_members` (`vehicleSyncId`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shared_invitations` (
                        `token` TEXT NOT NULL,
                        `vehicleSyncId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `invitedEmail` TEXT NOT NULL,
                        `createdBy` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `expiresAt` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `acceptedBy` TEXT NOT NULL,
                        `acceptedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`token`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_shared_invitations_vehicleSyncId` " +
                        "ON `shared_invitations` (`vehicleSyncId`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shared_sync_cursors` (
                        `vehicleSyncId` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `cursorMs` INTEGER NOT NULL,
                        `lastError` TEXT,
                        PRIMARY KEY(`vehicleSyncId`, `entityType`)
                    )
                    """.trimIndent(),
                )
            }
        }

        /**
         * v11 makes shared membership metadata per-account so two signed-in
         * accounts on the same device (for example an owner and a member they
         * invited) keep independent role/status rows for the same canonical
         * vehicle instead of overwriting each other. Existing rows are copied
         * unchanged; no entity/history rows are touched.
         */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shared_vehicles_v11` (
                        `vehicleSyncId` TEXT NOT NULL,
                        `memberUid` TEXT NOT NULL,
                        `ownerUid` TEXT NOT NULL,
                        `ownerDisplayName` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `sharingActive` INTEGER NOT NULL,
                        `joinedAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `lastError` TEXT,
                        PRIMARY KEY(`vehicleSyncId`, `memberUid`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO `shared_vehicles_v11`
                        (`vehicleSyncId`, `memberUid`, `ownerUid`, `ownerDisplayName`,
                         `role`, `status`, `sharingActive`, `joinedAt`, `updatedAt`, `lastError`)
                    SELECT `vehicleSyncId`, `memberUid`, `ownerUid`, `ownerDisplayName`,
                           `role`, `status`, `sharingActive`, `joinedAt`, `updatedAt`, `lastError`
                    FROM `shared_vehicles`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `shared_vehicles`")
                db.execSQL("ALTER TABLE `shared_vehicles_v11` RENAME TO `shared_vehicles`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_shared_vehicles_memberUid` " +
                        "ON `shared_vehicles` (`memberUid`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_shared_vehicles_status` " +
                        "ON `shared_vehicles` (`status`)",
                )
            }
        }

        /**
         * v12 adds ageing-aware full-charge observation and calibration
         * revision metadata to vehicles. Existing vehicle, history, backup and
         * calibration rows are untouched; new nullable columns stay null and
         * the revision starts at 0.
         */
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!columnExists(db, "vehicles", "lastObservedFullChargeVoltage")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN lastObservedFullChargeVoltage REAL")
                }
                if (!columnExists(db, "vehicles", "lastObservedFullChargeAt")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN lastObservedFullChargeAt INTEGER")
                }
                if (!columnExists(db, "vehicles", "calibrationRevision")) {
                    db.execSQL(
                        "ALTER TABLE vehicles ADD COLUMN calibrationRevision INTEGER NOT NULL DEFAULT 0",
                    )
                }
                if (!columnExists(db, "vehicles", "calibrationUpdatedAt")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN calibrationUpdatedAt INTEGER")
                }
                if (!columnExists(db, "vehicles", "originalFullChargeVoltage")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN originalFullChargeVoltage REAL")
                }
            }
        }

        /**
         * Adds the configurable range reserve percentage. Additive only: all
         * existing settings rows keep their values and default to 15%.
         */
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!columnExists(db, "app_settings", "reservePercent")) {
                    db.execSQL("ALTER TABLE app_settings ADD COLUMN reservePercent REAL NOT NULL DEFAULT 15.0")
                }
            }
        }

        /**
         * v14 adds Milestone 6 ownership/subscription, petrol-comparison and
         * solar assumptions. Additive only: existing vehicle and settings rows
         * keep every previous value, conventional ownership and solar-off are
         * the defaults, and no historical usage row is rewritten.
         */
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!columnExists(db, "vehicles", "ownershipModel")) {
                    db.execSQL(
                        "ALTER TABLE vehicles ADD COLUMN ownershipModel TEXT NOT NULL DEFAULT 'conventional'",
                    )
                }
                if (!columnExists(db, "vehicles", "batteryPurchasePriceInr")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN batteryPurchasePriceInr REAL")
                }
                if (!columnExists(db, "vehicles", "batteryDepositInr")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN batteryDepositInr REAL")
                }
                if (!columnExists(db, "vehicles", "subscriptionPaymentInr")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN subscriptionPaymentInr REAL")
                }
                if (!columnExists(db, "vehicles", "subscriptionFrequency")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN subscriptionFrequency TEXT")
                }
                if (!columnExists(db, "vehicles", "subscriptionDurationMonths")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN subscriptionDurationMonths REAL")
                }
                if (!columnExists(db, "vehicles", "batteryReplacementResponsibility")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN batteryReplacementResponsibility TEXT")
                }
                if (!columnExists(db, "vehicles", "batteryReplacementOwnerSharePct")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN batteryReplacementOwnerSharePct REAL")
                }
                if (!columnExists(db, "vehicles", "petrolReferencePriceInr")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN petrolReferencePriceInr REAL")
                }
                if (!columnExists(db, "vehicles", "ownershipPeriodYears")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN ownershipPeriodYears REAL")
                }
                if (!columnExists(db, "vehicles", "evElectricityPriceInr")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN evElectricityPriceInr REAL")
                }
                if (!columnExists(db, "vehicles", "petrolPriceInr")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN petrolPriceInr REAL")
                }
                if (!columnExists(db, "vehicles", "evAnnualMaintenanceInr")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN evAnnualMaintenanceInr REAL")
                }
                if (!columnExists(db, "vehicles", "petrolAnnualMaintenanceInr")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN petrolAnnualMaintenanceInr REAL")
                }
                if (!columnExists(db, "vehicles", "evOtherAnnualCostInr")) {
                    db.execSQL("ALTER TABLE vehicles ADD COLUMN evOtherAnnualCostInr REAL")
                }
                if (!columnExists(db, "app_settings", "solarChargingEnabled")) {
                    db.execSQL(
                        "ALTER TABLE app_settings ADD COLUMN solarChargingEnabled INTEGER NOT NULL DEFAULT 0",
                    )
                }
                if (!columnExists(db, "app_settings", "solarPrimarilySolar")) {
                    db.execSQL(
                        "ALTER TABLE app_settings ADD COLUMN solarPrimarilySolar INTEGER NOT NULL DEFAULT 0",
                    )
                }
                if (!columnExists(db, "app_settings", "solarSharePercent")) {
                    db.execSQL("ALTER TABLE app_settings ADD COLUMN solarSharePercent REAL")
                }
                if (!columnExists(db, "app_settings", "solarGridTariffInr")) {
                    db.execSQL("ALTER TABLE app_settings ADD COLUMN solarGridTariffInr REAL")
                }
                if (!columnExists(db, "app_settings", "solarCostPerKwhInr")) {
                    db.execSQL("ALTER TABLE app_settings ADD COLUMN solarCostPerKwhInr REAL")
                }
            }
        }

        /**
         * v15 adds Milestone 8 battery replacement management. Additive only:
         * legacy vehicles, usage rows and calibration points default to
         * generation 1 (the original battery), no historical value is
         * rewritten, and the replacement table starts empty.
         */
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!columnExists(db, "vehicles", "currentBatteryGeneration")) {
                    db.execSQL(
                        "ALTER TABLE vehicles ADD COLUMN currentBatteryGeneration INTEGER NOT NULL DEFAULT 1",
                    )
                }
                if (!columnExists(db, "usage_entries", "batteryGeneration")) {
                    db.execSQL(
                        "ALTER TABLE usage_entries ADD COLUMN batteryGeneration INTEGER NOT NULL DEFAULT 1",
                    )
                }
                if (!columnExists(db, "calibration_points", "batteryGeneration")) {
                    db.execSQL(
                        "ALTER TABLE calibration_points ADD COLUMN batteryGeneration INTEGER NOT NULL DEFAULT 1",
                    )
                }
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `battery_replacements` (
                        `id` TEXT NOT NULL,
                        `vehicleId` TEXT NOT NULL,
                        `replacedOn` TEXT NOT NULL,
                        `odometer` REAL,
                        `generation` INTEGER NOT NULL,
                        `previousCapacityKwh` REAL,
                        `newCapacityKwh` REAL,
                        `costInr` REAL,
                        `baselineFullChargeVoltage` REAL,
                        `notes` TEXT NOT NULL,
                        `isSample` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_battery_replacements_vehicleId` " +
                        "ON `battery_replacements` (`vehicleId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_battery_replacements_replacedOn` " +
                        "ON `battery_replacements` (`replacedOn`)",
                )
            }
        }

        private fun columnExists(db: SupportSQLiteDatabase, table: String, column: String): Boolean {
            db.query("PRAGMA table_info($table)").use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameIndex) == column) return true
                }
            }
            return false
        }
    }
}
