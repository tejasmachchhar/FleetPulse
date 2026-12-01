package com.fleetpulse.app.data.update

import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateRepositoryTest {

    private class FakeHttp(var result: UpdateHttpResult) : UpdateHttpClient {
        var calls = 0
        override suspend fun get(url: String): UpdateHttpResult {
            calls++
            return result
        }
    }

    private class FakeCache(var value: CachedUpdateCheck? = null) : UpdateCheckCache {
        override suspend fun read(): CachedUpdateCheck? = value
        override suspend fun write(value: CachedUpdateCheck) {
            this.value = value
        }
    }

    private fun body(tag: String = "v5.5.0", prerelease: Boolean = false): String =
        JSONObject().apply {
            put("tag_name", tag)
            put("html_url", "https://github.com/tejasmachchhar/FleetPulse/releases/tag/$tag")
            put("name", "FleetPulse $tag")
            put("body", "Release notes")
            put("prerelease", prerelease)
            put("draft", false)
            put("published_at", "2026-12-01T10:00:00Z")
        }.toString()

    @Test
    fun `reports an available update and caches the metadata`() = runTest {
        val http = FakeHttp(UpdateHttpResult.Success(body()))
        val cache = FakeCache()
        val repo = AppUpdateRepository(
            cache = cache,
            currentVersion = "5.4.0",
            http = http,
            now = { 1_000L },
        )

        val result = repo.check(force = true)

        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        assertEquals(
            "v5.5.0",
            (result as UpdateCheckResult.UpdateAvailable).release.tagName,
        )
        assertEquals(1, http.calls)
        assertNotNull(cache.value)
        assertEquals(body(), cache.value?.metadata)
        assertNull(cache.value?.failure)
    }

    @Test
    fun `reports up to date when the installed version is current or newer`() = runTest {
        val repo = AppUpdateRepository(
            cache = FakeCache(),
            currentVersion = "5.5.0",
            http = FakeHttp(UpdateHttpResult.Success(body())),
            now = { 1_000L },
        )

        val result = repo.check(force = true)

        assertTrue(result is UpdateCheckResult.UpToDate)
        assertEquals("v5.5.0", (result as UpdateCheckResult.UpToDate).latestVersion)
    }

    @Test
    fun `network failure is reported as offline and cached`() = runTest {
        val cache = FakeCache()
        val repo = AppUpdateRepository(
            cache = cache,
            currentVersion = "5.4.0",
            http = FakeHttp(UpdateHttpResult.Offline),
            now = { 1_000L },
        )

        val result = repo.check(force = true)

        assertTrue(result is UpdateCheckResult.Offline)
        assertEquals("offline", cache.value?.failure)
        assertNull(cache.value?.metadata)
    }

    @Test
    fun `server error is reported as unavailable`() = runTest {
        val repo = AppUpdateRepository(
            cache = FakeCache(),
            currentVersion = "5.4.0",
            http = FakeHttp(UpdateHttpResult.HttpError(503)),
            now = { 1_000L },
        )

        val result = repo.check(force = true)

        assertTrue(result is UpdateCheckResult.ServiceUnavailable)
        assertTrue((result as UpdateCheckResult.ServiceUnavailable).reason.contains("503"))
    }

    @Test
    fun `rate limiting is reported clearly`() = runTest {
        listOf(403, 429).forEach { code ->
            val repo = AppUpdateRepository(
                cache = FakeCache(),
                currentVersion = "5.4.0",
                http = FakeHttp(UpdateHttpResult.HttpError(code)),
                now = { 1_000L },
            )

            val result = repo.check(force = true)

            assertTrue(result is UpdateCheckResult.ServiceUnavailable)
            assertTrue(
                (result as UpdateCheckResult.ServiceUnavailable).reason.contains("rate limit"),
            )
        }
    }

    @Test
    fun `malformed response is rejected as invalid metadata`() = runTest {
        val repo = AppUpdateRepository(
            cache = FakeCache(),
            currentVersion = "5.4.0",
            http = FakeHttp(UpdateHttpResult.Success("{not json")),
            now = { 1_000L },
        )

        val result = repo.check(force = true)

        assertTrue(result is UpdateCheckResult.InvalidMetadata)
    }

    @Test
    fun `automatic checks reuse the cache inside the throttle window`() = runTest {
        val http = FakeHttp(UpdateHttpResult.Success(body()))
        val repo = AppUpdateRepository(
            cache = FakeCache(),
            currentVersion = "5.4.0",
            http = http,
            now = { 1_000L },
        )

        val first = repo.check(force = false)
        // A later network failure must not be observed while the cache is fresh.
        http.result = UpdateHttpResult.Offline
        val second = repo.check(force = false)

        assertTrue(first is UpdateCheckResult.UpdateAvailable)
        assertTrue(second is UpdateCheckResult.UpdateAvailable)
        assertEquals(1, http.calls)
    }

    @Test
    fun `manual checks bypass the throttle`() = runTest {
        val http = FakeHttp(UpdateHttpResult.Success(body()))
        val repo = AppUpdateRepository(
            cache = FakeCache(),
            currentVersion = "5.4.0",
            http = http,
            now = { 1_000L },
        )

        repo.check(force = false)
        http.result = UpdateHttpResult.Offline
        val result = repo.check(force = true)

        assertTrue(result is UpdateCheckResult.Offline)
        assertEquals(2, http.calls)
    }

    @Test
    fun `cached metadata is re-evaluated after the app is upgraded`() = runTest {
        val cache = FakeCache(CachedUpdateCheck(500L, body(), null))
        val http = FakeHttp(UpdateHttpResult.Offline)
        val repo = AppUpdateRepository(
            cache = cache,
            currentVersion = "5.6.0",
            http = http,
            now = { 600L },
        )

        val result = repo.check(force = false)

        assertTrue(result is UpdateCheckResult.UpToDate)
        assertEquals(0, http.calls)
    }

    @Test
    fun `a cached failure is replayed inside the throttle window`() = runTest {
        val cache = FakeCache(CachedUpdateCheck(500L, null, "offline"))
        val http = FakeHttp(UpdateHttpResult.Success(body()))
        val repo = AppUpdateRepository(
            cache = cache,
            currentVersion = "5.4.0",
            http = http,
            now = { 600L },
        )

        val result = repo.check(force = false)

        assertTrue(result is UpdateCheckResult.Offline)
        assertEquals(0, http.calls)
    }

    @Test
    fun `a cached http failure is replayed inside the throttle window`() = runTest {
        val cache = FakeCache(CachedUpdateCheck(500L, null, "http:503"))
        val http = FakeHttp(UpdateHttpResult.Success(body()))
        val repo = AppUpdateRepository(
            cache = cache,
            currentVersion = "5.4.0",
            http = http,
            now = { 600L },
        )

        val result = repo.check(force = false)

        assertTrue(result is UpdateCheckResult.ServiceUnavailable)
        assertTrue((result as UpdateCheckResult.ServiceUnavailable).reason.contains("503"))
        assertEquals(0, http.calls)
    }

    @Test
    fun `a stale cache triggers a fresh request`() = runTest {
        val cache = FakeCache(
            CachedUpdateCheck(
                checkedAtMillis = 0L,
                metadata = null,
                failure = "offline",
            ),
        )
        val http = FakeHttp(UpdateHttpResult.Success(body()))
        val repo = AppUpdateRepository(
            cache = cache,
            currentVersion = "5.4.0",
            http = http,
            now = { 100_000_000L },
        )

        val result = repo.check(force = false)

        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        assertEquals(1, http.calls)
    }
}
