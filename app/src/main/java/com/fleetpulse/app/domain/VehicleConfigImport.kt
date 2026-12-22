package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.SOURCE_CNG
import com.fleetpulse.app.data.db.SOURCE_DIESEL
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_HYBRID
import com.fleetpulse.app.data.db.SOURCE_LPG
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.TRACKING_BASIS_BOTH
import com.fleetpulse.app.data.db.TRACKING_BASIS_DISTANCE_KM
import com.fleetpulse.app.data.db.TRACKING_BASIS_OPERATING_HOURS
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.math.BigDecimal
import java.net.URI
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.abs

/**
 * Versioned, offline vehicle-configuration import for AI-assisted setup.
 *
 * The same [SpecField] metadata and constants drive [aiPrompt], [parse] and
 * [validateDraft], so the prompt can never describe fields the parser does not
 * read. FleetPulse never calls an AI service: the person copies the generated
 * prompt into an assistant of their choice, then pastes or opens the reply
 * locally. Nothing is persisted until the review screen is confirmed.
 */
object VehicleConfigImport {

    const val SCHEMA = "fleetpulse.vehicle_config.v1"
    const val VERSION = 1
    const val MAX_JSON_CHARS = 200_000
    const val MAX_FILE_BYTES = 200_000
    const val REFERENCE_DATABASE_VERSION = "local-import-v1"
    const val REFERENCE_SCHEMA_VERSION = "1.0.0"

    const val DEFAULT_BATTERY_RATE = 20000.0
    const val DEFAULT_BATTERY_LIFE_YEARS = 5.0
    const val DEFAULT_CHARGE_CYCLES = 800
    const val DEFAULT_DAILY_KM = 30.0

    private const val MAX_SOURCES = 20
    private const val MAX_COVERS_FIELDS = 60

    /** Matches the bundled taxonomy in `vehicle-reference/taxonomy/categories.json`. */
    val CATEGORY_NAMES: Map<String, String> = linkedMapOf(
        "two_wheeler" to "Two-Wheelers",
        "three_wheeler" to "Three-Wheelers",
        "passenger_vehicle" to "Passenger Vehicles",
        "commercial_vehicle" to "Commercial Vehicles",
        "agricultural" to "Agricultural Vehicles & Machinery",
        "construction" to "Construction & Industrial Equipment",
        "public_transport" to "Public Transport",
        "other" to "Other Vehicles",
    )

    val CATEGORY_TRACKING: Map<String, String> = mapOf(
        "two_wheeler" to TRACKING_BASIS_DISTANCE_KM,
        "three_wheeler" to TRACKING_BASIS_DISTANCE_KM,
        "passenger_vehicle" to TRACKING_BASIS_DISTANCE_KM,
        "commercial_vehicle" to TRACKING_BASIS_DISTANCE_KM,
        "agricultural" to TRACKING_BASIS_OPERATING_HOURS,
        "construction" to TRACKING_BASIS_OPERATING_HOURS,
        "public_transport" to TRACKING_BASIS_DISTANCE_KM,
        "other" to TRACKING_BASIS_BOTH,
    )

    val SUPPORTED_ENERGY_SOURCES: List<String> = listOf(
        SOURCE_ELECTRICITY, SOURCE_PETROL, SOURCE_DIESEL, SOURCE_CNG, SOURCE_LPG, SOURCE_HYBRID,
    )

    /** Same enums as the bundled reference schema (`vehicle.schema.json` 1.0.0). */
    val PROPULSIONS = listOf("ice", "bev", "mild_hybrid", "strong_hybrid", "phev", "fcev", "non_motorized")
    val FUEL_TYPES = listOf(
        "petrol", "diesel", "cng", "cng_petrol_bi_fuel", "lpg", "lpg_petrol_bi_fuel",
        "electric", "flex_fuel", "hydrogen", "none",
    )
    val VERIFICATION_STATUSES = listOf(
        "officially_verified", "cross_verified", "secondary_source",
        "partially_verified", "estimated", "unverified",
    )
    val CONFIDENCES = listOf("high", "medium", "low")
    val LIQUID_FUELS = setOf(
        "petrol", "diesel", "cng", "cng_petrol_bi_fuel", "lpg", "lpg_petrol_bi_fuel",
    )

    enum class SpecType { DECIMAL, INTEGER, TEXT, URL, ENUM }

    enum class SpecGroup(val title: String) {
        BATTERY("Battery, range & power"),
        ENGINE("Engine & fuel system"),
        BODY("Body & dimensions"),
        MAINTENANCE("Maintenance & service"),
    }

    enum class ConfigProvenance { VERIFIED, ESTIMATED }

    enum class FieldStatus { UNKNOWN, IMPORTED_VERIFIED, IMPORTED_ESTIMATED, EDITED }

