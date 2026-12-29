package com.fleetpulse.app.data.update

import org.json.JSONObject

/**
 * Versioned release update manifest published as a release asset by
 * `.github/workflows/release.yml`.
 *
 * Schema version 1 fields:
 * - `schemaVersion` (1)
 * - `packageName` (must match the installed application id)
 * - `versionName` (semantic version without the leading `v`)
 * - `versionCode` (positive integer, authoritative for update checks)
 * - `apkUrl` (GitHub release download URL for this tag)
 * - `apkSizeBytes` (positive size, capped)
 * - `apkSha256` (64 hexadecimal characters)
 * - `htmlUrl` (official GitHub release page)
 * - `releaseNotes` (optional, capped for the chip/About screen)
 * - `publishedAt` (optional ISO timestamp)
 * - `mandatory` (optional boolean, default false)
 */
object UpdateManifestParser {

    const val SCHEMA_VERSION = 1
    const val ASSET_NAME = "update-manifest.json"
    const val DEFAULT_PACKAGE_NAME = "com.fleetpulse.app"
    const val MAX_APK_BYTES = 150L * 1024L * 1024L
    private const val MAX_NOTES_LENGTH = 1_200
    private val SHA256_PATTERN = Regex("^[0-9a-fA-F]{64}$")

    sealed interface ParseResult {
        data class Valid(val release: ReleaseInfo) : ParseResult
        data class Invalid(val reason: String) : ParseResult
    }

    fun isManifestJson(json: String): Boolean = try {
        JSONObject(json).has("schemaVersion")
    } catch (_: Exception) {
        false
    }

    fun parse(
        json: String,
        expectedPackageName: String = DEFAULT_PACKAGE_NAME,
        expectedVersion: AppVersion? = null,
    ): ParseResult {
        val root = try {
            JSONObject(json)
        } catch (_: Exception) {
            return ParseResult.Invalid("Update manifest is not valid JSON")
        }
        if (!root.has("schemaVersion") || root.optInt("schemaVersion", -1) != SCHEMA_VERSION) {
            return ParseResult.Invalid("Update manifest schema is not supported")
        }
        val packageName = root.optString("packageName").trim()
        if (packageName != expectedPackageName) {
            return ParseResult.Invalid("Update manifest is for a different application")
        }
        val versionName = root.optString("versionName").trim()
        if (versionName.isEmpty() || versionName.startsWith("v", ignoreCase = true)) {
            return ParseResult.Invalid("Update manifest version name is invalid")
        }
        val version = AppVersion.parse(versionName)
            ?: return ParseResult.Invalid("Update manifest version name is not a semantic version")
        if (expectedVersion != null && version != expectedVersion) {
            return ParseResult.Invalid("Update manifest version does not match its release")
        }
        val versionCode = root.optInt("versionCode", 0)
        if (versionCode <= 0) {
            return ParseResult.Invalid("Update manifest version code is invalid")
        }
        val tag = "v$versionName"
        val apkUrl = root.optString("apkUrl").trim()
        val apkFileName = apkUrl.substringAfterLast('/', missingDelimiterValue = "")
        if (!UpdateMetadataParser.isTrustedReleaseAssetUrl(apkUrl, tag, apkFileName) ||
            !apkFileName.endsWith(".apk", ignoreCase = true)
        ) {
            return ParseResult.Invalid("Update APK URL is not an official FleetPulse release asset")
        }
        val size = root.optLong("apkSizeBytes", 0L)
        if (size <= 0L || size > MAX_APK_BYTES) {
            return ParseResult.Invalid("Update APK size is invalid")
        }
        val sha = root.optString("apkSha256").trim()
        if (!SHA256_PATTERN.matches(sha)) {
            return ParseResult.Invalid("Update APK checksum is invalid")
        }
        val htmlUrl = root.optString("htmlUrl").trim()
        if (!UpdateMetadataParser.isTrustedReleaseUrl(htmlUrl)) {
            return ParseResult.Invalid("Update release page is not an official FleetPulse URL")
        }
        val notes = root.optString("releaseNotes").trim()
            .ifBlank { null }
            ?.let { body ->
                if (body.length > MAX_NOTES_LENGTH) {
                    body.take(MAX_NOTES_LENGTH).trimEnd() + "…"
                } else {
                    body
                }
            }
        val publishedAt = root.optString("publishedAt").trim().ifBlank { null }
        return ParseResult.Valid(
            ReleaseInfo(
                version = version,
                tagName = tag,
                title = "FleetPulse $versionName",
                htmlUrl = htmlUrl,
                publishedAt = publishedAt,
                notes = notes,
                versionCode = versionCode,
                apk = UpdateApkInfo(
                    url = apkUrl,
                    sizeBytes = size,
                    sha256 = sha.lowercase(),
                ),
                mandatory = root.optBoolean("mandatory", false),
            ),
        )
    }

    /**
     * Evaluates a manifest against the installed package. Version codes are
     * authoritative: a manifest whose `versionCode` is not greater than the
     * installed code is never offered, regardless of version-name strings.
     */
    fun evaluate(
        json: String,
        currentVersion: String,
        currentVersionCode: Int,
        expectedPackageName: String = DEFAULT_PACKAGE_NAME,
        expectedVersion: AppVersion? = null,
    ): UpdateCheckResult = when (
        val parsed = parse(json, expectedPackageName, expectedVersion)
    ) {
        is ParseResult.Invalid -> UpdateCheckResult.InvalidMetadata(parsed.reason)
        is ParseResult.Valid -> {
            val release = parsed.release
            if ((release.versionCode ?: 0) > currentVersionCode) {
                UpdateCheckResult.UpdateAvailable(currentVersion, release)
            } else {
                UpdateCheckResult.UpToDate(currentVersion, release.tagName)
            }
        }
    }
}
