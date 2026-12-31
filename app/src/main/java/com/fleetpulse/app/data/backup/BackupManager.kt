package com.fleetpulse.app.data.backup

import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.DEFAULT_BATTERY_GENERATION
import com.fleetpulse.app.data.db.DEFAULT_CATEGORY_TEXT
import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.MaintenanceSchedule
import com.fleetpulse.app.data.db.BATTERY_RESPONSIBILITIES
import com.fleetpulse.app.data.db.OWNERSHIP_BAAS
import com.fleetpulse.app.data.db.OWNERSHIP_CONVENTIONAL
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SUBSCRIPTION_FREQUENCIES
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.SyncEntityTypes
import com.fleetpulse.app.data.db.SyncRecord
import com.fleetpulse.app.data.db.SyncStates
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.domain.EvalResult
import com.fleetpulse.app.support.BuildInfo
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

data class BackupPayload(
    val vehicles: List<Vehicle>,
    val usage: List<UsageEntry>,
    val maintenance: List<MaintenanceEntry>,
    val prices: List<PriceEntry>,
    val calibration: List<CalibrationPoint>,
    val settings: SettingsEntity,
    val reserveEvents: List<ReserveEvent> = emptyList(),
    val maintenanceSchedules: List<MaintenanceSchedule> = emptyList(),
    /** Stable sync IDs/conflict bases from a v8 backup (optional). */
    val syncRecords: List<SyncRecord> = emptyList(),
    /** Milestone 8 battery replacement records (optional in older backups). */
    val batteryReplacements: List<BatteryReplacement> = emptyList(),
)

data class BackupBuildInput(
    val vehicles: List<Vehicle>,
    val usage: List<UsageEntry>,
    val maintenance: List<MaintenanceEntry>,
    val prices: List<PriceEntry>,
    val calibration: List<CalibrationPoint>,
    val settings: SettingsEntity,
    val reserveEvents: List<ReserveEvent> = emptyList(),
    val maintenanceSchedules: List<MaintenanceSchedule> = emptyList(),
    val syncRecords: List<SyncRecord> = emptyList(),
    val batteryReplacements: List<BatteryReplacement> = emptyList(),
)

/**
 * Versioned, documented backup format.
 *
 * v2 (native):
 * {
 *   "format": "fleetpulse-backup", "version": 2, "exportedAt": ISO-8601,
 *   "data": { "vehicles": [...], "usageEntries": [...], "maintenanceEntries": [...],
 *             "priceHistory": [...], "calibration": [...], "settings": {...} }
 * }
 *
 * The original web app exported its raw state object
 * (top-level vehicles / usageEntries / maintenanceEntries / priceHistory /
 * calibration / settings). That layout is accepted on restore as well, so
 * existing FleetPulse v4 backups continue to work.
 */
object BackupManager {

    const val FORMAT = "fleetpulse-backup"
    const val VERSION = 9

    fun buildJson(input: BackupBuildInput): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", VERSION)
        root.put("exportedAt", Instant.now().toString())
        root.put("app", "FleetPulse Android ${BuildInfo.VERSION_NAME}")

