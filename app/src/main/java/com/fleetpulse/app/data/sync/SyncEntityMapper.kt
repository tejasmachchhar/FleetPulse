package com.fleetpulse.app.data.sync

import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.DEFAULT_BATTERY_GENERATION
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
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Pure mapping between Room entities and the versioned Firestore payloads.
 *
 * Local primary keys are never reused as cloud identity: every record has a
 * separate stable [com.fleetpulse.app.data.db.SyncRecord.syncId]. Child records
 * carry the parent vehicle's sync ID (`vehicleSyncId`) rather than a local
 * `Vh1`-style ID, so two devices can merge without ID collisions.
 */
object SyncEntityMapper {

    const val SCHEMA_VERSION = 1

    // Vehicles ---------------------------------------------------------
    fun encodeVehicle(v: Vehicle): JSONObject = JSONObject().apply {
        put("name", v.name)
        put("type", v.type)
        put("energySource", v.energySource)
        put("category", v.category)
        put("subcategory", v.subcategory)
        put("trackingBasis", v.trackingBasis)
        put("referenceRecordId", v.referenceRecordId ?: JSONObject.NULL)
        put("referenceDatabaseVersion", v.referenceDatabaseVersion ?: JSONObject.NULL)
        put("referenceRawJson", v.referenceRawJson ?: JSONObject.NULL)
        put("referenceOverridesJson", v.referenceOverridesJson ?: JSONObject.NULL)
        put("regNo", v.regNo)
        put("purchaseDate", v.purchaseDate)
        put("initialOdometer", v.initialOdometer)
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
        // Milestone 6 nullable fields are omitted when unset. Older clients
        // omit them too, and the rules treat absence as the legacy default
        // while keeping full vehicle payloads inside Firestore's expression
        // evaluation budget.
        v.batteryPurchasePriceInr?.let { put("batteryPurchasePriceInr", it) }
        v.batteryDepositInr?.let { put("batteryDepositInr", it) }
        v.subscriptionPaymentInr?.let { put("subscriptionPaymentInr", it) }
        v.subscriptionFrequency?.let { put("subscriptionFrequency", it) }
        v.subscriptionDurationMonths?.let { put("subscriptionDurationMonths", it) }
        v.batteryReplacementResponsibility?.let { put("batteryReplacementResponsibility", it) }
        v.batteryReplacementOwnerSharePct?.let { put("batteryReplacementOwnerSharePct", it) }
        v.petrolReferencePriceInr?.let { put("petrolReferencePriceInr", it) }
        v.ownershipPeriodYears?.let { put("ownershipPeriodYears", it) }
        v.evElectricityPriceInr?.let { put("evElectricityPriceInr", it) }
        v.petrolPriceInr?.let { put("petrolPriceInr", it) }
        v.evAnnualMaintenanceInr?.let { put("evAnnualMaintenanceInr", it) }
        v.petrolAnnualMaintenanceInr?.let { put("petrolAnnualMaintenanceInr", it) }
        v.evOtherAnnualCostInr?.let { put("evOtherAnnualCostInr", it) }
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
        put("color", v.color)
        put("notes", v.notes)
        put("archived", v.archived)
        put("lastObservedFullChargeVoltage", v.lastObservedFullChargeVoltage ?: JSONObject.NULL)
        put("lastObservedFullChargeAt", v.lastObservedFullChargeAt ?: JSONObject.NULL)
        put("calibrationRevision", v.calibrationRevision)
        put("calibrationUpdatedAt", v.calibrationUpdatedAt ?: JSONObject.NULL)
        put("originalFullChargeVoltage", v.originalFullChargeVoltage ?: JSONObject.NULL)
        put("currentBatteryGeneration", v.currentBatteryGeneration.coerceAtLeast(DEFAULT_BATTERY_GENERATION))
    }

