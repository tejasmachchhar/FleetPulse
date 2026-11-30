package com.fleetpulse.app.data.repo

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fleetpulse.app.data.prefs.fleetDataStore
import com.fleetpulse.app.support.SupportConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.io.readBytes
import kotlin.io.use

data class VehicleReferenceCatalogEntry(
    val id: String,
    val manufacturer: String,
    val brand: String,
    val model: String,
    val variant: String,
    val year: Int,
    val category: String,
    val subcategory: String,
    val propulsion: String,
    val fuelType: String,
    val aliases: List<String>,
    val recordPath: String,
    val sourceUrls: List<String> = emptyList(),
    /** Stable manufacturer key. Never filter by [manufacturer] (display name) instead. */
    val manufacturerId: String = "",
    val modelYears: List<Int> = emptyList(),
    /** Index-provided search material (`search_tokens`). */
    val searchTokens: List<String> = emptyList(),
    val verificationStatus: String? = null,
)

data class VehicleReferenceVehicleRecord(
    val rawJson: String? = null,
    val id: String,
    val manufacturerId: String,
    val manufacturerName: String,
    val manufacturerBrand: String,
    val modelName: String,
    val officialProductName: String,
    val variant: String,
    val modelYear: Int,
    val market: String,
    val category: String,
    val subcategory: String,
    val propulsion: String,
    val fuelType: String,
    val powerKw: Double?,
    val engineDisplacementCc: Double?,
    val torqueNm: Double?,
    val fuelTankLiters: Double?,
    val batteryCapacityKwh: Double?,
    val batteryUsableKwh: Double?,
    val batteryVoltageV: Double?,
    val batteryCapacityAh: Double?,
    /** Certified/claimed electric range in km, when the record publishes one. */
    val electricRangeKm: Double? = null,
    val seatingCapacity: Int?,
    val cargoCapacityLiters: Double?,
    val wheelCount: Int?,
    val axleConfiguration: String?,
    val engineOilGrade: String?,
    val sources: List<VehicleReferenceSource>,
    val verificationStatus: String?,
    val sourceUrls: List<String>,
)

data class VehicleReferenceSource(
    val publisher: String,
    val title: String,
    val url: String,
    val sourceType: String,
    val sourceId: String?,
)

data class VehicleReferenceManufacturer(
    val id: String,
    val name: String,
    val brand: String,
    val countryOfOrigin: String?,
    val indiaMarketActive: Boolean,
    val officialWebsite: String?,
    val categories: List<String>,
)

data class VehicleReferenceManifest(
    val databaseName: String,
    val databaseVersion: String,
    val schemaVersion: String,
    val generatedAt: String,
    val phase: String,
    val totalRecords: Int,
    val categoryKeys: List<String>,
    /**
     * Raw `category_counts` keys, matching the shipped index file names.
     * [categoryKeys] additionally normalises punctuation; for the current
     * dataset both lists are identical.
     */
    val categorySlugs: List<String> = categoryKeys,
)

/** Outcome of [VehicleReferenceRepository.refreshRemoteIfStale]. */
enum class VehicleReferenceRefreshStatus { UPDATED, UP_TO_DATE, OFFLINE, UNSUPPORTED_SCHEMA }

data class VehicleReferenceRefreshResult(
    val status: VehicleReferenceRefreshStatus,
    val databaseVersion: String?,
)

class VehicleReferenceRepository(private val context: Context) {

    private val dataStore = context.fleetDataStore
    private val preferenceKeys = mutableMapOf<String, Preferences.Key<String>>()

    private fun keyFor(name: String): Preferences.Key<String> =
        preferenceKeys.getOrPut(name) { stringPreferencesKey(name) }

    private suspend fun cachedValue(name: String): String? =
        dataStore.data.first()[keyFor(name)]

    private suspend fun cacheValue(name: String, value: String) {
        dataStore.edit { it[keyFor(name)] = value }
    }

    /** Removes every cached index and vehicle record so a version change cannot mix batches. */
    private suspend fun clearCachedReferenceData() {
        val prefixes = listOf("vehicle_ref_index_", "vehicle_ref_record_")
        val staleKeys = dataStore.data.first().asMap().keys
            .map { it.name }
            .filter { name -> prefixes.any(name::startsWith) }
            .map(::stringPreferencesKey)
        if (staleKeys.isEmpty()) return
        dataStore.edit { prefs -> staleKeys.forEach { prefs.remove(it) } }
    }

