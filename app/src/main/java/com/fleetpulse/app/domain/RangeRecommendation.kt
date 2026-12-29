package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.Vehicle
import java.time.LocalDate
import kotlin.math.max

/**
 * Shared range and charging/refuelling recommendation model.
 *
 * All figures come from the same inputs the rest of the app uses:
 * - EV full range: recent verified km per full charge (or the all-time
 *   average, then rated range as a labelled fallback), optionally corrected by
 *   a reliable [BatteryHealth] capacity estimate. Battery health is applied to
 *   the rated-capacity-normalised km/charge figure, never multiplied into an
 *   already-adjusted range a second time.
 * - EV remaining range: full range × current dashboard Battery % (or a
 *   calibrated voltage estimate when no dashboard percentage exists).
 * - ICE range: tank capacity and recent verified km/L (all-time average, then
 *   rated km/L), with remaining fuel estimated from the last full tank plus
 *   partial refills.
 *
 * The reserve is always computed once from the estimated remaining range:
 *
 *     reserved = remaining × reservePercent / 100
 *     usable = remaining − reserved
 *     recommended odometer = current odometer + usable
 *
 * Callers must treat [Result.Available.remainingRangeKm] as the total
 * estimated remaining range and [Result.Available.usableRangeKm] as the
 * reserve-adjusted figure. The reserve is never subtracted twice: forecasts
 * such as the next charge/refuel date use [Result.Available.usableRangeKm]
 * directly.
 */
object RangeRecommendation {

    const val DEFAULT_RESERVE_PERCENT = 15.0
    const val MIN_RESERVE_PERCENT = 0.0
    const val MAX_RESERVE_PERCENT = 50.0

    sealed interface Result {
        val kind: NextEventPrediction.Kind
        val reservePercent: Double

        data class Available(
            override val kind: NextEventPrediction.Kind,
            override val reservePercent: Double,
            /** Estimated range from full battery or full tank. Not a guarantee. */
            val fullRangeKm: Double,
            /** Estimated range at the current charge/fuel level before reserve. */
            val remainingRangeKm: Double,
            /** Portion of [remainingRangeKm] held back as reserve. */
            val reservedRangeKm: Double,
            /** [remainingRangeKm] minus [reservedRangeKm]. */
            val usableRangeKm: Double,
            val currentOdometerKm: Double?,
            val recommendedOdometerKm: Double?,
            val usedRatedEfficiency: Boolean,
            val estimatedLevel: Boolean,
            val basis: String,
        ) : Result

        data class Unavailable(
            override val kind: NextEventPrediction.Kind,
            override val reservePercent: Double,
            val reason: String,
        ) : Result
    }

    fun sanitizeReservePercent(value: Double): Double =
        if (!value.isFinite()) DEFAULT_RESERVE_PERCENT else value.coerceIn(MIN_RESERVE_PERCENT, MAX_RESERVE_PERCENT)

    fun reserveFraction(value: Double): Double = sanitizeReservePercent(value) / 100.0

    /**
     * Builds the single reserve/odometer calculation used by every caller.
     * Invalid or missing numeric inputs return [Result.Unavailable] rather
     * than a fabricated zero range.
     */
    fun compute(
        kind: NextEventPrediction.Kind,
        fullRangeKm: Double,
        remainingRangeKm: Double,
        reservePercent: Double,
        currentOdometerKm: Double?,
        usedRatedEfficiency: Boolean,
        estimatedLevel: Boolean,
        basis: String,
    ): Result {
        val percent = sanitizeReservePercent(reservePercent)
        if (!fullRangeKm.isFinite() || fullRangeKm <= 0.0 ||
            !remainingRangeKm.isFinite() || remainingRangeKm < 0.0
        ) {
            return Result.Unavailable(
                kind = kind,
                reservePercent = percent,
                reason = "Range could not be estimated from the available data.",
            )
        }
        val remaining = remainingRangeKm.coerceIn(0.0, max(fullRangeKm, remainingRangeKm))
        val reserved = remaining * reserveFraction(percent)
        val usable = (remaining - reserved).coerceAtLeast(0.0)
        val odometer = currentOdometerKm?.takeIf { it.isFinite() && it >= 0.0 }
        return Result.Available(
            kind = kind,
            reservePercent = percent,
            fullRangeKm = max(fullRangeKm, remaining),
            remainingRangeKm = remaining,
            reservedRangeKm = reserved,
            usableRangeKm = usable,
            currentOdometerKm = odometer,
            recommendedOdometerKm = odometer?.plus(usable),
            usedRatedEfficiency = usedRatedEfficiency,
            estimatedLevel = estimatedLevel,
            basis = basis,
        )
    }

