package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CockpitDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = CockpitObsidian,
    primaryContainer = ElectricCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = AmberFlasher,
    onSecondary = CockpitObsidian,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberFlasherBright,
    tertiary = EmeraldEngine,
    onTertiary = CockpitObsidian,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldEngine,
    error = CrimsonLock,
    onError = IceWhite,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonLock,
    background = CockpitObsidian,
    onBackground = IceWhite,
    surface = CockpitSurface,
    onSurface = IceWhite,
    surfaceVariant = CockpitCard,
    onSurfaceVariant = SlateSilver,
    surfaceContainerHigh = CockpitCardElevated,
    outline = CockpitOutline,
    outlineVariant = CockpitOutline.copy(alpha = 0.5f)
)

private val CockpitLightColorScheme = lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = LightCard,
    primaryContainer = ElectricCyan.copy(alpha = 0.14f),
    onPrimaryContainer = CyanPrimaryLight,
    secondary = AmberFlasher,
    onSecondary = DeepNavy,
    secondaryContainer = AmberFlasher.copy(alpha = 0.18f),
    onSecondaryContainer = DeepNavy,
    tertiary = EmeraldEngine,
    onTertiary = LightCard,
    error = CrimsonLock,
    onError = LightCard,
    background = LightSurface,
    onBackground = DeepNavy,
    surface = LightCard,
    onSurface = DeepNavy,
    surfaceVariant = LightSurface,
    onSurfaceVariant = SlateMuted,
    outline = LightOutline
)

private val CockpitShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun KeylessCarTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CockpitDarkColorScheme else CockpitLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = CockpitShapes,
        content = content
    )
}
