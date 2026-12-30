package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SpireDarkColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = SpireVoid,
    primaryContainer = CyberCyanDim,
    onPrimaryContainer = TextPrimary,
    secondary = CrimsonMoon,
    onSecondary = TextPrimary,
    secondaryContainer = CrimsonDark,
    onSecondaryContainer = TextPrimary,
    tertiary = ArcaneViolet,
    onTertiary = SpireVoid,
    background = SpireVoid,
    onBackground = TextPrimary,
    surface = SpireSurface,
    onSurface = TextPrimary,
    surfaceVariant = SpireSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SpireBorder,
    error = CrimsonMoon,
    onError = TextPrimary
)

@Composable
fun SpireBladeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SpireDarkColorScheme,
        typography = AppTypography,
        content = content
    )
}
