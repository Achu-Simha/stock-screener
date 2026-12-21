package com.achu.stockscreener.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.achu.stockscreener.R

val StreenerWordmark = FontFamily(Font(R.font.nanum_brush_script))

data class StreenerPalette(
    val canvas: Color,
    val card: Color,
    val navy: Color,
    val blue: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val gain: Color,
    val loss: Color,
    val riskWash: Color,
    val chipWash: Color,
    val chipIdle: Color,
    val onAccent: Color,
    val hero: Brush,
)

private val lightPalette = StreenerPalette(
    canvas = Color(0xFFF7F4FF),
    card = Color(0xFFFFFFFF),
    navy = Color(0xFF2A1458),
    blue = Color(0xFF7C3AED),
    ink = Color(0xFF1B1033),
    muted = Color(0xFF7C7394),
    line = Color(0xFFE4DCF5),
    gain = Color(0xFF6D28D9),
    loss = Color(0xFFBE185D),
    riskWash = Color(0xFFF3E8FF),
    chipWash = Color(0xFFF3E8FF),
    chipIdle = Color(0xFFF8F5FF),
    onAccent = Color(0xFFFFFFFF),
    hero = Brush.verticalGradient(listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9), Color(0xFF4C1D95))),
)

private val darkPalette = StreenerPalette(
    canvas = Color(0xFF0B0616),
    card = Color(0xFF171028),
    navy = Color(0xFFF5F3FF),
    blue = Color(0xFFA78BFA),
    ink = Color(0xFFF5F3FF),
    muted = Color(0xFFB7A8D6),
    line = Color(0xFF3A2C5C),
    gain = Color(0xFFD8B4FE),
    loss = Color(0xFFF9A8D4),
    riskWash = Color(0xFF2A1848),
    chipWash = Color(0xFF24183F),
    chipIdle = Color(0xFF140E24),
    onAccent = Color(0xFFFFFFFF),
    hero = Brush.verticalGradient(listOf(Color(0xFF7C3AED), Color(0xFF5B21B6), Color(0xFF2E1065))),
)

private val LocalStreenerPalette = staticCompositionLocalOf { lightPalette }

val Canvas: Color @Composable get() = LocalStreenerPalette.current.canvas
val CardWhite: Color @Composable get() = LocalStreenerPalette.current.card
val Navy: Color @Composable get() = LocalStreenerPalette.current.navy
val Blue: Color @Composable get() = LocalStreenerPalette.current.blue
val Ink: Color @Composable get() = LocalStreenerPalette.current.ink
val Muted: Color @Composable get() = LocalStreenerPalette.current.muted
val Line: Color @Composable get() = LocalStreenerPalette.current.line
val Gain: Color @Composable get() = LocalStreenerPalette.current.gain
val Loss: Color @Composable get() = LocalStreenerPalette.current.loss
val RiskWash: Color @Composable get() = LocalStreenerPalette.current.riskWash
val ChipWash: Color @Composable get() = LocalStreenerPalette.current.chipWash
val ChipIdle: Color @Composable get() = LocalStreenerPalette.current.chipIdle
val HeroBrush: Brush @Composable get() = LocalStreenerPalette.current.hero
val OnAccent: Color @Composable get() = LocalStreenerPalette.current.onAccent

@Composable
fun StockScreenerTheme(dark: Boolean, content: @Composable () -> Unit) {
    val palette = if (dark) darkPalette else lightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.blue,
            onPrimary = Color(0xFF04101F),
            background = palette.canvas,
            onBackground = palette.ink,
            surface = palette.card,
            onSurface = palette.ink,
            surfaceVariant = palette.chipWash,
            onSurfaceVariant = palette.muted,
            error = palette.loss,
            outline = palette.line,
        )
    } else {
        lightColorScheme(
            primary = palette.blue,
            onPrimary = palette.card,
            background = palette.canvas,
            onBackground = palette.ink,
            surface = palette.card,
            onSurface = palette.ink,
            surfaceVariant = palette.chipWash,
            onSurfaceVariant = palette.muted,
            error = palette.loss,
            outline = palette.line,
        )
    }
    CompositionLocalProvider(LocalStreenerPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
