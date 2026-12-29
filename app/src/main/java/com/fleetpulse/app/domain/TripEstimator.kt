package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.CalibrationPoint
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.Vehicle

/**
 * Pre-trip energy and cost estimate.
 *
 * This is deliberately a planning estimate, not a second calculation engine:
 * efficiency comes from the same full-to-full stretches [CalcEngine] already
 * verifies, and tariffs come from the same date-scoped lookup. Every figure is
 * returned with a plain-language basis so the UI never presents an estimate as
 * a measurement.
 */
data class TripEstimateInputs(
    val vehicle: Vehicle,
    val distanceKm: Double,
    /** Current pack voltage, when the person entered or prefilled one. */
    val currentVoltage: Double?,
    val calibration: List<CalibrationPoint>,
    val allTimeStats: VehicleAllTimeStats?,
    val priceHistory: List<PriceEntry>,
    val date: String,
    /** Wall-to-pack efficiency, as used for cost elsewhere in the app. */
    val chargerEfficiencyPercent: Double = 89.0,
    /** Range reserve percentage; defaults to the app-wide 15%. */
    val reservePercent: Double = RangeRecommendation.DEFAULT_RESERVE_PERCENT,
    /** Reliable measured battery health, when CalcEngine has one. */
    val batteryHealth: BatteryHealth.Estimate? = null,
)

sealed interface TripEstimateResult {
    data class Estimate(
        val distanceKm: Double,
        /** Wall kWh for electric vehicles, litres for petrol. */
        val energyNeeded: Double,
        val energyUnit: String,
        val cost: Double?,
        /** km per wall kWh, or km per litre for petrol. */
        val efficiency: Double,
        val efficiencyBasis: String,
        /** State of charge before the trip, when a voltage and curve exist. */
        val startSocPercent: Double?,
        /** Pack energy the trip needs (electric only). */
        val packEnergyNeeded: Double?,
        /** Pack energy left at the entered voltage (electric only). */
        val remainingEnergy: Double?,
        val status: TripStatus,
        val assumptions: List<String>,
        /** Estimated range at 100% charge / a full tank, when known. */
        val fullRangeKm: Double? = null,
        val reservePercent: Double = RangeRecommendation.DEFAULT_RESERVE_PERCENT,
        /** Shared remaining/reserve/usable range model (electric only when SoC is known). */
        val range: RangeRecommendation.Result? = null,
    ) : TripEstimateResult

    /** Nothing is shown as zero: the named inputs are required first. */
    data class Insufficient(val missing: List<String>) : TripEstimateResult
}

enum class TripStatus { ENOUGH_CHARGE, CHARGE_NEEDED, UNKNOWN }

object TripEstimator {

    fun estimate(input: TripEstimateInputs): TripEstimateResult {
        val vehicle = input.vehicle
        val missing = mutableListOf<String>()
        if (!input.distanceKm.isFinite() || input.distanceKm <= 0.0) missing += "a trip distance"

        return if (vehicle.energySource == SOURCE_ELECTRICITY) {
            electric(input, missing)
        } else {
            petrol(input, missing)
        }
    }

