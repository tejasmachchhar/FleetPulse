package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/**
 * Ageing-aware upper-voltage calibration assistance.
 *
 * Confirmed Full Charge entries are authoritative at 100% state of charge; a
 * voltage recorded after a confirmed full charge is an observation, not an
 * automatic calibration change. This pure domain helper:
 *
 *  - analyses non-sample confirmed full-charge observations recorded since the
 *    vehicle's last calibration update;
 *  - requires at least two consistent lower observations before suggesting a
 *    lower 100% calibration voltage;
 *  - builds a replacement curve that preserves every lower/middle point and
 *    changes only the 100% point;
 *  - rejects duplicate, non-monotonic or conflicting curves with an explicit
 *    explanation instead of silently altering other points.
 *
 * Nothing here writes to the database or changes calibration automatically; the
 * user must explicitly confirm an update before the repository replaces it
 * through the transactional `replaceCalibration` path.
 */
object AdaptiveCalibration {

    const val MIN_CONSISTENT_OBSERVATIONS = 2
    const val CONSISTENCY_TOLERANCE_VOLTS = 0.3

    private const val EPS = 1e-9

    data class Observation(
        val entryId: String,
        val voltage: Double,
        val date: String,
        val createdAt: Long,
    )

    data class Status(
        /** Top voltage currently configured for this vehicle, when a curve exists. */
        val currentConfiguredFullVoltage: Double?,
        /** Baseline 100% reference before adaptive updates (or current top when absent). */
        val originalReferenceFullVoltage: Double?,
        /** Latest confirmed full-charge voltage observation, from logs or vehicle metadata. */
        val lastObservedFullChargeVoltage: Double?,
        val lastObservedFullChargeAt: Long?,
        val lastCalibrationUpdatedAt: Long?,
        val calibrationRevision: Int,
        /** Lower full-charge observations recorded after the last calibration update. */
        val recentObservations: List<Observation>,
        val recommendedVoltage: Double?,
        val adjustmentRecommended: Boolean,
        val recommendationReason: String,
        val conflict: String?,
        val replacementPoints: List<CalibrationPoint>?,
        val noCurve: Boolean = false,
    )

    sealed interface CurveUpdate {
        data class Ready(
            val points: List<CalibrationPoint>,
            val newFullVoltage: Double,
        ) : CurveUpdate

        data class Conflict(val message: String) : CurveUpdate
    }

    data class CalibrationMetadata(
        val originalFullChargeVoltage: Double?,
        val calibrationRevision: Int,
        val calibrationUpdatedAt: Long,
    )

    /** Top (configured 100% reference) voltage of the vehicle's curve, if any. */
    fun currentFullVoltage(
        vehicleId: String,
        calibration: List<CalibrationPoint>,
        batteryGeneration: Int? = null,
    ): Double? = pointsFor(vehicleId, calibration, batteryGeneration).lastOrNull()?.voltage

    /**
     * True only for a finite positive observed voltage strictly below the
     * vehicle's configured top calibration voltage. Used by the entry form to
     * show the contextual lower-full-charge-voltage message without blocking
     * the save.
     */
    fun isBelowFullReference(
        vehicleId: String,
        observedVoltage: Double?,
        calibration: List<CalibrationPoint>,
        batteryGeneration: Int? = null,
    ): Boolean {
        if (observedVoltage == null || !observedVoltage.isFinite() || observedVoltage <= 0.0) return false
        val configured = currentFullVoltage(vehicleId, calibration, batteryGeneration) ?: return false
        return observedVoltage < configured - EPS
    }

