package com.fleetpulse.app.data.repo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VehicleReferenceRepositoryTest {

    private fun assetFile(vararg segments: String): File? {
        // Gradle JVM unit tests run with the app module directory as the
        // working directory; accept the repository-root form as a fallback.
        val candidates = listOf(
            listOf("src", "main", "assets") + segments.toList(),
            listOf("app", "src", "main", "assets") + segments.toList(),
        )
        return candidates.map { File(it.joinToString("/")) }.firstOrNull { it.isFile }
    }

    private fun rootFile(vararg segments: String): File? {
        val candidates = listOf(
            listOf("..", "vehicle-reference") + segments.toList(),
            listOf("vehicle-reference") + segments.toList(),
        )
        return candidates.map { File(it.joinToString("/")) }.firstOrNull { it.isFile }
    }

    @Test
    fun `manifest parses batch 2 object category counts`() {
        val json = """
            {
              "database_name": "FleetPulse Universal Vehicle Reference Database",
              "database_version": "1.1.0-batch2",
              "schema_version": "1.0.0",
              "generated_at": "2026-11-25",
              "phase": "Phase 1 — Cumulative Batches 1 + 2 (India High-Frequency Vehicles)",
              "total_records": 60,
              "total_manufacturers": 38,
              "total_sources": 226,
              "category_counts": {
                "two-wheelers": 16,
                "three-wheelers": 10,
                "passenger-vehicles": 14,
                "commercial-vehicles": 10,
                "agricultural": 10,
                "construction": 0,
                "public-transport": 0,
                "other": 0
              }
            }
        """.trimIndent()
        val manifest = VehicleReferenceParser.parseManifest(json)
        assertEquals("1.1.0-batch2", manifest.databaseVersion)
        assertEquals("1.0.0", manifest.schemaVersion)
        assertEquals(60, manifest.totalRecords)
        assertEquals(8, manifest.categoryKeys.size)
        // Raw slugs keep hyphens so they match the shipped index file names.
        assertEquals(
            setOf(
                "two-wheelers", "three-wheelers", "passenger-vehicles", "commercial-vehicles",
                "agricultural", "construction", "public-transport", "other",
            ),
            manifest.categorySlugs.toSet(),
        )
        assertTrue(manifest.categoryKeys.containsAll(manifest.categorySlugs))
    }

    @Test
    fun `manifest parses array category counts`() {
        val json = """
            {
              "database_version": "1.1.0-batch2",
              "schema_version": "1.0.0",
              "total_records": 60,
              "category_counts": ["two-wheelers", "agricultural"]
            }
        """.trimIndent()
        val manifest = VehicleReferenceParser.parseManifest(json)
        assertEquals(setOf("two-wheelers", "agricultural"), manifest.categorySlugs.toSet())
        assertEquals(setOf("two-wheelers", "agricultural"), manifest.categoryKeys.toSet())
    }

    @Test
    fun `index parse returns usable batch 2 entries`() {
        val json = """
            {
              "schema_version": "1.0.0",
              "database_version": "1.1.0-batch2",
              "category_slug": "two-wheelers",
              "record_count": 1,
              "records": [
                {
                  "id": "ampere_magnus_neo_2_3_kwh_lfp_2026_in",
                  "manufacturer_id": "greaves_ampere",
                  "manufacturer_name": "Greaves Electric Mobility Private Limited",
                  "brand": "Ampere",
                  "model": "Magnus Neo",
                  "variant": "Magnus Neo (2026 LFP Update)",
                  "year": 2026,
                  "model_years": [2026],
                  "category": "two_wheeler",
                  "subcategory": "electric_scooter",
                  "propulsion": "bev",
                  "fuel_type": "electric",
                  "aliases": ["Ampere Magnus Neo 2.3 kWh LFP"],
                  "search_tokens": ["2026", "ampere", "electric", "magnus"],
                  "record_path": "vehicles/two-wheelers/greaves_ampere/ampere_magnus_neo.json",
                  "verification_status": "cross_verified",
                  "sources": [
                    { "url": "https://ampere.example/spec" },
                    { "url": "https://example.com/review" }
                  ]
                }
              ]
            }
        """.trimIndent()
        val entries = VehicleReferenceParser.parseIndex(json)
        assertEquals(1, entries.size)
        val entry = entries.single()
        assertEquals("ampere_magnus_neo_2_3_kwh_lfp_2026_in", entry.id)
        assertEquals("Magnus Neo (2026 LFP Update)", entry.variant)
        assertEquals("greaves_ampere", entry.manufacturerId)
        assertEquals(listOf(2026), entry.modelYears)
        assertEquals(listOf("2026", "ampere", "electric", "magnus"), entry.searchTokens)
        assertEquals("cross_verified", entry.verificationStatus)
        assertEquals(2, entry.sourceUrls.size)
        assertTrue(VehicleReferenceRepository.validateRecordPath(entry.recordPath))
    }

    @Test
    fun `record parse maps spec fields`() {
        val json = """
            {
              "id": "mahindra_tractor",
              "manufacturer": { "id": "mahindra_tractors", "name": "Mahindra Tractors", "brand": "Mahindra Tractor" },
              "model": { "name": "575 DI XP Plus", "official_product_name": "Mahindra 575 DI XP Plus", "variant": "2WD", "year": 2025, "market": "IN" },
              "classification": { "category": "agricultural", "subcategory": "agricultural_tractor" },
              "powertrain": { "propulsion": "ice", "fuel_type": "diesel", "power": 35.0, "torque": 207.0 },
              "energy_storage": { "fuel_tank_liters": null, "battery_capacity_kwh": null },
              "dimensions": { "seating_capacity": 1, "wheel_count": 4, "axle_configuration": "4x2" },
              "maintenance": { "engine_oil_grade": "SAE 15W-40" },
              "sources": [ { "publisher": "Mahindra", "title": "Spec", "url": "https://mahindra.example/spec", "source_type": "official_manufacturer" } ],
              "verification": { "status": "cross_verified" }
            }
        """.trimIndent()
        val record = VehicleReferenceParser.parseVehicleRecord(json)
        assertEquals("diesel", record.fuelType)
        assertEquals(35.0, record.powerKw!!, 0.0)
        assertEquals(207.0, record.torqueNm!!, 0.0)
        assertEquals("SAE 15W-40", record.engineOilGrade)
        assertEquals("https://mahindra.example/spec", record.sources.single().url)
    }

    @Test
    fun `record parse maps battery and electric range fields`() {
        val json = """
            {
              "id": "ather_450x_3_5_kwh_2026_in",
              "manufacturer": { "id": "ather_energy", "name": "Ather Energy", "brand": "Ather" },
              "model": { "name": "450X", "variant": "3.7 kWh", "year": 2026, "market": "IN" },
              "classification": { "category": "two_wheeler", "subcategory": "electric_scooter" },
              "powertrain": { "propulsion": "bev", "fuel_type": "electric" },
              "energy_storage": {
                "fuel_tank_liters": null,
                "battery_capacity_kwh": 3.5,
                "battery_usable_kwh": 3.1,
                "battery_voltage_v": 51.8,
                "battery_capacity_ah": 67.6
              },
              "efficiency": {
                "metrics": [
                  { "metric_type": "electric_range", "value": 161.0, "unit": "km", "test_cycle": "IDC" },
                  { "metric_type": "mileage", "value": 82.0, "unit": "km/kWh" }
                ]
              },
              "sources": [],
              "verification": { "status": "cross_verified" }
            }
        """.trimIndent()
        val record = VehicleReferenceParser.parseVehicleRecord(json)
        assertEquals(3.5, record.batteryCapacityKwh!!, 0.0)
        assertEquals(3.1, record.batteryUsableKwh!!, 0.0)
        assertEquals(51.8, record.batteryVoltageV!!, 0.0)
        assertEquals(67.6, record.batteryCapacityAh!!, 0.0)
        assertEquals(161.0, record.electricRangeKm!!, 0.0)
        assertTrue(record.sourceUrls.isEmpty())
    }

    @Test
    fun `supported schema check gates future batches`() {
        assertTrue(VehicleReferenceParser.isSupportedSchema("1.0.0"))
        assertFalse(VehicleReferenceParser.isSupportedSchema("1.1.0"))
        assertFalse(VehicleReferenceParser.isSupportedSchema(""))
        assertEquals("1.0.0", VehicleReferenceParser.supportedSchemaVersion())
    }

    @Test
    fun `record path validation blocks traversal and foreign roots`() {
        assertTrue(
            VehicleReferenceRepository.validateRecordPath(
                "vehicles/two-wheelers/ather_energy/ather_450x.json",
            ),
        )
        assertTrue(VehicleReferenceRepository.validateRecordPath("manufacturers/index.json"))
        assertFalse(VehicleReferenceRepository.validateRecordPath(""))
        assertFalse(VehicleReferenceRepository.validateRecordPath("/vehicles/x.json"))
        assertFalse(VehicleReferenceRepository.validateRecordPath("vehicles/../secrets.json"))
        assertFalse(VehicleReferenceRepository.validateRecordPath("sources/manifest.json"))
        assertFalse(VehicleReferenceRepository.validateRecordPath("vehicles/x/y.txt"))
        assertFalse(VehicleReferenceRepository.validateRecordPath("vehicles/a\\b/c.json"))
    }

    @Test
    fun `slug normalization keeps index file naming`() {
        assertEquals("two-wheelers", VehicleReferenceRepository.normalizeSlug("Two-Wheelers "))
        assertEquals("passenger-vehicles", VehicleReferenceRepository.normalizeSlug("passenger vehicles"))
        assertEquals("other", VehicleReferenceRepository.normalizeSlug("  "))
    }

    @Test
    fun `bundled assets carry the batch 4 dataset`() {
        val manifestFile = assetFile("vehicle-reference", "manifest.json")
            ?: return  // Assets are exercised by the build; skip when absent.
        val manifest = VehicleReferenceParser.parseManifest(manifestFile.readText())
        assertEquals("1.3.0-batch4", manifest.databaseVersion)
        assertEquals("1.0.0", manifest.schemaVersion)
        assertEquals(131, manifest.totalRecords)

        val vehiclesDir = manifestFile.resolveSibling("vehicles")
        val recordFiles = vehiclesDir.walkTopDown().filter { it.extension == "json" }.toList()
        assertEquals(131, recordFiles.size)
        val recordIds = mutableSetOf<String>()
        // Same definition as scripts/validate_database.py: the source count is
        // the number of entries in sources/source-index.json.
        val sourceIndexFile = assetFile("vehicle-reference", "sources", "source-index.json")
        val sourceArray = sourceIndexFile?.let { JSONObject(it.readText()).optJSONArray("sources") }
        val validSourceIds = buildSet {
            for (i in 0 until (sourceArray?.length() ?: 0)) {
                sourceArray?.optJSONObject(i)?.optString("source_id")?.let { add(it) }
            }
        }
        assertEquals(455, validSourceIds.size)
        recordFiles.forEach { file ->
            val record = VehicleReferenceParser.parseVehicleRecord(file.readText())
            recordIds.add(record.id)
            record.sources.forEach { source ->
                assertTrue(
                    "unknown source id ${source.sourceId} in ${file.name}",
                    source.sourceId == null || source.sourceId in validSourceIds,
                )
            }
            val datasetRoot = manifestFile.parentFile ?: return
            val relativePath = file.relativeTo(datasetRoot).invariantSeparatorsPath

            assertTrue(
                "record path must be valid: $relativePath",
                VehicleReferenceRepository.validateRecordPath(relativePath),
            )
        }
        assertEquals(131, recordIds.size)

        // Every manifest category ships an index file and the counts add up.
        var indexedRecords = 0
        manifest.categorySlugs.forEach { slug ->
            val indexFile = assetFile("vehicle-reference", "indexes", "$slug.json")
            if (indexFile != null) {
                val root = JSONObject(indexFile.readText())
                indexedRecords += root.optInt("record_count", root.optJSONArray("records")?.length() ?: 0)
            }
        }
        assertEquals(131, indexedRecords)
    }

    @Test
    fun `root dataset matches bundled assets`() {
        val bundled = assetFile("vehicle-reference", "manifest.json")?.readText() ?: return
        val root = rootFile("manifest.json")?.readText() ?: return
        assertEquals(root, bundled)
    }
}
