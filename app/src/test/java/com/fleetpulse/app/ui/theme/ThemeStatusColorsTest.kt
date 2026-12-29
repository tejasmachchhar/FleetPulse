package com.fleetpulse.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the light/dark status tokens against low-contrast regressions. Every
 * status foreground must remain readable on the app surfaces, and every tonal
 * capsule pair must keep its label readable against its container.
 */
class ThemeStatusColorsTest {

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        val lighter = maxOf(la, lb)
        val darker = minOf(la, lb)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun assertReadable(name: String, foreground: Color, background: Color) {
        val ratio = contrast(foreground, background)
        assertTrue(
            "$name contrast ${"%.2f".format(ratio)} is below 4.5",
            ratio >= 4.5,
        )
    }

    private fun checkPalette(
        label: String,
        palette: FleetStatusColors,
        surfaces: List<Pair<String, Color>>,
    ) {
        surfaces.forEach { (surfaceName, surface) ->
            assertReadable("$label success on $surfaceName", palette.success, surface)
            assertReadable("$label warning on $surfaceName", palette.warning, surface)
            assertReadable("$label danger on $surfaceName", palette.danger, surface)
            assertReadable("$label info on $surfaceName", palette.info, surface)
            assertReadable("$label accent on $surfaceName", palette.accent, surface)
            assertReadable("$label orange on $surfaceName", palette.orange, surface)
        }
        assertReadable("$label success capsule", palette.onSuccessContainer, palette.successContainer)
        assertReadable("$label warning capsule", palette.onWarningContainer, palette.warningContainer)
        assertReadable("$label danger capsule", palette.onDangerContainer, palette.dangerContainer)
        assertReadable("$label info capsule", palette.onInfoContainer, palette.infoContainer)
        assertReadable("$label accent capsule", palette.onAccentContainer, palette.accentContainer)
        assertReadable("$label orange capsule", palette.onOrangeContainer, palette.orangeContainer)
    }

    @Test
    fun `light status colours are readable on light surfaces`() {
        checkPalette(
            label = "light",
            palette = LightStatusColors,
            surfaces = listOf(
                "surface" to Color(0xFFFFFFFF),
                "background" to Color(0xFFF6F7FB),
                "surfaceVariant" to Color(0xFFEEF2F7),
            ),
        )
    }

    @Test
    fun `dark status colours are readable on dark surfaces`() {
        checkPalette(
            label = "dark",
            palette = DarkStatusColors,
            surfaces = listOf(
                "surface" to Color(0xFF111827),
                "background" to Color(0xFF0B1120),
                "surfaceVariant" to Color(0xFF1E293B),
            ),
        )
    }
}
