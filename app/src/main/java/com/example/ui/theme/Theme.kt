package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
data class FintechSemanticColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val navyHeroStart: Color,
    val navyHeroEnd: Color,
    val cyanAccent: Color
)

private val LightFintechSemantics = FintechSemanticColors(
    success = EmeraldSuccessLight,
    onSuccess = PureWhite,
    successContainer = EmeraldContainerLight,
    warning = AmberWarningLight,
    onWarning = PureWhite,
    warningContainer = AmberContainerLight,
    danger = CrimsonErrorLight,
    dangerContainer = CrimsonContainerLight,
    navyHeroStart = NavyExecutive,
    navyHeroEnd = Color(0xFF14386B),
    cyanAccent = SkyCyanBright
)

private val DarkFintechSemantics = FintechSemanticColors(
    success = EmeraldSuccessDark,
    onSuccess = Color(0xFF042416),
    successContainer = EmeraldContainerDark,
    warning = AmberWarningDark,
    onWarning = Color(0xFF291902),
    warningContainer = AmberContainerDark,
    danger = CrimsonErrorDark,
    dangerContainer = CrimsonContainerDark,
    navyHeroStart = Color(0xFF0A1B33),
    navyHeroEnd = Color(0xFF153666),
    cyanAccent = SkyCyanBright
)

val LocalFintechColors = staticCompositionLocalOf { LightFintechSemantics }

private val DarkColorScheme = darkColorScheme(
    primary = FintechBlueDark,
    onPrimary = Color(0xFF04152B),
    primaryContainer = FintechBlueDeepContainer,
    onPrimaryContainer = FintechBlueSoft,
    secondary = Color(0xFF8BB8F8),
    onSecondary = NavyMidnight,
    secondaryContainer = NavyCardVariant,
    onSecondaryContainer = IceTextPrimary,
    tertiary = SkyCyanBright,
    onTertiary = NavyMidnight,
    background = NavyMidnight,
    onBackground = IceTextPrimary,
    surface = NavyElevated,
    onSurface = IceTextPrimary,
    surfaceVariant = NavyCardVariant,
    onSurfaceVariant = IceTextSecondary,
    outline = NavyOutlineDark,
    outlineVariant = Color(0xFF1C3252),
    error = CrimsonErrorDark,
    errorContainer = CrimsonContainerDark,
    onError = Color(0xFF3B080C),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val LightColorScheme = lightColorScheme(
    primary = FintechBlue,
    onPrimary = PureWhite,
    primaryContainer = FintechBlueSoft,
    onPrimaryContainer = NavyExecutive,
    secondary = NavyExecutive,
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFFE2ECF9),
    onSecondaryContainer = NavyExecutive,
    tertiary = SkyCyan,
    onTertiary = PureWhite,
    background = ArcticBackground,
    onBackground = NavyExecutive,
    surface = PureWhite,
    onSurface = NavyExecutive,
    surfaceVariant = IceSurfaceVariant,
    onSurfaceVariant = NavySlate,
    outline = IceOutline,
    outlineVariant = Color(0xFFE5EDF7),
    error = CrimsonErrorLight,
    errorContainer = CrimsonContainerLight,
    onError = PureWhite,
    onErrorContainer = Color(0xFF7F1D1D)
)

val KopaSwiftShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KopaSwiftTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semantics = if (darkTheme) DarkFintechSemantics else LightFintechSemantics

    CompositionLocalProvider(LocalFintechColors provides semantics) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KopaSwiftTypography,
            shapes = KopaSwiftShapes,
            content = content
        )
    }
}
