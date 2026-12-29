package com.fleetpulse.app.data.update

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fleetpulse.app.data.prefs.fleetDataStore
import com.fleetpulse.app.support.SupportConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Raw result of one HTTPS request to the release endpoint. */
sealed interface UpdateHttpResult {
    data class Success(val body: String) : UpdateHttpResult
    data class HttpError(val code: Int) : UpdateHttpResult
    data object Offline : UpdateHttpResult
}

/** Injectable transport so update-check behaviour is testable without a network. */
interface UpdateHttpClient {
    suspend fun get(url: String): UpdateHttpResult
}

/**
 * Minimal `HttpURLConnection` transport. The response is size-capped, redirects
 * are followed, and every failure (DNS, timeout, TLS) is reported as
 * [UpdateHttpResult.Offline] so the UI can stay offline-first.
 */
class UrlConnectionUpdateHttpClient : UpdateHttpClient {

    override suspend fun get(url: String): UpdateHttpResult = withContext(Dispatchers.IO) {
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 5_000
                connection.readTimeout = 6_000
                connection.instanceFollowRedirects = true
                connection.doInput = true
                connection.doOutput = false
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "FleetPulse-UpdateCheck/1")
                connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                val code = connection.responseCode
                if (code == HttpURLConnection.HTTP_OK) {
                    UpdateHttpResult.Success(connection.inputStream.readLimited(MAX_BODY_BYTES))
                } else {
                    UpdateHttpResult.HttpError(code)
                }
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            UpdateHttpResult.Offline
        }
    }

    private companion object {
        const val MAX_BODY_BYTES = 256 * 1024
    }
}

/** Persisted result of the last check, used to throttle automatic checks. */
data class CachedUpdateCheck(
    val checkedAtMillis: Long,
    val metadata: String?,
    val failure: String?,
)

interface UpdateCheckCache {
    suspend fun read(): CachedUpdateCheck?
    suspend fun write(value: CachedUpdateCheck)
}

class DataStoreUpdateCheckCache(context: Context) : UpdateCheckCache {

    private val store = context.fleetDataStore

    override suspend fun read(): CachedUpdateCheck? {
        val prefs = store.data.first()
        val checkedAt = prefs[Keys.checkedAt] ?: return null
        return CachedUpdateCheck(
            checkedAtMillis = checkedAt,
            metadata = prefs[Keys.metadata],
            failure = prefs[Keys.failure],
        )
    }

    override suspend fun write(value: CachedUpdateCheck) {
        store.edit { prefs ->
            prefs[Keys.checkedAt] = value.checkedAtMillis
            if (value.metadata != null) {
                prefs[Keys.metadata] = value.metadata
            } else {
                prefs.remove(Keys.metadata)
            }
            if (value.failure != null) {
                prefs[Keys.failure] = value.failure
            } else {
                prefs.remove(Keys.failure)
            }
        }
    }

    private object Keys {
        val checkedAt = longPreferencesKey("app_update_checked_at")
        val metadata = stringPreferencesKey("app_update_metadata")
        val failure = stringPreferencesKey("app_update_failure")
    }
}

/**
 * Checks the latest stable GitHub release for this project.
 *
 * - Automatic checks are throttled: within [minCheckIntervalMillis] the cached
 *   metadata is re-evaluated instead of hitting the network again. Manual
 *   checks bypass the throttle.
 * - Only validated metadata is cached; failures are cached as a short marker so
 *   a flaky connection is not retried on every app start.
 * - The release page is never opened here and nothing is downloaded or
 *   installed. Callers only display the validated URL.
 */