    /**
     * One supported configuration field. Ranges, units and labels are reused
     * by prompt generation, JSON validation and the editable review screen.
     */
    enum class SpecField(
        val jsonKey: String,
        val label: String,
        val unit: String = "",
        val type: SpecType,
        val group: SpecGroup,
        val minExclusive: Double? = null,
        val maxInclusive: Double? = null,
        val maxLength: Int = 160,
        val options: List<String> = emptyList(),
    ) {
        BATTERY_CAPACITY_KWH(
            "batteryCapacityKwh", "Battery capacity", "kWh", SpecType.DECIMAL,
            SpecGroup.BATTERY, minExclusive = 0.0, maxInclusive = 2000.0,
        ),
        BATTERY_USABLE_KWH(
            "batteryUsableKwh", "Usable battery capacity", "kWh", SpecType.DECIMAL,
            SpecGroup.BATTERY, minExclusive = 0.0, maxInclusive = 2000.0,
        ),
        BATTERY_VOLTAGE_V(
            "batteryVoltageV", "Nominal battery voltage", "V", SpecType.DECIMAL,
            SpecGroup.BATTERY, minExclusive = 0.0, maxInclusive = 2000.0,
        ),
        BATTERY_CAPACITY_AH(
            "batteryCapacityAh", "Battery capacity", "Ah", SpecType.DECIMAL,
            SpecGroup.BATTERY, minExclusive = 0.0, maxInclusive = 5000.0,
        ),
        RATED_KM_PER_CHARGE(
            "ratedKmPerCharge", "Rated range per charge", "km", SpecType.DECIMAL,
            SpecGroup.BATTERY, minExclusive = 0.0, maxInclusive = 2000.0,
        ),
        FUEL_ECONOMY_KML(
            "fuelEconomyKmL", "Rated fuel economy", "km/L", SpecType.DECIMAL,
            SpecGroup.BATTERY, minExclusive = 0.0, maxInclusive = 500.0,
        ),
        POWER_KW(
            "powerKw", "Power", "kW", SpecType.DECIMAL,
            SpecGroup.BATTERY, minExclusive = 0.0, maxInclusive = 5000.0,
        ),
        FUEL_TANK_LITERS(
            "fuelTankLiters", "Fuel tank capacity", "L", SpecType.DECIMAL,
            SpecGroup.ENGINE, minExclusive = 0.0, maxInclusive = 2000.0,
        ),
        ENGINE_DISPLACEMENT_CC(
            "engineDisplacementCc", "Engine displacement", "cc", SpecType.DECIMAL,
            SpecGroup.ENGINE, minExclusive = 0.0, maxInclusive = 30000.0,
        ),
        TORQUE_NM(
            "torqueNm", "Torque", "Nm", SpecType.DECIMAL,
            SpecGroup.ENGINE, minExclusive = 0.0, maxInclusive = 100000.0,
        ),
        ENGINE_OIL_GRADE(
            "engineOilGrade", "Engine oil grade", "", SpecType.TEXT,
            SpecGroup.ENGINE, maxLength = 120,
        ),
        SEATING_CAPACITY(
            "seatingCapacity", "Seating capacity", "seats", SpecType.INTEGER,
            SpecGroup.BODY, minExclusive = 0.0, maxInclusive = 200.0,
        ),
        CARGO_CAPACITY_LITERS(
            "cargoCapacityLiters", "Cargo capacity", "L", SpecType.DECIMAL,
            SpecGroup.BODY, minExclusive = 0.0, maxInclusive = 100000.0,
        ),
        WHEEL_COUNT(
            "wheelCount", "Wheel count", "wheels", SpecType.INTEGER,
            SpecGroup.BODY, minExclusive = 0.0, maxInclusive = 50.0,
        ),
        AXLE_CONFIGURATION(
            "axleConfiguration", "Axle configuration", "", SpecType.TEXT,
            SpecGroup.BODY, maxLength = 80,
        ),
        SERVICE_INTERVAL_VALUE(
            "serviceIntervalValue", "Service interval", "", SpecType.DECIMAL,
            SpecGroup.MAINTENANCE, minExclusive = 0.0, maxInclusive = 100000.0,
        ),
        SERVICE_INTERVAL_UNIT(
            "serviceIntervalUnit", "Service interval unit", "", SpecType.ENUM,
            SpecGroup.MAINTENANCE, options = listOf("km", "hours", "miles"),
        ),
        SERVICE_INTERVAL_MONTHS(
            "serviceIntervalMonths", "Service interval", "months", SpecType.INTEGER,
            SpecGroup.MAINTENANCE, minExclusive = 0.0, maxInclusive = 120.0,
        ),
        SERVICE_SCHEDULE_SUMMARY(
            "serviceScheduleSummary", "Service schedule summary", "", SpecType.TEXT,
            SpecGroup.MAINTENANCE, maxLength = 400,
        ),
        ENGINE_OIL_CAPACITY_LITERS(
            "engineOilCapacityLiters", "Engine oil capacity", "L", SpecType.DECIMAL,
            SpecGroup.MAINTENANCE, minExclusive = 0.0, maxInclusive = 100.0,
        ),
        TIRE_SIZE_FRONT(
            "tireSizeFront", "Front tyre size", "", SpecType.TEXT,
            SpecGroup.MAINTENANCE, maxLength = 120,
        ),
        TIRE_SIZE_REAR(
            "tireSizeRear", "Rear tyre size", "", SpecType.TEXT,
            SpecGroup.MAINTENANCE, maxLength = 120,
        ),
        TIRE_PRESSURE_FRONT_PSI(
            "tirePressureFrontPsi", "Front tyre pressure", "psi", SpecType.DECIMAL,
            SpecGroup.MAINTENANCE, minExclusive = 0.0, maxInclusive = 300.0,
        ),
        TIRE_PRESSURE_REAR_PSI(
            "tirePressureRearPsi", "Rear tyre pressure", "psi", SpecType.DECIMAL,
            SpecGroup.MAINTENANCE, minExclusive = 0.0, maxInclusive = 300.0,
        ),
        COOLANT_SPEC(
            "coolantSpec", "Coolant specification", "", SpecType.TEXT,
            SpecGroup.MAINTENANCE, maxLength = 200,
        ),
        WARRANTY(
            "warranty", "Warranty summary", "", SpecType.TEXT,
            SpecGroup.MAINTENANCE, maxLength = 400,
        ),
        HANDBOOK_URL(
            "handbookUrl", "Handbook URL", "", SpecType.URL,
            SpecGroup.MAINTENANCE, maxLength = 500,
        );

        /**
         * Validates a JSON value's actual type (no string-to-number coercion)
         * and returns canonical editable text. Throws with a concise reason.
         */
        fun validateJsonValue(value: Any): String = when (type) {
            SpecType.DECIMAL -> {
                if (value !is Number) throw IllegalArgumentException("must be a number")
                val d = value.toDouble()
                if (!d.isFinite()) throw IllegalArgumentException("must be a finite number")
                checkRange(d)
                formatNumber(d)
            }
            SpecType.INTEGER -> {
                if (value !is Number) throw IllegalArgumentException("must be an integer")
                val d = value.toDouble()
                if (!d.isFinite() || d != Math.rint(d)) {
                    throw IllegalArgumentException("must be an integer")
                }
                checkRange(d)
                d.toLong().toString()
            }
            SpecType.TEXT -> {
                if (value !is String) throw IllegalArgumentException("must be a string")
                validateText(value)
            }
            SpecType.URL -> {
                if (value !is String) throw IllegalArgumentException("must be a string URL")
                validateUrl(value)
            }
            SpecType.ENUM -> {
                if (value !is String) throw IllegalArgumentException("must be a string")
                validateEnum(value)
            }
        }

        /** Validates text edited in the review screen and returns canonical text. */
        fun validateTextValue(raw: String): String {
            val text = raw.trim()
            return when (type) {
                SpecType.DECIMAL -> {
                    if (!DECIMAL_TEXT.matches(text)) throw IllegalArgumentException("must be a number")
                    val d = text.toDoubleOrNull()
                        ?: throw IllegalArgumentException("must be a number")
                    if (!d.isFinite()) throw IllegalArgumentException("must be a finite number")
                    checkRange(d)
                    formatNumber(d)
                }
                SpecType.INTEGER -> {
                    if (!INTEGER_TEXT.matches(text)) {
                        throw IllegalArgumentException("must be a whole number")
                    }
                    val number = text.toLongOrNull()
                        ?: throw IllegalArgumentException("must be a whole number")
                    checkRange(number.toDouble())
                    number.toString()
                }
                SpecType.TEXT -> validateText(text)
                SpecType.URL -> validateUrl(text)
                SpecType.ENUM -> validateEnum(text)
            }
        }

        private fun checkRange(value: Double) {
            val min = minExclusive
            val max = maxInclusive
            if (min != null && value <= min) {
                throw IllegalArgumentException(
                    if (max != null) "must be greater than ${formatNumber(min)} and at most ${formatNumber(max)}"
                    else "must be greater than ${formatNumber(min)}",
                )
            }
            if (max != null && value > max) {
                throw IllegalArgumentException("must be at most ${formatNumber(max)}")
            }
        }

        private fun validateText(raw: String): String {
            val text = raw.trim()
            if (text.isEmpty()) throw IllegalArgumentException("must not be blank; use null for unknown")
            if (text.length > maxLength) {
                throw IllegalArgumentException("must be at most $maxLength characters")
            }
            if (isPlaceholder(text)) {
                throw IllegalArgumentException("must use null for unknown, not \"$text\"")
            }
            return text
        }

        private fun validateUrl(raw: String): String {
            val text = raw.trim()
            if (text.isEmpty()) throw IllegalArgumentException("must not be blank; use null for unknown")
            if (text.length > maxLength) {
                throw IllegalArgumentException("must be at most $maxLength characters")
            }
            if (isPlaceholder(text)) {
                throw IllegalArgumentException("must use null for unknown, not \"$text\"")
            }
            validateHttpUrl(text)?.let { throw IllegalArgumentException(it) }
            return text
        }

        private fun validateEnum(raw: String): String {
            val text = raw.trim()
            if (text.isEmpty()) throw IllegalArgumentException("must not be blank; use null for unknown")
            if (text !in options) {
                throw IllegalArgumentException("must be one of: ${options.joinToString(", ")}")
            }
            return text
        }

        companion object {
            private val DECIMAL_TEXT = Regex("^[+-]?(\\d+(\\.\\d*)?|\\.\\d+)([eE][+-]?\\d+)?$")
            private val INTEGER_TEXT = Regex("^[+-]?\\d+$")

            fun fromJsonKey(key: String): SpecField? = entries.firstOrNull { it.jsonKey == key }
        }
    }

    data class ConfigSource(
        val publisher: String,
        val title: String,
        val url: String,
        val sourceType: String,
        val coversFields: List<String> = emptyList(),
    )

    data class ConfigVerification(
        val status: String,
        val confidence: String,
        val lastVerified: String? = null,
        val notes: String? = null,
    )

    data class SetupInputs(
        val nickname: String = "",
        val manufacturer: String = "",
        val model: String = "",
        val variant: String = "",
        val generation: String = "",
        val year: String = "",
        val category: String = "",
        val energySource: String = "",
        val batteryCapacityKwh: String = "",
        val fuelTankLiters: String = "",
        val ratedKmPerCharge: String = "",
        val powerKw: String = "",
    ) {
        /** At least one identifying clue is needed for a useful research prompt. */
        fun hasIdentifyingInfo(): Boolean =
            listOf(nickname, manufacturer, model).any { it.isNotBlank() }
    }

    /** Values carried from the AI path into the full manual wizard fallback. */
    data class ManualFallbackPrefill(
        val nickname: String,
        val category: String,
        val energySource: String,
        val batteryCapacityKwh: String,
        val ratedKmPerCharge: String,
    )

    fun manualFallbackPrefill(inputs: SetupInputs): ManualFallbackPrefill =
        ManualFallbackPrefill(
            nickname = inputs.nickname.trim().ifBlank {
                listOf(inputs.manufacturer.trim(), inputs.model.trim())
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
            },
            category = inputs.category.trim().takeIf { it in CATEGORY_NAMES }.orEmpty(),
            energySource = inputs.energySource.trim()
                .takeIf { it in SUPPORTED_ENERGY_SOURCES }.orEmpty(),
            batteryCapacityKwh = inputs.batteryCapacityKwh.trim(),
            ratedKmPerCharge = inputs.ratedKmPerCharge.trim(),
        )

    /** Parsed and validated input JSON, before the person edits anything. */
    data class ParsedVehicleConfig(
        val name: String,
        val category: String,
        val subcategory: String?,
        val propulsion: String,
        val fuelType: String,
        val energySource: String,
        val manufacturerId: String?,
        val manufacturerName: String,
        val manufacturerBrand: String?,
        val modelName: String,
        val variant: String?,
        val generation: String?,
        val year: Int?,
        val modelYears: List<Int>,
        val specs: Map<SpecField, String>,
        val estimates: Map<SpecField, String>,
        val verification: ConfigVerification,
        val sources: List<ConfigSource>,
    ) {
        fun toDraft(): VehicleConfigDraft {
            val merged = LinkedHashMap<SpecField, String>()
            merged.putAll(specs)
            merged.putAll(estimates)
            val provenance = LinkedHashMap<SpecField, ConfigProvenance>()
            specs.keys.forEach { provenance[it] = ConfigProvenance.VERIFIED }
            estimates.keys.forEach { provenance[it] = ConfigProvenance.ESTIMATED }
            return VehicleConfigDraft(
                name = name,
                category = category,
                subcategory = subcategory.orEmpty(),
                energySource = energySource,
                propulsion = propulsion,
                fuelType = fuelType,
                manufacturerId = manufacturerId.orEmpty(),
                manufacturerName = manufacturerName,
                manufacturerBrand = manufacturerBrand.orEmpty(),
                modelName = modelName,
                variant = variant.orEmpty(),
                generation = generation.orEmpty(),
                year = year?.toString().orEmpty(),
                modelYears = modelYears,
                specs = merged,
                provenance = provenance,
                verificationStatus = verification.status,
                verificationConfidence = verification.confidence,
                lastVerified = verification.lastVerified.orEmpty(),
                verificationNotes = verification.notes.orEmpty(),
                sources = sources,
            )
        }
    }

