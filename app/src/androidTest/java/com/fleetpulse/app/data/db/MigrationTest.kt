package com.fleetpulse.app.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Executes the real v7→v8 and v8→v9 migrations against SQLite.
 *
 * v7→v8: every existing row keeps its values, `parts` stays null until a
 * service records one, and the result matches the exported 8.json identity.
 * v8→v9: adds `sync_records` only, backfills a stable UUID for every non-sample
 * user row plus the fixed `settings` document, excludes sample rows, and keeps
 * all existing entity rows untouched.
 * v12→v13: adds `reservePercent` to `app_settings` with default 15.0 and keeps
 * every existing setting untouched.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        FleetDatabase::class.java,
    )

    @Test
    fun migrate7To8_preservesEntriesAndAddsSchedules() {
        helper.createDatabase(TEST_DB, 7).use { db ->
            db.execSQL(
                """
                INSERT INTO vehicles (id, name, type, energySource, category, subcategory,
                    trackingBasis, regNo, purchaseDate, initialOdometer, color, notes, archived,
                    isSample, tankCapacity)
                VALUES ('V1', 'Truck', 'Pickup', 'Petrol', 'pickup_truck', 'pickup',
                    'distance_km', '', '', 1000, '#2563EB', '', 0, 0, 45)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO maintenance_entries (id, date, vehicleId, odometer, category,
                    description, amount, nextDueDate, nextDueKm, remarks, isSample, createdAt)
                VALUES ('M1', '2026-01-10', 'V1', 1000, 'Oil Change', 'Oil changed', 1500,
                    '2026-07-10', 6000, '', 0, 1)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(TEST_DB, 8, true, FleetDatabase.MIGRATION_7_8).use { db ->
            db.query("SELECT parts FROM maintenance_entries WHERE id = 'M1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
            }
            db.query("SELECT COUNT(*) FROM maintenance_schedules").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
            db.execSQL(
                """
                INSERT INTO maintenance_schedules (vehicleId, category, everyKm, everyDays,
                    everyMonths, baselineDate, baselineOdometer, source, updatedAt)
                VALUES ('V1', 'Oil Change', 5000, NULL, 6, '2026-01-10', 1000, 'user', 1)
                """.trimIndent(),
            )
        }
    }

    @Test
    fun migrate6To8_runsTheWholeChain() {
        helper.createDatabase(TEST_DB, 6).use { db ->
            db.execSQL(
                """
                INSERT INTO vehicles (id, name, type, energySource, category, subcategory,
                    trackingBasis, regNo, purchaseDate, initialOdometer, color, notes, archived,
                    isSample, tankCapacity)
                VALUES ('V1', 'Bike', 'Bike', 'Petrol', 'two_wheeler', 'motorcycle',
                    'distance_km', '', '', 0, '#2563EB', '', 0, 0, 11)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(
            TEST_DB,
            8,
            true,
            FleetDatabase.MIGRATION_6_7,
            FleetDatabase.MIGRATION_7_8,
        ).use { db ->
            db.query("SELECT COUNT(*) FROM vehicles").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM maintenance_schedules").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }


    @Test
    fun migrate8To9_backfillsSyncMetadataAndExcludesSamples() {
        helper.createDatabase(TEST_DB, 8).use { db ->
            db.execSQL(
                """
                INSERT INTO vehicles (id, name, type, energySource, category, subcategory,
                    trackingBasis, regNo, purchaseDate, initialOdometer, color, notes, archived,
                    isSample)
                VALUES ('V1', 'Truck', 'Pickup', 'Petrol', 'pickup_truck', 'pickup',
                    'distance_km', '', '', 1000, '#2563EB', '', 0, 0)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO vehicles (id, name, type, energySource, category, subcategory,
                    trackingBasis, regNo, purchaseDate, initialOdometer, color, notes, archived,
                    isSample)
                VALUES ('SAMPLE1', 'Demo', 'Bike', 'Petrol', 'two_wheeler', 'motorcycle',
                    'distance_km', '', '', 0, '#2563EB', '', 0, 1)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO usage_entries (id, date, vehicleId, odometer, fillType, energyAdded,
                    remarks, isSample, createdAt)
                VALUES ('U1', '2026-01-10', 'V1', 1100, 'Full tank', 10, '', 0, 555)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO usage_entries (id, date, vehicleId, odometer, fillType, energyAdded,
                    remarks, isSample, createdAt)
                VALUES ('SU1', '2026-01-11', 'V1', 1200, 'Ride only', NULL, 'sample', 1, 666)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO maintenance_entries (id, date, vehicleId, odometer, category,
                    description, amount, remarks, isSample, createdAt)
                VALUES ('M1', '2026-01-12', 'V1', 1250, 'Oil Change', 'Oil', 1500, '', 0, 777)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO maintenance_schedules (vehicleId, category, everyKm, source, updatedAt)
                VALUES ('V1', 'Oil Change', 5000, 'user', 888)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO price_history (id, energySource, effectiveFrom, price, note, isSample)
                VALUES ('P1', 'Petrol', '2026-01-01', 105, 'tariff', 0)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO calibration_points (id, vehicleId, voltage, percent, note, isSample, recordedAt)
                VALUES ('C1', 'V1', 58.4, 100, 'full', 0, 999)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO reserve_events (id, vehicleId, date, odometer, remarks, isSample, createdAt)
                VALUES ('R1', 'V1', '2026-01-13', 1300, 'reserve', 0, 1000)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO app_settings (id, chargerEfficiency, maxPlausibleDistance,
                    excludeImplausible, warnDays, warnKm, chartStartMonth, evPlausibleMin,
                    evPlausibleMax, petrolPlausibleMin, petrolPlausibleMax, lowEfficiencyWarningPct,
                    maintenanceCategories)
                VALUES (1, 89, 250, 1, 14, 200, '2026-10', 10, 80, 20, 90, 20, 'Oil Change')
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(TEST_DB, 9, true, FleetDatabase.MIGRATION_8_9).use { db ->
            db.query("SELECT COUNT(*) FROM sync_records").use { cursor ->
                cursor.moveToFirst()
                assertEquals(8, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM sync_records WHERE localId IN ('SAMPLE1', 'SU1')").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
            db.query("SELECT syncId, ownerUid, syncState, deleted, remoteRevision FROM sync_records WHERE entityType = 'vehicles'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                val syncId = cursor.getString(0)
                assertTrue(syncId.matches(Regex("[0-9a-f]{32}")))
                assertTrue(cursor.isNull(1))
                assertEquals("LOCAL", cursor.getString(2))
                assertEquals(0, cursor.getInt(3))
                assertEquals(0L, cursor.getLong(4))
            }
            db.query("SELECT syncId, localId FROM sync_records WHERE entityType = 'settings'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("settings", cursor.getString(0))
                assertEquals("1", cursor.getString(1))
            }
            db.query("SELECT createdAt, updatedAt FROM sync_records WHERE entityType = 'usageEntries'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(555L, cursor.getLong(0))
                assertEquals(555L, cursor.getLong(1))
            }
            db.query("SELECT DISTINCT syncId FROM sync_records").use { cursor ->
                val ids = mutableSetOf<String>()
                while (cursor.moveToNext()) assertTrue(ids.add(cursor.getString(0)))
                assertEquals(8, ids.size)
                assertNotNull(ids.firstOrNull { it == "settings" })
                assertFalse(ids.any { it.isBlank() })
            }
            // Existing local rows were not modified by the migration.
            db.query("SELECT COUNT(*) FROM vehicles WHERE id = 'V1'").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM usage_entries").use { cursor ->
                cursor.moveToFirst()
                assertEquals(2, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate9To10_preservesPersonalDataAndAddsSharingTables() {
        helper.createDatabase(TEST_DB, 9).use { db ->
            db.execSQL(
                """
                INSERT INTO vehicles (id, name, type, energySource, category, subcategory,
                    trackingBasis, regNo, purchaseDate, initialOdometer, color, notes, archived,
                    isSample)
                VALUES ('V1', 'Bike', 'Bike', 'Petrol', 'two_wheeler', 'motorcycle',
                    'distance_km', '', '', 1000, '#2563EB', '', 0, 0)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO usage_entries (id, date, vehicleId, odometer, fillType, energyAdded,
                    remarks, isSample, createdAt)
                VALUES ('U1', '2026-01-10', 'V1', 1100, 'Full tank', 10, '', 0, 555)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO sync_records (syncId, entityType, localId, ownerUid, createdAt,
                    updatedAt, createdBy, lastModifiedBy, syncState, deleted, deletedAt,
                    schemaVersion, remoteRevision, basePayloadJson, payloadHash, lastError)
                VALUES ('abcdef0123456789abcdef0123456789', 'vehicles', 'V1', 'user1', 100, 200,
                    'user1', 'user1', 'SYNCED', 0, NULL, 1, 3, '{"name":"Bike"}', 'hash-1', NULL)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(TEST_DB, 10, true, FleetDatabase.MIGRATION_9_10).use { db ->
            db.query(
                "SELECT ownerUid, syncState, remoteRevision, payloadHash, sharedVehicleId " +
                    "FROM sync_records WHERE syncId = 'abcdef0123456789abcdef0123456789'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("user1", cursor.getString(0))
                assertEquals("SYNCED", cursor.getString(1))
                assertEquals(3L, cursor.getLong(2))
                assertEquals("hash-1", cursor.getString(3))
                assertTrue(cursor.isNull(4))
            }
            db.query("SELECT name FROM vehicles WHERE id = 'V1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Bike", cursor.getString(0))
            }
            db.query("SELECT id FROM usage_entries WHERE id = 'U1'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("U1", cursor.getString(0))
            }
            for (table in listOf(
                "shared_vehicles",
                "shared_members",
                "shared_invitations",
                "shared_sync_cursors",
            )) {
                db.query("SELECT COUNT(*) FROM $table").use { cursor ->
                    assertTrue(cursor.moveToFirst())
                    assertEquals(0, cursor.getInt(0))
                }
            }
        }
    }

    @Test
    fun migrate10To11_preservesSharedMembershipAndAllowsPerAccountRows() {
        helper.createDatabase(TEST_DB, 10).use { db ->
            db.execSQL(
                """
                INSERT INTO shared_vehicles (vehicleSyncId, memberUid, ownerUid,
                    ownerDisplayName, role, status, sharingActive, joinedAt, updatedAt, lastError)
                VALUES ('veh-1', 'owner-uid', 'owner-uid', 'Owner A', 'owner', 'ACTIVE', 1,
                    100, 200, NULL)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO sync_records (syncId, entityType, localId, ownerUid, createdAt,
                    updatedAt, createdBy, lastModifiedBy, syncState, deleted, deletedAt,
                    schemaVersion, remoteRevision, basePayloadJson, payloadHash, lastError,
                    sharedVehicleId)
                VALUES ('veh-1', 'vehicles', 'Vh1', 'owner-uid', 100, 200, 'owner-uid',
                    'owner-uid', 'SYNCED', 0, NULL, 1, 1, '{"name":"Bike"}', 'hash-1',
                    NULL, 'veh-1')
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(TEST_DB, 11, true, FleetDatabase.MIGRATION_10_11).use { db ->
            db.query(
                "SELECT vehicleSyncId, memberUid, ownerUid, role, status, sharingActive " +
                    "FROM shared_vehicles",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("veh-1", cursor.getString(0))
                assertEquals("owner-uid", cursor.getString(1))
                assertEquals("owner-uid", cursor.getString(2))
                assertEquals("owner", cursor.getString(3))
                assertEquals("ACTIVE", cursor.getString(4))
                assertEquals(1, cursor.getInt(5))
            }
            // The composite primary key allows a second account row for the same vehicle.
            db.execSQL(
                """
                INSERT INTO shared_vehicles (vehicleSyncId, memberUid, ownerUid,
                    ownerDisplayName, role, status, sharingActive, joinedAt, updatedAt, lastError)
                VALUES ('veh-1', 'editor-uid', 'owner-uid', 'Owner A', 'editor', 'ACTIVE', 1,
                    300, 400, NULL)
                """.trimIndent(),
            )
            db.query(
                "SELECT COUNT(*) FROM shared_vehicles WHERE vehicleSyncId = 'veh-1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }
            db.query(
                "SELECT sharedVehicleId FROM sync_records WHERE syncId = 'veh-1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("veh-1", cursor.getString(0))
            }
        }
    }

    @Test
    fun migrate11To12_preservesCurvesAndAddsCalibrationMetadataDefaults() {
        helper.createDatabase(TEST_DB, 11).use { db ->
            db.execSQL(
                """
                INSERT INTO vehicles (id, name, type, energySource, category, subcategory,
                    trackingBasis, regNo, purchaseDate, initialOdometer, color, notes, archived,
                    isSample)
                VALUES ('E1', 'Scooter', 'Scooter', 'Electricity', 'two_wheeler', 'scooter',
                    'distance_km', 'KA01EV1', '2025-01-01', 100, '#2563EB', '', 0, 0)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO calibration_points (id, vehicleId, voltage, percent, note,
                    isSample, recordedAt)
                VALUES ('C1', 'E1', 67.3, 100, 'reference', 0, 1234)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO usage_entries (id, date, vehicleId, odometer, fillType,
                    energyAdded, voltsAfter, remarks, isSample, createdAt)
                VALUES ('U1', '2026-11-01', 'E1', 150, 'Full charge', 1.5, 66.4,
                    'confirmed full', 0, 555)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(
            TEST_DB, 12, true, FleetDatabase.MIGRATION_11_12,
        ).use { db ->
            db.query(
                "SELECT originalFullChargeVoltage, calibrationRevision, calibrationUpdatedAt, " +
                    "lastObservedFullChargeVoltage, lastObservedFullChargeAt FROM vehicles " +
                    "WHERE id = 'E1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
                assertEquals(0, cursor.getInt(1))
                assertTrue(cursor.isNull(2))
                assertTrue(cursor.isNull(3))
                assertTrue(cursor.isNull(4))
            }
            db.query(
                "SELECT voltage, percent, recordedAt FROM calibration_points WHERE id = 'C1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(67.3, cursor.getDouble(0), 1e-9)
                assertEquals(100.0, cursor.getDouble(1), 1e-9)
                assertEquals(1234L, cursor.getLong(2))
            }
            db.query(
                "SELECT voltsAfter, fillType, createdAt FROM usage_entries WHERE id = 'U1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(66.4, cursor.getDouble(0), 1e-9)
                assertEquals("Full charge", cursor.getString(1))
                assertEquals(555L, cursor.getLong(2))
            }
        }
    }

    @Test
    fun migrate12To13_addsReservePercentWithDefaultAndKeepsSettings() {
        helper.createDatabase(TEST_DB, 12).use { db ->
            db.execSQL(
                """
                INSERT INTO app_settings (
                    id, chargerEfficiency, maxPlausibleDistance, excludeImplausible,
                    warnDays, warnKm, chartStartMonth, evPlausibleMin, evPlausibleMax,
                    petrolPlausibleMin, petrolPlausibleMax, lowEfficiencyWarningPct,
                    maintenanceCategories
                ) VALUES (
                    1, 91.0, 300.0, 0, 21, 150, '2026-11', 12.0, 75.0,
                    22.0, 85.0, 25.0, 'Oil Change
Tyres'
                )
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(
            TEST_DB, 13, true, FleetDatabase.MIGRATION_12_13,
        ).use { db ->
            db.query(
                "SELECT chargerEfficiency, maxPlausibleDistance, excludeImplausible, warnDays, " +
                    "warnKm, chartStartMonth, lowEfficiencyWarningPct, maintenanceCategories, " +
                    "reservePercent FROM app_settings WHERE id = 1",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(91.0, cursor.getDouble(0), 1e-9)
                assertEquals(300.0, cursor.getDouble(1), 1e-9)
                assertEquals(0, cursor.getInt(2))
                assertEquals(21, cursor.getInt(3))
                assertEquals(150, cursor.getInt(4))
                assertEquals("2026-11", cursor.getString(5))
                assertEquals(25.0, cursor.getDouble(6), 1e-9)
                assertEquals("Oil Change\nTyres", cursor.getString(7))
                assertEquals(15.0, cursor.getDouble(8), 1e-9)
            }
        }
    }

    @Test
    fun migrate13To14_addsOwnershipAndSolarDefaultsAndPreservesExistingData() {
        helper.createDatabase(TEST_DB, 13).use { db ->
            db.execSQL(
                """
                INSERT INTO vehicles (id, name, type, energySource, category, subcategory,
                    trackingBasis, regNo, purchaseDate, initialOdometer, color, notes, archived,
                    isSample, acquisitionPriceInr, comparablePetrolKmL, tankCapacity)
                VALUES ('E1', 'Scooter', 'Scooter', 'Electricity', 'two_wheeler', 'scooter',
                    'distance_km', 'KA01EV1', '2025-01-01', 100, '#2563EB', 'keep me', 0, 0,
                    120000, 40, NULL)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO usage_entries (id, date, vehicleId, odometer, fillType,
                    energyAdded, remarks, isSample, createdAt)
                VALUES ('U1', '2026-11-01', 'E1', 150, 'Full charge', 1.5, 'keep', 0, 555)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO app_settings (
                    id, chargerEfficiency, maxPlausibleDistance, excludeImplausible,
                    warnDays, warnKm, chartStartMonth, evPlausibleMin, evPlausibleMax,
                    petrolPlausibleMin, petrolPlausibleMax, lowEfficiencyWarningPct,
                    maintenanceCategories, reservePercent
                ) VALUES (
                    1, 91.0, 300.0, 0, 21, 150, '2026-11', 12.0, 75.0,
                    22.0, 85.0, 25.0, 'Oil Change', 27.5
                )
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(
            TEST_DB, 14, true, FleetDatabase.MIGRATION_13_14,
        ).use { db ->
            db.query(
                "SELECT name, notes, acquisitionPriceInr, comparablePetrolKmL, ownershipModel, " +
                    "batteryPurchasePriceInr, batteryDepositInr, subscriptionPaymentInr, " +
                    "subscriptionFrequency, subscriptionDurationMonths, " +
                    "batteryReplacementResponsibility, batteryReplacementOwnerSharePct, " +
                    "petrolReferencePriceInr, ownershipPeriodYears, evElectricityPriceInr, " +
                    "petrolPriceInr, evAnnualMaintenanceInr, petrolAnnualMaintenanceInr, " +
                    "evOtherAnnualCostInr FROM vehicles WHERE id = 'E1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Scooter", cursor.getString(0))
                assertEquals("keep me", cursor.getString(1))
                assertEquals(120000.0, cursor.getDouble(2), 1e-9)
                assertEquals(40.0, cursor.getDouble(3), 1e-9)
                assertEquals("conventional", cursor.getString(4))
                for (i in 5..18) assertTrue("column $i should default null", cursor.isNull(i))
            }
            db.query(
                "SELECT chargerEfficiency, maxPlausibleDistance, warnDays, maintenanceCategories, " +
                    "reservePercent, solarChargingEnabled, solarPrimarilySolar, solarSharePercent, " +
                    "solarGridTariffInr, solarCostPerKwhInr FROM app_settings WHERE id = 1",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(91.0, cursor.getDouble(0), 1e-9)
                assertEquals(300.0, cursor.getDouble(1), 1e-9)
                assertEquals(21, cursor.getInt(2))
                assertEquals("Oil Change", cursor.getString(3))
                assertEquals(27.5, cursor.getDouble(4), 1e-9)
                assertEquals(0, cursor.getInt(5))
                assertEquals(0, cursor.getInt(6))
                assertTrue(cursor.isNull(7))
                assertTrue(cursor.isNull(8))
                assertTrue(cursor.isNull(9))
            }
            db.query(
                "SELECT date, odometer, fillType, energyAdded, createdAt FROM usage_entries WHERE id = 'U1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("2026-11-01", cursor.getString(0))
                assertEquals(150.0, cursor.getDouble(1), 1e-9)
                assertEquals("Full charge", cursor.getString(2))
                assertEquals(1.5, cursor.getDouble(3), 1e-9)
                assertEquals(555L, cursor.getLong(4))
            }
        }
    }

    @Test
    fun migrate14To15_addsGenerationDefaultsAndBatteryReplacementTable() {
        helper.createDatabase(TEST_DB, 14).use { db ->
            db.execSQL(
                """
                INSERT INTO vehicles (id, name, type, energySource, category, subcategory,
                    trackingBasis, regNo, purchaseDate, initialOdometer, color, notes, archived,
                    isSample, batteryCapacity)
                VALUES ('E1', 'EV Scooter', 'Scooter', 'Electricity', 'two_wheeler', 'scooter',
                    'distance_km', 'KA01EV1', '2025-01-01', 100, '#2563EB', 'keep me', 0, 0, 3.5)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO usage_entries (id, date, vehicleId, odometer, fillType,
                    energyAdded, remarks, isSample, createdAt)
                VALUES ('U1', '2026-11-01', 'E1', 150, 'Full charge', 1.5, 'keep', 0, 555)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO calibration_points (id, vehicleId, voltage, percent, note,
                    isSample, recordedAt)
                VALUES ('C1', 'E1', 54.0, 100, 'reference', 0, 1234)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(
            TEST_DB, 15, true, FleetDatabase.MIGRATION_14_15,
        ).use { db ->
            db.query(
                "SELECT name, notes, batteryCapacity, currentBatteryGeneration " +
                    "FROM vehicles WHERE id = 'E1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("EV Scooter", cursor.getString(0))
                assertEquals("keep me", cursor.getString(1))
                assertEquals(3.5, cursor.getDouble(2), 1e-9)
                assertEquals(1, cursor.getInt(3))
            }
            db.query(
                "SELECT fillType, energyAdded, batteryGeneration FROM usage_entries WHERE id = 'U1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Full charge", cursor.getString(0))
                assertEquals(1.5, cursor.getDouble(1), 1e-9)
                assertEquals(1, cursor.getInt(2))
            }
            db.query(
                "SELECT voltage, percent, batteryGeneration FROM calibration_points WHERE id = 'C1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(54.0, cursor.getDouble(0), 1e-9)
                assertEquals(100.0, cursor.getDouble(1), 1e-9)
                assertEquals(1, cursor.getInt(2))
            }
            db.query("SELECT COUNT(*) FROM battery_replacements").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
            // New generation rows can be recorded after migration and reference the vehicle.
            db.execSQL(
                """
                INSERT INTO battery_replacements (id, vehicleId, replacedOn, odometer,
                    generation, previousCapacityKwh, newCapacityKwh, costInr,
                    baselineFullChargeVoltage, notes, isSample, createdAt)
                VALUES ('BR1', 'E1', '2026-11-02', 150, 2, 3.5, 3.5, 45000, 54.2,
                    'New pack', 0, 999)
                """.trimIndent(),
            )
            db.query(
                "SELECT replacedOn, generation, newCapacityKwh, notes FROM battery_replacements " +
                    "WHERE id = 'BR1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("2026-11-02", cursor.getString(0))
                assertEquals(2, cursor.getInt(1))
                assertEquals(3.5, cursor.getDouble(2), 1e-9)
                assertEquals("New pack", cursor.getString(3))
            }
            db.query(
                "SELECT currentBatteryGeneration FROM vehicles WHERE id = 'E1'",
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate7To9_runsTheWholeChainAndAddsSyncMetadata() {
        helper.createDatabase(TEST_DB, 7).use { db ->
            db.execSQL(
                """
                INSERT INTO vehicles (id, name, type, energySource, category, subcategory,
                    trackingBasis, regNo, purchaseDate, initialOdometer, color, notes, archived,
                    isSample, tankCapacity)
                VALUES ('V1', 'Truck', 'Pickup', 'Petrol', 'pickup_truck', 'pickup',
                    'distance_km', '', '', 1000, '#2563EB', '', 0, 0, 45)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(
            TEST_DB,
            9,
            true,
            FleetDatabase.MIGRATION_7_8,
            FleetDatabase.MIGRATION_8_9,
        ).use { db ->
            db.query("SELECT COUNT(*) FROM sync_records WHERE entityType = 'vehicles'").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM maintenance_entries").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    private companion object {
        const val TEST_DB = "migration-test"
    }
}
