package com.soundpad.studio.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/** Música de fundo em loop (gerada por código). Usa seu próprio AudioTrack: não interfere nos pads nem na voz ao vivo. */
class BackgroundMusic {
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
            val data = pcm ?: ProceduralAudio.backgroundLoop().also { pcm = it }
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

    /** Gera o som antecipadamente (em segundo plano) para tocar sem atraso quando a intro começar. */
    fun prewarm() { if (cache == null) Thread({ cache = ProceduralAudio.introJingle() }, "IntroSynth").start() }

    fun play(volume: Float = 0.9f) {
        Thread({
            val data = cache ?: ProceduralAudio.introJingle().also { cache = it }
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