class AppUpdateRepository(
    private val cache: UpdateCheckCache,
    private val currentVersion: String,
    private val currentVersionCode: Int = 0,
    private val http: UpdateHttpClient = UrlConnectionUpdateHttpClient(),
    private val now: () -> Long = System::currentTimeMillis,
    private val minCheckIntervalMillis: Long = DEFAULT_INTERVAL_MS,
    private val packageName: String = UpdateManifestParser.DEFAULT_PACKAGE_NAME,
) {

    suspend fun check(force: Boolean = false): UpdateCheckResult {
        val cached = cache.read()
        if (!force && cached != null && isFresh(cached)) {
            return cached.toResult()
        }
        return when (val response = http.get(SupportConfig.RELEASE_API_URL)) {
            is UpdateHttpResult.Success -> handleReleaseResponse(response.body)
            is UpdateHttpResult.HttpError -> {
                cache.write(CachedUpdateCheck(now(), null, "http:${response.code}"))
                failureResult(response.code)
            }
            UpdateHttpResult.Offline -> {
                cache.write(CachedUpdateCheck(now(), null, "offline"))
                UpdateCheckResult.Offline
            }
        }
    }

    private suspend fun handleReleaseResponse(releaseBody: String): UpdateCheckResult {
        val metadata = UpdateMetadataParser.parse(releaseBody)
        if (metadata !is ReleaseMetadata.Stable) {
            // Keep legacy behaviour: invalid/unsupported release metadata is
            // cached and re-evaluated (never treated as an update).
            cache.write(CachedUpdateCheck(now(), releaseBody, null))
            return UpdateMetadataParser.evaluate(releaseBody, currentVersion)
        }
        val manifestUrl = metadata.manifestUrl
        if (manifestUrl == null) {
            // Releases published before the update manifest existed still
            // offer only their validated GitHub release page.
            cache.write(CachedUpdateCheck(now(), releaseBody, null))
            return UpdateMetadataParser.evaluate(releaseBody, currentVersion)
        }
        return when (val manifestResponse = http.get(manifestUrl)) {
            is UpdateHttpResult.Success -> {
                val result = UpdateManifestParser.evaluate(
                    json = manifestResponse.body,
                    currentVersion = currentVersion,
                    currentVersionCode = currentVersionCode,
                    expectedPackageName = packageName,
                    expectedVersion = metadata.release.version,
                )
                if (result is UpdateCheckResult.InvalidMetadata) {
                    cache.write(CachedUpdateCheck(now(), null, "invalid:${result.reason}"))
                } else {
                    cache.write(CachedUpdateCheck(now(), manifestResponse.body, null))
                }
                result
            }
            is UpdateHttpResult.HttpError -> {
                cache.write(CachedUpdateCheck(now(), null, "http:${manifestResponse.code}"))
                failureResult(manifestResponse.code)
            }
            UpdateHttpResult.Offline -> {
                cache.write(CachedUpdateCheck(now(), null, "offline"))
                UpdateCheckResult.Offline
            }
        }
    }

    private fun cachedMetadataResult(body: String): UpdateCheckResult =
        if (UpdateManifestParser.isManifestJson(body)) {
            UpdateManifestParser.evaluate(
                json = body,
                currentVersion = currentVersion,
                currentVersionCode = currentVersionCode,
                expectedPackageName = packageName,
            )
        } else {
            UpdateMetadataParser.evaluate(body, currentVersion)
        }

    private fun isFresh(cached: CachedUpdateCheck): Boolean {
        val age = now() - cached.checkedAtMillis
        return age in 0 until minCheckIntervalMillis
    }

    private fun CachedUpdateCheck.toResult(): UpdateCheckResult {
        metadata?.let { body ->
            return cachedMetadataResult(body)
        }
        return when {
            failure == "offline" -> UpdateCheckResult.Offline
            failure?.startsWith("http:") == true ->
                failureResult(failure.removePrefix("http:").toIntOrNull() ?: 0)
            failure?.startsWith("invalid:") == true ->
                UpdateCheckResult.InvalidMetadata(failure.removePrefix("invalid:"))
            else -> UpdateCheckResult.ServiceUnavailable("No update information available")
        }
    }

    private fun failureResult(code: Int): UpdateCheckResult = when (code) {
        403, 429 ->
            UpdateCheckResult.ServiceUnavailable("GitHub rate limit reached; try again later")
        else ->
            UpdateCheckResult.ServiceUnavailable("GitHub returned HTTP $code")
    }

    companion object {
        const val DEFAULT_INTERVAL_MS = 24 * 60 * 60 * 1000L
    }
}

private fun InputStream.readLimited(maxBytes: Int): String {
    val buffer = ByteArray(8 * 1024)
    val out = ByteArrayOutputStream()
    var total = 0
    while (total < maxBytes) {
        val read = read(buffer)
        if (read <= 0) break
        val take = minOf(read, maxBytes - total)
        out.write(buffer, 0, take)
        total += take
    }
    return out.toByteArray().toString(Charsets.UTF_8)
}