    /**
     * Editable review state. All editable values are held as text so partial
     * typing is never lost; validation happens again before saving.
     */
    data class VehicleConfigDraft(
        val name: String = "",
        val category: String = "",
        val subcategory: String = "",
        val energySource: String = "",
        val propulsion: String = "",
        val fuelType: String = "",
        val manufacturerId: String = "",
        val manufacturerName: String = "",
        val manufacturerBrand: String = "",
        val modelName: String = "",
        val variant: String = "",
        val generation: String = "",
        val year: String = "",
        val modelYears: List<Int> = emptyList(),
        val specs: Map<SpecField, String> = emptyMap(),
        val provenance: Map<SpecField, ConfigProvenance> = emptyMap(),
        val editedSpecs: Set<SpecField> = emptySet(),
        val editedIdentity: Set<String> = emptySet(),
        val verificationStatus: String = "unverified",
        val verificationConfidence: String = "low",
        val lastVerified: String = "",
        val verificationNotes: String = "",
        val sources: List<ConfigSource> = emptyList(),
        val regNo: String = "",
        val purchaseDate: String = "",
        val odometer: String = "",
        val operatingHours: String = "",
        val batteryRate: String = formatNumber(DEFAULT_BATTERY_RATE),
        val batteryLifeYears: String = formatNumber(DEFAULT_BATTERY_LIFE_YEARS),
        val chargeCycles: String = DEFAULT_CHARGE_CYCLES.toString(),
        val dailyKmPlan: String = formatNumber(DEFAULT_DAILY_KM),
        val acquisitionPriceInr: String = "",
        val comparablePetrolKmL: String = "",
        val bepHorizonMonths: String = "",
    ) {
        fun specText(field: SpecField): String = specs[field].orEmpty()

        fun statusOf(field: SpecField): FieldStatus {
            val value = specText(field).trim()
            if (value.isEmpty()) return FieldStatus.UNKNOWN
            if (field in editedSpecs) return FieldStatus.EDITED
            return when (provenance[field]) {
                ConfigProvenance.VERIFIED -> FieldStatus.IMPORTED_VERIFIED
                ConfigProvenance.ESTIMATED -> FieldStatus.IMPORTED_ESTIMATED
                null -> FieldStatus.UNKNOWN
            }
        }

        fun identityStatus(key: String, value: String): FieldStatus = when {
            value.isBlank() -> FieldStatus.UNKNOWN
            key in editedIdentity -> FieldStatus.EDITED
            else -> FieldStatus.IMPORTED_VERIFIED
        }

        fun updateSpec(field: SpecField, value: String): VehicleConfigDraft = copy(
            specs = specs + (field to value),
            editedSpecs = editedSpecs + field,
        )

        fun updateIdentity(key: String, transform: (VehicleConfigDraft) -> VehicleConfigDraft): VehicleConfigDraft =
            transform(this).copy(editedIdentity = editedIdentity + key)
    }

    /** Canonical, fully validated draft with typed values ready to persist. */
    data class ValidatedVehicleConfig(
        val draft: VehicleConfigDraft,
        val specs: Map<SpecField, String>,
        val year: Int?,
        val verification: ConfigVerification,
        val sources: List<ConfigSource>,
        val odometer: Double,
        val operatingHours: Double?,
        val batteryRate: Double?,
        val batteryLifeYears: Double?,
        val chargeCycles: Int?,
        val dailyKmPlan: Double?,
        val acquisitionPriceInr: Double?,
        val comparablePetrolKmL: Double?,
        val bepHorizonMonths: Double?,
    ) {
        fun toVehicle(id: String): Vehicle {
            require(id.isNotBlank()) { "Vehicle ID is required." }
            val d = draft
            val electric = d.energySource == SOURCE_ELECTRICITY
            val ratedRange = specDouble(SpecField.RATED_KM_PER_CHARGE)
            val tank = specDouble(SpecField.FUEL_TANK_LITERS)
            return Vehicle(
                id = id,
                name = d.name.trim(),
                type = CATEGORY_NAMES[d.category] ?: d.category,
                energySource = d.energySource,
                category = d.category,
                subcategory = d.subcategory.trim(),
                trackingBasis = CATEGORY_TRACKING[d.category] ?: TRACKING_BASIS_DISTANCE_KM,
                referenceRecordId = referenceRecordId(),
                referenceDatabaseVersion = REFERENCE_DATABASE_VERSION,
                referenceRawJson = toReferenceRecordJson(),
                regNo = d.regNo.trim(),
                purchaseDate = d.purchaseDate.trim(),
                initialOdometer = odometer,
                initialOperatingHours = operatingHours,
                batteryCapacity = if (electric) specDouble(SpecField.BATTERY_CAPACITY_KWH) else null,
                batteryRate = if (electric) batteryRate else null,
                batteryLifeYears = if (electric) batteryLifeYears else null,
                chargeCycles = if (electric) chargeCycles else null,
                ratedKmPerCharge = if (electric) ratedRange else null,
                dailyKmPlan = if (electric) dailyKmPlan else null,
                acquisitionPriceInr = if (electric) acquisitionPriceInr else null,
                comparablePetrolKmL = if (electric) comparablePetrolKmL else null,
                bepHorizonMonths = if (electric) bepHorizonMonths else null,
                tankCapacity = tank,
                tankCapacityLiters = tank,
                cargoCapacityLiters = specDouble(SpecField.CARGO_CAPACITY_LITERS),
                seatingCapacity = specInt(SpecField.SEATING_CAPACITY),
                wheelCount = specInt(SpecField.WHEEL_COUNT),
                axleConfiguration = specText(SpecField.AXLE_CONFIGURATION),
                powerKw = specDouble(SpecField.POWER_KW),
                engineDisplacementCc = specDouble(SpecField.ENGINE_DISPLACEMENT_CC),
                torqueNm = specDouble(SpecField.TORQUE_NM),
                engineOilGrade = specText(SpecField.ENGINE_OIL_GRADE),
            )
        }

        fun referenceRecordId(): String {
            val parts = listOf(
                draft.manufacturerBrand.ifBlank { draft.manufacturerName },
                draft.modelName,
                draft.variant,
                draft.year,
            ).map(::slug).filter { it.isNotBlank() }
            val body = parts.joinToString("_").ifBlank { slug(draft.name) }.ifBlank { "vehicle" }
            return ("local_" + body).take(120)
        }

        fun referenceRecordLabel(): String = listOfNotNull(
            draft.manufacturerBrand.ifBlank { draft.manufacturerName }.takeIf { it.isNotBlank() },
            draft.modelName.takeIf { it.isNotBlank() },
            draft.variant.takeIf { it.isNotBlank() },
            draft.year.takeIf { it.isNotBlank() },
        ).joinToString(" · ")

        /** Builds a reference-schema-shaped record from the reviewed values. */
        fun toReferenceRecordJson(): String {
            val root = JSONObject()
            root.put("id", referenceRecordId())
            root.put("schema_version", REFERENCE_SCHEMA_VERSION)

            root.put(
                "manufacturer",
                JSONObject()
                    .put("id", draft.manufacturerId.ifBlank { slug(draft.manufacturerName).ifBlank { "manufacturer" } })
                    .put("name", draft.manufacturerName)
                    .put("brand", draft.manufacturerBrand.ifBlank { draft.manufacturerName }),
            )
            root.put(
                "model",
                JSONObject()
                    .put("id", slug(draft.modelName).ifBlank { "model" })
                    .put("name", draft.modelName)
                    .put("official_product_name", draft.modelName)
                    .put("variant", draft.variant.ifBlank { draft.modelName })
                    .put("generation", nullable(draft.generation.trim()))
                    .put("year", year ?: 0)
                    .put(
                        "model_years",
                        JSONArray().also { arr ->
                            val years = draft.modelYears.ifEmpty { listOfNotNull(year) }
                            years.forEach { arr.put(it) }
                        },
                    )
                    .put("market", ""),
            )
            root.put(
                "classification",
                JSONObject()
                    .put("category", draft.category)
                    .put("subcategory", draft.subcategory.trim()),
            )
            root.put(
                "powertrain",
                JSONObject()
                    .put("propulsion", draft.propulsion)
                    .put("fuel_type", draft.fuelType)
                    .put("power", nullable(specDouble(SpecField.POWER_KW)))
                    .put("power_unit", "kW")
                    .put("engine_displacement_cc", nullable(specDouble(SpecField.ENGINE_DISPLACEMENT_CC)))
                    .put("torque", nullable(specDouble(SpecField.TORQUE_NM)))
                    .put("torque_unit", "Nm"),
            )
            root.put(
                "energy_storage",
                JSONObject()
                    .put("fuel_tank_liters", nullable(specDouble(SpecField.FUEL_TANK_LITERS)))
                    .put("battery_capacity_kwh", nullable(specDouble(SpecField.BATTERY_CAPACITY_KWH)))
                    .put("battery_usable_kwh", nullable(specDouble(SpecField.BATTERY_USABLE_KWH)))
                    .put("battery_voltage_v", nullable(specDouble(SpecField.BATTERY_VOLTAGE_V)))
                    .put("battery_capacity_ah", nullable(specDouble(SpecField.BATTERY_CAPACITY_AH))),
            )
            root.put(
                "dimensions",
                JSONObject()
                    .put("seating_capacity", nullable(specInt(SpecField.SEATING_CAPACITY)))
                    .put("cargo_capacity_liters", nullable(specDouble(SpecField.CARGO_CAPACITY_LITERS)))
                    .put("wheel_count", nullable(specInt(SpecField.WHEEL_COUNT)))
                    .put("axle_configuration", nullable(specText(SpecField.AXLE_CONFIGURATION))),
            )
            root.put(
                "efficiency",
                JSONObject().put(
                    "metrics",
                    JSONArray().also { metrics ->
                        fun addMetric(field: SpecField, metricType: String, unit: String) {
                            val value = specDouble(field) ?: return
                            val estimated = draft.provenance[field] == ConfigProvenance.ESTIMATED
                            metrics.put(
                                JSONObject()
                                    .put("metric_type", metricType)
                                    .put("value", value)
                                    .put("unit", unit)
                                    .put("source_type", efficiencySourceType(estimated))
                                    .put("source_url", sources.firstOrNull()?.url.orEmpty()),
                            )
                        }
                        addMetric(SpecField.RATED_KM_PER_CHARGE, "electric_range", "km")
                        addMetric(SpecField.FUEL_ECONOMY_KML, "fuel_economy", "km_per_liter")
                    },
                ),
            )
            root.put(
                "maintenance",
                JSONObject()
                    .put("engine_oil_grade", nullable(specText(SpecField.ENGINE_OIL_GRADE)))
                    .put("engine_oil_capacity_liters", nullable(specDouble(SpecField.ENGINE_OIL_CAPACITY_LITERS)))
                    .put("coolant_spec", nullable(specText(SpecField.COOLANT_SPEC)))
                    .put("tire_size_front", nullable(specText(SpecField.TIRE_SIZE_FRONT)))
                    .put("tire_size_rear", nullable(specText(SpecField.TIRE_SIZE_REAR)))
                    .put("tire_pressure_front_psi", nullable(specDouble(SpecField.TIRE_PRESSURE_FRONT_PSI)))
                    .put("tire_pressure_rear_psi", nullable(specDouble(SpecField.TIRE_PRESSURE_REAR_PSI)))
                    .put("service_interval_value", nullable(specDouble(SpecField.SERVICE_INTERVAL_VALUE)))
                    .put("service_interval_unit", nullable(specText(SpecField.SERVICE_INTERVAL_UNIT)))
                    .put("service_interval_months", nullable(specInt(SpecField.SERVICE_INTERVAL_MONTHS)))
                    .put("service_schedule_summary", nullable(specText(SpecField.SERVICE_SCHEDULE_SUMMARY)))
                    .put("warranty", nullable(specText(SpecField.WARRANTY)))
                    .put("handbook_url", nullable(specText(SpecField.HANDBOOK_URL))),
            )
            root.put("aliases", JSONArray())
            root.put(
                "sources",
                JSONArray().also { arr ->
                    sources.forEachIndexed { index, source ->
                        arr.put(
                            JSONObject()
                                .put("source_id", "src_${index + 1}")
                                .put("publisher", source.publisher)
                                .put("title", source.title)
                                .put("url", source.url)
                                .put("source_type", source.sourceType)
                                .put("covers_fields", JSONArray().also { fields -> source.coversFields.forEach(fields::put) }),
                        )
                    }
                },
            )
            root.put("discrepancies", JSONArray())
            root.put(
                "verification",
                JSONObject()
                    .put("status", verification.status)
                    .put("confidence", verification.confidence)
                    .put("last_verified", verification.lastVerified.orEmpty())
                    .put("notes", nullable(verification.notes)),
            )
            return root.toString()
        }

        private fun efficiencySourceType(estimated: Boolean): String = when {
            estimated || verification.status == "estimated" || verification.status == "unverified" -> "estimated"
            verification.status == "officially_verified" -> "officially_verified"
            verification.status == "cross_verified" -> "independently_tested"
            else -> "secondary_source"
        }

        private fun specDouble(field: SpecField): Double? = specs[field]?.toDoubleOrNull()

        private fun specInt(field: SpecField): Int? = specs[field]?.toIntOrNull()

        private fun specText(field: SpecField): String? = specs[field]?.trim()?.takeIf { it.isNotBlank() }
    }

