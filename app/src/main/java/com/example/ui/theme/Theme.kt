package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val BabyAiDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = DeepCobalt,
    onPrimaryContainer = IceCyan,
    secondary = ArcReactorBlue,
    onSecondary = CrispWhiteText,
    secondaryContainer = ElevatedHudSurface,
    onSecondaryContainer = IceCyan,
    tertiary = NeonEmerald,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = CrispWhiteText,
    surface = DeepHudSurface,
    onSurface = CrispWhiteText,
    surfaceVariant = CardHudSurface,
    onSurfaceVariant = SoftSteelText,
    outline = HudBorder,
    outlineVariant = ElevatedHudSurface,
    error = AlertCrimson,
    onError = CrispWhiteText
)

val BabyAiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun BabyAiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BabyAiDarkColorScheme,
        typography = BabyAiTypography,
        shapes = BabyAiShapes,
        content = content
    )
}
