package com.fleetpulse.app.data.backup

import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITY_SHARED
import com.fleetpulse.app.data.db.OWNERSHIP_BAAS
import com.fleetpulse.app.data.db.OWNERSHIP_CONVENTIONAL
import com.fleetpulse.app.data.db.SUBSCRIPTION_QUARTERLY
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.domain.SampleData
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {

    private fun sampleInput() = BackupBuildInput(
        vehicles = SampleData.vehicles(),
        usage = SampleData.usageEntries(),
        maintenance = SampleData.maintenanceEntries(),
        prices = SampleData.priceHistory(),
        calibration = SampleData.calibration(),
        settings = SampleData.settings(),
    )

    private fun sampleNativeJson(): String = BackupManager.buildJson(sampleInput())

    private fun dataOf(json: String): JSONObject = JSONObject(json).getJSONObject("data")

    @Test
    fun `native v2 round trip preserves every collection`() {
        val original = sampleInput()
        val parsed = BackupManager.parse(sampleNativeJson()).getOrThrow()

        assertEquals(original.vehicles.size, parsed.vehicles.size)
        assertEquals(original.usage.size, parsed.usage.size)
        assertEquals(original.maintenance.size, parsed.maintenance.size)
        assertEquals(original.prices.size, parsed.prices.size)
        assertEquals(original.calibration.size, parsed.calibration.size)
        assertTrue(parsed.usage.all { it.isSample })
        assertTrue(parsed.usage.all { it.includeInMileage })
        assertTrue(parsed.vehicles.all { it.isSample })
        assertEquals("Demo EV 1", parsed.vehicles.first().name)
        assertEquals(3.12, parsed.vehicles.first().batteryCapacity ?: 0.0, 0.0001)
        assertEquals(89.0, parsed.settings.chargerEfficiency, 0.0001)
        assertEquals("2026-10", parsed.settings.chartStartMonth)
        assertEquals(original.settings.maintenanceCategories, parsed.settings.maintenanceCategories)
        assertEquals(15.0, parsed.settings.reservePercent, 0.0)
    }

    @Test
    fun `reserve percent round trips and legacy backups default to 15`() {
        val input = sampleInput().copy(settings = SampleData.settings().copy(reservePercent = 27.5))
        val json = BackupManager.buildJson(input)
        assertEquals(27.5, dataOf(json).getJSONObject("settings").getDouble("reservePercent"), 1e-9)
        val parsed = BackupManager.parse(json).getOrThrow()
        assertEquals(27.5, parsed.settings.reservePercent, 1e-9)

        val legacy = dataOf(sampleNativeJson())
        legacy.getJSONObject("settings").remove("reservePercent")
        assertEquals(15.0, BackupManager.parse(legacy.toString()).getOrThrow().settings.reservePercent, 1e-9)

        val invalid = dataOf(sampleNativeJson())
        invalid.getJSONObject("settings").put("reservePercent", 75.0)
        assertEquals(15.0, BackupManager.parse(invalid.toString()).getOrThrow().settings.reservePercent, 1e-9)
    }

    @Test
    fun `ownership and solar assumptions round trip and older backups default safely`() {
        val originalVehicle = SampleData.vehicles().first().copy(
            ownershipModel = OWNERSHIP_BAAS,
            batteryPurchasePriceInr = 60_000.0,
            batteryDepositInr = 5_000.0,
            subscriptionPaymentInr = 1_500.0,
            subscriptionFrequency = SUBSCRIPTION_QUARTERLY,
            subscriptionDurationMonths = 36.0,
            batteryReplacementResponsibility = BATTERY_RESPONSIBILITY_SHARED,
            batteryReplacementOwnerSharePct = 40.0,
            petrolReferencePriceInr = 95_000.0,
            ownershipPeriodYears = 6.0,
            evElectricityPriceInr = 9.5,
            petrolPriceInr = 105.0,
            evAnnualMaintenanceInr = 2_000.0,
            petrolAnnualMaintenanceInr = 3_500.0,
            evOtherAnnualCostInr = 750.0,
        )
        val originalSettings = SampleData.settings().copy(
            solarChargingEnabled = true,
            solarPrimarilySolar = true,
            solarSharePercent = 35.0,
            solarGridTariffInr = 9.0,
            solarCostPerKwhInr = 1.75,
        )
        val input = sampleInput().copy(
            vehicles = listOf(originalVehicle) + SampleData.vehicles().drop(1),
            settings = originalSettings,
        )
        val parsed = BackupManager.parse(BackupManager.buildJson(input)).getOrThrow()
        val vehicle = parsed.vehicles.first()
        assertEquals(OWNERSHIP_BAAS, vehicle.ownershipModel)
        assertEquals(60_000.0, vehicle.batteryPurchasePriceInr!!, 1e-9)
        assertEquals(5_000.0, vehicle.batteryDepositInr!!, 1e-9)
        assertEquals(1_500.0, vehicle.subscriptionPaymentInr!!, 1e-9)
        assertEquals(SUBSCRIPTION_QUARTERLY, vehicle.subscriptionFrequency)
        assertEquals(36.0, vehicle.subscriptionDurationMonths!!, 1e-9)
        assertEquals(BATTERY_RESPONSIBILITY_SHARED, vehicle.batteryReplacementResponsibility)
        assertEquals(40.0, vehicle.batteryReplacementOwnerSharePct!!, 1e-9)
        assertEquals(95_000.0, vehicle.petrolReferencePriceInr!!, 1e-9)
        assertEquals(6.0, vehicle.ownershipPeriodYears!!, 1e-9)
        assertEquals(9.5, vehicle.evElectricityPriceInr!!, 1e-9)
        assertEquals(105.0, vehicle.petrolPriceInr!!, 1e-9)
        assertEquals(2_000.0, vehicle.evAnnualMaintenanceInr!!, 1e-9)
        assertEquals(3_500.0, vehicle.petrolAnnualMaintenanceInr!!, 1e-9)
        assertEquals(750.0, vehicle.evOtherAnnualCostInr!!, 1e-9)
        assertTrue(parsed.settings.solarChargingEnabled)
        assertTrue(parsed.settings.solarPrimarilySolar)
        assertEquals(35.0, parsed.settings.solarSharePercent!!, 1e-9)
        assertEquals(9.0, parsed.settings.solarGridTariffInr!!, 1e-9)
        assertEquals(1.75, parsed.settings.solarCostPerKwhInr!!, 1e-9)

        val legacy = dataOf(BackupManager.buildJson(input))
        val legacyVehicle = legacy.getJSONArray("vehicles").getJSONObject(0)
        listOf(
            "ownershipModel", "batteryPurchasePriceInr", "batteryDepositInr",
            "subscriptionPaymentInr", "subscriptionFrequency", "subscriptionDurationMonths",
            "batteryReplacementResponsibility", "batteryReplacementOwnerSharePct",
            "petrolReferencePriceInr", "ownershipPeriodYears", "evElectricityPriceInr",
            "petrolPriceInr", "evAnnualMaintenanceInr", "petrolAnnualMaintenanceInr",
            "evOtherAnnualCostInr",
        ).forEach { legacyVehicle.remove(it) }
        val legacySettings = legacy.getJSONObject("settings")
        listOf(
            "solarChargingEnabled", "solarPrimarilySolar", "solarSharePercent",
            "solarGridTariffInr", "solarCostPerKwhInr",
        ).forEach { legacySettings.remove(it) }
        val legacyParsed = BackupManager.parse(legacy.toString()).getOrThrow()
        val legacyEv = legacyParsed.vehicles.first()
        assertEquals(OWNERSHIP_CONVENTIONAL, legacyEv.ownershipModel)
        assertNull(legacyEv.batteryPurchasePriceInr)
        assertNull(legacyEv.subscriptionPaymentInr)
        assertNull(legacyEv.petrolReferencePriceInr)
        assertFalse(legacyParsed.settings.solarChargingEnabled)
        assertFalse(legacyParsed.settings.solarPrimarilySolar)
        assertNull(legacyParsed.settings.solarSharePercent)
        assertNull(legacyParsed.settings.solarGridTariffInr)
        assertNull(legacyParsed.settings.solarCostPerKwhInr)
    }

    @Test
    fun `battery percentages survive a v5 round trip and stay absent when missing`() {
        val usage = SampleData.usageEntries().mapIndexed { index, entry ->
            if (index == 0) entry.copy(socBefore = 20.0, socAfter = 96.5) else entry
        }
        val json = BackupManager.buildJson(sampleInput().copy(usage = usage))
        assertEquals(BackupManager.VERSION, JSONObject(json).getInt("version"))

        val parsed = BackupManager.parse(json).getOrThrow()
        assertEquals(20.0, parsed.usage.first().socBefore!!, 1e-9)
        assertEquals(96.5, parsed.usage.first().socAfter!!, 1e-9)
        assertNull(parsed.usage.drop(1).first().socBefore)

        val legacy = dataOf(sampleNativeJson())
        val legacyUsage = legacy.getJSONArray("usageEntries").getJSONObject(0)
        legacyUsage.remove("socBefore")
        legacyUsage.remove("socAfter")
        val legacyParsed = BackupManager.parse(legacy.toString()).getOrThrow()
        assertNull(legacyParsed.usage.first().socBefore)
        assertNull(legacyParsed.usage.first().socAfter)
    }

    @Test
    fun `mileage eligibility is preserved and legacy backups default to included`() {
        val data = dataOf(sampleNativeJson())
        data.getJSONArray("usageEntries").getJSONObject(0).put("includeInMileage", false)
        val parsed = BackupManager.parse(data.toString()).getOrThrow()
        assertFalse(parsed.usage.first().includeInMileage)
        assertTrue(parsed.usage.drop(1).all { it.includeInMileage })

        val legacy = dataOf(sampleNativeJson())
        legacy.getJSONArray("usageEntries").getJSONObject(0).remove("includeInMileage")
        val legacyParsed = BackupManager.parse(legacy.toString()).getOrThrow()
        assertTrue(legacyParsed.usage.first().includeInMileage)
    }

    @Test
    fun `legacy raw v4 state is accepted`() {
        val rawState = dataOf(sampleNativeJson()).toString()
        val parsed = BackupManager.parse(rawState).getOrThrow()
        assertEquals(SampleData.vehicles().size, parsed.vehicles.size)
        assertTrue(parsed.vehicles.any { it.name == "Demo Petrol" })
        assertEquals(89.0, parsed.settings.chargerEfficiency, 0.0001)
    }

    @Test
    fun `v6 preserves reserve readings calibration timestamps and hint threshold`() {
        val vehicleId = SampleData.vehicles().first().id
        val calibration = SampleData.calibration().mapIndexed { index, point ->
            if (index == 0) point.copy(recordedAt = 1_710_000_000_000) else point
        }
        val reserve = listOf(
            ReserveEvent(
                id = "res_test",
                vehicleId = vehicleId,
                date = "2026-11-05",
                odometer = 12_345.5,
                remarks = "reserve light on",
                createdAt = 1_720_000_000_000,
            ),
        )
        val input = sampleInput().copy(
            calibration = calibration,
            reserveEvents = reserve,
            settings = SampleData.settings().copy(lowEfficiencyWarningPct = 25.0),
        )
        val json = BackupManager.buildJson(input)
        assertEquals(BackupManager.VERSION, JSONObject(json).getInt("version"))

        val parsed = BackupManager.parse(json).getOrThrow()
        assertEquals(1, parsed.reserveEvents.size)
        assertEquals(12_345.5, parsed.reserveEvents.first().odometer, 1e-9)
        assertEquals("reserve light on", parsed.reserveEvents.first().remarks)
        assertEquals(1_710_000_000_000, parsed.calibration.first { it.recordedAt != null }.recordedAt)
        assertNull(parsed.calibration.last().recordedAt)
        assertEquals(25.0, parsed.settings.lowEfficiencyWarningPct, 1e-9)
    }

    @Test
    fun `legacy backups without reserve readings default to empty`() {
        val data = dataOf(sampleNativeJson())
        data.remove("reserveEvents")
        data.getJSONObject("settings").remove("lowEfficiencyWarningPct")
        val parsed = BackupManager.parse(data.toString()).getOrThrow()

        assertTrue(parsed.reserveEvents.isEmpty())
        assertEquals(20.0, parsed.settings.lowEfficiencyWarningPct, 1e-9)
    }

    @Test
    fun `malformed json is rejected`() {
        assertTrue(BackupManager.parse("{not valid json").isFailure)
        assertTrue(BackupManager.parse("[]").isFailure)
    }

    @Test
    fun `usage referencing a missing vehicle is rejected instead of silently dropped`() {
        val data = dataOf(sampleNativeJson())
        data.getJSONArray("usageEntries").getJSONObject(0).put("vehicleId", "Vh-missing")
        val result = BackupManager.parse(data.toString())
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("not in the backup"))
    }

    @Test
    fun `duplicate vehicle ids are rejected`() {
        val data = dataOf(sampleNativeJson())
        val vehicles = data.getJSONArray("vehicles")
        vehicles.getJSONObject(1).put("id", vehicles.getJSONObject(0).getString("id"))
        assertTrue(BackupManager.parse(data.toString()).isFailure)
    }

    @Test
    fun `invalid dates are rejected`() {
        val data = dataOf(sampleNativeJson())
        data.getJSONArray("usageEntries").getJSONObject(0).put("date", "2026-02-30")
        val result = BackupManager.parse(data.toString())
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("invalid dates"))
    }

    @Test
    fun `empty dataset with settings is valid`() {
        val parsed = BackupManager.parse(
            BackupManager.buildJson(
                BackupBuildInput(
                    vehicles = emptyList(),
                    usage = emptyList(),
                    maintenance = emptyList(),
                    prices = emptyList(),
                    calibration = emptyList(),
                    settings = SettingsEntity(),
                ),
            ),
        ).getOrThrow()
        assertTrue(parsed.vehicles.isEmpty())
        assertTrue(parsed.usage.isEmpty())
        assertEquals(SettingsEntity().chartStartMonth, parsed.settings.chartStartMonth)
    }

    @Test
    fun `blank energy source is rejected`() {
        val data = dataOf(sampleNativeJson())
        data.getJSONArray("vehicles").getJSONObject(0).put("energySource", "")
        assertFalse(BackupManager.parse(data.toString()).isSuccess)
    }

    @Test
    fun `v3 backup preserves universal vehicle and hours fields`() {
        val input = BackupBuildInput(
            vehicles = listOf(
                Vehicle(
                    id = "v1",
                    name = "Tractor",
                    type = "Agricultural Tractor",
                    energySource = SOURCE_PETROL,
                    category = "agricultural",
                    subcategory = "agricultural_tractor",
                    trackingBasis = "operating_hours",
                    initialOperatingHours = 12.0,
                    referenceRecordId = "rec1",
                    referenceDatabaseVersion = "1.0.0-batch1",
                    referenceRawJson = "{\"id\":\"rec1\"}",
                    referenceOverridesJson = "{\"powertrain.power\": 42.0}",
                    powerKw = 42.0,
                    engineDisplacementCc = 2979.0,
                    torqueNm = 207.0,
                    engineOilGrade = "SAE 15W-40",
                ),
            ),
            usage = listOf(
                UsageEntry(
                    id = "u1",
                    date = "2026-11-20",
                    vehicleId = "v1",
                    odometer = 0.0,
                    hoursUsed = 3.5,
                    fillType = FILL_FULL_TANK,
                    unitPrice = 100.0,
                    distanceKm = 0.0,
                ),
            ),
            maintenance = emptyList(),
            prices = emptyList(),
            calibration = emptyList(),
            settings = SettingsEntity(),
        )
        val parsed = BackupManager.parse(BackupManager.buildJson(input)).getOrThrow()
        val v = parsed.vehicles.single()
        assertEquals("agricultural", v.category)
        assertEquals("operating_hours", v.trackingBasis)
        assertEquals(12.0, v.initialOperatingHours)
        assertEquals("rec1", v.referenceRecordId)
        assertEquals("1.0.0-batch1", v.referenceDatabaseVersion)
        assertEquals(42.0, v.powerKw)
        val u = parsed.usage.single()
        assertEquals(3.5, u.hoursUsed)
        assertEquals(0.0, u.distanceKm)
    }

    @Test
    fun `legacy v2 backup imports with defaults`() {
        val data = dataOf(sampleNativeJson())
        data.put("version", 2)
        // A legacy v2 backup predates the universal taxonomy, the tracking
        // basis and the distance/hours columns. Strip them so the parser has
        // to supply its documented defaults.
        data.getJSONArray("vehicles").let { vehicles ->
            for (i in 0 until vehicles.length()) {
                vehicles.getJSONObject(i).apply {
                    remove("category")
                    remove("trackingBasis")
                }
            }
        }
        data.getJSONArray("usageEntries").let { entries ->
            for (i in 0 until entries.length()) {
                entries.getJSONObject(i).apply {
                    remove("distanceKm")
                    remove("hoursUsed")
                }
            }
        }
        val parsed = BackupManager.parse(data.toString()).getOrThrow()
        assertTrue(parsed.vehicles.isNotEmpty())
        val v = parsed.vehicles.first()
        assertEquals("two_wheeler", v.category)
        assertEquals("distance_km", v.trackingBasis)
        assertTrue(parsed.usage.isNotEmpty())
        // Absent distance/hours stay null so CalcEngine keeps deriving
        // distance from odometer deltas and the log shows the odometer.
        assertTrue(parsed.usage.all { it.hoursUsed == null && it.distanceKm == null })
        assertTrue(parsed.vehicles.all { it.category.isNotBlank() })
    }

    @Test
    fun `null distance and hours survive a native round trip`() {
        // BUG-02: the writer emits JSONObject.NULL; the parser must not
        // coerce it to 0.0 or every restore reports 0 km driven.
        val original = sampleInput()
        val expectedDistance = original.usage.map { it.distanceKm }
        val expectedHours = original.usage.map { it.hoursUsed }
        assertTrue(expectedDistance.any { it == null })
        assertTrue(expectedHours.any { it == null })
        assertTrue(expectedHours.any { it != null })

        val parsed = BackupManager.parse(sampleNativeJson()).getOrThrow()
        assertEquals(expectedDistance, parsed.usage.map { it.distanceKm })
        assertEquals(expectedHours, parsed.usage.map { it.hoursUsed })

        val json = JSONObject(sampleNativeJson())
        val entries = json.getJSONObject("data").getJSONArray("usageEntries")
        assertTrue(
            (0 until entries.length()).all { i ->
                entries.getJSONObject(i).isNull("distanceKm") == (expectedDistance[i] == null) &&
                    entries.getJSONObject(i).isNull("hoursUsed") == (expectedHours[i] == null)
            },
        )
    }

    @Test
    fun `missing distance and hours keys are treated as null not zero`() {
        val data = dataOf(sampleNativeJson())
        val entry = data.getJSONArray("usageEntries").getJSONObject(0)
        entry.remove("distanceKm")
        entry.remove("hoursUsed")
        val parsed = BackupManager.parse(data.toString()).getOrThrow()
        assertNull(parsed.usage.first().distanceKm)
        assertNull(parsed.usage.first().hoursUsed)
    }

    @Test
    fun `explicit zero distance is still preserved as zero`() {
        val data = dataOf(sampleNativeJson())
        val entry = data.getJSONArray("usageEntries").getJSONObject(0)
        entry.put("distanceKm", 0.0)
        entry.put("hoursUsed", 0.0)
        val parsed = BackupManager.parse(data.toString()).getOrThrow()
        assertEquals(0.0, parsed.usage.first().distanceKm!!, 0.0001)
        assertEquals(0.0, parsed.usage.first().hoursUsed!!, 0.0001)
    }

    @Test
    fun `null string fields stay null instead of becoming the text null`() {
        val data = dataOf(sampleNativeJson())
        val v = data.getJSONArray("vehicles").getJSONObject(0)
        STRING_NULLABLE_FIELDS.forEach { v.put(it, JSONObject.NULL) }
        val parsed = BackupManager.parse(data.toString()).getOrThrow()
        val first = parsed.vehicles.first()
        assertNull(first.axleConfiguration)
        assertNull(first.engineOilGrade)
        assertNull(first.referenceRecordId)
        assertNull(first.referenceDatabaseVersion)
        assertNull(first.referenceRawJson)
        assertNull(first.referenceOverridesJson)
        assertEquals("", first.subcategory)
    }

    @Test
    fun `literal null strings written by earlier restores self-heal to null`() {
        val data = dataOf(sampleNativeJson())
        val v = data.getJSONArray("vehicles").getJSONObject(0)
        STRING_NULLABLE_FIELDS.forEach { v.put(it, "null") }
        v.put("subcategory", "null")
        val parsed = BackupManager.parse(data.toString()).getOrThrow()
        val first = parsed.vehicles.first()
        assertNull(first.axleConfiguration)
        assertNull(first.engineOilGrade)
        assertNull(first.referenceRecordId)
        assertNull(first.referenceDatabaseVersion)
        assertNull(first.referenceRawJson)
        assertNull(first.referenceOverridesJson)
        assertEquals("", first.subcategory)
    }

    @Test
    fun `genuine string values survive next to null handling`() {
        val data = dataOf(sampleNativeJson())
        val v = data.getJSONArray("vehicles").getJSONObject(0)
        v.put("engineOilGrade", "SAE 15W-40")
        v.put("axleConfiguration", "4x2")
        v.put("subcategory", "commute_ev")
        val parsed = BackupManager.parse(data.toString()).getOrThrow()
        val first = parsed.vehicles.first()
        assertEquals("SAE 15W-40", first.engineOilGrade)
        assertEquals("4x2", first.axleConfiguration)
        assertEquals("commute_ev", first.subcategory)
    }

    private companion object {
        val STRING_NULLABLE_FIELDS = listOf(
            "axleConfiguration",
            "engineOilGrade",
            "referenceRecordId",
            "referenceDatabaseVersion",
            "referenceRawJson",
            "referenceOverridesJson",
        )
    }
}