    fun evaluate(
        vehicle: Vehicle,
        allTime: VehicleAllTimeStats?,
        usage: List<EvaluatedUsage>,
        today: LocalDate = LocalDate.now(),
        reservePercent: Double = DEFAULT_RESERVE_PERCENT,
        calibration: List<CalibrationPoint> = emptyList(),
        batteryHealth: BatteryHealth.Estimate? = null,
    ): Result {
        val kind = if (vehicle.energySource == SOURCE_ELECTRICITY) {
            NextEventPrediction.Kind.CHARGE
        } else {
            NextEventPrediction.Kind.REFUEL
        }
        val percent = sanitizeReservePercent(reservePercent)
        if (vehicle.isOperatingHoursBasis) {
            return Result.Unavailable(
                kind = kind,
                reservePercent = percent,
                reason = "This vehicle is tracked in operating hours, so a distance-based range is not meaningful.",
            )
        }
        return if (kind == NextEventPrediction.Kind.CHARGE) {
            evRange(vehicle, allTime, usage, percent, calibration, batteryHealth)
        } else {
            iceRange(vehicle, allTime, usage, today, percent)
        }
    }

    private fun evRange(
        vehicle: Vehicle,
        allTime: VehicleAllTimeStats?,
        usage: List<EvaluatedUsage>,
        reservePercent: Double,
        calibration: List<CalibrationPoint>,
        batteryHealth: BatteryHealth.Estimate?,
    ): Result {
        val kind = NextEventPrediction.Kind.CHARGE
        val latestRow = usage
            .filter {
                it.entry.vehicleId == vehicle.id &&
                    it.status != "ERROR" &&
                    it.pctAfter != null
            }
            .maxWithOrNull(compareBy({ it.entry.date }, { it.entry.createdAt }))
        val soc: Double?
        val levelBasis: String
        val estimatedLevel: Boolean
        if (latestRow != null) {
            val latestPct = latestRow.pctAfter!!
            soc = latestPct.coerceIn(0.0, 100.0)
            when {
                latestRow.entry.fillType == FILL_FULL_CHARGE -> {
                    // A full charge is a confirmed 100% state, not an estimate.
                    levelBasis = "confirmed full charge ${fmt0(soc)}%"
                    estimatedLevel = false
                }
                BatterySoc.supportsDashboardSoc(vehicle) && latestRow.entry.socAfter != null -> {
                    levelBasis = "dashboard Battery ${fmt0(soc)}%"
                    estimatedLevel = false
                }
                else -> {
                    // CalcEngine fell back to the calibrated voltage curve for
                    // this side of the charge; keep that provenance visible.
                    val voltage = latestRow.entry.voltsAfter?.takeIf { it > 0.0 }
                    levelBasis = if (voltage != null) {
                        "calibrated ${fmt1(voltage)} V ≈ ${fmt0(soc)}%"
                    } else {
                        "estimated Battery ${fmt0(soc)}%"
                    }
                    estimatedLevel = true
                }
            }
        } else {
            val latestVoltage = usage
                .filter { it.entry.vehicleId == vehicle.id && it.status != "ERROR" }
                .mapNotNull { row ->
                    val voltage = row.entry.voltsAfter?.takeIf { it > 0.0 }
                        ?: row.entry.voltsBefore?.takeIf { it > 0.0 }
                        ?: return@mapNotNull null
                    Triple(row.entry.date, row.entry.createdAt, voltage)
                }
                .maxWithOrNull(compareBy({ it.first }, { it.second }))
            val calibrated = if (latestVoltage != null && calibration.isNotEmpty()) {
                val voltage = latestVoltage.third
                val fromCurve = CalcEngine.interpolateVoltage(vehicle.id, voltage, calibration)
                if (fromCurve.percent != null && !fromCurve.outOfRange) {
                    fromCurve.percent.coerceIn(0.0, 100.0) to voltage
                } else {
                    null
                }
            } else {
                null
            }
            if (calibrated == null) {
                return Result.Unavailable(
                    kind = kind,
                    reservePercent = reservePercent,
                    reason = "No recent dashboard Battery % or calibrated voltage reading. " +
                        "Log a charge with a battery percentage or add calibration points.",
                )
            }
            soc = calibrated.first
            levelBasis = "calibrated ${fmt1(calibrated.second)} V ≈ ${fmt0(soc)}%"
            estimatedLevel = true
        }

        val latestKmPerCharge = allTime?.latestValidMileage?.takeIf { it > 0.0 }
        val allTimeKmPerCharge = allTime?.allTimeAvgKmPerCharge?.takeIf { it > 0.0 }
        val rated = VehicleSpecs.ratedElectricRangeKm(vehicle)?.takeIf { it > 0.0 }
        val health = batteryHealth?.takeIf { it.hasEstimate && it.confidence != BatteryHealth.Confidence.INSUFFICIENT }
        val healthRatio = health?.sohPercent?.takeIf { it.isFinite() && it > 0.0 }
            ?.let { (it / 100.0).coerceIn(0.4, 1.0) }

        val baseRange: Double
        val baseBasis: String
        val usedRated: Boolean
        when {
            latestKmPerCharge != null -> {
                baseRange = latestKmPerCharge
                baseBasis = "Recent verified full charge: ${fmt1(latestKmPerCharge)} km per full charge."
                usedRated = false
            }
            allTimeKmPerCharge != null -> {
                baseRange = allTimeKmPerCharge
                val count = allTime?.validStretchesCount ?: 0
                baseBasis = "All-time average of $count verified full charge${if (count == 1) "" else "s"}: " +
                    "${fmt1(allTimeKmPerCharge)} km per full charge."
                usedRated = false
            }
            rated != null -> {
                baseRange = rated
                baseBasis = "Rated ${fmt1(rated)} km per full charge (no verified full charge yet)."
                usedRated = true
            }
            else -> {
                return Result.Unavailable(
                    kind = kind,
                    reservePercent = reservePercent,
                    reason = "Needs a verified full charge, a rated range or a reliable battery health estimate.",
                )
            }
        }

        // km/charge in CalcEngine is normalised against rated capacity, so a
        // reliable measured battery health ratio corrects it toward the actual
        // pack; rated range is likewise scaled by the same health ratio.
        val fullRange = if (healthRatio != null && healthRatio < 1.0) {
            baseRange * healthRatio
        } else {
            baseRange
        }
        val healthNote = if (healthRatio != null && healthRatio < 1.0) {
            " Battery health ${fmt0(health?.sohPercent ?: 100.0)}% applied once to the rated-capacity basis."
        } else {
            ""
        }
        val remaining = fullRange * soc / 100.0
        val basis = "$baseBasis$healthNote $levelBasis gives remaining range " +
            "${fmt1(remaining)} km of ${fmt1(fullRange)} km full range; an estimate, not a guarantee."
        return compute(
            kind = kind,
            fullRangeKm = fullRange,
            remainingRangeKm = remaining,
            reservePercent = reservePercent,
            currentOdometerKm = allTime?.currentOdometer ?: vehicle.initialOdometer,
            usedRatedEfficiency = usedRated,
            estimatedLevel = estimatedLevel,
            basis = basis,
        )
    }

