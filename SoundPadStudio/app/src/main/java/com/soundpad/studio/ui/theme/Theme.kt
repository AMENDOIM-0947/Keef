package com.soundpad.studio.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.soundpad.studio.data.AppFont

@Immutable
data class Palette(
    val bg: Color, val bg2: Color, val surface: Color, val card: Color,
    val primary: Color, val secondary: Color, val accent: Color,
    val onBg: Color, val muted: Color, val pads: List<Color>
)

/** Identidade única do app: Estúdio (escuro com neon ciano/roxo). */
val StudioPalette = Palette(
    bg = Color(0xFF08080F), bg2 = Color(0xFF16102E), surface = Color(0xFF14152A), card = Color(0xFF1A1B33),
    primary = Color(0xFF00E5FF), secondary = Color(0xFFB400FF), accent = Color(0xFFFF2BD6),
    onBg = Color(0xFFEAF4FF), muted = Color(0xFF9AA3C0),
    pads = listOf(0xFF00E5FF, 0xFF18B7FF, 0xFF5C7CFF, 0xFF8F4DFF, 0xFFB400FF, 0xFFFF2BD6).map { Color(it) }
)

val LocalPalette = staticCompositionLocalOf { StudioPalette }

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
fun SoundPadTheme(font: AppFont, content: @Composable () -> Unit) {
    val pal = StudioPalette
    val scheme = darkColorScheme(
        primary = pal.primary, onPrimary = Color.Black,
        secondary = pal.secondary, tertiary = pal.accent,
        background = pal.bg, onBackground = pal.onBg,
        surface = pal.surface, onSurface = pal.onBg,
        surfaceVariant = pal.card, onSurfaceVariant = pal.muted,
        outline = pal.primary.copy(alpha = 0.5f)
    )
    CompositionLocalProvider(LocalPalette provides pal) {
        MaterialTheme(colorScheme = scheme, typography = Typography().withFont(font.family()), content = content)
    }
}
