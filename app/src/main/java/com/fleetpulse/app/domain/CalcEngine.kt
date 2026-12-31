package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.BASIS_ESTIMATED
import com.fleetpulse.app.data.db.BASIS_MEASURED
import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.FILL_PARTIAL_CHARGE
import com.fleetpulse.app.data.db.FILL_PARTIAL_REFILL
import com.fleetpulse.app.data.db.FILL_RIDE_ONLY
import com.fleetpulse.app.data.db.MaintenanceEntry
import com.fleetpulse.app.data.db.MaintenanceSchedule
import com.fleetpulse.app.data.db.OWNERSHIP_CONVENTIONAL
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.TRACKING_BASIS_BOTH
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.STATUS_CHECK
import com.fleetpulse.app.data.db.STATUS_ERROR
import com.fleetpulse.app.data.db.STATUS_OK
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.floor
import kotlin.math.max

/**
 * Pure-Kotlin port of the FleetPulse v4 JavaScript calculation engine
 * (`evaluateAllData`, `interpolateVoltage`, `getEffectivePrice`,
 * `getPeriodBounds`).
 *
 * No Android dependencies: this is exercised directly by JVM unit tests.
 */

data class PeriodFilter(
    val key: String,
    val label: String,
    val start: String,
    val end: String,
)

data class EngineState(
    val vehicles: List<Vehicle>,
    val usageEntries: List<UsageEntry>,
    val maintenanceEntries: List<MaintenanceEntry>,
    val priceHistory: List<PriceEntry>,
    val calibration: List<CalibrationPoint>,
    val settings: SettingsEntity,
    /** Reserve odometer readings for liquid-fuel vehicles (v7). */
    val reserveEvents: List<ReserveEvent> = emptyList(),
    /** User service schedules; a vehicle with no row uses its reference interval (v8). */
    val maintenanceSchedules: List<MaintenanceSchedule> = emptyList(),
    /** Battery replacement records defining generations (schema v15, Milestone 8). */
    val batteryReplacements: List<BatteryReplacement> = emptyList(),
)

data class EvalOptions(
    val referenceDate: LocalDate = LocalDate.now(),
    val periodKey: String = "all",
    val customDateFrom: String = "2026-01-01",
    val customDateTo: String = "2027-12-31",
)

data class EvaluatedUsage(
    val entry: UsageEntry,
    val vehicleName: String,
    val energySource: String,
    val pctBefore: Double?,
    val pctAfter: Double?,
    /** Physical odometer delta, kept for history and display. */
    val distance: Double,
    /**
     * Distance that participates in efficiency / cost-per-km ratios. Ride-only
     * records contribute 0; the odometer gap they represent is attributed to
     * the next non-ride-only reading so a full-to-full stretch is never
     * understated.
     */
    val mileageDistance: Double = 0.0,
    val trackingHours: Double = 0.0,
    val energyUsed: Double,
    val basis: String?,
    val applicablePrice: Double?,
    val totalCost: Double,
    val stretchEfficiency: Double?,
    val kmPerCharge: Double?,
    val isVerifiedStretch: Boolean,
    val isPlausibleStretch: Boolean,
    val isValidForAverage: Boolean,
    val stretchDistance: Double?,
    val stretchEnergy: Double?,
    val stretchCost: Double?,
    val stretchBasis: String?,
    val status: String,
    val checkMessage: String,
    val errors: List<String>,
    val checks: List<String>,
) {
    val isElectric: Boolean get() = energySource == SOURCE_ELECTRICITY
}

data class VehicleAllTimeStats(
    val vehicle: Vehicle,
    val currentOdometer: Double,
    val validStretchesCount: Int,
    val latestValidMileage: Double?,
    val latestValidEfficiency: Double?,
    val latestValidBasis: String?,
    val avgLast5Mileage: Double?,
    val last5Count: Int,
    val allTimeAvgKmPerCharge: Double?,
    val batteryPrice: Double,
    val kmPerChargeUsed: Double,
    val kmPerChargeSource: String,
    val maxRunningCapacityKm: Double,
    val distanceOverBatteryLifeKm: Double,
    val distanceConsideredKm: Double,
    val batteryWearCostPerKm: Double,
    /** Actual logged daily distance (mileage-eligible km ÷ first-to-last reading day span). */
    val actualDailyAvgKm: Double? = null,
    val actualDailyDistanceKm: Double = 0.0,
    val actualDailySpanDays: Long = 0,
)

data class PeriodStats(
    val vehicle: Vehicle,
    val entriesCount: Int,
    /** Physical distance in the period, including Ride-only records. */
    val distance: Double,
    /** Distance used for efficiency and per-km cost denominators. */
    val mileageDistance: Double = 0.0,
    val trackingHours: Double = 0.0,
    val energyAdded: Double,
    val measuredEnergy: Double,
    val estimatedEnergy: Double,
    val energySpend: Double,
    val avgPricePaid: Double?,
    val verifiedDistance: Double,
    val verifiedEnergy: Double,
    val verifiedEnergyCost: Double,
    val verifiedEfficiency: Double?,
    val avgConsumptionPer100Km: Double?,
    val shareMeasuredVerifiedKm: Double,
    val measuredOnlyEfficiency: Double?,
    val estimatedOnlyEfficiency: Double?,
    val bestEfficiency: Double?,
    val worstEfficiency: Double?,
    val latestStretchEff: Double?,
    val provisionalEfficiency: Double?,
    val efficiencyUsed: Double?,
    val efficiencyBasis: String,
    val simpleEnergyCostPerKm: Double?,
    val verifiedEnergyCostPerKm: Double?,
    val energyCostPerKmUsed: Double?,
    val energyCostBasis: String,
    val batteryWearCostPerKm: Double,
    val batteryWearInPeriod: Double,
    val runningCostPerKm: Double?,
    val totalRunningCost: Double,
    val maintenanceSpend: Double,
    val maintenanceCostPerKm: Double?,
    val allInCostPerKm: Double?,
    /** Reserve-to-reserve alternative estimate; never part of full-to-full totals. */
    val reserveEfficiency: Double? = null,
    val reserveDistance: Double = 0.0,
    val reserveFuel: Double = 0.0,
    val reserveIntervals: Int = 0,
    val reserveCostPerKm: Double? = null,
) {
    val isElectric: Boolean get() = vehicle.energySource == SOURCE_ELECTRICITY
}

data class EvaluatedMaintenance(
    val entry: MaintenanceEntry,
    val vehicleName: String,
    val currentOdo: Double,
    val daysLeft: Long?,
    val kmLeft: Double?,
    val status: String,
    val pending: Boolean,
) {
    val hasReminder: Boolean get() = entry.nextDueDate != null || entry.nextDueKm != null
}

data class CalibrationCheck(
    val point: CalibrationPoint,
    val check: String,
)

data class EvalResult(
    val evaluatedUsage: List<EvaluatedUsage>,
    val evaluatedMaintenance: List<EvaluatedMaintenance>,
    val vehicleAllTimeStats: Map<String, VehicleAllTimeStats>,
    val periodStatsByVehicle: Map<String, PeriodStats>,
    val nearestReminderByVehicle: Map<String, EvaluatedMaintenance?>,
    val periodBounds: PeriodFilter,
    val calibrationChecks: List<CalibrationCheck>,
    val batteryHealthByVehicle: Map<String, BatteryHealth.Estimate> = emptyMap(),
    val reserveByVehicle: Map<String, ReserveMileage.Summary> = emptyMap(),
    val efficiencyAlertsByVehicle: Map<String, EfficiencyAlert.Result> = emptyMap(),
    /** Shared range/reserve/recommended-odometer model per vehicle (Milestone 5). */
    val rangeByVehicle: Map<String, RangeRecommendation.Result> = emptyMap(),
    val nextEventByVehicle: Map<String, NextEventPrediction.Prediction> = emptyMap(),
    /** Derived service schedule per vehicle (v8); independent of manual reminders. */
    val servicePlanByVehicle: Map<String, ServiceSchedule.Plan> = emptyMap(),
) {
    val errorCount: Int get() = evaluatedUsage.count { it.status == STATUS_ERROR }
    val checkCount: Int get() = evaluatedUsage.count { it.status == STATUS_CHECK }
}

