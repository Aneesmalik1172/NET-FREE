package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class NetFastExtendedColors(
    val isDark: Boolean,
    val cardBackground: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val accentCyan: Color,
    val accentBlue: Color,
    val accentIndigo: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val whatsappText: Color,
    val gmailText: Color,
)

private val LightExtendedColors = NetFastExtendedColors(
    isDark = false,
    cardBackground = LightSurface,
    cardElevated = LightSurfaceElevated,
    cardBorder = LightBorder,
    accentCyan = CyanAccentLight,
    accentBlue = ElectricBlue,
    accentIndigo = IndigoAccent,
    success = EmeraldConnected,
    warning = AmberWarning,
    danger = CrimsonAlert,
    whatsappText = Color(0xFF065F46),
    gmailText = Color(0xFFB91C1C),
)

private val DarkExtendedColors = NetFastExtendedColors(
    isDark = true,
    cardBackground = NavySurface,
    cardElevated = NavySurfaceElevated,
    cardBorder = NavyBorder,
    accentCyan = CyanPulse,
    accentBlue = ElectricBlueBright,
    accentIndigo = IndigoAccent,
    success = EmeraldBright,
    warning = AmberBright,
    danger = CrimsonBright,
    whatsappText = Color(0xFF4ADE80),
    gmailText = Color(0xFFFCA5A5),
)

val LocalNetFastColors = staticCompositionLocalOf { LightExtendedColors }

private val NetFastDarkColorScheme = darkColorScheme(
    primary = ElectricBlueBright,
    onPrimary = Color.White,
    primaryContainer = ElectricBlueDim,
    onPrimaryContainer = CyanSoft,
    secondary = CyanPulse,
    onSecondary = NavyAbyss,
    secondaryContainer = CyanDim,
    onSecondaryContainer = CyanSoft,
    tertiary = EmeraldBright,
    onTertiary = NavyAbyss,
    background = NavyAbyss,
    onBackground = TextPrimaryDark,
    surface = NavyDeep,
    onSurface = TextPrimaryDark,
    surfaceVariant = NavySurface,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = NavyAbyss,
    surfaceContainerLow = NavyDeep,
    surfaceContainer = NavySurface,
    surfaceContainerHigh = NavySurfaceElevated,
    outline = NavyBorder,
    outlineVariant = NavyBorder,
    error = CrimsonBright,
    onError = Color.White,
)

private val NetFastLightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = CyanAccentLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF164E63),
    tertiary = EmeraldConnected,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightBackground,
    surfaceContainer = LightSurface,
    surfaceContainerHigh = LightSurfaceElevated,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = CrimsonAlert,
    onError = Color.White,
)

val NetFastShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun NetFastTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) NetFastDarkColorScheme else NetFastLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            val controller = androidx.core.view.WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    CompositionLocalProvider(LocalNetFastColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NetFastTypography,
            shapes = NetFastShapes,
            content = content,
        )
    }
}
