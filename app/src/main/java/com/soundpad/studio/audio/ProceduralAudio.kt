package com.soundpad.studio.audio

import kotlin.math.*
import kotlin.random.Random

/**
 * Sintetizador offline: gera o jingle de abertura e a música de fundo inteiramente em código,
 * sem nenhum arquivo em res/raw. Saída: PCM 16-bit estéreo intercalado em 44.1 kHz.
 */
object ProceduralAudio {
    private const val SR = 44100
    private const val TWO_PI = 2.0 * PI

    /** Buffer estéreo; no modo [wrap] notas que passam do fim voltam ao início (loop sem emenda). */
    private class Mix(val frames: Int, val wrap: Boolean) {
        val l = FloatArray(frames)
        val r = FloatArray(frames)
        fun add(i: Int, v: Float, pan: Float) {
            val k = if (wrap) ((i % frames) + frames) % frames else i
            if (k < 0 || k >= frames) return
            l[k] += v * (if (pan > 0f) 1f - pan else 1f)
            r[k] += v * (if (pan < 0f) 1f + pan else 1f)
        }
    }

    private fun pluck(m: Mix, start: Double, freq: Double, dur: Double, amp: Float, pan: Float = 0f,
                      harmonics: Int = 6, decay: Double = 6.0) {
        val s0 = (start * SR).toInt(); val n = (dur * SR).toInt()
        for (i in 0 until n) {
            val t = i / SR.toDouble()
            val env = min(1.0, t / 0.004) * exp(-decay * t)
            var v = 0.0
            for (k in 1..harmonics) {
                val a = 1.0 / k * exp(-(k - 1) * 1.2 * t)
                v += (sin(TWO_PI * freq * k * t) + sin(TWO_PI * freq * 1.004 * k * t)) * a
            }
            m.add(s0 + i, (v * 0.5 * env * amp).toFloat(), pan)
        }
    }

    private fun pad(m: Mix, start: Double, freq: Double, dur: Double, amp: Float, attack: Double, release: Double) {
        val s0 = (start * SR).toInt(); val n = (dur * SR).toInt()
        for (i in 0 until n) {
            val t = i / SR.toDouble()
            val env = min(1.0, t / attack) * min(1.0, (dur - t) / release).coerceAtLeast(0.0)
            val v = sin(TWO_PI * freq * t) + 0.5 * sin(TWO_PI * freq * 1.003 * t + 0.7) +
                0.25 * sin(TWO_PI * freq * 2 * t)
            m.add(s0 + i, (v * env * amp).toFloat(), 0f)
        }
    }

    private fun bass(m: Mix, start: Double, freq: Double, dur: Double, amp: Float) {
        val s0 = (start * SR).toInt(); val n = (dur * SR).toInt()
        for (i in 0 until n) {
            val t = i / SR.toDouble()
            val env = min(1.0, t / 0.01) * exp(-3.2 * t)
            val v = sin(TWO_PI * freq * t) + 0.3 * sin(TWO_PI * freq * 2 * t)
            m.add(s0 + i, (v * env * amp).toFloat(), 0f)
        }
    }

    private fun kick(m: Mix, start: Double, amp: Float, len: Double = 0.38) {
        val s0 = (start * SR).toInt(); val n = (len * SR).toInt()
        var phase = 0.0
        for (i in 0 until n) {
            val t = i / SR.toDouble()
            phase += TWO_PI * (42.0 + 120.0 * exp(-t * 30.0)) / SR
            m.add(s0 + i, (sin(phase) * exp(-t * 7.5) * amp).toFloat(), 0f)
        }
    }

    private fun hat(m: Mix, start: Double, amp: Float, pan: Float, rnd: Random) {
        val s0 = (start * SR).toInt(); val n = (0.045 * SR).toInt()
        var prev = 0f
        for (i in 0 until n) {
            val x = rnd.nextFloat() * 2f - 1f
            val hp = x - prev; prev = x
            m.add(s0 + i, hp * exp(-i / (0.009 * SR)).toFloat() * amp, pan)
        }
    }

    private fun riser(m: Mix, start: Double, dur: Double, amp: Float, rnd: Random) {
        val s0 = (start * SR).toInt(); val n = (dur * SR).toInt()
        var prev = 0f
        for (i in 0 until n) {
            val p = i / n.toFloat()
            val x = rnd.nextFloat() * 2f - 1f
            val hp = x - prev * (0.95f - 0.5f * p); prev = x
            m.add(s0 + i, hp * p * p * amp, if (i % 2 == 0) -0.4f else 0.4f)
        }
    }