    data class DuplicateMatch(
        val vehicle: Vehicle,
        val reasons: List<String>,
    )

    // ---------------------------------------------------------------------
    // Prompt generation (derived from the same metadata as the parser)
    // ---------------------------------------------------------------------

    private const val PROMPT_RECOMMENDATION =
        "Suggested assistant: a general AI chat with web browsing, such as ChatGPT, Google Gemini, " +
            "Microsoft Copilot, or Claude. A free tier is enough — no API key, paid subscription, " +
            "FleetPulse login, or account connection is required."

    /** Returns the assistant recommendation shown in the UI and included in the prompt. */
    fun recommendedAssistantText(): String = PROMPT_RECOMMENDATION

    /**
     * Plain-text research request generated from [SCHEMA], [SpecField] and the
     * app's allowed values. It includes only the details the person filled in.
     */
    fun aiPrompt(inputs: SetupInputs): String = buildString {
        appendLine("You are helping me add one vehicle to FleetPulse, an offline Android vehicle tracker.")
        appendLine("Research the exact vehicle configuration using reliable sources and return ONLY the JSON schema below.")
        appendLine()
        appendLine(PROMPT_RECOMMENDATION)
        appendLine()
        appendLine("My vehicle details (all optional; \"(not provided)\" means research it):")
        appendLine("- Display name / nickname: ${shown(inputs.nickname)}")
        appendLine("- Manufacturer / brand: ${shown(inputs.manufacturer)}")
        appendLine("- Model: ${shown(inputs.model)}")
        appendLine("- Variant / trim: ${shown(inputs.variant)}")
        appendLine("- Generation: ${shown(inputs.generation)}")
        appendLine("- Model year: ${shown(inputs.year)}")
        appendLine("- Category: ${shown(categoryPromptValue(inputs.category))}")
        appendLine("- Fuel / energy type: ${shown(inputs.energySource)}")
        appendLine("- Known battery capacity: ${shown(inputs.batteryCapacityKwh, "kWh")}")
        appendLine("- Known fuel tank capacity: ${shown(inputs.fuelTankLiters, "L")}")
        appendLine("- Known rated range per charge: ${shown(inputs.ratedKmPerCharge, "km")}")
        appendLine("- Known power: ${shown(inputs.powerKw, "kW")}")
        appendLine()
        appendLine("Research rules:")
        appendLine("- Identify the exact manufacturer, model, variant/trim, generation and model year. Never mix specifications between variants, generations, markets or battery/fuel versions.")
        appendLine("- Do not guess. Use JSON null for any unknown value. Never write strings such as \"unknown\", \"N/A\", \"-\" or 0 as a substitute for null.")
        appendLine("- Put values confirmed by official manufacturer/regulator documentation in \"specs\".")
        appendLine("- Put estimates or unverified values in \"estimates\" instead, and never put the same key in both \"specs\" and \"estimates\".")
        appendLine("- State verification status and confidence honestly. If status is \"estimated\" or \"unverified\", leave \"specs\" empty and use \"estimates\".")
        appendLine("- List only source pages you actually used in \"sources\", with real http/https URLs and a sourceType such as official_manufacturer, official_spec_sheet, government_certification or automotive_portal.")
        appendLine("- If sources disagree, do not choose silently: lower confidence and explain the conflict in verification.notes.")
        appendLine("- Use real JSON numbers (not quoted strings) for numeric fields and null for missing optional fields. Do not add fields that are not in the schema.")
        appendLine("- Use lower-case enum values exactly as listed below.")
        appendLine("- Return the JSON object only: no markdown code fences, no commentary before or after it, and no trailing commas.")
        appendLine()
        appendLine("FleetPulse import schema: $SCHEMA (version $VERSION)")
        appendLine("Allowed categories: ${CATEGORY_NAMES.keys.joinToString(", ")}")
        appendLine("Allowed subspecies/cat: use a short lower-case snake_case subcategory such as electric_scooter, suv, agricultural_tractor, or null.")
        appendLine("Allowed propulsion values: ${PROPULSIONS.joinToString(", ")}")
        appendLine("Allowed fuelType values: ${FUEL_TYPES.joinToString(", ")}")
        appendLine("Accepted propulsion/fuelType combinations for FleetPulse:")
        appendLine("- bev + electric => Electricity")
        appendLine("- ice + petrol => Petrol; ice + diesel => Diesel; ice + cng or cng_petrol_bi_fuel => CNG; ice + lpg or lpg_petrol_bi_fuel => LPG")
        appendLine("- mild_hybrid, strong_hybrid or phev + a liquid fuel => Hybrid")
        appendLine("- fcev/hydrogen, flex_fuel, non_motorized/none are not supported by FleetPulse; do not use them.")
        appendLine("Allowed verification.status values: ${VERIFICATION_STATUSES.joinToString(", ")}")
        appendLine("Allowed verification.confidence values: ${CONFIDENCES.joinToString(", ")}")
        appendLine("Top-level shape:")
        appendLine("{")
        appendLine("  \"schema\": \"$SCHEMA\",")
        appendLine("  \"version\": $VERSION,")
        appendLine("  \"vehicle\": {")
        appendLine("    \"name\": \"<short display name>\",")
        appendLine("    \"category\": \"<allowed category>\",")
        appendLine("    \"subcategory\": \"<snake_case or null>\",")
        appendLine("    \"propulsion\": \"<allowed propulsion>\",")
        appendLine("    \"fuelType\": \"<allowed fuelType>\",")
        appendLine("    \"manufacturer\": { \"id\": \"<lower-case id or null>\", \"name\": \"<legal manufacturer name>\", \"brand\": \"<brand or null>\" },")
        appendLine("    \"model\": { \"name\": \"<model name>\", \"variant\": \"<variant or null>\", \"generation\": \"<generation or null>\", \"year\": 2024, \"modelYears\": [2024] },")
        appendLine("    \"specs\": { ... },")
        appendLine("    \"estimates\": { ... },")
        appendLine("    \"verification\": { \"status\": \"<allowed status>\", \"confidence\": \"<allowed confidence>\", \"lastVerified\": \"YYYY-MM-DD\", \"notes\": null },")
        appendLine("    \"sources\": [ { \"publisher\": \"...\", \"title\": \"...\", \"url\": \"https://...\", \"sourceType\": \"official_manufacturer\", \"coversFields\": [\"...\"] } ]")
        appendLine("  }")
        appendLine("}")
        appendLine("Exact allowed keys and types inside vehicle.specs and vehicle.estimates (omit or use null when unknown):")
        SpecField.entries.forEach { field ->
            append("- \"${field.jsonKey}\": ${fieldPromptType(field)}")
            if (field.type == SpecType.ENUM) append(" (one of ${field.options.joinToString(", ")})")
            appendLine()
        }
        appendLine("Use manufacturer-verified values in vehicle.specs and estimates only in vehicle.estimates. If you cannot identify the exact vehicle or verify any specification, return the closest honest JSON with nulls/estimates rather than inventing data.")
    }.trimEnd()