/** A computable break-even plan. All figures are planning estimates. */
data class BreakEvenPlan(
    val evCostPerKm: Double,
    val petrolCostPerKm: Double,
    val savingsPerKm: Double,
    /** EV purchase cost; battery wear is already in [evCostPerKm], so it is not added here. */
    val evVehicleCost: Double,
    val bepDistanceKm: Double,
    /** Days to recover [evVehicleCost] at the actual logged daily average. */
    val paybackDays: Double,
    val actualDailyAvgKm: Double,
    val dailyDistanceKm: Double,
    val dailySpanDays: Long,
    val electricityCostPerKm: Double,
    val evEfficiencyKmPerKwh: Double,
    val evEfficiencyBasis: String,
    val electricityPrice: Double,
    val petrolPrice: Double,
    val batteryWearPerKm: Double,
    val petrolKmL: Double,
    /** Milestone 6 ownership context; defaults preserve conventional plans. */
    val ownershipModel: String = OWNERSHIP_CONVENTIONAL,
    val upfrontCostInr: Double = evVehicleCost,
    val subscriptionCostPerKm: Double = 0.0,
    val batteryReplacementCostPerKm: Double = 0.0,
    val solarApplied: Boolean = false,
    val assumptions: List<String> = emptyList(),
)

sealed interface BreakEvenResult {
    data class Plan(val plan: BreakEvenPlan) : BreakEvenResult

    /** Names every input still needed; no figure is invented. */
    data class Insufficient(val missing: List<String>) : BreakEvenResult

    /** Petrol is not more expensive per km, so the EV cost is never recovered. */
    data class NotViable(val evCostPerKm: Double, val petrolCostPerKm: Double) : BreakEvenResult
}

object CalcEngine {

    // ---------------------------------------------------------------------
    // Periods, tariffs, calibration
    // ---------------------------------------------------------------------

    fun getPeriodBounds(periodKey: String, ref: LocalDate, customFrom: String, customTo: String): PeriodFilter {
        fun iso(d: LocalDate) = d.toString()
        return when (periodKey) {
            "all" -> PeriodFilter("all", "All recorded data", "1900-01-01", "9999-12-31")
            "current_month" -> {
                val ym = YearMonth.from(ref)
                PeriodFilter(
                    periodKey,
                    "Current month (${ym.year}-${"%02d".format(ym.monthValue)})",
                    iso(ym.atDay(1)),
                    iso(ym.atEndOfMonth()),
                )
            }
            "last_30" -> PeriodFilter(
                periodKey, "Last 30 days", iso(ref.minusDays(30)), iso(ref),
            )
            "last_90" -> PeriodFilter(
                periodKey, "Last 90 days", iso(ref.minusDays(90)), iso(ref),
            )
            "current_fy" -> {
                val y = if (ref.monthValue >= 4) ref.year else ref.year - 1
                PeriodFilter(
                    periodKey,
                    "FY $y–${(y + 1).toString().takeLast(2)}",
                    "$y-04-01",
                    "${y + 1}-03-31",
                )
            }
            "prev_fy" -> {
                val y = (if (ref.monthValue >= 4) ref.year else ref.year - 1) - 1
                PeriodFilter(
                    periodKey,
                    "FY $y–${(y + 1).toString().takeLast(2)}",
                    "$y-04-01",
                    "${y + 1}-03-31",
                )
            }
            "custom" -> PeriodFilter(
                periodKey,
                "$customFrom to $customTo",
                customFrom.ifBlank { "2026-01-01" },
                customTo.ifBlank { "2027-12-31" },
            )
            else -> PeriodFilter("all", "All recorded data", "1900-01-01", "9999-12-31")
        }
    }

    fun interpolateVoltage(
        vehicleId: String,
        voltage: Double,
        calibration: List<CalibrationPoint>,
        batteryGeneration: Int? = null,
    ): VoltageResult {
        val pts = calibration
            .filter {
                it.vehicleId == vehicleId &&
                    !it.voltage.isNaN() &&
                    (batteryGeneration == null ||
                        BatteryGenerations.normalize(it.batteryGeneration) ==
                        BatteryGenerations.normalize(batteryGeneration))
            }
            .sortedBy { it.voltage }
        if (pts.isEmpty()) return VoltageResult(null, outOfRange = true, missingCurve = true)
        if (voltage <= pts.first().voltage) {
            return VoltageResult(pts.first().percent, outOfRange = voltage < pts.first().voltage, missingCurve = false)
        }
        if (voltage >= pts.last().voltage) {
            return VoltageResult(pts.last().percent, outOfRange = voltage > pts.last().voltage, missingCurve = false)
        }
        for (i in 0 until pts.size - 1) {
            val p0 = pts[i]
            val p1 = pts[i + 1]
            if (voltage >= p0.voltage && voltage <= p1.voltage) {
                if (p1.voltage == p0.voltage) return VoltageResult(p0.percent, false, false)
                val pct = p0.percent + ((voltage - p0.voltage) / (p1.voltage - p0.voltage)) * (p1.percent - p0.percent)
                return VoltageResult(pct, false, false)
            }
        }
        return VoltageResult(null, outOfRange = true, missingCurve = false)
    }

    data class VoltageResult(val percent: Double?, val outOfRange: Boolean, val missingCurve: Boolean)

    fun getEffectivePrice(
        energySource: String,
        date: String,
        priceHistory: List<PriceEntry>,
    ): Double? {
        val applicable = priceHistory
            .filter { it.energySource == energySource && it.effectiveFrom <= date }
            .sortedBy { it.effectiveFrom }
        return applicable.lastOrNull()?.price
    }

    /**
     * The tariff in force for every source on [asOf]: the same "latest row on
     * or before the date" rule [getEffectivePrice] applies, resolved once per
     * energy source. Used by Settings to mark the current default and by the
     * entry form and vehicle save path to warn when a vehicle has no tariff.
     */
    fun currentTariffs(
        priceHistory: List<PriceEntry>,
        asOf: String,
    ): Map<String, PriceEntry> {
        val current = linkedMapOf<String, PriceEntry>()
        priceHistory
            .filter { it.effectiveFrom <= asOf }
            .sortedBy { it.effectiveFrom }
            .forEach { current[it.energySource] = it }
        return current
    }

    /**
     * Energy sources used by active vehicles that have no tariff effective on
     * or before [asOf], sorted for stable display. Archived vehicles are
     * ignored; duplicates are collapsed.
     */
    fun missingTariffSources(
        vehicles: List<Vehicle>,
        priceHistory: List<PriceEntry>,
        asOf: String,
    ): List<String> {
        val covered = currentTariffs(priceHistory, asOf).keys
        return vehicles
            .asSequence()
            .filter { !it.archived }
            .map { it.energySource }
            .filter { it !in covered }
            .distinct()
            .sorted()
            .toList()
    }

    // ---------------------------------------------------------------------
    // Break-even planning (actual-use payback)
    // ---------------------------------------------------------------------

