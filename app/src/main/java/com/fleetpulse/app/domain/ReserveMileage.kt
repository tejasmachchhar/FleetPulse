package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.ReserveEvent
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.Vehicle
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Reserve-to-reserve mileage for liquid-fuel vehicles.
 *
 * Riders who always refuel when the gauge reaches reserve rarely complete a
 * literal full-to-full interval. Recording the odometer at reserve and the
 * refills in between gives a second, independent estimate:
 *
 *     reserve efficiency = (odometer at next reserve − odometer at reserve)
 *                          ÷ ∑ eligible litres added in that window
 *
 * Design rules that keep it honest:
 * - It is an *alternative* estimate and is always labelled that way.
 * - It never opens, closes or contributes to a full-to-full stretch, so the
 *   same fuel is never counted in both metrics.
 * - Only eligible refills (`includeInMileage`) are denominators, matching the
 *   full-to-full eligibility rule.
 * - Consecutive events use disjoint half-open date windows, so two reserve
 *   intervals can never share the same litres.
 * - Two events are the minimum; without a second reading the card explains
 *   what is missing instead of guessing.
 */
object ReserveMileage {

    enum class State {
        NOT_APPLICABLE,
        NEEDS_MORE_EVENTS,
        INSUFFICIENT_FUEL,
        AVAILABLE,
    }

    /** Minimum refills a reserve window needs before its ratio is shown. */
    const val MIN_FUEL_EVENTS = 1

    data class Interval(
        val from: ReserveEvent,
        val to: ReserveEvent,
        val distanceKm: Double,
        val fuelLiters: Double,
        val fuelCost: Double,
        val entriesUsed: Int,
        val efficiencyKmL: Double?,
        val valid: Boolean,
        val reason: String? = null,
    )

    data class Summary(
        val vehicleId: String,
        val state: State,
        val message: String,
        val events: List<ReserveEvent>,
        val intervals: List<Interval>,
        val efficiencyKmL: Double?,
        val distanceKm: Double,
        val fuelLiters: Double,
        val fuelCost: Double,
        val costPerKm: Double?,
        val latestEvent: ReserveEvent?,
    ) {
        val validIntervals: Int get() = intervals.count { it.valid }
        val hasEstimate: Boolean get() = state == State.AVAILABLE && efficiencyKmL != null
    }

    fun evaluate(
        vehicle: Vehicle,
        events: List<ReserveEvent>,
        evaluatedUsage: List<EvaluatedUsage>,
    ): Summary {
        val own = events
            .filter { it.vehicleId == vehicle.id }
            .sortedWith(compareBy({ it.date }, { it.createdAt }, { it.odometer }))
        val latest = own.lastOrNull()

        if (vehicle.energySource == SOURCE_ELECTRICITY) {
            return Summary(
                vehicleId = vehicle.id,
                state = State.NOT_APPLICABLE,
                message = "Reserve tracking applies to fuel vehicles. Use charge logs for this EV.",
                events = own,
                intervals = emptyList(),
                efficiencyKmL = null,
                distanceKm = 0.0,
                fuelLiters = 0.0,
                fuelCost = 0.0,
                costPerKm = null,
                latestEvent = latest,
            )
        }
        if (own.size < 2) {
            val message = if (own.isEmpty()) {
                "Record the odometer when this vehicle reaches reserve. Two readings are needed."
            } else {
                "One reserve reading recorded. Record the next one when the gauge reaches reserve again."
            }
            return Summary(
                vehicleId = vehicle.id,
                state = State.NEEDS_MORE_EVENTS,
                message = message,
                events = own,
                intervals = emptyList(),
                efficiencyKmL = null,
                distanceKm = 0.0,
                fuelLiters = 0.0,
                fuelCost = 0.0,
                costPerKm = null,
                latestEvent = latest,
            )
        }

        val fuelEntries = evaluatedUsage.filter {
            it.entry.vehicleId == vehicle.id &&
                it.status != "ERROR" &&
                it.entry.includeInMileage &&
                it.energyUsed > 0
        }
        val ratedKmL = VehicleSpecs.ratedKmL(vehicle)

        val intervals = own.zipWithNext().map { (from, to) ->
            val distance = to.odometer - from.odometer
            val window = fuelEntries.filter { it.entry.date > from.date && it.entry.date <= to.date }
            val fuel = window.sumOf { it.energyUsed }
            val cost = window.sumOf { it.totalCost }
            val reason = when {
                to.date <= from.date -> "The second reserve reading is not on a later date."
                distance <= 0 -> "The second odometer reading (${fmt1(to.odometer)} km) is not after the first."
                window.size < MIN_FUEL_EVENTS || fuel <= 0 ->
                    "No eligible refill was logged between these two reserve readings."
                ratedKmL != null && fuel > 0 && distance / fuel > ratedKmL * 3.0 ->
                    "Implausible distance for the fuel logged (more than 3× the rated km/L)."
                ratedKmL != null && fuel > 0 && distance / fuel < ratedKmL * 0.25 ->
                    "Implausible distance for the fuel logged (less than 25% of the rated km/L)."
                else -> null
            }
            val efficiency = if (reason == null) distance / fuel else null
            Interval(
                from = from,
                to = to,
                distanceKm = distance,
                fuelLiters = fuel,
                fuelCost = cost,
                entriesUsed = window.size,
                efficiencyKmL = efficiency,
                valid = efficiency != null,
                reason = reason,
            )
        }

        val valid = intervals.filter { it.valid }
        if (valid.isEmpty()) {
            return Summary(
                vehicleId = vehicle.id,
                state = State.INSUFFICIENT_FUEL,
                message = intervals.firstNotNullOfOrNull { it.reason }
                    ?: "The reserve readings do not yet make a complete interval.",
                events = own,
                intervals = intervals,
                efficiencyKmL = null,
                distanceKm = 0.0,
                fuelLiters = 0.0,
                fuelCost = 0.0,
                costPerKm = null,
                latestEvent = latest,
            )
        }

        val distance = valid.sumOf { it.distanceKm }
        val fuel = valid.sumOf { it.fuelLiters }
        val cost = valid.sumOf { it.fuelCost }
        return Summary(
            vehicleId = vehicle.id,
            state = State.AVAILABLE,
            message = "Alternative estimate from ${valid.size} reserve-to-reserve " +
                "interval${if (valid.size == 1) "" else "s"}. Not the same as verified full-to-full mileage.",
            events = own,
            intervals = intervals,
            efficiencyKmL = if (fuel > 0) distance / fuel else null,
            distanceKm = distance,
            fuelLiters = fuel,
            fuelCost = cost,
            costPerKm = if (distance > 0) cost / distance else null,
            latestEvent = latest,
        )
    }

    /** Age of the latest reserve reading, or null when there is none. */
    fun daysSinceLatest(summary: Summary, today: LocalDate): Long? =
        summary.latestEvent?.let {
            runCatching { ChronoUnit.DAYS.between(LocalDate.parse(it.date), today) }.getOrNull()
        }

    /** True when a reserve window looks stale enough to warrant a reminder. */
    fun isStale(summary: Summary, today: LocalDate, staleAfterDays: Long = 120): Boolean {
        val days = daysSinceLatest(summary, today) ?: return false
        return abs(days) > staleAfterDays
    }

    private fun fmt1(v: Double): String = "%.1f".format(java.util.Locale.US, v)
}
