package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONObject
import java.util.Locale

/**
 * Read-only specifications taken from the vehicle's own reference record.
 *
 * Everything here is parsed from `Vehicle.referenceRawJson`, which was stored
 * when the vehicle was linked. No network request, no cross-variant copying and
 * no guessed value: a field the record does not publish stays absent and the
 * UI shows an explicit "not published" state.
 *
 * The parser is intentionally defensive because the reference schema allows a
 * tyre pressure to be either a number or text such as "29 solo / 36 pillion".
 */
object ReferenceSpecs {

    data class SpecItem(
        val label: String,
        val value: String,
        val note: String? = null,
    )

    data class SpecSection(
        val title: String,
        val items: List<SpecItem>,
        /** Shown when the record publishes nothing for this section. */
        val unavailableReason: String? = null,
    )

    /** Scalar values that can be applied to a [Vehicle] when relinking. */
    data class Values(
        val subcategory: String? = null,
        val batteryCapacityKwh: Double? = null,
        val tankLiters: Double? = null,
        val powerKw: Double? = null,
        val engineDisplacementCc: Double? = null,
        val torqueNm: Double? = null,
        val engineOilGrade: String? = null,
        val cargoCapacityLiters: Double? = null,
        val seatingCapacity: Int? = null,
        val wheelCount: Int? = null,
        val axleConfiguration: String? = null,
    )

    data class Sheet(
        val linked: Boolean,
        val modelLabel: String?,
        val verificationStatus: String?,
        val publisher: String?,
        val sections: List<SpecSection>,
        val userValues: List<SpecItem>,
        val interval: ServiceInterval?,
    )

    fun sheet(vehicle: Vehicle): Sheet {
        val root = vehicle.referenceRawJson?.let(::parse)
        if (root == null) {
            return Sheet(
                linked = vehicle.referenceRecordId != null,
                modelLabel = null,
                verificationStatus = null,
                publisher = null,
                sections = emptyList(),
                userValues = userValues(vehicle, null),
                interval = null,
            )
        }
        val model = root.optJSONObject("model")
        return Sheet(
            linked = true,
            modelLabel = buildList {
                root.optJSONObject("manufacturer")?.optString("brand")?.takeIf { it.isNotBlank() }?.let(::add)
                model?.optString("name")?.takeIf { it.isNotBlank() }?.let(::add)
                model?.optString("variant")?.takeIf { it.isNotBlank() }?.let(::add)
                model?.optInt("year")?.takeIf { it > 0 }?.let { add(it.toString()) }
            }.joinToString(" · ").takeIf { it.isNotBlank() },
            verificationStatus = root.optJSONObject("verification")?.optString("status")?.takeIf { it.isNotBlank() },
            publisher = publisher(root),
            sections = sections(root),
            userValues = userValues(vehicle, root),
            interval = interval(root),
        )
    }

    /** Interval from a reference record, or null when the record publishes none. */
    fun interval(root: JSONObject?): ServiceInterval? {
        val maintenance = root?.optJSONObject("maintenance") ?: return null
        var km = maintenance.optFlexibleDouble("service_interval_value")?.takeIf { it > 0 }
        val unit = maintenance.optString("service_interval_unit").trim().lowercase()
        val months = maintenance.optIntOrNull("service_interval_months")?.takeIf { it > 0 }
        val summary = maintenance.optString("service_schedule_summary").takeIf { it.isNotBlank() }
        var note: String? = null
        var hours: Double? = null
        when (unit) {
            "km" -> Unit
            "hours" -> {
                hours = km
                km = null
            }
            "miles" -> {
                if (km != null) {
                    note = "Converted from ${format(km)} miles"
                    km *= 1.609344
                }
            }
            "" -> km = null
            else -> {
                // An unknown unit is never treated as kilometres.
                km = null
            }
        }
        if (km == null && hours == null && months == null) return null
        return ServiceInterval(
            everyKm = km,
            everyHours = hours,
            everyMonths = months,
            summary = summary,
            conversionNote = note,
        )
    }

    fun interval(vehicle: Vehicle): ServiceInterval? =
        interval(vehicle.referenceRawJson?.let(::parse))

    /** Values that can be written into a [Vehicle] when applying a relink. */
    fun values(root: JSONObject?): Values {
        if (root == null) return Values()
        val storage = root.optJSONObject("energy_storage")
        val powertrain = root.optJSONObject("powertrain")
        val dimensions = root.optJSONObject("dimensions")
        val maintenance = root.optJSONObject("maintenance")
        return Values(
            subcategory = root.optJSONObject("classification")?.optString("subcategory")?.takeIf { it.isNotBlank() },
            batteryCapacityKwh = storage?.optFlexibleDouble("battery_capacity_kwh")?.takeIf { it > 0 },
            tankLiters = storage?.optFlexibleDouble("fuel_tank_liters")?.takeIf { it > 0 },
            powerKw = powertrain?.optFlexibleDouble("power")?.takeIf { it > 0 },
            engineDisplacementCc = powertrain?.optFlexibleDouble("engine_displacement_cc")?.takeIf { it > 0 },
            torqueNm = powertrain?.optFlexibleDouble("torque")?.takeIf { it > 0 },
            engineOilGrade = maintenance?.optString("engine_oil_grade")?.takeIf { it.isNotBlank() },
            cargoCapacityLiters = dimensions?.optFlexibleDouble("cargo_capacity_liters")?.takeIf { it > 0 },
            seatingCapacity = dimensions?.optIntOrNull("seating_capacity")?.takeIf { it > 0 },
            wheelCount = dimensions?.optIntOrNull("wheel_count")?.takeIf { it > 0 },
            axleConfiguration = dimensions?.optString("axle_configuration")?.takeIf { it.isNotBlank() },
        )
    }

