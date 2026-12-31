package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.FILL_RIDE_ONLY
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
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncEngineTest {

    private val uid = "user-a"
    private val otherUid = "user-b"

    private fun vehicle(
        id: String = "Vh1",
        name: String = "Street Bike",
        notes: String = "",
        energySource: String = "Petrol",
    ) = Vehicle(
        id = id,
        name = name,
        type = "Motorcycle",
        energySource = energySource,
        category = "two_wheeler",
        subcategory = "motorcycle",
        regNo = "KA01AB1234",
        purchaseDate = "2025-01-01",
        initialOdometer = 1_000.0,
        notes = notes,
    )

    private fun usage(
        id: String = "U1",
        vehicleId: String = "Vh1",
        remarks: String = "",
        kind: String = FILL_FULL_TANK,
    ) = UsageEntry(
        id = id,
        date = "2026-01-10",
        vehicleId = vehicleId,
        odometer = 1_200.0,
        fillType = kind,
        energyAdded = 10.0,
        unitPrice = 100.0,
        remarks = remarks,
        createdAt = 10L,
    )

    private fun maintenance(id: String = "M1", vehicleId: String = "Vh1") = MaintenanceEntry(
        id = id,
        date = "2026-01-15",
        vehicleId = vehicleId,
        odometer = 1_250.0,
        category = "Oil Change",
        description = "Engine oil and filter",
        amount = 1_500.0,
        createdAt = 11L,
    )

    private fun price(id: String = "P1", price: Double = 105.0) = PriceEntry(
        id = id,
        energySource = "Petrol",
        effectiveFrom = "2026-01-01",
        price = price,
        note = "Test tariff",
    )

    private fun calibration(id: String = "C1", vehicleId: String = "Vh1") = CalibrationPoint(
        id = id,
        vehicleId = vehicleId,
        voltage = 58.4,
        percent = 100.0,
        note = "Full",
        recordedAt = 12L,
    )

    private fun reserve(id: String = "R1", vehicleId: String = "Vh1") = ReserveEvent(
        id = id,
        vehicleId = vehicleId,
        date = "2026-01-20",
        odometer = 1_300.0,
        remarks = "Reserve on",
        createdAt = 13L,
    )

    private fun replacement(vehicleId: String = "Vh1") = BatteryReplacement(
        id = "BR1",
        vehicleId = vehicleId,
        replacedOn = "2026-01-20",
        odometer = 1_500.0,
        generation = 2,
        previousCapacityKwh = 3.0,
        newCapacityKwh = 3.0,
        costInr = 40_000.0,
        notes = "New pack",
        createdAt = 15L,
    )

    private fun schedule(vehicleId: String = "Vh1") = MaintenanceSchedule(
        vehicleId = vehicleId,
        category = "Oil Change",
        everyKm = 5_000.0,
        everyMonths = 6,
        baselineDate = "2026-01-15",
        baselineOdometer = 1_250.0,
        updatedAt = 14L,
    )

    private fun seedVehicle(
        cloud: InMemoryCloudGateway,
        owner: String = uid,
        syncId: String,
        value: Vehicle,
    ) = cloud.seed(
        uid = owner,
        entityType = SyncEntityTypes.VEHICLE,
        id = syncId,
        payloadJson = SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeVehicle(value)),
    )

    private fun seedUsage(
        cloud: InMemoryCloudGateway,
        owner: String = uid,
        syncId: String,
        vehicleSyncId: String,
        value: UsageEntry,
    ) = cloud.seed(
        uid = owner,
        entityType = SyncEntityTypes.USAGE,
        id = syncId,
        payloadJson = SyncEntityMapper.canonicalJson(
            SyncEntityMapper.encodeUsage(value, vehicleSyncId),
        ),
    )

    private fun engine(
        store: InMemorySyncStore,
        cloud: InMemoryCloudGateway,
        settings: SyncSettingsStore = FakeSyncSettings(),
        deviceId: String = "device-1",
    ) = SyncEngine(store, cloud, settings, deviceId)

    @Test
    fun `first guest upload claims local rows and pushes every synchronised type`() = runTest {
        val store = InMemorySyncStore()
        val cloud = InMemoryCloudGateway()
        store.addVehicle(vehicle())
        store.addUsage(usage())
        store.addMaintenance(maintenance())
        store.addPrice(price())
        store.addCalibration(calibration())
        store.addReserve(reserve())
        store.addBatteryReplacement(replacement())
        store.addSchedule(schedule())
        store.addSettings(SettingsEntity(warnDays = 9))
        val engine = engine(store, cloud)

        val result = engine.initialSync(uid, InitialSyncChoice.UPLOAD_LOCAL)

        assertTrue(result.completed)
        assertEquals(9, result.pushed)
        for (type in SyncEntityTypes.ALL) {
            assertEquals("expected one $type document", 1, cloud.documentCount(uid, type))
        }
        assertTrue(store.metadataSnapshot().all {
            it.ownerUid == uid && it.syncState == SyncStates.SYNCED && it.remoteRevision == 1L
        })
        assertEquals("Street Bike", store.vehicles["Vh1"]?.name)
        assertEquals(1, store.usages.size)
    }

    @Test
    fun `existing cloud account downloads relations and uses cloud sync ids as local ids`() = runTest {
        val store = InMemorySyncStore()
        val cloud = InMemoryCloudGateway()
        val cloudVehicleId = "veh-cloud"
        val cloudUsageId = "usage-cloud"
        seedVehicle(cloud, syncId = cloudVehicleId, value = vehicle(id = "cloud-local"))
        seedUsage(
            cloud,
            syncId = cloudUsageId,
            vehicleSyncId = cloudVehicleId,
            value = usage(id = "ignored", vehicleId = "ignored"),
        )
        cloud.seed(
            uid,
            SyncEntityTypes.SETTINGS,
            SyncEntityTypes.SETTINGS_SYNC_ID,
            SyncEntityMapper.canonicalJson(
                SyncEntityMapper.encodeSettings(SettingsEntity(warnDays = 21)),
            ),
        )
        val engine = engine(store, cloud)

        val result = engine.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)

        assertTrue(result.completed)
        assertTrue(store.vehicles.containsKey(cloudVehicleId))
        assertEquals(cloudVehicleId, store.usages[cloudUsageId]?.vehicleId)
        assertEquals(21, store.settings?.warnDays)
        assertEquals(
            SyncStates.SYNCED,
            store.metaFor(SyncEntityTypes.USAGE, cloudUsageId)?.syncState,
        )
        assertEquals(0, cloud.writeCalls)
        assertFalse(store.vehicles.keys.any { it == "Vh1" })
    }

    @Test
    fun `merge keeps both sides and adopts exact duplicates without uploading copies`() = runTest {
        val store = InMemorySyncStore()
        val cloud = InMemoryCloudGateway()
        store.addVehicle(vehicle(id = "Vh1", name = "Local Bike"))
        store.addPrice(price(id = "P-local", price = 105.0))
        store.addSettings(SettingsEntity(warnDays = 14))
        seedVehicle(cloud, syncId = "cloud-vehicle", value = vehicle(id = "Vh-cloud", name = "Cloud Bike"))
        cloud.seed(
            uid,
            SyncEntityTypes.PRICE,
            "cloud-price",
            SyncEntityMapper.canonicalJson(SyncEntityMapper.encodePrice(price(id = "P-cloud", price = 105.0))),
        )
        cloud.seed(
            uid,
            SyncEntityTypes.SETTINGS,
            SyncEntityTypes.SETTINGS_SYNC_ID,
            SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeSettings(SettingsEntity(warnDays = 14))),
        )
        val engine = engine(store, cloud)

        val result = engine.initialSync(uid, InitialSyncChoice.MERGE)

        assertTrue(result.completed)
        assertTrue(result.duplicatesAdopted >= 2)
        assertEquals(2, cloud.documentCount(uid, SyncEntityTypes.VEHICLE))
        assertEquals(1, cloud.documentCount(uid, SyncEntityTypes.PRICE))
        assertEquals(2, store.vehicles.size)
        assertNotNull(store.metaFor(SyncEntityTypes.PRICE, "P-local"))
        assertEquals("cloud-price", store.metaFor(SyncEntityTypes.PRICE, "P-local")?.syncId)
        // Local primary keys stay stable; only the cloud sync ID changes.
        assertEquals(105.0, store.prices["P-local"]!!.price, 0.0)
        assertNotNull(cloud.document(uid, SyncEntityTypes.PRICE, "cloud-price"))
        assertEquals("Local Bike", store.vehicles["Vh1"]?.name)
        assertNotNull(store.vehicles["cloud-vehicle"])
        // Uploaded local vehicle plus the pre-existing cloud vehicle.
        val localVehicleMeta = store.metaFor(SyncEntityTypes.VEHICLE, "Vh1")!!
        assertNotNull(cloud.document(uid, SyncEntityTypes.VEHICLE, localVehicleMeta.syncId))
    }

    @Test
    fun `offline create stays local then retries without duplicate documents`() = runTest {
        val store = InMemorySyncStore()
        val cloud = InMemoryCloudGateway()
        store.addVehicle(vehicle(), syncId = "vehicle-sync", owner = uid)
        val engine = engine(store, cloud)
        cloud.transientFailures = 1

        val failed = engine.syncIncremental(uid)

        assertFalse(failed.completed)
        assertEquals(1, failed.transientFailures)
        assertEquals(0, cloud.documentCount(uid, SyncEntityTypes.VEHICLE))
        val failedMeta = store.metaFor(SyncEntityTypes.VEHICLE, "Vh1")!!
        assertEquals(SyncStates.FAILED, failedMeta.syncState)
        assertNotNull(failedMeta.lastError)
        assertEquals("Street Bike", store.vehicles["Vh1"]?.name)

        val retried = engine.syncIncremental(uid)

        assertTrue(retried.completed)
        assertEquals(1, retried.pushed)
        assertEquals(1, cloud.documentCount(uid, SyncEntityTypes.VEHICLE))
        assertEquals(1L, cloud.document(uid, SyncEntityTypes.VEHICLE, "vehicle-sync")?.revision)
        assertEquals(SyncStates.SYNCED, store.metaFor(SyncEntityTypes.VEHICLE, "Vh1")?.syncState)

        val writesAfterSync = cloud.writeCalls
        val idle = engine.syncIncremental(uid)
        assertTrue(idle.completed)
        assertEquals(0, idle.pushed)
        assertEquals(writesAfterSync, cloud.writeCalls)
    }

    @Test
    fun `lost response retry is idempotent and does not write twice`() = runTest {
        val store = InMemorySyncStore()
        val cloud = InMemoryCloudGateway()
        store.addVehicle(vehicle(), syncId = "vehicle-sync", owner = uid)
        cloud.applyThenThrowTransientOnce = true
        val engine = engine(store, cloud)

        val first = engine.syncIncremental(uid)
        assertFalse(first.completed)
        assertNotNull(cloud.document(uid, SyncEntityTypes.VEHICLE, "vehicle-sync"))

        val second = engine.syncIncremental(uid)

        assertTrue(second.completed)
        val doc = cloud.document(uid, SyncEntityTypes.VEHICLE, "vehicle-sync")!!
        assertEquals(1L, doc.revision)
        assertEquals(1, cloud.documentCount(uid, SyncEntityTypes.VEHICLE))
        assertEquals(SyncStates.SYNCED, store.metaFor(SyncEntityTypes.VEHICLE, "Vh1")?.syncState)
        assertEquals(1L, store.metaFor(SyncEntityTypes.VEHICLE, "Vh1")?.remoteRevision)
    }

    @Test
    fun `two devices push and incrementally pull each other's records`() = runTest {
        val cloud = InMemoryCloudGateway()
        val storeA = InMemorySyncStore()
        val storeB = InMemorySyncStore()
        val engineA = engine(storeA, cloud, deviceId = "device-a")
        val engineB = engine(storeB, cloud, deviceId = "device-b")
        storeA.addVehicle(vehicle(), owner = uid)

        engineA.initialSync(uid, InitialSyncChoice.UPLOAD_LOCAL)
        engineB.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)

        val vehicleLocalIdB = storeB.vehicles.keys.single()
        val usageRecordB = storeB.addUsage(usage(id = "usage-b", vehicleId = vehicleLocalIdB), owner = uid)
        engineB.syncIncremental(uid)
        engineA.syncIncremental(uid)

        val pulledUsageMeta = storeA.metadataSnapshot().first {
            it.entityType == SyncEntityTypes.USAGE && !it.deleted
        }
        val pulledUsage = storeA.usages[pulledUsageMeta.localId]!!
        assertEquals("Vh1", pulledUsage.vehicleId)
        assertEquals(usageRecordB.syncId, pulledUsageMeta.syncId)

        // Local edit on A propagates to B with the shared cloud sync ID.
        storeA.updateVehicle(vehicle(name = "Updated on A"))
        engineA.syncIncremental(uid)
        engineB.syncIncremental(uid)

        assertEquals("Updated on A", storeB.vehicles.values.single().name)
        val vehicleDoc = cloud.document(uid, SyncEntityTypes.VEHICLE, storeA.metaFor(SyncEntityTypes.VEHICLE, "Vh1")!!.syncId)!!
        assertEquals(2L, vehicleDoc.revision)
        assertEquals("device-a", vehicleDoc.deviceId)
    }

    @Test
    fun `same log edited on two devices keeps both valid records`() = runTest {
        val cloud = InMemoryCloudGateway()
        seedVehicle(cloud, syncId = "vehicle-1", value = vehicle())
        seedUsage(cloud, syncId = "usage-1", vehicleSyncId = "vehicle-1", value = usage(remarks = "base"))
        val storeA = InMemorySyncStore()
        val storeB = InMemorySyncStore()
        val settingsA = FakeSyncSettings().apply { markReady(uid) }
        val settingsB = FakeSyncSettings().apply { markReady(uid) }
        val engineA = engine(storeA, cloud, settingsA, "device-a")
        val engineB = engine(storeB, cloud, settingsB, "device-b")
        engineA.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)
        engineB.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)

        storeA.updateUsage(usage(id = "usage-1", vehicleId = "vehicle-1", remarks = "A remark"))
        engineA.syncIncremental(uid)
        storeB.updateUsage(usage(id = "usage-1", vehicleId = "vehicle-1", remarks = "B remark"))

        val result = engineB.syncIncremental(uid)

        assertTrue(result.completed)
        assertTrue(result.conflictsResolved >= 1)
        assertEquals(2, cloud.documentCount(uid, SyncEntityTypes.USAGE))
        val activeLocalUsages = storeB.usages.values.filter { it.remarks == "B remark" || it.remarks == "A remark" }
        assertEquals(2, activeLocalUsages.size)
        assertEquals(setOf("A remark", "B remark"), activeLocalUsages.map { it.remarks }.toSet())
        val original = cloud.document(uid, SyncEntityTypes.USAGE, "usage-1")!!
        assertEquals("A remark", SyncEntityMapper.payloadObject(original.payloadJson).getString("remarks"))
        val copyDoc = cloud.documents(uid, SyncEntityTypes.USAGE)
            .first { it.id != "usage-1" }
        assertEquals("B remark", SyncEntityMapper.payloadObject(copyDoc.payloadJson).getString("remarks"))
    }

    @Test
    fun `remote deletion versus offline log edit preserves the edit as a new record`() = runTest {
        val cloud = InMemoryCloudGateway()
        seedVehicle(cloud, syncId = "vehicle-1", value = vehicle())
        seedUsage(cloud, syncId = "usage-1", vehicleSyncId = "vehicle-1", value = usage(remarks = "base"))
        val storeA = InMemorySyncStore()
        val storeB = InMemorySyncStore()
        val engineA = engine(storeA, cloud, FakeSyncSettings(), "device-a")
        val engineB = engine(storeB, cloud, FakeSyncSettings(), "device-b")
        engineA.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)
        engineB.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)

        storeA.deleteLocalUsage("usage-1")
        engineA.syncIncremental(uid)
        assertTrue(cloud.document(uid, SyncEntityTypes.USAGE, "usage-1")!!.deleted)

        storeB.updateUsage(usage(id = "usage-1", vehicleId = "vehicle-1", remarks = "Offline B edit"))
        val result = engineB.syncIncremental(uid)

        assertTrue(result.completed)
        assertTrue(result.deletesApplied >= 1)
        assertTrue(cloud.document(uid, SyncEntityTypes.USAGE, "usage-1")!!.deleted)
        val copies = cloud.documents(uid, SyncEntityTypes.USAGE)
        assertEquals(1, copies.size)
        assertEquals("Offline B edit", SyncEntityMapper.payloadObject(copies.single().payloadJson).getString("remarks"))
        assertEquals(1, storeB.usages.size)
        assertEquals("Offline B edit", storeB.usages.values.single().remarks)
        assertTrue(storeB.metaFor(SyncEntityTypes.USAGE, "usage-1")!!.deleted)
    }

    @Test
    fun `local deletion wins over a remote edit and propagates a tombstone`() = runTest {
        val cloud = InMemoryCloudGateway()
        seedVehicle(cloud, syncId = "vehicle-1", value = vehicle())
        seedUsage(cloud, syncId = "usage-1", vehicleSyncId = "vehicle-1", value = usage(remarks = "base"))
        val storeA = InMemorySyncStore()
        val storeB = InMemorySyncStore()
        val engineA = engine(storeA, cloud, FakeSyncSettings(), "device-a")
        val engineB = engine(storeB, cloud, FakeSyncSettings(), "device-b")
        engineA.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)
        engineB.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)

        storeB.deleteLocalUsage("usage-1")
        storeA.updateUsage(usage(id = "usage-1", vehicleId = "vehicle-1", remarks = "A edited"))
        engineA.syncIncremental(uid)

        val result = engineB.syncIncremental(uid)

        assertTrue(result.completed)
        val doc = cloud.document(uid, SyncEntityTypes.USAGE, "usage-1")!!
        assertTrue(doc.deleted)
        assertFalse(storeB.usages.containsKey("usage-1"))
        assertTrue(storeB.metaBySyncId("usage-1")!!.deleted)
        assertEquals(0, cloud.documentCount(uid, SyncEntityTypes.USAGE))
    }

    @Test
    fun `structural edits merge non-overlapping fields and cloud wins same-field conflicts`() = runTest {
        val cloud = InMemoryCloudGateway()
        seedVehicle(cloud, syncId = "vehicle-1", value = vehicle(name = "Base", notes = "base notes"))
        val storeA = InMemorySyncStore()
        val storeB = InMemorySyncStore()
        val engineA = engine(storeA, cloud, FakeSyncSettings(), "device-a")
        val engineB = engine(storeB, cloud, FakeSyncSettings(), "device-b")
        engineA.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)
        engineB.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)

        storeA.updateVehicle(vehicle(id = "vehicle-1", name = "Base", notes = "A notes"))
        engineA.syncIncremental(uid)
        storeB.updateVehicle(vehicle(id = "vehicle-1", name = "B name", notes = "base notes"))

        val merged = engineB.syncIncremental(uid)

        assertTrue(merged.completed)
        assertEquals("B name", storeB.vehicles["vehicle-1"]?.name)
        assertEquals("A notes", storeB.vehicles["vehicle-1"]?.notes)
        val afterMerge = cloud.document(uid, SyncEntityTypes.VEHICLE, "vehicle-1")!!
        assertEquals("B name", SyncEntityMapper.payloadObject(afterMerge.payloadJson).getString("name"))
        assertEquals("A notes", SyncEntityMapper.payloadObject(afterMerge.payloadJson).getString("notes"))

        // Bring A up to the merged revision before the true same-field conflict.
        engineA.syncIncremental(uid)
        storeA.updateVehicle(vehicle(id = "vehicle-1", name = "A name", notes = "A notes"))
        engineA.syncIncremental(uid)
        storeB.updateVehicle(vehicle(id = "vehicle-1", name = "B wins?", notes = "A notes"))
        val resolved = engineB.syncIncremental(uid)

        assertTrue(resolved.completed)
        assertTrue(resolved.conflictsResolved >= 1)
        assertEquals("A name", storeB.vehicles["vehicle-1"]?.name)
        assertEquals(
            "A name",
            SyncEntityMapper.payloadObject(
                cloud.document(uid, SyncEntityTypes.VEHICLE, "vehicle-1")!!.payloadJson,
            ).getString("name"),
        )
    }

    @Test
    fun `device wall clock skew does not override server revision conflict policy`() = runTest {
        val cloud = InMemoryCloudGateway()
        seedVehicle(cloud, syncId = "vehicle-1", value = vehicle(name = "Base"))
        val storeA = InMemorySyncStore()
        val storeB = InMemorySyncStore()
        val engineA = engine(storeA, cloud, FakeSyncSettings(), "device-a")
        val engineB = engine(storeB, cloud, FakeSyncSettings(), "device-b")
        engineA.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)
        engineB.initialSync(uid, InitialSyncChoice.DOWNLOAD_CLOUD)

        storeA.updateVehicle(vehicle(id = "vehicle-1", name = "Server edit"))
        engineA.syncIncremental(uid)

        storeB.updateVehicle(vehicle(id = "vehicle-1", name = "Future clock edit"))
        val metaB = storeB.metaBySyncId("vehicle-1")!!
        storeB.saveMetadata(metaB.copy(updatedAt = Long.MAX_VALUE - 10, createdAt = Long.MAX_VALUE - 10))
        val result = engineB.syncIncremental(uid)

        assertTrue(result.completed)
        assertEquals("Server edit", storeB.vehicles["vehicle-1"]?.name)
        assertEquals(
            "Server edit",
            SyncEntityMapper.payloadObject(
                cloud.document(uid, SyncEntityTypes.VEHICLE, "vehicle-1")!!.payloadJson,
            ).getString("name"),
        )
    }

    @Test
    fun `sync interrupted by process restart resumes idempotently`() = runTest {
        val cloud = InMemoryCloudGateway()
        val store = InMemorySyncStore()
        val settings = FakeSyncSettings().apply { markReady(uid) }
        store.addVehicle(vehicle(), syncId = "vehicle-sync", owner = uid)
        store.addUsage(usage(id = "usage-local"), syncId = "usage-sync", owner = uid)
        cloud.applyThenThrowTransientOnce = true
        val firstEngine = engine(store, cloud, settings, "device-a")

        val interrupted = firstEngine.syncIncremental(uid)
        assertFalse(interrupted.completed)
        assertEquals(1, cloud.documentCount(uid, SyncEntityTypes.VEHICLE))
        assertEquals(0, cloud.documentCount(uid, SyncEntityTypes.USAGE))

        // A fresh engine and settings instance simulate an app restart.
        val restarted = engine(store, cloud, settings, "device-a")
        val resumed = restarted.syncIncremental(uid)

        assertTrue(resumed.completed)
        assertEquals(1, cloud.documentCount(uid, SyncEntityTypes.VEHICLE))
        assertEquals(1, cloud.documentCount(uid, SyncEntityTypes.USAGE))
        assertEquals(1L, cloud.document(uid, SyncEntityTypes.VEHICLE, "vehicle-sync")!!.revision)
        assertEquals(1L, cloud.document(uid, SyncEntityTypes.USAGE, "usage-sync")!!.revision)
        assertTrue(store.metadataSnapshot().all { it.syncState == SyncStates.SYNCED })
    }

    @Test
    fun `another account never uploads or pulls a previous account's records`() = runTest {
        val cloud = InMemoryCloudGateway()
        val store = InMemorySyncStore()
        val settings = FakeSyncSettings()
        val engine = engine(store, cloud, settings)
        store.addVehicle(vehicle(id = "VhA", name = "Account A vehicle"), syncId = "veh-a", owner = uid)
        engine.initialSync(uid, InitialSyncChoice.UPLOAD_LOCAL)
        settings.markReady(uid)

        seedVehicle(cloud, owner = otherUid, syncId = "veh-b", value = vehicle(id = "VhB", name = "Account B vehicle"))
        val localBefore = store.vehicles.toMap()
        val second = engine.initialSync(otherUid, InitialSyncChoice.MERGE)

        assertTrue(second.completed)
        assertEquals(1, cloud.documentCount(uid, SyncEntityTypes.VEHICLE))
        assertEquals(1, cloud.documentCount(otherUid, SyncEntityTypes.VEHICLE))
        assertNotNull(cloud.document(uid, SyncEntityTypes.VEHICLE, "veh-a"))
        assertNull(cloud.document(otherUid, SyncEntityTypes.VEHICLE, "veh-a"))
        assertEquals("Account A vehicle", store.vehicles["VhA"]?.name)
        assertEquals("Account B vehicle", store.vehicles["veh-b"]?.name)
        assertEquals(uid, store.metaBySyncId("veh-a")?.ownerUid)
        assertEquals(otherUid, store.metaBySyncId("veh-b")?.ownerUid)
        assertEquals(localBefore["VhA"], store.vehicles["VhA"])
    }

    @Test
    fun `remote child arriving before vehicle is deferred instead of lost`() = runTest {
        val cloud = InMemoryCloudGateway()
        val store = InMemorySyncStore()
        val settings = FakeSyncSettings()
        seedUsage(cloud, syncId = "orphan-usage", vehicleSyncId = "missing-vehicle", value = usage())
        val engine = engine(store, cloud, settings)

        // fetchAll always returns vehicles before children, so simulate the
        // orphan case with an incremental batch containing only the child.
        settings.setCursor(uid, SyncEntityTypes.USAGE, 1L)
        cloud.seed(
            uid,
            SyncEntityTypes.USAGE,
            "orphan-usage-2",
            SyncEntityMapper.canonicalJson(
                SyncEntityMapper.encodeUsage(usage(), "missing-vehicle"),
            ),
        )
        val result = engine.syncIncremental(uid)

        assertTrue(result.completed)
        assertNull(store.metaBySyncId("orphan-usage-2"))
        // Cursor was not advanced past the skipped batch.
        assertEquals(1L, settings.cursor(uid, SyncEntityTypes.USAGE))

        // Once the vehicle exists, the same child materialises on the next sync.
        seedVehicle(cloud, syncId = "missing-vehicle", value = vehicle(id = "remote-vehicle"))
        val recovered = engine.syncIncremental(uid)
        assertTrue(recovered.completed)
        assertNotNull(store.metaBySyncId("orphan-usage-2"))
        assertEquals("missing-vehicle", store.usages["orphan-usage-2"]?.vehicleId)
    }
}
