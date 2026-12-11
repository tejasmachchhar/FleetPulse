package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONObject

/**
 * Vehicle-specific plausible-distance limits.
 *
 * The old engine applied one global 250 km cap to every odometer gap. That is
 * wrong for a 50 L sedan (a single tank can cover ~700 km) and it is also wrong
 * for a small bike that has been topped up partially several times before the
 * next full tank. The limit therefore comes from the vehicle's own
 * specification when the bundled reference record (or the wizard's saved
 * fields) provides one:
 *
 * - electric: rated km per full charge
 * - liquid fuel: tank capacity × rated km/L
 *
 * A partial refill adds fuel without resetting the full-to-full interval, so
 * each partial refill since the last full fill raises the allowed gap by one
 * more "tank range". Ten partial refills are therefore never mistaken for a
 * data error on a small tank.
 *
 * When the specification is missing the configured fallback in Settings is
 * used and the check message says so. No specification is fabricated.
 */
object VehicleSpecs {

    /** Allows for reserve fuel, a slightly optimistic rating and rounding. */
    const val SPEC_RANGE_MARGIN = 1.3

    /** Guards against an absurdly large limit if many partials are logged. */
    const val MAX_PARTIAL_MULTIPLIER = 12

    data class PlausibleRange(
        val km: Double,
        val basis: String,
        val isFallback: Boolean,
    )

    /** Litres (or the wizard's legacy `tankCapacity` field) for liquid fuel. */
    fun tankLiters(vehicle: Vehicle): Double? {
        vehicle.tankCapacityLiters?.takeIf { it > 0 }?.let { return it }
        vehicle.tankCapacity?.takeIf { it > 0 }?.let { return it }
        return referenceRecord(vehicle)
            ?.optJSONObject("energy_storage")
            ?.optDouble("fuel_tank_liters")
            ?.takeIf { it > 0 && !it.isNaN() }
    }

    /** Rated economy from the reference record, in km per litre. */
    fun ratedKmL(vehicle: Vehicle): Double? {
        val metrics = referenceRecord(vehicle)
            ?.optJSONObject("efficiency")
            ?.optJSONArray("metrics")
            ?: return null
        for (i in 0 until metrics.length()) {
            val metric = metrics.optJSONObject(i) ?: continue
            if (metric.optString("metric_type") != "fuel_economy") continue
            if (metric.optString("unit") != "km_per_liter") continue
            metricValue(metric)?.let { return it }
        }
        return null
    }

    /** Rated range from the wizard field or the reference record. */
    fun ratedElectricRangeKm(vehicle: Vehicle): Double? {
        vehicle.ratedKmPerCharge?.takeIf { it > 0 }?.let { return it }
        val metrics = referenceRecord(vehicle)
            ?.optJSONObject("efficiency")
            ?.optJSONArray("metrics")
            ?: return null
        for (i in 0 until metrics.length()) {
            val metric = metrics.optJSONObject(i) ?: continue
            if (metric.optString("metric_type") != "electric_range") continue
            metricValue(metric)?.let { return it }
        }
        return null
    }

    /**
     * The allowed distance between two readings for [vehicle], given how many
     * partial refills/charges happened since the last full fill.
     */
    fun plausibleRange(
        vehicle: Vehicle,
        settings: SettingsEntity,
        partialsSinceFull: Int = 0,
    ): PlausibleRange {
        val base = baseRange(vehicle)
        if (base == null) {
            return PlausibleRange(
                km = settings.maxPlausibleDistance.takeIf { it > 0 } ?: 250.0,
                basis = "no tank capacity / rated range on this vehicle, so the configured fallback applies",
                isFallback = true,
            )
        }
        val partials = partialsSinceFull.coerceIn(0, MAX_PARTIAL_MULTIPLIER)
        val multiplier = 1 + partials
        val km = base.km * SPEC_RANGE_MARGIN * multiplier
        val partialNote = if (partials > 0) {
            " + $partials partial refill${if (partials == 1) "" else "s"} since the last full tank/charge"
        } else {
            ""
        }
        return PlausibleRange(
            km = km,
            basis = "${base.basis}, ${formatNum(SPEC_RANGE_MARGIN)}× allowance$partialNote",
            isFallback = false,
        )
    }

    private data class BaseRange(val km: Double, val basis: String)

    private fun baseRange(vehicle: Vehicle): BaseRange? {
        if (vehicle.isElectric) {
            val range = ratedElectricRangeKm(vehicle) ?: return null
            return BaseRange(range, "rated ${formatNum(range)} km per full charge")
        }
        val tank = tankLiters(vehicle) ?: return null
        val kmL = ratedKmL(vehicle) ?: return null
        return BaseRange(tank * kmL, "${formatNum(tank)} L tank × ${formatNum(kmL)} km/L")
    }

    private fun metricValue(metric: JSONObject): Double? {
        metric.optDouble("value").takeIf { it > 0 && !it.isNaN() }?.let { return it }
        val min = metric.optDouble("value_min").takeIf { it > 0 && !it.isNaN() }
        val max = metric.optDouble("value_max").takeIf { it > 0 && !it.isNaN() }
        return when {
            min != null && max != null -> (min + max) / 2.0
            max != null -> max
            min != null -> min
            else -> null
        }
    }

    private fun referenceRecord(vehicle: Vehicle): JSONObject? =
        vehicle.referenceRawJson?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun formatNum(value: Double): String =
        if (value == kotlin.math.floor(value)) value.toLong().toString()
        else "%.1f".format(java.util.Locale.US, value)
}
