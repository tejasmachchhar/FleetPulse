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

        val wallEnergy = input.distanceKm / efficiency
        val packEnergy = wallEnergy * chargerEfficiency
        val price = CalcEngine.getEffectivePrice(vehicle.energySource, input.date, input.priceHistory)
        val cost = price?.let { wallEnergy * it }

        val assumptions = mutableListOf<String>()
        var soc: Double? = null
        val voltage = input.currentVoltage?.takeIf { it > 0.0 }
        if (voltage != null) {
            val interpolated = CalcEngine.interpolateVoltage(vehicle.id, voltage, input.calibration)
            soc = interpolated.percent
            if (soc == null) {
                assumptions += "Add calibration points to estimate the charge left."
            } else if (interpolated.outOfRange) {
                assumptions += "The entered voltage is outside the calibration range."
            }
        } else {
            assumptions += "Enter the current pack voltage to see the charge left."
        }
        val remaining = if (soc != null && capacity != null) capacity * soc / 100.0 else null
        val status = when {
            soc == null || remaining == null -> TripStatus.UNKNOWN
            packEnergy <= remaining -> TripStatus.ENOUGH_CHARGE
            else -> TripStatus.CHARGE_NEEDED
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
        )
    }
}