    private fun electric(
        input: TripEstimateInputs,
        missing: MutableList<String>,
    ): TripEstimateResult {
        val vehicle = input.vehicle
        val capacity = vehicle.batteryCapacity?.takeIf { it > 0.0 }
        val chargerEfficiency = (input.chargerEfficiencyPercent.takeIf { it in 1.0..100.0 } ?: 89.0) / 100.0

        // km per wall kWh: a verified stretch is the strongest evidence; the
        // all-time km/charge average and the rated range are fallbacks that
        // need the nominal pack size.
        val latest = input.allTimeStats?.latestValidEfficiency?.takeIf { it > 0.0 }
        val allTimeKmPerCharge = input.allTimeStats?.allTimeAvgKmPerCharge?.takeIf { it > 0.0 }
        val ratedKmPerCharge = vehicle.ratedKmPerCharge?.takeIf { it > 0.0 }

        val efficiency: Double
        val basis: String
        when {
            latest != null -> {
                efficiency = latest
                basis = "verified last charge"
            }
            allTimeKmPerCharge != null && capacity != null -> {
                efficiency = allTimeKmPerCharge * chargerEfficiency / capacity
                basis = "all-time average of ${input.allTimeStats?.validStretchesCount ?: 0} charges"
            }
            ratedKmPerCharge != null && capacity != null -> {
                efficiency = ratedKmPerCharge * chargerEfficiency / capacity
                basis = "rated range (no verified charge yet)"
            }
            else -> {
                if (capacity == null) missing += "battery capacity"
                if (ratedKmPerCharge == null && allTimeKmPerCharge == null) {
                    missing += "a rated range or a verified charge"
                }
                return TripEstimateResult.Insufficient(missing)
            }
        }
        if (missing.isNotEmpty()) return TripEstimateResult.Insufficient(missing)

        val reservePercent = RangeRecommendation.sanitizeReservePercent(input.reservePercent)
        val healthCapacity = input.batteryHealth
            ?.takeIf { it.hasEstimate && it.confidence != BatteryHealth.Confidence.INSUFFICIENT }
            ?.capacityKwh
            ?.takeIf { it > 0.0 }
        val effectiveCapacity = healthCapacity ?: capacity
        val fullRange = effectiveCapacity?.let { it * efficiency / chargerEfficiency }
        val wallEnergy = input.distanceKm / efficiency
        val packEnergy = wallEnergy * chargerEfficiency
        val price = CalcEngine.getEffectivePrice(vehicle.energySource, input.date, input.priceHistory)
        val cost = price?.let { wallEnergy * it }

        val assumptions = mutableListOf<String>()
        var soc: Double? = null
        var outOfRange = false
        val voltage = input.currentVoltage?.takeIf { it > 0.0 }
        if (voltage != null) {
            val interpolated = CalcEngine.interpolateVoltage(vehicle.id, voltage, input.calibration)
            soc = interpolated.percent
            outOfRange = interpolated.outOfRange
            if (soc == null) {
                assumptions += "Add calibration points to estimate the charge left."
            } else if (interpolated.outOfRange) {
                assumptions += "The entered voltage is outside the calibration range."
            }
        } else {
            assumptions += "Enter the current pack voltage to see the charge left."
        }
        val remaining = if (soc != null && effectiveCapacity != null) effectiveCapacity * soc / 100.0 else null
        val usableEnergy = remaining?.let { it * (1.0 - RangeRecommendation.reserveFraction(reservePercent)) }
        val status = when {
            soc == null || remaining == null || usableEnergy == null -> TripStatus.UNKNOWN
            packEnergy <= usableEnergy -> TripStatus.ENOUGH_CHARGE
            else -> TripStatus.CHARGE_NEEDED
        }
        val remainingRange = if (soc != null && fullRange != null) fullRange * soc / 100.0 else null
        val rangeResult: RangeRecommendation.Result = if (
            soc != null && fullRange != null && remainingRange != null && !outOfRange
        ) {
            RangeRecommendation.compute(
                kind = NextEventPrediction.Kind.CHARGE,
                fullRangeKm = fullRange,
                remainingRangeKm = remainingRange,
                reservePercent = reservePercent,
                currentOdometerKm = input.allTimeStats?.currentOdometer,
                usedRatedEfficiency = basis.startsWith("rated"),
                estimatedLevel = false,
                basis = "Trip planning: full battery range ${fmt1(fullRange)} km from ${fmt1(effectiveCapacity ?: 0.0)} kWh " +
                    "usable × ${fmt2(efficiency)} km/kWh ($basis). At ${fmt1(soc)}% charge, remaining range is an estimate, " +
                    "not a guarantee.",
            )
        } else {
            RangeRecommendation.Result.Unavailable(
                kind = NextEventPrediction.Kind.CHARGE,
                reservePercent = reservePercent,
                reason = "Enter a valid pack voltage and calibration curve to estimate remaining range.",
            )
        }
        if (remaining != null) {
            val reservedEnergy = remaining * RangeRecommendation.reserveFraction(reservePercent)
            val usableForTrip = remaining - reservedEnergy
            assumptions +=
                "A ${fmt0(reservePercent)}% reserve (${fmt1(reservedEnergy)} kWh) is held back; the trip is compared " +
                    "with ${fmt1(usableForTrip)} kWh usable energy, not the full remaining charge."
        }
        if (cost == null) {
            assumptions += "No electricity tariff is effective on ${input.date}; cost is not estimated."
        }
        assumptions +=
            "Energy is based on $basis and includes ${Math.round(chargerEfficiency * 100)}% charging " +
                "efficiency. Battery wear, maintenance and traffic are not included."

        return TripEstimateResult.Estimate(
            distanceKm = input.distanceKm,
            energyNeeded = wallEnergy,
            energyUnit = "kWh",
            cost = cost,
            efficiency = efficiency,
            efficiencyBasis = basis,
            startSocPercent = soc,
            packEnergyNeeded = packEnergy,
            remainingEnergy = remaining,
            status = status,
            assumptions = assumptions,
            fullRangeKm = fullRange,
            reservePercent = reservePercent,
            range = rangeResult,
        )
    }

