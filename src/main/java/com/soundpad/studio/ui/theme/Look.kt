package com.soundpad.studio.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.soundpad.studio.data.LookSettings

/** Visual pronto: gradiente de fundo, superfícies, cores de destaque e cores dos pads. */
class VisualPreset(
    val id: String, val name: String,
    val bg: Color, val bg2: Color, val surface: Color, val card: Color,
    val primary: Color, val secondary: Color, val accent: Color, val onBg: Color,
    val pads: List<Color>
)

private fun c(v: Long) = Color(v)
private fun cs(vararg v: Long) = v.map { Color(it) }

object VisualPresets {
    val all: List<VisualPreset> = listOf(
        VisualPreset("neon", "Neon Estúdio", c(0xFF08080F), c(0xFF1C1445), c(0xFF14152A), c(0xFF1A1B33),
            c(0xFF00E5FF), c(0xFFB400FF), c(0xFFFF2BD6), c(0xFFEAF4FF),
            cs(0xFF00E5FF, 0xFF18B7FF, 0xFF5C7CFF, 0xFF8F4DFF, 0xFFB400FF, 0xFFFF2BD6)),
        VisualPreset("blue", "Console Azul", c(0xFF050B1A), c(0xFF0B2A5B), c(0xFF0C1630), c(0xFF11224A),
            c(0xFF2F9BFF), c(0xFF6C8CFF), c(0xFF00D1FF), c(0xFFF0F6FF),
            cs(0xFF2F9BFF, 0xFF4DB2FF, 0xFF6C8CFF, 0xFF00D1FF, 0xFF3D6BFF, 0xFF8AB4FF)),
        VisualPreset("green", "Console Verde", c(0xFF0A0D0A), c(0xFF12310F), c(0xFF111611), c(0xFF182218),
            c(0xFF9BF00B), c(0xFF2DBE3A), c(0xFFD2FF4D), c(0xFFF2FFE9),
            cs(0xFF9BF00B, 0xFF2DBE3A, 0xFF6FE04A, 0xFFB8F53A, 0xFF1FA64A, 0xFFD2FF4D)),
        VisualPreset("stream", "Stream Verde", c(0xFF0B0B0B), c(0xFF1A2E20), c(0xFF161616), c(0xFF202020),
            c(0xFF1ED760), c(0xFF1DB954), c(0xFF8CFFB4), c(0xFFFFFFFF),
            cs(0xFF1ED760, 0xFF1DB954, 0xFF2EE59D, 0xFF8CFFB4, 0xFF00C46A, 0xFF5BE49B)),
        VisualPreset("sunset", "Sunset", c(0xFF0F0710), c(0xFF3B1230), c(0xFF1E1020), c(0xFF2A1630),
            c(0xFFFF7A45), c(0xFFFF3D81), c(0xFFFFC857), c(0xFFFFF1EA),
            cs(0xFFFF7A45, 0xFFFF3D81, 0xFFFFC857, 0xFFFF5E5B, 0xFFC23B8F, 0xFFFF9F68)),
        VisualPreset("aurora", "Aurora", c(0xFF04100F), c(0xFF0B3A3A), c(0xFF0B1E1E), c(0xFF123030),
            c(0xFF2EF2C0), c(0xFF38B6FF), c(0xFF9B7BFF), c(0xFFE8FFFA),
            cs(0xFF2EF2C0, 0xFF38B6FF, 0xFF9B7BFF, 0xFF5CF2A0, 0xFF00D4D4, 0xFF7BD8FF)),
        VisualPreset("rose", "Rosa Pop", c(0xFF120811), c(0xFF3B0F2E), c(0xFF1F0F1D), c(0xFF2C1529),
            c(0xFFFF5CA8), c(0xFFC04DFF), c(0xFFFFB3D9), c(0xFFFFEFF8),
            cs(0xFFFF5CA8, 0xFFC04DFF, 0xFFFF8AC3, 0xFFE040FB, 0xFFFF3D9A, 0xFFFFB3D9)),
        VisualPreset("carbon", "Carbono", c(0xFF0C0C0E), c(0xFF26262C), c(0xFF17171B), c(0xFF202026),
            c(0xFFFF4B4B), c(0xFFB0B0BC), c(0xFFFFFFFF), c(0xFFF4F4F6),
            cs(0xFFFF4B4B, 0xFFB0B0BC, 0xFFFF7A7A, 0xFF8E8E9A, 0xFFFFFFFF, 0xFFD63A3A))
    )

    fun byId(id: String): VisualPreset = all.firstOrNull { it.id == id } ?: all[0]
}

/** Preset + sobrescritas do usuário -> paleta final. Texto escuro automático em fundos claros. */
fun buildPalette(look: LookSettings): Palette {
    val p = VisualPresets.byId(look.preset)
    fun ov(v: Long, d: Color) = if (v != 0L) Color(v) else d
    val bg = ov(look.bg, p.bg)
    val primary = ov(look.primary, p.primary)
    val surface = ov(look.surface, p.surface)
    val bg2 = if (look.bg != 0L) lerp(bg, primary, 0.14f) else p.bg2
    val card = if (look.surface != 0L) lerp(surface, Color.White, 0.06f) else p.card
    val light = (bg.luminance() + surface.luminance()) / 2f > 0.45f
    val onBg = if (light) Color(0xFF12121A) else p.onBg
    val pads = if (look.padColor != 0L) List(6) { Color(look.padColor) } else p.pads
    return Palette(
        bg = bg, bg2 = bg2, surface = surface, card = card,
        primary = primary, secondary = ov(look.secondary, p.secondary), accent = ov(look.accent, p.accent),
        onBg = onBg, muted = onBg.copy(alpha = 0.62f), pads = pads
    )
}
