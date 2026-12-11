package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.Vehicle

/**
 * Compares actual verified efficiency with the rated figure in the vehicle's
 * reference record.
 *
 * This is deliberately a *hint to inspect the vehicle*, not a maintenance
 * diagnosis. Rated mileage is an ideal-condition reference; traffic, load,
 * tyre pressure, terrain and riding style routinely move real mileage by
 * 10–15%, and short-stop urban use can move it further. The alert therefore
 * needs the last three verified stretches to average below the configured
 * shortfall *and* the most recent stretch to be low, so a single bad tank or
 * a noisy odometer cannot trigger it. It never fires on provisional
 * (non-verified) data.
 */
object EfficiencyAlert {

    /** Verified stretches required before an alert is even considered. */
    const val MIN_VERIFIED_STRETCHES = 3

    data class Result(
        val vehicleId: String,
        val triggered: Boolean,
        val actualEfficiency: Double?,
        val ratedEfficiency: Double?,
        val shortfallPercent: Double?,
        val thresholdPercent: Double,
        val recordsUsed: Int,
        /** Unit of the two efficiency figures: `km/L` or `km/kWh`. */
        val unit: String,
        val basis: String,
        val message: String,
        val canEvaluate: Boolean,
    )

    fun evaluate(
        vehicle: Vehicle,
        evaluatedUsage: List<EvaluatedUsage>,
        settings: SettingsEntity,
    ): Result {
        val unit = if (vehicle.isElectric) "km/kWh" else "km/L"
        val rated = ratedEfficiency(vehicle)
        val stretches = evaluatedUsage
            .filter { it.entry.vehicleId == vehicle.id && it.isValidForAverage && it.stretchEfficiency != null }
            .sortedBy { it.entry.date }
        val last = stretches.takeLast(MIN_VERIFIED_STRETCHES)
        val actual = if (last.size >= MIN_VERIFIED_STRETCHES) {
            last.sumOf { it.stretchEfficiency!! } / last.size
        } else {
            null
        }
        val threshold = settings.lowEfficiencyWarningPct.takeIf { it > 0 } ?: 20.0

        if (rated == null) {
            return Result(
                vehicleId = vehicle.id,
                triggered = false,
                actualEfficiency = actual,
                ratedEfficiency = null,
                shortfallPercent = null,
                thresholdPercent = threshold,
                recordsUsed = last.size,
                unit = unit,
                basis = "No rated efficiency",
                message = "This vehicle has no rated mileage in its reference record, so no comparison is made.",
                canEvaluate = false,
            )
        }
        if (last.size < MIN_VERIFIED_STRETCHES || actual == null) {
            return Result(
                vehicleId = vehicle.id,
                triggered = false,
                actualEfficiency = actual,
                ratedEfficiency = rated,
                shortfallPercent = null,
                thresholdPercent = threshold,
                recordsUsed = last.size,
                unit = unit,
                basis = "Insufficient verified stretches",
                message = "Needs $MIN_VERIFIED_STRETCHES verified full-to-full stretches; " +
                    "${last.size} available. No warning is raised on partial data.",
                canEvaluate = false,
            )
        }

        val shortfall = (rated - actual) / rated * 100.0
        // Require the average and the most recent stretch to be low, so a
        // single recent dip (traffic, a soft tyre) does not alarm the user.
        val latest = last.last().stretchEfficiency!!
        val triggered = shortfall >= threshold && latest < rated * (1 - threshold / 100.0)

        val message = if (triggered) {
            "Verified mileage is ${fmt1(shortfall)}% below the rated ${fmt1(rated)} $unit " +
                "(last ${last.size}: ${fmt1(actual)} $unit). Rated mileage is an ideal-condition reference; " +
                "real-world mileage varies with load, terrain, traffic and riding style. " +
                "This is a reason to check tyre pressure, brakes, chain/drive, air filter and alignment — " +
                "not proof that a service is required."
        } else {
            if (shortfall <= 0) {
                "Verified mileage matches or beats the rated ${fmt1(rated)} $unit."
            } else {
                "Verified mileage is ${fmt1(shortfall)}% below the rated ${fmt1(rated)} $unit, " +
                    "within the ${fmt1(threshold)}% inspection threshold. No action needed."
            }
        }

        return Result(
            vehicleId = vehicle.id,
            triggered = triggered,
            actualEfficiency = actual,
            ratedEfficiency = rated,
            shortfallPercent = shortfall,
            thresholdPercent = threshold,
            recordsUsed = last.size,
            unit = unit,
            basis = "Last ${last.size} verified stretches",
            message = message,
            canEvaluate = true,
        )
    }

    private fun ratedEfficiency(vehicle: Vehicle): Double? {
        if (vehicle.isElectric) {
            val capacity = vehicle.batteryCapacity?.takeIf { it > 0 } ?: return null
            val range = VehicleSpecs.ratedElectricRangeKm(vehicle)?.takeIf { it > 0 } ?: return null
            return range / capacity
        }
        return VehicleSpecs.ratedKmL(vehicle)?.takeIf { it > 0 }
    }

    private fun fmt1(v: Double): String = "%.1f".format(java.util.Locale.US, v)
}
