package com.fleetpulse.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Domain / Room models for FleetPulse.
 *
 * Field names and semantics deliberately mirror the original FleetPulse v4
 * JavaScript state (`vehicles`, `usageEntries`, `maintenanceEntries`,
 * `priceHistory`, `calibration`, `settings`) so that a JSON backup produced by
 * the web application can be restored without loss.
 */

const val SOURCE_ELECTRICITY = "Electricity"
const val SOURCE_PETROL = "Petrol"
const val SOURCE_DIESEL = "Diesel"
const val SOURCE_CNG = "CNG"
const val SOURCE_LPG = "LPG"
const val SOURCE_HYBRID = "Hybrid"

const val FILL_FULL_CHARGE = "Full charge"
const val FILL_PARTIAL_CHARGE = "Partial charge"
const val FILL_FULL_TANK = "Full tank"
const val FILL_PARTIAL_REFILL = "Partial refill"
const val FILL_RIDE_ONLY = "Ride only"

const val BASIS_MEASURED = "Measured"
const val BASIS_ESTIMATED = "Estimated"

const val STATUS_OK = "OK"
const val STATUS_CHECK = "CHECK"
const val STATUS_ERROR = "ERROR"

/** Legacy batteries and pre-v15 rows belong to the original battery generation. */
const val DEFAULT_BATTERY_GENERATION = 1

// Ownership / subscription models (schema v14, Milestone 6).
const val OWNERSHIP_CONVENTIONAL = "conventional"
const val OWNERSHIP_BAAS = "baas"

const val SUBSCRIPTION_MONTHLY = "monthly"
const val SUBSCRIPTION_QUARTERLY = "quarterly"
const val SUBSCRIPTION_HALF_YEARLY = "half_yearly"
const val SUBSCRIPTION_YEARLY = "yearly"

val SUBSCRIPTION_FREQUENCIES = listOf(
    SUBSCRIPTION_MONTHLY,
    SUBSCRIPTION_QUARTERLY,
    SUBSCRIPTION_HALF_YEARLY,
    SUBSCRIPTION_YEARLY,
)

const val BATTERY_RESPONSIBILITY_OWNER = "owner"
const val BATTERY_RESPONSIBILITY_PROVIDER = "provider"
const val BATTERY_RESPONSIBILITY_SHARED = "shared"

val BATTERY_RESPONSIBILITIES = listOf(
    BATTERY_RESPONSIBILITY_OWNER,
    BATTERY_RESPONSIBILITY_PROVIDER,
    BATTERY_RESPONSIBILITY_SHARED,
)

fun paymentsPerYear(frequency: String?): Double? = when (frequency) {
    SUBSCRIPTION_MONTHLY -> 12.0
    SUBSCRIPTION_QUARTERLY -> 4.0
    SUBSCRIPTION_HALF_YEARLY -> 2.0
    SUBSCRIPTION_YEARLY -> 1.0
    else -> null
}