    private fun petrol(
        input: TripEstimateInputs,
        missing: MutableList<String>,
    ): TripEstimateResult {
        val vehicle = input.vehicle
        val latest = input.allTimeStats?.latestValidEfficiency?.takeIf { it > 0.0 }
        val allTime = input.allTimeStats?.allTimeAvgKmPerCharge?.takeIf { it > 0.0 }
        val efficiency = latest ?: allTime ?: run {
            missing += "a verified full-to-full refill"
            return TripEstimateResult.Insufficient(missing)
        }
        if (missing.isNotEmpty()) return TripEstimateResult.Insufficient(missing)

        val basis = if (latest != null) "verified last refill" else "all-time average refill"
        val litres = input.distanceKm / efficiency
        val price = CalcEngine.getEffectivePrice(vehicle.energySource, input.date, input.priceHistory)
        val reservePercent = RangeRecommendation.sanitizeReservePercent(input.reservePercent)
        val fullRange = VehicleSpecs.tankLiters(vehicle)?.takeIf { it > 0.0 }?.times(efficiency)
        val assumptions = mutableListOf(
            "Energy is based on the $basis. Petrol level is not tracked, so refuel before the trip " +
                "if the tank is low.",
            "Traffic, load and tyre pressure are not included.",
        )
        if (price == null) {
            assumptions += "No fuel tariff is effective on ${input.date}; cost is not estimated."
        }
        return TripEstimateResult.Estimate(
            distanceKm = input.distanceKm,
            energyNeeded = litres,
            energyUnit = "L",
            cost = price?.let { litres * it },
            efficiency = efficiency,
            efficiencyBasis = basis,
            startSocPercent = null,
            packEnergyNeeded = null,
            remainingEnergy = null,
            status = TripStatus.UNKNOWN,
            assumptions = assumptions,
            fullRangeKm = fullRange,
            reservePercent = reservePercent,
            range = RangeRecommendation.Result.Unavailable(
                kind = NextEventPrediction.Kind.REFUEL,
                reservePercent = reservePercent,
                reason = "Petrol level is not tracked, so remaining range and a refuel odometer cannot be estimated from a trip distance.",
            ),
        )
    }

    private fun fmt0(v: Double): String = "%.0f".format(java.util.Locale.US, v)
    private fun fmt1(v: Double): String = "%.1f".format(java.util.Locale.US, v)
    private fun fmt2(v: Double): String = "%.2f".format(java.util.Locale.US, v)

}
