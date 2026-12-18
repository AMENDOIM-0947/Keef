package com.soundpad.studio.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

enum class IntroStyle(val label: String, val desc: String) {
    PULSE("Intro 1: Pulse / Impacto", "Logo explode na tela com ondas de choque e raios."),
    WAVE("Intro 2: Wave / Neon", "Ondas sonoras neon pulsando e equalizador animado."),
    MINIMAL("Intro 3: Minimal / Clean", "Fade elegante, linha fina e tipografia limpa.")
}
enum class AppFont(val label: String) {
    TECH("Futurista"), MODERN("Moderna"), CLASSIC("Clássica"), MONO("Monospace"),
    SOFT("Suave"), IMPACT("Impacto"), CASUAL("Casual"), CURSIVE("Cursiva"),
    CUSTOM("Minha fonte")   // arquivo .ttf/.otf importado pelo usuário
}
enum class DistortionMode { OVERDRIVE, BITCRUSH }

@Immutable
@Serializable
data class PadConfig(
    val id: Int,
    val name: String = "",
    val color: Long = 0L,              // ARGB; 0 = cor automática do tema
    val audioPath: String? = null,     // sempre na pasta privada do app
    val volume: Float = 1f,            // 0..2 (boost até 200%)
    val trimStartMs: Long = 0,
    val trimEndMs: Long = 0,           // 0 = até o fim
    val fadeInMs: Long = 0,
    val fadeOutMs: Long = 0,
    val durationMs: Long = 0
) {
    val isEmpty: Boolean get() = audioPath == null
}

@Immutable
@Serializable
data class EqProfile(
    val id: String,
    val name: String,
    val gains: List<Float>,
    val builtIn: Boolean = false
)

object EqPresets {
    val bandsHz = listOf(60, 230, 910, 3600, 14000)
    val builtIn = listOf(
        EqProfile("flat", "Studio Flat", listOf(0f, 0f, 0f, 0f, 0f), true),
        EqProfile("bass", "Bass Boost", listOf(8f, 5f, 1f, 0f, 0f), true),
        EqProfile("vocal", "Vocal Clarity", listOf(-4f, -2f, 2f, 5f, 3f), true),
        EqProfile("mega", "Megafone", listOf(-12f, -7f, 6f, 7f, -9f), true),
        EqProfile("sub", "Sub Grave", listOf(11f, 4f, -3f, -5f, -8f), true)
    )
}

@Immutable
@Serializable
data class AppSettings(
    val gridSize: Int = 12,
    val font: AppFont = AppFont.TECH,
    val overlap: Boolean = true,          // true = Sobreposição, false = Corte
    val stage: Boolean = false,           // Modo Palco (trava edição)
    val masterVolume: Float = 1f,
    val musicVolume: Float = 0.6f,
    val musicMuted: Boolean = false,
    val musicEnabled: Boolean = true,
    val introStyle: IntroStyle = IntroStyle.WAVE,
    val introSound: Boolean = true,
    // EQ
    val eqEnabled: Boolean = true,
    val activeEq: String = "flat",
    val eqGains: List<Float> = List(5) { 0f },
    // Modulador
    val pitchSemi: Float = 0f,
    val speed: Float = 1f,
    // Distorção
    val distEnabled: Boolean = false,
    val distMode: DistortionMode = DistortionMode.OVERDRIVE,
    val driveDb: Float = 12f,
    val bits: Int = 8,
    val downsample: Int = 1,
    val distMix: Float = 1f,
    // Noise gate
    val gateEnabled: Boolean = false,
    val gateDb: Float = -50f,
    // Voz ao vivo
    val live: LiveSettings = LiveSettings(),
    // Aparência: preset, cores, wallpaper, partículas, fonte importada
    val look: LookSettings = LookSettings()
)

/** Os 4 presets prontos da voz ao vivo (EQ + pitch + robô + compressor). */
data class VoicePreset(
    val id: String, val name: String, val short: String, val desc: String,
    val pitch: Float, val robotMix: Float, val robotHz: Float, val eq: List<Float>,
    val comp: Boolean, val compDb: Float = -24f, val compRatio: Float = 3f
)

object VoicePresets {
    /** Bandas do EQ de voz: 120 Hz, 400 Hz, 1.2 kHz, 3.5 kHz, 9 kHz. */
    val bandNames = listOf("Graves · 120 Hz", "Corpo · 400 Hz", "Médios · 1,2 kHz", "Presença · 3,5 kHz", "Brilho · 9 kHz")
    val all = listOf(
        VoicePreset("natural", "Natural / Limpo", "Natural", "Sua voz, sem coloração; só corta rumble e realça um pouco a clareza.",
            0f, 0f, 90f, listOf(-2f, 0f, 0f, 1.5f, 1f), false),
        VoicePreset("grave", "Grave / Rádio", "Grave", "Voz grave de locutor, encorpada e comprimida.",
            -4f, 0f, 90f, listOf(6f, 4f, 1f, -3f, -9f), true, -26f, 4f),
        VoicePreset("agudo", "Agudo / Robô-Agudo", "Agudo", "Voz fina e brilhante com timbre robótico.",
            5f, 0.4f, 80f, listOf(-6f, -3f, 1f, 4f, 5f), false),
        VoicePreset("estudio", "Estúdio / Presença", "Estúdio", "Voz de podcast: mais presença, menos 'caixa', dinâmica controlada.",
            0f, 0f, 90f, listOf(-3f, -1f, 1.5f, 4.5f, 3.5f), true, -24f, 3f)
    )
}

@Immutable
@Serializable
data class LiveSettings(
    val preset: String = "natural",       // id de VoicePresets ou "custom"
    val inGain: Float = 1f,               // 0..3
    val outGain: Float = 1f,              // 0..2
    val pitchSemi: Float = 0f,
    val robotMix: Float = 0f,
    val robotHz: Float = 90f,
    val eqGains: List<Float> = VoicePresets.all[0].eq,
    val gateEnabled: Boolean = true,
    val gateDb: Float = -45f,
    val compEnabled: Boolean = false,
    val compDb: Float = -24f,
    val compRatio: Float = 3f,
    val guard: Boolean = true,            // proteção anti-microfonia
    val systemFx: Boolean = false         // AEC/NS do sistema (fonte VOICE_COMMUNICATION)
)

/**
 * Personalização visual. Cores com valor 0 = "usar a cor do preset"; qualquer outro valor é ARGB e sobrescreve.
 */
@Immutable
@Serializable
data class LookSettings(
    val preset: String = "neon",
    val bg: Long = 0,
    val surface: Long = 0,
    val primary: Long = 0,            // destaque / botões
    val secondary: Long = 0,
    val accent: Long = 0,
    val padColor: Long = 0,           // 0 = cores variadas do preset; senão todos os pads usam esta cor de borda
    val wallpaper: String? = null,    // JPEG já reduzido, na pasta privada do app
    val dim: Float = 0.55f,           // camada escura sobre o wallpaper (0..0.9)
    val particles: Boolean = true,
    val customFontPath: String? = null,
    val customFontName: String = ""
)
