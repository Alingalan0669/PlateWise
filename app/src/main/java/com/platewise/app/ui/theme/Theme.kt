package com.platewise.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// PlateWise is a light, warm design. There is no separate dark scheme.
private val LightColors = lightColorScheme(
    primary = PlateGreen,
    onPrimary = PlateWhite,
    primaryContainer = PlateGreenTint,
    onPrimaryContainer = PlateGreenDark,
    secondary = PlateOrange,
    onSecondary = PlateWhite,
    secondaryContainer = PlateOrangeTint,
    onSecondaryContainer = PlateInk,
    tertiary = PlateOrange,
    onTertiary = PlateWhite,
    tertiaryContainer = PlateOrangeTint,
    onTertiaryContainer = PlateInk,
    background = PlateCream,
    onBackground = PlateInk,
    surface = PlateCreamSurface,
    onSurface = PlateInk,
    surfaceVariant = PlateCream,
    onSurfaceVariant = PlateInkMuted,
    outline = PlateBorder,
    outlineVariant = PlateBorder,
    error = PlateRed,
    onError = PlateWhite,
    errorContainer = PlateRedTint,
    onErrorContainer = PlateRed,
    scrim = PlateInk,
)

@Composable
fun PlateWiseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = Typography,
        shapes = AppShapes,
        content = content,
    )
}
