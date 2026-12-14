package com.soundpad.studio.ui.theme

import android.graphics.Typeface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.soundpad.studio.data.AppFont
import com.soundpad.studio.data.AppTheme

@Immutable
data class Palette(
    val bg: Color, val bg2: Color, val surface: Color,
    val primary: Color, val secondary: Color, val accent: Color,
    val onBg: Color, val pads: List<Color>
)

fun basePalette(t: AppTheme): Palette = when (t) {
    AppTheme.STUDIO -> Palette(
        Color(0xFF07070F), Color(0xFF16102E), Color(0xFF14152A),
        Color(0xFF00E5FF), Color(0xFFB400FF), Color(0xFFFF2BD6), Color(0xFFE8F4FF),
        listOf(0xFF00E5FF, 0xFF18B7FF, 0xFF5C7CFF, 0xFF8F4DFF, 0xFFB400FF, 0xFFFF2BD6).map { Color(it) }
    )
    AppTheme.HALLOWEEN -> Palette(
        Color(0xFF0B0510), Color(0xFF2B1000), Color(0xFF1D0F18),
        Color(0xFFFF7A00), Color(0xFF8E24AA), Color(0xFF76FF03), Color(0xFFFFE9D6),
        listOf(0xFFFF7A00, 0xFFFF9E2C, 0xFF9C27B0, 0xFF76FF03, 0xFFFF5722, 0xFFB388FF).map { Color(it) }
    )
    AppTheme.CHRISTMAS -> Palette(
        Color(0xFF04120A), Color(0xFF1C0609), Color(0xFF0F1F16),
        Color(0xFFFF3B3B), Color(0xFF2ECC71), Color(0xFFFFD54F), Color(0xFFF4FFF6),
        listOf(0xFFFF3B3B, 0xFF2ECC71, 0xFFFFD54F, 0xFFE91E63, 0xFF00C853, 0xFFFFFFFF).map { Color(it) }
    )
    AppTheme.NEWYEAR -> Palette(
        Color(0xFF0A0A14), Color(0xFF1E1704), Color(0xFF16161F),
        Color(0xFFFFD700), Color(0xFFC0C8D8), Color(0xFFFF4081), Color(0xFFFFF8E1),
        listOf(0xFFFFD700, 0xFFC0C8D8, 0xFFFF4081, 0xFF40C4FF, 0xFFFFAB00, 0xFFEA80FC).map { Color(it) }
    )
}

val LocalPalette = compositionLocalOf { basePalette(AppTheme.STUDIO) }

@Composable
private fun anim(c: Color): Color =
    animateColorAsState(c, tween(800), label = "themeColor").value

/** Paleta completa com transição animada de cores ao trocar de tema. */
@Composable
fun animatedPalette(t: Palette) = Palette(
    anim(t.bg), anim(t.bg2), anim(t.surface), anim(t.primary), anim(t.secondary),
    anim(t.accent), anim(t.onBg), t.pads.map { anim(it) }
)

fun AppFont.family(): FontFamily = when (this) {
    AppFont.TECH -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))
    AppFont.MODERN -> FontFamily(Typeface.create("sans-serif-medium", Typeface.NORMAL))
    AppFont.CLASSIC -> FontFamily(Typeface.create(Typeface.SERIF, Typeface.BOLD))
    AppFont.MONO -> FontFamily.Monospace
}

private fun TextStyle.f(f: FontFamily) = copy(fontFamily = f)

fun Typography.withFont(f: FontFamily) = copy(
    displayLarge = displayLarge.f(f), displayMedium = displayMedium.f(f), displaySmall = displaySmall.f(f),
    headlineLarge = headlineLarge.f(f), headlineMedium = headlineMedium.f(f), headlineSmall = headlineSmall.f(f),
    titleLarge = titleLarge.f(f), titleMedium = titleMedium.f(f), titleSmall = titleSmall.f(f),
    bodyLarge = bodyLarge.f(f), bodyMedium = bodyMedium.f(f), bodySmall = bodySmall.f(f),
    labelLarge = labelLarge.f(f), labelMedium = labelMedium.f(f), labelSmall = labelSmall.f(f)
)

@Composable
fun SoundPadTheme(theme: AppTheme, font: AppFont, content: @Composable () -> Unit) {
    val pal = animatedPalette(basePalette(theme))
    val scheme = darkColorScheme(
        primary = pal.primary, onPrimary = Color.Black,
        secondary = pal.secondary, tertiary = pal.accent,
        background = pal.bg, onBackground = pal.onBg,
        surface = pal.surface, onSurface = pal.onBg,
        surfaceVariant = pal.surface, onSurfaceVariant = pal.onBg.copy(alpha = 0.75f),
        outline = pal.primary.copy(alpha = 0.5f)
    )
    CompositionLocalProvider(LocalPalette provides pal) {
        MaterialTheme(colorScheme = scheme, typography = Typography().withFont(font.family()), content = content)
    }
}
