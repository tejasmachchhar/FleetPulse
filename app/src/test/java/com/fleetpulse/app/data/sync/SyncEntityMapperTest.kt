package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITY_SHARED
import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.OWNERSHIP_BAAS
import com.fleetpulse.app.data.db.OWNERSHIP_CONVENTIONAL
import com.fleetpulse.app.data.db.SUBSCRIPTION_QUARTERLY
import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncEntityMapperTest {

    private fun vehicle() = Vehicle(
        id = "Vh1",
        name = "EV Scooter",
        type = "Scooter",
        energySource = "Electricity",
        category = "two_wheeler",
        subcategory = "scooter",
        batteryCapacity = 3.2,
        batteryRate = 6_000.0,
        chargeCycles = 400,
        regNo = "KA01EV0001",
        purchaseDate = "2025-02-01",
        initialOdometer = 50.0,
        notes = "Commute",
        isSample = true,
    )

    @Test
    fun `vehicle round trips user data without local primary key or sample flag`() {
        val encoded = SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeVehicle(vehicle()))
        val decoded = SyncEntityMapper.decodeVehicle("new-local-id", JSONObject(encoded))

        assertEquals("new-local-id", decoded.id)
        assertEquals("EV Scooter", decoded.name)
        assertEquals("Electricity", decoded.energySource)
        assertEquals(3.2, decoded.batteryCapacity!!, 0.0)
        assertEquals(400, decoded.chargeCycles)
        assertFalse(decoded.isSample)
        assertFalse(encoded.contains("\"id\""))
        assertFalse(encoded.contains("\"isSample\""))
        assertTrue(encoded.contains("\"referenceRawJson\":null"))
    }

    @Test
    fun `vehicle calibration observation metadata round trips and older payloads default safely`() {
        val observed = vehicle().copy(
            lastObservedFullChargeVoltage = 53.2,
            lastObservedFullChargeAt = 111L,
            calibrationRevision = 3,
            calibrationUpdatedAt = 222L,
            originalFullChargeVoltage = 54.0,
        )
        val encoded = SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeVehicle(observed))
        val decoded = SyncEntityMapper.decodeVehicle("local-id", JSONObject(encoded))
        assertEquals(53.2, decoded.lastObservedFullChargeVoltage!!, 0.0)
        assertEquals(111L, decoded.lastObservedFullChargeAt)
        assertEquals(3, decoded.calibrationRevision)
        assertEquals(222L, decoded.calibrationUpdatedAt)
        assertEquals(54.0, decoded.originalFullChargeVoltage!!, 0.0)

        val oldPayload = JSONObject()
            .put("name", "Legacy EV")
            .put("type", "Scooter")
            .put("energySource", "Electricity")
            .put("regNo", "")
            .put("purchaseDate", "")
            .put("initialOdometer", 0.0)
            .put("color", "#2563EB")
            .put("notes", "")
            .put("archived", false)
            .put("lastObservedFullChargeVoltage", JSONObject.NULL)
            .put("lastObservedFullChargeAt", JSONObject.NULL)
            .put("calibrationRevision", -1)
            .put("calibrationUpdatedAt", JSONObject.NULL)
            .put("originalFullChargeVoltage", JSONObject.NULL)
        val legacy = SyncEntityMapper.decodeVehicle("legacy", oldPayload)
        assertNull(legacy.lastObservedFullChargeVoltage)
        assertNull(legacy.lastObservedFullChargeAt)
        assertEquals(0, legacy.calibrationRevision)
        assertNull(legacy.calibrationUpdatedAt)
        assertNull(legacy.originalFullChargeVoltage)
    }

    @Test
    fun `ownership and solar assumptions round trip and legacy payloads default safely`() {
        val configured = vehicle().copy(
            ownershipModel = OWNERSHIP_BAAS,
            batteryPurchasePriceInr = 55_000.0,
            batteryDepositInr = 4_000.0,
            subscriptionPaymentInr = 1_200.0,
            subscriptionFrequency = SUBSCRIPTION_QUARTERLY,
            subscriptionDurationMonths = 24.0,
            batteryReplacementResponsibility = BATTERY_RESPONSIBILITY_SHARED,
            batteryReplacementOwnerSharePct = 35.0,
            petrolReferencePriceInr = 90_000.0,
            ownershipPeriodYears = 4.0,
            evElectricityPriceInr = 8.5,
            petrolPriceInr = 102.0,
            evAnnualMaintenanceInr = 1_800.0,
            petrolAnnualMaintenanceInr = 2_900.0,
            evOtherAnnualCostInr = 600.0,
        )
        val encodedJson = SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeVehicle(configured))
        val decoded = SyncEntityMapper.decodeVehicle("local-id", JSONObject(encodedJson))
        assertEquals(OWNERSHIP_BAAS, decoded.ownershipModel)
        assertEquals(55_000.0, decoded.batteryPurchasePriceInr!!, 0.0)
        assertEquals(4_000.0, decoded.batteryDepositInr!!, 0.0)
        assertEquals(1_200.0, decoded.subscriptionPaymentInr!!, 0.0)
        assertEquals(SUBSCRIPTION_QUARTERLY, decoded.subscriptionFrequency)
        assertEquals(24.0, decoded.subscriptionDurationMonths!!, 0.0)
        assertEquals(BATTERY_RESPONSIBILITY_SHARED, decoded.batteryReplacementResponsibility)
        assertEquals(35.0, decoded.batteryReplacementOwnerSharePct!!, 0.0)
        assertEquals(90_000.0, decoded.petrolReferencePriceInr!!, 0.0)
        assertEquals(4.0, decoded.ownershipPeriodYears!!, 0.0)
        assertEquals(8.5, decoded.evElectricityPriceInr!!, 0.0)
        assertEquals(102.0, decoded.petrolPriceInr!!, 0.0)
        assertEquals(1_800.0, decoded.evAnnualMaintenanceInr!!, 0.0)
        assertEquals(2_900.0, decoded.petrolAnnualMaintenanceInr!!, 0.0)
        assertEquals(600.0, decoded.evOtherAnnualCostInr!!, 0.0)

        val legacy = JSONObject(encodedJson)
        listOf(
            "ownershipModel", "batteryPurchasePriceInr", "batteryDepositInr",
            "subscriptionPaymentInr", "subscriptionFrequency", "subscriptionDurationMonths",
            "batteryReplacementResponsibility", "batteryReplacementOwnerSharePct",
            "petrolReferencePriceInr", "ownershipPeriodYears", "evElectricityPriceInr",
            "petrolPriceInr", "evAnnualMaintenanceInr", "petrolAnnualMaintenanceInr",
            "evOtherAnnualCostInr",
        ).forEach { legacy.remove(it) }
        val decodedLegacy = SyncEntityMapper.decodeVehicle("legacy", legacy)
        assertEquals(OWNERSHIP_CONVENTIONAL, decodedLegacy.ownershipModel)
        assertNull(decodedLegacy.batteryPurchasePriceInr)
        assertNull(decodedLegacy.subscriptionFrequency)
        assertNull(decodedLegacy.petrolReferencePriceInr)
        assertNull(decodedLegacy.ownershipPeriodYears)

        val invalid = JSONObject(encodedJson)
            .put("ownershipModel", "lease")
            .put("subscriptionFrequency", "weekly")
            .put("batteryReplacementResponsibility", "nobody")
            .put("batteryReplacementOwnerSharePct", 120.0)
            .put("ownershipPeriodYears", -2.0)
        val decodedInvalid = SyncEntityMapper.decodeVehicle("invalid", invalid)
        assertEquals(OWNERSHIP_CONVENTIONAL, decodedInvalid.ownershipModel)
        assertNull(decodedInvalid.subscriptionFrequency)
        assertNull(decodedInvalid.batteryReplacementResponsibility)
        assertNull(decodedInvalid.batteryReplacementOwnerSharePct)
        assertNull(decodedInvalid.ownershipPeriodYears)

        val settings = SettingsEntity(
            solarChargingEnabled = true,
            solarPrimarilySolar = true,
            solarSharePercent = 42.5,
            solarGridTariffInr = 9.25,
            solarCostPerKwhInr = 1.5,
        )
        val encodedSettings = SyncEntityMapper.encodeSettings(settings)
        val decodedSettings = SyncEntityMapper.decodeSettings(JSONObject(encodedSettings.toString()))
        assertTrue(decodedSettings.solarChargingEnabled)
        assertTrue(decodedSettings.solarPrimarilySolar)
        assertEquals(42.5, decodedSettings.solarSharePercent!!, 0.0)
        assertEquals(9.25, decodedSettings.solarGridTariffInr!!, 0.0)
        assertEquals(1.5, decodedSettings.solarCostPerKwhInr!!, 0.0)
        val legacySettings = JSONObject(encodedSettings.toString())
        listOf(
            "solarChargingEnabled", "solarPrimarilySolar", "solarSharePercent",
            "solarGridTariffInr", "solarCostPerKwhInr",
        ).forEach { legacySettings.remove(it) }
        val decodedLegacySettings = SyncEntityMapper.decodeSettings(legacySettings)
        assertFalse(decodedLegacySettings.solarChargingEnabled)
        assertFalse(decodedLegacySettings.solarPrimarilySolar)
        assertNull(decodedLegacySettings.solarSharePercent)
        assertNull(decodedLegacySettings.solarGridTariffInr)
        assertNull(decodedLegacySettings.solarCostPerKwhInr)
        val invalidSettings = JSONObject(encodedSettings.toString())
            .put("solarSharePercent", 150.0)
            .put("solarGridTariffInr", -1.0)
        val decodedInvalidSettings = SyncEntityMapper.decodeSettings(invalidSettings)
        assertNull(decodedInvalidSettings.solarSharePercent)
        assertNull(decodedInvalidSettings.solarGridTariffInr)

        // Unset Milestone 6 nullable fields are omitted so the Firestore rules
        // keep full payloads inside the expression evaluation budget.
        val unsetVehicle = SyncEntityMapper.encodeVehicle(vehicle())
        listOf(
            "batteryPurchasePriceInr", "batteryDepositInr", "subscriptionPaymentInr",
            "subscriptionFrequency", "subscriptionDurationMonths",
            "batteryReplacementResponsibility", "batteryReplacementOwnerSharePct",
            "petrolReferencePriceInr", "ownershipPeriodYears", "evElectricityPriceInr",
            "petrolPriceInr", "evAnnualMaintenanceInr", "petrolAnnualMaintenanceInr",
            "evOtherAnnualCostInr",
        ).forEach { assertFalse("expected omitted: $it", unsetVehicle.has(it)) }
        val unsetSettings = SyncEntityMapper.encodeSettings(SettingsEntity())
        listOf("solarSharePercent", "solarGridTariffInr", "solarCostPerKwhInr")
            .forEach { assertFalse("expected omitted: $it", unsetSettings.has(it)) }
    }

    @Test
    fun `child records reference vehicle sync id instead of local id`() {
        val usage = UsageEntry(
            id = "U1",
            date = "2026-01-10",
            vehicleId = "Vh1",
            odometer = 1250.0,
            fillType = FILL_FULL_TANK,
            energyAdded = 10.0,
            unitPrice = 100.0,
            remarks = "Full",
            createdAt = 55L,
            includeInMileage = false,
            distanceKm = 120.5,
            hoursUsed = null,
        )
        val encodedUsage = SyncEntityMapper.encodeUsage(usage, "vehicle-sync-id")
        assertEquals("vehicle-sync-id", encodedUsage.getString("vehicleSyncId"))
        assertFalse(encodedUsage.has("vehicleId"))
        assertFalse(encodedUsage.has("id"))
        val decodedUsage = SyncEntityMapper.decodeUsage("local-u", "local-v", encodedUsage)
        assertEquals("local-v", decodedUsage.vehicleId)
        assertEquals(120.5, decodedUsage.distanceKm!!, 0.0)
        assertFalse(decodedUsage.includeInMileage)

        val maintenance = MaintenanceEntry(
            id = "M1",
            date = "2026-01-15",
            vehicleId = "Vh1",
            odometer = 1300.0,
            category = "Oil Change",
            description = "Oil",
            amount = 1200.0,
            parts = "Oil 3.5L\nFilter",
            createdAt = 77L,
        )
        val decodedMaintenance = SyncEntityMapper.decodeMaintenance(
            "local-m",
            "local-v",
            SyncEntityMapper.encodeMaintenance(maintenance, "vehicle-sync-id"),
        )
        assertEquals("local-v", decodedMaintenance.vehicleId)
        assertEquals("Oil 3.5L\nFilter", decodedMaintenance.parts)

        val price = PriceEntry("P1", "Petrol", "2026-01-01", 104.5, "note")
        val decodedPrice = SyncEntityMapper.decodePrice(
            "local-p",
            SyncEntityMapper.encodePrice(price),
        )
        assertEquals(104.5, decodedPrice.price, 0.0)
        assertEquals("Petrol", decodedPrice.energySource)

        val calibration = CalibrationPoint("C1", "Vh1", 58.4, 100.0, "full", recordedAt = 99L)
        val decodedCalibration = SyncEntityMapper.decodeCalibration(
            "local-c",
            "local-v",
            SyncEntityMapper.encodeCalibration(calibration, "vehicle-sync-id"),
        )
        assertEquals("local-v", decodedCalibration.vehicleId)
        assertEquals(99L, decodedCalibration.recordedAt)

        val reserve = ReserveEvent("R1", "Vh1", "2026-01-20", 1350.0, "reserve", createdAt = 111L)
        val decodedReserve = SyncEntityMapper.decodeReserve(
            "local-r",
            "local-v",
            SyncEntityMapper.encodeReserve(reserve, "vehicle-sync-id"),
        )
        assertEquals("local-v", decodedReserve.vehicleId)
        assertEquals(1350.0, decodedReserve.odometer, 0.0)
    }

    @Test
    fun `canonical json and hash are stable regardless of key order and number formatting`() {
        val a = JSONObject().put("b", 2).put("a", "x").put("c", 1.0)
        val b = JSONObject("{ \"c\": 1, \"a\": \"x\", \"b\": 2 }")
        assertEquals(SyncEntityMapper.canonicalJson(a), SyncEntityMapper.canonicalJson(b))
        assertEquals(
            SyncEntityMapper.contentHash(false, SyncEntityMapper.canonicalJson(a)),
            SyncEntityMapper.contentHash(false, SyncEntityMapper.canonicalJson(b)),
        )
        assertTrue(
            SyncEntityMapper.contentHash(false, "{\"a\":1}") !=
                SyncEntityMapper.contentHash(true, "{\"a\":1}"),
        )
    }

    @Test
    fun `three way merge preserves non-overlapping fields and reports conflicts`() {
        val base = "{\"name\":\"Base\",\"notes\":\"n0\",\"color\":\"blue\"}"
        val local = "{\"name\":\"Local\",\"notes\":\"n0\",\"color\":\"red\"}"
        val remote = "{\"name\":\"Remote\",\"notes\":\"n1\",\"color\":\"blue\"}"
        // The first merge below has different changed fields after adjusting
        // remote to keep its base name:

        val merged = SyncEntityMapper.mergeFields(base, local, remote)

        assertEquals(1, merged.conflicts)
        val out = JSONObject(merged.payloadJson)
        assertEquals("Remote", out.getString("name"))
        assertEquals("n1", out.getString("notes"))
        assertEquals("red", out.getString("color"))

        val clean = SyncEntityMapper.mergeFields(
            base,
            "{\"name\":\"Local\",\"notes\":\"n0\",\"color\":\"blue\"}",
            "{\"name\":\"Base\",\"notes\":\"n1\",\"color\":\"blue\"}",
        )
        assertEquals(0, clean.conflicts)
        val cleanOut = JSONObject(clean.payloadJson)
        assertEquals("Local", cleanOut.getString("name"))
        assertEquals("n1", cleanOut.getString("notes"))
    }

    @Test
    fun `settings and schedule map with fixed schema fields and defaults`() {
        val s = SettingsEntity(
            warnDays = 7,
            warnKm = 300,
            maintenanceCategories = "Oil Change\nTyres",
            reservePercent = 22.5,
        )
        val encodedSettings = SyncEntityMapper.encodeSettings(s)
        assertEquals(22.5, encodedSettings.getDouble("reservePercent"), 1e-9)
        val decodedSettings = SyncEntityMapper.decodeSettings(JSONObject(encodedSettings.toString()))
        assertEquals(7, decodedSettings.warnDays)
        assertEquals(300, decodedSettings.warnKm)
        assertEquals("Oil Change\nTyres", decodedSettings.maintenanceCategories)
        assertEquals(22.5, decodedSettings.reservePercent, 1e-9)

        val legacy = JSONObject(encodedSettings.toString())
        legacy.remove("reservePercent")
        assertEquals(15.0, SyncEntityMapper.decodeSettings(legacy).reservePercent, 1e-9)

        val invalid = JSONObject(encodedSettings.toString()).put("reservePercent", 75.0)
        assertEquals(15.0, SyncEntityMapper.decodeSettings(invalid).reservePercent, 1e-9)

        val schedule = com.fleetpulse.app.data.db.MaintenanceSchedule(
            vehicleId = "Vh1",
            category = "Oil Change",
            everyKm = 4500.0,
            everyMonths = 6,
            baselineDate = "2026-01-01",
            baselineOdometer = 1000.0,
            updatedAt = 444L,
        )
        val encoded = SyncEntityMapper.encodeSchedule(schedule, "vehicle-sync")
        assertEquals("vehicle-sync", encoded.getString("vehicleSyncId"))
        val decoded = SyncEntityMapper.decodeSchedule("local-v", encoded)
        assertEquals("local-v", decoded.vehicleId)
        assertEquals(4500.0, decoded.everyKm!!, 0.0)
        assertNull(decoded.everyDays)
        assertEquals(SyncEntityTypes.SETTINGS_SYNC_ID, "settings")
    }

    @Test
    fun `battery generations and replacement records round trip with legacy defaults`() {
        val genVehicle = vehicle().copy(currentBatteryGeneration = 3)
        val encodedVehicle = SyncEntityMapper.canonicalJson(SyncEntityMapper.encodeVehicle(genVehicle))
        assertEquals(3, SyncEntityMapper.decodeVehicle("v", JSONObject(encodedVehicle)).currentBatteryGeneration)
        val oldVehicle = JSONObject(encodedVehicle)
        oldVehicle.remove("currentBatteryGeneration")
        assertEquals(1, SyncEntityMapper.decodeVehicle("v", oldVehicle).currentBatteryGeneration)

        val usage = UsageEntry(
            id = "U1",
            date = "2026-11-01",
            vehicleId = "Vh1",
            odometer = 1200.0,
            fillType = FILL_FULL_TANK,
            energyAdded = 10.0,
            batteryGeneration = 2,
        )
        val encodedUsage = SyncEntityMapper.encodeUsage(usage, "vehicle-sync")
        val decodedUsage = SyncEntityMapper.decodeUsage("u", "local-v", encodedUsage)
        assertEquals(2, decodedUsage.batteryGeneration)
        val oldUsage = JSONObject(encodedUsage.toString())
        oldUsage.remove("batteryGeneration")
        assertEquals(1, SyncEntityMapper.decodeUsage("u", "local-v", oldUsage).batteryGeneration)

        val point = CalibrationPoint(
            id = "C1",
            vehicleId = "Vh1",
            voltage = 54.0,
            percent = 100.0,
            batteryGeneration = 2,
        )
        val encodedPoint = SyncEntityMapper.encodeCalibration(point, "vehicle-sync")
        assertEquals(2, SyncEntityMapper.decodeCalibration("c", "local-v", encodedPoint).batteryGeneration)
        val oldPoint = JSONObject(encodedPoint.toString())
        oldPoint.remove("batteryGeneration")
        assertEquals(1, SyncEntityMapper.decodeCalibration("c", "local-v", oldPoint).batteryGeneration)

        val replacement = BatteryReplacement(
            id = "BR-local",
            vehicleId = "Vh1",
            replacedOn = "2026-11-02",
            odometer = 1300.0,
            generation = 2,
            previousCapacityKwh = 3.0,
            newCapacityKwh = 3.6,
            costInr = 45_000.0,
            baselineFullChargeVoltage = 67.4,
            notes = "Replaced",
            createdAt = 1234L,
        )
        val encodedReplacement = SyncEntityMapper.canonicalJson(
            SyncEntityMapper.encodeBatteryReplacement(replacement, "vehicle-sync"),
        )
        assertFalse(encodedReplacement.contains("\"id\""))
        assertFalse(encodedReplacement.contains("isSample"))
        val decodedReplacement = SyncEntityMapper.decodeBatteryReplacement(
            "BR-new",
            "local-vehicle",
            JSONObject(encodedReplacement),
        )
        assertEquals("BR-new", decodedReplacement.id)
        assertEquals("local-vehicle", decodedReplacement.vehicleId)
        assertEquals("2026-11-02", decodedReplacement.replacedOn)
        assertEquals(1300.0, decodedReplacement.odometer!!, 0.0)
        assertEquals(2, decodedReplacement.generation)
        assertEquals(3.0, decodedReplacement.previousCapacityKwh!!, 0.0)
        assertEquals(3.6, decodedReplacement.newCapacityKwh!!, 0.0)
        assertEquals(45_000.0, decodedReplacement.costInr!!, 0.0)
        assertEquals(67.4, decodedReplacement.baselineFullChargeVoltage!!, 0.0)
        assertEquals("Replaced", decodedReplacement.notes)
        assertEquals(1234L, decodedReplacement.createdAt)
        assertEquals("vehicle-sync", JSONObject(encodedReplacement).getString("vehicleSyncId"))

        val legacyReplacement = SyncEntityMapper.decodeBatteryReplacement(
            "BR-legacy",
            "Vh1",
            JSONObject("{\"replacedOn\":\"2026-11-02\",\"notes\":\"\"}"),
        )
        assertEquals(2, legacyReplacement.generation)
        assertNull(legacyReplacement.odometer)
        assertNull(legacyReplacement.newCapacityKwh)
    }
}
