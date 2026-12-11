package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.FILL_PARTIAL_CHARGE
import com.fleetpulse.app.data.db.FILL_PARTIAL_REFILL
import com.fleetpulse.app.data.db.FILL_RIDE_ONLY
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.STATUS_ERROR
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID
import kotlin.math.abs

/** Outcome for one row of a pasted/imported usage-log JSON document. */
enum class UsageImportStatus { VALID, DUPLICATE, INVALID }

data class UsageImportRow(
    val index: Int,
    val entry: UsageEntry?,
    val status: UsageImportStatus,
    val messages: List<String> = emptyList(),
)

/**
 * Parsed, validated and duplicate-checked import preview. Nothing is written
 * until the person confirms; the preview is the single source of truth for
 * what would be appended.
 */
data class UsageImportPreview(
    val rows: List<UsageImportRow>,
    val schema: String,
    val version: Int,
) {
    val validEntries: List<UsageEntry>
        get() = rows.filter { it.status == UsageImportStatus.VALID }.mapNotNull { it.entry }

    val duplicateCount: Int get() = rows.count { it.status == UsageImportStatus.DUPLICATE }
    val invalidCount: Int get() = rows.count { it.status == UsageImportStatus.INVALID }
    val totalCount: Int get() = rows.size
}

/**
 * Versioned, offline usage-log import.
 *
 * The document only uses fields the app already stores. Parsing is strict
 * about the envelope (`schema` + `version`) and about the values that would
 * make an entry unusable, then reuses the real calculation engine to catch
 * ordering, rollback and missing-input problems. A duplicate is never
 * imported twice, and an invalid row is reported rather than silently
 * dropped: the preview shows exactly what will be appended.
 */
object UsageImport {

    const val SCHEMA = "fleetpulse.usage.v1"
    const val VERSION = 1
    const val MAX_ENTRIES = 5_000

    private val allFillTypes = setOf(
        FILL_FULL_CHARGE,
        FILL_PARTIAL_CHARGE,
        FILL_FULL_TANK,
        FILL_PARTIAL_REFILL,
        FILL_RIDE_ONLY,
    )

    fun allowedFillTypes(vehicle: Vehicle): List<String> =
        if (vehicle.energySource == SOURCE_ELECTRICITY) {
            listOf(FILL_FULL_CHARGE, FILL_PARTIAL_CHARGE, FILL_RIDE_ONLY)
        } else {
            listOf(FILL_FULL_TANK, FILL_PARTIAL_REFILL, FILL_RIDE_ONLY)
        }

    /**
     * Plain-text prompt the person can copy into any assistant. The assistant
     * receives only the schema and their own fleet labels; FleetPulse never
     * calls an AI service.
     */
    fun aiPrompt(vehicles: List<Vehicle>): String = buildString {
        appendLine("You are helping me prepare a FleetPulse usage-log import.")
        appendLine("Return ONLY valid JSON — no markdown fences, commentary or trailing commas.")
        appendLine()
        appendLine("Use this exact schema:")
        appendLine("{")
        appendLine("  \"schema\": \"$SCHEMA\",")
        appendLine("  \"version\": $VERSION,")
        appendLine("  \"entries\": [")
        appendLine("    {")
        appendLine("      \"date\": \"2026-12-01\",")
        appendLine("      \"vehicleId\": \"Vh1\",")
        appendLine("      \"fillType\": \"Full charge\",")
        appendLine("      \"odometer\": 32000,")
        appendLine("      \"energyAdded\": 2.4,")
        appendLine("      \"voltsBefore\": 54.0,")
        appendLine("      \"voltsAfter\": 67.3,")
        appendLine("      \"socBefore\": 20,")
        appendLine("      \"socAfter\": 100,")
        appendLine("      \"unitPrice\": 8.5,")
        appendLine("      \"remarks\": \"optional note\"")
        appendLine("    }")
        appendLine("  ]")
        appendLine("}")
        appendLine()
        appendLine("Rules:")
        appendLine("- date must be yyyy-MM-dd.")
        appendLine("- vehicleId must be one of the IDs listed below.")
        appendLine("- fillType must be allowed for that vehicle.")
        appendLine("- Use numbers, not strings. Omit a field when it is unknown; never guess.")
        appendLine("- socBefore/socAfter are optional dashboard battery percentages from 0 to 100.")
        appendLine("- Provide either metered energyAdded or voltsBefore (and voltsAfter for a partial charge).")
        appendLine("- Ride only entries must not include energy, voltage, SoC or a unit price.")
        appendLine("- distanceKm is only for vehicles tracked without an odometer; hoursUsed is only for hour-tracked vehicles.")
        appendLine("- includeInMileage is optional and defaults to true.")
        appendLine()
        appendLine("My vehicles:")
        vehicles.forEach { v ->
            appendLine(
                "- id=${v.id} | name=${v.name} | energy=${v.energySource} | " +
                    "allowed fillTypes=${allowedFillTypes(v).joinToString(", ")}",
            )
        }
    }.trimEnd()

