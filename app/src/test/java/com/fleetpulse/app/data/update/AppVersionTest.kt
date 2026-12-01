package com.fleetpulse.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {

    @Test
    fun `parses plain and v-prefixed versions`() {
        assertEquals(AppVersion(5, 4, 0), AppVersion.parse("5.4.0"))
        assertEquals(AppVersion(5, 5, 1), AppVersion.parse("v5.5.1"))
        assertEquals(AppVersion(10, 0, 0), AppVersion.parse("V10.0.0"))
        assertEquals(AppVersion(5, 5, 0, listOf("beta", "1")), AppVersion.parse("v5.5.0-beta.1"))
    }

    @Test
    fun `rejects malformed versions`() {
        listOf(null, "", "5", "5.4", "5.4.0.1", "abc", "5.x.0", "5.4.0-", "5.4.0-.").forEach { raw ->
            assertNull("expected null for $raw", AppVersion.parse(raw))
        }
    }

    @Test
    fun `compares numeric segments numerically`() {
        assertTrue(AppVersion.parse("5.10.0")!! > AppVersion.parse("5.9.9")!!)
        assertTrue(AppVersion.parse("5.4.1")!! > AppVersion.parse("5.4.0")!!)
        assertTrue(AppVersion.parse("6.0.0")!! > AppVersion.parse("5.99.99")!!)
        assertTrue(AppVersion.parse("5.4.0")!! < AppVersion.parse("5.5.0")!!)
    }

    @Test
    fun `a release sorts after its prereleases`() {
        assertTrue(AppVersion.parse("5.5.0")!! > AppVersion.parse("5.5.0-beta.1")!!)
        assertTrue(AppVersion.parse("5.5.0-rc.1")!! > AppVersion.parse("5.5.0-beta.9")!!)
    }

    @Test
    fun `prerelease identifiers follow semver ordering`() {
        assertTrue(AppVersion.parse("5.5.0-beta.10")!! > AppVersion.parse("5.5.0-beta.2")!!)
        assertTrue(AppVersion.parse("5.5.0-beta.2")!! > AppVersion.parse("5.5.0-beta")!!)
        assertTrue(AppVersion.parse("5.5.0-alpha.1")!! < AppVersion.parse("5.5.0-beta.1")!!)
    }

    @Test
    fun `build metadata is ignored`() {
        assertEquals(AppVersion.parse("5.5.0+abc"), AppVersion.parse("5.5.0+xyz"))
    }

    @Test
    fun `toString round trips stable and prerelease versions`() {
        assertEquals("5.5.1", AppVersion.parse("5.5.1")!!.toString())
        assertEquals("5.5.0-beta.1", AppVersion.parse("5.5.0-beta.1")!!.toString())
    }
}
