package com.fleetpulse.app.data.update

import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManifestRepositoryTest {

    private val releaseApi = "https://api.github.com/repos/tejasmachchhar/FleetPulse/releases/latest"
    private val manifestUrl =
        "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.11.0/update-manifest.json"

    private class UrlHttp(private val responses: Map<String, UpdateHttpResult>) : UpdateHttpClient {
        val urls = mutableListOf<String>()
        override suspend fun get(url: String): UpdateHttpResult {
            urls += url
            return responses[url] ?: UpdateHttpResult.Offline
        }
    }

    private class FakeCache(var value: CachedUpdateCheck? = null) : UpdateCheckCache {
        override suspend fun read(): CachedUpdateCheck? = value
        override suspend fun write(value: CachedUpdateCheck) {
            this.value = value
        }
    }

    private fun releaseJson(withManifest: Boolean = true, manifestAssetUrl: String = manifestUrl): String =
        JSONObject().apply {
            put("tag_name", "v5.11.0")
            put("html_url", "https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.11.0")
            put("name", "FleetPulse 5.11.0")
            put("body", "Release notes")
            put("prerelease", false)
            put("draft", false)
            put("published_at", "2026-12-29T10:00:00Z")
            if (withManifest) {
                put(
                    "assets",
                    org.json.JSONArray().put(
                        JSONObject().apply {
                            put("name", UpdateManifestParser.ASSET_NAME)
                            put("browser_download_url", manifestAssetUrl)
                        },
                    ),
                )
            }
        }.toString()

    private fun manifestJson(
        versionName: String = "5.11.0",
        versionCode: Int = 24,
        mandatory: Boolean = false,
    ): String = JSONObject().apply {
        val tag = "v$versionName"
        put("schemaVersion", 1)
        put("packageName", "com.fleetpulse.app")
        put("versionName", versionName)
        put("versionCode", versionCode)
        put(
            "apkUrl",
            "https://github.com/tejasmachchhar/FleetPulse/releases/download/" +
                "$tag/FleetPulse-$versionName-release.apk",
        )
        put("apkSizeBytes", 5_000L)
        put("apkSha256", "b".repeat(64))
        put("htmlUrl", "https://github.com/tejasmachchhar/FleetPulse/releases/tag/$tag")
        put("releaseNotes", "Fixes and improvements")
        put("publishedAt", "2026-12-29T10:00:00Z")
        put("mandatory", mandatory)
    }.toString()

    private fun repository(
        http: UrlHttp,
        cache: FakeCache = FakeCache(),
        currentVersion: String = "5.10.0",
        currentVersionCode: Int = 23,
        now: () -> Long = { 1_000L },
    ) = AppUpdateRepository(
        cache = cache,
        currentVersion = currentVersion,
        currentVersionCode = currentVersionCode,
        http = http,
        now = now,
    )

    @Test
    fun `release with update manifest asset fetches and evaluates the manifest`() = runTest {
        val http = UrlHttp(
            mapOf(
                releaseApi to UpdateHttpResult.Success(releaseJson()),
                manifestUrl to UpdateHttpResult.Success(manifestJson(mandatory = true)),
            ),
        )
        val cache = FakeCache()
        val result = repository(http, cache).check(force = true)

        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val release = (result as UpdateCheckResult.UpdateAvailable).release
        assertEquals("v5.11.0", release.tagName)
        assertEquals(24, release.versionCode)
        assertEquals("b".repeat(64), release.apk?.sha256)
        assertTrue(release.mandatory)
        assertEquals(listOf(releaseApi, manifestUrl), http.urls)
        assertEquals(manifestJson(mandatory = true), cache.value?.metadata)
        assertNull(cache.value?.failure)
    }

    @Test
    fun `cached manifest honours the installed version code on later upgrades`() = runTest {
        val cachedManifest = manifestJson(versionCode = 24)
        val cache = FakeCache(CachedUpdateCheck(500L, cachedManifest, null))
        val http = UrlHttp(emptyMap())
        val repo = repository(
            http = http,
            cache = cache,
            currentVersion = "5.10.0",
            currentVersionCode = 24,
            now = { 600L },
        )

        val result = repo.check(force = false)

        assertTrue(result is UpdateCheckResult.UpToDate)
        assertTrue(http.urls.isEmpty())
    }

    @Test
    fun `cached manifest with newer version code is still offered`() = runTest {
        val cachedManifest = manifestJson(versionCode = 25)
        val cache = FakeCache(CachedUpdateCheck(500L, cachedManifest, null))
        val repo = repository(
            http = UrlHttp(emptyMap()),
            cache = cache,
            currentVersion = "5.10.0",
            currentVersionCode = 23,
            now = { 600L },
        )

        val result = repo.check(force = false)

        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        assertEquals(25, (result as UpdateCheckResult.UpdateAvailable).release.versionCode)
    }

    @Test
    fun `manifest version mismatch with the release tag is rejected and cached`() = runTest {
        val http = UrlHttp(
            mapOf(
                releaseApi to UpdateHttpResult.Success(releaseJson()),
                manifestUrl to UpdateHttpResult.Success(manifestJson(versionName = "5.12.0")),
            ),
        )
        val cache = FakeCache()
        val repo = repository(http, cache)

        val result = repo.check(force = true)

        assertTrue(result is UpdateCheckResult.InvalidMetadata)
        assertNull(cache.value?.metadata)
        assertTrue(cache.value?.failure?.startsWith("invalid:") == true)
        // Inside the throttle window the cached failure is replayed without another request.
        val callsAfterFirst = http.urls.size
        assertTrue(repo.check(force = false) is UpdateCheckResult.InvalidMetadata)
        assertEquals(callsAfterFirst, http.urls.size)
    }

    @Test
    fun `manifest network failure is reported and cached`() = runTest {
        val http = UrlHttp(
            mapOf(
                releaseApi to UpdateHttpResult.Success(releaseJson()),
                manifestUrl to UpdateHttpResult.Offline,
            ),
        )
        val cache = FakeCache()
        val result = repository(http, cache).check(force = true)

        assertTrue(result is UpdateCheckResult.Offline)
        assertEquals("offline", cache.value?.failure)
    }

    @Test
    fun `manifest server error is reported and cached`() = runTest {
        val http = UrlHttp(
            mapOf(
                releaseApi to UpdateHttpResult.Success(releaseJson()),
                manifestUrl to UpdateHttpResult.HttpError(503),
            ),
        )
        val cache = FakeCache()
        val result = repository(http, cache).check(force = true)

        assertTrue(result is UpdateCheckResult.ServiceUnavailable)
        assertTrue((result as UpdateCheckResult.ServiceUnavailable).reason.contains("503"))
        assertEquals("http:503", cache.value?.failure)
    }

    @Test
    fun `release without a manifest asset keeps legacy release-page behaviour`() = runTest {
        val http = UrlHttp(mapOf(releaseApi to UpdateHttpResult.Success(releaseJson(withManifest = false))))
        val result = repository(http).check(force = true)

        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val release = (result as UpdateCheckResult.UpdateAvailable).release
        assertEquals("v5.11.0", release.tagName)
        assertNull(release.versionCode)
        assertNull(release.apk)
        assertEquals(listOf(releaseApi), http.urls)
    }

    @Test
    fun `manifest asset from an untrusted location is rejected before fetching it`() = runTest {
        val http = UrlHttp(
            mapOf(
                releaseApi to UpdateHttpResult.Success(
                    releaseJson(manifestAssetUrl = "https://evil.example/update-manifest.json"),
                ),
            ),
        )
        val cache = FakeCache()
        val result = repository(http, cache).check(force = true)

        assertTrue(result is UpdateCheckResult.InvalidMetadata)
        assertEquals(listOf(releaseApi), http.urls)
        assertNotNull(cache.value)
    }
}
