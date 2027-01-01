package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AetherDarkColorScheme = darkColorScheme(
    primary = ReticleCyan,
    onPrimary = OnCyanDark,
    primaryContainer = ReticleCyanDim,
    onPrimaryContainer = ReticleCyan,
    secondary = SolarAmber,
    onSecondary = OnAmberDark,
    secondaryContainer = SolarAmberDim,
    onSecondaryContainer = SolarAmber,
    tertiary = IrisViolet,
    onTertiary = VoidBlack,
    tertiaryContainer = IrisVioletDim,
    onTertiaryContainer = IrisViolet,
    background = VoidBlack,
    onBackground = StarlightWhite,
    surface = DeepSpace,
    onSurface = StarlightWhite,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = StarlightMuted,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = DeepSpace,
    surfaceContainer = ObservatorySlate,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = SurfaceHigh,
    outline = SurfaceBorder,
    outlineVariant = SurfaceBorder.copy(alpha = 0.5f),
    error = ErrorCoral,
    onError = VoidBlack,
    errorContainer = ErrorCoralDim,
    onErrorContainer = ErrorCoral
)

val AetherShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AetherStackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AetherDarkColorScheme,
        typography = AetherTypography,
        shapes = AetherShapes,
        content = content
    )
}
