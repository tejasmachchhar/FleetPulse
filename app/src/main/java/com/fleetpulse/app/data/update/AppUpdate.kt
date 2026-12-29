package com.fleetpulse.app.data.update

import org.json.JSONObject
import java.net.URI

/**
 * A semantic version as published by a Git tag (`v5.5.0`, `5.5.0-beta.1`).
 *
 * Only the three numeric components and an optional prerelease suffix are
 * modelled. Build metadata (`+sha`) is accepted and ignored, because it never
 * changes ordering. Comparison follows Semantic Versioning: a release sorts
 * after its prereleases, numeric identifiers compare numerically, and a
 * numeric identifier sorts before an alphanumeric one.
 */
data class AppVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val prerelease: List<String> = emptyList(),
) : Comparable<AppVersion> {

    val isPrerelease: Boolean get() = prerelease.isNotEmpty()

    override fun compareTo(other: AppVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        return comparePrerelease(prerelease, other.prerelease)
    }

    override fun toString(): String = buildString {
        append("$major.$minor.$patch")
        if (prerelease.isNotEmpty()) append("-").append(prerelease.joinToString("."))
    }

    companion object {
        private val PATTERN = Regex(
            "^[vV]?(\\d{1,9})\\.(\\d{1,9})\\.(\\d{1,9})" +
                "(?:-([0-9A-Za-z.-]{1,64}))?(?:\\+[0-9A-Za-z.-]{1,64})?$",
        )

        fun parse(raw: String?): AppVersion? {
            val value = raw?.trim().orEmpty()
            if (value.isEmpty()) return null
            val match = PATTERN.matchEntire(value) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: return null
            val prerelease = if (match.groupValues[4].isEmpty()) {
                emptyList()
            } else {
                val parts = match.groupValues[4].split('.')
                if (parts.any { it.isEmpty() }) return null
                parts
            }
            return AppVersion(major, minor, patch, prerelease)
        }

        private fun comparePrerelease(a: List<String>, b: List<String>): Int {
            if (a.isEmpty() && b.isEmpty()) return 0
            // A release (no prerelease) sorts after any prerelease.
            if (a.isEmpty()) return 1
            if (b.isEmpty()) return -1
            val shared = minOf(a.size, b.size)
            for (i in 0 until shared) {
                val left = a[i]
                val right = b[i]
                val leftNumber = left.toIntOrNull()
                val rightNumber = right.toIntOrNull()
                val comparison = when {
                    leftNumber != null && rightNumber != null ->
                        leftNumber.compareTo(rightNumber)
                    leftNumber != null -> -1
                    rightNumber != null -> 1
                    else -> left.compareTo(right)
                }
                if (comparison != 0) return comparison
            }
            return a.size.compareTo(b.size)
        }
    }
}

/** Verified APK coordinates from a release update manifest. */
data class UpdateApkInfo(
    val url: String,
    val sizeBytes: Long,
    val sha256: String,
)

/** Release metadata that has passed version and URL validation. */
data class ReleaseInfo(
    val version: AppVersion,
    val tagName: String,
    val title: String,
    val htmlUrl: String,
    val publishedAt: String?,
    val notes: String?,
    /** Present only when a release update manifest supplied APK integrity data. */
    val versionCode: Int? = null,
    val apk: UpdateApkInfo? = null,
    /**
     * Release-policy flag for security-critical updates. Even a mandatory
     * update still uses the ordinary Android confirmation flow and never
     * disables offline use of the installed app.
     */
    val mandatory: Boolean = false,
) {
    /** Stable dismissal key, changing whenever a different release is offered. */
    fun dismissKey(): String = versionCode?.let { "code:$it" } ?: "version:$version"
}

/** Outcome of one update check. */
sealed interface UpdateCheckResult {
    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
    ) : UpdateCheckResult

    data class UpdateAvailable(
        val currentVersion: String,
        val release: ReleaseInfo,
    ) : UpdateCheckResult

    data object Offline : UpdateCheckResult

    data class ServiceUnavailable(val reason: String) : UpdateCheckResult

    data class InvalidMetadata(val reason: String) : UpdateCheckResult
}

/** State rendered by the About screen. */
sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object Checking : AppUpdateUiState

    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
    ) : AppUpdateUiState

    data class UpdateAvailable(
        val currentVersion: String,
        val release: ReleaseInfo,
    ) : AppUpdateUiState

    data object Offline : AppUpdateUiState

    data class Unavailable(val reason: String) : AppUpdateUiState

    data class Invalid(val reason: String) : AppUpdateUiState
}

fun UpdateCheckResult.toUiState(): AppUpdateUiState = when (this) {
    is UpdateCheckResult.UpToDate ->
        AppUpdateUiState.UpToDate(currentVersion, latestVersion)
    is UpdateCheckResult.UpdateAvailable ->
        AppUpdateUiState.UpdateAvailable(currentVersion, release)
    UpdateCheckResult.Offline -> AppUpdateUiState.Offline
    is UpdateCheckResult.ServiceUnavailable -> AppUpdateUiState.Unavailable(reason)
    is UpdateCheckResult.InvalidMetadata -> AppUpdateUiState.Invalid(reason)
}

