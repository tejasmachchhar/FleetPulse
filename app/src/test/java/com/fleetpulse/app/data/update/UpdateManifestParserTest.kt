package com.fleetpulse.app.data.update

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManifestParserTest {

    private fun manifestJson(
        schemaVersion: Int = 1,
        packageName: String = "com.fleetpulse.app",
        versionName: String = "5.11.0",
        versionCode: Int = 24,
        apkUrl: String? = null,
        apkSizeBytes: Long = 4_096L,
        apkSha256: String = "a".repeat(64),
        htmlUrl: String? = null,
        releaseNotes: String = "Security and stability improvements",
        mandatory: Boolean = false,
    ): String {
        val tag = "v$versionName"
        return JSONObject().apply {
            put("schemaVersion", schemaVersion)
            put("packageName", packageName)
            put("versionName", versionName)
            put("versionCode", versionCode)
            put(
                "apkUrl",
                apkUrl ?: "https://github.com/tejasmachchhar/FleetPulse/releases/download/" +
                    "$tag/FleetPulse-$versionName-release.apk",
            )
            put("apkSizeBytes", apkSizeBytes)
            put("apkSha256", apkSha256)
            put(
                "htmlUrl",
                htmlUrl ?: "https://github.com/tejasmachchhar/FleetPulse/releases/tag/$tag",
            )
            put("releaseNotes", releaseNotes)
            put("publishedAt", "2026-12-29T10:00:00Z")
            put("mandatory", mandatory)
        }.toString()
    }

    @Test
    fun `parses a valid update manifest`() {
        val result = UpdateManifestParser.parse(manifestJson(), expectedVersion = AppVersion(5, 11, 0))
        assertTrue(result is UpdateManifestParser.ParseResult.Valid)
        val release = (result as UpdateManifestParser.ParseResult.Valid).release
        assertEquals(AppVersion(5, 11, 0), release.version)
        assertEquals("v5.11.0", release.tagName)
        assertEquals(24, release.versionCode)
        assertEquals("Security and stability improvements", release.notes)
        assertEquals(4_096L, release.apk?.sizeBytes)
        assertEquals("a".repeat(64), release.apk?.sha256)
        assertFalse(release.mandatory)
        assertTrue(UpdateManifestParser.isManifestJson(manifestJson()))
    }

    @Test
    fun `unsupported schema version is rejected`() {
        listOf(0, 2, -1).forEach { schema ->
            val result = UpdateManifestParser.parse(manifestJson(schemaVersion = schema))
            assertTrue(result is UpdateManifestParser.ParseResult.Invalid)
        }
        assertFalse(UpdateManifestParser.isManifestJson("""{"packageName":"x"}"""))
    }

    @Test
    fun `wrong package identity is rejected`() {
        val result = UpdateManifestParser.parse(manifestJson(packageName = "com.example.other"))
        assertTrue(result is UpdateManifestParser.ParseResult.Invalid)
        assertTrue(
            (result as UpdateManifestParser.ParseResult.Invalid)
                .reason.contains("different application"),
        )
    }

    @Test
    fun `version name must be semantic and match the release tag`() {
        assertTrue(UpdateManifestParser.parse(manifestJson(versionName = "v5.11.0")) is UpdateManifestParser.ParseResult.Invalid)
        assertTrue(UpdateManifestParser.parse(manifestJson(versionName = "nightly")) is UpdateManifestParser.ParseResult.Invalid)
        val mismatch = UpdateManifestParser.parse(
            manifestJson(versionName = "5.11.0"),
            expectedVersion = AppVersion(5, 12, 0),
        )
        assertTrue(mismatch is UpdateManifestParser.ParseResult.Invalid)
    }

    @Test
    fun `version code must be positive`() {
        listOf(0, -5).forEach { code ->
            assertTrue(
                UpdateManifestParser.parse(manifestJson(versionCode = code)) is UpdateManifestParser.ParseResult.Invalid,
            )
        }
    }

    @Test
    fun `version code is authoritative over version name strings`() {
        // Same version name, higher version code: still a newer build.
        val sameNameNewerCode = UpdateManifestParser.evaluate(
            json = manifestJson(versionName = "5.10.0", versionCode = 24),
            currentVersion = "5.10.0",
            currentVersionCode = 23,
        )
        assertTrue(sameNameNewerCode is UpdateCheckResult.UpdateAvailable)

        // Higher version name, equal/lower version code: never offered.
        val newerNameSameCode = UpdateManifestParser.evaluate(
            json = manifestJson(versionName = "5.12.0", versionCode = 23),
            currentVersion = "5.10.0",
            currentVersionCode = 23,
        )
        assertTrue(newerNameSameCode is UpdateCheckResult.UpToDate)

        // Higher version code is newer even if the installed version name sorts higher.
        val higherCodeOlderName = UpdateManifestParser.evaluate(
            json = manifestJson(versionName = "5.9.0", versionCode = 24),
            currentVersion = "5.10.0",
            currentVersionCode = 23,
        )
        assertTrue(higherCodeOlderName is UpdateCheckResult.UpdateAvailable)
    }

    @Test
    fun `untrusted apk urls are rejected`() {
        val badUrls = listOf(
            "http://github.com/tejasmachchhar/FleetPulse/releases/download/v5.11.0/FleetPulse-5.11.0-release.apk",
            "https://evil.example/tejasmachchhar/FleetPulse/releases/download/v5.11.0/app.apk",
            "https://github.com/attacker/FleetPulse/releases/download/v5.11.0/app.apk",
            "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.10.0/FleetPulse-5.11.0-release.apk",
            "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.11.0/notes.txt",
            "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.11.0/app.apk?token=1",
            "https://github.com@evil.example/tejasmachchhar/FleetPulse/releases/download/v5.11.0/app.apk",
        )
        badUrls.forEach { url ->
            val result = UpdateManifestParser.parse(manifestJson(apkUrl = url))
            assertTrue("expected rejection for $url", result is UpdateManifestParser.ParseResult.Invalid)
        }
    }

    @Test
    fun `invalid size and checksum are rejected`() {
        assertTrue(
            UpdateManifestParser.parse(manifestJson(apkSizeBytes = 0)) is UpdateManifestParser.ParseResult.Invalid,
        )
        assertTrue(
            UpdateManifestParser.parse(
                manifestJson(apkSizeBytes = UpdateManifestParser.MAX_APK_BYTES + 1),
            ) is UpdateManifestParser.ParseResult.Invalid,
        )
        listOf("", "abc", "g".repeat(64), "a".repeat(63), "a".repeat(65)).forEach { sha ->
            assertTrue(
                UpdateManifestParser.parse(manifestJson(apkSha256 = sha)) is UpdateManifestParser.ParseResult.Invalid,
            )
        }
    }

    @Test
    fun `untrusted release page is rejected`() {
        val result = UpdateManifestParser.parse(
            manifestJson(htmlUrl = "https://evil.example/releases/tag/v5.11.0"),
        )
        assertTrue(result is UpdateManifestParser.ParseResult.Invalid)
    }

    @Test
    fun `mandatory flag is parsed and long notes are capped`() {
        val result = UpdateManifestParser.parse(
            manifestJson(mandatory = true, releaseNotes = "x".repeat(2_000)),
        )
        val release = (result as UpdateManifestParser.ParseResult.Valid).release
        assertTrue(release.mandatory)
        assertTrue(release.notes!!.length <= 1_201)
        assertTrue(release.notes!!.endsWith("…"))
    }

    @Test
    fun `malformed manifest is rejected`() {
        assertTrue(UpdateManifestParser.parse("{not json") is UpdateManifestParser.ParseResult.Invalid)
        val missing = JSONObject().put("schemaVersion", 1).toString()
        assertTrue(UpdateManifestParser.parse(missing) is UpdateManifestParser.ParseResult.Invalid)
    }

    @Test
    fun `manifest-backed release converts to downloadable artifact only when complete`() {
        val release = (UpdateManifestParser.parse(manifestJson()) as UpdateManifestParser.ParseResult.Valid).release
        val artifact = release.toUpdateArtifact()
        assertEquals(24, artifact?.versionCode)
        assertEquals("5.11.0", artifact?.versionName)
        assertEquals(4_096L, artifact?.sizeBytes)

        val legacy = ReleaseInfo(
            version = AppVersion(5, 10, 0),
            tagName = "v5.10.0",
            title = "FleetPulse 5.10.0",
            htmlUrl = "https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.10.0",
            publishedAt = null,
            notes = null,
        )
        assertNull(legacy.toUpdateArtifact())
    }
}