    private fun fieldPromptType(field: SpecField): String = when (field.type) {
        SpecType.DECIMAL -> buildString {
            append("number")
            if (field.unit.isNotBlank()) append(" (${field.unit})")
            val min = field.minExclusive
            val max = field.maxInclusive
            if (min != null && max != null) append(", greater than ${formatNumber(min)} and at most ${formatNumber(max)}")
            else if (min != null) append(", greater than ${formatNumber(min)}")
            else if (max != null) append(", at most ${formatNumber(max)}")
        }
        SpecType.INTEGER -> buildString {
            append("integer")
            if (field.unit.isNotBlank()) append(" (${field.unit})")
            val min = field.minExclusive
            val max = field.maxInclusive
            if (min != null && max != null) append(", greater than ${formatNumber(min)} and at most ${formatNumber(max)}")
            else if (min != null) append(", greater than ${formatNumber(min)}")
            else if (max != null) append(", at most ${formatNumber(max)}")
        }
        SpecType.TEXT -> "string (at most ${field.maxLength} characters)"
        SpecType.URL -> "http/https URL string"
        SpecType.ENUM -> "string"
    }

    private fun shown(value: String, unit: String = ""): String {
        val v = value.trim()
        if (v.isEmpty()) return "(not provided)"
        return if (unit.isNotBlank()) "$v $unit" else v
    }

    private fun categoryPromptValue(id: String): String =
        if (id.isBlank()) "" else CATEGORY_NAMES[id]?.let { label -> "$label (id: $id)" } ?: id

    // ---------------------------------------------------------------------
    // Strict JSON parsing and validation
    // ---------------------------------------------------------------------

    /**
     * Parses and validates untrusted pasted/picked JSON locally. Unsupported
     * schema versions, unknown or unsupported fields, wrong JSON types,
     * invalid ranges and contradictory values all fail with clear messages.
     */
    fun parse(json: String): Result<ParsedVehicleConfig> = runCatching {
        val root = parseStrictObject(json)
        val errors = mutableListOf<String>()
        rejectUnknown(root, setOf("schema", "version", "vehicle"), "", errors)

        val schema = readString(root, "schema", "schema", errors, required = true, maxLength = 120)
        if (schema != null && schema != SCHEMA) {
            errors += "Unsupported schema \"$schema\". Expected \"$SCHEMA\"."
        }
        val version = readVersion(root, errors)
        if (version != null && version != VERSION) {
            errors += "Unsupported schema version $version. This app reads version $VERSION."
        }
        // A wrong/unsupported envelope should not produce a cascade of
        // misleading field errors; unknown root keys are still reported.
        if (errors.isNotEmpty()) throw IllegalArgumentException(errors.joinToString("\n"))

        val vehicle = readObject(root, "vehicle", "vehicle", errors, required = true, allowed = VEHICLE_KEYS)
            ?: throw IllegalArgumentException(errors.joinToString("\n"))

        val name = readString(vehicle, "name", "vehicle.name", errors, required = true, maxLength = 120)
        val category = readEnum(vehicle, "category", "vehicle.category", CATEGORY_NAMES.keys, errors, required = true)
        val subcategory = readOptionalString(
            vehicle, "subcategory", "vehicle.subcategory", errors, maxLength = 64,
        )?.also {
            if (!SUBCATEGORY_PATTERN.matches(it)) {
                errors += "vehicle.subcategory must contain only lower-case letters, numbers and underscores."
            }
        }
        val propulsion = readEnum(vehicle, "propulsion", "vehicle.propulsion", PROPULSIONS, errors, required = true)
        val fuelType = readEnum(vehicle, "fuelType", "vehicle.fuelType", FUEL_TYPES, errors, required = true)

        val manufacturer = readObject(
            vehicle, "manufacturer", "vehicle.manufacturer", errors, required = true, allowed = MANUFACTURER_KEYS,
        )
        var manufacturerId: String? = null
        var manufacturerName: String? = null
        var manufacturerBrand: String? = null
        if (manufacturer != null) {
            manufacturerId = readOptionalString(
                manufacturer, "id", "vehicle.manufacturer.id", errors, maxLength = 64,
            )?.also {
                if (!ID_PATTERN.matches(it)) {
                    errors += "vehicle.manufacturer.id must contain only lower-case letters, numbers and underscores."
                }
            }
            manufacturerName = readString(
                manufacturer, "name", "vehicle.manufacturer.name", errors, required = true, maxLength = 120,
            )
            manufacturerBrand = readOptionalString(
                manufacturer, "brand", "vehicle.manufacturer.brand", errors, maxLength = 80,
            )
        }

        val model = readObject(
            vehicle, "model", "vehicle.model", errors, required = true, allowed = MODEL_KEYS,
        )
        var modelName: String? = null
        var variant: String? = null
        var generation: String? = null
        var modelYear: Int? = null
        val modelYears = mutableListOf<Int>()
        if (model != null) {
            modelName = readString(model, "name", "vehicle.model.name", errors, required = true, maxLength = 120)
            variant = readOptionalString(model, "variant", "vehicle.model.variant", errors, maxLength = 120)
            generation = readOptionalString(model, "generation", "vehicle.model.generation", errors, maxLength = 120)
            modelYear = readOptionalInt(model, "year", "vehicle.model.year", errors, 1950, 2035)
            modelYears += readIntArray(
                model, "modelYears", "vehicle.model.modelYears", errors, 1950, 2035, maxItems = 50,
            )
            if (modelYears.distinct().size != modelYears.size) {
                errors += "vehicle.model.modelYears must not contain duplicates."
            }
            if (modelYear != null && modelYears.isNotEmpty() && modelYear !in modelYears) {
                errors += "vehicle.model.year ($modelYear) must be included in vehicle.model.modelYears."
            }
        }

        val specs = parseSpecMap(vehicle, "specs", false, errors)
        val estimates = parseSpecMap(vehicle, "estimates", true, errors)
        val both = specs.keys intersect estimates.keys
        if (both.isNotEmpty()) {
            errors += "These fields appear in both vehicle.specs and vehicle.estimates: " +
                both.joinToString(", ") { it.jsonKey } + ". Keep verified values in specs and estimates in estimates only."
        }
        validateSpecPairs(specs + estimates, errors, "vehicle.specs")

        val verification = parseVerification(vehicle, errors)
        val sources = parseSources(vehicle, errors)
        validateVerificationAndSources(verification, sources, specs, errors)

        var energySource: String? = null
        if (propulsion != null && fuelType != null) {
            energySource = energySourceFor(propulsion, fuelType)
            if (energySource == null) {
                errors += unsupportedCombinationMessage(propulsion, fuelType)
            }
        }

        if (errors.isNotEmpty()) throw IllegalArgumentException(errors.joinToString("\n"))
        ParsedVehicleConfig(
            name = name!!,
            category = category!!,
            subcategory = subcategory,
            propulsion = propulsion!!,
            fuelType = fuelType!!,
            energySource = energySource!!,
            manufacturerId = manufacturerId,
            manufacturerName = manufacturerName!!,
            manufacturerBrand = manufacturerBrand,
            modelName = modelName!!,
            variant = variant,
            generation = generation,
            year = modelYear,
            modelYears = modelYears,
            specs = specs,
            estimates = estimates,
            verification = verification!!,
            sources = sources,
        )
    }