    companion object {
        fun normalizeSlug(slug: String): String =
            slug.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "-").takeIf { it.isNotBlank() } ?: "other"

        fun validateRecordPath(path: String): Boolean {
            if (path.isBlank() || path.startsWith("/") || path.contains("..")) return false
            if (!path.startsWith("vehicles/") && !path.startsWith("manufacturers/")) return false
            if (!path.endsWith(".json")) return false
            return path.split('/').all { it.isNotBlank() && !it.contains('\\') }
        }
    }

    /** Total access: never throws, never blocks composition for a network stall. */
    suspend fun loadManifest(): VehicleReferenceManifest? = try {
        cachedValue("vehicle_ref_manifest")?.let { VehicleReferenceParser.parseManifest(it) }
            ?: readAsset("vehicle-reference/manifest.json")?.let { VehicleReferenceParser.parseManifest(it) }
    } catch (_: Exception) { null }

    suspend fun loadCatalogEntries(categorySlug: String): List<VehicleReferenceCatalogEntry> = try {
        val slug = normalizeSlug(categorySlug)
        val cached = cachedValue("vehicle_ref_index_$slug")
        val text = cached
            ?: readAsset("vehicle-reference/indexes/$slug.json")
            ?: return emptyList()
        VehicleReferenceParser.parseIndex(text)
    } catch (_: Exception) { emptyList() }

    suspend fun loadManufacturers(): List<VehicleReferenceManufacturer> = try {
        cachedValue("vehicle_ref_manufacturer_index")
            ?.let { VehicleReferenceParser.parseManufacturers(it) }
            ?: readAsset("vehicle-reference/manufacturers/index.json")
                ?.let { VehicleReferenceParser.parseManufacturers(it) }
                ?: emptyList()
    } catch (_: Exception) { emptyList() }

    suspend fun loadVehicleRecord(recordPath: String): VehicleReferenceVehicleRecord? {
        if (!validateRecordPath(recordPath)) return null
        return try {
            cachedValue("vehicle_ref_record_$recordPath")
                ?.let { VehicleReferenceParser.parseVehicleRecord(it) }
                ?: readAsset("vehicle-reference/$recordPath")
                    ?.let { VehicleReferenceParser.parseVehicleRecord(it) }
                ?: fetchAndCacheVehicleRecord(recordPath)
        } catch (_: Exception) { null }
    }

    /**
     * Fetches a single vehicle record that is neither cached nor bundled (for
     * example from a database batch newer than this APK). Network work runs on
     * [kotlinx.coroutines.Dispatchers.IO] with the shared short timeouts and
     * failures simply leave the record unavailable.
     */
    private suspend fun fetchAndCacheVehicleRecord(recordPath: String): VehicleReferenceVehicleRecord? =
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            val text = fetchJson(SupportConfig.VEHICLE_REFERENCE_BASE_URL + recordPath)
                ?: return@withContext null
            val record = try {
                VehicleReferenceParser.parseVehicleRecord(text)
            } catch (_: Exception) {
                return@withContext null
            }
            cacheValue("vehicle_ref_record_$recordPath", text)
            record
        }

    /**
     * Checks the remote reference database and refreshes the DataStore cache
     * when the published `database_version` differs from the version in use
     * (cached or bundled), or whenever [force] is set.
     *
     * The remote `schema_version` must be supported; anything else is refused
     * so an incompatible future batch can never be written into the cache.
     * Every network failure is ignored — the app keeps working from the
     * bundled assets and never blocks the UI.
     */
    suspend fun refreshRemoteIfStale(force: Boolean = false): VehicleReferenceRefreshResult =
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            val localVersion = loadManifest()?.databaseVersion
            val text = fetchJson(SupportConfig.VEHICLE_REFERENCE_BASE_URL + "manifest.json")
                ?: return@withContext VehicleReferenceRefreshResult(
                    VehicleReferenceRefreshStatus.OFFLINE,
                    localVersion,
                )
            val parsed = try {
                VehicleReferenceParser.parseManifest(text)
            } catch (_: Exception) {
                return@withContext VehicleReferenceRefreshResult(
                    VehicleReferenceRefreshStatus.OFFLINE,
                    localVersion,
                )
            }
            if (!VehicleReferenceParser.isSupportedSchema(parsed.schemaVersion)) {
                return@withContext VehicleReferenceRefreshResult(
                    VehicleReferenceRefreshStatus.UNSUPPORTED_SCHEMA,
                    localVersion,
                )
            }
            val changed = parsed.databaseVersion != localVersion
            if (!changed && !force) {
                return@withContext VehicleReferenceRefreshResult(
                    VehicleReferenceRefreshStatus.UP_TO_DATE,
                    localVersion,
                )
            }
            // Drop every cached index and record first so stale batch data
            // cannot survive a version change, then cache the new manifest and
            // all index files it lists.
            clearCachedReferenceData()
            cacheValue("vehicle_ref_manifest", text)
            cacheIndex(text)
            allCatalogEntries = null
            VehicleReferenceRefreshResult(
                if (changed) VehicleReferenceRefreshStatus.UPDATED else VehicleReferenceRefreshStatus.UP_TO_DATE,
                parsed.databaseVersion,
            )
        }

    private suspend fun cacheIndex(manifestText: String) {
        // Fetch and cache every index listed in the manifest's
        // `category_counts`. Callers clear the index cache first, so this
        // always overwrites with the version matching the cached manifest.
        val root = try { JSONObject(manifestText) } catch (_: Exception) { return }
        val categoryObject = root.optJSONObject("category_counts")
        val categoryArray = root.optJSONArray("category_counts") ?: JSONArray()
        val slugs = mutableSetOf<String>()
        if (categoryObject != null) {
            val names = categoryObject.names() ?: JSONArray()
            for (i in 0 until names.length()) {
                slugs.add(normalizeSlug(names.getString(i)))
            }
        } else {
            for (i in 0 until categoryArray.length()) {
                slugs.add(normalizeSlug(categoryArray.optString(i)))
            }
        }
        slugs.forEach { slug ->
            fetchJson(SupportConfig.VEHICLE_REFERENCE_BASE_URL + "indexes/$slug.json")
                ?.let { text -> cacheValue("vehicle_ref_index_$slug", text) }
        }
    }

    private suspend fun fetchJson(url: String): String? = withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 4_000
                connection.readTimeout = 5_000
                connection.instanceFollowRedirects = true
                connection.doInput = true
                connection.doOutput = false
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("User-Agent", "FleetPulse-ReferenceDB/1")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                connection.inputStream.readBytes().toString(Charsets.UTF_8)
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) { null }
    }

    private fun readAsset(path: String): String? = try {
        context.assets.open(path).use { it.readBytes().toString(Charsets.UTF_8) }
    } catch (_: Exception) { null }

    private fun JSONObject?.optDoubleOrNull(name: String): Double? =
        takeIf { this != null }?.optDouble(name)?.takeIf { !it.isNaN() }

    private fun JSONObject?.optIntOrNull(name: String): Int? =
        takeIf { this != null }?.optInt(name).takeIf { it != 0 }

    private fun JSONObject?.optStringOrNull(name: String): String? =
        takeIf { this != null }?.optString(name)?.takeIf { it.isNotBlank() }

    @Volatile
    private var allCatalogEntries: List<VehicleReferenceCatalogEntry>? = null

    /**
     * Every catalogue entry, merged across the `indexes/` set.
     *
     * Index slugs come from the cached manifest first, so categories added in
     * database batches newer than this APK are discoverable even when their
     * index files exist only in the remote cache. The bundled assets directory
     * is always merged in as the offline fallback, guaranteeing every shipped
     * index is enumerated even without a cached manifest.
     */
    suspend fun loadAllCatalogEntries(): List<VehicleReferenceCatalogEntry> =
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            allCatalogEntries?.let { return@withContext it }
            val entries = try {
                val directory = "vehicle-reference/indexes"
                val manifestSlugs = cachedValue("vehicle_ref_manifest")
                    ?.let { text ->
                        try { VehicleReferenceParser.parseManifest(text).categorySlugs } catch (_: Exception) { null }
                    }
                    .orEmpty()
                val assetSlugs = context.assets.list(directory)
                    ?.filter { it.endsWith(".json") }
                    ?.map { it.removeSuffix(".json") }
                    .orEmpty()
                (manifestSlugs + assetSlugs)
                    .map { normalizeSlug(it) }
                    .distinct()
                    .sorted()
                    .flatMap { slug ->
                        val text = cachedValue("vehicle_ref_index_$slug")
                            ?: readAsset("$directory/$slug.json")
                        text?.let { VehicleReferenceParser.parseIndex(it) } ?: emptyList()
                    }
                    .distinctBy { it.id }
            } catch (_: Exception) {
                emptyList()
            }
            allCatalogEntries = entries
            entries
        }
}

