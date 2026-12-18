package com.soundpad.studio.music

import android.media.audiofx.Equalizer
import kotlin.math.abs
import kotlin.math.ln

/**
 * Integra o equalizador do app (5 bandas: 60 Hz, 230 Hz, 910 Hz, 3,6 kHz, 14 kHz) à música:
 * usa o android.media.audiofx.Equalizer ligado à sessão de áudio do player e mapeia cada banda do aparelho
 * para a banda mais próxima do EQ do app.
 */
object MusicFx {
    private val appBands = doubleArrayOf(60.0, 230.0, 910.0, 3600.0, 14000.0)
    private var eq: Equalizer? = null
    @Volatile private var enabled = false
    @Volatile private var gains: List<Float> = List(5) { 0f }

    @Synchronized
    fun attach(sessionId: Int) {
        releaseLocked()
        if (sessionId == 0) return
        eq = runCatching { Equalizer(0, sessionId) }.getOrNull()
        applyLocked()
    }

    @Synchronized
    fun update(enabled: Boolean, gains: List<Float>) {
        this.enabled = enabled
        this.gains = gains
        applyLocked()
    }

    private fun applyLocked() {
        val e = eq ?: return
        runCatching {
            e.setEnabled(enabled)
            if (!enabled) return
            val range = e.bandLevelRange                 // [mínimo, máximo] em milibels
            val min = range[0].toInt(); val max = range[1].toInt()
            for (b in 0 until e.numberOfBands.toInt()) {
                val hz = e.getCenterFreq(b.toShort()) / 1000.0   // milihertz -> Hz
                var best = 0
                for (i in appBands.indices) if (abs(ln(hz / appBands[i])) < abs(ln(hz / appBands[best]))) best = i
                val level = (gains.getOrElse(best) { 0f } * 100f).toInt().coerceIn(min, max)
                e.setBandLevel(b.toShort(), level.toShort())
            }
        }
    }

    @Synchronized
    fun release() = releaseLocked()

    private fun releaseLocked() {
        runCatching { eq?.release() }
        eq = null
    }
}