    fun analyze(
        vehicle: Vehicle,
        calibration: List<CalibrationPoint>,
        usageEntries: List<UsageEntry>,
        batteryGeneration: Int = BatteryGenerations.activeGeneration(vehicle),
    ): Status {
        val generation = BatteryGenerations.normalize(batteryGeneration)
        val points = pointsFor(vehicle.id, calibration, generation)
        val configured = points.lastOrNull()?.voltage
        val original = if (generation == BatteryGenerations.activeGeneration(vehicle)) {
            vehicle.originalFullChargeVoltage ?: configured
        } else {
            configured
        }

        val allObservations = usageEntries
            .asSequence()
            .filter {
                it.vehicleId == vehicle.id &&
                    BatteryGenerations.normalize(it.batteryGeneration) == generation &&
                    !it.isSample &&
                    it.fillType == FILL_FULL_CHARGE
            }
            .mapNotNull { entry ->
                val voltage = entry.voltsAfter ?: return@mapNotNull null
                if (!voltage.isFinite() || voltage <= 0.0) return@mapNotNull null
                Observation(
                    entryId = entry.id,
                    voltage = voltage,
                    date = entry.date,
                    createdAt = entry.createdAt,
                )
            }
            .sortedWith(
                compareBy<Observation> { it.createdAt }
                    .thenBy { it.date }
                    .thenBy { it.entryId },
            )
            .toList()

        val latest = allObservations.lastOrNull()
        val useVehicleObservation = generation == BatteryGenerations.activeGeneration(vehicle)
        val lastObservedVoltage = latest?.voltage
            ?: vehicle.lastObservedFullChargeVoltage.takeIf { useVehicleObservation }
        val lastObservedAt = latest
            ?.let { it.createdAt.takeIf { at -> at > 0L } ?: vehicle.lastObservedFullChargeAt }
            ?: vehicle.lastObservedFullChargeAt.takeIf { useVehicleObservation }

        if (configured == null) {
            return Status(
                currentConfiguredFullVoltage = null,
                originalReferenceFullVoltage = original,
                lastObservedFullChargeVoltage = lastObservedVoltage,
                lastObservedFullChargeAt = lastObservedAt,
                lastCalibrationUpdatedAt = vehicle.calibrationUpdatedAt,
                calibrationRevision = vehicle.calibrationRevision,
                recentObservations = emptyList(),
                recommendedVoltage = null,
                adjustmentRecommended = false,
                recommendationReason = "No calibration curve is configured for this vehicle.",
                conflict = null,
                replacementPoints = null,
                noCurve = true,
            )
        }

        // Observations at or before the last calibration change belong to the
        // previous reference and must not immediately re-trigger a suggestion.
        val cutoff = vehicle.calibrationUpdatedAt
        val sinceCalibration = allObservations.filter { cutoff == null || it.createdAt > cutoff }
        val lower = sinceCalibration.filter { it.voltage < configured - EPS }

        fun baseStatus(
            reason: String,
            recommended: Double? = null,
            recommendedPoints: List<CalibrationPoint>? = null,
            conflict: String? = null,
        ) = Status(
            currentConfiguredFullVoltage = configured,
            originalReferenceFullVoltage = original,
            lastObservedFullChargeVoltage = lastObservedVoltage,
            lastObservedFullChargeAt = lastObservedAt,
            lastCalibrationUpdatedAt = vehicle.calibrationUpdatedAt,
            calibrationRevision = vehicle.calibrationRevision,
            recentObservations = lower,
            recommendedVoltage = recommended,
            adjustmentRecommended = recommended != null && recommendedPoints != null,
            recommendationReason = reason,
            conflict = conflict,
            replacementPoints = recommendedPoints,
            noCurve = false,
        )

        if (lower.isEmpty()) {
            return baseStatus(
                "No lower full-charge observations recorded since the current calibration.",
            )
        }
        if (lower.size < MIN_CONSISTENT_OBSERVATIONS) {
            return baseStatus(
                "Only ${lower.size} lower full-charge observation recorded; at least " +
                    "$MIN_CONSISTENT_OBSERVATIONS consistent observations are needed before " +
                    "an adaptive update is suggested.",
            )
        }

        val maxVoltage = lower.maxOf { it.voltage }
        val minVoltage = lower.minOf { it.voltage }
        if (maxVoltage - minVoltage > CONSISTENCY_TOLERANCE_VOLTS + EPS) {
            return baseStatus(
                "Recent lower full-charge observations differ by ${fmt1(maxVoltage - minVoltage)} V " +
                    "(more than the ${fmt1(CONSISTENCY_TOLERANCE_VOLTS)} V consistency tolerance); " +
                    "no adaptive update is suggested.",
            )
        }

        val suggested = floorToTenth(maxVoltage)
        return when (val update = buildUpdatedCurve(vehicle.id, points, suggested, generation)) {
            is CurveUpdate.Conflict -> baseStatus(
                reason = "Recent lower full-charge observations cannot be applied to the " +
                    "current curve without changing its other points.",
                conflict = update.message,
            )
            is CurveUpdate.Ready -> baseStatus(
                reason = "Based on ${lower.size} consistent lower full-charge observations since " +
                    "the last calibration update; suggested 100% voltage is ${fmt1(suggested)} V.",
                recommended = suggested,
                recommendedPoints = update.points,
            )
        }
    }