@Entity(tableName = "vehicles")
data class Vehicle(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val energySource: String,
    /** Universal vehicle taxonomy. Kept in the app database; future categories are additive. */
    val category: String = "two_wheeler",
    val subcategory: String = "",
    val trackingBasis: String = "distance_km",
    /** Reference-database identity for this vehicle, when populated. */
    val referenceRecordId: String? = null,
    val referenceDatabaseVersion: String? = null,
    val referenceRawJson: String? = null,
    /** User-authored specification overrides keyed by reference field path. */
    val referenceOverridesJson: String? = null,
    val regNo: String = "",
    val purchaseDate: String = "",
    val initialOdometer: Double = 0.0,
    val initialOperatingHours: Double? = null,
    val batteryCapacity: Double? = null,
    val batteryRate: Double? = null,
    val batteryLifeYears: Double? = null,
    val chargeCycles: Int? = null,
    val ratedKmPerCharge: Double? = null,
    val dailyKmPlan: Double? = null,
    // Break-even planning inputs (v5). All optional: the estimate is only
    // shown when every input and tariff is present.
    val acquisitionPriceInr: Double? = null,
    val comparablePetrolKmL: Double? = null,
    val bepHorizonMonths: Double? = null,
    // Ownership model / BaaS subscription agreement (schema v14, Milestone 6).
    // Conventional acquisitionPriceInr is the total vehicle+battery price; for
    // BaaS it is the vehicle-only price and the rented battery purchase price
    // is never added to initial investment.
    @ColumnInfo(defaultValue = "'conventional'")
    val ownershipModel: String = OWNERSHIP_CONVENTIONAL,
    val batteryPurchasePriceInr: Double? = null,
    val batteryDepositInr: Double? = null,
    val subscriptionPaymentInr: Double? = null,
    val subscriptionFrequency: String? = null,
    val subscriptionDurationMonths: Double? = null,
    val batteryReplacementResponsibility: String? = null,
    val batteryReplacementOwnerSharePct: Double? = null,
    // Editable petrol-comparison / ownership assumptions (schema v14).
    val petrolReferencePriceInr: Double? = null,
    val ownershipPeriodYears: Double? = null,
    val evElectricityPriceInr: Double? = null,
    val petrolPriceInr: Double? = null,
    val evAnnualMaintenanceInr: Double? = null,
    val petrolAnnualMaintenanceInr: Double? = null,
    val evOtherAnnualCostInr: Double? = null,
    val tankCapacity: Double? = null,
    val tankCapacityLiters: Double? = null,
    val cargoCapacityLiters: Double? = null,
    val seatingCapacity: Int? = null,
    val wheelCount: Int? = null,
    val axleConfiguration: String? = null,
    val powerKw: Double? = null,
    val engineDisplacementCc: Double? = null,
    val torqueNm: Double? = null,
    val engineOilGrade: String? = null,
    val color: String = "#2563EB",
    val notes: String = "",
    val archived: Boolean = false,
    /**
     * Ageing-aware full-charge observation metadata (schema v12).
     *
     * Confirmed full-charge voltage is recorded as an observation only; it is
     * never treated as a verified calibration change until the user explicitly
     * confirms an adaptive update. [calibrationRevision] and
     * [calibrationUpdatedAt] let status/recommendation logic ignore historical
     * observations that predate the current calibration.
     */
    val lastObservedFullChargeVoltage: Double? = null,
    val lastObservedFullChargeAt: Long? = null,
    @ColumnInfo(defaultValue = "0")
    val calibrationRevision: Int = 0,
    val calibrationUpdatedAt: Long? = null,
    /**
     * 100% voltage of the original/manual calibration reference. Manual
     * calibration replacements refresh it; an accepted adaptive update
     * preserves it so the status UI can distinguish the reference from the
     * currently configured 100% point.
     */
    val originalFullChargeVoltage: Double? = null,
    /**
     * Active battery generation (schema v15, Milestone 8). Starts at 1 for the
     * original battery; every recorded replacement starts the next generation.
     * Usage entries and calibration curves carry the generation they belong to.
     */
    @ColumnInfo(defaultValue = "1")
    val currentBatteryGeneration: Int = DEFAULT_BATTERY_GENERATION,
    val isSample: Boolean = false,
) {
    val isElectric: Boolean get() = energySource == SOURCE_ELECTRICITY
    val isOperatingHoursBasis: Boolean get() = trackingBasis == TRACKING_BASIS_OPERATING_HOURS
    val isDistanceBasis: Boolean get() = trackingBasis == TRACKING_BASIS_DISTANCE_KM || trackingBasis == TRACKING_BASIS_BOTH
}

const val TRACKING_BASIS_DISTANCE_KM = "distance_km"
const val TRACKING_BASIS_OPERATING_HOURS = "operating_hours"
const val TRACKING_BASIS_BOTH = "both"

