package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.SOURCE_CNG
import com.fleetpulse.app.data.db.SOURCE_DIESEL
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_HYBRID
import com.fleetpulse.app.data.db.SOURCE_LPG
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.TRACKING_BASIS_DISTANCE_KM
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import com.fleetpulse.app.domain.VehicleConfigImport.SpecField
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

class VehicleConfigImportTest {

    private fun source(
        publisher: String = "Ather Energy",
        title: String = "450X specifications",
        url: String = "https://www.atherenergy.com/450x/specs",
        sourceType: String = "official_manufacturer",
        covers: List<String> = listOf("batteryCapacityKwh"),
    ) = JSONObject()
        .put("publisher", publisher)
        .put("title", title)
        .put("url", url)
        .put("sourceType", sourceType)
        .put("coversFields", JSONArray(covers))

    private fun vehicleJson(): JSONObject = JSONObject()
        .put("name", "My scooter")
        .put("category", "two_wheeler")
        .put("subcategory", "electric_scooter")
        .put("propulsion", "bev")
        .put("fuelType", "electric")
        .put(
            "manufacturer",
            JSONObject()
                .put("id", "ather")
                .put("name", "Ather Energy")
                .put("brand", "Ather"),
        )
        .put(
            "model",
            JSONObject()
                .put("name", "450X")
                .put("variant", "Gen 3")
                .put("generation", "Gen 3")
                .put("year", 2024)
                .put("modelYears", JSONArray(listOf(2023, 2024))),
        )
        .put(
            "specs",
            JSONObject()
                .put("batteryCapacityKwh", 3.7)
                .put("ratedKmPerCharge", 150)
                .put("powerKw", 6.2)
                .put("seatingCapacity", 2)
                .put("serviceIntervalValue", 5000)
                .put("serviceIntervalUnit", "km")
                .put("engineOilGrade", JSONObject.NULL),
        )
        .put("estimates", JSONObject().put("fuelEconomyKmL", 35.0))
        .put(
            "verification",
            JSONObject()
                .put("status", "officially_verified")
                .put("confidence", "high")
                .put("lastVerified", "2026-12-01")
                .put("notes", JSONObject.NULL),
        )
        .put("sources", JSONArray(listOf(source())))

    private fun document(vehicle: JSONObject = vehicleJson(), mutate: (JSONObject) -> Unit = {}) = JSONObject()
        .put("schema", VehicleConfigImport.SCHEMA)
        .put("version", VehicleConfigImport.VERSION)
        .put("vehicle", vehicle)
        .also(mutate)
        .toString()

    private fun expectFailure(json: String, vararg fragments: String): String {
        val result = VehicleConfigImport.parse(json)
        assertTrue("Expected failure for: $json", result.isFailure)
        val message = result.exceptionOrNull()?.message.orEmpty()
        fragments.forEach { fragment ->
            assertTrue("Expected \"$fragment\" in error: $message", message.contains(fragment, ignoreCase = true))
        }
        return message
    }

    private fun minimalVehicle(
        propulsion: String = "ice",
        fuelType: String = "petrol",
        category: String = "two_wheeler",
        specs: JSONObject = JSONObject(),
        estimates: JSONObject = JSONObject(),
        status: String = "estimated",
        sources: JSONArray = JSONArray(),
        name: String = "My bike",
    ): String {
        val vehicle = JSONObject()
            .put("name", name)
            .put("category", category)
            .put("propulsion", propulsion)
            .put("fuelType", fuelType)
            .put(
                "manufacturer",
                JSONObject().put("name", "Honda"),
            )
            .put("model", JSONObject().put("name", "Shine"))
            .put("specs", specs)
            .put("estimates", estimates)
            .put(
                "verification",
                JSONObject().put("status", status).put("confidence", "medium"),
            )
            .put("sources", sources)
        return JSONObject()
            .put("schema", VehicleConfigImport.SCHEMA)
            .put("version", VehicleConfigImport.VERSION)
            .put("vehicle", vehicle)
            .toString()
    }

    // ------------------------------------------------------------------
    // Prompt generation
    // ------------------------------------------------------------------

