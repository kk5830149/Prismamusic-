package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class LiquidGlassPalette(
    val isDark: Boolean,
    val canvasBase: Color,
    val canvasWarmTint: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassPillTrack: Color,
    val glassBorderHighlight: Color,
    val glassBorderSubtle: Color,
    val glassRefractiveEdge: Color,
    val activeGlassBorder: Color,
    val activeGlassFillTop: Color,
    val activeGlassFillBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val tileNeutral: Color,
    val accent: Color,
    val accentBright: Color,
    val ambientGlow: Color
)

val LightLiquidPalette = LiquidGlassPalette(
    isDark = false,
    canvasBase = LightCanvasBase,
    canvasWarmTint = LightCanvasWarm,
    glassFillTop = LightGlassFillTop,
    glassFillBottom = LightGlassFillBottom,
    glassPillTrack = LightGlassPillTrack,
    glassBorderHighlight = Color(0xFAFFFFFF),
    glassBorderSubtle = Color(0x42D0D5E0),
    glassRefractiveEdge = Color(0x1E182030),
    activeGlassBorder = Color(0x99D61F2C),
    activeGlassFillTop = Color(0x7AFFFFFF),
    activeGlassFillBottom = Color(0x48FFF2F3),
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textMuted = LightTextMuted,
    tileNeutral = LightTileNeutral,
    accent = AppleCrimson,
    accentBright = AppleCrimsonBright,
    ambientGlow = Color(0x42FF3B30)
)

val DarkLiquidPalette = LiquidGlassPalette(
    isDark = true,
    canvasBase = DarkCanvasBase,
    canvasWarmTint = DarkCanvasWarm,
    glassFillTop = DarkGlassFillTop,
    glassFillBottom = DarkGlassFillBottom,
    glassPillTrack = DarkGlassPillTrack,
    glassBorderHighlight = Color(0x66FFFFFF),
    glassBorderSubtle = Color(0x22FFFFFF),
    glassRefractiveEdge = Color(0x40000000),
    activeGlassBorder = Color(0xAAFF454E),
    activeGlassFillTop = Color(0x88332026),
    activeGlassFillBottom = Color(0x551E1519),
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textMuted = DarkTextMuted,
    tileNeutral = DarkTileNeutral,
    accent = Color(0xFFFF454E),
    accentBright = Color(0xFFFF6B72),
    ambientGlow = Color(0x45FF454E)
)

val LocalLiquidPalette = staticCompositionLocalOf { LightLiquidPalette }

private val PrismaLightColorScheme = lightColorScheme(
    primary = AppleCrimson,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD9),
    onPrimaryContainer = Color(0xFF410004),
    secondary = AppleCoralSoft,
    onSecondary = Color.White,
    background = LightCanvasBase,
    onBackground = LightTextPrimary,
    surface = Color.White,
    onSurface = LightTextPrimary,
    onSurfaceVariant = LightTextSecondary,
    outlineVariant = Color(0x26000000)
)

private val PrismaDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFF454E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF6B0B11),
    onPrimaryContainer = Color(0xFFFFDAD9),
    secondary = AppleCoralSoft,
    onSecondary = Color.Black,
    background = DarkCanvasBase,
    onBackground = DarkTextPrimary,
    surface = Color(0xFF1A1B21),
    onSurface = DarkTextPrimary,
    onSurfaceVariant = DarkTextSecondary,
    outlineVariant = Color(0x33FFFFFF)
)

@Composable
fun PrismaMusicTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PrismaDarkColorScheme else PrismaLightColorScheme
    val liquidPalette = if (darkTheme) DarkLiquidPalette else LightLiquidPalette

    CompositionLocalProvider(LocalLiquidPalette provides liquidPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PrismaTypography,
            content = content
        )
    }
}
