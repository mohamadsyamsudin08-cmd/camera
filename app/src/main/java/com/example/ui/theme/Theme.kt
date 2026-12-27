package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorContainerBlue = androidx.compose.ui.graphics.Color(0xFF0A2A4A)
private val ColorContainerPurple = androidx.compose.ui.graphics.Color(0xFF231347)

private val AdzkhaDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = ObsidianBg,
    primaryContainer = ColorContainerBlue,
    onPrimaryContainer = TextWhite,
    secondary = CyberPurple,
    onSecondary = TextWhite,
    secondaryContainer = ColorContainerPurple,
    onSecondaryContainer = CyberVioletLight,
    tertiary = CyanPulse,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextWhite,
    surface = DeepNavy,
    onSurface = TextWhite,
    surfaceVariant = SlateNavy,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = SlateNavy,
    surfaceContainerHigh = ElevatedNavy,
    surfaceContainerHighest = HairlineBorder,
    outline = HairlineBorder,
    outlineVariant = SlateNavy,
    error = StatusError,
    onError = TextWhite,
    errorContainer = StatusErrorBg,
    onErrorContainer = StatusError
)

val AdzkhaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AdzkhaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AdzkhaDarkColorScheme,
        typography = AdzkhaTypography,
        shapes = AdzkhaShapes,
        content = content
    )
}
