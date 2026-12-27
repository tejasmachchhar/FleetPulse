package com.fleetpulse.app.domain

import com.fleetpulse.app.data.db.FILL_FULL_CHARGE
import com.fleetpulse.app.data.db.FILL_FULL_TANK
import com.fleetpulse.app.data.db.FILL_RIDE_ONLY
import com.fleetpulse.app.data.db.PriceEntry
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.data.db.SOURCE_PETROL
import com.fleetpulse.app.data.db.SettingsEntity
import com.fleetpulse.app.data.db.UsageEntry
import com.fleetpulse.app.data.db.Vehicle
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UsageImportTest {

    private val ref = LocalDate.parse("2026-12-11")

    private val ev = Vehicle(
        id = "E1", name = "EV", type = "Electric Bike", energySource = SOURCE_ELECTRICITY,
        initialOdometer = 0.0, batteryCapacity = 3.0, ratedKmPerCharge = 100.0,
    )
    private val petrol = Vehicle(
        id = "P1", name = "Petrol", type = "Petrol Bike", energySource = SOURCE_PETROL,
        initialOdometer = 0.0, tankCapacity = 11.0,
    )
    private val vehicles = listOf(ev, petrol)
    private val prices = listOf(
        PriceEntry("e", SOURCE_ELECTRICITY, "2026-01-01", 10.0),
        PriceEntry("p", SOURCE_PETROL, "2026-01-01", 100.0),
    )
    private val settings = SettingsEntity()

    private fun row(
        date: String = "2026-12-01",
        vehicleId: String = "E1",
        fillType: String = FILL_FULL_CHARGE,
        fillTypeSource: String? = UsageImport.FILL_TYPE_SOURCE_EXPLICIT,
        odometer: Double? = 0.0,
        energyAdded: Double? = 2.0,
        extra: (JSONObject) -> Unit = {},
    ) = JSONObject().apply {
        put("date", date)
        put("vehicleId", vehicleId)
        put("fillType", fillType)
        fillTypeSource?.let { put("fillTypeSource", it) }
        odometer?.let { put("odometer", it) }
        energyAdded?.let { put("energyAdded", it) }
        extra(this)
    }

    private fun document(vararg rows: JSONObject) = JSONObject()
        .put("schema", UsageImport.SCHEMA)
        .put("version", UsageImport.VERSION)
        .put("entries", JSONArray(rows.toList()))
        .toString()

    private fun legacyDocument(vararg rows: JSONObject) = JSONObject()
        .put("schema", UsageImport.SCHEMA_V1)
        .put("version", UsageImport.VERSION_V1)
        .put("entries", JSONArray(rows.toList()))
        .toString()

    private fun preview(
        json: String,
        existing: List<UsageEntry> = emptyList(),
        selectedVehicleIds: Set<String>? = null,
    ) = UsageImport.parse(
        json = json,
        vehicles = vehicles,
        existing = existing,
        settings = settings,
        priceHistory = prices,
        referenceDate = ref,
        selectedVehicleIds = selectedVehicleIds,
    )

    @Test
    fun `valid document becomes a preview with generated ids`() {
        val json = document(
            row(
                extra = {
                    it.put("socBefore", 20.0)
                    it.put("socAfter", 100.0)
                    it.put("remarks", "dashboard reading")
                },
            ),
            row(date = "2026-12-02", vehicleId = "P1", fillType = FILL_FULL_TANK, odometer = 100.0, energyAdded = 5.0),
        )
        val result = preview(json).getOrThrow()
        assertEquals(2, result.totalCount)
        assertEquals(2, result.validEntries.size)
        assertEquals(0, result.invalidCount)
        assertEquals(0, result.duplicateCount)

        val importedEv = result.validEntries.first()
        assertEquals("2026-12-01", importedEv.date)
        assertEquals(20.0, importedEv.socBefore!!, 1e-9)
        assertEquals(100.0, importedEv.socAfter!!, 1e-9)
        assertEquals("dashboard reading", importedEv.remarks)
        assertTrue(importedEv.id.startsWith("import_"))
        assertEquals(2, result.validEntries.map { it.id }.toSet().size)
    }

    @Test
    fun `invalid rows are reported without blocking valid rows`() {
        val json = document(
            row(),
            row(date = "2026-02-30"),
            row(vehicleId = "NOPE"),
            row(vehicleId = "P1", fillType = FILL_FULL_CHARGE),
            row(
                fillType = FILL_RIDE_ONLY,
                energyAdded = null,
                extra = { it.put("unitPrice", 8.0) },
            ),
            row(odometer = -5.0),
        )
        val result = preview(json).getOrThrow()
        assertEquals(6, result.totalCount)
        assertEquals(1, result.validEntries.size)
        assertEquals(5, result.invalidCount)
        assertEquals(0, result.duplicateCount)
        val messages = result.rows.flatMap { it.messages }.joinToString(" ")
        assertTrue(messages.contains("not a valid yyyy-MM-dd"))
        assertTrue(messages.contains("Unknown vehicleId"))
        assertTrue(messages.contains("not valid for"))
        assertTrue(messages.contains("Ride only rows cannot include"))
        assertTrue(messages.contains("zero or a positive"))
    }

    @Test
    fun `duplicates against history and inside the payload are skipped`() {
        val existing = listOf(
            UsageEntry("e-old", "2026-12-01", "E1", 0.0, FILL_FULL_CHARGE, 2.0, isSample = false),
        )
        val json = document(
            row(),
            row(date = "2026-12-02", odometer = 100.0),
            row(date = "2026-12-02", odometer = 100.0),
        )
        val result = preview(json, existing).getOrThrow()
        assertEquals(3, result.validEntries.size + result.duplicateCount + result.invalidCount)
        assertEquals(1, result.validEntries.size)
        assertEquals(2, result.duplicateCount)
        assertEquals(0, result.invalidCount)
        assertTrue(result.rows[0].messages.first().contains("Already in the usage log"))
        assertTrue(result.rows[2].messages.first().contains("earlier row"))
    }

    @Test
    fun `an explicit id matching history is a duplicate`() {
        val existing = listOf(
            UsageEntry("same-id", "2026-11-01", "E1", 0.0, FILL_FULL_CHARGE, 2.0),
        )
        val json = document(row().put("id", "same-id"))
        val result = preview(json, existing).getOrThrow()
        assertEquals(1, result.duplicateCount)
        assertEquals(0, result.validEntries.size)
    }

    @Test
    fun `malformed or unsupported documents fail as a whole`() {
        assertTrue(preview("{not json").isFailure)

        val mismatchedVersion = JSONObject()
            .put("schema", UsageImport.SCHEMA)
            .put("version", UsageImport.VERSION_V1)
            .put("entries", JSONArray())
            .toString()
        assertTrue(preview(mismatchedVersion).isFailure)

        val unknownSchema = JSONObject()
            .put("schema", "fleetpulse.usage.v3")
            .put("version", 1)
            .put("entries", JSONArray())
            .toString()
        assertTrue(preview(unknownSchema).isFailure)

        val wrongVersion = JSONObject()
            .put("schema", UsageImport.SCHEMA)
            .put("version", 99)
            .put("entries", JSONArray())
            .toString()
        assertTrue(preview(wrongVersion).isFailure)

        val missingEntries = JSONObject()
            .put("schema", UsageImport.SCHEMA)
            .put("version", UsageImport.VERSION)
            .toString()
        assertTrue(preview(missingEntries).isFailure)
    }

    @Test
    fun `parsing never mutates the existing log`() {
        val existing = mutableListOf(
            UsageEntry("e-old", "2026-12-01", "E1", 0.0, FILL_FULL_CHARGE, 2.0, remarks = "keep me"),
        )
        val snapshot = existing.toList()
        val result = preview(document(row(date = "2026-12-05", odometer = 100.0)), existing).getOrThrow()
        assertEquals(1, result.validEntries.size)
        assertEquals(snapshot, existing)
        assertEquals("keep me", existing.single().remarks)
    }

    @Test
    fun `a document with only invalid rows imports nothing`() {
        val result = preview(document(row(date = "bad"))).getOrThrow()
        assertEquals(0, result.validEntries.size)
        assertEquals(1, result.invalidCount)
    }

    @Test
    fun `prompt lists schemas, versions and vehicle fill types`() {
        val prompt = UsageImport.aiPrompt(vehicles)
        assertTrue(prompt.contains(UsageImport.SCHEMA))
        assertTrue(prompt.contains("\"version\": ${UsageImport.VERSION}"))
        assertTrue(prompt.contains("id=E1"))
        assertTrue(prompt.contains("id=P1"))
        assertTrue(prompt.contains(FILL_FULL_CHARGE))
        assertTrue(prompt.contains(FILL_FULL_TANK))
        assertTrue(prompt.contains("socBefore"))
        assertTrue(prompt.contains("fillTypeSource"))
        assertTrue(prompt.contains(UsageImport.FILL_TYPE_SOURCE_EXPLICIT))
        assertTrue(prompt.contains(UsageImport.FILL_TYPE_SOURCE_UNVERIFIED))
    }

    @Test
    fun `prompt only lists the selected vehicles`() {
        val prompt = UsageImport.aiPrompt(listOf(ev))
        assertTrue(prompt.contains("id=E1"))
        assertFalse(prompt.contains("id=P1"))
    }

    @Test
    fun `selection rejects rows for vehicles outside the chosen set`() {
        val json = document(
            row(vehicleId = "E1"),
            row(vehicleId = "P1", fillType = FILL_FULL_TANK, odometer = 100.0, energyAdded = 5.0),
        )
        val result = preview(json, selectedVehicleIds = setOf("E1")).getOrThrow()
        assertEquals(setOf("E1"), result.selectedVehicleIds)
        assertEquals(1, result.validEntries.size)
        assertEquals("E1", result.validEntries.single().vehicleId)
        assertEquals(1, result.invalidCount)
        val message = result.rows[1].messages.single()
        assertTrue(message.contains("not in the selected vehicles"))
    }

    @Test
    fun `v2 requires explicit fill type provenance and blocks unverified fill types`() {
        val json = document(
            row(date = "2026-12-01"),
            row(date = "2026-12-02", fillTypeSource = UsageImport.FILL_TYPE_SOURCE_UNVERIFIED, fillType = FILL_FULL_CHARGE),
            row(date = "2026-12-03", fillTypeSource = "inferred", fillType = FILL_FULL_CHARGE),
            row(date = "2026-12-04", fillTypeSource = null, fillType = FILL_FULL_CHARGE),
            row(date = "2026-12-05", fillTypeSource = UsageImport.FILL_TYPE_SOURCE_UNVERIFIED, odometer = 50.0),
        )
        val result = preview(json).getOrThrow()
        assertEquals(1, result.validEntries.size)
        assertEquals("2026-12-01", result.validEntries.single().date)
        assertEquals(4, result.invalidCount)
        val messages = result.rows.drop(1).flatMap { it.messages }.joinToString(" ")
        assertTrue(messages.contains("Fill type is not verified"))
        assertTrue(messages.contains("fillTypeSource is required"))
        assertTrue(result.rows[1].messages.any { it.contains("not imported") })
        assertTrue(result.rows[4].messages.any { it.contains("not verified") })
        assertFalse(result.rows[4].messages.any { it.contains("fillType is required") })
    }

    @Test
    fun `legacy v1 documents still parse without provenance`() {
        val json = legacyDocument(
            row(vehicleId = "E1", fillTypeSource = null),
            row(
                date = "2026-12-02",
                vehicleId = "P1",
                fillType = FILL_FULL_TANK,
                fillTypeSource = null,
                odometer = 100.0,
                energyAdded = 5.0,
            ),
        )
        val result = preview(json).getOrThrow()
        assertEquals(UsageImport.SCHEMA_V1, result.schema)
        assertEquals(UsageImport.VERSION_V1, result.version)
        assertEquals(2, result.validEntries.size)
        assertEquals(0, result.invalidCount)
    }

    @Test
    fun `full charge without an after percentage stores nothing invented`() {
        val json = document(row(extra = { it.put("socBefore", 15.0) }))
        val parsed = preview(json).getOrThrow().validEntries.single()
        assertEquals(15.0, parsed.socBefore!!, 1e-9)
        assertNull(parsed.socAfter)
        assertNotNull(parsed.id)
    }
}
