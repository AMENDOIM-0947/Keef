package com.soundpad.studio.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.*
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.NoiseSuppressor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.*

data class LiveParams(
    val inGain: Float = 1f, val outGain: Float = 1f,
    val pitchSemi: Float = 0f, val robotMix: Float = 0f, val robotHz: Float = 90f,
    val eqGains: List<Float> = List(5) { 0f },
    val gateEnabled: Boolean = true, val gateDb: Float = -45f,
    val compEnabled: Boolean = false, val compDb: Float = -24f, val compRatio: Float = 3f,
    val guard: Boolean = true, val muted: Boolean = false
)

/** Pitch shifter em tempo real (2 cabeças de leitura com janela de Hann, latência ≈ 22 ms). */
class PitchShifter(sr: Int = AudioDecoder.SR, windowMs: Float = 45f) {
    private val n = 8192
    private val mask = n - 1
    private val buf = FloatArray(n)
    private var w = 0
    private val win = (sr * windowMs / 1000f).toDouble()
    private var phase = 0.0

    fun push(x: Float) { buf[w and mask] = x; w++ }

    fun process(x: Float, ratio: Float): Float {
        push(x)
        phase += (1.0 - ratio) / win
        phase -= floor(phase)
        val p2 = (phase + 0.5) % 1.0
        return read(phase) * hann(phase) + read(p2) * hann(p2)
    }

    private fun read(ph: Double): Float {
        val pos = (w - 1) - (ph * win + 2.0)
        val i0 = floor(pos).toInt()
        val f = (pos - i0).toFloat()
        return buf[i0 and mask] * (1 - f) + buf[(i0 + 1) and mask] * f
    }

    private fun hann(ph: Double) = (0.5 - 0.5 * cos(2 * PI * ph)).toFloat()
}

/** EQ de voz de 5 bandas (mono): 120 Hz shelf, 400 Hz, 1.2 kHz, 3.5 kHz peaking, 9 kHz shelf. */
class VoiceEq(private val fs: Double = AudioDecoder.SR.toDouble()) {
    private val freqs = doubleArrayOf(120.0, 400.0, 1200.0, 3500.0, 9000.0)
    private val bq = Array(5) { Biquad() }
    private var bypass = true

    fun configure(gains: List<Float>) {
        bypass = gains.all { abs(it) < 0.05f }
        for (b in 0..4) bq[b].configure(when (b) { 0 -> 0; 4 -> 2; else -> 1 }, fs, freqs[b], gains.getOrElse(b) { 0f }.toDouble(), 0.9)
    }

    fun process(x: Float): Float {
        if (bypass) return x
        var y = x
        for (b in 0..4) y = bq[b].process(y)
        return y
    }
}

class MonoGate {
    private var env = 0f
    private var gain = 1f
    fun process(x: Float, thr: Float): Float {
        val a = abs(x)
        env = if (a > env) a else env * 0.9995f
        val target = if (env > thr) 1f else 0f
        gain += (target - gain) * (if (target > gain) 0.05f else 0.0015f)
        return x * gain
    }
}

class Compressor {
    private var env = 0f
    fun process(x: Float, thDb: Float, ratio: Float): Float {
        val a = abs(x)
        env += (a - env) * (if (a > env) 0.2f else 0.0004f)
        val db = 20f * log10(max(env, 1e-5f))
        val gr = if (db > thDb) (thDb + (db - thDb) / ratio) - db else 0f
        val makeup = -thDb * (1f - 1f / ratio) * 0.5f
        return x * 10f.pow((gr + makeup) / 20f)
    }
}

/**
 * Voz ao vivo: AudioRecord (mono, mic do aparelho/fone com fio) → HPF → gate → pitch → robô → EQ → compressor
 * → limitador → AudioTrack (USAGE_MEDIA, segue a rota ativa: Bluetooth A2DP da mesa G1, fone, etc.).
 */
class LiveVoiceEngine(private val ctx: Context) {
    companion object { const val SR = AudioDecoder.SR; const val CHUNK = 256 }

    @Volatile var params = LiveParams()
    @Volatile var onEvent: ((String) -> Unit)? = null
    @Volatile var onFatal: ((String) -> Unit)? = null
    @Volatile var inputLabel: String = ""
    @Volatile var latencyMs: Int = 0

    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()

    @Volatile private var running = false
    private var thread: Thread? = null
    private val effects = mutableListOf<AudioEffect>()