/** Parsed-but-untrusted release metadata. */
sealed interface ReleaseMetadata {
    data class Stable(
        val release: ReleaseInfo,
        /** Validated GitHub asset URL for `update-manifest.json`, if published. */
        val manifestUrl: String? = null,
    ) : ReleaseMetadata

    data class Invalid(val reason: String) : ReleaseMetadata
    data object NoStableRelease : ReleaseMetadata
}

/**
 * Validates the JSON returned by the GitHub `releases/latest` endpoint.
 *
 * Everything here is treated as untrusted input: the tag must be a semantic
 * version, drafts and prereleases are never offered as a stable update, and
 * the page URL must be an `https://github.com/tejasmachchhar/FleetPulse/releases`
 * destination. Nothing is downloaded or executed.
 */
object UpdateMetadataParser {

    private const val MAX_NOTES_LENGTH = 1_200
    private const val TRUSTED_HOST = "github.com"
    private const val TRUSTED_PATH_PREFIX = "/tejasmachchhar/FleetPulse/releases"

    fun isTrustedReleaseUrl(url: String): Boolean {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        if (!isTrustedGitHubUri(uri)) return false
        val path = uri.path.orEmpty()
        return path == TRUSTED_PATH_PREFIX || path.startsWith("$TRUSTED_PATH_PREFIX/")
    }

    /**
     * Accepts only release-asset download URLs under this repository and tag,
     * for example:
     * `https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.11.0/update-manifest.json`.
     */
    fun isTrustedReleaseAssetUrl(url: String, tag: String, fileName: String): Boolean {
        if (!isSafeAssetSegment(tag) || !isSafeAssetSegment(fileName)) return false
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        if (!isTrustedGitHubUri(uri)) return false
        if (uri.query != null || uri.fragment != null) return false
        val expected = "$TRUSTED_PATH_PREFIX/download/$tag/$fileName"
        return uri.path == expected
    }

    private fun isTrustedGitHubUri(uri: URI): Boolean {
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (!uri.host.equals(TRUSTED_HOST, ignoreCase = true)) return false
        // Reject user-info tricks such as https://github.com@evil.example/...
        if (uri.userInfo != null) return false
        if (uri.port != -1 && uri.port != 443) return false
        return true
    }

    private fun isSafeAssetSegment(value: String): Boolean =
        value.isNotBlank() &&
            value.length <= 160 &&
            !value.contains('/') &&
            !value.contains('\\') &&
            !value.contains("..") &&
            value.all { it.isLetterOrDigit() || it in "._-" }

    fun parse(json: String): ReleaseMetadata {
        val root = try {
            JSONObject(json)
        } catch (_: Exception) {
            return ReleaseMetadata.Invalid("Response is not valid JSON")
        }
        if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) {
            return ReleaseMetadata.NoStableRelease
        }
        val tag = root.optString("tag_name").trim()
        if (tag.isEmpty()) return ReleaseMetadata.Invalid("Release has no tag")
        val version = AppVersion.parse(tag)
            ?: return ReleaseMetadata.Invalid("Release tag is not a version")
        val url = root.optString("html_url").trim()
        if (url.isEmpty()) return ReleaseMetadata.Invalid("Release has no page URL")
        if (!isTrustedReleaseUrl(url)) {
            return ReleaseMetadata.Invalid("Release page is not an official FleetPulse URL")
        }
        var manifestUrl: String? = null
        val assets = root.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                if (asset.optString("name") != UpdateManifestParser.ASSET_NAME) continue
                val candidate = asset.optString("browser_download_url").trim()
                if (!isTrustedReleaseAssetUrl(candidate, tag, UpdateManifestParser.ASSET_NAME)) {
                    return ReleaseMetadata.Invalid(
                        "Update manifest is not an official FleetPulse release asset",
                    )
                }
                manifestUrl = candidate
                break
            }
        }
        val title = root.optString("name").trim().ifBlank { "FleetPulse $tag" }
        val publishedAt = root.optString("published_at").trim().ifBlank { null }
        val notes = root.optString("body").trim()
            .ifBlank { null }
            ?.let { body ->
                if (body.length > MAX_NOTES_LENGTH) {
                    body.take(MAX_NOTES_LENGTH).trimEnd() + "…"
                } else {
                    body
                }
            }
        return ReleaseMetadata.Stable(
            release = ReleaseInfo(
                version = version,
                tagName = tag,
                title = title,
                htmlUrl = url,
                publishedAt = publishedAt,
                notes = notes,
            ),
            manifestUrl = manifestUrl,
        )
    }

    fun evaluate(json: String, currentVersion: String): UpdateCheckResult {
        val current = AppVersion.parse(currentVersion)
            ?: return UpdateCheckResult.InvalidMetadata("Installed version is not a semantic version")
        return when (val metadata = parse(json)) {
            is ReleaseMetadata.Invalid ->
                UpdateCheckResult.InvalidMetadata(metadata.reason)
            ReleaseMetadata.NoStableRelease ->
                UpdateCheckResult.InvalidMetadata("No stable release is published")
            is ReleaseMetadata.Stable -> {
                val release = metadata.release
                if (release.version > current) {
                    UpdateCheckResult.UpdateAvailable(currentVersion, release)
                } else {
                    UpdateCheckResult.UpToDate(currentVersion, release.tagName)
                }
            }
        }
    }
}