    /**
     * Payback estimate for an EV against the comparable petrol vehicle the
     * user describes, using the actual logged daily average distance.
     *
     * EV running cost/km = effective electricity price / efficiency + battery
     * wear per km (the same wear model the running-cost calculations use).
     * Petrol cost/km = effective petrol price / comparable km/L. The EV
     * purchase cost is not increased by a separate battery cost because
     * battery wear is already counted in the running cost.
     *
     * payback days = EV vehicle cost / (saving per km × actual daily km)
     *
     * Deliberately separate from the dashboard's measured EV-vs-petrol
     * savings and from any historical record.
     */
    fun breakEvenPlan(
        vehicle: Vehicle,
        allTime: VehicleAllTimeStats?,
        electricityPrice: Double?,
        petrolPrice: Double?,
    ): BreakEvenResult {
        val vehicleCost = vehicle.acquisitionPriceInr ?: 0.0
        val dailyAverage = allTime?.actualDailyAvgKm?.takeIf { it > 0 }
        val missing = buildList {
            if (vehicleCost <= 0) add("the EV vehicle cost (purchase price)")
            if (vehicle.comparablePetrolKmL == null || vehicle.comparablePetrolKmL <= 0) {
                add("the comparable petrol vehicle's km/L")
            }
            if (vehicle.batteryCapacity == null || vehicle.batteryCapacity <= 0) {
                add("the battery capacity")
            }
            if (electricityPrice == null || electricityPrice <= 0) add("an effective electricity tariff")
            if (petrolPrice == null || petrolPrice <= 0) add("an effective petrol price")
            if (dailyAverage == null) {
                add("logged distance readings on at least two dates for the actual daily average")
            }
        }
        if (missing.isNotEmpty()) return BreakEvenResult.Insufficient(missing)

        // Efficiency: the engine's km-per-charge figure (verified average when
        // valid stretches exist, rated otherwise) over the pack capacity —
        // exactly the figure the battery-wear model uses.
        val kmPerChargeUsed = allTime?.kmPerChargeUsed?.takeIf { it > 0 }
        val kmPerCharge = kmPerChargeUsed ?: vehicle.ratedKmPerCharge?.takeIf { it > 0 }
        if (kmPerCharge == null) {
            return BreakEvenResult.Insufficient(
                missing + "an efficiency figure (valid charge history or rated km per charge)",
            )
        }
        val basis = kmPerChargeUsed
            ?.let { allTime?.kmPerChargeSource?.takeIf { s -> s.isNotBlank() } }
            ?: "Rated (no valid charge yet)"
        val efficiencyKmPerKwh = kmPerCharge / vehicle.batteryCapacity!!
        if (efficiencyKmPerKwh <= 0) {
            return BreakEvenResult.Insufficient(missing + "a positive efficiency figure")
        }

        val electricityCostPerKm = electricityPrice!! / efficiencyKmPerKwh
        val wear = allTime?.batteryWearCostPerKm ?: 0.0
        val evCostPerKm = electricityCostPerKm + wear
        val petrolCostPerKm = petrolPrice!! / vehicle.comparablePetrolKmL!!
        val savingsPerKm = petrolCostPerKm - evCostPerKm
        if (savingsPerKm <= 0) return BreakEvenResult.NotViable(evCostPerKm, petrolCostPerKm)

        val dailyAverageKm = dailyAverage!!
        val bepDistanceKm = vehicleCost / savingsPerKm
        val paybackDays = vehicleCost / (savingsPerKm * dailyAverageKm)
        return BreakEvenResult.Plan(
            BreakEvenPlan(
                evCostPerKm = evCostPerKm,
                petrolCostPerKm = petrolCostPerKm,
                savingsPerKm = savingsPerKm,
                evVehicleCost = vehicleCost,
                bepDistanceKm = bepDistanceKm,
                paybackDays = paybackDays,
                actualDailyAvgKm = dailyAverageKm,
                dailyDistanceKm = allTime?.actualDailyDistanceKm ?: 0.0,
                dailySpanDays = allTime?.actualDailySpanDays ?: 0L,
                electricityCostPerKm = electricityCostPerKm,
                evEfficiencyKmPerKwh = efficiencyKmPerKwh,
                evEfficiencyBasis = basis,
                electricityPrice = electricityPrice,
                petrolPrice = petrolPrice,
                batteryWearPerKm = wear,
                petrolKmL = vehicle.comparablePetrolKmL!!,
            ),
        )
    }

    /** Convenience overload resolving effective tariffs as of [referenceDate]. */
    fun breakEvenPlan(
        vehicle: Vehicle,
        allTime: VehicleAllTimeStats?,
        priceHistory: List<PriceEntry>,
        referenceDate: LocalDate,
    ): BreakEvenResult = breakEvenPlan(
        vehicle = vehicle,
        allTime = allTime,
        electricityPrice = getEffectivePrice(SOURCE_ELECTRICITY, referenceDate.toString(), priceHistory),
        petrolPrice = getEffectivePrice(SOURCE_PETROL, referenceDate.toString(), priceHistory),
    )

    // ---------------------------------------------------------------------
    // Main evaluation — line-for-line port of evaluateAllData()
    // ---------------------------------------------------------------------

