package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LiquidGlassDarkColors = darkColorScheme(
    primary = SwatchRosePearl,
    onPrimary = DeepPlumBlack,
    secondary = SwatchPeriwinkle,
    onSecondary = DeepPlumBlack,
    tertiary = SwatchChampagne,
    onTertiary = DeepPlumBlack,
    background = ObsidianBlack,
    onBackground = Color.White,
    surface = DeepPlumBlack,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF231D2C),
    onSurfaceVariant = Color(0xCCDAD4E0),
    outline = GlassSubtleStroke,
    error = AlertRed,
    onError = Color.White
)

private val LiquidGlassShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun LiquidGlassTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LiquidGlassDarkColors,
        typography = AppTypography,
        shapes = LiquidGlassShapes,
        content = content
    )
}