@Entity(
    tableName = "usage_entries",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vehicleId"), Index("date")],
)
data class UsageEntry(
    @PrimaryKey val id: String,
    /** Local calendar date, ISO `yyyy-MM-dd` (never UTC-converted). */
    val date: String,
    val vehicleId: String,
    val odometer: Double?,
    val fillType: String,
    val energyAdded: Double? = null,
    val voltsBefore: Double? = null,
    val voltsAfter: Double? = null,
    /** Dashboard state-of-charge before charging, 0–100. Nullable/optional. */
    val socBefore: Double? = null,
    /** Dashboard state-of-charge after charging, 0–100. Nullable/optional. */
    val socAfter: Double? = null,
    val unitPrice: Double? = null,
    val remarks: String = "",
    val isSample: Boolean = false,
    val createdAt: Long = 0L,
    /**
     * User-controlled participation in full-to-full mileage estimation.
     *
     * The entry (and its cost) is still stored and included in expenses. An
     * excluded entry contributes no energy/fuel to an interval denominator and
     * cannot start or end a full-to-full interval.
     */
    @ColumnInfo(defaultValue = "1")
    val includeInMileage: Boolean = true,
    /**
     * Distance used for distance-tracking vehicles. Kept separate from [odometer]
     * so agricultural machinery can report operation in hours while road vehicles
     * use km distances.
     */
    val distanceKm: Double? = null,
    /** Operating hours reported for hour-tracking vehicles (tractors, machinery). */
    val hoursUsed: Double? = null,
    /**
     * Battery generation this reading belongs to (schema v15). Legacy rows
     * default to generation 1, so historical calculations remain unchanged.
     */
    @ColumnInfo(defaultValue = "1")
    val batteryGeneration: Int = DEFAULT_BATTERY_GENERATION,
)

@Entity(
    tableName = "maintenance_entries",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vehicleId"), Index("date")],
)
data class MaintenanceEntry(
    @PrimaryKey val id: String,
    val date: String,
    val vehicleId: String,
    val odometer: Double,
    val category: String,
    val description: String,
    val amount: Double,
    val nextDueDate: String? = null,
    val nextDueKm: Double? = null,
    val remarks: String = "",
    val isSample: Boolean = false,
    val createdAt: Long = 0L,
    /**
     * Free-text parts / checklist recorded with the service (v8). Pre-filled
     * from the reference record only when that record publishes oil or filter
     * specifications; never invented and fully editable.
     */
    val parts: String? = null,
)

/**
 * User-configured service schedule for one vehicle (v8).
 *
 * Rows are only written when the user edits or overrides the reference
 * interval. With no row the reference record drives the schedule, so an
 * untouched app never stores duplicated reference data.
 */
@Entity(
    tableName = "maintenance_schedules",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vehicleId")],
)
data class MaintenanceSchedule(
    @PrimaryKey val vehicleId: String,
    /** Maintenance category the schedule applies to (Oil Change by default). */
    val category: String,
    val everyKm: Double? = null,
    val everyDays: Int? = null,
    val everyMonths: Int? = null,
    /** Optional start point for used vehicles with no service history in the app. */
    val baselineDate: String? = null,
    val baselineOdometer: Double? = null,
    val source: String = "user",
    val updatedAt: Long = 0L,
)

@Entity(tableName = "price_history", indices = [Index("energySource"), Index("effectiveFrom")])
data class PriceEntry(
    @PrimaryKey val id: String,
    val energySource: String,
    val effectiveFrom: String,
    val price: Double,
    val note: String = "",
    val isSample: Boolean = false,
)

@Entity(
    tableName = "calibration_points",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vehicleId")],
)
data class CalibrationPoint(
    @PrimaryKey val id: String,
    val vehicleId: String,
    val voltage: Double,
    val percent: Double,
    val note: String = "",
    val isSample: Boolean = false,
    /**
     * Epoch millis when this point was saved. Null on rows that predate the
     * v6→v7 migration: the app shows "Not recorded" rather than inventing a
     * calibration time.
     */
    val recordedAt: Long? = null,
    /**
     * Battery generation this curve point belongs to (schema v15). Legacy
     * points default to generation 1. Only the active generation curve is
     * used for voltage interpolation and adaptive suggestions.
     */
    @ColumnInfo(defaultValue = "1")
    val batteryGeneration: Int = DEFAULT_BATTERY_GENERATION,
)

/**
 * A recorded battery replacement (schema v15, Milestone 8).
 *
 * Each replacement starts a new battery generation ([generation] = previous
 * active generation + 1), resets the active calibration baseline and keeps
 * earlier usage/calibration rows attached to their original generation.
 */