    fun decodeVehicle(localId: String, o: JSONObject): Vehicle = Vehicle(
        id = localId,
        name = o.optString("name", localId),
        type = o.optString("type", "Vehicle"),
        energySource = o.optString("energySource", "Petrol"),
        category = o.optString("category", "two_wheeler"),
        subcategory = o.stringOrNull("subcategory") ?: "",
        trackingBasis = o.optString("trackingBasis", "distance_km"),
        referenceRecordId = o.stringOrNull("referenceRecordId"),
        referenceDatabaseVersion = o.stringOrNull("referenceDatabaseVersion"),
        referenceRawJson = o.stringOrNull("referenceRawJson"),
        referenceOverridesJson = o.stringOrNull("referenceOverridesJson"),
        regNo = o.optString("regNo", ""),
        purchaseDate = o.optString("purchaseDate", ""),
        initialOdometer = o.optDouble("initialOdometer", 0.0).takeUnless { it.isNaN() } ?: 0.0,
        initialOperatingHours = o.doubleOrNull("initialOperatingHours"),
        batteryCapacity = o.doubleOrNull("batteryCapacity"),
        batteryRate = o.doubleOrNull("batteryRate"),
        batteryLifeYears = o.doubleOrNull("batteryLifeYears"),
        chargeCycles = o.intOrNull("chargeCycles"),
        ratedKmPerCharge = o.doubleOrNull("ratedKmPerCharge"),
        dailyKmPlan = o.doubleOrNull("dailyKmPlan"),
        acquisitionPriceInr = o.doubleOrNull("acquisitionPriceInr"),
        comparablePetrolKmL = o.doubleOrNull("comparablePetrolKmL"),
        bepHorizonMonths = o.doubleOrNull("bepHorizonMonths"),
        ownershipModel = o.optString("ownershipModel", OWNERSHIP_CONVENTIONAL)
            .takeIf { it == OWNERSHIP_CONVENTIONAL || it == OWNERSHIP_BAAS }
            ?: OWNERSHIP_CONVENTIONAL,
        batteryPurchasePriceInr = o.doubleOrNull("batteryPurchasePriceInr"),
        batteryDepositInr = o.doubleOrNull("batteryDepositInr"),
        subscriptionPaymentInr = o.doubleOrNull("subscriptionPaymentInr"),
        subscriptionFrequency = o.stringOrNull("subscriptionFrequency")
            ?.takeIf { it in SUBSCRIPTION_FREQUENCIES },
        subscriptionDurationMonths = o.doubleOrNull("subscriptionDurationMonths"),
        batteryReplacementResponsibility = o.stringOrNull("batteryReplacementResponsibility")
            ?.takeIf { it in BATTERY_RESPONSIBILITIES },
        batteryReplacementOwnerSharePct = o.doubleOrNull("batteryReplacementOwnerSharePct")
            ?.takeIf { it in 0.0..100.0 },
        petrolReferencePriceInr = o.doubleOrNull("petrolReferencePriceInr"),
        ownershipPeriodYears = o.doubleOrNull("ownershipPeriodYears")?.takeIf { it > 0.0 },
        evElectricityPriceInr = o.doubleOrNull("evElectricityPriceInr"),
        petrolPriceInr = o.doubleOrNull("petrolPriceInr"),
        evAnnualMaintenanceInr = o.doubleOrNull("evAnnualMaintenanceInr"),
        petrolAnnualMaintenanceInr = o.doubleOrNull("petrolAnnualMaintenanceInr"),
        evOtherAnnualCostInr = o.doubleOrNull("evOtherAnnualCostInr"),
        tankCapacity = o.doubleOrNull("tankCapacity"),
        tankCapacityLiters = o.doubleOrNull("tankCapacityLiters"),
        cargoCapacityLiters = o.doubleOrNull("cargoCapacityLiters"),
        seatingCapacity = o.intOrNull("seatingCapacity"),
        wheelCount = o.intOrNull("wheelCount"),
        axleConfiguration = o.stringOrNull("axleConfiguration"),
        powerKw = o.doubleOrNull("powerKw"),
        engineDisplacementCc = o.doubleOrNull("engineDisplacementCc"),
        torqueNm = o.doubleOrNull("torqueNm"),
        engineOilGrade = o.stringOrNull("engineOilGrade"),
        color = o.optString("color", "#2563EB"),
        notes = o.optString("notes", ""),
        archived = o.optBoolean("archived", false),
        lastObservedFullChargeVoltage = o.doubleOrNull("lastObservedFullChargeVoltage"),
        lastObservedFullChargeAt = o.longOrNull("lastObservedFullChargeAt"),
        calibrationRevision = (o.intOrNull("calibrationRevision") ?: 0).coerceAtLeast(0),
        calibrationUpdatedAt = o.longOrNull("calibrationUpdatedAt"),
        originalFullChargeVoltage = o.doubleOrNull("originalFullChargeVoltage"),
        currentBatteryGeneration = (o.intOrNull("currentBatteryGeneration") ?: DEFAULT_BATTERY_GENERATION)
            .coerceAtLeast(DEFAULT_BATTERY_GENERATION),
        isSample = false,
    )