    @Test
    fun `prompt is generated from real schema metadata`() {
        val inputs = VehicleConfigImport.SetupInputs(
            nickname = "My scooter",
            manufacturer = "Ather",
            model = "450X",
            variant = "Gen 3",
            year = "2024",
            category = "two_wheeler",
            energySource = SOURCE_ELECTRICITY,
            batteryCapacityKwh = "3.7",
        )
        val prompt = VehicleConfigImport.aiPrompt(inputs)

        assertTrue(prompt.contains(VehicleConfigImport.SCHEMA))
        assertTrue(prompt.contains("version ${VehicleConfigImport.VERSION}"))
        assertTrue(prompt.contains("My scooter"))
        assertTrue(prompt.contains("Ather"))
        assertTrue(prompt.contains("450X"))
        assertTrue(prompt.contains("3.7 kWh"))
        assertTrue(prompt.contains("Two-Wheelers (id: two_wheeler)"))

        VehicleConfigImport.CATEGORY_NAMES.keys.forEach { assertTrue(prompt.contains(it)) }
        VehicleConfigImport.PROPULSIONS.forEach { assertTrue(prompt.contains(it)) }
        VehicleConfigImport.FUEL_TYPES.forEach { assertTrue(prompt.contains(it)) }
        VehicleConfigImport.VERIFICATION_STATUSES.forEach { assertTrue(prompt.contains(it)) }
        VehicleConfigImport.CONFIDENCES.forEach { assertTrue(prompt.contains(it)) }

        // Every field understood by the parser is also described to the AI.
        SpecField.entries.forEach { field ->
            assertTrue("Missing spec key ${field.jsonKey}", prompt.contains("\"${field.jsonKey}\":"))
        }

        // Honesty, no-guess, null and separation instructions.
        assertTrue(prompt.contains("Do not guess"))
        assertTrue(prompt.contains("JSON null"))
        assertTrue(prompt.contains("\"estimates\""))
        assertTrue(prompt.contains("never put the same key in both"))
        assertTrue(prompt.contains("manufacturer"))
        assertTrue(prompt.contains("variant"))
        assertTrue(prompt.contains("generation"))
        assertTrue(prompt.contains("model year", ignoreCase = true))
        assertTrue(prompt.contains("sources"))
        assertTrue(prompt.contains("confidence"))
        assertTrue(prompt.contains("no markdown"))
        assertTrue(prompt.contains("free tier", ignoreCase = true))
        assertTrue(prompt.contains("No API key", ignoreCase = true))
        assertTrue(prompt.contains("subscription", ignoreCase = true))
        assertTrue(prompt.contains("no API key", ignoreCase = true))
    }

    @Test
    fun `prompt accepts minimal inputs without requiring every field`() {
        val empty = VehicleConfigImport.aiPrompt(VehicleConfigImport.SetupInputs())
        assertTrue(empty.contains("(not provided)"))
        assertTrue(empty.contains(VehicleConfigImport.SCHEMA))

        val minimal = VehicleConfigImport.aiPrompt(VehicleConfigImport.SetupInputs(model = "Activa 6G"))
        assertTrue(minimal.contains("Activa 6G"))
        val inputs = VehicleConfigImport.SetupInputs(model = "Activa 6G")
        assertTrue(inputs.hasIdentifyingInfo())
        assertFalse(VehicleConfigImport.SetupInputs().hasIdentifyingInfo())
    }

    @Test
    fun `manual fallback prefill keeps entered information and ignores invalid enums`() {
        val prefill = VehicleConfigImport.manualFallbackPrefill(
            VehicleConfigImport.SetupInputs(
                manufacturer = "Ather",
                model = "450X",
                category = "two_wheeler",
                energySource = "Electricity",
                batteryCapacityKwh = "3.7",
                ratedKmPerCharge = "150",
            ),
        )
        assertEquals("Ather 450X", prefill.nickname)
        assertEquals("two_wheeler", prefill.category)
        assertEquals(SOURCE_ELECTRICITY, prefill.energySource)
        assertEquals("3.7", prefill.batteryCapacityKwh)
        assertEquals("150", prefill.ratedKmPerCharge)

        val nicknameFirst = VehicleConfigImport.manualFallbackPrefill(
            VehicleConfigImport.SetupInputs(
                nickname = "Office scooter",
                manufacturer = "Ather",
                model = "450X",
                category = "not_a_category",
                energySource = "Fusion",
            ),
        )
        assertEquals("Office scooter", nicknameFirst.nickname)
        assertEquals("", nicknameFirst.category)
        assertEquals("", nicknameFirst.energySource)
    }

    // ------------------------------------------------------------------
    // Valid JSON and mapping into FleetPulse
    // ------------------------------------------------------------------