    fun evaluate(state: EngineState, options: EvalOptions = EvalOptions()): EvalResult {
        val vehicles = state.vehicles
        val settings = state.settings
        val vehicleMap = vehicles.associateBy { it.id }

        val byVehicle = LinkedHashMap<String, MutableList<Pair<UsageEntry, Int>>>()
        vehicles.forEach { byVehicle[it.id] = mutableListOf() }
        state.usageEntries.forEachIndexed { idx, entry ->
            byVehicle.getOrPut(entry.vehicleId) { mutableListOf() }.add(entry to idx)
        }

        val evaluatedUsageMap = HashMap<String, EvaluatedUsage>()
        val currentOdoByVehicle = HashMap<String, Double>()
        vehicles.forEach { currentOdoByVehicle[it.id] = it.initialOdometer }

        for ((vehicleId, list) in byVehicle.entries) {
            val vehicle = vehicleMap[vehicleId]
            val usesHours = vehicle != null && vehicle.isOperatingHoursBasis
            val usesBoth = vehicle != null && vehicle.trackingBasis == TRACKING_BASIS_BOTH
            val usesDistance = vehicle != null && vehicle.isDistanceBasis
            list.sortWith(compareBy({ it.first.date }, { it.second }))

            var prevOdo = vehicle?.initialOdometer ?: 0.0
            var prevMileageOdo = vehicle?.initialOdometer ?: 0.0
            var mileageReadingCount = 0
            var partialsSinceFull = 0
            var hasPrevFull = false
            var accDistSinceFull = 0.0
            var accEnergySinceFull = 0.0
            var accCostSinceFull = 0.0
            var stretchHasEstimated = false
            var stretchValidPossible = true
            var currentGeneration = BatteryGenerations.normalize(list.firstOrNull()?.first?.batteryGeneration)

            for (i in list.indices) {
                val e = list[i].first
                val entryGeneration = BatteryGenerations.normalize(e.batteryGeneration)
                // A full-to-full interval must never bridge two batteries.
                if (entryGeneration != currentGeneration) {
                    currentGeneration = entryGeneration
                    hasPrevFull = false
                    partialsSinceFull = 0
                    accDistSinceFull = 0.0
                    accEnergySinceFull = 0.0
                    accCostSinceFull = 0.0
                    stretchHasEstimated = false
                    stretchValidPossible = true
                }
                val entryCapacity = vehicle?.let {
                    BatteryGenerations.capacityForGeneration(it, entryGeneration, state.batteryReplacements)
                }
                val isRideOnly = e.fillType == FILL_RIDE_ONLY
                val errors = mutableListOf<String>()
                val checks = mutableListOf<String>()
                var distance = 0.0
                var mileageDistance = 0.0
                var trackingHours = 0.0
                val odoNum = e.odometer
                val explicitDistance = e.distanceKm
                val hoursUsed = e.hoursUsed
                val plausibleRange = vehicle?.let {
                    VehicleSpecs.plausibleRange(it, settings, partialsSinceFull)
                }
                val plausibleKm = plausibleRange?.km ?: settings.maxPlausibleDistance

                fun rangeMessage(gap: Double): String {
                    val limit = plausibleRange?.let { r ->
                        "${fmt(r.km)} km (${r.basis})"
                    } ?: "${fmt(plausibleKm)} km (configured fallback)"
                    return "Distance gap (${fmt1(gap)} km) exceeds the plausible range for this vehicle: $limit."
                }

                if (e.date.isBlank() || vehicle == null) {
                    errors.add("Missing mandatory fields (Date or Vehicle)")
                } else if (usesHours) {
                    if (hoursUsed == null || hoursUsed < 0) {
                        errors.add("Missing operating hours for this vehicle.")
                    }
                } else if (usesBoth) {
                    if (hoursUsed == null || hoursUsed < 0) {
                        errors.add("Missing operating hours for this vehicle.")
                    } else if (explicitDistance == null && odoNum == null) {
                        errors.add("Both-basis vehicles need operating hours and at least one distance reading.")
                    }
                } else if (explicitDistance != null && usesDistance) {
                    distance = explicitDistance
                    if (distance < 0) errors.add("Distance is negative.")
                    if (i == 0 && distance > plausibleKm) {
                        checks.add(
                            "First explicit distance entry (${fmt1(distance)} km) exceeds the plausible range " +
                                "for this vehicle: ${plausibleRange?.let { "${fmt(it.km)} km (${it.basis})" } ?: "${fmt(plausibleKm)} km"}.",
                        )
                    }
                    if (!isRideOnly) mileageDistance = distance
                } else if (odoNum != null && !odoNum.isNaN() && usesDistance) {
                    if (i == 0) {
                        val diff = odoNum - vehicle.initialOdometer
                        if (diff < 0) {
                            errors.add("Odometer (${fmt1(odoNum)}) is below Initial Odometer (${fmt(vehicle.initialOdometer)})")
                        } else if (diff > plausibleKm) {
                            checks.add(
                                "First entry is ${fmt1(diff)} km above the Initial Odometer, beyond the " +
                                    "plausible range (${fmt(plausibleKm)} km); it is used as the 0 km baseline. " +
                                    "Correct the initial odometer or the reading if that is wrong.",
                            )
                            distance = 0.0
                        } else {
                            distance = diff
                        }
                    } else {
                        val diff = odoNum - prevOdo
                        if (diff < 0) {
                            errors.add("Odometer (${fmt1(odoNum)}) is lower than previous reading (${fmt1(prevOdo)})")
                        } else {
                            distance = diff
                            if (diff == 0.0) checks.add("Duplicate odometer reading (0 km since previous entry)")
                            if (!isRideOnly && diff > plausibleKm) checks.add(rangeMessage(diff))
                        }
                    }
                    if (!isRideOnly && errors.isEmpty()) {
                        mileageDistance = if (mileageReadingCount == 0) {
                            val diff = odoNum - vehicle.initialOdometer
                            if (diff < 0 || diff > plausibleKm) 0.0 else diff
                        } else {
                            (odoNum - prevMileageOdo).coerceAtLeast(0.0)
                        }
                        prevMileageOdo = odoNum
                        mileageReadingCount++
                    }
                } else if (!usesDistance && (odoNum == null || odoNum.isNaN())) {
                    errors.add("Missing mandatory fields (Odometer)")
                }

                if (hoursUsed != null && hoursUsed >= 0) trackingHours = hoursUsed
                if (usesHours && hoursUsed != null && hoursUsed < 0) errors.add("Operating hours cannot be negative.")

                if (errors.isEmpty() && odoNum != null && !odoNum.isNaN() && usesDistance) {
                    prevOdo = odoNum
                    if (odoNum > (currentOdoByVehicle[vehicleId] ?: 0.0)) {
                        currentOdoByVehicle[vehicleId] = odoNum
                    }
                }

                // A partial refill does not reset the full-to-full interval, so
                // the next reading may legitimately be several tank ranges away.
                when (e.fillType) {
                    FILL_FULL_CHARGE, FILL_FULL_TANK -> partialsSinceFull = 0
                    FILL_PARTIAL_CHARGE, FILL_PARTIAL_REFILL -> partialsSinceFull++
                }

                // Energy calculation
                var pctBefore: Double? = null
                var pctAfter: Double? = null
                var energyUsed = 0.0
                var basis: String? = null

                if (vehicle != null && vehicle.energySource == SOURCE_ELECTRICITY) {
                    val isFullCharge = e.fillType == FILL_FULL_CHARGE
                    val socSupported = BatterySoc.supportsDashboardSoc(vehicle)
                    val soc = BatterySoc.validate(e.socBefore, e.socAfter, isFullCharge)
                    errors.addAll(soc.errors)
                    val socBefore = if (socSupported) e.socBefore else null
                    val socAfter = if (socSupported) e.socAfter else null
                    if (!socSupported && (e.socBefore != null || e.socAfter != null)) {
                        checks.add(
                            "Battery % is not advertised by this vehicle's reference data; " +
                                "metered kWh or voltage is used instead.",
                        )
                    }

                    var voltsPctBefore: Double? = null
                    var voltsPctAfter: Double? = null
                    var voltsMissingCurve = false
                    if (e.voltsBefore != null) {
                        val vb = interpolateVoltage(
                            vehicleId, e.voltsBefore!!, state.calibration, entryGeneration,
                        )
                        if (vb.missingCurve) {
                            voltsMissingCurve = true
                        } else {
                            voltsPctBefore = vb.percent
                            if (vb.outOfRange) {
                                checks.add("Volts Before (${fmt(e.voltsBefore)} V) is outside calibration range")
                            }
                        }
                    }
                    if (e.voltsAfter != null) {
                        val va = interpolateVoltage(
                            vehicleId, e.voltsAfter!!, state.calibration, entryGeneration,
                        )
                        if (va.missingCurve) {
                            voltsMissingCurve = true
                        } else {
                            voltsPctAfter = va.percent
                            if (va.outOfRange) {
                                checks.add("Volts After (${fmt(e.voltsAfter)} V) is outside calibration range")
                            }
                        }
                    }

                    if (e.fillType == FILL_RIDE_ONLY) {
                        energyUsed = 0.0
                        basis = null
                        pctBefore = null
                        pctAfter = null
                    } else {
                        // Dashboard percentages win over the voltage estimate for
                        // that side; the other side still falls back to voltage.
                        pctBefore = socBefore ?: voltsPctBefore
                        pctAfter = when {
                            isFullCharge -> 100.0
                            socAfter != null -> socAfter
                            else -> voltsPctAfter
                        }
                        BatterySoc.compatibilityNote(voltsPctBefore, socBefore, "before charge")
                            ?.let { checks.add(it) }
                        BatterySoc.compatibilityNote(voltsPctAfter, socAfter, "after charge")
                            ?.let { checks.add(it) }

                        if (e.energyAdded != null && e.energyAdded > 0) {
                            energyUsed = e.energyAdded!!
                            basis = BASIS_MEASURED
                            val eff = (settings.chargerEfficiency.takeIf { it > 0 } ?: 89.0) / 100.0
                            val maxWall = ((entryCapacity ?: 3.0) / eff) * 1.15
                            if (energyUsed > maxWall) {
                                checks.add("Energy added (${fmt2(energyUsed)} kWh) exceeds battery wall capacity")
                            }
                        } else if (pctBefore == null) {
                            when {
                                e.voltsBefore != null && voltsMissingCurve ->
                                    errors.add("Missing voltage calibration curve for this vehicle")
                                e.socBefore != null && !socSupported ->
                                    errors.add(
                                        "Battery % is not supported by this vehicle's reference data; " +
                                            "enter metered kWh or Volts Before.",
                                    )
                                else -> errors.add("Enter either metered kWh, Battery % before, or Volts Before")
                            }
                        } else if (pctAfter == null) {
                            errors.add(
                                if (isFullCharge) {
                                    "A full charge needs Battery % before or Volts Before."
                                } else {
                                    "Partial charge needs Battery % after or Volts After."
                                },
                            )
                        } else if (pctAfter!! < pctBefore!!) {
                            errors.add(
                                "Battery % after charge (${fmt0(pctAfter!!)}%) is lower than before charge " +
                                    "(${fmt0(pctBefore!!)}%)",
                            )
                        } else {
                            val eff = (settings.chargerEfficiency.takeIf { it > 0 } ?: 89.0) / 100.0
                            energyUsed = ((pctAfter!! - pctBefore!!) / 100.0) *
                                ((entryCapacity ?: 0.0) / eff)
                            basis = BASIS_ESTIMATED
                        }
                    }
                } else if (vehicle != null && vehicle.energySource == SOURCE_PETROL) {
                    if (e.fillType == FILL_RIDE_ONLY) {
                        energyUsed = 0.0
                        basis = null
                    } else if (e.energyAdded != null && e.energyAdded > 0) {
                        energyUsed = e.energyAdded!!
                        basis = BASIS_MEASURED
                        val tank = VehicleSpecs.tankLiters(vehicle)
                        if (tank != null && tank > 0 && energyUsed > tank * 1.05) {
                            checks.add(
                                "Petrol quantity (${fmt2(energyUsed)} L) exceeds tank capacity (${fmt(tank)} L)",
                            )
                        }
                    } else {
                        errors.add("Enter petrol quantity in litres")
                    }
                }

                // Price and total cost
                val applicablePrice = if (e.unitPrice != null && e.unitPrice > 0) {
                    e.unitPrice
                } else if (vehicle != null) {
                    getEffectivePrice(vehicle.energySource, e.date, state.priceHistory)
                } else {
                    null
                }

                if (energyUsed > 0 && applicablePrice == null) {
                    checks.add("Missing energy price in Settings for this date")
                }
                val rawCost = if (energyUsed > 0 && applicablePrice != null) energyUsed * applicablePrice!! else 0.0
                val totalCost = jsRound2(rawCost)

                // Full-to-full stretch evaluation
                var stretchEfficiency: Double? = null
                var kmPerCharge: Double? = null
                var isVerifiedStretch = false
                var isPlausibleStretch = true
                var stretchDistance: Double? = null
                var stretchEnergy: Double? = null
                var stretchCost: Double? = null
                var stretchBasis: String? = null

                val isFullFill = e.fillType == FILL_FULL_CHARGE || e.fillType == FILL_FULL_TANK

                if (errors.isEmpty()) {
                    if (!hasPrevFull) {
                        // Only an eligible full fill can open a measurement interval.
                        if (isFullFill && e.includeInMileage) {
                            hasPrevFull = true
                            accDistSinceFull = 0.0
                            accEnergySinceFull = 0.0
                            accCostSinceFull = 0.0
                            stretchHasEstimated = false
                            stretchValidPossible = true
                        }
                    } else {
                        accDistSinceFull += mileageDistance
                        // Excluded entries keep their distance and cost but never
                        // contribute fuel/energy to the mileage denominator.
                        if (e.includeInMileage) {
                            accEnergySinceFull += energyUsed
                            if (basis == BASIS_ESTIMATED) stretchHasEstimated = true
                        }
                        accCostSinceFull += totalCost

                        if (isFullFill && e.includeInMileage) {
                            if (accDistSinceFull > 0 && accEnergySinceFull > 0 && stretchValidPossible) {
                                stretchEfficiency = accDistSinceFull / accEnergySinceFull
                                isVerifiedStretch = true
                                stretchDistance = accDistSinceFull
                                stretchEnergy = accEnergySinceFull
                                stretchCost = accCostSinceFull
                                stretchBasis = if (stretchHasEstimated) BASIS_ESTIMATED else BASIS_MEASURED

                                kmPerCharge = if (vehicle != null && vehicle.energySource == SOURCE_ELECTRICITY) {
                                    val eff = (settings.chargerEfficiency.takeIf { it > 0 } ?: 89.0) / 100.0
                                    stretchDistance!! * ((entryCapacity ?: 0.0) / eff) / stretchEnergy!!
                                } else {
                                    stretchEfficiency
                                }

                                val bounds = plausibleBounds(settings, vehicle?.energySource)
                                if (bounds != null && (stretchEfficiency!! < bounds.first || stretchEfficiency!! > bounds.second)) {
                                    isPlausibleStretch = false
                                    checks.add(
                                        "Implausible full-to-full efficiency (${fmt1(stretchEfficiency!!)} km/${bounds.third})",
                                    )
                                }
                            }
                            accDistSinceFull = 0.0
                            accEnergySinceFull = 0.0
                            accCostSinceFull = 0.0
                            stretchHasEstimated = false
                            stretchValidPossible = true
                        }
                    }
                } else {
                    stretchValidPossible = false
                }

                val isValidForAverage = isVerifiedStretch && (!settings.excludeImplausible || isPlausibleStretch)

                var status = STATUS_OK
                var checkMessage = "OK"
                if (errors.isNotEmpty()) {
                    status = STATUS_ERROR
                    checkMessage = "ERROR: " + errors.joinToString("; ")
                } else if (checks.isNotEmpty()) {
                    status = STATUS_CHECK
                    checkMessage = "CHECK: " + checks.joinToString("; ")
                } else if (isVerifiedStretch) {
                    if (vehicle != null && vehicle.energySource == SOURCE_ELECTRICITY) {
                        checkMessage = "OK - ${Math.round(kmPerCharge ?: 0.0)} km/charge " +
                            "(${if (stretchBasis == BASIS_ESTIMATED) "estimated from voltage" else "measured"})"
                    } else {
                        checkMessage = "OK - ${fmt1(stretchEfficiency!!)} km/L (verified full-to-full)"
                    }
                }

                evaluatedUsageMap[e.id] = EvaluatedUsage(
                    entry = e,
                    vehicleName = vehicle?.name ?: e.vehicleId,
                    energySource = vehicle?.energySource ?: SOURCE_ELECTRICITY,
                    pctBefore = pctBefore,
                    pctAfter = pctAfter,
                    distance = distance,
                    mileageDistance = mileageDistance,
                    trackingHours = trackingHours,
                    energyUsed = energyUsed,
                    basis = basis,
                    applicablePrice = applicablePrice,
                    totalCost = totalCost,
                    stretchEfficiency = stretchEfficiency,
                    kmPerCharge = kmPerCharge,
                    isVerifiedStretch = isVerifiedStretch,
                    isPlausibleStretch = isPlausibleStretch,
                    isValidForAverage = isValidForAverage,
                    stretchDistance = stretchDistance,
                    stretchEnergy = stretchEnergy,
                    stretchCost = stretchCost,
                    stretchBasis = stretchBasis,
                    status = status,
                    checkMessage = checkMessage,
                    errors = errors.toList(),
                    checks = checks.toList(),
                )
            }
        }

        val evaluatedUsage = state.usageEntries.mapNotNull { evaluatedUsageMap[it.id] }

        // All-time stats + battery wear
        val vehicleAllTimeStats = LinkedHashMap<String, VehicleAllTimeStats>()
        for (v in vehicles) {
            val vLogs = evaluatedUsage
                .filter { it.entry.vehicleId == v.id && it.status != STATUS_ERROR }
                .sortedBy { it.entry.date }
            val activeGen = BatteryGenerations.activeGeneration(v, state.batteryReplacements)
            // Current-battery efficiency/wear never mixes earlier batteries.
            val activeGenLogs = vLogs.filter {
                BatteryGenerations.normalize(it.entry.batteryGeneration) == activeGen
            }

            val validStretches = activeGenLogs.filter { it.isValidForAverage }
            val latestValid = validStretches.lastOrNull()
            val last5Valid = validStretches.takeLast(5)
            val avgLast5KmPerCharge = if (last5Valid.isNotEmpty()) {
                last5Valid.sumOf { it.kmPerCharge ?: 0.0 } / last5Valid.size
            } else {
                null
            }
            val allTimeAvgKmPerCharge = if (validStretches.isNotEmpty()) {
                validStretches.sumOf { it.kmPerCharge ?: 0.0 } / validStretches.size
            } else {
                null
            }

            var batteryPrice = 0.0
            var kmPerChargeUsed = 0.0
            var kmPerChargeSource = "N/A"
            var maxRunningCapacityKm = 0.0
            var distanceOverBatteryLifeKm = 0.0
            var distanceConsideredKm = 0.0
            var batteryWearCostPerKm = 0.0

            if (v.energySource == SOURCE_ELECTRICITY) {
                val cap = v.batteryCapacity ?: 0.0
                val rate = v.batteryRate ?: 0.0
                val cycles = (v.chargeCycles ?: 0).toDouble()
                val lifeYrs = v.batteryLifeYears ?: 0.0
                val dailyKm = v.dailyKmPlan ?: 0.0
                val ratedKm = v.ratedKmPerCharge ?: 0.0

                if (cap > 0 && rate > 0 && cycles > 0 && lifeYrs > 0 && dailyKm > 0) {
                    batteryPrice = cap * rate
                    if (allTimeAvgKmPerCharge != null && allTimeAvgKmPerCharge > 0) {
                        kmPerChargeUsed = allTimeAvgKmPerCharge
                        kmPerChargeSource = "Actual (${validStretches.size} valid " +
                            "${if (validStretches.size == 1) "charge" else "charges"})"
                    } else {
                        kmPerChargeUsed = ratedKm
                        kmPerChargeSource = "Rated (no valid charge yet)"
                    }
                    maxRunningCapacityKm = cycles * kmPerChargeUsed
                    distanceOverBatteryLifeKm = lifeYrs * 365 * dailyKm
                    distanceConsideredKm = minOf(maxRunningCapacityKm, distanceOverBatteryLifeKm)
                    batteryWearCostPerKm = if (distanceConsideredKm > 0) batteryPrice / distanceConsideredKm else 0.0
                }
            }

            // Actual daily distance: mileage-eligible distance over the day
            // span between the first and last non-ride-only mileage readings.
            // A zero-distance baseline still anchors the first day; Ride-only
            // rows contribute no distance and do not widen the span.
            val dailyLogs = vLogs
                .filter { it.entry.fillType != FILL_RIDE_ONLY }
                .mapNotNull { log ->
                    runCatching { LocalDate.parse(log.entry.date) }.getOrNull()?.let { log to it }
                }
            val dailyDistance = dailyLogs.sumOf { it.first.mileageDistance }
            val dailyFirst = dailyLogs.minOfOrNull { it.second }
            val dailyLast = dailyLogs.maxOfOrNull { it.second }
            val dailySpanDays = if (dailyFirst != null && dailyLast != null) {
                ChronoUnit.DAYS.between(dailyFirst, dailyLast)
            } else {
                0L
            }
            val actualDailyAvgKm = if (dailySpanDays > 0 && dailyDistance > 0) {
                dailyDistance / dailySpanDays
            } else {
                null
            }

            vehicleAllTimeStats[v.id] = VehicleAllTimeStats(
                vehicle = v,
                currentOdometer = currentOdoByVehicle[v.id] ?: v.initialOdometer,
                validStretchesCount = validStretches.size,
                latestValidMileage = latestValid?.kmPerCharge,
                latestValidEfficiency = latestValid?.stretchEfficiency,
                latestValidBasis = latestValid?.stretchBasis,
                avgLast5Mileage = avgLast5KmPerCharge,
                last5Count = last5Valid.size,
                allTimeAvgKmPerCharge = allTimeAvgKmPerCharge,
                batteryPrice = batteryPrice,
                kmPerChargeUsed = kmPerChargeUsed,
                kmPerChargeSource = kmPerChargeSource,
                maxRunningCapacityKm = maxRunningCapacityKm,
                distanceOverBatteryLifeKm = distanceOverBatteryLifeKm,
                distanceConsideredKm = distanceConsideredKm,
                batteryWearCostPerKm = batteryWearCostPerKm,
                actualDailyAvgKm = actualDailyAvgKm,
                actualDailyDistanceKm = dailyDistance,
                actualDailySpanDays = dailySpanDays,
            )
        }

        // Maintenance evaluation and reminder retirement
        data class Latest(val id: String, val date: String, val idx: Int)
        val latestCategoryRecordMap = HashMap<String, Latest>()
        state.maintenanceEntries.forEachIndexed { idx, m ->
            val key = "${m.vehicleId}__${m.category}"
            val prev = latestCategoryRecordMap[key]
            if (prev == null || m.date > prev.date || (m.date == prev.date && idx > prev.idx)) {
                latestCategoryRecordMap[key] = Latest(m.id, m.date, idx)
            }
        }

        val refDate = options.referenceDate
        val evaluatedMaintenance = state.maintenanceEntries.map { m ->
            val v = vehicleMap[m.vehicleId]
            val currOdo = currentOdoByVehicle[m.vehicleId] ?: 0.0
            val hasReminder = m.nextDueDate != null || m.nextDueKm != null
            val latestInCat = latestCategoryRecordMap["${m.vehicleId}__${m.category}"]
            val isSuperseded = hasReminder && latestInCat != null && latestInCat.id != m.id

            var daysLeft: Long? = null
            var kmLeft: Double? = null
            if (m.nextDueDate != null) {
                daysLeft = runCatching {
                    ChronoUnit.DAYS.between(refDate, LocalDate.parse(m.nextDueDate))
                }.getOrNull()
            }
            if (m.nextDueKm != null) {
                kmLeft = m.nextDueKm!! - currOdo
            }

            var status = "Logged"
            var pending = false
            if (hasReminder) {
                if (isSuperseded) {
                    status = "Completed"
                } else {
                    pending = true
                    val isOverdue = (daysLeft != null && daysLeft!! < 0) || (kmLeft != null && kmLeft!! < 0)
                    val isDueSoon = !isOverdue && (
                        (daysLeft != null && daysLeft!! <= state.settings.warnDays) ||
                            (kmLeft != null && kmLeft!! <= state.settings.warnKm)
                        )
                    status = if (isOverdue) "Overdue" else if (isDueSoon) "Due Soon" else "OK"
                }
            }

            EvaluatedMaintenance(
                entry = m,
                vehicleName = v?.name ?: m.vehicleId,
                currentOdo = currOdo,
                daysLeft = daysLeft,
                kmLeft = kmLeft,
                status = status,
                pending = pending,
            )
        }

        val nearestReminderByVehicle = LinkedHashMap<String, EvaluatedMaintenance?>()
        for (v in vehicles) {
            val pendingList = evaluatedMaintenance.filter { it.entry.vehicleId == v.id && it.pending }
            nearestReminderByVehicle[v.id] = if (pendingList.isEmpty()) {
                null
            } else {
                pendingList.sortedWith(
                    compareBy(
                        { statusRank(it.status) },
                        { it.daysLeft ?: 999999L },
                    ),
                ).first()
            }
        }

        // Derived service schedules (v8). A saved user schedule wins over the
        // reference interval; a vehicle without either reports why it cannot
        // have a reminder yet instead of inventing a due point.
        val currentHoursByVehicle = HashMap<String, Double>()
        state.usageEntries.forEach { entry ->
            entry.hoursUsed?.let { hours ->
                val current = currentHoursByVehicle[entry.vehicleId]
                if (current == null || hours > current) currentHoursByVehicle[entry.vehicleId] = hours
            }
        }
        val schedulesByVehicle = state.maintenanceSchedules.associateBy { it.vehicleId }
        val servicePlanByVehicle = LinkedHashMap<String, ServiceSchedule.Plan>()
        for (v in vehicles) {
            servicePlanByVehicle[v.id] = ServiceSchedule.plan(
                vehicle = v,
                schedule = schedulesByVehicle[v.id],
                entries = state.maintenanceEntries,
                currentOdometer = currentOdoByVehicle[v.id] ?: v.initialOdometer,
                currentHours = currentHoursByVehicle[v.id],
                settings = settings,
                today = options.referenceDate,
            )
        }

        // Period-filtered metrics
        val reserveByVehicle = vehicles.associate { v ->
            v.id to ReserveMileage.evaluate(v, state.reserveEvents, evaluatedUsage)
        }
        val periodBounds = getPeriodBounds(
            options.periodKey,
            options.referenceDate,
            options.customDateFrom,
            options.customDateTo,
        )
        val periodStatsByVehicle = LinkedHashMap<String, PeriodStats>()

        for (v in vehicles) {
            val allTime = vehicleAllTimeStats.getValue(v.id)
            val pLogs = evaluatedUsage.filter {
                it.entry.vehicleId == v.id &&
                    it.entry.date >= periodBounds.start &&
                    it.entry.date <= periodBounds.end &&
                    it.status != STATUS_ERROR
            }

            val distance = pLogs.sumOf { it.distance }
            // Ride-only records remain visible in history but never act as a
            // ratio input; this denominator mirrors the stretch measurement.
            val mileageDistance = pLogs.sumOf { it.mileageDistance }
            val energyAdded = pLogs.sumOf { it.energyUsed }
            // Expenses always include every saved entry, but a provisional
            // efficiency denominator must respect the eligibility control.
            val eligibleEnergy = pLogs.filter { it.entry.includeInMileage }.sumOf { it.energyUsed }
            val measuredEnergy = pLogs.filter { it.basis == BASIS_MEASURED }.sumOf { it.energyUsed }
            val estimatedEnergy = pLogs.filter { it.basis == BASIS_ESTIMATED }.sumOf { it.energyUsed }
            val energySpend = pLogs.sumOf { it.totalCost }

            val verifiedStretches = pLogs.filter { it.isValidForAverage }
            val verifiedDistance = verifiedStretches.sumOf { it.stretchDistance ?: 0.0 }
            val verifiedEnergy = verifiedStretches.sumOf { it.stretchEnergy ?: 0.0 }
            val verifiedEnergyCost = verifiedStretches.sumOf { it.stretchCost ?: 0.0 }

            val measuredStretches = verifiedStretches.filter { it.stretchBasis == BASIS_MEASURED }
            val estimatedStretches = verifiedStretches.filter { it.stretchBasis == BASIS_ESTIMATED }
            val measuredVerifiedDist = measuredStretches.sumOf { it.stretchDistance ?: 0.0 }
            val measuredVerifiedEnergy = measuredStretches.sumOf { it.stretchEnergy ?: 0.0 }
            val estimatedVerifiedDist = estimatedStretches.sumOf { it.stretchDistance ?: 0.0 }
            val estimatedVerifiedEnergy = estimatedStretches.sumOf { it.stretchEnergy ?: 0.0 }

            val verifiedEfficiency = if (verifiedEnergy > 0) verifiedDistance / verifiedEnergy else null
            val provisionalEfficiency = if (mileageDistance > 0 && eligibleEnergy > 0) {
                mileageDistance / eligibleEnergy
            } else {
                null
            }
            val efficiencyUsed = verifiedEfficiency ?: provisionalEfficiency
            val efficiencyBasis = when {
                verifiedEfficiency != null -> "Verified"
                provisionalEfficiency != null -> "Provisional"
                else -> "Not enough data"
            }

            val simpleEnergyCostPerKm = if (mileageDistance > 0) energySpend / mileageDistance else null
            val verifiedEnergyCostPerKm = if (verifiedDistance > 0) verifiedEnergyCost / verifiedDistance else null
            val reservePeriod = reserveByVehicle[v.id]?.intervals
                .orEmpty()
                .filter {
                    it.valid &&
                        it.to.date >= periodBounds.start &&
                        it.to.date <= periodBounds.end
                }
            val reserveDistance = reservePeriod.sumOf { it.distanceKm }
            val reserveFuel = reservePeriod.sumOf { it.fuelLiters }
            val reserveIntervals = reservePeriod.size
            val reserveEfficiency = if (reserveFuel > 0) reserveDistance / reserveFuel else null
            val reserveCostPerKm = if (reserveDistance > 0) {
                reservePeriod.sumOf { it.fuelCost } / reserveDistance
            } else {
                null
            }
            // Reserve-to-reserve is an alternative basis used only when no
            // verified full-to-full interval exists. It never replaces or adds
            // to full-to-full totals.
            val energyCostPerKmUsed = verifiedEnergyCostPerKm ?: reserveCostPerKm ?: simpleEnergyCostPerKm
            val energyCostBasis = when {
                verifiedEnergyCostPerKm != null -> "Verified"
                reserveCostPerKm != null -> "Reserve-to-reserve"
                simpleEnergyCostPerKm != null -> "Provisional"
                else -> "Not enough data"
            }

            val batteryWearCostPerKm = allTime.batteryWearCostPerKm
            val batteryWearInPeriod = mileageDistance * batteryWearCostPerKm
            val runningCostPerKm = energyCostPerKmUsed?.plus(batteryWearCostPerKm)
            val totalRunningCost = energySpend + batteryWearInPeriod

            val pMaint = evaluatedMaintenance.filter {
                it.entry.vehicleId == v.id &&
                    it.entry.date >= periodBounds.start &&
                    it.entry.date <= periodBounds.end
            }
            val maintenanceSpend = pMaint.sumOf { it.entry.amount }
            val maintenanceCostPerKm = if (mileageDistance > 0) maintenanceSpend / mileageDistance else null
            val allInCostPerKm = if (runningCostPerKm != null && maintenanceCostPerKm != null) {
                runningCostPerKm + maintenanceCostPerKm
            } else {
                null
            }

            val effValues = verifiedStretches.mapNotNull { it.stretchEfficiency }
            val bestEfficiency = effValues.maxOrNull()
            val worstEfficiency = effValues.minOrNull()
            val latestStretchEff = effValues.lastOrNull()

            periodStatsByVehicle[v.id] = PeriodStats(
                vehicle = v,
                entriesCount = pLogs.size,
                distance = distance,
                mileageDistance = mileageDistance,
                trackingHours = pLogs.sumOf { it.trackingHours },
                energyAdded = energyAdded,
                measuredEnergy = measuredEnergy,
                estimatedEnergy = estimatedEnergy,
                energySpend = energySpend,
                avgPricePaid = if (energyAdded > 0) energySpend / energyAdded else null,
                verifiedDistance = verifiedDistance,
                verifiedEnergy = verifiedEnergy,
                verifiedEnergyCost = verifiedEnergyCost,
                verifiedEfficiency = verifiedEfficiency,
                avgConsumptionPer100Km = verifiedEfficiency?.let { if (it != 0.0) 100.0 / it else null },
                shareMeasuredVerifiedKm = if (verifiedDistance > 0) {
                    (measuredVerifiedDist / verifiedDistance) * 100
                } else {
                    0.0
                },
                measuredOnlyEfficiency = if (measuredVerifiedEnergy > 0) {
                    measuredVerifiedDist / measuredVerifiedEnergy
                } else {
                    null
                },
                estimatedOnlyEfficiency = if (estimatedVerifiedEnergy > 0) {
                    estimatedVerifiedDist / estimatedVerifiedEnergy
                } else {
                    null
                },
                bestEfficiency = bestEfficiency,
                worstEfficiency = worstEfficiency,
                latestStretchEff = latestStretchEff,
                provisionalEfficiency = provisionalEfficiency,
                efficiencyUsed = efficiencyUsed,
                efficiencyBasis = efficiencyBasis,
                simpleEnergyCostPerKm = simpleEnergyCostPerKm,
                verifiedEnergyCostPerKm = verifiedEnergyCostPerKm,
                energyCostPerKmUsed = energyCostPerKmUsed,
                energyCostBasis = energyCostBasis,
                batteryWearCostPerKm = batteryWearCostPerKm,
                batteryWearInPeriod = batteryWearInPeriod,
                runningCostPerKm = runningCostPerKm,
                totalRunningCost = totalRunningCost,
                maintenanceSpend = maintenanceSpend,
                maintenanceCostPerKm = maintenanceCostPerKm,
                allInCostPerKm = allInCostPerKm,
                reserveEfficiency = reserveEfficiency,
                reserveDistance = reserveDistance,
                reserveFuel = reserveFuel,
                reserveIntervals = reserveIntervals,
                reserveCostPerKm = reserveCostPerKm,
            )
        }

        // Derived insights. These reuse the same evaluated usage and all-time
        // stats as every other figure; no separate calculation path is created.
        val batteryHealthByVehicle = LinkedHashMap<String, BatteryHealth.Estimate>()
        val efficiencyAlertsByVehicle = LinkedHashMap<String, EfficiencyAlert.Result>()
        val rangeByVehicle = LinkedHashMap<String, RangeRecommendation.Result>()
        val nextEventByVehicle = LinkedHashMap<String, NextEventPrediction.Prediction>()
        for (v in vehicles) {
            val health = BatteryHealth.estimate(
                vehicle = v,
                usage = evaluatedUsage,
                calibration = state.calibration,
                settings = state.settings,
                allTime = vehicleAllTimeStats[v.id],
                batteryGeneration = BatteryGenerations.activeGeneration(v, state.batteryReplacements),
            )
            batteryHealthByVehicle[v.id] = health
            efficiencyAlertsByVehicle[v.id] = EfficiencyAlert.evaluate(
                vehicle = v,
                evaluatedUsage = evaluatedUsage,
                settings = state.settings,
            )
            val range = RangeRecommendation.evaluate(
                vehicle = v,
                allTime = vehicleAllTimeStats[v.id],
                usage = evaluatedUsage,
                today = refDate,
                reservePercent = state.settings.reservePercent,
                calibration = state.calibration,
                batteryHealth = health,
            )
            rangeByVehicle[v.id] = range
            nextEventByVehicle[v.id] = NextEventPrediction.predict(
                vehicle = v,
                allTime = vehicleAllTimeStats[v.id],
                usage = evaluatedUsage,
                today = refDate,
                reservePercent = state.settings.reservePercent,
                calibration = state.calibration,
                batteryHealth = health,
                precomputedRange = range,
            )
        }

        // Calibration curve quality
        val calibrationChecks = mutableListOf<CalibrationCheck>()
        for (v in vehicles.filter { it.energySource == SOURCE_ELECTRICITY }) {
            val groupedPoints = state.calibration
                .filter { it.vehicleId == v.id }
                .groupBy { BatteryGenerations.normalize(it.batteryGeneration) }
            for ((_, pointsInGen) in groupedPoints) {
                val pts = pointsInGen.sortedBy { it.voltage }
                for (i in pts.indices) {
                    var check = "OK"
                    if (i > 0 && pts[i].voltage == pts[i - 1].voltage) {
                        check = "ERROR: Duplicate voltage for vehicle"
                    } else if (i > 0 && pts[i].percent <= pts[i - 1].percent) {
                        check = "CHECK: Battery % does not rise with voltage"
                    }
                    calibrationChecks.add(CalibrationCheck(pts[i], check))
                }
            }
        }

        return EvalResult(
            evaluatedUsage = evaluatedUsage,
            evaluatedMaintenance = evaluatedMaintenance,
            vehicleAllTimeStats = vehicleAllTimeStats,
            periodStatsByVehicle = periodStatsByVehicle,
            nearestReminderByVehicle = nearestReminderByVehicle,
            periodBounds = periodBounds,
            calibrationChecks = calibrationChecks,
            batteryHealthByVehicle = batteryHealthByVehicle,
            reserveByVehicle = reserveByVehicle,
            efficiencyAlertsByVehicle = efficiencyAlertsByVehicle,
            rangeByVehicle = rangeByVehicle,
            nextEventByVehicle = nextEventByVehicle,
            servicePlanByVehicle = servicePlanByVehicle,
        )
    }

