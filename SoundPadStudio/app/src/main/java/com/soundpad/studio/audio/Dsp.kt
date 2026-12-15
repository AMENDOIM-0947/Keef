package com.soundpad.studio.audio

import com.soundpad.studio.data.DistortionMode
import kotlin.math.*

data class FxParams(
    val master: Float = 1f,
    val pitchSemi: Float = 0f,
    val speed: Float = 1f,
    val eqEnabled: Boolean = true,
    val eqGains: List<Float> = List(5) { 0f },
    val distEnabled: Boolean = false,
    val mode: DistortionMode = DistortionMode.OVERDRIVE,
    val driveDb: Float = 12f,
    val bits: Int = 8,
    val downsample: Int = 1,
    val mix: Float = 1f,
    val gateEnabled: Boolean = false,
    val gateDb: Float = -50f
)

/** Biquad RBJ (forma transposta II). */
class Biquad {
    private var b0 = 1f; private var b1 = 0f; private var b2 = 0f
    private var a1 = 0f; private var a2 = 0f
    private var z1 = 0f; private var z2 = 0f

    fun process(x: Float): Float {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    /** type: 0 = low shelf, 1 = peaking, 2 = high shelf, 3 = high-pass */
    fun configure(type: Int, fs: Double, f0: Double, gainDb: Double, q: Double = 1.0) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2 * PI * f0 / fs
        val cs = cos(w0); val sn = sin(w0)
        val nb0: Double; val nb1: Double; val nb2: Double; val na0: Double; val na1: Double; val na2: Double
        when (type) {
            1 -> {
                val al = sn / (2 * q)
                nb0 = 1 + al * a; nb1 = -2 * cs; nb2 = 1 - al * a
                na0 = 1 + al / a; na1 = -2 * cs; na2 = 1 - al / a
            }
            0 -> {
                val al = sn / 2 * sqrt(2.0); val t = 2 * sqrt(a) * al
                nb0 = a * ((a + 1) - (a - 1) * cs + t)
                nb1 = 2 * a * ((a - 1) - (a + 1) * cs)
                nb2 = a * ((a + 1) - (a - 1) * cs - t)
                na0 = (a + 1) + (a - 1) * cs + t
                na1 = -2 * ((a - 1) + (a + 1) * cs)
                na2 = (a + 1) + (a - 1) * cs - t
            }
            3 -> { // high-pass
                val al = sn / (2 * q)
                nb0 = (1 + cs) / 2; nb1 = -(1 + cs); nb2 = (1 + cs) / 2
                na0 = 1 + al; na1 = -2 * cs; na2 = 1 - al
            }
            else -> {
                val al = sn / 2 * sqrt(2.0); val t = 2 * sqrt(a) * al
                nb0 = a * ((a + 1) + (a - 1) * cs + t)
                nb1 = -2 * a * ((a - 1) + (a + 1) * cs)
                nb2 = a * ((a + 1) + (a - 1) * cs - t)
                na0 = (a + 1) - (a - 1) * cs + t
                na1 = 2 * ((a - 1) - (a + 1) * cs)
                na2 = (a + 1) - (a - 1) * cs - t
            }
        }
        b0 = (nb0 / na0).toFloat(); b1 = (nb1 / na0).toFloat(); b2 = (nb2 / na0).toFloat()
        a1 = (na1 / na0).toFloat(); a2 = (na2 / na0).toFloat()
    }
}

/** EQ de 5 bandas: 60 Hz (shelf), 230 Hz, 910 Hz, 3.6 kHz (peaking), 14 kHz (shelf). */
class EqChain(private val fs: Double = AudioDecoder.SR.toDouble()) {
    private val freqs = doubleArrayOf(60.0, 230.0, 910.0, 3600.0, 14000.0)
    private val bq = Array(2) { Array(5) { Biquad() } }
    private var bypass = true

    fun configure(gains: List<Float>) {
        bypass = gains.all { abs(it) < 0.05f }
        for (ch in 0..1) for (b in 0..4) {
            val type = when (b) { 0 -> 0; 4 -> 2; else -> 1 }
            bq[ch][b].configure(type, fs, freqs[b], gains.getOrElse(b) { 0f }.toDouble(), 1.0)
        }
    }

    fun process(l: FloatArray, r: FloatArray, n: Int) {
        if (bypass) return
        for (i in 0 until n) {
            var x = l[i]; var y = r[i]
            for (b in 0..4) { x = bq[0][b].process(x); y = bq[1][b].process(y) }
            l[i] = x; r[i] = y
        }
    }
}

/** Overdrive (tanh) ou Bitcrush (quantização + redução de taxa). */
class Distortion {
    private val hold = FloatArray(2)
    private var counter = 0

    private fun crush(x: Float, bits: Int): Float {
        val levels = (1 shl (bits.coerceIn(2, 16) - 1)).toFloat()
        return (x * levels).roundToInt() / levels
    }

    fun process(l: FloatArray, r: FloatArray, n: Int, p: FxParams) {
        val drive = 10f.pow(p.driveDb / 20f)
        val norm = max(tanh(drive), 0.001f)
        val ds = max(1, p.downsample)
        for (i in 0 until n) {
            val dl: Float; val dr: Float
            if (p.mode == DistortionMode.OVERDRIVE) {
                dl = tanh(l[i] * drive) / norm
                dr = tanh(r[i] * drive) / norm
            } else {
                if (counter == 0) {
                    hold[0] = crush((l[i] * drive).coerceIn(-1f, 1f), p.bits)
                    hold[1] = crush((r[i] * drive).coerceIn(-1f, 1f), p.bits)
                }
                counter = (counter + 1) % ds
                dl = hold[0]; dr = hold[1]
            }
            l[i] = l[i] * (1 - p.mix) + dl * p.mix
            r[i] = r[i] * (1 - p.mix) + dr * p.mix
        }
    }
}

/** Noise gate com envelope follower e ganho suavizado (ataque rápido, release lento). */
class NoiseGate {
    private var env = 0f
    private var gain = 1f

    fun process(l: FloatArray, r: FloatArray, n: Int, thresholdDb: Float) {
        val thr = 10f.pow(thresholdDb / 20f)
        for (i in 0 until n) {
            val a = max(abs(l[i]), abs(r[i]))
            env = if (a > env) a else env * 0.9995f
            val target = if (env > thr) 1f else 0f
            gain += (target - gain) * (if (target > gain) 0.05f else 0.002f)
            l[i] *= gain; r[i] *= gain
        }
    }
}