    // Usage ------------------------------------------------------------
    fun encodeUsage(u: UsageEntry, vehicleSyncId: String): JSONObject = JSONObject().apply {
        put("date", u.date)
        put("vehicleSyncId", vehicleSyncId)
        put("odometer", u.odometer ?: JSONObject.NULL)
        put("fillType", u.fillType)
        put("energyAdded", u.energyAdded ?: JSONObject.NULL)
        put("voltsBefore", u.voltsBefore ?: JSONObject.NULL)
        put("voltsAfter", u.voltsAfter ?: JSONObject.NULL)
        put("socBefore", u.socBefore ?: JSONObject.NULL)
        put("socAfter", u.socAfter ?: JSONObject.NULL)
        put("unitPrice", u.unitPrice ?: JSONObject.NULL)
        put("remarks", u.remarks)
        put("includeInMileage", u.includeInMileage)
        put("createdAt", u.createdAt)
        put("distanceKm", u.distanceKm ?: JSONObject.NULL)
        put("hoursUsed", u.hoursUsed ?: JSONObject.NULL)
        put("batteryGeneration", u.batteryGeneration.coerceAtLeast(DEFAULT_BATTERY_GENERATION))
    }

    fun decodeUsage(localId: String, localVehicleId: String, o: JSONObject): UsageEntry = UsageEntry(
        id = localId,
        date = o.optString("date", ""),
        vehicleId = localVehicleId,
        odometer = o.doubleOrNull("odometer"),
        fillType = o.optString("fillType", "Ride only"),
        energyAdded = o.doubleOrNull("energyAdded"),
        voltsBefore = o.doubleOrNull("voltsBefore"),
        voltsAfter = o.doubleOrNull("voltsAfter"),
        socBefore = o.doubleOrNull("socBefore"),
        socAfter = o.doubleOrNull("socAfter"),
        unitPrice = o.doubleOrNull("unitPrice"),
        remarks = o.optString("remarks", ""),
        isSample = false,
        createdAt = o.optLong("createdAt", 0L),
        includeInMileage = o.optBoolean("includeInMileage", true),
        distanceKm = o.doubleOrNull("distanceKm"),
        hoursUsed = o.doubleOrNull("hoursUsed"),
        batteryGeneration = (o.intOrNull("batteryGeneration") ?: DEFAULT_BATTERY_GENERATION)
            .coerceAtLeast(DEFAULT_BATTERY_GENERATION),
    )