    /**
     * Re-validates the edited review draft and canonicalizes values before
     * saving. It enforces the same field types/ranges and the app's own
     * requirements (for example battery capacity for an electric vehicle).
     */
    fun validateDraft(draft: VehicleConfigDraft): Result<ValidatedVehicleConfig> = runCatching {
        val errors = mutableListOf<String>()

        val name = draft.name.trim()
        if (name.isBlank()) errors += "Vehicle name is required."
        else if (name.length > 120) errors += "Vehicle name must be at most 120 characters."

        val category = draft.category.trim()
        if (category !in CATEGORY_NAMES) {
            errors += "Category must be one of: ${CATEGORY_NAMES.keys.joinToString(", ")}."
        }
        val subcategory = draft.subcategory.trim()
        if (subcategory.isNotEmpty() && !SUBCATEGORY_PATTERN.matches(subcategory)) {
            errors += "Subcategory must contain only lower-case letters, numbers and underscores."
        }
        val energySource = draft.energySource.trim()
        if (energySource !in SUPPORTED_ENERGY_SOURCES) {
            errors += "Energy source must be one of: ${SUPPORTED_ENERGY_SOURCES.joinToString(", ")}."
        }
        val manufacturerName = draft.manufacturerName.trim()
        if (manufacturerName.isBlank()) errors += "Manufacturer name is required."
        else if (manufacturerName.length > 120) errors += "Manufacturer name must be at most 120 characters."
        val manufacturerBrand = draft.manufacturerBrand.trim()
        if (manufacturerBrand.length > 80) errors += "Manufacturer brand must be at most 80 characters."
        val manufacturerId = draft.manufacturerId.trim()
        if (manufacturerId.isNotEmpty()) {
            if (manufacturerId.length > 64 || !ID_PATTERN.matches(manufacturerId)) {
                errors += "Manufacturer ID must contain only lower-case letters, numbers and underscores."
            }
        }
        val modelName = draft.modelName.trim()
        if (modelName.isBlank()) errors += "Model name is required."
        else if (modelName.length > 120) errors += "Model name must be at most 120 characters."
        val variant = draft.variant.trim()
        if (variant.length > 120) errors += "Variant must be at most 120 characters."
        val generation = draft.generation.trim()
        if (generation.length > 120) errors += "Generation must be at most 120 characters."

        val year = if (draft.year.isBlank()) {
            null
        } else {
            val parsed = draft.year.trim().toIntOrNull()
            if (parsed == null) errors += "Model year must be a whole number."
            else if (parsed !in 1950..2035) errors += "Model year must be between 1950 and 2035."
            parsed?.takeIf { it in 1950..2035 }
        }

        val canonicalSpecs = LinkedHashMap<SpecField, String>()
        SpecField.entries.forEach { field ->
            val raw = draft.specs[field].orEmpty().trim()
            if (raw.isEmpty()) return@forEach
            try {
                canonicalSpecs[field] = field.validateTextValue(raw)
            } catch (e: IllegalArgumentException) {
                errors += "vehicle.specs.${field.jsonKey} ${e.message}."
            }
        }
        validateSpecPairs(canonicalSpecs, errors, "vehicle.specs")

        val electric = energySource == SOURCE_ELECTRICITY
        if (electric && SpecField.BATTERY_CAPACITY_KWH !in canonicalSpecs) {
            errors += "Battery capacity (kWh) is required for an electric vehicle."
        }

        val verificationStatus = draft.verificationStatus.trim()
        if (verificationStatus !in VERIFICATION_STATUSES) {
            errors += "Verification status must be one of: ${VERIFICATION_STATUSES.joinToString(", ")}."
        }
        val verificationConfidence = draft.verificationConfidence.trim()
        if (verificationConfidence !in CONFIDENCES) {
            errors += "Verification confidence must be one of: ${CONFIDENCES.joinToString(", ")}."
        }
        val lastVerified = draft.lastVerified.trim().takeIf { it.isNotEmpty() }?.also {
            if (!isIsoDate(it)) errors += "Verification date must use yyyy-MM-dd."
        }
        val verificationNotes = draft.verificationNotes.trim().takeIf { it.isNotEmpty() }
        if ((verificationNotes?.length ?: 0) > 1000) {
            errors += "Verification notes must be at most 1000 characters."
        }
        val verification = ConfigVerification(
            status = verificationStatus,
            confidence = verificationConfidence,
            lastVerified = lastVerified,
            notes = verificationNotes,
        )
        // Sources came from the strict parser and are not editable, but keep
        // the same checks so programmatically-created drafts are safe too.
        draft.sources.take(MAX_SOURCES).forEachIndexed { index, source ->
            val path = "vehicle.sources[$index]"
            if (source.publisher.isBlank()) errors += "$path.publisher is required."
            if (source.title.isBlank()) errors += "$path.title is required."
            validateHttpUrl(source.url)?.let { errors += "$path.url $it." }
            if (!SOURCE_TYPE_PATTERN.matches(source.sourceType)) {
                errors += "$path.sourceType must contain only lower-case letters, numbers and underscores."
            }
        }
        if (draft.sources.size > MAX_SOURCES) errors += "At most $MAX_SOURCES sources are allowed."
        val verifiedSpecs = canonicalSpecs.filterKeys {
            draft.provenance[it] == ConfigProvenance.VERIFIED
        }
        validateVerificationAndSources(verification, draft.sources, verifiedSpecs, errors)

        val regNo = draft.regNo.trim()
        if (regNo.length > 64) errors += "Registration number must be at most 64 characters."
        val purchaseDate = draft.purchaseDate.trim()
        if (purchaseDate.isNotEmpty() && !isIsoDate(purchaseDate)) {
            errors += "Purchase date must use yyyy-MM-dd."
        }
        val odometer = parseOptionalNonNegative(draft.odometer, "Current odometer", errors, allowZero = true, max = 10_000_000.0)
        val operatingHours = parseOptionalNonNegative(draft.operatingHours, "Current operating hours", errors, allowZero = true, max = 1_000_000.0)

        val batteryRate = if (electric) {
            parseOptionalNonNegative(draft.batteryRate, "Battery replacement rate", errors, allowZero = false, max = 100_000_000.0)
        } else null
        val batteryLifeYears = if (electric) {
            parseOptionalNonNegative(draft.batteryLifeYears, "Expected battery life", errors, allowZero = false, max = 100.0)
        } else null
        val chargeCycles = if (electric) {
            val raw = draft.chargeCycles.trim()
            val parsed = raw.toIntOrNull()
            when {
                raw.isEmpty() -> { errors += "Expected charge cycles is required."; null }
                parsed == null -> { errors += "Expected charge cycles must be a whole number."; null }
                parsed <= 0 || parsed > 1_000_000 -> { errors += "Expected charge cycles must be greater than 0."; null }
                else -> parsed
            }
        } else null
        val dailyKmPlan = if (electric) {
            parseOptionalNonNegative(draft.dailyKmPlan, "Average km per day", errors, allowZero = false, max = 2000.0)
        } else null
        val acquisitionPrice = if (electric) {
            parseOptionalNonNegative(draft.acquisitionPriceInr, "Vehicle purchase price", errors, allowZero = false, max = 100_000_000_000.0)
        } else null
        val comparablePetrolKmL = if (electric) {
            parseOptionalNonNegative(draft.comparablePetrolKmL, "Comparable petrol vehicle", errors, allowZero = false, max = 500.0)
        } else null
        val bepHorizonMonths = if (electric) {
            parseOptionalNonNegative(draft.bepHorizonMonths, "Break-even horizon", errors, allowZero = false, max = 1200.0)
        } else null
        if (electric && batteryRate == null) errors += "Battery replacement rate is required for an electric vehicle."
        if (electric && batteryLifeYears == null) errors += "Expected battery life is required for an electric vehicle."
        if (electric && dailyKmPlan == null) errors += "Average km per day is required for an electric vehicle."

        if (errors.isNotEmpty()) throw IllegalArgumentException(errors.joinToString("\n"))

        val normalized = normalizeDraftEnergy(
            draft = draft,
            energySource = energySource,
            category = category,
            subcategory = subcategory,
            name = name,
            manufacturerId = manufacturerId,
            manufacturerName = manufacturerName,
            manufacturerBrand = manufacturerBrand,
            modelName = modelName,
            variant = variant,
            generation = generation,
            year = year,
            canonicalSpecs = canonicalSpecs,
            verification = verification,
            regNo = regNo,
            purchaseDate = purchaseDate,
        )

        ValidatedVehicleConfig(
            draft = normalized,
            specs = canonicalSpecs,
            year = year,
            verification = verification,
            sources = draft.sources,
            odometer = odometer ?: 0.0,
            operatingHours = operatingHours,
            batteryRate = batteryRate,
            batteryLifeYears = batteryLifeYears,
            chargeCycles = chargeCycles,
            dailyKmPlan = dailyKmPlan,
            acquisitionPriceInr = acquisitionPrice,
            comparablePetrolKmL = comparablePetrolKmL,
            bepHorizonMonths = bepHorizonMonths,
        )
    }

    private fun normalizeDraftEnergy(
        draft: VehicleConfigDraft,
        energySource: String,
        category: String,
        subcategory: String,
        name: String,
        manufacturerId: String,
        manufacturerName: String,
        manufacturerBrand: String,
        modelName: String,
        variant: String,
        generation: String,
        year: Int?,
        canonicalSpecs: Map<SpecField, String>,
        verification: ConfigVerification,
        regNo: String,
        purchaseDate: String,
    ): VehicleConfigDraft {
        val (propulsion, fuelType) = normalizedPowerCombo(
            energySource = energySource,
            propulsion = draft.propulsion.trim(),
            fuelType = draft.fuelType.trim(),
        )
        return draft.copy(
            name = name,
            category = category,
            subcategory = subcategory,
            energySource = energySource,
            propulsion = propulsion,
            fuelType = fuelType,
            manufacturerId = manufacturerId,
            manufacturerName = manufacturerName,
            manufacturerBrand = manufacturerBrand,
            modelName = modelName,
            variant = variant,
            generation = generation,
            year = year?.toString().orEmpty(),
            modelYears = draft.modelYears.ifEmpty { listOfNotNull(year) },
            specs = canonicalSpecs,
            verificationStatus = verification.status,
            verificationConfidence = verification.confidence,
            lastVerified = verification.lastVerified.orEmpty(),
            verificationNotes = verification.notes.orEmpty(),
            regNo = regNo,
            purchaseDate = purchaseDate,
        )
    }

    private fun normalizedPowerCombo(energySource: String, propulsion: String, fuelType: String): Pair<String, String> {
        val existingEnergy = energySourceFor(propulsion, fuelType)
        if (existingEnergy == energySource) return propulsion to fuelType
        return when (energySource) {
            SOURCE_ELECTRICITY -> "bev" to "electric"
            SOURCE_PETROL -> "ice" to "petrol"
            SOURCE_DIESEL -> "ice" to "diesel"
            SOURCE_CNG -> "ice" to "cng"
            SOURCE_LPG -> "ice" to "lpg"
            SOURCE_HYBRID -> "strong_hybrid" to "petrol"
            else -> propulsion to fuelType
        }
    }

    /** Maps the reference-schema propulsion/fuelType pair to FleetPulse's energy source. */
    fun energySourceFor(propulsion: String, fuelType: String): String? = when (propulsion) {
        "bev" -> if (fuelType == "electric") SOURCE_ELECTRICITY else null
        "ice" -> when (fuelType) {
            "petrol" -> SOURCE_PETROL
            "diesel" -> SOURCE_DIESEL
            "cng", "cng_petrol_bi_fuel" -> SOURCE_CNG
            "lpg", "lpg_petrol_bi_fuel" -> SOURCE_LPG
            else -> null
        }
        "mild_hybrid", "strong_hybrid", "phev" ->
            if (fuelType in LIQUID_FUELS) SOURCE_HYBRID else null
        else -> null
    }

    private fun unsupportedCombinationMessage(propulsion: String, fuelType: String): String {
        val pair = "propulsion \"$propulsion\" with fuelType \"$fuelType\""
        return when {
            propulsion == "fcev" || fuelType == "hydrogen" ->
                "$pair is not supported by FleetPulse (only Electricity, Petrol, Diesel, CNG, LPG and Hybrid are supported)."
            fuelType == "flex_fuel" ->
                "$pair is not supported by FleetPulse (use petrol if the vehicle primarily runs on petrol, or leave it out)."
            propulsion == "non_motorized" || fuelType == "none" ->
                "$pair is not a motor vehicle supported by FleetPulse energy sources."
            else -> "$pair is invalid. Use bev+electric, ice+petrol/diesel/cng/lpg, or a hybrid propulsion with a liquid fuel."
        }
    }

