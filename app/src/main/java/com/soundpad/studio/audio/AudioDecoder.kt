package com.soundpad.studio.audio

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max

/** Decodifica MP3/OGG/M4A para PCM 16-bit estéreo intercalado em 44.1 kHz (fica em RAM → disparo instantâneo). */
object AudioDecoder {
    const val SR = 44100
    private const val MAX_SECONDS = 300

    fun decode(path: String): ShortArray? {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(path)
            var idx = -1
            var fmt: MediaFormat? = null
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) { idx = i; fmt = f; break }
            }
            if (idx < 0 || fmt == null) return null
            ex.selectTrack(idx)
            codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(fmt, null, null, 0)
            codec.start()

            var channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val info = MediaCodec.BufferInfo()
            var out = ShortArray(1 shl 20)
            var n = 0
            var inDone = false
            var outDone = false
            while (!outDone) {
                if (!inDone) {
                    val ii = codec.dequeueInputBuffer(5000)
                    if (ii >= 0) {
                        val buf = codec.getInputBuffer(ii)!!
                        val sz = ex.readSampleData(buf, 0)
                        if (sz < 0) {
                            codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inDone = true
                        } else {
                            codec.queueInputBuffer(ii, 0, sz, ex.sampleTime, 0)
                            ex.advance()
                        }
                    }
                }
                val oi = codec.dequeueOutputBuffer(info, 5000)
                when {
                    oi >= 0 -> {
                        val ob = codec.getOutputBuffer(oi)!!
                        ob.position(info.offset)
                        ob.limit(info.offset + info.size)
                        val sb = ob.order(ByteOrder.nativeOrder()).asShortBuffer()
                        val cnt = sb.remaining()
                        if (n + cnt > out.size) out = out.copyOf(max(out.size * 2, n + cnt))
                        sb.get(out, n, cnt)
                        n += cnt
                        codec.releaseOutputBuffer(oi, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true
                        if (n > rate * channels * MAX_SECONDS) outDone = true
                    }
                    oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val nf = codec.outputFormat
                        channels = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        rate = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                }
            }
            return toStereo44k(out, n, channels, rate)
        } catch (e: Exception) {
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { ex.release() }
        }
    }

    private fun toStereo44k(src: ShortArray, n: Int, ch: Int, rate: Int): ShortArray? {
        val frames = n / ch
        if (frames < 2) return null
        val outFrames = (frames.toLong() * SR / rate).toInt()
        val out = ShortArray(outFrames * 2)
        val step = rate.toDouble() / SR
        val rch = if (ch > 1) 1 else 0
        for (i in 0 until outFrames) {
            val p = i * step
            val i0 = p.toInt().coerceAtMost(frames - 2)
            val fr = (p - i0).toFloat()
            val a = i0 * ch
            val b = (i0 + 1) * ch
            out[2 * i] = (src[a] * (1 - fr) + src[b] * fr).toInt().toShort()
            out[2 * i + 1] = (src[a + rch] * (1 - fr) + src[b + rch] * fr).toInt().toShort()
        }
        return out
    }

    fun durationMs(pcm: ShortArray): Long = pcm.size / 2 * 1000L / SR

    /** Picos normalizados (0..1) para desenhar a waveform. */
    fun peaks(pcm: ShortArray, bins: Int): FloatArray {
        val frames = pcm.size / 2
        val out = FloatArray(bins)
        for (b in 0 until bins) {
            val s = (b.toLong() * frames / bins).toInt()
            val e = max(s + 1, ((b + 1).toLong() * frames / bins).toInt())
            val step = max(1, (e - s) / 64)
            var m = 0
            var i = s
            while (i < e && 2 * i + 1 < pcm.size) {
                m = max(m, max(abs(pcm[2 * i].toInt()), abs(pcm[2 * i + 1].toInt())))
                i += step
            }
            out[b] = m / 32768f
        }
        return out
    }
}