    // Maintenance ------------------------------------------------------
    fun encodeMaintenance(m: MaintenanceEntry, vehicleSyncId: String): JSONObject = JSONObject().apply {
        put("date", m.date)
        put("vehicleSyncId", vehicleSyncId)
        put("odometer", m.odometer)
        put("category", m.category)
        put("description", m.description)
        put("amount", m.amount)
        put("nextDueDate", m.nextDueDate ?: JSONObject.NULL)
        put("nextDueKm", m.nextDueKm ?: JSONObject.NULL)
        put("remarks", m.remarks)
        put("createdAt", m.createdAt)
        put("parts", m.parts ?: JSONObject.NULL)
    }

    fun decodeMaintenance(localId: String, localVehicleId: String, o: JSONObject): MaintenanceEntry =
        MaintenanceEntry(
            id = localId,
            date = o.optString("date", ""),
            vehicleId = localVehicleId,
            odometer = o.optDouble("odometer", 0.0).takeUnless { it.isNaN() } ?: 0.0,
            category = o.optString("category", "Other"),
            description = o.optString("description", ""),
            amount = o.optDouble("amount", 0.0).takeUnless { it.isNaN() } ?: 0.0,
            nextDueDate = o.stringOrNull("nextDueDate"),
            nextDueKm = o.doubleOrNull("nextDueKm"),
            remarks = o.optString("remarks", ""),
            isSample = false,
            createdAt = o.optLong("createdAt", 0L),
            parts = o.stringOrNull("parts"),
        )

    // Service schedule -------------------------------------------------
    fun encodeSchedule(s: MaintenanceSchedule, vehicleSyncId: String): JSONObject = JSONObject().apply {
        put("vehicleSyncId", vehicleSyncId)
        put("category", s.category)
        put("everyKm", s.everyKm ?: JSONObject.NULL)
        put("everyDays", s.everyDays ?: JSONObject.NULL)
        put("everyMonths", s.everyMonths ?: JSONObject.NULL)
        put("baselineDate", s.baselineDate ?: JSONObject.NULL)
        put("baselineOdometer", s.baselineOdometer ?: JSONObject.NULL)
        put("source", s.source)
        put("updatedAt", s.updatedAt)
    }

    fun decodeSchedule(localVehicleId: String, o: JSONObject): MaintenanceSchedule =
        MaintenanceSchedule(
            vehicleId = localVehicleId,
            category = o.optString("category", "Oil Change").ifBlank { "Oil Change" },
            everyKm = o.doubleOrNull("everyKm"),
            everyDays = o.intOrNull("everyDays"),
            everyMonths = o.intOrNull("everyMonths"),
            baselineDate = o.stringOrNull("baselineDate"),
            baselineOdometer = o.doubleOrNull("baselineOdometer"),
            source = o.optString("source", "user").ifBlank { "user" },
            updatedAt = o.optLong("updatedAt", 0L),
        )

    // Tariffs ----------------------------------------------------------
    fun encodePrice(p: PriceEntry): JSONObject = JSONObject().apply {
        put("energySource", p.energySource)
        put("effectiveFrom", p.effectiveFrom)
        put("price", p.price)
        put("note", p.note)
    }

    fun decodePrice(localId: String, o: JSONObject): PriceEntry = PriceEntry(
        id = localId,
        energySource = o.optString("energySource", "Petrol"),
        effectiveFrom = o.optString("effectiveFrom", ""),
        price = o.optDouble("price", 0.0).takeUnless { it.isNaN() } ?: 0.0,
        note = o.optString("note", ""),
        isSample = false,
    )

    // Calibration ------------------------------------------------------
    fun encodeCalibration(c: CalibrationPoint, vehicleSyncId: String): JSONObject = JSONObject().apply {
        put("vehicleSyncId", vehicleSyncId)
        put("voltage", c.voltage)
        put("percent", c.percent)
        put("note", c.note)
        put("recordedAt", c.recordedAt ?: JSONObject.NULL)
        put("batteryGeneration", c.batteryGeneration.coerceAtLeast(DEFAULT_BATTERY_GENERATION))
    }

