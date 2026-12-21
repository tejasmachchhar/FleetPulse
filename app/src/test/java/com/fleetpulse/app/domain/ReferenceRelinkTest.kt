package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.data.repo.VehicleReferenceVehicleRecord
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferenceRelinkTest {

    private fun referenceJson(
        tank: Double? = 45.0,
        power: Double? = 74.0,
        oil: String? = "SAE 10W-30",
        cargo: Double? = null,
        axle: String? = null,
    ): String = JSONObject()
        .put(
            "energy_storage",
            JSONObject().put("fuel_tank_liters", tank ?: JSONObject.NULL),
        )
        .put(
            "powertrain",
            JSONObject()
                .put("power", power ?: JSONObject.NULL)
                .put("engine_displacement_cc", 1197)
                .put("torque", 115),
        )
        .put(
            "dimensions",
            JSONObject()
                .put("cargo_capacity_liters", cargo ?: JSONObject.NULL)
                .put("seating_capacity", 5)
                .put("wheel_count", 4)
                .put("axle_configuration", axle ?: JSONObject.NULL),
        )
        .put(
            "maintenance",
            JSONObject().put("engine_oil_grade", oil ?: JSONObject.NULL),
        )
        .toString()

    private fun record(raw: String) = VehicleReferenceVehicleRecord(
        rawJson = raw,
        id = "tata_yodha_2_0_2025",
        manufacturerId = "tata",
        manufacturerName = "Tata Motors",
        manufacturerBrand = "Tata",
        modelName = "Yodha",
        officialProductName = "Tata Yodha 2.0",
        variant = "2.0",
        modelYear = 2025,
        market = "IN",
        category = "pickup_truck",
        subcategory = "pickup",
        propulsion = "ice",
        fuelType = "diesel",
        powerKw = 74.0,
        engineDisplacementCc = 1197.0,
        torqueNm = 115.0,
        fuelTankLiters = 45.0,
        batteryCapacityKwh = null,
        batteryUsableKwh = null,
        batteryVoltageV = null,
        batteryCapacityAh = null,
        seatingCapacity = 5,
        cargoCapacityLiters = null,
        wheelCount = 4,
        axleConfiguration = null,
        engineOilGrade = "SAE 10W-30",
        sources = emptyList(),
        verificationStatus = "officially_verified",
        sourceUrls = emptyList(),
    )

    private fun vehicle(raw: String?) = Vehicle(
        id = "V1",
        name = "My Truck",
        type = "Pickup",
        energySource = SOURCE_PETROL,
        regNo = "KA01AB1234",
        initialOdometer = 12_000.0,
        referenceRecordId = "old_record",
        referenceDatabaseVersion = "v1",
        referenceRawJson = raw,
        tankCapacity = 45.0,
        tankCapacityLiters = 45.0,
        powerKw = 74.0,
        engineDisplacementCc = 1197.0,
        torqueNm = 115.0,
        engineOilGrade = "SAE 10W-30",
        seatingCapacity = 5,
        wheelCount = 4,
    )

    @Test
    fun `an updated reference value applies automatically when the current value matched the old one`() {
        val draft = ReferenceRelink.draft(
            vehicle(referenceJson(power = 74.0)),
            record(referenceJson(power = 90.0)),
            "v2",
        )
        val power = draft.changes.first { it.field == ReferenceRelink.Field.POWER }
        assertFalse(power.conflict)
        assertEquals("90", power.reference)

        val applied = ReferenceRelink.apply(
            draft,
            draft.changes.filter { !it.conflict && !it.removed }.map { it.field }.toSet(),
        )
        assertEquals(90.0, applied.powerKw!!, 1e-9)
        assertEquals("v2", applied.referenceDatabaseVersion)
        assertEquals("tata_yodha_2_0_2025", applied.referenceRecordId)
    }

    @Test
    fun `a user changed value is a conflict and stays by default`() {
        val current = vehicle(referenceJson(tank = 45.0)).copy(tankCapacityLiters = 50.0, tankCapacity = 50.0)
        val draft = ReferenceRelink.draft(current, record(referenceJson(tank = 45.0)), "v2")
        val tank = draft.changes.first { it.field == ReferenceRelink.Field.TANK }
        assertTrue(tank.conflict)

        val applied = ReferenceRelink.apply(
            draft,
            draft.changes.filter { !it.conflict && !it.removed }.map { it.field }.toSet(),
        )
        assertEquals(50.0, applied.tankCapacityLiters!!, 1e-9)
        val overrides = JSONObject(applied.referenceOverridesJson!!)
        assertEquals("user", overrides.getString("fuel_tank_liters"))
    }

    @Test
    fun `choosing the reference value resolves the conflict`() {
        val current = vehicle(referenceJson(oil = "SAE 10W-30")).copy(engineOilGrade = "SAE 15W-40")
        val draft = ReferenceRelink.draft(current, record(referenceJson(oil = "SAE 5W-30")), "v2")
        val oil = draft.changes.first { it.field == ReferenceRelink.Field.OIL_GRADE }
        assertTrue(oil.conflict)

        val applied = ReferenceRelink.apply(
            draft,
            setOf(ReferenceRelink.Field.OIL_GRADE),
        )
        assertEquals("SAE 5W-30", applied.engineOilGrade)
        assertNull(applied.referenceOverridesJson)
    }

    @Test
    fun `identity and history fields are never touched by a relink`() {
        val current = vehicle(referenceJson())
        val applied = ReferenceRelink.apply(
            ReferenceRelink.draft(current, record(referenceJson(power = 90.0)), "v2"),
            setOf(ReferenceRelink.Field.POWER),
        )
        assertEquals(current.id, applied.id)
        assertEquals(current.name, applied.name)
        assertEquals(current.regNo, applied.regNo)
        assertEquals(current.initialOdometer, applied.initialOdometer, 1e-9)
    }

    @Test
    fun `a field removed from the new record keeps the user value`() {
        val draft = ReferenceRelink.draft(
            vehicle(referenceJson(cargo = 500.0)).copy(cargoCapacityLiters = 500.0),
            record(referenceJson(cargo = null)),
            "v2",
        )
        val cargo = draft.changes.first { it.field == ReferenceRelink.Field.CARGO }
        assertTrue(cargo.removed)
        val applied = ReferenceRelink.apply(draft, emptySet())
        assertEquals(500.0, applied.cargoCapacityLiters!!, 1e-9)
    }

    @Test
    fun `a manual vehicle treats existing values as user values`() {
        val draft = ReferenceRelink.draft(
            vehicle(raw = null),
            record(referenceJson(tank = 45.0)),
            "v2",
        )
        assertTrue(draft.conflicts.any { it.field == ReferenceRelink.Field.TANK })
        assertTrue(draft.conflicts.any { it.field == ReferenceRelink.Field.SEATING })
    }

    @Test
    fun `no changes produce a clean draft that only updates the link`() {
        val draft = ReferenceRelink.draft(
            vehicle(referenceJson()),
            record(referenceJson()),
            "v2",
        )
        assertTrue(draft.changes.isEmpty())
        val applied = ReferenceRelink.apply(draft, emptySet())
        assertEquals("v2", applied.referenceDatabaseVersion)
        assertNull(applied.referenceOverridesJson)
    }
}
