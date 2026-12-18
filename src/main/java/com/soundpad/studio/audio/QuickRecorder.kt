package com.soundpad.studio.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/** Gravador rápido do microfone (AAC/M4A) direto para a pasta privada do app. */
class QuickRecorder(private val ctx: Context) {
    private var rec: MediaRecorder? = null
    private var file: File? = null

    fun start(target: File): Boolean = try {
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioSamplingRate(44100)
        r.setAudioEncodingBitRate(128_000)
        r.setOutputFile(target.absolutePath)
        r.prepare()
        r.start()
        rec = r; file = target
        true
    } catch (e: Exception) {
        runCatching { rec?.release() }
        rec = null
        false
    }

    fun stop(): File? {
        val f = file
        val ok = runCatching { rec?.stop() }.isSuccess
        runCatching { rec?.release() }
        rec = null; file = null
        return if (ok) f else { f?.delete(); null }
    }
}