    fun values(rawJson: String?): Values = values(rawJson?.let(::parse))

    /** One compact line for the garage card; null when nothing is published. */
    fun compactLine(vehicle: Vehicle): String? {
        val maintenance = vehicle.referenceRawJson?.let(::parse)?.optJSONObject("maintenance")
            ?: return null
        val tyre = maintenance.optString("tire_size_front").takeIf { it.isNotBlank() }
        val oil = maintenance.optString("engine_oil_grade").takeIf { it.isNotBlank() }
        val parts = buildList {
            tyre?.let { add("Tyres $it") }
            oil?.let { add("Oil $it") }
        }
        return parts.joinToString(" · ").takeIf { it.isNotBlank() }
    }

    /**
     * Parts/checklist prefill for a completion form. Only fields the record
     * publishes are used; an empty record produces null, never a guess.
     */
    fun completionParts(vehicle: Vehicle): String? {
        val maintenance = vehicle.referenceRawJson?.let(::parse)?.optJSONObject("maintenance") ?: return null
        val parts = buildList {
            val grade = maintenance.optString("engine_oil_grade").takeIf { it.isNotBlank() }
            val capacity = maintenance.optFlexibleDouble("engine_oil_capacity_liters")?.takeIf { it > 0 }
            if (grade != null || capacity != null) {
                add(
                    buildString {
                        append("Engine oil")
                        grade?.let { append(" $it") }
                        capacity?.let { append(" · ${format(it)} L") }
                    },
                )
            }
            maintenance.optString("filter_specs").takeIf { it.isNotBlank() }?.let { add("Filters: $it") }
        }
        return parts.joinToString("\n").takeIf { it.isNotBlank() }
    }

    /**
     * The maintenance category a reference interval most plausibly belongs to.
     * Purely a default: the UI always shows it and lets the user change it.
     */
    fun suggestedCategory(vehicle: Vehicle): String =
        suggestedCategory(vehicle.referenceRawJson?.let(::parse))

    fun suggestedCategory(root: JSONObject?): String {
        val maintenance = root?.optJSONObject("maintenance") ?: return ServiceSchedule.CATEGORY_ROUTINE
        val summary = maintenance.optString("service_schedule_summary").lowercase(Locale.US)
        val mentionsOil = summary.contains("oil") || maintenance.optString("engine_oil_grade").isNotBlank()
        return if (mentionsOil) ServiceSchedule.CATEGORY_OIL else ServiceSchedule.CATEGORY_ROUTINE
    }

    private fun sections(root: JSONObject): List<SpecSection> {
        val maintenance = root.optJSONObject("maintenance") ?: JSONObject()
        val tyreItems = buildList {
            maintenance.optString("tire_size_front").takeIf { it.isNotBlank() }?.let {
                add(SpecItem("Front tyre", it))
            }
            maintenance.optString("tire_size_rear").takeIf { it.isNotBlank() }?.let {
                add(SpecItem("Rear tyre", it))
            }
            maintenance.optString("tire_pressure_front_psi").takeIf { it.isNotBlank() }?.let {
                add(SpecItem("Front pressure", pressureLabel(it)))
            }
            maintenance.optString("tire_pressure_rear_psi").takeIf { it.isNotBlank() }?.let {
                add(SpecItem("Rear pressure", pressureLabel(it)))
            }
        }
        val oilItems = buildList {
            maintenance.optString("engine_oil_grade").takeIf { it.isNotBlank() }?.let {
                add(SpecItem("Oil grade", it))
            }
            maintenance.optFlexibleDouble("engine_oil_capacity_liters")?.takeIf { it > 0 }?.let {
                add(SpecItem("Oil capacity", "${format(it)} L"))
            }
            maintenance.optString("engine_oil_capacity_notes").takeIf { it.isNotBlank() }?.let {
                add(SpecItem("Oil notes", it))
            }
        }
        val coolingItems = buildList {
            maintenance.optString("coolant_spec").takeIf { it.isNotBlank() }?.let {
                add(SpecItem("Coolant", it))
            }
            maintenance.optFlexibleDouble("coolant_capacity_liters")?.takeIf { it > 0 }?.let {
                add(SpecItem("Coolant capacity", "${format(it)} L"))
            }
            maintenance.optString("filter_specs").takeIf { it.isNotBlank() }?.let {
                add(SpecItem("Filters", it))
            }
        }
        val intervalItems = buildList {
            interval(root)?.let { add(SpecItem("Service interval", it.label)) }
            maintenance.optString("service_schedule_summary").takeIf { it.isNotBlank() }?.let {
                if (it != interval(root)?.summary) add(SpecItem("Schedule", it))
            }
        }
        val ownershipItems = buildList {
            maintenance.optString("warranty").takeIf { it.isNotBlank() }?.let {
                add(SpecItem("Warranty", it))
            }
            maintenance.optString("handbook_url").takeIf { it.isNotBlank() }?.let {
                add(SpecItem("Handbook", it))
            }
        }
        return listOf(
            SpecSection(
                "Tyres",
                tyreItems,
                if (tyreItems.isEmpty()) "No tyre specification is published for this variant." else null,
            ),
            SpecSection(
                "Engine oil",
                oilItems,
                if (oilItems.isEmpty()) "No oil specification is published for this variant." else null,
            ),
            SpecSection(
                "Cooling & filters",
                coolingItems,
                if (coolingItems.isEmpty()) "No cooling or filter specification is published for this variant." else null,
            ),
            SpecSection(
                "Service schedule",
                intervalItems,
                if (intervalItems.isEmpty()) "No service interval is published for this variant." else null,
            ),
            SpecSection(
                "Warranty & handbook",
                ownershipItems,
                if (ownershipItems.isEmpty()) "No warranty or handbook link is published for this variant." else null,
            ),
        )
    }

