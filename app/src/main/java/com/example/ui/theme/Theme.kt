package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CinePlusDarkScheme = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = Color.White,
    primaryContainer = CrimsonDeep,
    onPrimaryContainer = Color.White,
    secondary = CrimsonGlow,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF271316),
    onSecondaryContainer = TextPrimary,
    tertiary = GoldStar,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    error = Color(0xFFEF4444),
    onError = Color.White,
)

@Composable
fun CinePlusTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = CinePlusDarkScheme,
        typography = CinePlusTypography,
        content = content,
    )
}