object VehicleReferenceParser {

    private const val SUPPORTED_SCHEMA_VERSION = "1.0.0"

    /**
     * Remote batches are only written into the cache when their schema matches
     * the version the parser understands; anything newer is refused so an
     * incompatible future dataset can never replace working cached data.
     */
    fun isSupportedSchema(version: String): Boolean = version == SUPPORTED_SCHEMA_VERSION

    fun parseManifest(text: String): VehicleReferenceManifest {
        val root = JSONObject(text)
        val categoryKeys = mutableListOf<String>()
        val categorySlugs = mutableListOf<String>()
        val categoryObject = root.optJSONObject("category_counts")
        val categoryArray = root.optJSONArray("category_counts") ?: JSONArray()
        if (categoryObject != null) {
            val names = categoryObject.names() ?: JSONArray()
            for (i in 0 until names.length()) {
                val name = names.getString(i)
                if (categoryObject.has(name)) {
                    categorySlugs.add(name)
                    categoryKeys.add(normalizeCategoryKey(name))
                }
            }
        } else {
            for (i in 0 until categoryArray.length()) {
                val slug = categoryArray.optString(i)
                categorySlugs.add(slug)
                categoryKeys.add(normalizeCategoryKey(slug))
            }
        }
        return VehicleReferenceManifest(
            databaseName = root.optString("database_name").ifBlank { "Vehicle Reference Database" },
            databaseVersion = root.optString("database_version"),
            schemaVersion = root.optString("schema_version"),
            generatedAt = root.optString("generated_at"),
            phase = root.optString("phase"),
            totalRecords = root.optInt("total_records"),
            categoryKeys = categoryKeys.ifEmpty { listOf("other") },
            categorySlugs = categorySlugs.ifEmpty { listOf("other") },
        )
    }

