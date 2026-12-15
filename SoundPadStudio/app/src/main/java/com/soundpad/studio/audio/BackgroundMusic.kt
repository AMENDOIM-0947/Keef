package com.soundpad.studio.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Cache em disco dos PCM sintetizados: a síntese (alguns segundos de CPU) só acontece na primeira abertura. */
object PcmCache {
    fun read(file: File): ShortArray? = try {
        if (!file.exists() || file.length() < 4096 || file.length() % 4L != 0L) null
        else {
            val bytes = file.readBytes()
            ShortArray(bytes.size / 2).also { ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(it) }
        }
    } catch (e: Exception) { null }

    fun write(file: File, data: ShortArray) {
        runCatching {
            file.parentFile?.mkdirs()
            val bb = ByteBuffer.allocate(data.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            bb.asShortBuffer().put(data)
            val tmp = File(file.path + ".tmp")
            tmp.writeBytes(bb.array())
            tmp.renameTo(file)
        }
    }
}

/** Música de fundo em loop (gerada por código). AudioTrack próprio: não interfere nos pads nem na voz ao vivo. */
class BackgroundMusic(private val cacheFile: File) {
    private val lock = Any()
    private var track: AudioTrack? = null
    private var pcm: ShortArray? = null
    private var generating = false
    @Volatile private var wanted = false
    @Volatile private var volume = 0.35f

    val isPlaying: Boolean get() = synchronized(lock) { track?.playState == AudioTrack.PLAYSTATE_PLAYING }

    fun start() {
        synchronized(lock) {
            wanted = true
            track?.let { if (it.playState != AudioTrack.PLAYSTATE_PLAYING) it.play(); return }
            if (generating) return
            generating = true
        }
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) // nunca disputa CPU com a UI
            val data = pcm ?: PcmCache.read(cacheFile)
                ?: ProceduralAudio.backgroundLoop().also { PcmCache.write(cacheFile, it) }
            pcm = data
            synchronized(lock) {
                generating = false
                if (wanted && track == null) build(data)
            }
        }, "BgMusicSynth").start()
    }

    private fun build(data: ShortArray) {
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(AudioDecoder.SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(data.size * 2)
            .build()
        t.write(data, 0, data.size)
        t.setLoopPoints(0, data.size / 2, -1)
        t.setVolume(volume)
        t.play()
        track = t
    }

    fun pause() { synchronized(lock) { wanted = false; track?.pause() } }

    fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        synchronized(lock) { track?.setVolume(volume) }
    }

    fun release() {
        synchronized(lock) { wanted = false; track?.release(); track = null }
    }
}

/** Jingle de abertura gerado por código; toca uma vez em um AudioTrack próprio. */
object IntroSound {
    @Volatile private var cache: ShortArray? = null
    @Volatile private var file: File? = null

    private fun load(): ShortArray {
        cache?.let { return it }
        val f = file
        val data = (f?.let { PcmCache.read(it) }) ?: ProceduralAudio.introJingle().also { d -> f?.let { PcmCache.write(it, d) } }
        cache = data
        return data
    }

    /** Carrega (do disco) ou gera o som em segundo plano para tocar sem atraso quando a intro começar. */
    fun prewarm(cacheFile: File) {
        file = cacheFile
        if (cache == null) Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            load()
        }, "IntroSynth").start()
    }

    fun play(volume: Float = 0.9f) {
        Thread({
            val data = load()
            val t = try {
                AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(AudioDecoder.SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(data.size * 2).build()
            } catch (e: Exception) { return@Thread }
            t.write(data, 0, data.size)
            t.setVolume(volume)
            t.play()
            Thread.sleep(data.size / 2 * 1000L / AudioDecoder.SR + 300)
            t.release()
        }, "IntroPlay").start()
    }
}
