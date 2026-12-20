package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorAlphaBorder = BorderSubtle.copy(alpha = 0.6f)

private val BdTradingDarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = OnGold,
    primaryContainer = GoldContainer,
    onPrimaryContainer = GoldLight,
    secondary = BullGreen,
    onSecondary = ObsidianBg,
    secondaryContainer = BullGreenContainer,
    onSecondaryContainer = BullGreen,
    tertiary = BearRed,
    onTertiary = TextPrimary,
    tertiaryContainer = BearRedContainer,
    onTertiaryContainer = BearRed,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SurfaceElevated,
    surfaceContainerHigh = SurfaceHighlight,
    outline = BorderSubtle,
    outlineVariant = ColorAlphaBorder,
    error = BearRed,
    onError = TextPrimary,
    errorContainer = BearRedContainer,
    onErrorContainer = BearRed
)

private val BdTradingShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BDTradingTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BdTradingDarkColorScheme,
        typography = Typography,
        shapes = BdTradingShapes,
        content = content
    )
}