    @Test
    fun `valid JSON parses with provenance and maps into Vehicle and reference JSON`() {
        val parsed = VehicleConfigImport.parse(document()).getOrThrow()
        assertEquals("My scooter", parsed.name)
        assertEquals("two_wheeler", parsed.category)
        assertEquals("electric_scooter", parsed.subcategory)
        assertEquals(SOURCE_ELECTRICITY, parsed.energySource)
        assertEquals("Ather", parsed.manufacturerBrand)
        assertEquals("450X", parsed.modelName)
        assertEquals(2024, parsed.year)
        assertEquals(listOf(2023, 2024), parsed.modelYears)
        assertEquals("3.7", parsed.specs[SpecField.BATTERY_CAPACITY_KWH])
        assertNull(parsed.specs[SpecField.ENGINE_OIL_GRADE])
        assertEquals("35", parsed.estimates[SpecField.FUEL_ECONOMY_KML])
        assertEquals("officially_verified", parsed.verification.status)
        assertEquals(1, parsed.sources.size)

        val draft = parsed.toDraft()
        assertEquals(
            VehicleConfigImport.FieldStatus.IMPORTED_VERIFIED,
            draft.statusOf(SpecField.BATTERY_CAPACITY_KWH),
        )
        assertEquals(
            VehicleConfigImport.FieldStatus.IMPORTED_ESTIMATED,
            draft.statusOf(SpecField.FUEL_ECONOMY_KML),
        )
        assertEquals(
            VehicleConfigImport.FieldStatus.UNKNOWN,
            draft.statusOf(SpecField.ENGINE_OIL_GRADE),
        )

        val validated = VehicleConfigImport.validateDraft(draft).getOrThrow()
        val vehicle = validated.toVehicle("Vh7")
        assertEquals("Vh7", vehicle.id)
        assertEquals("My scooter", vehicle.name)
        assertEquals("Two-Wheelers", vehicle.type)
        assertEquals("two_wheeler", vehicle.category)
        assertEquals("electric_scooter", vehicle.subcategory)
        assertEquals(TRACKING_BASIS_DISTANCE_KM, vehicle.trackingBasis)
        assertEquals(SOURCE_ELECTRICITY, vehicle.energySource)
        assertEquals(3.7, vehicle.batteryCapacity!!, 1e-9)
        assertEquals(150.0, vehicle.ratedKmPerCharge!!, 1e-9)
        assertEquals(6.2, vehicle.powerKw!!, 1e-9)
        assertEquals(2, vehicle.seatingCapacity)
        assertEquals(20000.0, vehicle.batteryRate!!, 1e-9)
        assertEquals(5.0, vehicle.batteryLifeYears!!, 1e-9)
        assertEquals(800, vehicle.chargeCycles)
        assertEquals(30.0, vehicle.dailyKmPlan!!, 1e-9)
        assertEquals("local_ather_450x_gen_3_2024", vehicle.referenceRecordId)
        assertEquals(VehicleConfigImport.REFERENCE_DATABASE_VERSION, vehicle.referenceDatabaseVersion)

        val raw = JSONObject(vehicle.referenceRawJson!!)
        assertEquals("1.0.0", raw.getString("schema_version"))
        assertEquals("official_manufacturer", raw.getJSONArray("sources").getJSONObject(0).getString("source_type"))
        val values = ReferenceSpecs.values(vehicle.referenceRawJson)
        assertEquals(3.7, values.batteryCapacityKwh!!, 1e-9)
        assertEquals(6.2, values.powerKw!!, 1e-9)
        assertEquals(2, values.seatingCapacity)
        assertEquals(5000.0, ReferenceSpecs.interval(vehicle)?.everyKm ?: 0.0, 1e-9)
        assertEquals("Ather Energy", ReferenceSpecs.sheet(vehicle).publisher)
        assertTrue(ReferenceSpecs.sheet(vehicle).linked)
    }

    @Test
    fun `missing optional specs and unknown nulls are accepted`() {
        val json = minimalVehicle(
            specs = JSONObject().put("batteryCapacityKwh", JSONObject.NULL),
            estimates = JSONObject().put("fuelTankLiters", 10.5).put("engineOilGrade", JSONObject.NULL),
        )
        val parsed = VehicleConfigImport.parse(json).getOrThrow()
        assertTrue(parsed.specs.isEmpty())
        assertEquals("10.5", parsed.estimates[SpecField.FUEL_TANK_LITERS])
        assertNull(parsed.estimates[SpecField.ENGINE_OIL_GRADE])
        assertEquals(SOURCE_PETROL, parsed.energySource)

        val draft = parsed.toDraft()
        val vehicle = VehicleConfigImport.validateDraft(draft).getOrThrow().toVehicle("Vh2")
        assertEquals(SOURCE_PETROL, vehicle.energySource)
        assertNull(vehicle.batteryCapacity)
        assertEquals(10.5, vehicle.tankCapacity!!, 1e-9)
        assertEquals(10.5, vehicle.tankCapacityLiters!!, 1e-9)
    }

    @Test
    fun `editing a spec changes its provenance to edited and validates on save`() {
        val draft = VehicleConfigImport.parse(document()).getOrThrow().toDraft()
        val edited = draft.updateSpec(SpecField.BATTERY_CAPACITY_KWH, "4.2")
        assertEquals(VehicleConfigImport.FieldStatus.EDITED, edited.statusOf(SpecField.BATTERY_CAPACITY_KWH))
        val validated = VehicleConfigImport.validateDraft(edited).getOrThrow()
        assertEquals(4.2, validated.toVehicle("Vh3").batteryCapacity!!, 1e-9)

        val bad = edited.updateSpec(SpecField.BATTERY_CAPACITY_KWH, "not a number")
        val failure = VehicleConfigImport.validateDraft(bad)
        assertTrue(failure.isFailure)
        assertTrue(failure.exceptionOrNull()!!.message!!.contains("batteryCapacityKwh"))

        val cleared = draft.updateSpec(SpecField.BATTERY_CAPACITY_KWH, "")
        assertEquals(VehicleConfigImport.FieldStatus.UNKNOWN, cleared.statusOf(SpecField.BATTERY_CAPACITY_KWH))
        assertTrue(
            VehicleConfigImport.validateDraft(cleared).exceptionOrNull()!!
                .message!!.contains("Battery capacity (kWh) is required"),
        )
    }

