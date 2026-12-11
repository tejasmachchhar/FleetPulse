package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.Vehicle
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Expected next refuel or charge date.
 *
 * The estimate mixes three honest inputs:
 *
 * 1. **Average daily distance** from the last 60 days of eligible readings.
 *    Fewer than three readings, less than 50 km, a span under two weeks, a
 *    stale log or under 1 km/day all return "unavailable" instead of a date.
 * 2. **Remaining range.** EV: latest dashboard SoC × verified km per full
 *    charge (rated range when no verified charge exists, clearly labelled).
 *    ICE: tank capacity minus fuel consumed since the last full tank, plus
 *    eligible litres added since then, clamped to the tank. No fuel-level
 *    sensor is assumed.
 * 3. **Usage regularity.** A high day-to-day coefficient of variation widens
 *    the answer into a rough range; a long horizon is never shown as a precise
 *    date.
 *
 * EV and ICE paths are separate and never share a formula. Everything is
 * recomputed from the current usage log, so adding a valid entry updates the
 * card on the next Room emission.
 */
object NextEventPrediction {

    enum class Kind { CHARGE, REFUEL }

    enum class Status { RELIABLE, ROUGH, UNAVAILABLE }

    data class Prediction(
        val kind: Kind,
        val status: Status,
        val days: Int?,
        val earliestDays: Int?,
        val latestDays: Int?,
        val date: LocalDate?,
        val remainingRangeKm: Double?,
        val avgDailyKm: Double?,
        val basis: String,
        val detail: String,
    ) {
        val available: Boolean get() = status != Status.UNAVAILABLE
    }

    fun predict(
        vehicle: Vehicle,
        allTime: VehicleAllTimeStats?,
        usage: List<EvaluatedUsage>,
        today: LocalDate = LocalDate.now(),
    ): Prediction {
        val kind = if (vehicle.energySource == SOURCE_ELECTRICITY) Kind.CHARGE else Kind.REFUEL
        if (vehicle.isOperatingHoursBasis) {
            return unavailable(kind, "This vehicle is tracked in operating hours, so a distance-based refuel date is not meaningful.")
        }

        val windowStart = today.minusDays(59)
        val readings = usage
            .filter { it.entry.vehicleId == vehicle.id && it.status != "ERROR" && it.mileageDistance > 0 }
            .filter { runCatching { LocalDate.parse(it.entry.date) }.getOrNull()?.let { d -> !d.isBefore(windowStart) && !d.isAfter(today) } == true }
            .sortedWith(compareBy({ it.entry.date }, { it.entry.createdAt }))

        if (readings.size < 3) {
            return unavailable(kind, "Needs at least 3 recent distance readings; ${readings.size} available in the last 60 days.")
        }
        val dates = readings.mapNotNull { runCatching { LocalDate.parse(it.entry.date) }.getOrNull() }
        val first = dates.first()
        val last = dates.last()
        val total = readings.sumOf { it.mileageDistance }
        val span = ChronoUnit.DAYS.between(first, last)
        if (span < 14) return unavailable(kind, "The readings span less than two weeks, which is too short for a stable daily average.")
        if (total < 50.0) return unavailable(kind, "Less than 50 km of recent distance. A refuel date would be noise.")
        val daysSinceLast = ChronoUnit.DAYS.between(last, today)
        if (daysSinceLast > 21) {
            return unavailable(kind, "The last usable reading is ${daysSinceLast} days old. Log a new reading to refresh the estimate.")
        }
        val avgDaily = total / span
        if (avgDaily < 1.0) return unavailable(kind, "Recent usage is under 1 km/day, so no reliable date can be projected.")

        val irregular = coefficientOfVariation(readings)?.let { it > 0.9 } ?: false
        val range = when (kind) {
            Kind.CHARGE -> evRemainingRange(vehicle, allTime, usage)
            Kind.REFUEL -> iceRemainingRange(vehicle, allTime, usage, today)
        } ?: return unavailable(
            kind,
            if (kind == Kind.CHARGE) {
                "No recent dashboard Battery % reading. Log a charge with a battery percentage."
            } else {
                "Needs a full-tank reading plus tank capacity and an efficiency figure."
            },
        )

        val days = range.remainingKm / avgDaily
        val rounded = days.roundToInt().coerceAtLeast(0)
        val rough = irregular || range.usedRatedEfficiency || days > 60 || range.estimatedLevel
        val detail = buildString {
            append("Based on ${fmt1(avgDaily)} km/day over the last 60 days ")
            append("(${fmt1(total)} km, ${readings.size} readings). ")
            append(range.basis)
            if (irregular) append(" Usage is irregular, so the date is a wide estimate.")
            if (range.usedRatedEfficiency) append(" Efficiency is the rated figure because no verified stretch exists.")
        }

        if (days > 60) {
            return Prediction(
                kind = kind,
                status = Status.ROUGH,
                days = null,
                earliestDays = null,
                latestDays = null,
                date = null,
                remainingRangeKm = range.remainingKm,
                avgDailyKm = avgDaily,
                basis = "More than two months at current usage",
                detail = detail + " No precise date is shown beyond 60 days.",
            )
        }

        val buffer = max(1, (days * 0.35).roundToInt())
        return Prediction(
            kind = kind,
            status = if (rough) Status.ROUGH else Status.RELIABLE,
            days = rounded,
            earliestDays = if (rough) (rounded - buffer).coerceAtLeast(0) else rounded,
            latestDays = if (rough) rounded + buffer else rounded,
            date = if (rough) null else today.plusDays(rounded.toLong()),
            remainingRangeKm = range.remainingKm,
            avgDailyKm = avgDaily,
            basis = if (rough) "Rough estimate" else "Reliable estimate",
            detail = detail,
        )
    }

