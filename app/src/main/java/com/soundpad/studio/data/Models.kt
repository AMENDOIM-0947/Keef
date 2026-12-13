package com.soundpad.studio.data

import kotlinx.serialization.Serializable

enum class AppTheme { STUDIO, HALLOWEEN, CHRISTMAS, NEWYEAR }
enum class AppFont(val label: String) {
    TECH("Futurista/Tech"), MODERN("Moderna"), CLASSIC("Clássica Bold"), MONO("Monospace")
}
enum class DistortionMode { OVERDRIVE, BITCRUSH }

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

@Serializable
data class AppSettings(
    val gridSize: Int = 12,
    val theme: AppTheme = AppTheme.STUDIO,
    val font: AppFont = AppFont.TECH,
    val overlap: Boolean = true,          // true = Sobreposição, false = Corte
    val stage: Boolean = false,           // Modo Palco (trava edição)
    val masterVolume: Float = 1f,
    val musicVolume: Float = 0.6f,
    val musicMuted: Boolean = false,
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
    val gateDb: Float = -50f
)