@Entity(
    tableName = "battery_replacements",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vehicleId"), Index("replacedOn")],
)
data class BatteryReplacement(
    @PrimaryKey val id: String,
    val vehicleId: String,
    /** Local calendar date of the replacement, ISO `yyyy-MM-dd`. */
    val replacedOn: String,
    val odometer: Double? = null,
    /** Newly started battery generation (2 for the first replacement). */
    val generation: Int,
    val previousCapacityKwh: Double? = null,
    val newCapacityKwh: Double? = null,
    /** Out-of-pocket replacement cost, when the user records one. */
    val costInr: Double? = null,
    /** Optional 100% resting/full-charge voltage baseline for the new battery. */
    val baselineFullChargeVoltage: Double? = null,
    val notes: String = "",
    val isSample: Boolean = false,
    val createdAt: Long = 0L,
)

/**
 * An odometer reading taken when a liquid-fuel vehicle reached reserve.
 *
 * Reserve-to-reserve tracking is deliberately a separate record rather than a
 * synthetic usage fill: it must never enter a full-to-full interval, so it can
 * never double-count fuel or be mistaken for verified efficiency. The fuel
 * used between two consecutive events is the eligible refill quantity logged
 * in that window.
 */
@Entity(
    tableName = "reserve_events",
    foreignKeys = [
        ForeignKey(
            entity = Vehicle::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vehicleId"), Index("date")],
)
data class ReserveEvent(
    @PrimaryKey val id: String,
    val vehicleId: String,
    /** Local calendar date, ISO `yyyy-MM-dd`, like usage entries. */
    val date: String,
    val odometer: Double,
    val remarks: String = "",
    val isSample: Boolean = false,
    val createdAt: Long = 0L,
)

/**
 * Single-row table (id = 1) holding the calculation / validation settings
 * that the web app kept inside `appState.settings`.
 */
@Entity(tableName = "app_settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    val chargerEfficiency: Double = 89.0,
    val maxPlausibleDistance: Double = 250.0,
    val excludeImplausible: Boolean = true,
    val warnDays: Int = 14,
    val warnKm: Int = 200,
    val chartStartMonth: String = "2026-10",
    val evPlausibleMin: Double = 10.0,
    val evPlausibleMax: Double = 80.0,
    val petrolPlausibleMin: Double = 20.0,
    val petrolPlausibleMax: Double = 90.0,
    /**
     * How far below the vehicle's rated efficiency (percent) triggers the
     * low-efficiency maintenance hint. 20% is deliberately conservative:
     * ratings are optimistic and normal usage varies by 10–15%.
     */
    @ColumnInfo(defaultValue = "20.0")
    val lowEfficiencyWarningPct: Double = 20.0,
    /** Newline separated custom + default maintenance categories. */
    val maintenanceCategories: String = DEFAULT_CATEGORY_TEXT,
    /**
     * Percentage of estimated remaining range held back as reserve before a
     * charge/refuel recommendation (v13). Defaults to 15%; valid 0–50%.
     */
    @ColumnInfo(defaultValue = "15.0")
    val reservePercent: Double = 15.0,
    /**
     * Optional rooftop-solar charging assumptions (schema v14, Milestone 6).
     * These affect estimates only; recorded charging history is never
     * rewritten when they change.
     */
    @ColumnInfo(defaultValue = "0")
    val solarChargingEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val solarPrimarilySolar: Boolean = false,
    val solarSharePercent: Double? = null,
    val solarGridTariffInr: Double? = null,
    val solarCostPerKwhInr: Double? = null,
)

val DEFAULT_CATEGORY_TEXT = listOf(
    "Oil Change",
    "Routine service",
    "Repair",
    "Tyres",
    "Brakes",
    "Battery / Charger",
    "Chain / Drive",
    "Electricals",
    "Accessories",
    "Other",
).joinToString("\n")

/**
 * Categories shown in every picker. "Oil Change" is guaranteed even for
 * settings saved before it existed, so existing users get the category without
 * losing their custom list. Custom entries keep their order and duplicates are
 * collapsed case-insensitively.
 */
fun SettingsEntity.categoryList(): List<String> {
    val parsed = maintenanceCategories
        .split("\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .toMutableList()
    if (parsed.none { it.equals("Oil Change", ignoreCase = true) }) {
        parsed.add(0, "Oil Change")
    }
    return parsed
}

/**
 * Small key/value table used for app-managed flags that must survive a
 * backup/restore (currently the schema/backup format marker).
 */
@Entity(tableName = "app_meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)