    private fun userValues(vehicle: Vehicle, root: JSONObject?): List<SpecItem> {
        val reference = values(root)
        val items = mutableListOf<SpecItem>()
        fun compare(label: String, current: Double?, fromReference: Double?) {
            if (current == null || current <= 0) return
            if (fromReference == null || kotlin.math.abs(current - fromReference) > 1e-6) {
                items += SpecItem(label, format(current), "Your value")
            }
        }
        fun compareText(label: String, current: String?, fromReference: String?) {
            if (current.isNullOrBlank()) return
            if (fromReference == null || !current.equals(fromReference, ignoreCase = true)) {
                items += SpecItem(label, current, "Your value")
            }
        }
        compareText("Oil grade", vehicle.engineOilGrade, reference.engineOilGrade)
        compare("Battery capacity", vehicle.batteryCapacity, reference.batteryCapacityKwh)
        compare("Tank capacity", VehicleSpecs.tankLiters(vehicle), reference.tankLiters)
        compare("Power", vehicle.powerKw, reference.powerKw)
        compare("Engine displacement", vehicle.engineDisplacementCc, reference.engineDisplacementCc)
        compare("Torque", vehicle.torqueNm, reference.torqueNm)
        compare("Cargo capacity", vehicle.cargoCapacityLiters, reference.cargoCapacityLiters)
        compare(
            "Seating capacity",
            vehicle.seatingCapacity?.toDouble(),
            reference.seatingCapacity?.toDouble(),
        )
        compare("Wheel count", vehicle.wheelCount?.toDouble(), reference.wheelCount?.toDouble())
        compareText("Axle configuration", vehicle.axleConfiguration, reference.axleConfiguration)
        compareText("Subcategory", vehicle.subcategory, reference.subcategory)
        return items
    }

    private fun publisher(root: JSONObject): String? {
        val sources = root.optJSONArray("sources") ?: return null
        for (i in 0 until sources.length()) {
            val source = sources.optJSONObject(i) ?: continue
            val type = source.optString("source_type")
            if (type == "official_manufacturer") return source.optString("publisher").takeIf { it.isNotBlank() }
        }
        return (0 until sources.length())
            .mapNotNull { sources.optJSONObject(it)?.optString("publisher")?.takeIf { p -> p.isNotBlank() } }
            .firstOrNull()
    }

    private fun pressureLabel(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.endsWith("psi", ignoreCase = true)) trimmed else "$trimmed psi"
    }

    private fun parse(rawJson: String): JSONObject? =
        runCatching { JSONObject(rawJson) }.getOrNull()

    private fun format(value: Double): String {
        if (value == kotlin.math.floor(value)) return value.toLong().toString()
        return "%.2f".format(Locale.US, value).trimEnd('0').trimEnd('.')
    }

    private fun JSONObject.optFlexibleDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val raw = opt(key)
        return when (raw) {
            is Number -> raw.toDouble().takeIf { !it.isNaN() }
            is String -> raw.trim().toDoubleOrNull()
            else -> null
        }
    }

    private fun JSONObject.optString(key: String): String {
        if (!has(key) || isNull(key)) return ""
        return when (val raw = opt(key)) {
            is Number -> format(raw.toDouble())
            else -> raw.toString().trim()
        }
    }

    private fun JSONObject.optIntOrNull(key: String): Int? =
        optFlexibleDouble(key)?.toInt()
}