    fun decodeCalibration(localId: String, localVehicleId: String, o: JSONObject): CalibrationPoint =
        CalibrationPoint(
            id = localId,
            vehicleId = localVehicleId,
            voltage = o.optDouble("voltage", 0.0).takeUnless { it.isNaN() } ?: 0.0,
            percent = o.optDouble("percent", 0.0).takeUnless { it.isNaN() } ?: 0.0,
            note = o.optString("note", ""),
            isSample = false,
            recordedAt = o.longOrNull("recordedAt"),
            batteryGeneration = (o.intOrNull("batteryGeneration") ?: DEFAULT_BATTERY_GENERATION)
                .coerceAtLeast(DEFAULT_BATTERY_GENERATION),
        )

    // Battery replacements (Milestone 8) -------------------------------
    fun encodeBatteryReplacement(r: BatteryReplacement, vehicleSyncId: String): JSONObject =
        JSONObject().apply {
            put("vehicleSyncId", vehicleSyncId)
            put("replacedOn", r.replacedOn)
            put("odometer", r.odometer ?: JSONObject.NULL)
            put("generation", r.generation.coerceAtLeast(2))
            put("previousCapacityKwh", r.previousCapacityKwh ?: JSONObject.NULL)
            put("newCapacityKwh", r.newCapacityKwh ?: JSONObject.NULL)
            put("costInr", r.costInr ?: JSONObject.NULL)
            put("baselineFullChargeVoltage", r.baselineFullChargeVoltage ?: JSONObject.NULL)
            put("notes", r.notes)
            put("createdAt", r.createdAt)
        }

    fun decodeBatteryReplacement(
        localId: String,
        localVehicleId: String,
        o: JSONObject,
    ): BatteryReplacement = BatteryReplacement(
        id = localId,
        vehicleId = localVehicleId,
        replacedOn = o.optString("replacedOn", ""),
        odometer = o.doubleOrNull("odometer"),
        generation = (o.intOrNull("generation") ?: 2).coerceAtLeast(2),
        previousCapacityKwh = o.doubleOrNull("previousCapacityKwh"),
        newCapacityKwh = o.doubleOrNull("newCapacityKwh"),
        costInr = o.doubleOrNull("costInr"),
        baselineFullChargeVoltage = o.doubleOrNull("baselineFullChargeVoltage"),
        notes = o.optString("notes", ""),
        isSample = false,
        createdAt = o.optLong("createdAt", 0L),
    )

    // Reserve events ---------------------------------------------------
    fun encodeReserve(r: ReserveEvent, vehicleSyncId: String): JSONObject = JSONObject().apply {
        put("vehicleSyncId", vehicleSyncId)
        put("date", r.date)
        put("odometer", r.odometer)
        put("remarks", r.remarks)
        put("createdAt", r.createdAt)
    }

    fun decodeReserve(localId: String, localVehicleId: String, o: JSONObject): ReserveEvent =
        ReserveEvent(
            id = localId,
            vehicleId = localVehicleId,
            date = o.optString("date", ""),
            odometer = o.optDouble("odometer", 0.0).takeUnless { it.isNaN() } ?: 0.0,
            remarks = o.optString("remarks", ""),
            isSample = false,
            createdAt = o.optLong("createdAt", 0L),
        )

    // Settings ---------------------------------------------------------
    fun encodeSettings(s: SettingsEntity): JSONObject = JSONObject().apply {
        put("chargerEfficiency", s.chargerEfficiency)
        put("maxPlausibleDistance", s.maxPlausibleDistance)
        put("excludeImplausible", s.excludeImplausible)
        put("warnDays", s.warnDays)
        put("warnKm", s.warnKm)
        put("chartStartMonth", s.chartStartMonth)
        put("evPlausibleMin", s.evPlausibleMin)
        put("evPlausibleMax", s.evPlausibleMax)
        put("petrolPlausibleMin", s.petrolPlausibleMin)
        put("petrolPlausibleMax", s.petrolPlausibleMax)
        put("lowEfficiencyWarningPct", s.lowEfficiencyWarningPct)
        put("reservePercent", s.reservePercent)
        put("solarChargingEnabled", s.solarChargingEnabled)
        put("solarPrimarilySolar", s.solarPrimarilySolar)
        s.solarSharePercent?.let { put("solarSharePercent", it) }
        s.solarGridTariffInr?.let { put("solarGridTariffInr", it) }
        s.solarCostPerKwhInr?.let { put("solarCostPerKwhInr", it) }
        put("maintenanceCategories", s.maintenanceCategories)
    }

