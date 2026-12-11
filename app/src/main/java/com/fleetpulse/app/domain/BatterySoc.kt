package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONObject
import kotlin.math.abs

/**
 * Optional dashboard state-of-charge (SoC) handling for EV charging logs.
 *
 * Not every vehicle exposes a usable battery percentage: a petrol vehicle has
 * a fuel gauge, and some hybrid dashboards only show a coarse charge bar. The
 * decision therefore comes from the bundled reference record when one exists,
 * and only falls back to the app's own energy source when no record is stored.
 *
 * The percentage fields are optional. When present they override the
 * voltage-derived estimate for that side of the charge, so a person can log a
 * dashboard reading without pretending to know the pack voltage.
 */
object BatterySoc {

    /** A dashboard percentage is only offered for battery-electric / plug-in vehicles. */
    fun supportsDashboardSoc(vehicle: Vehicle): Boolean {
        if (!vehicle.isElectric) return false
        val raw = vehicle.referenceRawJson ?: return true
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return true
        val powertrain = root.optJSONObject("powertrain") ?: return true
        val propulsion = powertrain.optString("propulsion").trim().lowercase()
        val fuelType = powertrain.optString("fuel_type").trim().lowercase()
        if (propulsion.isBlank() && fuelType.isBlank()) return true
        return propulsion == "bev" || propulsion == "phev" || fuelType == "electric"
    }

    data class Validation(
        val before: Double?,
        val after: Double?,
        val errors: List<String>,
        val notes: List<String> = emptyList(),
    )

    /**
     * Validates an optional before/after pair.
     *
     * - Values must be finite and within 0–100.
     * - `after` may not be lower than `before`.
     * - A full charge is 100% by definition: an explicitly entered `after`
     *   below 99% is contradictory and reported instead of silently rewritten.
     * - A missing side stays null; nothing is invented.
     */
    fun validate(
        before: Double?,
        after: Double?,
        isFullCharge: Boolean,
    ): Validation {
        val errors = mutableListOf<String>()
        val notes = mutableListOf<String>()

        fun check(value: Double?, label: String) {
            if (value == null) return
            if (!value.isFinite() || value < 0.0 || value > 100.0) {
                errors.add("$label must be a percentage between 0 and 100.")
            }
        }
        check(before, "Battery % before charge")
        check(after, "Battery % after charge")

        val effectiveAfter = when {
            isFullCharge && after == null -> 100.0
            else -> after
        }
        if (isFullCharge && after != null && after < 99.0) {
            errors.add("A full charge ends at 100%; the entered after value is inconsistent.")
        }
        if (before != null && effectiveAfter != null && effectiveAfter < before) {
            errors.add(
                "Battery % after charge (${formatPct(effectiveAfter)}) is lower than before charge " +
                    "(${formatPct(before)}).",
            )
        }
        if (isFullCharge && before != null && before > 100.0) {
            errors.add("Battery % before charge must be a percentage between 0 and 100.")
        }
        return Validation(before, effectiveAfter, errors, notes)
    }

    /**
     * Keeps a voltage-derived percentage and a dashboard percentage honest
     * without rejecting the entry: the dashboard value wins, and a large
     * disagreement is surfaced as a CHECK note.
     */
    fun compatibilityNote(
        voltagePct: Double?,
        dashboardPct: Double?,
        label: String,
    ): String? {
        if (voltagePct == null || dashboardPct == null) return null
        return if (abs(voltagePct - dashboardPct) > 15.0) {
            "Dashboard $label (${formatPct(dashboardPct)}) differs from the voltage estimate " +
                "(${formatPct(voltagePct)}); the dashboard reading is used."
        } else {
            null
        }
    }

    private fun formatPct(value: Double): String =
        if (value == kotlin.math.floor(value)) "${value.toLong()}%" else "%.1f%%".format(java.util.Locale.US, value)
}
