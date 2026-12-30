package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AtlasDarkColorScheme = darkColorScheme(
    primary = BurnishedGold,
    onPrimary = VoidBlack,
    primaryContainer = CardEspresso,
    onPrimaryContainer = IvoryPrimary,
    secondary = TealGhost,
    onSecondary = VoidBlack,
    tertiary = StateActive,
    background = VoidBlack,
    onBackground = IvoryPrimary,
    surface = SheetObsidian,
    onSurface = IvoryPrimary,
    surfaceVariant = CardEspresso,
    onSurfaceVariant = IvoryMuted,
    outline = CardBorderGold,
    outlineVariant = PillBorderCoral,
    error = StateCompression,
    onError = IvoryPrimary
)

private val AtlasShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun BiomechanicsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AtlasDarkColorScheme,
        typography = BiomechanicsTypography,
        shapes = AtlasShapes,
        content = content
    )
}
