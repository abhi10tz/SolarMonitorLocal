package com.solarmonitor.local.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = SolarGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB4F3D4),
    onPrimaryContainer = Color(0xFF00210F),
    secondary = Sage,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCE8DA),
    onSecondaryContainer = Color(0xFF0A1F15),
    tertiary = Amber,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDFA2),
    onTertiaryContainer = Color(0xFF2E1A00),
    error = Color(0xFFBA1A1A),
    background = SurfaceLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = Color(0xFFDFE4E0),
    onSurfaceVariant = Color(0xFF424940),
    outline = Color(0xFF727A74),
    outlineVariant = Color(0xFFC2C8C2),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = SurfaceCardLight,
    surfaceContainer = Color(0xFFEDF1ED),
    surfaceContainerHigh = Color(0xFFE7EBE7),
    surfaceContainerHighest = Color(0xFFE1E6E1),
)

private val DarkColors = darkColorScheme(
    primary = SolarGreenDark,
    onPrimary = Color(0xFF003823),
    primaryContainer = Color(0xFF005138),
    onPrimaryContainer = Color(0xFFB4F3D4),
    secondary = SageDark,
    onSecondary = Color(0xFF203428),
    secondaryContainer = Color(0xFF364B3F),
    onSecondaryContainer = Color(0xFFCCE8DA),
    tertiary = AmberDark,
    onTertiary = Color(0xFF4A2E00),
    tertiaryContainer = Color(0xFF693F00),
    onTertiaryContainer = Color(0xFFFFDFA2),
    error = Color(0xFFFFB4AB),
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = Color(0xFF404944),
    onSurfaceVariant = Color(0xFFC2CCC5),
    outline = Color(0xFF8D9790),
    outlineVariant = Color(0xFF454D48),
    surfaceContainerLowest = Color(0xFF0B0F0D),
    surfaceContainerLow = Color(0xFF1C2321),
    surfaceContainer = Color(0xFF222926),
    surfaceContainerHigh = Color(0xFF2C3330),
    surfaceContainerHighest = Color(0xFF373D3A),
)

@Composable
fun SolarMonitorTheme(
    darkTheme: Boolean = androidx.compose.foundation.isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}