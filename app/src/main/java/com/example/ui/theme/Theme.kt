package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ColorSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF28231E)

private val ApexColorScheme = darkColorScheme(
    primary = AmberHero,
    onPrimary = ObsidianBg,
    primaryContainer = SunsetCopper,
    onPrimaryContainer = TextPrimary,
    secondary = NitroCyan,
    onSecondary = ObsidianBg,
    tertiary = CrimsonHeat,
    onTertiary = TextPrimary,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = AsphaltSurface,
    onSurface = TextPrimary,
    surfaceVariant = ColorSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder
)

@Composable
fun ApexWantedTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ApexColorScheme,
        typography = AppTypography,
        content = content
    )
}