    /**
     * Parses and validates [json] against the current fleet. [existing] is the
     * live usage log, used for duplicate detection and for ordering
     * validation; nothing in it is modified.
     */
    fun parse(
        json: String,
        vehicles: List<Vehicle>,
        existing: List<UsageEntry>,
        settings: SettingsEntity = SettingsEntity(),
        calibration: List<CalibrationPoint> = emptyList(),
        priceHistory: List<PriceEntry> = emptyList(),
        referenceDate: LocalDate = LocalDate.now(),
    ): Result<UsageImportPreview> = runCatching {
        val root = JSONObject(json)
        val schema = root.optString("schema")
        require(schema == SCHEMA) {
            "Unsupported schema \"$schema\". Expected \"$SCHEMA\"."
        }
        val version = root.optInt("version", -1)
        require(version == VERSION) {
            "Unsupported import version $version. This app reads version $VERSION."
        }
        val entriesJson = root.optJSONArray("entries")
            ?: throw IllegalArgumentException("The document is missing the \"entries\" list.")
        require(entriesJson.length() <= MAX_ENTRIES) {
            "Too many rows (${entriesJson.length()}). Import at most $MAX_ENTRIES at a time."
        }

        val vehicleById = vehicles.associateBy { it.id }
        val parsed = (0 until entriesJson.length()).map { index ->
            parseRow(index, entriesJson.optJSONObject(index), vehicleById)
        }

        // Duplicate detection is sequential so the first occurrence wins.
        val kept = mutableListOf<UsageEntry>()
        val duplicateIndexes = mutableSetOf<Int>()
        val duplicateMessages = mutableMapOf<Int, String>()
        for (row in parsed) {
            val entry = row.entry ?: continue
            if (row.messages.isNotEmpty()) continue
            val existingMatch = existing.firstOrNull { isDuplicate(it, entry) }
            val payloadMatch = kept.firstOrNull { isDuplicate(it, entry) }
            if (existingMatch != null) {
                duplicateIndexes.add(row.index)
                duplicateMessages[row.index] =
                    "Already in the usage log for ${entry.vehicleId} on ${entry.date} " +
                        "(${entry.fillType}); it will be skipped."
            } else if (payloadMatch != null) {
                duplicateIndexes.add(row.index)
                duplicateMessages[row.index] =
                    "Duplicate of an earlier row in this import; the first one is kept."
            } else {
                kept.add(entry)
            }
        }

        // Reuse the real engine so ordering, rollback and missing-input rules
        // stay identical to manually saved entries.
        val structurallyValid = parsed
            .filter { it.entry != null && it.messages.isEmpty() && it.index !in duplicateIndexes }
            .mapNotNull { it.entry }
        val combined = existing + structurallyValid
        val evaluated = if (structurallyValid.isEmpty()) {
            emptyMap()
        } else {
            CalcEngine.evaluate(
                EngineState(
                    vehicles = vehicles,
                    usageEntries = combined,
                    maintenanceEntries = emptyList(),
                    priceHistory = priceHistory,
                    calibration = calibration,
                    settings = settings,
                ),
                EvalOptions(referenceDate = referenceDate),
            ).evaluatedUsage.associateBy { it.entry.id }
        }

        val rows = parsed.map { row ->
            when {
                row.entry == null || row.messages.isNotEmpty() ->
                    UsageImportRow(row.index, row.entry, UsageImportStatus.INVALID, row.messages)
                row.index in duplicateIndexes ->
                    UsageImportRow(
                        row.index,
                        row.entry,
                        UsageImportStatus.DUPLICATE,
                        listOf(duplicateMessages[row.index] ?: "Duplicate entry; it will be skipped."),
                    )
                else -> {
                    val result = evaluated[row.entry.id]
                    if (result?.status == STATUS_ERROR) {
                        UsageImportRow(
                            row.index,
                            row.entry,
                            UsageImportStatus.INVALID,
                            result.errors.ifEmpty { listOf(result.checkMessage) },
                        )
                    } else {
                        UsageImportRow(
                            row.index,
                            row.entry,
                            UsageImportStatus.VALID,
                            result?.checks.orEmpty(),
                        )
                    }
                }
            }
        }

        UsageImportPreview(rows = rows, schema = schema, version = version)
    }

    /**
     * Matches the manual-entry duplicate rule (same vehicle, date, fill type
     * and reading) and treats a reused explicit ID as a duplicate too.
     */
    fun isDuplicate(a: UsageEntry, b: UsageEntry): Boolean {
        if (a.id == b.id) return true
        if (a.vehicleId != b.vehicleId || a.date != b.date || a.fillType != b.fillType) return false
        return when {
            a.odometer != null && b.odometer != null -> abs(a.odometer - b.odometer) < 1e-4
            a.distanceKm != null && b.distanceKm != null -> abs(a.distanceKm - b.distanceKm) < 1e-4
            a.hoursUsed != null && b.hoursUsed != null -> abs(a.hoursUsed - b.hoursUsed) < 1e-4
            a.odometer == null && b.odometer == null && a.distanceKm == null && b.distanceKm == null &&
                a.hoursUsed == null && b.hoursUsed == null -> true
            else -> false
        }
    }

