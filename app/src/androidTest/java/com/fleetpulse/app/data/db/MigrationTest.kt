package com.fleetpulse.app.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Executes the real v7→v8 migration (and the v6→v8 chain) against SQLite.
 *
 * This is the gate for the additive Chunk 3 schema change: every existing row
 * must keep its values, `parts` must stay null until a service records one,
 * and the resulting schema must match the exported 8.json identity hash.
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

    private companion object {
        const val TEST_DB = "migration-test"
    }
}
