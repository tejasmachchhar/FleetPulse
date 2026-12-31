package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.BatteryReplacement
import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.DEFAULT_BATTERY_GENERATION
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import java.time.LocalDate

/**
 * Milestone 8 battery generation helpers.
 *
 * Generations are additive: legacy vehicles, logs and calibration curves are
 * generation 1. A replacement record starts the next generation and resets the
 * active calibration baseline without rewriting any earlier history.
 */
object BatteryGenerations {
    fun normalize(generation: Int?): Int =
        if (generation == null || generation < DEFAULT_BATTERY_GENERATION) {
            DEFAULT_BATTERY_GENERATION
        } else {
            generation
        }

    fun activeGeneration(vehicle: Vehicle): Int = normalize(vehicle.currentBatteryGeneration)

    fun activeGeneration(vehicle: Vehicle, replacements: List<BatteryReplacement>): Int =
        maxOf(
            activeGeneration(vehicle),
            replacements.filter { it.vehicleId == vehicle.id }.maxOfOrNull { it.generation } ?: 1,
        )

    fun label(generation: Int): String =
        if (generation <= DEFAULT_BATTERY_GENERATION) "Original battery (Gen 1)" else "Battery Gen $generation"

    fun shortLabel(generation: Int): String =
        if (generation <= DEFAULT_BATTERY_GENERATION) "Gen 1 · original" else "Gen $generation"

    fun replacementHistory(
        replacements: List<BatteryReplacement>,
        vehicleId: String,
    ): List<BatteryReplacement> = replacements
        .filter { it.vehicleId == vehicleId }
        .sortedWith(compareByDescending<BatteryReplacement> { it.generation }.thenByDescending { it.replacedOn })

    fun activePoints(
        calibration: List<CalibrationPoint>,
        vehicleId: String,
        generation: Int,
    ): List<CalibrationPoint> = calibration
        .filter {
            it.vehicleId == vehicleId &&
                normalize(it.batteryGeneration) == generation &&
                it.voltage.isFinite()
        }
        .sortedWith(compareBy<CalibrationPoint> { it.voltage }.thenBy { it.id })

    fun allGenerations(
        vehicle: Vehicle,
        calibration: List<CalibrationPoint>,
        usage: List<UsageEntry>,
        replacements: List<BatteryReplacement>,
    ): List<Int> {
        val gens = sortedSetOf(activeGeneration(vehicle, replacements))
        calibration.filter { it.vehicleId == vehicle.id }.forEach { gens.add(normalize(it.batteryGeneration)) }
        usage.filter { it.vehicleId == vehicle.id }.forEach { gens.add(normalize(it.batteryGeneration)) }
        replacements.filter { it.vehicleId == vehicle.id }.forEach { gens.add(normalize(it.generation)) }
        return gens.sorted().toList()
    }

    /**
     * Capacity to use when evaluating a historical entry. The active/current
     * battery uses the vehicle's current capacity; earlier generations use the
     * replacement record's recorded previous capacity when available, falling
     * back to the current vehicle capacity for legacy data.
     */
    fun capacityForGeneration(
        vehicle: Vehicle,
        generation: Int,
        replacements: List<BatteryReplacement>,
    ): Double? {
        val active = activeGeneration(vehicle, replacements)
        if (generation >= active) return vehicle.batteryCapacity
        val next = replacements
            .filter { it.vehicleId == vehicle.id && normalize(it.generation) > generation }
            .minByOrNull { it.generation }
        return next?.previousCapacityKwh?.takeIf { it > 0.0 } ?: vehicle.batteryCapacity
    }

    fun observationsForGeneration(
        usageEntries: List<UsageEntry>,
        vehicleId: String,
        generation: Int,
    ): List<UsageEntry> = usageEntries.filter {
        it.vehicleId == vehicleId && normalize(it.batteryGeneration) == generation
    }

    /** Validates a replacement record independent of database state. */
    fun validateReplacement(replacement: BatteryReplacement): String? {
        if (replacement.vehicleId.isBlank()) return "Choose a vehicle."
        if (runCatching { LocalDate.parse(replacement.replacedOn) }.isFailure) {
            return "Replacement date must be a valid date."
        }
        if (replacement.generation < 2) return "A replacement must start a battery generation after Gen 1."
        replacement.odometer?.let {
            if (!it.isFinite() || it < 0.0) return "Odometer must be a non-negative number."
        }
        replacement.previousCapacityKwh?.let {
            if (!it.isFinite() || it < 0.0) return "Previous capacity must be a non-negative number."
        }
        replacement.newCapacityKwh?.let {
            if (!it.isFinite() || it <= 0.0) return "New battery capacity must be greater than zero."
        }
        replacement.costInr?.let {
            if (!it.isFinite() || it < 0.0) return "Replacement cost must be non-negative."
        }
        replacement.baselineFullChargeVoltage?.let {
            if (!it.isFinite() || it <= 0.0) return "Baseline full-charge voltage must be greater than zero."
        }
        if (replacement.notes.length > 2000) return "Notes must be 2000 characters or fewer."
        return null
    }
}
