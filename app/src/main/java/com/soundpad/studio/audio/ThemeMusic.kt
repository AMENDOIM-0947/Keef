package com.soundpad.studio.audio

import android.content.Context
import android.media.MediaPlayer
import com.soundpad.studio.data.AppTheme

/** Música de tema em loop. Arquivos em res/raw: theme_halloween, theme_christmas, theme_newyear (.mp3). */
class ThemeMusic(private val ctx: Context) {
    private var mp: MediaPlayer? = null
    private var volume = 0.6f
    private var muted = false

    /** @return true se começou a tocar. */
    fun play(theme: AppTheme): Boolean {
        stop()
        val name = when (theme) {
            AppTheme.HALLOWEEN -> "theme_halloween"
            AppTheme.CHRISTMAS -> "theme_christmas"
            AppTheme.NEWYEAR -> "theme_newyear"
            AppTheme.STUDIO -> return false
        }
        val id = ctx.resources.getIdentifier(name, "raw", ctx.packageName)
        if (id == 0) return false
        mp = MediaPlayer.create(ctx, id)?.apply {
            isLooping = true
            applyVolume(this)
            start()
        }
        return mp != null
    }

    fun togglePause(): Boolean {
        val m = mp ?: return false
        if (m.isPlaying) m.pause() else m.start()
        return m.isPlaying
    }

    fun setVolume(v: Float) { volume = v; mp?.let { applyVolume(it) } }
    fun setMuted(m: Boolean) { muted = m; mp?.let { applyVolume(it) } }
    private fun applyVolume(m: MediaPlayer) { val v = if (muted) 0f else volume; m.setVolume(v, v) }

    fun stop() { runCatching { mp?.stop() }; mp?.release(); mp = null }
    fun release() = stop()
}
