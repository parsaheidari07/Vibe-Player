package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VibeAmoledColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    primaryContainer = ElevatedBlack,
    onPrimaryContainer = PureWhite,
    secondary = SoftWhite,
    onSecondary = PureBlack,
    secondaryContainer = SheetBlack,
    onSecondaryContainer = PureWhite,
    tertiary = MutedSilver,
    onTertiary = PureBlack,
    background = PureBlack,
    onBackground = PureWhite,
    surface = PureBlack,
    onSurface = PureWhite,
    surfaceVariant = SurfaceBlack,
    onSurfaceVariant = MutedSilver,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = SurfaceBlack,
    surfaceContainer = SheetBlack,
    surfaceContainerHigh = ElevatedBlack,
    surfaceContainerHighest = HairlineBorder,
    outline = SubtleBorder,
    outlineVariant = HairlineBorder,
    error = PureWhite,
    onError = PureBlack,
    scrim = ScrimBlack
)

private val VibeShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun VibePlayerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VibeAmoledColorScheme,
        typography = VibeTypography,
        shapes = VibeShapes,
        content = content
    )
}
