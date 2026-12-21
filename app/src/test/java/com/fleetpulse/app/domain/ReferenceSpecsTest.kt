package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferenceSpecsTest {

    private fun raw(
        maintenance: JSONObject = fullMaintenance(),
        status: String = "officially_verified",
    ): String = JSONObject()
        .put("manufacturer", JSONObject().put("brand", "Tata"))
        .put("model", JSONObject().put("name", "Yodha").put("variant", "2.0").put("year", 2025))
        .put("verification", JSONObject().put("status", status))
        .put(
            "sources",
            JSONArray().put(
                JSONObject()
                    .put("publisher", "Tata Motors")
                    .put("source_type", "official_manufacturer"),
            ),
        )
        .put("maintenance", maintenance)
        .toString()

    private fun fullMaintenance() = JSONObject()
        .put("tire_size_front", "215/75 R16 Radial")
        .put("tire_size_rear", "215/75 R16 Radial")
        .put("tire_pressure_front_psi", 22.0)
        .put("tire_pressure_rear_psi", "29 solo / 36 pillion")
        .put("engine_oil_grade", "SAE 10W-30")
        .put("engine_oil_capacity_liters", 0.55)
        .put("coolant_spec", "Liquid-cooled LFP pack")
        .put("filter_specs", "Fuel filter interval: 30,000 km")
        .put("service_interval_value", 20_000)
        .put("service_interval_unit", "km")
        .put("service_interval_months", 12)
        .put("service_schedule_summary", "20,000 km engine oil change interval")
        .put("warranty", "3 years / 3,00,000 km")
        .put("handbook_url", "https://example.invalid/handbook")

    private fun vehicle(rawJson: String? = raw(), oil: String? = "SAE 10W-30") = Vehicle(
        id = "V1",
        name = "Truck",
        type = "Truck",
        energySource = SOURCE_PETROL,
        referenceRecordId = if (rawJson == null) null else "ref-1",
        referenceRawJson = rawJson,
        engineOilGrade = oil,
    )

    @Test
    fun `published specs are grouped and pressures keep their text form`() {
        val sheet = ReferenceSpecs.sheet(vehicle())
        assertTrue(sheet.linked)
        assertEquals("officially_verified", sheet.verificationStatus)
        assertEquals("Tata Motors", sheet.publisher)
        assertTrue(sheet.modelLabel!!.contains("Yodha"))

        val tyres = sheet.sections.first { it.title == "Tyres" }
        assertTrue(tyres.items.any { it.label == "Rear pressure" && it.value == "29 solo / 36 pillion psi" })
        val oil = sheet.sections.first { it.title == "Engine oil" }
        assertTrue(oil.items.any { it.label == "Oil capacity" && it.value == "0.55 L" })
        val cooling = sheet.sections.first { it.title == "Cooling & filters" }
        assertTrue(cooling.items.any { it.label == "Filters" })
        val schedule = sheet.sections.first { it.title == "Service schedule" }
        assertTrue(schedule.items.any { it.label == "Service interval" })
        val ownership = sheet.sections.first { it.title == "Warranty & handbook" }
        assertTrue(ownership.items.any { it.label == "Warranty" })
    }

    @Test
    fun `missing sections say so instead of borrowing values`() {
        val empty = JSONObject()
            .put("engine_oil_grade", "SAE 5W-30")
        val sheet = ReferenceSpecs.sheet(vehicle(raw(empty)))
        val tyres = sheet.sections.first { it.title == "Tyres" }
        assertTrue(tyres.items.isEmpty())
        assertTrue(tyres.unavailableReason!!.contains("No tyre specification"))
        // The one published field is still shown; nothing else was invented.
        val oil = sheet.sections.first { it.title == "Engine oil" }
        assertEquals(1, oil.items.size)
        assertEquals("SAE 5W-30", oil.items.first().value)
    }

    @Test
    fun `manual vehicle has no linked sections and no fake values`() {
        val sheet = ReferenceSpecs.sheet(vehicle(rawJson = null))
        assertFalse(sheet.linked)
        assertTrue(sheet.sections.isEmpty())
        assertNull(sheet.interval)
    }

    @Test
    fun `user value is labelled when it differs from the reference`() {
        val sheet = ReferenceSpecs.sheet(vehicle(oil = "SAE 15W-40"))
        val userOil = sheet.userValues.first { it.label == "Oil grade" }
        assertEquals("SAE 15W-40", userOil.value)
        assertEquals("Your value", userOil.note)
    }

    @Test
    fun `completion parts use only published oil and filter data`() {
        val parts = ReferenceSpecs.completionParts(vehicle())!!
        assertTrue(parts.contains("Engine oil SAE 10W-30 · 0.55 L"))
        assertTrue(parts.contains("Filters:"))

        val bare = vehicle(JSONObject().toString())
        assertNull(ReferenceSpecs.completionParts(bare))
    }

    @Test
    fun `miles intervals are converted and the conversion is disclosed`() {
        val maint = JSONObject()
            .put("service_interval_value", 10_000)
            .put("service_interval_unit", "miles")
        val interval = ReferenceSpecs.interval(vehicle(raw(maint)))!!
        assertEquals(16_093.44, interval.everyKm!!, 1e-6)
        assertTrue(interval.conversionNote!!.contains("miles"))
    }

    @Test
    fun `category suggestion follows an explicit oil mention`() {
        assertEquals(
            ServiceSchedule.CATEGORY_OIL,
            ReferenceSpecs.suggestedCategory(vehicle()),
        )
        val routine = JSONObject().put("service_interval_months", 12)
        assertEquals(
            ServiceSchedule.CATEGORY_ROUTINE,
            ReferenceSpecs.suggestedCategory(vehicle(raw(routine))),
        )
    }

    @Test
    fun `compact line stays empty without published tyre and oil data`() {
        assertNull(ReferenceSpecs.compactLine(vehicle(JSONObject().toString())))
        assertTrue(ReferenceSpecs.compactLine(vehicle())!!.contains("215/75 R16"))
    }
}
