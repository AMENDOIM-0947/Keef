package com.soundpad.studio.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.soundpad.studio.data.AppFont
import com.soundpad.studio.data.LookSettings

@Immutable
data class Palette(
    val bg: Color, val bg2: Color, val surface: Color, val card: Color,
    val primary: Color, val secondary: Color, val accent: Color,
    val onBg: Color, val muted: Color, val pads: List<Color>
)

val LocalPalette = staticCompositionLocalOf { buildPalette(LookSettings()) }

/** Família de fonte para a opção escolhida; CUSTOM usa o Typeface importado (ou cai na Futurista se não houver). */
fun fontFamilyFor(font: AppFont, custom: Typeface?): FontFamily = when (font) {
    AppFont.TECH -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))
    AppFont.MODERN -> FontFamily(Typeface.create("sans-serif-medium", Typeface.NORMAL))
    AppFont.CLASSIC -> FontFamily(Typeface.create(Typeface.SERIF, Typeface.BOLD))
    AppFont.MONO -> FontFamily.Monospace
    AppFont.SOFT -> FontFamily(Typeface.create("sans-serif-light", Typeface.NORMAL))
    AppFont.IMPACT -> FontFamily(Typeface.create("sans-serif-black", Typeface.NORMAL))
    AppFont.CASUAL -> FontFamily(Typeface.create("casual", Typeface.NORMAL))
    AppFont.CURSIVE -> FontFamily(Typeface.create("cursive", Typeface.NORMAL))
    AppFont.CUSTOM -> custom?.let { FontFamily(it) } ?: FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD))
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
fun SoundPadTheme(palette: Palette, family: FontFamily, content: @Composable () -> Unit) {
    // tudo memorizado: só é recalculado quando o preset/cores/fonte realmente mudam
    val scheme = remember(palette) {
        val isLight = palette.onBg.luminance() < 0.5f
        val base = if (isLight) lightColorScheme() else darkColorScheme()
        base.copy(
            primary = palette.primary, onPrimary = Color.Black,
            secondary = palette.secondary, tertiary = palette.accent,
            background = palette.bg, onBackground = palette.onBg,
            surface = palette.surface, onSurface = palette.onBg,
            surfaceVariant = palette.card, onSurfaceVariant = palette.muted,
            outline = palette.primary.copy(alpha = 0.5f)
        )
    }
    val typography = remember(family) { Typography().withFont(family) }
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
