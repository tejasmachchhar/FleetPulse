package com.fleetpulse.app.data.update

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateMetadataParserTest {

    private fun json(
        tag: String = "v5.5.0",
        url: String = "https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.5.0",
        name: String = "FleetPulse 5.5.0",
        body: String = "Release notes",
        prerelease: Boolean = false,
        draft: Boolean = false,
        includeTag: Boolean = true,
        includeUrl: Boolean = true,
    ): String {
        val obj = JSONObject()
        if (includeTag) obj.put("tag_name", tag)
        if (includeUrl) obj.put("html_url", url)
        obj.put("name", name)
        obj.put("body", body)
        obj.put("prerelease", prerelease)
        obj.put("draft", draft)
        obj.put("published_at", "2026-12-01T10:00:00Z")
        return obj.toString()
    }

    @Test
    fun `parses a stable release`() {
        val metadata = UpdateMetadataParser.parse(json())
        assertTrue(metadata is ReleaseMetadata.Stable)
        val release = (metadata as ReleaseMetadata.Stable).release
        assertEquals("v5.5.0", release.tagName)
        assertEquals(AppVersion(5, 5, 0), release.version)
        assertEquals("FleetPulse 5.5.0", release.title)
        assertEquals("https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.5.0", release.htmlUrl)
        assertEquals("2026-12-01", release.publishedAt?.take(10))
    }

    @Test
    fun `newer stable release is an update`() {
        val result = UpdateMetadataParser.evaluate(json(), "5.4.0")
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        assertEquals("v5.5.0", (result as UpdateCheckResult.UpdateAvailable).release.tagName)
    }

    @Test
    fun `equal or older release is up to date`() {
        assertTrue(UpdateMetadataParser.evaluate(json(), "5.5.0") is UpdateCheckResult.UpToDate)
        assertTrue(UpdateMetadataParser.evaluate(json(), "5.6.1") is UpdateCheckResult.UpToDate)
    }

    @Test
    fun `prereleases are never offered as stable updates`() {
        assertTrue(
            UpdateMetadataParser.parse(json(prerelease = true)) is ReleaseMetadata.NoStableRelease,
        )
        val result = UpdateMetadataParser.evaluate(json(prerelease = true), "5.4.0")
        assertTrue(result is UpdateCheckResult.InvalidMetadata)
    }

    @Test
    fun `drafts are never offered`() {
        assertTrue(UpdateMetadataParser.parse(json(draft = true)) is ReleaseMetadata.NoStableRelease)
    }

    @Test
    fun `malformed json is rejected`() {
        assertTrue(UpdateMetadataParser.parse("{not json") is ReleaseMetadata.Invalid)
        val result = UpdateMetadataParser.evaluate("{not json", "5.4.0")
        assertTrue(result is UpdateCheckResult.InvalidMetadata)
    }

    @Test
    fun `missing or invalid tag is rejected`() {
        assertTrue(UpdateMetadataParser.parse(json(includeTag = false)) is ReleaseMetadata.Invalid)
        assertTrue(UpdateMetadataParser.parse(json(tag = "nightly")) is ReleaseMetadata.Invalid)
        assertTrue(UpdateMetadataParser.parse(json(tag = "5.5")) is ReleaseMetadata.Invalid)
    }

    @Test
    fun `missing page url is rejected`() {
        assertTrue(UpdateMetadataParser.parse(json(includeUrl = false)) is ReleaseMetadata.Invalid)
    }

    @Test
    fun `untrusted release urls are rejected`() {
        val badUrls = listOf(
            "http://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.5.0",
            "javascript:alert(1)",
            "https://evil.example/tejasmachchhar/FleetPulse/releases/tag/v5.5.0",
            "https://github.com@evil.example/tejasmachchhar/FleetPulse/releases/tag/v5.5.0",
            "https://github.com/attacker/FleetPulse/releases/tag/v5.5.0",
            "https://github.com/tejasmachchhar/FleetPulse/releases-evil/tag/v5.5.0",
            "https://github.com/tejasmachchhar/FleetPulse/archive/refs/tags/v5.5.0.zip",
            "https://raw.githubusercontent.com/tejasmachchhar/FleetPulse/main/CHANGELOG.md",
            "not a url",
        )
        badUrls.forEach { url ->
            assertFalse("expected rejection for $url", UpdateMetadataParser.isTrustedReleaseUrl(url))
            assertTrue(
                "expected invalid metadata for $url",
                UpdateMetadataParser.parse(json(url = url)) is ReleaseMetadata.Invalid,
            )
        }
    }

    @Test
    fun `official release urls are accepted`() {
        listOf(
            "https://github.com/tejasmachchhar/FleetPulse/releases",
            "https://github.com/tejasmachchhar/FleetPulse/releases/",
            "https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.5.0",
            "https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.5.0?expanded=true",
        ).forEach { url ->
            assertTrue("expected acceptance for $url", UpdateMetadataParser.isTrustedReleaseUrl(url))
        }
    }

    @Test
    fun `long notes are truncated and blank title falls back to the tag`() {
        val metadata = UpdateMetadataParser.parse(
            json(name = "   ", body = "x".repeat(2_000)),
        )
        val release = (metadata as ReleaseMetadata.Stable).release
        assertEquals("FleetPulse v5.5.0", release.title)
        assertTrue(release.notes!!.length <= 1_201)
        assertTrue(release.notes!!.endsWith("…"))
    }

    private fun releaseWithAsset(
        tag: String = "v5.5.0",
        assetName: String = UpdateManifestParser.ASSET_NAME,
        assetUrl: String =
            "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.5.0/update-manifest.json",
    ): String = JSONObject().apply {
        put("tag_name", tag)
        put("html_url", "https://github.com/tejasmachchhar/FleetPulse/releases/tag/$tag")
        put("name", "FleetPulse ${tag.removePrefix("v")}")
        put("body", "Release notes")
        put("prerelease", false)
        put("draft", false)
        put("published_at", "2026-12-01T10:00:00Z")
        put(
            "assets",
            org.json.JSONArray().put(
                JSONObject().apply {
                    put("name", assetName)
                    put("browser_download_url", assetUrl)
                },
            ),
        )
    }.toString()

    @Test
    fun `official update manifest asset url is extracted`() {
        val metadata = UpdateMetadataParser.parse(releaseWithAsset())
        assertTrue(metadata is ReleaseMetadata.Stable)
        assertEquals(
            "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.5.0/update-manifest.json",
            (metadata as ReleaseMetadata.Stable).manifestUrl,
        )
    }

    @Test
    fun `release without update manifest asset keeps legacy path`() {
        val metadata = UpdateMetadataParser.parse(
            releaseWithAsset(assetName = "FleetPulse-5.5.0-release.apk"),
        )
        assertTrue(metadata is ReleaseMetadata.Stable)
        assertNull((metadata as ReleaseMetadata.Stable).manifestUrl)
    }

    @Test
    fun `untrusted update manifest asset url rejects the release`() {
        listOf(
            "https://evil.example/tejasmachchhar/FleetPulse/releases/download/v5.5.0/update-manifest.json",
            "http://github.com/tejasmachchhar/FleetPulse/releases/download/v5.5.0/update-manifest.json",
            "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.4.0/update-manifest.json",
            "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.5.0/update-manifest.json?x=1",
            "https://github.com/attacker/FleetPulse/releases/download/v5.5.0/update-manifest.json",
            "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.5.0/../other.json",
        ).forEach { url ->
            val metadata = UpdateMetadataParser.parse(releaseWithAsset(assetUrl = url))
            assertTrue("expected invalid for $url", metadata is ReleaseMetadata.Invalid)
        }
    }
}