    @SuppressLint("MissingPermission")
    fun start(systemFx: Boolean): Boolean {
        if (running) return true
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return false
        val minIn = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val minOut = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        if (minIn <= 0 || minOut <= 0) return false
        val inBytes = max(minIn, CHUNK * 2 * 4)
        val outBytes = max(minOut, CHUNK * 4 * 3)

        val rec = try {
            AudioRecord.Builder()
                .setAudioSource(if (systemFx) MediaRecorder.AudioSource.VOICE_COMMUNICATION else MediaRecorder.AudioSource.MIC)
                .setAudioFormat(AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO).build())
                .setBufferSizeInBytes(inBytes).build()
        } catch (e: Exception) { return false }
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return false }

        AudioRoute.pickInput(ctx)?.let { rec.setPreferredDevice(it); inputLabel = it.productName?.toString().orEmpty() }
        if (systemFx) {
            runCatching { if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(rec.audioSessionId)?.let { it.setEnabled(true); effects += it } }
            runCatching { if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(rec.audioSessionId)?.let { it.setEnabled(true); effects += it } }
        }

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setBufferSizeInBytes(outBytes).build()
        } catch (e: Exception) { rec.release(); return false }

        latencyMs = ((inBytes / 2 + outBytes / 4) * 1000L / SR).toInt()
        running = true
        thread = Thread({ loop(rec, track) }, "LiveVoice").apply { priority = Thread.MAX_PRIORITY; start() }
        return true
    }

    fun stop() {
        running = false
        val th = thread
        if (th != null && th !== Thread.currentThread()) th.join(800)
        thread = null
    }

    private fun softLimit(x: Float): Float {
        val a = abs(x)
        return if (a <= 0.8f) x else (if (x < 0) -1f else 1f) * (0.8f + 0.2f * tanh((a - 0.8f) / 0.2f))
    }

    private fun loop(rec: AudioRecord, track: AudioTrack) {
        val inBuf = ShortArray(CHUNK)
        val out = ShortArray(CHUNK * 2)
        val hpf = Biquad().apply { configure(3, SR.toDouble(), 90.0, 0.0, 0.707) }
        val pitch = PitchShifter(); val eq = VoiceEq(); val gate = MonoGate(); val comp = Compressor()
        var last: LiveParams? = null
        var robotPhase = 0.0
        var steady = 0; var prevRms = 0f
        var duck = 1f; var duckTarget = 1f; var duckHold = 0; var meter = 0
        var fatalMsg: String? = null
        try {
            rec.startRecording(); track.play()
            while (running) {
                val n = rec.read(inBuf, 0, CHUNK)
                if (n < 0) { fatalMsg = "Falha ao ler o microfone (código $n). Voz ao vivo desligada."; break }
                if (n == 0) continue
                val p = params
                if (p !== last) {
                    if (last == null || last.eqGains != p.eqGains) eq.configure(p.eqGains)
                    last = p
                }
                val shift = abs(p.pitchSemi) >= 0.05f
                val ratio = 2.0.pow(p.pitchSemi / 12.0).toFloat()
                val gateThr = 10f.pow(p.gateDb / 20f)
                val step = 2 * PI * p.robotHz / SR
                var peak = 0f; var sumSq = 0f
                for (i in 0 until n) {
                    var x = inBuf[i] / 32768f * p.inGain
                    peak = max(peak, abs(x))
                    x = hpf.process(x)
                    if (p.gateEnabled) x = gate.process(x, gateThr)
                    x = if (shift) pitch.process(x, ratio) else { pitch.push(x); x }
                    if (p.robotMix > 0.01f) {
                        robotPhase += step; if (robotPhase > 2 * PI) robotPhase -= 2 * PI
                        x = x * (1 - p.robotMix) + x * sin(robotPhase).toFloat() * p.robotMix
                    }
                    x = eq.process(x)
                    if (p.compEnabled) x = comp.process(x, p.compDb, p.compRatio)
                    x = softLimit(x * p.outGain * duck)
                    sumSq += x * x
                    val sv = ((if (p.muted) 0f else x) * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    out[2 * i] = sv; out[2 * i + 1] = sv
                }
                // Guarda anti-microfonia: nível alto e estável por ~0,9 s => reduz o ganho em 12 dB por 2 s
                val rms = sqrt(sumSq / n)
                if (p.guard && !p.muted) {
                    steady = if (rms > 0.22f && rms > prevRms * 0.92f && rms < prevRms * 1.25f) steady + 1 else max(0, steady - 2)
                    if (steady > 150 && duckHold == 0) {
                        steady = 0; duckHold = SR * 2 / CHUNK; duckTarget = 0.25f
                        onEvent?.invoke("Possível microfonia: volume reduzido automaticamente. Afaste o celular das caixas ou use fone/mic externo.")
                    }
                }
                prevRms = rms
                if (duckHold > 0) { duckHold--; if (duckHold == 0) duckTarget = 1f }
                duck += (duckTarget - duck) * 0.2f

                if (++meter % 3 == 0) _level.value = if (p.muted) 0f else peak.coerceIn(0f, 1f)
                track.write(out, 0, n * 2)
            }
        } catch (e: Exception) {
            fatalMsg = "Erro no áudio ao vivo: ${e.message}"
        } finally {
            running = false
            runCatching { rec.stop() }; rec.release()
            runCatching { track.stop() }; track.release()
            effects.forEach { runCatching { it.release() } }; effects.clear()
            _level.value = 0f
            fatalMsg?.let { onFatal?.invoke(it) }
        }
    }
}
