package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.repo.VehicleReferenceVehicleRecord
import org.json.JSONObject

/**
 * Re-links an existing vehicle to an updated reference record without losing
 * history.
 *
 * Only specification fields are compared. The vehicle ID, name, registration,
 * odometer, usage, maintenance, calibration and reserve events are never part
 * of a relink. A field the user changed away from the old reference value is a
 * conflict and is kept unless the user explicitly chooses the new value;
 * matching or empty fields follow the new record automatically.
 */
object ReferenceRelink {

    enum class Field(val key: String, val label: String) {
        SUBCATEGORY("subcategory", "Subcategory"),
        BATTERY("battery_capacity_kwh", "Battery capacity"),
        TANK("fuel_tank_liters", "Tank capacity"),
        POWER("power", "Power"),
        DISPLACEMENT("engine_displacement_cc", "Engine displacement"),
        TORQUE("torque", "Torque"),
        OIL_GRADE("engine_oil_grade", "Engine oil grade"),
        CARGO("cargo_capacity_liters", "Cargo capacity"),
        SEATING("seating_capacity", "Seating capacity"),
        WHEELS("wheel_count", "Wheel count"),
        AXLE("axle_configuration", "Axle configuration"),
    }

    data class Change(
        val field: Field,
        val current: String?,
        val reference: String?,
        /** True when the current value differs from the old reference value. */
        val conflict: Boolean,
        /** New record no longer publishes this field. */
        val removed: Boolean = false,
    )

    data class Draft(
        val vehicle: Vehicle,
        val recordId: String,
        val databaseVersion: String,
        val rawJson: String?,
        val recordLabel: String,
        val verificationStatus: String?,
        val changes: List<Change>,
        /** Raw reference values to write when a field is applied. */
        val values: ReferenceSpecs.Values,
    ) {
        val conflicts: List<Change> get() = changes.filter { it.conflict && !it.removed }
        val unchanged: List<Change> get() = changes.filter { !it.conflict && !it.removed }
        val removedFields: List<Change> get() = changes.filter { it.removed }
    }

    fun draft(
        vehicle: Vehicle,
        record: VehicleReferenceVehicleRecord,
        databaseVersion: String,
    ): Draft {
        val old = ReferenceSpecs.values(vehicle.referenceRawJson)
        val new = ReferenceSpecs.values(record.rawJson)
        val changes = mutableListOf<Change>()
        fun text(field: Field, current: String?, oldRef: String?, newRef: String?) {
            val conflict = !sameText(current, oldRef)
            if (newRef.isNullOrBlank() && current.isNullOrBlank()) return
            if (newRef == null && !current.isNullOrBlank()) {
                changes += Change(field, current, null, conflict = false, removed = true)
            } else if (current != newRef || conflict) {
                changes += Change(field, current, newRef, conflict)
            }
        }
        fun number(field: Field, current: Double?, oldRef: Double?, newRef: Double?) {
            val conflict = !sameNumber(current, oldRef)
            if (newRef == null && current != null) {
                changes += Change(field, current?.let(::fmt), null, conflict = false, removed = true)
            } else if (!sameNumber(current, newRef) || conflict) {
                changes += Change(field, current?.let(::fmt), newRef?.let(::fmt), conflict)
            }
        }

        text(Field.SUBCATEGORY, vehicle.subcategory, old.subcategory, new.subcategory)
        number(Field.BATTERY, vehicle.batteryCapacity, old.batteryCapacityKwh, new.batteryCapacityKwh)
        number(
            Field.TANK,
            vehicle.tankCapacityLiters ?: vehicle.tankCapacity,
            old.tankLiters,
            new.tankLiters,
        )
        number(Field.POWER, vehicle.powerKw, old.powerKw, new.powerKw)
        number(
            Field.DISPLACEMENT,
            vehicle.engineDisplacementCc,
            old.engineDisplacementCc,
            new.engineDisplacementCc,
        )
        number(Field.TORQUE, vehicle.torqueNm, old.torqueNm, new.torqueNm)
        text(Field.OIL_GRADE, vehicle.engineOilGrade, old.engineOilGrade, new.engineOilGrade)
        number(
            Field.CARGO,
            vehicle.cargoCapacityLiters,
            old.cargoCapacityLiters,
            new.cargoCapacityLiters,
        )
        number(
            Field.SEATING,
            vehicle.seatingCapacity?.toDouble(),
            old.seatingCapacity?.toDouble(),
            new.seatingCapacity?.toDouble(),
        )
        number(
            Field.WHEELS,
            vehicle.wheelCount?.toDouble(),
            old.wheelCount?.toDouble(),
            new.wheelCount?.toDouble(),
        )
        text(Field.AXLE, vehicle.axleConfiguration, old.axleConfiguration, new.axleConfiguration)

        val label = listOfNotNull(
            record.manufacturerBrand.takeIf { it.isNotBlank() },
            record.modelName.takeIf { it.isNotBlank() },
            record.variant.takeIf { it.isNotBlank() },
            record.modelYear.takeIf { it > 0 }?.toString(),
        ).joinToString(" · ")

        return Draft(
            vehicle = vehicle,
            recordId = record.id,
            databaseVersion = databaseVersion,
            rawJson = record.rawJson,
            recordLabel = label.ifBlank { record.id },
            verificationStatus = record.verificationStatus,
            changes = changes,
            values = new,
        )
    }

