package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val AuraDarkColorScheme = darkColorScheme(
    primary = PlatinumWhite,
    onPrimary = ObsidianBlack,
    primaryContainer = SurfaceCardElevated,
    onPrimaryContainer = PlatinumWhite,
    secondary = SilverBirch,
    onSecondary = ObsidianBlack,
    secondaryContainer = SurfaceCard,
    onSecondaryContainer = SilverBirch,
    tertiary = CyanGlow,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = PlatinumWhite,
    surface = DeepCharcoal,
    onSurface = PlatinumWhite,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = AshGrey,
    outline = SurfaceBorder
)

@Composable
fun AuraMusicTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AuraDarkColorScheme,
        typography = Typography,
        content = content
    )
}

// Backward compatibility alias
@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    AuraMusicTheme(content = content)
}
