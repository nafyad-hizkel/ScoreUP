package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.AccentChoice
import com.example.data.ThemeMode

val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalHighContrast = staticCompositionLocalOf { false }

private fun buildLightColorScheme(accent: AccentChoice, highContrast: Boolean) = when (accent) {
    AccentChoice.AMBER -> AccentAmberLight to AccentAmberLightContainer
    AccentChoice.TEAL -> AccentTealLight to AccentTealLightContainer
    AccentChoice.INDIGO -> AccentIndigoLight to AccentIndigoLightContainer
}.let { (acc, accContainer) ->
    val onAcc = if (accent == AccentChoice.INDIGO) Color.White else AccentOnLightFill
    lightColorScheme(
        primary = LightPrimary,
        onPrimary = LightOnPrimary,
        primaryContainer = LightPrimaryContainer,
        onPrimaryContainer = LightOnPrimaryContainer,
        secondary = acc,
        onSecondary = onAcc,
        secondaryContainer = accContainer,
        onSecondaryContainer = AccentOnLightFill,
        tertiary = LightSuccess,
        onTertiary = Color.White,
        tertiaryContainer = LightSuccessContainer,
        onTertiaryContainer = LightOnSuccessContainer,
        background = LightBackground,
        onBackground = LightOnBackground,
        surface = LightSurface,
        onSurface = LightOnSurface,
        surfaceVariant = LightSurfaceVariant,
        onSurfaceVariant = if (highContrast) LightOnSurfaceVariantHighContrast else LightOnSurfaceVariant,
        surfaceContainerLowest = LightSurface,
        surfaceContainerLow = LightSurfaceContainerLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        outline = if (highContrast) LightOnBackground else LightOutline,
        outlineVariant = if (highContrast) Color(0xFF64748B) else LightOutlineVariant,
        error = LightError,
        onError = Color.White,
        errorContainer = LightErrorContainer,
        onErrorContainer = LightOnErrorContainer
    )
}

private fun buildDarkColorScheme(accent: AccentChoice, highContrast: Boolean) = when (accent) {
    AccentChoice.AMBER -> AccentAmberDark to AccentAmberDarkContainer
    AccentChoice.TEAL -> AccentTealDark to AccentTealDarkContainer
    AccentChoice.INDIGO -> AccentIndigoDark to AccentIndigoDarkContainer
}.let { (acc, accContainer) ->
    darkColorScheme(
        primary = DarkPrimary,
        onPrimary = DarkOnPrimary,
        primaryContainer = DarkPrimaryContainer,
        onPrimaryContainer = DarkOnPrimaryContainer,
        secondary = acc,
        onSecondary = AccentOnDarkFill,
        secondaryContainer = accContainer,
        onSecondaryContainer = DarkOnSurface,
        tertiary = DarkSuccess,
        onTertiary = DarkOnPrimary,
        tertiaryContainer = DarkSuccessContainer,
        onTertiaryContainer = DarkOnSuccessContainer,
        background = DarkBackground,
        onBackground = DarkOnBackground,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSurfaceVariant,
        onSurfaceVariant = if (highContrast) DarkOnSurfaceVariantHighContrast else DarkOnSurfaceVariant,
        surfaceContainerLowest = Color(0xFF090F1C),
        surfaceContainerLow = DarkSurfaceContainerLow,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceContainerHigh,
        outline = if (highContrast) DarkOnBackground else DarkOutline,
        outlineVariant = if (highContrast) Color(0xFF94A3B8) else DarkOutlineVariant,
        error = DarkError,
        onError = Color(0xFF450A0A),
        errorContainer = DarkErrorContainer,
        onErrorContainer = DarkOnErrorContainer
    )
}

// Consistent 16dp rounded cards across the app (8dp spacing grid)
val ScoreUpShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun ScoreUpTheme(
    themeMode: ThemeMode = ThemeMode.FOLLOW_PHONE,
    accentChoice: AccentChoice = AccentChoice.AMBER,
    textSizeScale: Float = 1.0f,
    highContrast: Boolean = false,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.FOLLOW_PHONE -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (useDark) {
        buildDarkColorScheme(accentChoice, highContrast)
    } else {
        buildLightColorScheme(accentChoice, highContrast)
    }

    val currentDensity = LocalDensity.current
    val combinedFontScale = (currentDensity.fontScale * textSizeScale).coerceIn(0.85f, 2.2f)

    CompositionLocalProvider(
        LocalDensity provides Density(density = currentDensity.density, fontScale = combinedFontScale),
        LocalReduceMotion provides reduceMotion,
        LocalHighContrast provides highContrast
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ScoreUpTypography,
            shapes = ScoreUpShapes,
            content = content
        )
    }
}
