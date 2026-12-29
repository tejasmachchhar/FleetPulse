package com.fleetpulse.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// FleetPulse identity colours (tailwind blue-600 / violet-600 etc.)
val FleetBlue = Color(0xFF2563EB)
val FleetBlueLight = Color(0xFF60A5FA)
val FleetGreen = Color(0xFF16A34A)
val FleetOrange = Color(0xFFEA580C)
val FleetViolet = Color(0xFF7C3AED)
val FleetAmber = Color(0xFFF59E0B)
val FleetRed = Color(0xFFDC2626)

val ElectricColor = Color(0xFF0EA5E9)
val PetrolColor = Color(0xFFF97316)

/**
 * Theme-aware status palette used for badges, pills and attention rows.
 * Foreground colours are tuned for the app surface; container/on-container
 * pairs keep tonal capsules readable in both light and dark themes.
 */
@Immutable
data class FleetStatusColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val accent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val orange: Color,
    val orangeContainer: Color,
    val onOrangeContainer: Color,
)

internal val LightStatusColors = FleetStatusColors(
    success = Color(0xFF047857),
    successContainer = Color(0xFFD1FAE5),
    onSuccessContainer = Color(0xFF064E3B),
    warning = Color(0xFF92400E),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF78350F),
    danger = Color(0xFFB91C1C),
    dangerContainer = Color(0xFFFEE2E2),
    onDangerContainer = Color(0xFF7F1D1D),
    info = FleetBlue,
    infoContainer = Color(0xFFDBEAFE),
    onInfoContainer = Color(0xFF1E3A8A),
    accent = Color(0xFF6D28D9),
    accentContainer = Color(0xFFEDE9FE),
    onAccentContainer = Color(0xFF4C1D95),
    orange = Color(0xFFC2410C),
    orangeContainer = Color(0xFFFFEDD5),
    onOrangeContainer = Color(0xFF7C2D12),
)

internal val DarkStatusColors = FleetStatusColors(
    success = Color(0xFF34D399),
    successContainer = Color(0xFF0B3B2E),
    onSuccessContainer = Color(0xFFA7F3D0),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF422B07),
    onWarningContainer = Color(0xFFFDE68A),
    danger = Color(0xFFF87171),
    dangerContainer = Color(0xFF451A1A),
    onDangerContainer = Color(0xFFFECACA),
    info = Color(0xFF60A5FA),
    infoContainer = Color(0xFF1E3A8A),
    onInfoContainer = Color(0xFFDBEAFE),
    accent = Color(0xFFA78BFA),
    accentContainer = Color(0xFF3B1D7A),
    onAccentContainer = Color(0xFFEDE9FE),
    orange = Color(0xFFFB923C),
    orangeContainer = Color(0xFF431F0B),
    onOrangeContainer = Color(0xFFFED7AA),
)

private val LocalFleetStatusColors = staticCompositionLocalOf { LightStatusColors }

object FleetTheme {
    val statusColors: FleetStatusColors
        @Composable
        @ReadOnlyComposable
        get() = LocalFleetStatusColors.current
}

private val LightColors = lightColorScheme(
    primary = FleetBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = FleetViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = Color(0xFF0D9488),
    onTertiary = Color.White,
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2F7),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = FleetRed,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColors = darkColorScheme(
    primary = FleetBlueLight,
    onPrimary = Color(0xFF0B1220),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFA78BFA),
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = Color(0xFF4C1D95),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = Color(0xFF2DD4BF),
    onTertiary = Color(0xFF042F2E),
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF111827),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E293B),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
)

private val FleetTypography = Typography().run {
    copy(
        titleLarge = titleLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.Bold),
        titleSmall = titleSmall.copy(fontWeight = FontWeight.SemiBold),
        bodySmall = bodySmall.copy(fontSize = 12.sp),
        labelSmall = labelSmall.copy(letterSpacing = 0.4.sp, fontWeight = FontWeight.SemiBold),
    )
}

val MonoNumbers = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)

/**
 * One spacing scale for the whole UI: 4 / 8 / 12 / 16 / 24 / 32.
 * Prefer these over ad-hoc dp values when laying out screens.
 */
object FleetSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/**
 * One radius per element class.
 * Cards are 16dp, text inputs 14dp, the quick-entry action 16dp.
 */
object FleetRadius {
    val card = 16.dp
    val input = 14.dp
    val action = 16.dp
    val sheet = 24.dp
}


@Composable
fun FleetPulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    CompositionLocalProvider(
        LocalFleetStatusColors provides if (darkTheme) DarkStatusColors else LightStatusColors,
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = FleetTypography,
            content = content,
        )
    }
}
