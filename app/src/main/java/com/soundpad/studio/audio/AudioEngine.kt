package com.soundpad.studio.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.soundpad.studio.data.PadConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.tanh

/**
 * Mixer próprio: um único AudioTrack em modo LOW_LATENCY; todas as vozes (pads) são somadas aqui,
 * com trim, fade in/out e ganho individuais, varispeed (pitch/velocidade) e cadeia mestre
 * EQ → Distorção → Noise Gate → Limitador suave.
 */
class AudioEngine {
    companion object {
        const val SR = AudioDecoder.SR
        const val CHUNK = 256
        private const val MS_TO_FRAMES = SR / 1000f
    }

    private class Voice(
        val padId: Int, val pcm: ShortArray, val startF: Int, val endF: Int,
        val gain: Float, val fadeInF: Int, val fadeOutF: Int
    ) {
        @Volatile var pos: Double = startF.toDouble()
        @Volatile var killStep = 0f
        var killGain = 1f
        @Volatile var done = false
    }

    private val voices = CopyOnWriteArrayList<Voice>()
    @Volatile private var params = FxParams()
    @Volatile private var running = false
    private var thread: Thread? = null

    private val _active = MutableStateFlow<Set<Int>>(emptySet())
    val active: StateFlow<Set<Int>> = _active.asStateFlow()

    fun setParams(p: FxParams) { params = p }

    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "SoundPadMixer").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun release() {
        running = false
        thread?.join(500)
        voices.clear()
    }

    fun play(padId: Int, pcm: ShortArray, cfg: PadConfig, overlap: Boolean) {
        val total = pcm.size / 2
        val startF = (cfg.trimStartMs * MS_TO_FRAMES).toInt().coerceIn(0, total - 2)
        val endF = if (cfg.trimEndMs <= 0) total
        else (cfg.trimEndMs * MS_TO_FRAMES).toInt().coerceIn(startF + 2, total)
        if (!overlap) killAll(15)
        voices.add(
            Voice(
                padId, pcm, startF, endF, cfg.volume,
                (cfg.fadeInMs * MS_TO_FRAMES).toInt(), (cfg.fadeOutMs * MS_TO_FRAMES).toInt()
            )
        )
        publishActive()
    }

    fun stopAll(fadeMs: Int = 60) = killAll(fadeMs)

    private fun killAll(fadeMs: Int) {
        val step = 1f / max(1f, fadeMs * MS_TO_FRAMES)
        voices.forEach { if (it.killStep == 0f) it.killStep = step }
    }

    private fun publishActive() {
        _active.value = voices.filter { !it.done && it.killStep == 0f }.map { it.padId }.toSet()
    }

    private fun loop() {
        val minBuf = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setBufferSizeInBytes(max(minBuf, CHUNK * 4 * 3))
            .build()

        val l = FloatArray(CHUNK); val r = FloatArray(CHUNK)
        val out = ShortArray(CHUNK * 2)
        val eq = EqChain(); val dist = Distortion(); val gate = NoiseGate()
        var lastParams: FxParams? = null
        track.play()
        try {
            while (running) {
                val p = params
                if (p !== lastParams) {
                    if (lastParams == null || lastParams.eqGains != p.eqGains) eq.configure(p.eqGains)
                    lastParams = p
                }
                l.fill(0f); r.fill(0f)
                val rate = 2.0.pow(p.pitchSemi / 12.0) * p.speed
                var changed = false
                for (v in voices) {
                    renderVoice(v, l, r, rate)
                    if (v.done) { voices.remove(v); changed = true }
                }
                if (changed) publishActive()

                if (p.eqEnabled) eq.process(l, r, CHUNK)
                if (p.distEnabled) dist.process(l, r, CHUNK, p)
                if (p.gateEnabled) gate.process(l, r, CHUNK, p.gateDb)
                for (i in 0 until CHUNK) {
                    out[2 * i] = toShort(softLimit(l[i] * p.master))
                    out[2 * i + 1] = toShort(softLimit(r[i] * p.master))
                }
                track.write(out, 0, out.size)
            }
        } finally {
            runCatching { track.stop() }
            track.release()
        }
    }

    private fun renderVoice(v: Voice, l: FloatArray, r: FloatArray, rate: Double) {
        val pcm = v.pcm
        var pos = v.pos
        for (i in 0 until CHUNK) {
            if (pos >= v.endF - 1) { v.done = true; break }
            val i0 = pos.toInt()
            val fr = (pos - i0).toFloat()
            val a = i0 * 2
            val sl = pcm[a] * (1 - fr) + pcm[a + 2] * fr
            val sr = pcm[a + 1] * (1 - fr) + pcm[a + 3] * fr
            var g = v.gain
            val rel = (pos - v.startF).toFloat()
            if (v.fadeInF > 0 && rel < v.fadeInF) g *= rel / v.fadeInF
            val rem = (v.endF - pos).toFloat()
            if (v.fadeOutF > 0 && rem < v.fadeOutF) g *= rem / v.fadeOutF
            if (v.killStep > 0f) {
                v.killGain -= v.killStep
                if (v.killGain <= 0f) { v.done = true; break }
                g *= v.killGain
            }
            l[i] += sl * g / 32768f
            r[i] += sr * g / 32768f
            pos += rate
        }
        v.pos = pos
    }

    private fun softLimit(x: Float): Float {
        val a = abs(x)
        return if (a <= 0.8f) x else (if (x < 0) -1f else 1f) * (0.8f + 0.2f * tanh((a - 0.8f) / 0.2f))
    }

    private fun toShort(x: Float): Short = (x * 32767f).toInt().coerceIn(-32768, 32767).toShort()
}