    // ---------------------------------------------------------------------
    // Small helpers. Formatting mirrors JS `toFixed` behaviour used in the
    // original validation messages only; all maths stays in full precision.
    // ---------------------------------------------------------------------

    private fun plausibleBounds(s: SettingsEntity, source: String?): Triple<Double, Double, String>? = when (source) {
        SOURCE_ELECTRICITY -> Triple(s.evPlausibleMin, s.evPlausibleMax, "kWh")
        SOURCE_PETROL -> Triple(s.petrolPlausibleMin, s.petrolPlausibleMax, "L")
        else -> null
    }

    private fun statusRank(status: String): Int = when (status) {
        "Overdue" -> 0
        "Due Soon" -> 1
        "OK" -> 2
        else -> 9
    }

    /** JavaScript Math.round(x * 100) / 100 for non-negative costs. */
    fun jsRound2(value: Double): Double = floor(value * 100.0 + 0.5) / 100.0

    private fun fmt1(v: Double) = "%.1f".format(java.util.Locale.US, v)
    private fun fmt2(v: Double) = "%.2f".format(java.util.Locale.US, v)
    private fun fmt0(v: Double) = "%.0f".format(java.util.Locale.US, v)
    private fun fmt(v: Double) = if (v == floor(v)) v.toLong().toString() else v.toString()