    /**
     * Builds a replacement curve for an explicitly confirmed adaptive update.
     * Lower and middle points are kept byte-for-byte (same ids/values/notes);
     * only the 100% point is moved to [newFullVoltage].
     */
    fun buildUpdatedCurve(
        vehicleId: String,
        calibration: List<CalibrationPoint>,
        newFullVoltage: Double,
        batteryGeneration: Int? = null,
    ): CurveUpdate {
        if (!newFullVoltage.isFinite() || newFullVoltage <= 0.0) {
            return CurveUpdate.Conflict("The proposed full-charge voltage must be a positive number.")
        }
        val points = pointsFor(vehicleId, calibration, batteryGeneration)
        if (points.isEmpty()) {
            return CurveUpdate.Conflict("No calibration curve is configured for this vehicle.")
        }
        validateCurve(points)?.let { return CurveUpdate.Conflict(it) }
        val top = points.last()
        if (abs(top.percent - 100.0) > 1e-6) {
            return CurveUpdate.Conflict(
                "The highest-voltage calibration point is ${fmtNum(top.percent)}%, not 100%; " +
                    "fix the curve manually before applying an adaptive update.",
            )
        }
        if (newFullVoltage >= top.voltage - EPS) {
            return CurveUpdate.Conflict(
                "The proposed 100% voltage (${fmt1(newFullVoltage)} V) is not lower than the " +
                    "current 100% reference (${fmt1(top.voltage)} V).",
            )
        }
        val previous = points.dropLast(1).lastOrNull()
        if (previous != null && newFullVoltage <= previous.voltage + EPS) {
            return CurveUpdate.Conflict(
                "The observed full-charge voltage (${fmt1(newFullVoltage)} V) is not above the " +
                    "existing ${fmtNum(previous.percent)}% calibration point at " +
                    "${fmt1(previous.voltage)} V. Lower/middle calibration points need an " +
                    "explicit manual recalibration first.",
            )
        }
        val replacement = points.dropLast(1) + top.copy(
            voltage = newFullVoltage,
            percent = 100.0,
            isSample = false,
        )
        validateCurve(replacement)?.let { return CurveUpdate.Conflict(it) }
        return CurveUpdate.Ready(replacement, newFullVoltage)
    }

    /**
     * Computes the vehicle metadata change for any explicit calibration edit.
     * Manual changes reset the original reference to the new top point;
     * adaptive updates preserve the original reference and increment the
     * revision.
     */
    fun metadataAfterCalibrationChange(
        vehicle: Vehicle,
        newPoints: List<CalibrationPoint>,
        changedAt: Long,
        adaptive: Boolean,
        previousFullVoltage: Double? = null,
        batteryGeneration: Int = BatteryGenerations.activeGeneration(vehicle),
    ): CalibrationMetadata {
        val newTop = pointsFor(vehicle.id, newPoints, batteryGeneration).lastOrNull()?.voltage
        val topChanged = previousFullVoltage == null || newTop == null ||
            abs(newTop - previousFullVoltage) > EPS
        val original = when {
            adaptive -> vehicle.originalFullChargeVoltage ?: previousFullVoltage ?: newTop
            topChanged -> newTop
            else -> vehicle.originalFullChargeVoltage ?: newTop
        }
        return CalibrationMetadata(
            originalFullChargeVoltage = original,
            calibrationRevision = vehicle.calibrationRevision + 1,
            calibrationUpdatedAt = changedAt,
        )
    }

    private fun pointsFor(
        vehicleId: String,
        calibration: List<CalibrationPoint>,
        batteryGeneration: Int? = null,
    ): List<CalibrationPoint> =
        calibration
            .filter {
                it.vehicleId == vehicleId &&
                    it.voltage.isFinite() &&
                    (batteryGeneration == null ||
                        BatteryGenerations.normalize(it.batteryGeneration) ==
                        BatteryGenerations.normalize(batteryGeneration))
            }
            .sortedWith(compareBy<CalibrationPoint> { it.voltage }.thenBy { it.id })

    /** Mirrors the engine's calibration quality rules: unique rising voltage and rising %. */
    private fun validateCurve(points: List<CalibrationPoint>): String? {
        for (i in points.indices) {
            val point = points[i]
            if (!point.percent.isFinite() || point.percent < 0.0 || point.percent > 100.0) {
                return "Calibration point at ${fmt1(point.voltage)} V has an invalid battery percentage."
            }
            if (point.voltage <= 0.0) {
                return "Calibration point voltage must be positive."
            }
            if (i > 0) {
                val previous = points[i - 1]
                if (point.voltage <= previous.voltage + EPS) {
                    return "The calibration curve has duplicate voltages at ${fmt1(point.voltage)} V; " +
                        "fix the curve manually before applying an adaptive update."
                }
                if (point.percent <= previous.percent + EPS) {
                    return "The calibration curve's battery % does not rise with voltage between " +
                        "${fmt1(previous.voltage)} V and ${fmt1(point.voltage)} V; " +
                        "fix the curve manually before applying an adaptive update."
                }
            }
        }
        return null
    }

    private fun floorToTenth(value: Double): Double = floor(value * 10.0 + EPS) / 10.0

    private fun fmt1(value: Double): String = String.format(Locale.US, "%.1f", value)

    private fun fmtNum(value: Double): String =
        if (value == floor(value)) value.toLong().toString() else String.format(Locale.US, "%.1f", value)
}