    fun parseIndex(text: String): List<VehicleReferenceCatalogEntry> {
        val root = JSONObject(text)
        val records = root.optJSONArray("records") ?: JSONArray()
        return (0 until records.length()).mapNotNull { i ->
            records.optJSONObject(i)?.let { record -> VehicleReferenceParser.toCatalogEntry(record) }
        }
    }

    fun parseVehicleRecord(text: String): VehicleReferenceVehicleRecord {
        val root = JSONObject(text)
        val manufacturer = root.optJSONObject("manufacturer")
        val model = root.optJSONObject("model")
        val powertrain = root.optJSONObject("powertrain")
        val storage = root.optJSONObject("energy_storage")
        val dimensions = root.optJSONObject("dimensions")
        val maintenance = root.optJSONObject("maintenance")
        val sources = root.optJSONArray("sources") ?: JSONArray()
        val efficiencyMetrics = root.optJSONObject("efficiency")?.optJSONArray("metrics") ?: JSONArray()
        return VehicleReferenceVehicleRecord(
            rawJson = text,
            id = root.optString("id"),
            manufacturerId = manufacturer?.optString("id") ?: "",
            manufacturerName = manufacturer?.optString("name") ?: "",
            manufacturerBrand = manufacturer?.optString("brand") ?: "",
            modelName = model?.optString("name") ?: "",
            officialProductName = model?.optString("official_product_name") ?: model?.optString("name") ?: "",
            variant = model?.optString("variant") ?: "",
            modelYear = model?.optInt("year") ?: 0,
            market = model?.optString("market") ?: "",
            category = root.optJSONObject("classification")?.optString("category") ?: "",
            subcategory = root.optJSONObject("classification")?.optString("subcategory") ?: "",
            propulsion = powertrain?.optString("propulsion") ?: "",
            fuelType = powertrain?.optString("fuel_type") ?: "",
            powerKw = powertrain?.optDoubleOrNull("power"),
            engineDisplacementCc = powertrain?.optDoubleOrNull("engine_displacement_cc"),
            torqueNm = powertrain?.optDoubleOrNull("torque"),
            fuelTankLiters = storage?.optDoubleOrNull("fuel_tank_liters"),
            batteryCapacityKwh = storage?.optDoubleOrNull("battery_capacity_kwh"),
            batteryUsableKwh = storage?.optDoubleOrNull("battery_usable_kwh"),
            batteryVoltageV = storage?.optDoubleOrNull("battery_voltage_v"),
            batteryCapacityAh = storage?.optDoubleOrNull("battery_capacity_ah"),
            electricRangeKm = (0 until efficiencyMetrics.length())
                .mapNotNull { efficiencyMetrics.optJSONObject(it) }
                .firstOrNull { it.optString("metric_type") == "electric_range" }
                ?.optDoubleOrNull("value"),
            seatingCapacity = dimensions?.optIntOrNull("seating_capacity"),
            cargoCapacityLiters = dimensions?.optDoubleOrNull("cargo_capacity_liters"),
            wheelCount = dimensions?.optIntOrNull("wheel_count"),
            axleConfiguration = dimensions?.optStringOrNull("axle_configuration"),
            engineOilGrade = maintenance?.optStringOrNull("engine_oil_grade"),
            sources = (0 until sources.length()).mapNotNull { i ->
                val source = sources.optJSONObject(i) ?: return@mapNotNull null
                VehicleReferenceSource(
                    publisher = source.optString("publisher"),
                    title = source.optString("title"),
                    url = source.optString("url"),
                    sourceType = source.optString("source_type"),
                    sourceId = source.optString("source_id").takeIf { it.isNotBlank() },
                )
            },
            verificationStatus = root.optJSONObject("verification")?.optString("status"),
            sourceUrls = sources.toStrings("url"),
        )
    }