    private fun iceRange(
        vehicle: Vehicle,
        allTime: VehicleAllTimeStats?,
        usage: List<EvaluatedUsage>,
        today: LocalDate,
        reservePercent: Double,
    ): Result {
        val kind = NextEventPrediction.Kind.REFUEL
        val tank = VehicleSpecs.tankLiters(vehicle)?.takeIf { it > 0.0 }
            ?: return Result.Unavailable(
                kind = kind,
                reservePercent = reservePercent,
                reason = "Needs a full-tank reading plus tank capacity and an efficiency figure.",
            )
        val latestKmL = allTime?.latestValidMileage?.takeIf { it > 0.0 }
        val allTimeKmL = allTime?.allTimeAvgKmPerCharge?.takeIf { it > 0.0 }
        val ratedKmL = VehicleSpecs.ratedKmL(vehicle)?.takeIf { it > 0.0 }
        val kmPerL = latestKmL ?: allTimeKmL ?: ratedKmL
            ?: return Result.Unavailable(
                kind = kind,
                reservePercent = reservePercent,
                reason = "Needs a full-tank reading plus tank capacity and an efficiency figure.",
            )
        val usedRated = latestKmL == null && allTimeKmL == null
        val lastFull = usage
            .filter {
                it.entry.vehicleId == vehicle.id &&
                    it.status != "ERROR" &&
                    it.entry.fillType == FILL_FULL_TANK &&
                    it.entry.odometer != null &&
                    runCatching { LocalDate.parse(it.entry.date) }.getOrNull()?.isAfter(today) != true
            }
            .maxWithOrNull(compareBy({ it.entry.date }, { it.entry.createdAt }))
            ?: return Result.Unavailable(
                kind = kind,
                reservePercent = reservePercent,
                reason = "Needs a full-tank reading plus tank capacity and an efficiency figure.",
            )
        val current = allTime?.currentOdometer
            ?: return Result.Unavailable(
                kind = kind,
                reservePercent = reservePercent,
                reason = "Needs a current odometer reading for a refuel recommendation.",
            )
        val distance = current - lastFull.entry.odometer!!
        if (distance < 0.0) {
            return Result.Unavailable(
                kind = kind,
                reservePercent = reservePercent,
                reason = "The current odometer is below the last full-tank reading, so fuel used cannot be estimated.",
            )
        }
        val added = usage
            .filter {
                it.entry.vehicleId == vehicle.id &&
                    it.status != "ERROR" &&
                    it.entry.includeInMileage &&
                    it.entry.id != lastFull.entry.id &&
                    it.entry.date > lastFull.entry.date &&
                    it.energyUsed > 0.0
            }
            .sumOf { it.energyUsed }
        val consumed = distance / kmPerL
        val remainingFuel = (tank - consumed + added).coerceIn(0.0, tank)
        val fullRange = tank * kmPerL
        val remainingRange = remainingFuel * kmPerL
        val efficiencyBasis = when {
            latestKmL != null -> "recent verified ${fmt1(kmPerL)} km/L"
            allTimeKmL != null -> "all-time average ${fmt1(kmPerL)} km/L"
            else -> "rated ${fmt1(kmPerL)} km/L (no verified full-to-full refill yet)"
        }
        val basis = "Estimated fuel: ${fmt1(tank)} L tank − ${fmt1(consumed)} L used since the last full tank" +
            (if (added > 0.0) " + ${fmt1(added)} L added in partial refills" else "") +
            " = ${fmt1(remainingFuel)} L × $efficiencyBasis. Full tank ≈ ${fmt1(fullRange)} km; " +
            "remaining range is an estimate, not a guarantee."
        return compute(
            kind = kind,
            fullRangeKm = fullRange,
            remainingRangeKm = remainingRange,
            reservePercent = reservePercent,
            currentOdometerKm = current,
            usedRatedEfficiency = usedRated,
            estimatedLevel = true,
            basis = basis,
        )
    }

    private fun fmt0(v: Double): String = "%.0f".format(java.util.Locale.US, v)
    private fun fmt1(v: Double): String = "%.1f".format(java.util.Locale.US, v)
}
