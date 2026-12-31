package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.BASIS_MEASURED
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.Vehicle
import kotlin.math.max
import kotlin.math.min

/**
 * Estimated battery State of Health (SoH) for an EV.
 *
 * ## What can actually be measured
 *
 * A capacity estimate is defensible only when both sides of a charge are
 * known in dashboard percentage terms and the energy is metered:
 *
 *     battery-side energy = metered wall kWh × charger efficiency
 *     capacity estimate   = battery-side energy ÷ (ΔSoC ÷ 100)
 *     SoH                 = capacity estimate ÷ rated capacity
 *
 * Narrow cycles (a 10–20 point top-up) amplify charger losses and BMS
 * rounding, so they are ignored. Only wide cycles (≥ [MIN_WIDE_DELTA] points)
 * that were logged with metered kWh and a dashboard `socBefore` (plus
 * `socAfter`, or 100% for a full charge) contribute.
 *
 * ## What cannot be measured
 *
 * Voltage is a state-of-charge signal, not a capacity measurement. The
 * voltage→SoC calibration curve plus OCV can say "the pack is at 60%", but it
 * says nothing about how many kWh the pack holds. Using a voltage-derived SoC
 * *without* metered energy would fabricate a health percentage, so this object
 * deliberately reports [Confidence.INSUFFICIENT] instead. Even with metered
 * energy, temperature, charge taper, charger loss and rest time all bias the
 * estimate; the result is therefore labelled an estimate with an explicit
 * confidence band, never a verified measurement.
 *
 * Range retention (verified km/kWh vs rated km/kWh) is reported separately as
 * a *calculated* comparison. Riding style, terrain and load move it far more
 * than degradation does, so it never feeds [sohPercent].
 */
object BatteryHealth {

    /** Below this SoC span a charge cycle is too narrow to estimate capacity. */
    const val MIN_WIDE_DELTA = 40.0

    /** Lower/upper sanity bounds for one capacity estimate vs rated capacity. */
    private const val MIN_RATIO = 0.40
    private const val MAX_RATIO = 1.30

    /** Plausible SoH display band; anything outside is treated as bad data. */
    private const val MIN_SOH = 20.0
    private const val MAX_SOH = 120.0

    enum class Confidence { HIGH, MEDIUM, LOW, INSUFFICIENT }

    data class Session(
        val date: String,
        val deltaSoc: Double,
        val wallKwh: Double,
        val capacityKwh: Double,
        val sohPercent: Double,
        val entryId: String,
    )

    data class Estimate(
        val vehicleId: String,
        /** Estimated percentage, or null when the data cannot support one. */
        val sohPercent: Double?,
        val confidence: Confidence,
        val sessionsUsed: Int,
        val capacityKwh: Double?,
        val ratedCapacityKwh: Double?,
        val spreadPercentagePoints: Double?,
        /** Latest calibration timestamp in epoch millis, if one was recorded. */
        val lastCalibratedAt: Long?,
        /** Verified km/kWh ÷ rated km/kWh × 100. Calculated, not health. */
        val rangeRetentionPercent: Double?,
        /** Voltage-only charges that cannot support a capacity estimate. */
        val voltageOnlySessions: Int,
        val explanation: String,
        /** Short statement of what each figure is. */
        val basisLabel: String,
    ) {
        val hasEstimate: Boolean get() = sohPercent != null
    }