    /** Fleet-level dashboard aggregation for the selected vehicles only. */
    data class FleetTotals(
        val distance: Double,
        val electricitySpend: Double,
        val petrolSpend: Double,
        val batteryWear: Double,
        val runningCost: Double,
        val runningCostPerKm: Double?,
        val mostEconomical: PeriodStats?,
        val evSavings: Double?,
        val evDistance: Double,
        val petrolDistance: Double,
        val petrolCostPerKm: Double?,
        val evCostPerKm: Double?,
        val maintenanceSpend: Double,
        val maintenancePerKm: Double?,
    )

    fun fleetTotals(stats: List<PeriodStats>): FleetTotals {
        val distance = stats.sumOf { it.distance }
        val electricity = stats.filter { it.isElectric }.sumOf { it.energySpend }
        val petrol = stats.filter { !it.isElectric }.sumOf { it.energySpend }
        val wear = stats.sumOf { it.batteryWearInPeriod }
        val running = electricity + petrol + wear
        val maintenance = stats.sumOf { it.maintenanceSpend }
        val mileageDistance = stats.sumOf { it.mileageDistance }

        val withBasis = stats.filter { it.runningCostPerKm != null && it.mileageDistance > 0 }
        val basisDist = withBasis.sumOf { it.mileageDistance }
        val avgCost = if (basisDist > 0) withBasis.sumOf { (it.runningCostPerKm ?: 0.0) * it.mileageDistance } / basisDist else null

        val mostEconomical = stats
            .filter { it.runningCostPerKm != null && it.mileageDistance > 0 }
            .minByOrNull { it.runningCostPerKm ?: Double.MAX_VALUE }

        val evStats = stats.filter { it.isElectric && it.runningCostPerKm != null && it.mileageDistance > 0 }
        val petStats = stats.filter { !it.isElectric && it.runningCostPerKm != null && it.mileageDistance > 0 }
        val evDist = evStats.sumOf { it.mileageDistance }
        val petDist = petStats.sumOf { it.mileageDistance }
        val evCost = if (evDist > 0) evStats.sumOf { (it.runningCostPerKm ?: 0.0) * it.mileageDistance } / evDist else null
        val petCost = if (petDist > 0) petStats.sumOf { (it.runningCostPerKm ?: 0.0) * it.mileageDistance } / petDist else null
        val savings = if (evCost != null && petCost != null && evDist > 0) (petCost - evCost) * evDist else null

        return FleetTotals(
            distance = distance,
            electricitySpend = electricity,
            petrolSpend = petrol,
            batteryWear = wear,
            runningCost = running,
            runningCostPerKm = avgCost,
            mostEconomical = mostEconomical,
            evSavings = savings,
            evDistance = evDist,
            petrolDistance = petDist,
            petrolCostPerKm = petCost,
            evCostPerKm = evCost,
            maintenanceSpend = maintenance,
            maintenancePerKm = if (mileageDistance > 0) maintenance / mileageDistance else null,
        )
    }

    data class MonthSlot(val ym: String, val label: String)

    /** 12-month window anchored at the configured chart start month. */
    fun monthWindow(startMonth: String, count: Int = 12): List<MonthSlot> {
        val parsed = runCatching { YearMonth.parse(startMonth) }.getOrElse { YearMonth.of(2026, 10) }
        return (0 until count).map { i ->
            val ym = parsed.plusMonths(i.toLong())
            MonthSlot(
                ym = "%04d-%02d".format(ym.year, ym.monthValue),
                label = "${monthAbbrev(ym.monthValue)} ${ym.year.toString().takeLast(2)}",
            )
        }
    }

    private fun monthAbbrev(m: Int): String =
        listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")[m - 1]
}