    /** Eco ping-pong simples (efeito de espaço/largura). */
    private fun echo(m: Mix, delaySec: Double, fb: Float) {
        val d = (delaySec * SR).toInt()
        val l0 = m.l.copyOf(); val r0 = m.r.copyOf()
        for (i in 0 until m.frames) {
            val j = if (m.wrap) ((i - d) % m.frames + m.frames) % m.frames else i - d
            if (j < 0) continue
            m.l[i] += r0[j] * fb
            m.r[i] += l0[j] * fb
        }
    }

    private fun toPcm(m: Mix, peak: Float): ShortArray {
        var mx = 1e-6f
        for (i in 0 until m.frames) mx = max(mx, max(abs(m.l[i]), abs(m.r[i])))
        val g = peak / mx
        val out = ShortArray(m.frames * 2)
        for (i in 0 until m.frames) {
            out[2 * i] = (m.l[i] * g * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            out[2 * i + 1] = (m.r[i] * g * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }

    private fun note(semisFromA4: Int) = 440.0 * 2.0.pow(semisFromA4 / 12.0)

    /** Assinatura "tu-du-du-dúúm": kick + arpejo ascendente em Lá + acorde final brilhante (~2,6 s). */
    fun introJingle(): ShortArray {
        val m = Mix(SR * 3, wrap = false)
        val rnd = Random(7)
        riser(m, 0.0, 0.50, 0.10f, rnd)
        kick(m, 0.00, 0.55f)                                   // "tu"
        bass(m, 0.00, 55.0, 0.9, 0.45f)
        pluck(m, 0.20, note(0), 0.55, 0.30f, -0.3f)            // "du"  A4
        pluck(m, 0.38, note(7), 0.55, 0.30f, 0.3f)             // "du"  E5
        pluck(m, 0.56, note(12), 0.70, 0.34f, 0f)              // "dú"  A5
        kick(m, 0.56, 0.60f)
        // acorde final A maior com abertura (A3 · E4 · A4 · C#5)
        for ((i, s) in listOf(-12, -5, 0, 4).withIndex()) pad(m, 0.56, note(s), 1.7, 0.16f, 0.02, 1.2)
        pluck(m, 0.56, note(16), 1.1, 0.12f, 0.4f, decay = 3.0)
        pluck(m, 0.56, note(19), 1.1, 0.10f, -0.4f, decay = 3.0)
        echo(m, 0.18, 0.35f); echo(m, 0.36, 0.20f)
        return toPcm(m, 0.9f)
    }

    /** Loop de ~10,7 s (4 compassos a 90 BPM), progressão Am–F–C–G, lo-fi/synthwave suave. */
    fun backgroundLoop(): ShortArray {
        val beat = 60.0 / 90.0
        val bar = beat * 4
        val frames = (bar * 4 * SR).toInt()
        val m = Mix(frames, wrap = true)
        val rnd = Random(11)
        // (raiz do baixo, notas do acorde) em semitons a partir de A4
        val prog = listOf(
            -24 to listOf(-12, -9, -5),     // Am : A  C  E
            -28 to listOf(-16, -12, -9),    // F  : F  A  C
            -21 to listOf(-9, -5, -2),      // C  : C  E  G
            -26 to listOf(-14, -10, -7)     // G  : G  B  D
        )
        for (b in 0 until 4) {
            val t0 = b * bar
            val (root, chord) = prog[b]
            for (c in chord) pad(m, t0, note(c), bar + 0.25, 0.075f, 0.7, 0.9)
            kick(m, t0, 0.32f); kick(m, t0 + 2 * beat, 0.26f)
            bass(m, t0, note(root), beat * 1.8, 0.26f)
            bass(m, t0 + 2.5 * beat, note(root), beat * 1.2, 0.20f)
            val pat = intArrayOf(0, 1, 2, 1, 0, 1, 2, 1)
            for (e in 0 until 8) {
                val ts = t0 + e * beat / 2
                pluck(m, ts, note(chord[pat[e]] + 12), 0.5, 0.05f, if (e % 2 == 0) -0.35f else 0.35f, 5, 7.0)
                if (e % 2 == 1) hat(m, ts, 0.035f, 0.2f, rnd)
            }
        }
        echo(m, beat * 0.75, 0.28f)
        return toPcm(m, 0.65f)
    }
}
