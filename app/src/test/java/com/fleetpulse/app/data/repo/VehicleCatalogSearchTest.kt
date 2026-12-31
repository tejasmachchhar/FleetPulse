package com.fleetpulse.app.data.repo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VehicleCatalogSearchTest {

    private val allEntries: List<VehicleReferenceCatalogEntry> by lazy { loadBundledEntries() }

    @Test
    fun `index parse maps manufacturer id search tokens and model years`() {
        val json = """
            {
              "records": [
                {
                  "id": "ather_450x",
                  "manufacturer_id": "ather_energy",
                  "manufacturer_name": "Ather Energy Limited",
                  "brand": "Ather",
                  "model": "450X",
                  "variant": "Ather 450X 3.7 kWh",
                  "year": 2025,
                  "model_years": [2025, 2026],
                  "category": "two_wheeler",
                  "subcategory": "electric_scooter",
                  "propulsion": "bev",
                  "fuel_type": "electric",
                  "aliases": ["Ather 450X"],
                  "search_tokens": ["450x", "ather", "electric"],
                  "record_path": "vehicles/two-wheelers/ather_energy/ather_450x.json",
                  "verification_status": "cross_verified"
                }
              ]
            }
        """.trimIndent()

        val entry = VehicleReferenceParser.parseIndex(json).single()

        assertEquals("ather_energy", entry.manufacturerId)
        assertEquals(listOf(2025, 2026), entry.modelYears)
        assertEquals(listOf("450x", "ather", "electric"), entry.searchTokens)
        assertEquals("cross_verified", entry.verificationStatus)
    }

    @Test
    fun `index parse defaults optional search fields for legacy records`() {
        val json = """
            {
              "records": [
                {
                  "id": "legacy",
                  "manufacturer_name": "Legacy Motors",
                  "brand": "Legacy",
                  "model": "One",
                  "variant": "Legacy One",
                  "year": 2024,
                  "category": "two_wheeler",
                  "subcategory": "petrol_scooter",
                  "propulsion": "ice",
                  "fuel_type": "petrol",
                  "aliases": [],
                  "record_path": "vehicles/two-wheelers/legacy/legacy_one.json"
                }
              ]
            }
        """.trimIndent()

        val entry = VehicleReferenceParser.parseIndex(json).single()

        assertEquals("", entry.manufacturerId)
        assertTrue(entry.modelYears.isEmpty())
        assertTrue(entry.searchTokens.isEmpty())
        assertEquals(null, entry.verificationStatus)
    }

    @Test
    fun `bundled catalogue exposes stable manufacturer ids`() {
        assertEquals(135, allEntries.size)
        assertTrue(allEntries.all { it.manufacturerId.isNotBlank() })
        assertTrue(allEntries.all { it.searchTokens.isNotEmpty() })
    }

    @Test
    fun `ather 450x finds both 450X variants`() {
        assertSet("ather 450x", setOf(ATHER_450X_3_7, ATHER_450X_3_5))
    }

    @Test
    fun `activa 6g matches through search tokens`() {
        assertSingle("activa 6g", "honda_activa_110_dlx_obd2b_2025_in")
    }

    @Test
    fun `6g matches through search tokens`() {
        assertSingle("6g", "honda_activa_110_dlx_obd2b_2025_in")
    }

    @Test
    fun `jupiter finds both TVS Jupiter variants`() {
        assertSet(
            "jupiter",
            setOf(TVS_JUPITER_110, TVS_JUPITER_125),
        )
    }

    @Test
    fun `classic 350 finds the Royal Enfield`() {
        assertSingle("classic 350", "royal_enfield_classic_350_heritage_j_series_2025_in")
    }

    @Test
    fun `creta finds the Hyundai`() {
        assertSingle("creta", "hyundai_creta_sx_1_5_mpi_petrol_6mt_2025_in")
    }

    @Test
    fun `nexon ev empowered finds the Tata`() {
        assertSingle("nexon ev empowered", "tata_nexon_ev_empowered_45_2025_in")
    }

    @Test
    fun `bolero maxx pik up finds the Mahindra pickup`() {
        assertSingle("bolero maxx pik up", "mahindra_bolero_maxx_pikup_hd_1_7l_lx_2025_in")
    }

    @Test
    fun `bajaj re cng finds the Bajaj CNG three wheelers`() {
        assertSet(
            "bajaj re cng",
            setOf(
                "bajaj_maxima_c_cng_2125_2025_in",
                "bajaj_maxima_z_cng_236_2025_in",
                "bajaj_re_cng_236cc_2025_in",
            ),
        )
    }

    @Test
    fun `john deere finds the 5050D`() {
        assertSingle("john deere", "john_deere_5050d_2wd_8f4r_2025_in")
    }

    @Test
    fun `5050d finds the John Deere`() {
        assertSingle("5050d", "john_deere_5050d_2wd_8f4r_2025_in")
    }

    @Test
    fun `search is case insensitive`() {
        assertSet("ATHER", setOf(ATHER_450X_3_7, ATHER_450X_3_5, ATHER_RIZTA))
        assertSet("aThEr 450X", setOf(ATHER_450X_3_7, ATHER_450X_3_5))
    }

    @Test
    fun `search tolerates extra spaces and punctuation`() {
        assertSet("  ather   450x ", setOf(ATHER_450X_3_7, ATHER_450X_3_5))
        assertSet("450x,", setOf(ATHER_450X_3_7, ATHER_450X_3_5))
    }

    @Test
    fun `multi token search is an AND match`() {
        assertSet(
            "tvs jupiter",
            setOf(TVS_JUPITER_110, TVS_JUPITER_125),
        )
        assertTrue(VehicleCatalogSearch.search(allEntries, "jupiter ather").isEmpty())
    }

    @Test
    fun `batch 5 vehicles are searchable by name and variant`() {
        assertSingle("polo", "volkswagen_polo_highline_plus_1_0_tsi_petrol_6mt_2021_in")
        assertSingle("polo tsi", "volkswagen_polo_highline_plus_1_0_tsi_petrol_6mt_2021_in")
        assertSingle("amaze", "honda_amaze_vx_1_2_ivtec_petrol_5mt_2025_in")
        assertSingle("amaze vx", "honda_amaze_vx_1_2_ivtec_petrol_5mt_2025_in")
        assertSingle("hornet", "honda_hornet_2_0_obd2b_2025_in")
        assertSingle("hornet 2.0", "honda_hornet_2_0_obd2b_2025_in")
        assertSingle("ritz", "maruti_suzuki_ritz_vxi_1_2_k12m_petrol_5mt_2009_in")
        assertSingle("ritz vxi", "maruti_suzuki_ritz_vxi_1_2_k12m_petrol_5mt_2009_in")
    }

    @Test
    fun `transposed typo still finds the Rizta through its model name`() {
        assertSingle("ritza", ATHER_RIZTA)
        assertSingle("ather ritza", ATHER_RIZTA)
        assertSingle("rizta", ATHER_RIZTA)
    }

    @Test
    fun `fuzzy matches rank below exact substring matches`() {
        val exact = entry(id = "rizta", brand = "Ather", model = "Rizta", variant = "Z")
        val typoQuery = "ritza"
        assertTrue(VehicleCatalogSearch.matches(exact, typoQuery))
        assertEquals(10, VehicleCatalogSearch.score(exact, typoQuery))
        assertTrue(
            VehicleCatalogSearch.score(exact, "rizta") >
                VehicleCatalogSearch.score(exact, typoQuery),
        )
    }

    @Test
    fun `short tokens do not trigger fuzzy matching`() {
        // "kix" (3 chars) is one substitution away from "kia" but must not match.
        assertTrue(VehicleCatalogSearch.search(allEntries, "kix").isEmpty())
    }

    @Test
    fun `unknown query returns no results`() {
        assertTrue(VehicleCatalogSearch.search(allEntries, "zzzz").isEmpty())
    }

    @Test
    fun `filter manufacturer keeps only that brand`() {
        val twoWheelers = allEntries.filter { it.category == "two_wheeler" }

        val honda = VehicleCatalogSearch.filterManufacturer(twoWheelers, "honda_hmsi")
        assertEquals(
            setOf(
                "honda_activa_110_dlx_obd2b_2025_in",
                "honda_activa_125_h_smart_obd2b_2025_in",
                "honda_dio_110_dlx_obd2b_2025_in",
                "honda_hornet_2_0_obd2b_2025_in",
                "honda_livo_disc_obd2b_2025_in",
                "honda_shine_100_standard_obd2b_2025_in",
                "honda_shine_125_disc_obd2b_2025_in",
                "honda_sp_125_dlx_disc_obd2b_2025_in",
                "honda_unicorn_obd2b_2025_in",
            ),
            honda.map { it.id }.toSet(),
        )

        val ather = VehicleCatalogSearch.filterManufacturer(twoWheelers, "ather_energy")
        assertEquals(
            setOf(ATHER_450X_3_7, ATHER_450X_3_5, ATHER_RIZTA),
            ather.map { it.id }.toSet(),
        )
    }

    @Test
    fun `filter manufacturer does not confuse Mahindra entities`() {
        val twoWheelers = allEntries.filter { it.category == "two_wheeler" }
        assertTrue(VehicleCatalogSearch.filterManufacturer(twoWheelers, "mahindra_tractors").isEmpty())

        val agricultural = allEntries.filter { it.category == "agricultural" }
        val tractors = VehicleCatalogSearch.filterManufacturer(agricultural, "mahindra_tractors")
        assertEquals(
            setOf(
                "mahindra_575_di_xp_plus_2wd_2025_in",
                "mahindra_575_yuvo_tech_plus_2wd_2025_in",
                "mahindra_arjun_555_di_ultra1_2wd_2025_in",
            ),
            tractors.map { it.id }.toSet(),
        )
    }

    @Test
    fun `empty query returns every entry in input order`() {
        val result = VehicleCatalogSearch.search(allEntries, "")
        assertEquals(allEntries.map { it.id }, result.map { it.id })
    }

    @Test
    fun `empty query honours the result limit`() {
        assertEquals(3, VehicleCatalogSearch.search(allEntries, "", limit = 3).size)
    }

    @Test
    fun `exact model beats a contains match`() {
        val exact = entry(id = "exact", brand = "Zeta", model = "Nexon", variant = "Zeta Nexon")
        val contains = entry(id = "contains", brand = "Alpha", model = "Nexon EV", variant = "Alpha Nexon EV")

        val ranked = VehicleCatalogSearch.search(listOf(contains, exact), "nexon")

        assertEquals(listOf("exact", "contains"), ranked.map { it.id })
        assertTrue(VehicleCatalogSearch.score(exact, "nexon") > VehicleCatalogSearch.score(contains, "nexon"))
    }

    @Test
    fun `matches requires every token but accepts an empty query`() {
        val activa = allEntries.first { it.id == "honda_activa_110_dlx_obd2b_2025_in" }
        assertTrue(VehicleCatalogSearch.matches(activa, ""))
        assertTrue(VehicleCatalogSearch.matches(activa, "honda 6g"))
        assertFalse(VehicleCatalogSearch.matches(activa, "honda ather"))
    }

    private fun assertSingle(query: String, expectedId: String) {
        val results = VehicleCatalogSearch.search(allEntries, query)
        assertEquals("query=$query -> ${results.map { it.id }}", listOf(expectedId), results.map { it.id })
    }

    /** Order-independent assertion for queries that legitimately match several bundled entries. */
    private fun assertSet(query: String, expectedIds: Set<String>) {
        val results = VehicleCatalogSearch.search(allEntries, query)
        assertEquals("query=$query -> ${results.map { it.id }}", expectedIds, results.map { it.id }.toSet())
    }

    private fun entry(
        id: String,
        brand: String,
        model: String,
        variant: String,
    ) = VehicleReferenceCatalogEntry(
        id = id,
        manufacturer = "$brand Motors",
        brand = brand,
        model = model,
        variant = variant,
        year = 2025,
        category = "passenger_vehicle",
        subcategory = "suv",
        propulsion = "bev",
        fuelType = "electric",
        aliases = emptyList(),
        recordPath = "vehicles/passenger-vehicles/test/$id.json",
        manufacturerId = brand.lowercase(),
    )

    private fun loadBundledEntries(): List<VehicleReferenceCatalogEntry> {
        val directory = findIndexesDirectory()
        return directory.listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.endsWith(".json") }
            .sortedBy { it.name }
            .flatMap { file -> VehicleReferenceParser.parseIndex(file.readText()) }
            .distinctBy { it.id }
    }

    private fun findIndexesDirectory(): File {
        var directory: File? = File(System.getProperty("user.dir") ?: ".")
        repeat(4) {
            val current = directory ?: return@repeat
            val direct = File(current, "src/main/assets/vehicle-reference/indexes")
            if (direct.isDirectory) return direct
            val module = File(current, "app/src/main/assets/vehicle-reference/indexes")
            if (module.isDirectory) return module
            directory = current.parentFile
        }
        error("Could not locate bundled vehicle-reference indexes from ${System.getProperty("user.dir")}")
    }

    private companion object {
        const val ATHER_450X_3_7 = "ather_450x_3_7_kwh_2025_in"
        const val ATHER_450X_3_5 = "ather_450x_3_5_kwh_post_jul2026_2026_in"
        const val ATHER_RIZTA = "ather_rizta_z_2_9_kwh_2025_in"
        const val TVS_JUPITER_110 = "tvs_jupiter_110_disc_smartxonnect_obd2b_2025_in"
        const val TVS_JUPITER_125 = "tvs_jupiter_125_dt_sxc_disc_obd2b_2025_in"
    }
}