        val data = JSONObject()
        data.put("vehicles", JSONArray().apply { input.vehicles.forEach { put(vehicleJson(it)) } })
        data.put("usageEntries", JSONArray().apply { input.usage.forEach { put(usageJson(it)) } })
        data.put("maintenanceEntries", JSONArray().apply { input.maintenance.forEach { put(maintJson(it)) } })
        data.put("maintenanceSchedules", JSONArray().apply { input.maintenanceSchedules.forEach { put(scheduleJson(it)) } })
        data.put("priceHistory", JSONArray().apply { input.prices.forEach { put(priceJson(it)) } })
        data.put("calibration", JSONArray().apply { input.calibration.forEach { put(calibrationJson(it)) } })
        data.put("reserveEvents", JSONArray().apply { input.reserveEvents.forEach { put(reserveEventJson(it)) } })
        data.put("batteryReplacements", JSONArray().apply { input.batteryReplacements.forEach { put(batteryReplacementJson(it)) } })
        data.put("settings", settingsJson(input.settings))
        data.put(
            "syncRecords",
            JSONArray().apply {
                input.syncRecords
                    .filter { !it.deleted && it.entityType in SyncEntityTypes.ALL }
                    .forEach { put(syncRecordJson(it)) }
            },
        )
        root.put("data", data)
        return root.toString(2)
    }

    fun parse(json: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(json)
        val isNative = root.optString("format") == FORMAT
        val data = if (isNative) {
            val version = root.optInt("version", 0)
            require(version in 1..VERSION) { "Unsupported backup version: $version" }
            root.getJSONObject("data")
        } else {
            // Legacy web state export
            root
        }

        val vehiclesJson = data.optJSONArray("vehicles")
            ?: throw IllegalArgumentException("Backup is missing the vehicles list")
        val usageJson = data.optJSONArray("usageEntries")
            ?: throw IllegalArgumentException("Backup is missing the usage entries list")

        val vehicles = (0 until vehiclesJson.length()).map { i ->
            val o = vehiclesJson.getJSONObject(i)
            val id = o.optString("id").ifBlank { throw IllegalArgumentException("Vehicle #${i + 1} has no ID") }
            require(o.optString("energySource").isNotBlank()) {
                "Vehicle $id has an unknown energy source"
            }
            Vehicle(
                id = id,
                name = o.optString("name").ifBlank { id },
                type = o.optString("type", "Vehicle"),
                energySource = o.optString("energySource"),
                regNo = o.optString("regNo", ""),
                purchaseDate = o.optString("purchaseDate", ""),
                initialOdometer = o.optDouble("initialOdometer", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                initialOperatingHours = o.nullableDouble("initialOperatingHours"),
                batteryCapacity = o.nullableDouble("batteryCapacity"),
                batteryRate = o.nullableDouble("batteryRate"),
                batteryLifeYears = o.nullableDouble("batteryLifeYears"),
                chargeCycles = o.nullableInt("chargeCycles"),
                ratedKmPerCharge = o.nullableDouble("ratedKmPerCharge"),
                dailyKmPlan = o.nullableDouble("dailyKmPlan"),
                acquisitionPriceInr = o.nullableDouble("acquisitionPriceInr"),
                comparablePetrolKmL = o.nullableDouble("comparablePetrolKmL"),
                bepHorizonMonths = o.nullableDouble("bepHorizonMonths"),
                ownershipModel = o.optString("ownershipModel", OWNERSHIP_CONVENTIONAL)
                    .takeIf { it == OWNERSHIP_CONVENTIONAL || it == OWNERSHIP_BAAS }
                    ?: OWNERSHIP_CONVENTIONAL,
                batteryPurchasePriceInr = o.nullableDouble("batteryPurchasePriceInr"),
                batteryDepositInr = o.nullableDouble("batteryDepositInr"),
                subscriptionPaymentInr = o.nullableDouble("subscriptionPaymentInr"),
                subscriptionFrequency = o.nullableString("subscriptionFrequency")
                    ?.takeIf { it in SUBSCRIPTION_FREQUENCIES },
                subscriptionDurationMonths = o.nullableDouble("subscriptionDurationMonths"),
                batteryReplacementResponsibility = o.nullableString("batteryReplacementResponsibility")
                    ?.takeIf { it in BATTERY_RESPONSIBILITIES },
                batteryReplacementOwnerSharePct = o.nullableDouble("batteryReplacementOwnerSharePct")
                    ?.takeIf { it in 0.0..100.0 },
                petrolReferencePriceInr = o.nullableDouble("petrolReferencePriceInr"),
                ownershipPeriodYears = o.nullableDouble("ownershipPeriodYears")?.takeIf { it > 0.0 },
                evElectricityPriceInr = o.nullableDouble("evElectricityPriceInr"),
                petrolPriceInr = o.nullableDouble("petrolPriceInr"),
                evAnnualMaintenanceInr = o.nullableDouble("evAnnualMaintenanceInr"),
                petrolAnnualMaintenanceInr = o.nullableDouble("petrolAnnualMaintenanceInr"),
                evOtherAnnualCostInr = o.nullableDouble("evOtherAnnualCostInr"),
                tankCapacity = o.nullableDouble("tankCapacity"),
                tankCapacityLiters = o.nullableDouble("tankCapacityLiters"),
                cargoCapacityLiters = o.nullableDouble("cargoCapacityLiters"),
                seatingCapacity = o.nullableInt("seatingCapacity"),
                wheelCount = o.nullableInt("wheelCount"),
                axleConfiguration = o.nullableString("axleConfiguration"),
                powerKw = o.nullableDouble("powerKw"),
                engineDisplacementCc = o.nullableDouble("engineDisplacementCc"),
                torqueNm = o.nullableDouble("torqueNm"),
                engineOilGrade = o.nullableString("engineOilGrade"),
                category = o.optString("category", "two_wheeler"),
                subcategory = o.nullableString("subcategory") ?: "",
                trackingBasis = o.optString("trackingBasis", "distance_km"),
                referenceRecordId = o.nullableString("referenceRecordId"),
                referenceDatabaseVersion = o.nullableString("referenceDatabaseVersion"),
                referenceRawJson = o.nullableString("referenceRawJson"),
                referenceOverridesJson = o.nullableString("referenceOverridesJson"),
                color = o.optString("color", "#2563EB"),
                notes = o.optString("notes", ""),
                archived = o.optBoolean("archived", false),
                lastObservedFullChargeVoltage = o.nullableDouble("lastObservedFullChargeVoltage"),
                lastObservedFullChargeAt = o.optLongOrNull("lastObservedFullChargeAt"),
                calibrationRevision = (o.nullableInt("calibrationRevision") ?: 0).coerceAtLeast(0),
                calibrationUpdatedAt = o.optLongOrNull("calibrationUpdatedAt"),
                originalFullChargeVoltage = o.nullableDouble("originalFullChargeVoltage"),
                currentBatteryGeneration = (o.nullableInt("currentBatteryGeneration")
                    ?: DEFAULT_BATTERY_GENERATION).coerceAtLeast(DEFAULT_BATTERY_GENERATION),
                isSample = o.optBoolean("isSample", false),
            )
        }
        require(vehicles.map { it.id }.toSet().size == vehicles.size) { "Duplicate vehicle IDs in backup" }
        val vehicleIds = vehicles.map { it.id }.toSet()

        val usage = (0 until usageJson.length()).mapNotNull { i ->
            val o = usageJson.optJSONObject(i)
                ?: throw IllegalArgumentException("Usage entry #${i + 1} is not an object")
            val id = o.optString("id").ifBlank { "u_${System.nanoTime()}_$i" }
            val vehicleId = o.optString("vehicleId")
            require(vehicleId in vehicleIds) {
                "Usage entry ${o.optString("date")} references a vehicle that is not in the backup: $vehicleId"
            }
            UsageEntry(
                id = id,
                date = o.optString("date"),
                vehicleId = vehicleId,
                odometer = o.nullableDouble("odometer"),
                // Absent/null must stay null: CalcEngine treats a non-null
                // distanceKm as an explicit distance (overriding odometer
                // deltas) and the usage log replaces the odometer with
                // "Operating hours" whenever hoursUsed is non-null.
                distanceKm = o.nullableDouble("distanceKm"),
                hoursUsed = o.nullableDouble("hoursUsed"),
                fillType = o.optString("fillType", "Ride only"),
                energyAdded = o.nullableDouble("energyAdded"),
                voltsBefore = o.nullableDouble("voltsBefore"),
                voltsAfter = o.nullableDouble("voltsAfter"),
                socBefore = o.nullableDouble("socBefore"),
                socAfter = o.nullableDouble("socAfter"),
                unitPrice = o.nullableDouble("unitPrice"),
                remarks = o.optString("remarks", ""),
                isSample = o.optBoolean("isSample", false),
                createdAt = o.optLong("createdAt", i.toLong()),
                // Older backups predate this field; include by default.
                includeInMileage = o.optBoolean("includeInMileage", true),
                batteryGeneration = (o.nullableInt("batteryGeneration")
                    ?: DEFAULT_BATTERY_GENERATION).coerceAtLeast(DEFAULT_BATTERY_GENERATION),
            )
        }
        require(usage.map { it.id }.toSet().size == usage.size) { "Duplicate usage entry IDs in backup" }

        val maintJson = data.optJSONArray("maintenanceEntries") ?: JSONArray()
        val maintenance = (0 until maintJson.length()).mapNotNull { i ->
            val o = maintJson.optJSONObject(i)
                ?: throw IllegalArgumentException("Maintenance entry #${i + 1} is not an object")
            val vehicleId = o.optString("vehicleId")
            require(vehicleId in vehicleIds) {
                "Maintenance entry #${i + 1} references a vehicle that is not in the backup: $vehicleId"
            }
            MaintenanceEntry(
                id = o.optString("id").ifBlank { "m_${System.nanoTime()}_$i" },
                date = o.optString("date"),
                vehicleId = vehicleId,
                odometer = o.optDouble("odometer", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                category = o.optString("category", "Other"),
                description = o.optString("description", ""),
                amount = o.optDouble("amount", 0.0).takeIf { !it.isNaN() } ?: 0.0,
                nextDueDate = o.optString("nextDueDate").takeIf { it.isNotBlank() && it != "null" },
                nextDueKm = o.nullableDouble("nextDueKm"),
                remarks = o.optString("remarks", ""),
                isSample = o.optBoolean("isSample", false),
                createdAt = o.optLong("createdAt", i.toLong()),
                parts = o.optString("parts").takeIf { it.isNotBlank() && it != "null" },
            )
        }
        require(maintenance.map { it.id }.toSet().size == maintenance.size) {
            "Duplicate maintenance entry IDs in backup"
        }

        // v7 service schedules. Older backups simply have no array, so an
        // untouched install still restores with reference-driven schedules.
        val scheduleJsonArray = data.optJSONArray("maintenanceSchedules") ?: JSONArray()
        val schedules = (0 until scheduleJsonArray.length()).mapNotNull { i ->
            val o = scheduleJsonArray.optJSONObject(i)
                ?: throw IllegalArgumentException("Service schedule #${i + 1} is not an object")
            val vehicleId = o.optString("vehicleId")
            require(vehicleId in vehicleIds) {
                "Service schedule #${i + 1} references a vehicle that is not in the backup: $vehicleId"
            }
            MaintenanceSchedule(
                vehicleId = vehicleId,
                category = o.optString("category", "Oil Change").takeIf { it.isNotBlank() } ?: "Oil Change",
                everyKm = o.nullableDouble("everyKm")?.takeIf { it > 0 },
                everyDays = o.nullableInt("everyDays")?.takeIf { it > 0 },
                everyMonths = o.nullableInt("everyMonths")?.takeIf { it > 0 },
                baselineDate = o.optString("baselineDate").takeIf { it.isNotBlank() && it != "null" },
                baselineOdometer = o.nullableDouble("baselineOdometer"),
                source = o.optString("source", "user").takeIf { it.isNotBlank() } ?: "user",
                updatedAt = o.optLong("updatedAt", i.toLong()),
            )
        }
        require(schedules.map { it.vehicleId }.toSet().size == schedules.size) {
            "Duplicate service schedules in backup"
        }

        val priceJson = data.optJSONArray("priceHistory") ?: JSONArray()
        val prices = (0 until priceJson.length()).mapNotNull { i ->
            val o = priceJson.optJSONObject(i)
                ?: throw IllegalArgumentException("Tariff #${i + 1} is not an object")
            val source = o.optString("energySource")
            require(source.isNotBlank()) { "Tariff #${i + 1} has an unknown energy source" }
            PriceEntry(
                id = o.optString("id").ifBlank { "p_${System.nanoTime()}_$i" },
                energySource = source,
                effectiveFrom = o.optString("effectiveFrom"),
                price = o.optDouble("price", 0.0),
                note = o.optString("note", ""),
                isSample = o.optBoolean("isSample", false),
            )
        }
        require(prices.map { it.id }.toSet().size == prices.size) { "Duplicate tariff IDs in backup" }

        val calJson = data.optJSONArray("calibration") ?: JSONArray()
        val calibration = (0 until calJson.length()).mapNotNull { i ->
            val o = calJson.optJSONObject(i)
                ?: throw IllegalArgumentException("Calibration point #${i + 1} is not an object")
            val vehicleId = o.optString("vehicleId")
            require(vehicleId in vehicleIds) {
                "Calibration point #${i + 1} references a vehicle that is not in the backup: $vehicleId"
            }
            CalibrationPoint(
                id = o.optString("id").ifBlank { "cal_${System.nanoTime()}_$i" },
                vehicleId = vehicleId,
                voltage = o.optDouble("voltage", 0.0),
                percent = o.optDouble("percent", 0.0),
                note = o.optString("note", ""),
                isSample = o.optBoolean("isSample", false),
                recordedAt = o.optLongOrNull("recordedAt"),
                batteryGeneration = (o.nullableInt("batteryGeneration")
                    ?: DEFAULT_BATTERY_GENERATION).coerceAtLeast(DEFAULT_BATTERY_GENERATION),
            )
        }
        require(calibration.map { it.id }.toSet().size == calibration.size) {
            "Duplicate calibration point IDs in backup"
        }

        // v9 battery replacements. Older backups omit the array and restore
        // every vehicle/entry/calibration point as generation 1.
        val replacementJson = data.optJSONArray("batteryReplacements") ?: JSONArray()
        val batteryReplacements = (0 until replacementJson.length()).mapNotNull { i ->
            val o = replacementJson.optJSONObject(i)
                ?: throw IllegalArgumentException("Battery replacement #${i + 1} is not an object")
            val vehicleId = o.optString("vehicleId")
            require(vehicleId in vehicleIds) {
                "Battery replacement #${i + 1} references a vehicle that is not in the backup: $vehicleId"
            }
            BatteryReplacement(
                id = o.optString("id").ifBlank { "br_${System.nanoTime()}_$i" },
                vehicleId = vehicleId,
                replacedOn = o.optString("replacedOn"),
                odometer = o.nullableDouble("odometer"),
                generation = (o.nullableInt("generation") ?: 2).coerceAtLeast(2),
                previousCapacityKwh = o.nullableDouble("previousCapacityKwh"),
                newCapacityKwh = o.nullableDouble("newCapacityKwh"),
                costInr = o.nullableDouble("costInr"),
                baselineFullChargeVoltage = o.nullableDouble("baselineFullChargeVoltage"),
                notes = o.optString("notes", ""),
                isSample = o.optBoolean("isSample", false),
                createdAt = o.optLong("createdAt", i.toLong()),
            )
        }
        require(batteryReplacements.map { it.id }.toSet().size == batteryReplacements.size) {
            "Duplicate battery replacement IDs in backup"
        }

        val reserveJson = data.optJSONArray("reserveEvents") ?: JSONArray()
        val reserveEvents = (0 until reserveJson.length()).mapNotNull { i ->
            val o = reserveJson.optJSONObject(i)
                ?: throw IllegalArgumentException("Reserve reading #${i + 1} is not an object")
            val vehicleId = o.optString("vehicleId")
            require(vehicleId in vehicleIds) {
                "Reserve reading #${i + 1} references a vehicle that is not in the backup: $vehicleId"
            }
            ReserveEvent(
                id = o.optString("id").ifBlank { "res_${System.nanoTime()}_$i" },
                vehicleId = vehicleId,
                date = o.optString("date"),
                odometer = o.optDouble("odometer", Double.NaN),
                remarks = o.optString("remarks", ""),
                isSample = o.optBoolean("isSample", false),
                createdAt = o.optLong("createdAt", i.toLong()),
            )
        }
        require(reserveEvents.map { it.id }.toSet().size == reserveEvents.size) {
            "Duplicate reserve reading IDs in backup"
        }
        require(reserveEvents.all { !it.odometer.isNaN() }) {
            "Some reserve readings have no odometer value"
        }

        val syncJson = data.optJSONArray("syncRecords") ?: JSONArray()
        val syncRecords = (0 until syncJson.length()).mapNotNull { i ->
            val o = syncJson.optJSONObject(i) ?: return@mapNotNull null
            val syncId = o.optString("syncId")
            val entityType = o.optString("entityType")
            val localId = o.optString("localId")
            if (syncId.isBlank() || localId.isBlank() || entityType !in SyncEntityTypes.ALL) {
                return@mapNotNull null
            }
            SyncRecord(
                syncId = syncId,
                entityType = entityType,
                localId = localId,
                ownerUid = o.optString("ownerUid").takeIf { it.isNotBlank() && it != "null" },
                createdAt = o.optLong("createdAt", 0L),
                updatedAt = o.optLong("updatedAt", 0L),
                createdBy = o.optString("createdBy").takeIf { it.isNotBlank() && it != "null" },
                lastModifiedBy = o.optString("lastModifiedBy").takeIf { it.isNotBlank() && it != "null" },
                syncState = SyncStates.PENDING,
                deleted = false,
                deletedAt = null,
                schemaVersion = o.optInt("schemaVersion", 1).coerceAtLeast(1),
                remoteRevision = o.optLong("remoteRevision", 0L).coerceAtLeast(0L),
                basePayloadJson = o.optString("basePayloadJson")
                    .takeIf { it.isNotBlank() && it != "null" },
                payloadHash = o.optString("payloadHash").takeIf { it.isNotBlank() && it != "null" },
                lastError = null,
                sharedVehicleId = o.optString("sharedVehicleId")
                    .takeIf { it.isNotBlank() && it != "null" },
            )
        }.let { list ->
            // Keep the first record per entity/local ID and per sync ID.
            val seenKeys = mutableSetOf<Pair<String, String>>()
            val seenIds = mutableSetOf<String>()
            list.filter { seenKeys.add(it.entityType to it.localId) && seenIds.add(it.syncId) }
        }

        val s = data.optJSONObject("settings")
        val bounds = s?.optJSONObject("plausibleBounds")
        val evBounds = bounds?.optJSONObject("Electricity")
        val petBounds = bounds?.optJSONObject("Petrol")
        val categories = s?.optJSONArray("maintenanceCategories")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { c -> c.isNotBlank() } }
        }?.takeIf { it.isNotEmpty() } ?: DEFAULT_CATEGORY_TEXT.split("\n")

        val settings = SettingsEntity(
            id = 1,
            chargerEfficiency = s?.optDouble("chargerEfficiency", 89.0)?.takeIf { it != 0.0 } ?: 89.0,
            maxPlausibleDistance = s?.optDouble("maxPlausibleDistance", 250.0)?.takeIf { it > 0 } ?: 250.0,
            excludeImplausible = s?.optBoolean("excludeImplausible", true) ?: true,
            warnDays = s?.optInt("warnDays", 14) ?: 14,
            warnKm = s?.optInt("warnKm", 200) ?: 200,
            chartStartMonth = s?.optString("chartStartMonth")?.takeIf { it.length == 7 } ?: "2026-10",
            evPlausibleMin = evBounds?.optDouble("min", 10.0) ?: 10.0,
            evPlausibleMax = evBounds?.optDouble("max", 80.0) ?: 80.0,
            petrolPlausibleMin = petBounds?.optDouble("min", 20.0) ?: 20.0,
            petrolPlausibleMax = petBounds?.optDouble("max", 90.0) ?: 90.0,
            lowEfficiencyWarningPct = s?.optDouble("lowEfficiencyWarningPct", 20.0)
                ?.takeIf { it in 1.0..95.0 } ?: 20.0,
            maintenanceCategories = categories.joinToString("\n"),
            reservePercent = s?.optDouble("reservePercent", 15.0)
                ?.takeIf { it in 0.0..50.0 } ?: 15.0,
            solarChargingEnabled = s?.optBoolean("solarChargingEnabled", false) ?: false,
            solarPrimarilySolar = s?.optBoolean("solarPrimarilySolar", false) ?: false,
            solarSharePercent = s?.nullableDouble("solarSharePercent")?.takeIf { it in 0.0..100.0 },
            solarGridTariffInr = s?.nullableDouble("solarGridTariffInr")?.takeIf { it >= 0.0 },
            solarCostPerKwhInr = s?.nullableDouble("solarCostPerKwhInr")?.takeIf { it >= 0.0 },
        )

        fun validDate(value: String): Boolean = runCatching { LocalDate.parse(value) }.isSuccess

        require(usage.all { validDate(it.date) }) { "Some usage entries have invalid dates" }
        require(maintenance.all { validDate(it.date) }) { "Some service entries have invalid dates" }
        require(maintenance.all { it.nextDueDate == null || validDate(it.nextDueDate!!) }) {
            "Some service reminders have invalid next-due dates"
        }
        require(prices.all { validDate(it.effectiveFrom) }) { "Some tariffs have invalid effective dates" }
        require(reserveEvents.all { validDate(it.date) }) { "Some reserve readings have invalid dates" }
        require(batteryReplacements.all { validDate(it.replacedOn) }) {
            "Some battery replacements have invalid dates"
        }
        require(batteryReplacements.all {
            (it.odometer == null || (it.odometer.isFinite() && it.odometer >= 0.0)) &&
                (it.previousCapacityKwh == null ||
                    (it.previousCapacityKwh.isFinite() && it.previousCapacityKwh >= 0.0)) &&
                (it.newCapacityKwh == null ||
                    (it.newCapacityKwh.isFinite() && it.newCapacityKwh > 0.0)) &&
                (it.costInr == null || (it.costInr.isFinite() && it.costInr >= 0.0)) &&
                (it.baselineFullChargeVoltage == null ||
                    (it.baselineFullChargeVoltage.isFinite() && it.baselineFullChargeVoltage > 0.0)) &&
                it.notes.length <= 2000
        }) { "Some battery replacements have invalid values" }
        require(schedules.all { it.baselineDate == null || validDate(it.baselineDate!!) }) {
            "Some service schedules have invalid baseline dates"
        }
        require(vehicles.all { it.purchaseDate.isBlank() || validDate(it.purchaseDate) }) {
            "Some vehicles have invalid purchase dates"
        }

        BackupPayload(
            vehicles, usage, maintenance, prices, calibration, settings,
            reserveEvents, schedules, syncRecords, batteryReplacements,
        )
    }

    // CSV exports ------------------------------------------------------
    fun usageCsv(result: EvalResult): String {
        val headers = listOf(
            "Date", "VehicleID", "VehicleName", "Odometer", "FillType", "VoltsBefore", "VoltsAfter",
            "PctBefore", "PctAfter", "Distance_km", "EnergyUsed", "Basis", "TotalCost_INR",
            "VerifiedEfficiency", "KmPerCharge", "IncludeInMileage", "Status", "CheckMessage", "Remarks",
        )
        val rows = result.evaluatedUsage.map { e ->
            listOf(
                e.entry.date,
                e.entry.vehicleId,
                e.vehicleName.csv(),
                e.entry.odometer?.toString() ?: "",
                e.entry.fillType.csv(),
                e.entry.voltsBefore?.toString() ?: "",
                e.entry.voltsAfter?.toString() ?: "",
                e.pctBefore?.let { Math.round(it).toString() + "%" } ?: "",
                e.pctAfter?.let { Math.round(it).toString() + "%" } ?: "",
                "%.1f".format(java.util.Locale.US, e.distance),
                "%.2f".format(java.util.Locale.US, e.energyUsed),
                e.basis ?: "",
                "%.2f".format(java.util.Locale.US, e.totalCost),
                e.stretchEfficiency?.let { "%.1f".format(java.util.Locale.US, it) } ?: "",
                e.kmPerCharge?.let { "%.1f".format(java.util.Locale.US, it) } ?: "",
                if (e.entry.includeInMileage) "Yes" else "No",
                e.status,
                e.checkMessage.csv(),
                e.entry.remarks.csv(),
            )
        }
        return buildString {
            appendLine(headers.joinToString(","))
            rows.forEach { appendLine(it.joinToString(",")) }
        }
    }

    fun maintenanceCsv(result: EvalResult): String {
        val headers = listOf(
            "Date", "VehicleID", "VehicleName", "Odometer", "Category", "Description",
            "Amount_INR", "NextDueDate", "NextDueKm", "DaysLeft", "KmLeft", "Status", "Remarks",
        )
        val rows = result.evaluatedMaintenance.map { m ->
            listOf(
                m.entry.date,
                m.entry.vehicleId,
                m.vehicleName.csv(),
                m.entry.odometer.toString(),
                m.entry.category.csv(),
                m.entry.description.csv(),
                m.entry.amount.toString(),
                m.entry.nextDueDate ?: "",
                m.entry.nextDueKm?.toString() ?: "",
                m.daysLeft?.toString() ?: "",
                m.kmLeft?.let { "%.1f".format(java.util.Locale.US, it) } ?: "",
                m.status,
                m.entry.remarks.csv(),
            )
        }
        return buildString {
            appendLine(headers.joinToString(","))
            rows.forEach { appendLine(it.joinToString(",")) }
        }
    }

    private fun String.csv(): String = "\"" + replace("\"", "\"\"") + "\""

    // JSON helpers -----------------------------------------------------
    private fun vehicleJson(v: Vehicle) = JSONObject().apply {
        put("id", v.id); put("name", v.name); put("type", v.type)
        put("energySource", v.energySource); put("regNo", v.regNo)
        put("purchaseDate", v.purchaseDate); put("initialOdometer", v.initialOdometer)
        put("initialOperatingHours", v.initialOperatingHours ?: JSONObject.NULL)
        put("batteryCapacity", v.batteryCapacity ?: JSONObject.NULL)
        put("batteryRate", v.batteryRate ?: JSONObject.NULL)
        put("batteryLifeYears", v.batteryLifeYears ?: JSONObject.NULL)
        put("chargeCycles", v.chargeCycles ?: JSONObject.NULL)
        put("ratedKmPerCharge", v.ratedKmPerCharge ?: JSONObject.NULL)
        put("dailyKmPlan", v.dailyKmPlan ?: JSONObject.NULL)
        put("acquisitionPriceInr", v.acquisitionPriceInr ?: JSONObject.NULL)
        put("comparablePetrolKmL", v.comparablePetrolKmL ?: JSONObject.NULL)
        put("bepHorizonMonths", v.bepHorizonMonths ?: JSONObject.NULL)
        put("ownershipModel", v.ownershipModel)
        put("batteryPurchasePriceInr", v.batteryPurchasePriceInr ?: JSONObject.NULL)
        put("batteryDepositInr", v.batteryDepositInr ?: JSONObject.NULL)
        put("subscriptionPaymentInr", v.subscriptionPaymentInr ?: JSONObject.NULL)
        put("subscriptionFrequency", v.subscriptionFrequency ?: JSONObject.NULL)
        put("subscriptionDurationMonths", v.subscriptionDurationMonths ?: JSONObject.NULL)
        put("batteryReplacementResponsibility", v.batteryReplacementResponsibility ?: JSONObject.NULL)
        put("batteryReplacementOwnerSharePct", v.batteryReplacementOwnerSharePct ?: JSONObject.NULL)
        put("petrolReferencePriceInr", v.petrolReferencePriceInr ?: JSONObject.NULL)
        put("ownershipPeriodYears", v.ownershipPeriodYears ?: JSONObject.NULL)
        put("evElectricityPriceInr", v.evElectricityPriceInr ?: JSONObject.NULL)
        put("petrolPriceInr", v.petrolPriceInr ?: JSONObject.NULL)
        put("evAnnualMaintenanceInr", v.evAnnualMaintenanceInr ?: JSONObject.NULL)
        put("petrolAnnualMaintenanceInr", v.petrolAnnualMaintenanceInr ?: JSONObject.NULL)
        put("evOtherAnnualCostInr", v.evOtherAnnualCostInr ?: JSONObject.NULL)
        put("tankCapacity", v.tankCapacity ?: JSONObject.NULL)
        put("tankCapacityLiters", v.tankCapacityLiters ?: JSONObject.NULL)
        put("cargoCapacityLiters", v.cargoCapacityLiters ?: JSONObject.NULL)
        put("seatingCapacity", v.seatingCapacity ?: JSONObject.NULL)
        put("wheelCount", v.wheelCount ?: JSONObject.NULL)
        put("axleConfiguration", v.axleConfiguration ?: JSONObject.NULL)
        put("powerKw", v.powerKw ?: JSONObject.NULL)
        put("engineDisplacementCc", v.engineDisplacementCc ?: JSONObject.NULL)
        put("torqueNm", v.torqueNm ?: JSONObject.NULL)
        put("engineOilGrade", v.engineOilGrade ?: JSONObject.NULL)
        put("category", v.category); put("subcategory", v.subcategory); put("trackingBasis", v.trackingBasis)
        put("referenceRecordId", v.referenceRecordId ?: JSONObject.NULL)
        put("referenceDatabaseVersion", v.referenceDatabaseVersion ?: JSONObject.NULL)
        put("referenceRawJson", v.referenceRawJson ?: JSONObject.NULL)
        put("referenceOverridesJson", v.referenceOverridesJson ?: JSONObject.NULL)
        put("color", v.color); put("notes", v.notes)
        put("archived", v.archived); put("isSample", v.isSample)
        put("lastObservedFullChargeVoltage", v.lastObservedFullChargeVoltage ?: JSONObject.NULL)
        put("lastObservedFullChargeAt", v.lastObservedFullChargeAt ?: JSONObject.NULL)
        put("calibrationRevision", v.calibrationRevision)
        put("calibrationUpdatedAt", v.calibrationUpdatedAt ?: JSONObject.NULL)
        put("originalFullChargeVoltage", v.originalFullChargeVoltage ?: JSONObject.NULL)
        put("currentBatteryGeneration", v.currentBatteryGeneration.coerceAtLeast(DEFAULT_BATTERY_GENERATION))
    }

    private fun usageJson(u: UsageEntry) = JSONObject().apply {
        put("id", u.id); put("date", u.date); put("vehicleId", u.vehicleId)
        put("odometer", u.odometer ?: JSONObject.NULL)
        put("distanceKm", u.distanceKm ?: JSONObject.NULL)
        put("hoursUsed", u.hoursUsed ?: JSONObject.NULL)
        put("fillType", u.fillType)
        put("energyAdded", u.energyAdded ?: JSONObject.NULL)
        put("voltsBefore", u.voltsBefore ?: JSONObject.NULL)
        put("voltsAfter", u.voltsAfter ?: JSONObject.NULL)
        put("socBefore", u.socBefore ?: JSONObject.NULL)
        put("socAfter", u.socAfter ?: JSONObject.NULL)
        put("unitPrice", u.unitPrice ?: JSONObject.NULL)
        put("includeInMileage", u.includeInMileage)
        put("remarks", u.remarks); put("isSample", u.isSample); put("createdAt", u.createdAt)
        put("batteryGeneration", u.batteryGeneration.coerceAtLeast(DEFAULT_BATTERY_GENERATION))
    }

    private fun maintJson(m: MaintenanceEntry) = JSONObject().apply {
        put("id", m.id); put("date", m.date); put("vehicleId", m.vehicleId)
        put("odometer", m.odometer); put("category", m.category)
        put("description", m.description); put("amount", m.amount)
        put("nextDueDate", m.nextDueDate ?: JSONObject.NULL)
        put("nextDueKm", m.nextDueKm ?: JSONObject.NULL)
        put("remarks", m.remarks); put("isSample", m.isSample); put("createdAt", m.createdAt)
        put("parts", m.parts ?: JSONObject.NULL)
    }

    private fun scheduleJson(s: MaintenanceSchedule) = JSONObject().apply {
        put("vehicleId", s.vehicleId); put("category", s.category)
        put("everyKm", s.everyKm ?: JSONObject.NULL)
        put("everyDays", s.everyDays ?: JSONObject.NULL)
        put("everyMonths", s.everyMonths ?: JSONObject.NULL)
        put("baselineDate", s.baselineDate ?: JSONObject.NULL)
        put("baselineOdometer", s.baselineOdometer ?: JSONObject.NULL)
        put("source", s.source); put("updatedAt", s.updatedAt)
    }

    private fun priceJson(p: PriceEntry) = JSONObject().apply {
        put("id", p.id); put("energySource", p.energySource); put("effectiveFrom", p.effectiveFrom)
        put("price", p.price); put("note", p.note); put("isSample", p.isSample)
    }

    private fun calibrationJson(c: CalibrationPoint) = JSONObject().apply {
        put("id", c.id); put("vehicleId", c.vehicleId); put("voltage", c.voltage)
        put("percent", c.percent); put("note", c.note); put("isSample", c.isSample)
        put("recordedAt", c.recordedAt ?: JSONObject.NULL)
        put("batteryGeneration", c.batteryGeneration.coerceAtLeast(DEFAULT_BATTERY_GENERATION))
    }

    private fun reserveEventJson(r: ReserveEvent) = JSONObject().apply {
        put("id", r.id); put("vehicleId", r.vehicleId); put("date", r.date)
        put("odometer", r.odometer); put("remarks", r.remarks)
        put("isSample", r.isSample); put("createdAt", r.createdAt)
    }

    private fun batteryReplacementJson(r: BatteryReplacement) = JSONObject().apply {
        put("id", r.id); put("vehicleId", r.vehicleId); put("replacedOn", r.replacedOn)
        put("odometer", r.odometer ?: JSONObject.NULL)
        put("generation", r.generation)
        put("previousCapacityKwh", r.previousCapacityKwh ?: JSONObject.NULL)
        put("newCapacityKwh", r.newCapacityKwh ?: JSONObject.NULL)
        put("costInr", r.costInr ?: JSONObject.NULL)
        put("baselineFullChargeVoltage", r.baselineFullChargeVoltage ?: JSONObject.NULL)
        put("notes", r.notes)
        put("isSample", r.isSample)
        put("createdAt", r.createdAt)
    }

    private fun syncRecordJson(r: SyncRecord) = JSONObject().apply {
        put("syncId", r.syncId)
        put("entityType", r.entityType)
        put("localId", r.localId)
        put("ownerUid", r.ownerUid ?: JSONObject.NULL)
        put("createdAt", r.createdAt)
        put("updatedAt", r.updatedAt)
        put("createdBy", r.createdBy ?: JSONObject.NULL)
        put("lastModifiedBy", r.lastModifiedBy ?: JSONObject.NULL)
        put("schemaVersion", r.schemaVersion)
        put("remoteRevision", r.remoteRevision)
        put("basePayloadJson", r.basePayloadJson ?: JSONObject.NULL)
        put("payloadHash", r.payloadHash ?: JSONObject.NULL)
        r.sharedVehicleId?.let { put("sharedVehicleId", it) }
    }

    private fun settingsJson(s: SettingsEntity) = JSONObject().apply {
        put("chargerEfficiency", s.chargerEfficiency)
        put("maxPlausibleDistance", s.maxPlausibleDistance)
        put("excludeImplausible", s.excludeImplausible)
        put("warnDays", s.warnDays); put("warnKm", s.warnKm)
        put("lowEfficiencyWarningPct", s.lowEfficiencyWarningPct)
        put("reservePercent", s.reservePercent)
        put("solarChargingEnabled", s.solarChargingEnabled)
        put("solarPrimarilySolar", s.solarPrimarilySolar)
        put("solarSharePercent", s.solarSharePercent ?: JSONObject.NULL)
        put("solarGridTariffInr", s.solarGridTariffInr ?: JSONObject.NULL)
        put("solarCostPerKwhInr", s.solarCostPerKwhInr ?: JSONObject.NULL)
        put("chartStartMonth", s.chartStartMonth)
        put("plausibleBounds", JSONObject().apply {
            put("Electricity", JSONObject().apply {
                put("unit", "kWh"); put("min", s.evPlausibleMin); put("max", s.evPlausibleMax)
            })
            put("Petrol", JSONObject().apply {
                put("unit", "L"); put("min", s.petrolPlausibleMin); put("max", s.petrolPlausibleMax)
            })
        })
        put("maintenanceCategories", JSONArray(s.maintenanceCategories.split("\n")))
    }

    /**
     * Returns null for an absent key, JSON null, a blank string, or the
     * literal string "null". org.json's optString turns a JSON null into the
     * text "null", which restores on versions before 5.2.2 wrote into these
     * columns; treating that literal as absent lets re-importing an affected
     * backup repair the database.
     */
    private fun JSONObject.nullableString(key: String): String? {
        if (isNull(key)) return null
        val value = optString(key)
        return value.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JSONObject.nullableDouble(key: String): Double? {
        if (isNull(key)) return null
        if (!has(key)) return null
        val d = optDouble(key, Double.NaN)
        return if (d.isNaN()) null else d
    }

    private fun JSONObject.nullableInt(key: String): Int? {
        if (isNull(key)) return null
        if (!has(key)) return null
        val d = optDouble(key, Double.NaN)
        return if (d.isNaN()) null else d.toInt()
    }

    private fun JSONObject.optLongOrNull(key: String): Long? {
        if (isNull(key) || !has(key)) return null
        val v = optLong(key, Long.MIN_VALUE)
        return if (v == Long.MIN_VALUE) null else v
    }
}