    /**
     * @param applyReference field → true to take the new reference value. Any
     * field not listed keeps its current value. Conflicts default to keep when
     * the UI omits them.
     */
    fun apply(draft: Draft, applyReference: Set<Field>): Vehicle {
        val v = draft.vehicle
        val n = draft.values
        fun d(field: Field, current: Double?, next: Double?): Double? =
            if (field in applyReference) next ?: current else current
        fun i(field: Field, current: Int?, next: Int?): Int? =
            if (field in applyReference) next ?: current else current
        fun s(field: Field, current: String?, next: String?): String? =
            if (field in applyReference) next ?: current else current

        val battery = d(Field.BATTERY, v.batteryCapacity, n.batteryCapacityKwh)
        val tank = d(Field.TANK, v.tankCapacityLiters ?: v.tankCapacity, n.tankLiters)
        val overrides = JSONObject()
        draft.changes.filter { it.conflict && it.field !in applyReference }.forEach {
            overrides.put(it.field.key, "user")
        }
        return v.copy(
            subcategory = s(Field.SUBCATEGORY, v.subcategory, n.subcategory) ?: v.subcategory,
            batteryCapacity = battery,
            tankCapacityLiters = tank,
            tankCapacity = if (v.energySource == "Petrol" || v.energySource == "Diesel") tank else v.tankCapacity,
            powerKw = d(Field.POWER, v.powerKw, n.powerKw),
            engineDisplacementCc = d(Field.DISPLACEMENT, v.engineDisplacementCc, n.engineDisplacementCc),
            torqueNm = d(Field.TORQUE, v.torqueNm, n.torqueNm),
            engineOilGrade = s(Field.OIL_GRADE, v.engineOilGrade, n.engineOilGrade),
            cargoCapacityLiters = d(Field.CARGO, v.cargoCapacityLiters, n.cargoCapacityLiters),
            seatingCapacity = i(Field.SEATING, v.seatingCapacity, n.seatingCapacity),
            wheelCount = i(Field.WHEELS, v.wheelCount, n.wheelCount),
            axleConfiguration = s(Field.AXLE, v.axleConfiguration, n.axleConfiguration),
            referenceRecordId = draft.recordId,
            referenceDatabaseVersion = draft.databaseVersion,
            referenceRawJson = draft.rawJson,
            referenceOverridesJson = overrides.takeIf { it.length() > 0 }?.toString(),
        )
    }

    private fun sameText(a: String?, b: String?): Boolean {
        if (a.isNullOrBlank() && b.isNullOrBlank()) return true
        return a?.trim().equals(b?.trim(), ignoreCase = true)
    }

    private fun sameNumber(a: Double?, b: Double?): Boolean {
        if (a == null && b == null) return true
        if (a == null || b == null) return false
        return kotlin.math.abs(a - b) < 1e-6
    }

    private fun fmt(value: Double): String =
        if (value == kotlin.math.floor(value)) value.toLong().toString()
        else "%.2f".format(java.util.Locale.US, value).trimEnd('0').trimEnd('.')
}