    // ---------------------------------------------------------------------
    // Duplicate detection
    // ---------------------------------------------------------------------

    private data class VehicleIdentity(
        val manufacturer: String,
        val model: String,
        val variant: String,
        val year: Int?,
        val category: String,
        val energySource: String,
        val name: String,
    )

    /**
     * Detects likely duplicate vehicles before insertion. The caller must ask
     * the person to confirm; nothing is merged or overwritten here.
     */
    fun findLikelyDuplicates(candidate: Vehicle, existing: List<Vehicle>): List<DuplicateMatch> {
        val c = identityOf(candidate)
        val candidateReg = normalizeReg(candidate.regNo)
        return existing.mapNotNull { other ->
            val reasons = linkedSetOf<String>()
            val otherReg = normalizeReg(other.regNo)
            if (candidateReg.isNotBlank() && otherReg.isNotBlank() && candidateReg == otherReg) {
                reasons += "Same registration number"
            }
            val o = identityOf(other)
            if (c.manufacturer.isNotBlank() && c.model.isNotBlank() &&
                o.manufacturer.isNotBlank() && o.model.isNotBlank() &&
                c.category == o.category &&
                normalize(c.manufacturer) == normalize(o.manufacturer) &&
                normalize(c.model) == normalize(o.model)
            ) {
                val variantConflict = c.variant.isNotBlank() && o.variant.isNotBlank() &&
                    normalize(c.variant) != normalize(o.variant)
                val yearConflict = c.year != null && o.year != null && c.year != o.year
                if (!variantConflict && !yearConflict) {
                    reasons += "Same manufacturer, model" +
                        (if (c.variant.isNotBlank()) ", variant" else "") +
                        (if (c.year != null) " and year" else "")
                }
            }
            if (c.name.isNotBlank() && normalize(c.name) == normalize(o.name) &&
                c.category == o.category && c.energySource == o.energySource
            ) {
                reasons += "Same vehicle name, category and energy source"
            }
            if (o.manufacturer.isBlank() && o.model.isBlank() && c.model.isNotBlank()) {
                val otherName = normalize(other.name)
                val candidateModel = normalize(c.model)
                if (otherName.isNotBlank() && candidateModel.isNotBlank() &&
                    otherName == candidateModel && c.category == o.category
                ) {
                    reasons += "Existing vehicle name matches the imported model"
                }
            }
            if (reasons.isEmpty()) null else DuplicateMatch(other, reasons.toList())
        }
    }

    private fun identityOf(vehicle: Vehicle): VehicleIdentity {
        val root = vehicle.referenceRawJson?.let { runCatching { JSONObject(it) }.getOrNull() }
        val manufacturer = root?.optJSONObject("manufacturer")
        val model = root?.optJSONObject("model")
        val manufacturerName = manufacturer?.optString("brand")?.takeIf { it.isNotBlank() }
            ?: manufacturer?.optString("name")?.takeIf { it.isNotBlank() }
            ?: ""
        val modelName = model?.optString("name")?.takeIf { it.isNotBlank() } ?: ""
        // referenceRawJson fills a blank variant with the model name; treat
        // that as "variant not stated" so it never conflicts with a real one.
        val variant = model?.optString("variant")
            ?.takeIf { it.isNotBlank() && normalize(it) != normalize(modelName) }
            ?: ""
        val year = model?.optInt("year")?.takeIf { it in 1950..2035 }
        return VehicleIdentity(
            manufacturer = manufacturerName,
            model = modelName,
            variant = variant,
            year = year,
            category = vehicle.category,
            energySource = vehicle.energySource,
            name = vehicle.name,
        )
    }

    private fun normalize(value: String): String =
        value.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun normalizeReg(value: String): String =
        value.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")

    // ---------------------------------------------------------------------
    // Local .json file reader (path never leaves the device)
    // ---------------------------------------------------------------------

    /**
     * Reads a user-picked JSON document locally with a hard size cap. The
     * caller supplies the Android stream opener so this stays JVM-testable.
     */
    fun readJsonFile(open: () -> InputStream?): Result<String> = runCatching {
        val stream = try {
            open()
        } catch (e: Exception) {
            throw IllegalArgumentException("That file could not be opened.")
        } ?: throw IllegalArgumentException("That file could not be opened.")
        val bytes = try {
            stream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_FILE_BYTES) {
                        throw IllegalArgumentException("The selected file is too large (limit 200 KB).")
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("That file could not be read.")
        }
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        if (text.isBlank()) throw IllegalArgumentException("The selected file is empty.")
        if (text.length > MAX_JSON_CHARS) {
            throw IllegalArgumentException("The selected file is too large (limit 200 KB).")
        }
        text
    }

    // ---------------------------------------------------------------------
    // Parsing helpers
    // ---------------------------------------------------------------------

    private val VEHICLE_KEYS = setOf(
        "name", "category", "subcategory", "propulsion", "fuelType",
        "manufacturer", "model", "specs", "estimates", "verification", "sources",
    )
    private val MANUFACTURER_KEYS = setOf("id", "name", "brand")
    private val MODEL_KEYS = setOf("name", "variant", "generation", "year", "modelYears")
    private val SOURCE_KEYS = setOf("publisher", "title", "url", "sourceType", "coversFields")
    private val VERIFICATION_KEYS = setOf("status", "confidence", "lastVerified", "notes")

    private val ID_PATTERN = Regex("^[a-z0-9_]{1,64}$")
    private val SUBCATEGORY_PATTERN = Regex("^[a-z0-9_]{1,64}$")
    private val SOURCE_TYPE_PATTERN = Regex("^[a-z0-9_]{1,48}$")
    private val DATE_PATTERN = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    private val PLACEHOLDERS = setOf(
        "unknown", "n/a", "na", "none", "null", "tbd", "not available",
        "not known", "not sure", "?", "-", "—",
    )

    private fun isPlaceholder(text: String): Boolean = text.trim().lowercase(Locale.US) in PLACEHOLDERS

    private fun parseStrictObject(json: String): JSONObject {
        val text = json.trim()
        if (text.isEmpty()) throw IllegalArgumentException("Paste the JSON reply or open a .json file first.")
        if (text.length > MAX_JSON_CHARS) {
            throw IllegalArgumentException("The JSON is too large (limit ${MAX_JSON_CHARS / 1000} KB).")
        }
        val tokener = JSONTokener(text)
        val value = try {
            tokener.nextValue()
        } catch (e: Exception) {
            throw IllegalArgumentException(
                "The text is not valid JSON. Paste the JSON object only (no markdown fences or commentary).",
            )
        }
        if (value !is JSONObject) {
            throw IllegalArgumentException("The JSON must be a single object starting with { and ending with }.")
        }
        val trailing = try {
            tokener.nextClean()
        } catch (e: Exception) {
            '\u0001'
        }
        if (trailing != '\u0000') {
            throw IllegalArgumentException(
                "Unexpected content after the JSON object. Return only the JSON object, with no commentary or extra values.",
            )
        }
        return value
    }