    fun estimate(
        vehicle: Vehicle,
        usage: List<EvaluatedUsage>,
        calibration: List<CalibrationPoint>,
        settings: SettingsEntity,
        allTime: VehicleAllTimeStats?,
        batteryGeneration: Int = BatteryGenerations.activeGeneration(vehicle),
    ): Estimate {
        val generation = BatteryGenerations.normalize(batteryGeneration)
        val rated = vehicle.batteryCapacity?.takeIf { it > 0 }
        val lastCalibrated = calibration
            .filter {
                it.vehicleId == vehicle.id &&
                    BatteryGenerations.normalize(it.batteryGeneration) == generation
            }
            .mapNotNull { it.recordedAt }
            .maxOrNull()
        val voltageOnly = usage.count {
            it.entry.vehicleId == vehicle.id &&
                BatteryGenerations.normalize(it.entry.batteryGeneration) == generation &&
                it.status != "ERROR" &&
                it.basis != BASIS_MEASURED &&
                it.entry.voltsBefore != null &&
                it.entry.socBefore == null
        }

        if (!vehicle.isElectric) {
            return Estimate(
                vehicleId = vehicle.id,
                sohPercent = null,
                confidence = Confidence.INSUFFICIENT,
                sessionsUsed = 0,
                capacityKwh = null,
                ratedCapacityKwh = rated,
                spreadPercentagePoints = null,
                lastCalibratedAt = lastCalibrated,
                rangeRetentionPercent = null,
                voltageOnlySessions = 0,
                explanation = "Battery health is only estimated for electric vehicles.",
                basisLabel = "Not applicable",
            )
        }
        if (rated == null) {
            return Estimate(
                vehicleId = vehicle.id,
                sohPercent = null,
                confidence = Confidence.INSUFFICIENT,
                sessionsUsed = 0,
                capacityKwh = null,
                ratedCapacityKwh = null,
                spreadPercentagePoints = null,
                lastCalibratedAt = lastCalibrated,
                rangeRetentionPercent = null,
                voltageOnlySessions = voltageOnly,
                explanation = "Add the rated battery capacity to this vehicle before health can be estimated.",
                basisLabel = "Rated capacity missing",
            )
        }

        val efficiency = (settings.chargerEfficiency.takeIf { it > 0 } ?: 89.0) / 100.0
        val socSupported = BatterySoc.supportsDashboardSoc(vehicle)
        val sessions = usage
            .filter {
                it.entry.vehicleId == vehicle.id &&
                    BatteryGenerations.normalize(it.entry.batteryGeneration) == generation &&
                    it.status != "ERROR"
            }
            .mapNotNull { evaluated ->
                val entry = evaluated.entry
                if (!socSupported) return@mapNotNull null
                if (evaluated.basis != BASIS_MEASURED || evaluated.energyUsed <= 0) return@mapNotNull null
                val before = entry.socBefore ?: return@mapNotNull null
                val after = if (entry.fillType == FILL_FULL_CHARGE) {
                    100.0
                } else {
                    entry.socAfter ?: return@mapNotNull null
                }
                val delta = after - before
                if (delta < MIN_WIDE_DELTA || delta > 100.0) return@mapNotNull null
                if (before < 0 || before > 100 || after < 0 || after > 100) return@mapNotNull null
                val capacity = evaluated.energyUsed * efficiency / (delta / 100.0)
                val ratio = capacity / rated
                if (ratio < MIN_RATIO || ratio > MAX_RATIO) return@mapNotNull null
                Session(
                    date = entry.date,
                    deltaSoc = delta,
                    wallKwh = evaluated.energyUsed,
                    capacityKwh = capacity,
                    sohPercent = ratio * 100.0,
                    entryId = entry.id,
                )
            }
            .sortedBy { it.date }

        val rangeRetention = calculateRangeRetention(vehicle, rated, allTime)

        if (sessions.isEmpty()) {
            val why = if (voltageOnly > 0) {
                "$voltageOnly voltage-only charge${if (voltageOnly == 1) "" else "s"} cannot measure capacity: " +
                    "voltage and OCV indicate state of charge, not how many kWh the pack still holds. " +
                    "Log metered kWh with dashboard Battery % before/after on a wide charge."
            } else {
                "No wide metered charge has both dashboard Battery % values yet. " +
                    "Log wall kWh plus Battery % before and after (at least ${MIN_WIDE_DELTA.toInt()} points apart)."
            }
            return Estimate(
                vehicleId = vehicle.id,
                sohPercent = null,
                confidence = Confidence.INSUFFICIENT,
                sessionsUsed = 0,
                capacityKwh = null,
                ratedCapacityKwh = rated,
                spreadPercentagePoints = null,
                lastCalibratedAt = lastCalibrated,
                rangeRetentionPercent = rangeRetention,
                voltageOnlySessions = voltageOnly,
                explanation = why,
                basisLabel = "Estimated · insufficient data",
            )
        }

        val sorted = sessions.map { it.capacityKwh }.sorted()
        val median = if (sorted.size % 2 == 0) {
            (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        } else {
            sorted[sorted.size / 2]
        }
        val soh = median / rated * 100.0
        val spread = (sorted.last() - sorted.first()) / rated * 100.0

        val confidence = when {
            soh !in MIN_SOH..MAX_SOH -> Confidence.INSUFFICIENT
            spread > 25.0 -> Confidence.INSUFFICIENT
            sessions.size >= 5 && spread <= 6.0 -> Confidence.HIGH
            sessions.size >= 3 && spread <= 12.0 -> Confidence.MEDIUM
            else -> Confidence.LOW
        }

        val explanation = when (confidence) {
            Confidence.INSUFFICIENT -> if (soh !in MIN_SOH..MAX_SOH) {
                "The capacity estimates fall outside a plausible range for this pack. Check the rated capacity, " +
                    "metered kWh and Battery % values rather than trusting a health percentage."
            } else {
                "Capacity estimates from ${sessions.size} charge${if (sessions.size == 1) "" else "s"} disagree by " +
                    "${fmt1(spread)} points. Log more wide metered charges before relying on a health figure."
            }
            Confidence.HIGH ->
                "${sessions.size} wide metered charges agree within ${fmt1(spread)} points. " +
                    "Still an estimate: charger loss, temperature and taper affect the result."
            Confidence.MEDIUM ->
                "${sessions.size} wide metered charges agree within ${fmt1(spread)} points. " +
                    "More charges would tighten the estimate."
            Confidence.LOW ->
                "Based on ${sessions.size} wide metered charge${if (sessions.size == 1) "" else "s"} " +
                    "(spread ${fmt1(spread)} points). Low confidence — treat it as a rough indication only."
        }

        return Estimate(
            vehicleId = vehicle.id,
            sohPercent = if (confidence == Confidence.INSUFFICIENT) null else soh,
            confidence = confidence,
            sessionsUsed = sessions.size,
            capacityKwh = if (confidence == Confidence.INSUFFICIENT) null else median,
            ratedCapacityKwh = rated,
            spreadPercentagePoints = spread,
            lastCalibratedAt = lastCalibrated,
            rangeRetentionPercent = rangeRetention,
            voltageOnlySessions = voltageOnly,
            explanation = explanation,
            basisLabel = if (confidence == Confidence.INSUFFICIENT) {
                "Estimated · insufficient data"
            } else {
                "Estimated · metered wide charges"
            },
        )
    }

    private fun calculateRangeRetention(
        vehicle: Vehicle,
        ratedCapacity: Double,
        allTime: VehicleAllTimeStats?,
    ): Double? {
        val ratedRange = VehicleSpecs.ratedElectricRangeKm(vehicle)?.takeIf { it > 0 } ?: return null
        val ratedKmPerKwh = ratedRange / ratedCapacity
        val actualKmPerCharge = allTime?.kmPerChargeUsed?.takeIf { it > 0 } ?: return null
        val actualKmPerKwh = actualKmPerCharge / ratedCapacity
        if (ratedKmPerKwh <= 0) return null
        return min(150.0, max(0.0, actualKmPerKwh / ratedKmPerKwh * 100.0))
    }

    /** Human label for the confidence chip. */
    fun confidenceLabel(confidence: Confidence): String = when (confidence) {
        Confidence.HIGH -> "High confidence"
        Confidence.MEDIUM -> "Medium confidence"
        Confidence.LOW -> "Low confidence"
        Confidence.INSUFFICIENT -> "Insufficient data"
    }

    fun confidenceDetail(confidence: Confidence): String = when (confidence) {
        Confidence.HIGH -> "Several wide, consistent metered charges agree."
        Confidence.MEDIUM -> "Enough wide metered charges, with moderate scatter."
        Confidence.LOW -> "A rough indication from limited metered data."
        Confidence.INSUFFICIENT -> "Not enough defensible data for a percentage."
    }

    private fun fmt1(v: Double): String = "%.1f".format(java.util.Locale.US, v)
}