    private data class Remaining(
        val remainingKm: Double,
        val basis: String,
        val usedRatedEfficiency: Boolean,
        val estimatedLevel: Boolean,
    )

    private fun evRemainingRange(
        vehicle: Vehicle,
        allTime: VehicleAllTimeStats?,
        usage: List<EvaluatedUsage>,
    ): Remaining? {
        val latestSoc = usage
            .filter { it.entry.vehicleId == vehicle.id && it.status != "ERROR" && it.pctAfter != null }
            .maxWithOrNull(compareBy({ it.entry.date }, { it.entry.createdAt }))
            ?: return null
        val soc = latestSoc.pctAfter!!.coerceIn(0.0, 100.0)
        val actualKmPerCharge = allTime?.kmPerChargeUsed?.takeIf { it > 0 }
        val rated = VehicleSpecs.ratedElectricRangeKm(vehicle)?.takeIf { it > 0 }
        val perCharge = actualKmPerCharge ?: rated ?: return null
        val basis = if (actualKmPerCharge != null) {
            "Remaining range: ${fmt1(perCharge)} km per full charge (${allTime?.kmPerChargeSource ?: "actual"}) × ${fmt0(soc)}% state of charge."
        } else {
            "Remaining range uses the rated ${fmt1(perCharge)} km per full charge × ${fmt0(soc)}% state of charge."
        }
        return Remaining(
            remainingKm = perCharge * soc / 100.0,
            basis = basis,
            usedRatedEfficiency = actualKmPerCharge == null,
            estimatedLevel = false,
        )
    }

    private fun iceRemainingRange(
        vehicle: Vehicle,
        allTime: VehicleAllTimeStats?,
        usage: List<EvaluatedUsage>,
        today: LocalDate,
    ): Remaining? {
        val tank = VehicleSpecs.tankLiters(vehicle)?.takeIf { it > 0 } ?: return null
        val actual = allTime?.allTimeAvgKmPerCharge?.takeIf { it > 0 }
        val rated = VehicleSpecs.ratedKmL(vehicle)?.takeIf { it > 0 }
        val kmPerLiter = actual ?: rated ?: return null
        val lastFull = usage
            .filter {
                it.entry.vehicleId == vehicle.id &&
                    it.status != "ERROR" &&
                    it.entry.fillType == FILL_FULL_TANK &&
                    it.entry.odometer != null &&
                    runCatching { LocalDate.parse(it.entry.date) }.getOrNull()?.isAfter(today) != true
            }
            .maxWithOrNull(compareBy({ it.entry.date }, { it.entry.createdAt }))
            ?: return null
        val current = allTime?.currentOdometer ?: return null
        val distance = current - lastFull.entry.odometer!!
        if (distance < 0) return null

        val added = usage
            .filter {
                it.entry.vehicleId == vehicle.id &&
                    it.status != "ERROR" &&
                    it.entry.includeInMileage &&
                    it.entry.id != lastFull.entry.id &&
                    it.entry.date > lastFull.entry.date &&
                    it.energyUsed > 0
            }
            .sumOf { it.energyUsed }
        val consumed = distance / kmPerLiter
        val remainingFuel = (tank - consumed + added).coerceIn(0.0, tank)
        val basis = "Estimated fuel: ${fmt1(tank)} L tank − ${fmt1(consumed)} L used since the last full tank" +
            (if (added > 0) " + ${fmt1(added)} L added in partial refills" else "") +
            " = ${fmt1(remainingFuel)} L × ${fmt1(kmPerLiter)} km/L."
        return Remaining(
            remainingKm = remainingFuel * kmPerLiter,
            basis = basis,
            usedRatedEfficiency = actual == null,
            estimatedLevel = true,
        )
    }

    private fun coefficientOfVariation(readings: List<EvaluatedUsage>): Double? {
        val rates = mutableListOf<Double>()
        for (i in 1 until readings.size) {
            val prev = runCatching { LocalDate.parse(readings[i - 1].entry.date) }.getOrNull() ?: continue
            val cur = runCatching { LocalDate.parse(readings[i].entry.date) }.getOrNull() ?: continue
            val gap = ChronoUnit.DAYS.between(prev, cur)
            if (gap <= 0) continue
            rates += readings[i].mileageDistance / gap
        }
        if (rates.size < 2) return null
        val mean = rates.average()
        if (mean <= 0) return null
        val variance = rates.sumOf { (it - mean) * (it - mean) } / rates.size
        return sqrt(variance) / mean
    }

    private fun unavailable(kind: Kind, reason: String) = Prediction(
        kind = kind,
        status = Status.UNAVAILABLE,
        days = null,
        earliestDays = null,
        latestDays = null,
        date = null,
        remainingRangeKm = null,
        avgDailyKm = null,
        basis = "Not enough reliable data",
        detail = reason,
    )

    private fun fmt1(v: Double): String = "%.1f".format(java.util.Locale.US, v)
    private fun fmt0(v: Double): String = "%.0f".format(java.util.Locale.US, v)
}
