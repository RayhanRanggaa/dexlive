package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DexDarkColorScheme = darkColorScheme(
    primary = DexCyan,
    onPrimary = OnDexCyan,
    primaryContainer = DexCyanContainer,
    onPrimaryContainer = DexCyan,
    secondary = DexIndigo,
    onSecondary = ObsidianCanvas,
    secondaryContainer = DexIndigoContainer,
    onSecondaryContainer = DexIndigo,
    tertiary = StatusEmerald,
    onTertiary = ObsidianCanvas,
    tertiaryContainer = StatusEmeraldContainer,
    onTertiaryContainer = StatusEmerald,
    background = ObsidianCanvas,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineBright,
    error = StatusCoral,
    onError = ObsidianCanvas,
    errorContainer = StatusCoralContainer,
    onErrorContainer = StatusCoral,
)

private val DexShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DeXVideoWallpaperTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = DexDarkColorScheme,
        typography = Typography,
        shapes = DexShapes,
        content = content,
    )
}