    private fun rejectUnknown(obj: JSONObject, allowed: Set<String>, path: String, errors: MutableList<String>) {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key !in allowed) {
                errors += "Unsupported field \"${if (path.isEmpty()) key else "$path.$key"}\"."
            }
        }
    }

    private fun readVersion(obj: JSONObject, errors: MutableList<String>): Int? {
        if (!obj.has("version") || obj.isNull("version")) {
            errors += "version is required."
            return null
        }
        val raw = obj.opt("version")
        if (raw !is Number) {
            errors += "version must be an integer."
            return null
        }
        val d = raw.toDouble()
        if (!d.isFinite() || d != Math.rint(d) || d > Int.MAX_VALUE || d < Int.MIN_VALUE) {
            errors += "version must be a whole number."
            return null
        }
        return d.toInt()
    }

    private fun readObject(
        obj: JSONObject,
        key: String,
        path: String,
        errors: MutableList<String>,
        required: Boolean,
        allowed: Set<String>? = null,
    ): JSONObject? {
        if (!obj.has(key) || obj.isNull(key)) {
            if (required) errors += "$path is required."
            return null
        }
        val value = obj.opt(key)
        if (value !is JSONObject) {
            errors += "$path must be an object."
            return null
        }
        if (allowed != null) rejectUnknown(value, allowed, path, errors)
        return value
    }

    private fun readString(
        obj: JSONObject,
        key: String,
        path: String,
        errors: MutableList<String>,
        required: Boolean,
        maxLength: Int,
        rejectPlaceholder: Boolean = true,
    ): String? {
        if (!obj.has(key) || obj.isNull(key)) {
            if (required) errors += "$path is required."
            return null
        }
        val value = obj.opt(key)
        if (value !is String) {
            errors += "$path must be a string."
            return null
        }
        val text = value.trim()
        if (text.isEmpty()) {
            errors += "$path must not be blank."
            return null
        }
        if (text.length > maxLength) {
            errors += "$path must be at most $maxLength characters."
            return null
        }
        if (rejectPlaceholder && isPlaceholder(text)) {
            errors += "$path must use null for unknown, not \"$text\"."
            return null
        }
        return text
    }

    private fun readOptionalString(
        obj: JSONObject,
        key: String,
        path: String,
        errors: MutableList<String>,
        maxLength: Int,
        rejectPlaceholder: Boolean = true,
    ): String? = readString(
        obj, key, path, errors, required = false, maxLength = maxLength, rejectPlaceholder = rejectPlaceholder,
    )

    private fun readOptionalInt(
        obj: JSONObject,
        key: String,
        path: String,
        errors: MutableList<String>,
        min: Int,
        max: Int,
    ): Int? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val value = obj.opt(key)
        if (value !is Number) {
            errors += "$path must be an integer."
            return null
        }
        val d = value.toDouble()
        if (!d.isFinite() || d != Math.rint(d)) {
            errors += "$path must be an integer."
            return null
        }
        val number = d.toLong()
        if (number < min || number > max) {
            errors += "$path must be between $min and $max."
            return null
        }
        return number.toInt()
    }

    private fun readIntArray(
        obj: JSONObject,
        key: String,
        path: String,
        errors: MutableList<String>,
        min: Int,
        max: Int,
        maxItems: Int,
    ): List<Int> {
        if (!obj.has(key) || obj.isNull(key)) return emptyList()
        val value = obj.opt(key)
        if (value !is JSONArray) {
            errors += "$path must be an array of integers."
            return emptyList()
        }
        if (value.length() > maxItems) {
            errors += "$path must contain at most $maxItems values."
            return emptyList()
        }
        val result = mutableListOf<Int>()
        for (i in 0 until value.length()) {
            val item = value.opt(i)
            if (item !is Number) {
                errors += "$path[$i] must be an integer."
                continue
            }
            val d = item.toDouble()
            if (!d.isFinite() || d != Math.rint(d)) {
                errors += "$path[$i] must be an integer."
                continue
            }
            val number = d.toLong()
            if (number < min || number > max) {
                errors += "$path[$i] must be between $min and $max."
                continue
            }
            result += number.toInt()
        }
        return result
    }

    private fun readEnum(
        obj: JSONObject,
        key: String,
        path: String,
        allowed: Collection<String>,
        errors: MutableList<String>,
        required: Boolean,
    ): String? {
        val value = readString(
            obj, key, path, errors, required = required,
            maxLength = 64, rejectPlaceholder = false,
        ) ?: return null
        if (value !in allowed) {
            errors += "$path must be one of: ${allowed.joinToString(", ")} (got \"$value\")."
            return null
        }
        return value
    }

    private fun parseSpecMap(
        vehicle: JSONObject,
        key: String,
        estimates: Boolean,
        errors: MutableList<String>,
    ): Map<SpecField, String> {
        val path = "vehicle.$key"
        if (!vehicle.has(key) || vehicle.isNull(key)) return emptyMap()
        val value = vehicle.opt(key)
        if (value !is JSONObject) {
            errors += "$path must be an object."
            return emptyMap()
        }
        val allowed = SpecField.entries.map { it.jsonKey }.toSet()
        rejectUnknown(value, allowed, path, errors)
        val result = LinkedHashMap<SpecField, String>()
        val keys = value.keys()
        while (keys.hasNext()) {
            val jsonKey = keys.next()
            if (jsonKey !in allowed) continue
            if (value.isNull(jsonKey)) continue
            val field = SpecField.fromJsonKey(jsonKey) ?: continue
            val raw: Any = value.opt(jsonKey) ?: continue
            try {
                result[field] = field.validateJsonValue(raw)
            } catch (e: IllegalArgumentException) {
                errors += "$path.$jsonKey ${e.message}."
            }
        }
        return result
    }

    private fun parseVerification(vehicle: JSONObject, errors: MutableList<String>): ConfigVerification? {
        val obj = readObject(
            vehicle, "verification", "vehicle.verification", errors, required = true, allowed = VERIFICATION_KEYS,
        ) ?: return null
        val status = readEnum(obj, "status", path = "vehicle.verification.status", allowed = VERIFICATION_STATUSES, errors = errors, required = true)
        val confidence = readEnum(obj, "confidence", "vehicle.verification.confidence", CONFIDENCES, errors, required = true)
        val lastVerified = readOptionalString(
            obj, "lastVerified", "vehicle.verification.lastVerified", errors, maxLength = 10,
        )?.also {
            if (!isIsoDate(it)) {
                errors += "vehicle.verification.lastVerified must use yyyy-MM-dd."
            }
        }
        val notes = readOptionalString(
            obj, "notes", "vehicle.verification.notes", errors, maxLength = 1000, rejectPlaceholder = false,
        )
        if (status == null || confidence == null) return null
        return ConfigVerification(
            status = status,
            confidence = confidence,
            lastVerified = lastVerified,
            notes = notes,
        )
    }

    private fun parseSources(vehicle: JSONObject, errors: MutableList<String>): List<ConfigSource> {
        if (!vehicle.has("sources") || vehicle.isNull("sources")) return emptyList()
        val value = vehicle.opt("sources")
        if (value !is JSONArray) {
            errors += "vehicle.sources must be an array."
            return emptyList()
        }
        if (value.length() > MAX_SOURCES) {
            errors += "vehicle.sources must contain at most $MAX_SOURCES items."
        }
        val result = mutableListOf<ConfigSource>()
        for (i in 0 until minOf(value.length(), MAX_SOURCES)) {
            val path = "vehicle.sources[$i]"
            val item = value.opt(i)
            if (item !is JSONObject) {
                errors += "$path must be an object."
                continue
            }
            rejectUnknown(item, SOURCE_KEYS, path, errors)
            val publisher = readString(item, "publisher", "$path.publisher", errors, required = true, maxLength = 160)
            val title = readString(item, "title", "$path.title", errors, required = true, maxLength = 240)
            val url = readString(item, "url", "$path.url", errors, required = true, maxLength = 500)
                ?.also {
                    validateHttpUrl(it)?.let { reason -> errors += "$path.url $reason." }
                }
            val sourceType = readString(item, "sourceType", "$path.sourceType", errors, required = true, maxLength = 48)
                ?.also {
                    if (!SOURCE_TYPE_PATTERN.matches(it)) {
                        errors += "$path.sourceType must contain only lower-case letters, numbers and underscores."
                    }
                }
            val covers = mutableListOf<String>()
            if (item.has("coversFields") && !item.isNull("coversFields")) {
                val arr = item.opt("coversFields")
                if (arr !is JSONArray) {
                    errors += "$path.coversFields must be an array of strings."
                } else {
                    if (arr.length() > MAX_COVERS_FIELDS) {
                        errors += "$path.coversFields must contain at most $MAX_COVERS_FIELDS items."
                    }
                    for (j in 0 until minOf(arr.length(), MAX_COVERS_FIELDS)) {
                        val field = arr.opt(j)
                        if (field !is String || field.isBlank()) {
                            errors += "$path.coversFields[$j] must be a non-blank string."
                        } else if (field.length > 80) {
                            errors += "$path.coversFields[$j] must be at most 80 characters."
                        } else {
                            covers += field.trim()
                        }
                    }
                }
            }
            if (publisher != null && title != null && url != null && sourceType != null &&
                validateHttpUrl(url) == null
            ) {
                result += ConfigSource(publisher, title, url, sourceType, covers)
            }
        }
        return result
    }

    private fun validateSpecPairs(specs: Map<SpecField, String>, errors: MutableList<String>, path: String) {
        val capacity = specs[SpecField.BATTERY_CAPACITY_KWH]?.toDoubleOrNull()
        val usable = specs[SpecField.BATTERY_USABLE_KWH]?.toDoubleOrNull()
        if (capacity != null && usable != null && usable > capacity + 1e-9) {
            errors += "$path.batteryUsableKwh must not exceed $path.batteryCapacityKwh."
        }
        val hasValue = specs.containsKey(SpecField.SERVICE_INTERVAL_VALUE)
        val hasUnit = specs.containsKey(SpecField.SERVICE_INTERVAL_UNIT)
        if (hasValue != hasUnit) {
            errors += "$path.serviceIntervalValue and $path.serviceIntervalUnit must be provided together."
        }
    }

    private fun validateVerificationAndSources(
        verification: ConfigVerification?,
        sources: List<ConfigSource>,
        specs: Map<SpecField, String>,
        errors: MutableList<String>,
    ) {
        val status = verification?.status ?: return
        val verifiedStatuses = setOf(
            "officially_verified", "cross_verified", "secondary_source", "partially_verified",
        )
        if (status in verifiedStatuses && sources.isEmpty()) {
            errors += "vehicle.verification.status \"$status\" requires at least one source in vehicle.sources."
        }
        if (status == "officially_verified" &&
            sources.none { it.sourceType.startsWith("official_") || it.sourceType == "government_certification" }
        ) {
            errors += "vehicle.verification.status \"officially_verified\" requires an official manufacturer or government source."
        }
        if ((status == "estimated" || status == "unverified") && specs.isNotEmpty()) {
            errors += "vehicle.specs must be empty when verification.status is \"$status\"; put unverified values in vehicle.estimates."
        }
    }

    private fun validateHttpUrl(text: String): String? {
        val uri = runCatching { URI(text) }.getOrNull()
            ?: return "must be a valid http/https URL"
        val scheme = uri.scheme?.lowercase(Locale.US)
        if (scheme != "http" && scheme != "https") return "must use http or https"
        if (uri.host.isNullOrBlank()) return "must include a host"
        return null
    }

    private fun isIsoDate(text: String): Boolean {
        if (!DATE_PATTERN.matches(text)) return false
        return try {
            LocalDate.parse(text)
            true
        } catch (_: DateTimeParseException) {
            false
        }
    }

    private fun parseOptionalNonNegative(
        raw: String,
        label: String,
        errors: MutableList<String>,
        allowZero: Boolean,
        max: Double,
    ): Double? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val value = text.toDoubleOrNull()
        if (value == null || !value.isFinite()) {
            errors += "$label must be a number."
            return null
        }
        if (!allowZero && value <= 0.0) {
            errors += "$label must be greater than 0."
            return null
        }
        if (allowZero && value < 0.0) {
            errors += "$label must not be negative."
            return null
        }
        if (value > max) {
            errors += "$label is too large."
            return null
        }
        return value
    }

    private fun formatNumber(value: Double): String {
        if (!value.isFinite()) return value.toString()
        if (value == Math.rint(value) && abs(value) < 1e15) return value.toLong().toString()
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }

    private fun slug(value: String): String =
        value.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_')

    private fun nullable(value: Any?): Any = value ?: JSONObject.NULL

    private fun nullable(value: String?): Any = value?.takeIf { it.isNotBlank() } ?: JSONObject.NULL
}