    private data class ParsedRow(
        val index: Int,
        val entry: UsageEntry?,
        val messages: List<String>,
    )

    private fun parseRow(
        index: Int,
        o: JSONObject?,
        vehicleById: Map<String, Vehicle>,
    ): ParsedRow {
        if (o == null) {
            return ParsedRow(index, null, listOf("Row is not a JSON object."))
        }
        val messages = mutableListOf<String>()

        val date = o.optString("date").trim()
        if (date.isBlank()) {
            messages.add("Date is required (yyyy-MM-dd).")
        } else if (runCatching { LocalDate.parse(date) }.isFailure) {
            messages.add("Date \"$date\" is not a valid yyyy-MM-dd date.")
        }

        val vehicleId = o.optString("vehicleId").trim()
        val vehicle = vehicleById[vehicleId]
        if (vehicleId.isBlank()) {
            messages.add("vehicleId is required.")
        } else if (vehicle == null) {
            messages.add("Unknown vehicleId \"$vehicleId\". Use one of: ${vehicleById.keys.sorted().joinToString(", ")}.")
        }

        val fillType = o.optString("fillType").trim()
        if (fillType.isBlank()) {
            messages.add("fillType is required.")
        } else if (fillType !in allFillTypes) {
            messages.add("Unknown fillType \"$fillType\".")
        } else if (vehicle != null && fillType !in allowedFillTypes(vehicle)) {
            messages.add(
                "\"$fillType\" is not valid for ${vehicle.name}; allowed: " +
                    allowedFillTypes(vehicle).joinToString(", ") + ".",
            )
        }

        val odometer = o.nullableDouble("odometer")
        val distanceKm = o.nullableDouble("distanceKm")
        val hoursUsed = o.nullableDouble("hoursUsed")
        val energyAdded = o.nullableDouble("energyAdded")
        val voltsBefore = o.nullableDouble("voltsBefore")
        val voltsAfter = o.nullableDouble("voltsAfter")
        val socBefore = o.nullableDouble("socBefore")
        val socAfter = o.nullableDouble("socAfter")
        val unitPrice = o.nullableDouble("unitPrice")

        fun nonNegative(value: Double?, label: String) {
            if (value != null && (!value.isFinite() || value < 0.0)) {
                messages.add("$label must be zero or a positive number.")
            }
        }
        nonNegative(odometer, "Odometer")
        nonNegative(distanceKm, "Distance")
        nonNegative(hoursUsed, "Operating hours")
        nonNegative(energyAdded, "Energy added")
        nonNegative(unitPrice, "Unit price")
        if (voltsBefore != null && (!voltsBefore.isFinite() || voltsBefore <= 0.0)) {
            messages.add("Volts before charge must be a positive number.")
        }
        if (voltsAfter != null && (!voltsAfter.isFinite() || voltsAfter <= 0.0)) {
            messages.add("Volts after charge must be a positive number.")
        }

        val soc = BatterySoc.validate(
            before = socBefore,
            after = socAfter,
            isFullCharge = fillType == FILL_FULL_CHARGE,
        )
        messages.addAll(soc.errors)

        if (vehicle != null && vehicle.energySource != SOURCE_ELECTRICITY &&
            (socBefore != null || socAfter != null || voltsBefore != null || voltsAfter != null)
        ) {
            messages.add("Battery % and voltage are only valid for electric vehicles.")
        }

        if (fillType == FILL_RIDE_ONLY) {
            if ((energyAdded ?: 0.0) > 0.0 || (voltsBefore ?: 0.0) > 0.0 ||
                (voltsAfter ?: 0.0) > 0.0 || socBefore != null || socAfter != null ||
                (unitPrice ?: 0.0) > 0.0
            ) {
                messages.add("Ride only rows cannot include energy, voltage, battery % or a unit price.")
            }
        }

        if (messages.isNotEmpty()) {
            return ParsedRow(index, null, messages)
        }
        if (vehicle == null) {
            // messages already contains the unknown-vehicle error
            return ParsedRow(index, null, messages)
        }

        val providedId = o.optString("id").trim()
        val id = providedId.takeIf { it.isNotBlank() } ?: "import_${UUID.randomUUID()}"
        val createdAt = o.optLong("createdAt", 0L).takeIf { it > 0L } ?: System.currentTimeMillis() + index

        return ParsedRow(
            index = index,
            entry = UsageEntry(
                id = id,
                date = date,
                vehicleId = vehicleId,
                odometer = odometer,
                fillType = fillType,
                energyAdded = energyAdded,
                voltsBefore = voltsBefore,
                voltsAfter = voltsAfter,
                socBefore = socBefore,
                socAfter = socAfter,
                unitPrice = unitPrice,
                remarks = o.optString("remarks", "").trim(),
                isSample = false,
                createdAt = createdAt,
                includeInMileage = o.optBoolean("includeInMileage", true),
                distanceKm = distanceKm,
                hoursUsed = hoursUsed,
            ),
            messages = emptyList(),
        )
    }

    private fun JSONObject.nullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val value = optDouble(key, Double.NaN)
        return value.takeIf { !it.isNaN() }
    }
}