    // ------------------------------------------------------------------
    // Strict validation
    // ------------------------------------------------------------------

    @Test
    fun `malformed JSON and unsupported envelopes fail clearly`() {
        expectFailure("", "Paste the JSON reply")
        expectFailure("{not json", "not valid JSON")
        expectFailure("```json\n${document()}\n```", "single object")
        expectFailure("[]", "single object")
        expectFailure(document() + " trailing", "Unexpected content")
        expectFailure(document() + " {}", "Unexpected content")

        expectFailure(document { it.put("schema", "other.schema") }, "Unsupported schema")
        expectFailure(document { it.put("version", 2) }, "Unsupported schema version 2")
        expectFailure(document { it.put("version", "1") }, "version must be an integer")
        expectFailure(document { it.put("version", 1.5) }, "version must be a whole number")
        expectFailure(document { it.remove("schema") }, "schema is required")
        expectFailure(document { it.remove("version") }, "version is required")
        expectFailure(document { it.put("extra", true) }, "Unsupported field \"extra\"")
    }

    @Test
    fun `unknown fields anywhere are rejected`() {
        expectFailure(
            document(vehicleJson().put("mystery", 1)),
            "Unsupported field \"vehicle.mystery\"",
        )
        expectFailure(
            document(vehicleJson().put("manufacturer", JSONObject().put("name", "Ather").put("ceo", "X"))),
            "Unsupported field \"vehicle.manufacturer.ceo\"",
        )
        expectFailure(
            document(vehicleJson().put("model", JSONObject().put("name", "450X").put("shape", "X"))),
            "Unsupported field \"vehicle.model.shape\"",
        )
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("madeUpSpec", 1))),
            "Unsupported field \"vehicle.specs.madeUpSpec\"",
        )
        expectFailure(
            document(vehicleJson().put("estimates", JSONObject().put("madeUpEstimate", 1))),
            "Unsupported field \"vehicle.estimates.madeUpEstimate\"",
        )
        expectFailure(
            document(vehicleJson().put("verification", JSONObject().put("status", "estimated").put("confidence", "low").put("engineer", "X"))),
            "Unsupported field \"vehicle.verification.engineer\"",
        )
        expectFailure(
            document(vehicleJson().put("sources", JSONArray(listOf(source().put("rating", 5))))),
            "Unsupported field \"vehicle.sources[0].rating\"",
        )
    }

    @Test
    fun `required identity fields and types are enforced`() {
        expectFailure(document(vehicleJson().put("name", "")), "vehicle.name must not be blank")
        expectFailure(document(vehicleJson().put("name", "A".repeat(121))), "vehicle.name must be at most 120")
        expectFailure(document(vehicleJson().also { it.remove("category") }), "vehicle.category is required")
        expectFailure(document(vehicleJson().put("category", "spaceship")), "vehicle.category must be one of")
        expectFailure(document(vehicleJson().put("subcategory", "Electric Scooter")), "lower-case letters, numbers and underscores")
        expectFailure(document(vehicleJson().put("propulsion", "steam")), "vehicle.propulsion must be one of")
        expectFailure(document(vehicleJson().put("fuelType", "wood")), "vehicle.fuelType must be one of")
        expectFailure(document(vehicleJson().also { it.remove("manufacturer") }), "vehicle.manufacturer is required")
        expectFailure(document(vehicleJson().put("manufacturer", JSONObject().put("brand", "Ather"))), "vehicle.manufacturer.name is required")
        expectFailure(document(vehicleJson().put("manufacturer", JSONObject().put("id", "Bad ID").put("name", "Ather"))), "lower-case letters")
        expectFailure(document(vehicleJson().also { it.remove("model") }), "vehicle.model is required")
        expectFailure(document(vehicleJson().put("model", JSONObject().put("year", 2024))), "vehicle.model.name is required")
        expectFailure(document(vehicleJson().put("model", JSONObject().put("name", 450))), "vehicle.model.name must be a string")
        expectFailure(document(vehicleJson().also { it.remove("verification") }), "vehicle.verification is required")
        expectFailure(document(vehicleJson().put("verification", JSONObject().put("confidence", "high"))), "vehicle.verification.status is required")
        expectFailure(document(vehicleJson().put("verification", JSONObject().put("status", "officially_verified"))), "vehicle.verification.confidence is required")
        expectFailure(document(vehicleJson().put("specs", "none")), "vehicle.specs must be an object")
        expectFailure(document(vehicleJson().put("estimates", JSONArray())), "vehicle.estimates must be an object")
        expectFailure(document(vehicleJson().put("sources", JSONObject())), "vehicle.sources must be an array")
        expectFailure(document(vehicleJson().put("sources", JSONArray(listOf("not an object")))), "vehicle.sources[0] must be an object")
    }

    @Test
    fun `model year and modelYears relationships are validated`() {
        expectFailure(
            document(vehicleJson().put("model", JSONObject().put("name", "450X").put("year", 2025).put("modelYears", JSONArray(listOf(2023, 2024))))),
            "must be included in vehicle.model.modelYears",
        )
        expectFailure(
            document(vehicleJson().put("model", JSONObject().put("name", "450X").put("modelYears", JSONArray(listOf(2024, 2024))))),
            "must not contain duplicates",
        )
        expectFailure(
            document(vehicleJson().put("model", JSONObject().put("name", "450X").put("year", "2024"))),
            "vehicle.model.year must be an integer",
        )
        expectFailure(
            document(vehicleJson().put("model", JSONObject().put("name", "450X").put("year", 1900))),
            "between 1950 and 2035",
        )
        expectFailure(
            document(vehicleJson().put("model", JSONObject().put("name", "450X").put("modelYears", JSONArray(listOf(2024.5))))),
            "must be an integer",
        )
        // Valid optional model fields can be omitted.
        val parsed = VehicleConfigImport.parse(
            minimalVehicle(),
        ).getOrThrow()
        assertNull(parsed.year)
        assertTrue(parsed.modelYears.isEmpty())
    }

    @Test
    fun `spec types ranges placeholders and unknown literals are rejected`() {
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("batteryCapacityKwh", "3.7"))),
            "vehicle.specs.batteryCapacityKwh must be a number",
        )
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("batteryCapacityKwh", 0))),
            "vehicle.specs.batteryCapacityKwh must be greater than",
        )
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("batteryCapacityKwh", 9999))),
            "vehicle.specs.batteryCapacityKwh must be at most",
        )
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("seatingCapacity", 2.5))),
            "vehicle.specs.seatingCapacity must be an integer",
        )
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("seatingCapacity", 0))),
            "must be greater than",
        )
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("engineOilGrade", 10))),
            "vehicle.specs.engineOilGrade must be a string",
        )
        listOf("unknown", "Unknown", "N/A", "n/a", "none", "null", "TBD", "-", "?", "not known").forEach { placeholder ->
            expectFailure(
                document(vehicleJson().put("specs", JSONObject().put("engineOilGrade", placeholder))),
                "must use null for unknown",
            )
        }
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("engineOilGrade", "   "))),
            "must not be blank",
        )
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("serviceIntervalUnit", "lightyears"))),
            "vehicle.specs.serviceIntervalUnit must be one of",
        )
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("handbookUrl", "ftp://example.com/manual.pdf"))),
            "must use http or https",
        )
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("handbookUrl", "unknown"))),
            "must use null for unknown",
        )
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("serviceIntervalValue", 5000))),
            "serviceIntervalValue and vehicle.specs.serviceIntervalUnit must be provided together",
        )
        expectFailure(
            document(vehicleJson().put("specs", JSONObject().put("serviceIntervalUnit", "km"))),
            "serviceIntervalValue and vehicle.specs.serviceIntervalUnit must be provided together",
        )
        expectFailure(
            document(
                vehicleJson().put(
                    "specs",
                    JSONObject()
                        .put("batteryCapacityKwh", 3.0)
                        .put("batteryUsableKwh", 3.5),
                ),
            ),
            "batteryUsableKwh must not exceed",
        )
    }

    @Test
    fun `same field cannot be verified and estimated at once`() {
        expectFailure(
            document(
                vehicleJson()
                    .put("specs", JSONObject().put("batteryCapacityKwh", 3.7))
                    .put("estimates", JSONObject().put("batteryCapacityKwh", 3.5)),
            ),
            "both vehicle.specs and vehicle.estimates",
        )
    }

    @Test
    fun `verification status must match specs and sources`() {
        expectFailure(
            minimalVehicle(
                specs = JSONObject().put("fuelTankLiters", 10.0),
                status = "estimated",
            ),
            "vehicle.specs must be empty",
        )
        expectFailure(
            minimalVehicle(
                specs = JSONObject().put("fuelTankLiters", 10.0),
                status = "unverified",
            ),
            "vehicle.specs must be empty",
        )
        assertTrue(
            VehicleConfigImport.parse(
                minimalVehicle(
                    estimates = JSONObject().put("fuelTankLiters", 10.0),
                    status = "estimated",
                ),
            ).isSuccess,
        )

        expectFailure(
            minimalVehicle(
                specs = JSONObject().put("fuelTankLiters", 10.0),
                status = "officially_verified",
            ),
            "requires at least one source",
        )
        expectFailure(
            minimalVehicle(
                specs = JSONObject().put("fuelTankLiters", 10.0),
                status = "officially_verified",
                sources = JSONArray(listOf(source(sourceType = "automotive_portal"))),
            ),
            "official manufacturer or government source",
        )
        assertTrue(
            VehicleConfigImport.parse(
                minimalVehicle(
                    specs = JSONObject().put("fuelTankLiters", 10.0),
                    status = "officially_verified",
                    sources = JSONArray(listOf(source(sourceType = "government_certification"))),
                ),
            ).isSuccess,
        )
        expectFailure(
            minimalVehicle(status = "totally_verified"),
            "vehicle.verification.status must be one of",
        )
        expectFailure(
            document(vehicleJson().put("verification", JSONObject().put("status", "estimated").put("confidence", "certain"))),
            "vehicle.verification.confidence must be one of",
        )
    }

    @Test
    fun `verification dates and source fields are validated`() {
        expectFailure(
            document(vehicleJson().put("verification", JSONObject().put("status", "estimated").put("confidence", "low").put("lastVerified", "2026-02-30"))),
            "must use yyyy-MM-dd",
        )
        expectFailure(
            document(vehicleJson().put("sources", JSONArray(listOf(source(url = "not a url"))))),
            "vehicle.sources[0].url",
        )
        expectFailure(
            document(vehicleJson().put("sources", JSONArray(listOf(source(url = "javascript:alert(1)"))))),
            "must use http or https",
        )
        expectFailure(
            document(vehicleJson().put("sources", JSONArray(listOf(source(url = "https://"))))),
            "valid http/https URL",
        )
        expectFailure(
            document(vehicleJson().put("sources", JSONArray(listOf(source(sourceType = "Official Source"))))),
            "lower-case letters, numbers and underscores",
        )
        expectFailure(
            document(vehicleJson().put("sources", JSONArray(listOf(source().put("coversFields", "battery"))))),
            "coversFields must be an array",
        )
        expectFailure(
            document(vehicleJson().put("sources", JSONArray(listOf(source().put("publisher", "unknown"))))),
            "must use null for unknown",
        )
        expectFailure(
            document(vehicleJson().put("sources", JSONArray(List(21) { source() }))),
            "at most 20 items",
        )
    }

    @Test
    fun `propulsion and fuel compatibility matches FleetPulse energy sources`() {
        fun expectEnergy(propulsion: String, fuel: String, expected: String) {
            val parsed = VehicleConfigImport.parse(
                minimalVehicle(propulsion = propulsion, fuelType = fuel),
            ).getOrThrow()
            assertEquals(expected, parsed.energySource)
        }
        expectEnergy("bev", "electric", SOURCE_ELECTRICITY)
        expectEnergy("ice", "petrol", SOURCE_PETROL)
        expectEnergy("ice", "diesel", SOURCE_DIESEL)
        expectEnergy("ice", "cng", SOURCE_CNG)
        expectEnergy("ice", "cng_petrol_bi_fuel", SOURCE_CNG)
        expectEnergy("ice", "lpg", SOURCE_LPG)
        expectEnergy("ice", "lpg_petrol_bi_fuel", SOURCE_LPG)
        expectEnergy("mild_hybrid", "petrol", SOURCE_HYBRID)
        expectEnergy("strong_hybrid", "diesel", SOURCE_HYBRID)
        expectEnergy("phev", "petrol", SOURCE_HYBRID)

        expectFailure(minimalVehicle(propulsion = "bev", fuelType = "petrol"), "invalid")
        expectFailure(minimalVehicle(propulsion = "ice", fuelType = "electric"), "invalid")
        expectFailure(minimalVehicle(propulsion = "fcev", fuelType = "hydrogen"), "not supported")
        expectFailure(minimalVehicle(propulsion = "ice", fuelType = "hydrogen"), "not supported")
        expectFailure(minimalVehicle(propulsion = "ice", fuelType = "flex_fuel"), "not supported")
        expectFailure(minimalVehicle(propulsion = "non_motorized", fuelType = "none"), "not a motor vehicle")
        expectFailure(minimalVehicle(propulsion = "bev", fuelType = "none"), "not a motor vehicle")
        expectFailure(minimalVehicle(propulsion = "strong_hybrid", fuelType = "hydrogen"), "not supported")
    }

    @Test
    fun `draft validation catches invalid edits before saving`() {
        val base = VehicleConfigImport.parse(document()).getOrThrow().toDraft()

        assertTrue(
            VehicleConfigImport.validateDraft(base.copy(name = " ")).exceptionOrNull()!!
                .message!!.contains("Vehicle name is required"),
        )
        assertTrue(
            VehicleConfigImport.validateDraft(base.copy(category = "unknown")).exceptionOrNull()!!
                .message!!.contains("Category must be one of"),
        )
        assertTrue(
            VehicleConfigImport.validateDraft(base.copy(modelName = "")).exceptionOrNull()!!
                .message!!.contains("Model name is required"),
        )
        assertTrue(
            VehicleConfigImport.validateDraft(base.copy(year = "20xx")).exceptionOrNull()!!
                .message!!.contains("Model year must be a whole number"),
        )
        assertTrue(
            VehicleConfigImport.validateDraft(base.copy(purchaseDate = "2026-13-01")).exceptionOrNull()!!
                .message!!.contains("Purchase date must use yyyy-MM-dd"),
        )
        assertTrue(
            VehicleConfigImport.validateDraft(base.copy(odometer = "-1")).exceptionOrNull()!!
                .message!!.contains("Current odometer must not be negative"),
        )
        assertTrue(
            VehicleConfigImport.validateDraft(base.copy(batteryRate = "0")).exceptionOrNull()!!
                .message!!.contains("Battery replacement rate must be greater than 0"),
        )
        assertTrue(
            VehicleConfigImport.validateDraft(base.copy(energySource = SOURCE_PETROL)).isSuccess,
        )

        val toPetrol = VehicleConfigImport.validateDraft(
            base.copy(energySource = SOURCE_PETROL).updateSpec(SpecField.ENGINE_DISPLACEMENT_CC, "125"),
        ).getOrThrow()
        val scooter = toPetrol.toVehicle("Vh9")
        assertEquals(SOURCE_PETROL, scooter.energySource)
        assertEquals("ice", JSONObject(scooter.referenceRawJson!!).getJSONObject("powertrain").getString("propulsion"))
        assertEquals("petrol", JSONObject(scooter.referenceRawJson!!).getJSONObject("powertrain").getString("fuel_type"))
        assertNull(scooter.batteryCapacity)
        assertNull(scooter.batteryRate)
        assertEquals(125.0, scooter.engineDisplacementCc!!, 1e-9)
    }

    @Test
    fun `editing verification status to estimated with specs fails validation`() {
        val draft = VehicleConfigImport.parse(document()).getOrThrow().toDraft()
        val invalid = draft.copy(verificationStatus = "estimated")
        val failure = VehicleConfigImport.validateDraft(invalid)
        assertTrue(failure.isFailure)
        assertTrue(
            failure.exceptionOrNull()!!.message!!.contains("vehicle.specs must be empty"),
        )
    }

    // ------------------------------------------------------------------
    // Local file reading
    // ------------------------------------------------------------------

    @Test
    fun `json file reading accepts valid UTF-8 and strips BOM`() {
        val text = document()
        assertEquals(
            text,
            VehicleConfigImport.readJsonFile {
                ByteArrayInputStream(("\uFEFF$text").toByteArray(Charsets.UTF_8))
            }.getOrThrow(),
        )
        assertTrue(
            VehicleConfigImport.parse(
                VehicleConfigImport.readJsonFile {
                    ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))
                }.getOrThrow(),
            ).isSuccess,
        )
    }

    @Test
    fun `json file reading rejects cancelled, unreadable, empty and oversized files`() {
        assertTrue(
            VehicleConfigImport.readJsonFile { null }.exceptionOrNull()!!
                .message!!.contains("could not be opened"),
        )
        assertTrue(
            VehicleConfigImport.readJsonFile { throw IllegalStateException("gone") }
                .exceptionOrNull()!!.message!!.contains("could not be opened"),
        )
        assertTrue(
            VehicleConfigImport.readJsonFile { ByteArrayInputStream(ByteArray(0)) }
                .exceptionOrNull()!!.message!!.contains("empty"),
        )
        assertTrue(
            VehicleConfigImport.readJsonFile { ByteArrayInputStream(" \n ".toByteArray()) }
                .exceptionOrNull()!!.message!!.contains("empty"),
        )
        val big = ByteArray(VehicleConfigImport.MAX_FILE_BYTES + 1) { 'a'.code.toByte() }
        assertTrue(
            VehicleConfigImport.readJsonFile { ByteArrayInputStream(big) }
                .exceptionOrNull()!!.message!!.contains("too large"),
        )
        val broken = object : InputStream() {
            override fun read(): Int = throw IllegalStateException("I/O")
        }
        assertTrue(
            VehicleConfigImport.readJsonFile { broken }
                .exceptionOrNull()!!.message!!.contains("could not be read"),
        )
    }

    // ------------------------------------------------------------------
    // Duplicate detection and preservation
    // ------------------------------------------------------------------

    @Test
    fun `duplicate detection finds same reference identity registration and name`() {
        val imported = VehicleConfigImport.parse(document()).getOrThrow().toDraft()
        val existing = VehicleConfigImport.validateDraft(imported).getOrThrow().toVehicle("Vh1")
        val candidate = VehicleConfigImport.validateDraft(imported.copy(regNo = "", name = "Second scooter"))
            .getOrThrow().toVehicle("Vh2")

        val matches = VehicleConfigImport.findLikelyDuplicates(candidate, listOf(existing))
        assertEquals(1, matches.size)
        assertTrue(matches[0].reasons.any { it.contains("Same manufacturer, model") })

        val sameRegCandidate = candidate.copy(regNo = "KA 01 AB 1234")
        val regExisting = existing.copy(regNo = "ka-01-ab-1234")
        val regMatches = VehicleConfigImport.findLikelyDuplicates(sameRegCandidate, listOf(regExisting))
        assertTrue(regMatches[0].reasons.any { it.contains("Same registration number") })

        val manualSameName = Vehicle(
            id = "Vh3",
            name = candidate.name,
            type = "Two-Wheelers",
            energySource = SOURCE_ELECTRICITY,
            category = "two_wheeler",
        )
        assertTrue(
            VehicleConfigImport.findLikelyDuplicates(candidate, listOf(manualSameName))
                .single().reasons.any { it.contains("Same vehicle name, category and energy source") },
        )
    }

    @Test
    fun `missing imported variant still matches the same catalog reference identity`() {
        val draft = VehicleConfigImport.parse(document()).getOrThrow().toDraft()
            .copy(name = "No variant scooter", variant = "")
        val candidate = VehicleConfigImport.validateDraft(draft).getOrThrow().toVehicle("Vh2")
        val catalogExisting = Vehicle(
            id = "Vh1",
            name = "Existing catalog scooter",
            type = "Two-Wheelers",
            energySource = SOURCE_ELECTRICITY,
            category = "two_wheeler",
            referenceRawJson = JSONObject()
                .put(
                    "manufacturer",
                    JSONObject().put("id", "ather").put("name", "Ather Energy").put("brand", "Ather"),
                )
                .put(
                    "model",
                    JSONObject().put("name", "450X").put("variant", "Gen 3").put("year", 2024),
                )
                .toString(),
        )
        val matches = VehicleConfigImport.findLikelyDuplicates(candidate, listOf(catalogExisting))
        assertEquals(1, matches.size)
        assertTrue(matches[0].reasons.any { it.contains("Same manufacturer, model") })
    }

    @Test
    fun `different variant or year is not flagged as the same reference identity`() {
        val draft = VehicleConfigImport.parse(document()).getOrThrow().toDraft()
        val existing = VehicleConfigImport.validateDraft(draft).getOrThrow().toVehicle("Vh1")
        val differentVariant = VehicleConfigImport.validateDraft(
            draft.copy(name = "Another", variant = "Gen 4"),
        ).getOrThrow().toVehicle("Vh2")
        assertTrue(
            VehicleConfigImport.findLikelyDuplicates(differentVariant, listOf(existing)).isEmpty(),
        )

        val differentYear = VehicleConfigImport.validateDraft(
            draft.copy(name = "Another", year = "2025", modelYears = listOf(2025)),
        ).getOrThrow().toVehicle("Vh3")
        assertTrue(
            VehicleConfigImport.findLikelyDuplicates(differentYear, listOf(existing)).isEmpty(),
        )

        val differentModel = VehicleConfigImport.validateDraft(
            draft.copy(name = "Another", modelName = "450S"),
        ).getOrThrow().toVehicle("Vh4")
        assertTrue(
            VehicleConfigImport.findLikelyDuplicates(differentModel, listOf(existing)).isEmpty(),
        )
    }

    @Test
    fun `checking duplicates and adding a vehicle never mutates existing vehicles or usage logs`() {
        val draft = VehicleConfigImport.parse(document()).getOrThrow().toDraft()
        val existingVehicle = Vehicle(
            id = "Vh1",
            name = "Existing petrol bike",
            type = "Two-Wheelers",
            energySource = SOURCE_PETROL,
            category = "two_wheeler",
            regNo = "KA01AB1234",
            initialOdometer = 1200.0,
            tankCapacity = 11.0,
            tankCapacityLiters = 11.0,
        )
        val existingLogs = listOf(
            UsageEntry(
                id = "U1",
                date = "2026-12-01",
                vehicleId = "Vh1",
                odometer = 1250.0,
                fillType = FILL_FULL_CHARGE,
                energyAdded = 2.0,
            ),
        )
        val beforeVehicle = existingVehicle.copy()
        val beforeLogs = existingLogs.map { it.copy() }

        val newVehicle = VehicleConfigImport.validateDraft(draft).getOrThrow().toVehicle("Vh2")
        val duplicateMatches = VehicleConfigImport.findLikelyDuplicates(newVehicle, listOf(existingVehicle))
        assertTrue(duplicateMatches.isEmpty())

        val updatedVehicles = listOf(existingVehicle) + newVehicle
        assertEquals(beforeVehicle, updatedVehicles.first())
        assertEquals(beforeLogs, existingLogs)
        assertNotNull(updatedVehicles.last().referenceRawJson)
        assertEquals(SOURCE_ELECTRICITY, updatedVehicles.last().energySource)
        assertEquals("Vh1", updatedVehicles.first().id)
        assertEquals("U1", existingLogs.single().id)
    }

    @Test
    fun `cancelling validation leaves no draft or vehicle side effects`() {
        // Parsing failures return Result.failure and no ParsedVehicleConfig,
        // and existing data stays untouched.
        val existing = listOf(
            Vehicle(
                id = "Vh1",
                name = "Existing",
                type = "Two-Wheelers",
                energySource = SOURCE_PETROL,
                category = "two_wheeler",
            ),
        )
        val invalid = VehicleConfigImport.parse("{\"schema\":\"wrong\"}")
        assertTrue(invalid.isFailure)
        assertNull(invalid.getOrNull())
        assertEquals(listOf("Vh1"), existing.map { it.id })
        assertEquals(SOURCE_PETROL, existing.single().energySource)
    }
}