    fun parseManufacturers(text: String): List<VehicleReferenceManufacturer> {
        val root = JSONObject(text)
        val manufacturers = root.optJSONArray("manufacturers") ?: JSONArray()
        return (0 until manufacturers.length()).mapNotNull { i ->
            manufacturers.optJSONObject(i)?.let { m ->
                VehicleReferenceManufacturer(
                    id = m.optString("id"),
                    name = m.optString("name"),
                    brand = m.optString("brand"),
                    countryOfOrigin = m.optString("country_of_origin").takeIf { it.isNotBlank() },
                    indiaMarketActive = m.optBoolean("india_market_active"),
                    officialWebsite = m.optString("official_website").takeIf { it.isNotBlank() },
                    categories = m.optJSONArray("categories")?.toStrings("") ?: emptyList(),
                )
            }
        }
    }

    private fun normalizeCategoryKey(value: String): String =
        value.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "_")

    private data class VehicleReferenceCatalogIndex(
        val id: String,
        val manufacturerName: String,
        val brand: String,
        val model: String,
        val variant: String,
        val year: Int,
        val category: String,
        val subcategory: String,
        val propulsion: String,
        val fuelType: String,
        val aliases: List<String>,
        val recordPath: String,
        val sourceUrls: List<String>,
    )

    private fun toCatalogEntry(record: JSONObject): VehicleReferenceCatalogEntry {
        val sources = record.optJSONArray("sources") ?: JSONArray()
        return VehicleReferenceCatalogEntry(
            id = record.optString("id"),
            manufacturer = record.optString("manufacturer_name"),
            brand = record.optString("brand"),
            model = record.optString("model"),
            variant = record.optString("variant"),
            year = record.optInt("year"),
            category = record.optString("category"),
            subcategory = record.optString("subcategory"),
            propulsion = record.optString("propulsion"),
            fuelType = record.optString("fuel_type"),
            aliases = record.optJSONArray("aliases")?.toStrings("") ?: emptyList(),
            recordPath = record.optString("record_path"),
            sourceUrls = sources.toStrings("url"),
            manufacturerId = record.optString("manufacturer_id"),
            modelYears = record.optJSONArray("model_years")?.toInts() ?: emptyList(),
            searchTokens = record.optJSONArray("search_tokens")?.toStrings("") ?: emptyList(),
            verificationStatus = record.optString("verification_status").takeIf { it.isNotBlank() },
        )
    }

    private fun JSONArray?.toInts(): List<Int> =
        this?.let { arr -> (0 until arr.length()).mapNotNull { i -> arr.optInt(i).takeIf { it != 0 } } } ?: emptyList()

    private fun JSONArray?.toStrings(field: String): List<String> =
        this?.let { arr -> (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { s -> s.isNotBlank() } } } ?: emptyList()

    private fun JSONObject?.optDoubleOrNull(name: String): Double? =
        takeIf { this != null }?.optDouble(name)?.takeIf { !it.isNaN() }

    private fun JSONObject?.optIntOrNull(name: String): Int? =
        takeIf { this != null }?.optInt(name).takeIf { it != 0 }

    private fun JSONObject?.optStringOrNull(name: String): String? =
        takeIf { this != null }?.optString(name)?.takeIf { it.isNotBlank() }

    fun supportedSchemaVersion(): String = SUPPORTED_SCHEMA_VERSION
}

fun encodeUrlComponent(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
