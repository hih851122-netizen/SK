package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SkAiDarkColorScheme = darkColorScheme(
    primary = NeonViolet,
    onPrimary = StarWhite,
    primaryContainer = ElectricPurple,
    onPrimaryContainer = SoftLavender,
    secondary = HoloCyan,
    onSecondary = DarkOnAccent,
    secondaryContainer = DeepTeal,
    onSecondaryContainer = StarWhite,
    tertiary = EmeraldGlow,
    onTertiary = DarkOnAccent,
    background = ObsidianBlack,
    onBackground = StarWhite,
    surface = DeepNavy,
    onSurface = StarWhite,
    surfaceVariant = MidnightNavy,
    onSurfaceVariant = CoolSilver,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = DeepNavy,
    surfaceContainer = MidnightNavy,
    surfaceContainerHigh = ElevatedNavy,
    outline = GlassBorder,
    outlineVariant = SubtleDivider,
    error = CrimsonAlert,
    onError = StarWhite
)

val SkAiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SkAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SkAiDarkColorScheme,
        typography = SkAiTypography,
        shapes = SkAiShapes,
        content = content
    )
}
