package com.fleetpulse.app.data.backup

import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.Vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Release 2 backup v8 carries optional sync metadata without losing old backups. */
class BackupV8SyncTest {

    private fun vehicle() = Vehicle(
        id = "V1",
        name = "Bike",
        type = "Motorcycle",
        energySource = "Petrol",
        regNo = "KA01AB1234",
        purchaseDate = "2025-01-01",
        initialOdometer = 1000.0,
    )

    private fun syncRecord(deleted: Boolean = false) = SyncRecord(
        syncId = "sync-1",
        entityType = SyncEntityTypes.VEHICLE,
        localId = "V1",
        ownerUid = "uid-a",
        createdAt = 100L,
        updatedAt = 200L,
        createdBy = "uid-a",
        lastModifiedBy = "uid-a",
        syncState = "PENDING",
        deleted = deleted,
        schemaVersion = 1,
        remoteRevision = 3L,
        basePayloadJson = "{\"name\":\"Old\"}",
        payloadHash = "abc",
    )

    @Test
    fun `v8 backup round trips active sync metadata and drops tombstones`() {
        val json = BackupManager.buildJson(
            BackupBuildInput(
                vehicles = listOf(vehicle()),
                usage = emptyList(),
                maintenance = emptyList(),
                prices = emptyList(),
                calibration = emptyList(),
                settings = SettingsEntity(),
                syncRecords = listOf(
                    syncRecord(),
                    syncRecord(deleted = true).copy(syncId = "tombstone"),
                    syncRecord().copy(syncId = "unknown", entityType = "notSynced"),
                ),
            ),
        )

        assertEquals(8, BackupManager.VERSION)
        val parsed = BackupManager.parse(json).getOrThrow()
        assertEquals(1, parsed.syncRecords.size)
        val record = parsed.syncRecords.single()
        assertEquals("sync-1", record.syncId)
        assertEquals("uid-a", record.ownerUid)
        assertEquals(3L, record.remoteRevision)
        assertEquals("{\"name\":\"Old\"}", record.basePayloadJson)
        // Restored metadata is always re-queued for reconciliation.
        assertEquals("PENDING", record.syncState)
    }

    @Test
    fun `v8 backup round trips sharedVehicleId so restore can keep shared routing`() {
        val json = BackupManager.buildJson(
            BackupBuildInput(
                vehicles = listOf(vehicle()),
                usage = emptyList(),
                maintenance = emptyList(),
                prices = emptyList(),
                calibration = emptyList(),
                settings = SettingsEntity(),
                syncRecords = listOf(
                    syncRecord().copy(sharedVehicleId = "shared-vehicle-1"),
                ),
            ),
        )

        val parsed = BackupManager.parse(json).getOrThrow()
        val record = parsed.syncRecords.single()
        assertEquals("sync-1", record.syncId)
        assertEquals("uid-a", record.ownerUid)
        assertEquals(3L, record.remoteRevision)
        assertEquals("shared-vehicle-1", record.sharedVehicleId)
    }

    @Test
    fun `v8 backup round trips full-charge observation and calibration metadata`() {
        val observed = vehicle().copy(
            lastObservedFullChargeVoltage = 53.2,
            lastObservedFullChargeAt = 111L,
            calibrationRevision = 2,
            calibrationUpdatedAt = 222L,
            originalFullChargeVoltage = 54.0,
        )
        val json = BackupManager.buildJson(
            BackupBuildInput(
                vehicles = listOf(observed),
                usage = emptyList(),
                maintenance = emptyList(),
                prices = emptyList(),
                calibration = emptyList(),
                settings = SettingsEntity(),
            ),
        )
        val parsed = BackupManager.parse(json).getOrThrow().vehicles.single()
        assertEquals(53.2, parsed.lastObservedFullChargeVoltage!!, 0.0)
        assertEquals(111L, parsed.lastObservedFullChargeAt)
        assertEquals(2, parsed.calibrationRevision)
        assertEquals(222L, parsed.calibrationUpdatedAt)
        assertEquals(54.0, parsed.originalFullChargeVoltage!!, 0.0)

        // Older backups without the optional v12 vehicle keys load with safe defaults.
        val root = org.json.JSONObject(json)
        val vehicleJson = root.getJSONObject("data").getJSONArray("vehicles").getJSONObject(0)
        listOf(
            "lastObservedFullChargeVoltage",
            "lastObservedFullChargeAt",
            "calibrationRevision",
            "calibrationUpdatedAt",
            "originalFullChargeVoltage",
        ).forEach { vehicleJson.remove(it) }
        val legacy = BackupManager.parse(root.toString()).getOrThrow().vehicles.single()
        assertNull(legacy.lastObservedFullChargeVoltage)
        assertNull(legacy.lastObservedFullChargeAt)
        assertEquals(0, legacy.calibrationRevision)
        assertNull(legacy.calibrationUpdatedAt)
        assertNull(legacy.originalFullChargeVoltage)
    }

    @Test
    fun `older backups without sync metadata remain valid`() {
        val json = BackupManager.buildJson(
            BackupBuildInput(
                vehicles = listOf(vehicle()),
                usage = emptyList(),
                maintenance = emptyList(),
                prices = emptyList(),
                calibration = emptyList(),
                settings = SettingsEntity(),
            ),
        )
        val parsed = BackupManager.parse(json).getOrThrow()
        assertTrue(parsed.syncRecords.isEmpty())
    }

    @Test
    fun `malformed or duplicate sync metadata is ignored safely`() {
        val valid = BackupManager.buildJson(
            BackupBuildInput(
                vehicles = listOf(vehicle()),
                usage = emptyList(),
                maintenance = emptyList(),
                prices = emptyList(),
                calibration = emptyList(),
                settings = SettingsEntity(),
                syncRecords = listOf(syncRecord(), syncRecord()),
            ),
        )
        val parsed = BackupManager.parse(valid).getOrThrow()
        assertEquals(1, parsed.syncRecords.size)

        val root = org.json.JSONObject(valid)
        root.getJSONObject("data")
            .getJSONArray("syncRecords")
            .getJSONObject(0)
            .put("ownerUid", "")
        val parsedBlank = BackupManager.parse(root.toString()).getOrThrow()
        assertNull(parsedBlank.syncRecords.single().ownerUid)
    }
}