    fun decodeSettings(o: JSONObject): SettingsEntity = SettingsEntity(
        id = 1,
        chargerEfficiency = o.optDouble("chargerEfficiency", 89.0).takeUnless { it.isNaN() } ?: 89.0,
        maxPlausibleDistance = o.optDouble("maxPlausibleDistance", 250.0).takeUnless { it.isNaN() } ?: 250.0,
        excludeImplausible = o.optBoolean("excludeImplausible", true),
        warnDays = o.optInt("warnDays", 14),
        warnKm = o.optInt("warnKm", 200),
        chartStartMonth = o.optString("chartStartMonth", "2026-10"),
        evPlausibleMin = o.optDouble("evPlausibleMin", 10.0).takeUnless { it.isNaN() } ?: 10.0,
        evPlausibleMax = o.optDouble("evPlausibleMax", 80.0).takeUnless { it.isNaN() } ?: 80.0,
        petrolPlausibleMin = o.optDouble("petrolPlausibleMin", 20.0).takeUnless { it.isNaN() } ?: 20.0,
        petrolPlausibleMax = o.optDouble("petrolPlausibleMax", 90.0).takeUnless { it.isNaN() } ?: 90.0,
        lowEfficiencyWarningPct = o.optDouble("lowEfficiencyWarningPct", 20.0)
            .takeUnless { it.isNaN() } ?: 20.0,
        maintenanceCategories = o.optString("maintenanceCategories", SettingsEntity().maintenanceCategories),
        reservePercent = o.optDouble("reservePercent", 15.0)
            .takeIf { it.isFinite() && it in 0.0..50.0 } ?: 15.0,
        solarChargingEnabled = o.optBoolean("solarChargingEnabled", false),
        solarPrimarilySolar = o.optBoolean("solarPrimarilySolar", false),
        solarSharePercent = o.doubleOrNull("solarSharePercent")?.takeIf { it in 0.0..100.0 },
        solarGridTariffInr = o.doubleOrNull("solarGridTariffInr")?.takeIf { it >= 0.0 },
        solarCostPerKwhInr = o.doubleOrNull("solarCostPerKwhInr")?.takeIf { it >= 0.0 },
    )

    // Serialization helpers -------------------------------------------
    fun canonicalJson(obj: JSONObject): String = buildString { writeObject(obj, this) }

    fun canonicalJsonFromJson(json: String): String = canonicalJson(JSONObject(json))

    fun payloadObject(json: String): JSONObject = JSONObject(json)

    fun contentHash(deleted: Boolean, payloadJson: String): String {
        val canonical = canonicalJsonFromJson(payloadJson)
        return sha256((if (deleted) "deleted:" else "active:") + canonical)
    }

    fun sha256(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Three-way field merge used for structural documents (vehicle, schedule,
     * settings). Non-overlapping edits survive; a true same-field conflict is
     * resolved in favour of the server revision (documented policy) while the
     * caller records the conflict.
     */
    fun mergeFields(baseJson: String?, localJson: String, remoteJson: String): MergeResult {
        val base = baseJson?.let { runCatching { JSONObject(it) }.getOrNull() }
        val local = JSONObject(localJson)
        val remote = JSONObject(remoteJson)
        val result = JSONObject()
        var conflicts = 0
        val keys = linkedSetOf<String>()
        keys.addAll(local.keyNames())
        keys.addAll(remote.keyNames())
        if (base != null) keys.addAll(base.keyNames())
        for (key in keys) {
            val l = local.opt(key)
            val r = remote.opt(key)
            val b = base?.opt(key)
            val chosen = when {
                equalValues(l, r) -> l
                base == null -> r
                equalValues(l, b) -> r
                equalValues(r, b) -> l
                else -> {
                    conflicts++
                    r
                }
            }
            result.put(key, if (chosen == null) JSONObject.NULL else chosen)
        }
        return MergeResult(canonicalJson(result), conflicts)
    }

    data class MergeResult(val payloadJson: String, val conflicts: Int)

    fun jsonToMap(obj: JSONObject): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            out[key] = jsonValueToAny(obj.get(key))
        }
        return out
    }

    private fun jsonValueToAny(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> jsonToMap(value)
        is JSONArray -> (0 until value.length()).map { jsonValueToAny(value.get(it)) }
        else -> value
    }

    fun mapToJsonObject(map: Map<String, Any?>): JSONObject = JSONObject().apply {
        for ((key, value) in map) put(key, anyToJsonValue(value))
    }

    private fun anyToJsonValue(value: Any?): Any? = when (value) {
        null -> JSONObject.NULL
        is Map<*, *> -> JSONObject().apply {
            for ((k, v) in value) if (k != null) put(k.toString(), anyToJsonValue(v))
        }
        is List<*> -> JSONArray().apply { for (v in value) put(anyToJsonValue(v)) }
        else -> value
    }

    private fun writeObject(obj: JSONObject, out: StringBuilder) {
        out.append('{')
        val keys = obj.keys().asSequence().toList().sorted()
        keys.forEachIndexed { index, key ->
            if (index > 0) out.append(',')
            out.append(JSONObject.quote(key)).append(':')
            writeValue(obj.opt(key), out)
        }
        out.append('}')
    }

    private fun writeValue(value: Any?, out: StringBuilder) {
        when (value) {
            null, JSONObject.NULL -> out.append("null")
            is JSONObject -> writeObject(value, out)
            is JSONArray -> {
                out.append('[')
                for (i in 0 until value.length()) {
                    if (i > 0) out.append(',')
                    writeValue(value.opt(i), out)
                }
                out.append(']')
            }
            is String -> out.append(JSONObject.quote(value))
            is Boolean -> out.append(if (value) "true" else "false")
            is Float, is Double -> {
                val d = (value as Number).toDouble()
                if (d.isFinite() && d == Math.rint(d) && kotlin.math.abs(d) < 9.0e15) {
                    out.append(d.toLong().toString())
                } else {
                    out.append(d.toString())
                }
            }
            is Number -> out.append(value.toString())
            else -> out.append(JSONObject.quote(value.toString()))
        }
    }

    private fun equalValues(a: Any?, b: Any?): Boolean {
        val left = if (a == null) JSONObject.NULL else a
        val right = if (b == null) JSONObject.NULL else b
        return when {
            left == JSONObject.NULL || right == JSONObject.NULL -> left == right
            left is Number && right is Number -> left.toDouble() == right.toDouble()
            left is JSONObject && right is JSONObject -> canonicalJson(left) == canonicalJson(right)
            left is JSONArray && right is JSONArray ->
                JSONArray(left.toString()).toString() == JSONArray(right.toString()).toString()
            else -> left == right
        }
    }

    private fun JSONObject.keyNames(): List<String> = keys().asSequence().toList()

    private fun JSONObject.stringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JSONObject.doubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val d = optDouble(key, Double.NaN)
        return if (d.isNaN()) null else d
    }

    private fun JSONObject.intOrNull(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        val d = optDouble(key, Double.NaN)
        return if (d.isNaN()) null else d.toInt()
    }

    private fun JSONObject.longOrNull(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        val v = optLong(key, Long.MIN_VALUE)
        return if (v == Long.MIN_VALUE) null else v
    }
}
