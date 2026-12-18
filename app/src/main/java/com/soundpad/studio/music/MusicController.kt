package com.soundpad.studio.music

import android.content.ComponentName
import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class PlayerUi(
    val track: Track? = null,
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: Int = Player.REPEAT_MODE_OFF,
    val hasNext: Boolean = false,
    val hasPrev: Boolean = false,
    val index: Int = -1,
    val queueSize: Int = 0
)

@Immutable
data class QueueItem(val track: Track, val current: Boolean)

/**
 * Ponte entre a interface e o PlaybackService (MediaSession). Todo o estado vira StateFlow; a posição fica
 * em um fluxo separado para que só a barra de progresso recomponha a cada ~400 ms.
 */
@OptIn(UnstableApi::class)
class MusicController(private val ctx: Context, private val scope: CoroutineScope) {
    private var controller: MediaController? = null
    private var future: ListenableFuture<MediaController>? = null
    private val pending = ArrayDeque<(MediaController) -> Unit>()
    private var lastId: String? = null
    private var ticker: Job? = null

    private val _state = MutableStateFlow(PlayerUi())
    val state: StateFlow<PlayerUi> = _state.asStateFlow()
    private val _position = MutableStateFlow(0L)
    val position: StateFlow<Long> = _position.asStateFlow()
    private val _queue = MutableStateFlow<List<QueueItem>>(emptyList())
    val queue: StateFlow<List<QueueItem>> = _queue.asStateFlow()

    private var userVolume = 1f
    private var duck = false
    private var duckJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val queueChanged = events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION)
            sync(queueChanged)
        }
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val f = MediaController.Builder(ctx, token).buildAsync()
        future = f
        f.addListener({
            runCatching { f.get() }
                .onSuccess { c ->
                    controller = c
                    c.addListener(listener)
                    applyVolume()
                    sync(true)
                    while (pending.isNotEmpty()) pending.removeFirst().invoke(c)
                }
                .onFailure { future = null; MusicEvents.emit("Não foi possível iniciar o player de música.") }
        }, ContextCompat.getMainExecutor(ctx))
        startTicker()
    }

    private fun startTicker() {
        if (ticker != null) return
        ticker = scope.launch {
            while (isActive) {
                val c = controller
                if (c != null && c.isPlaying) _position.value = c.currentPosition
                delay(400)
            }
        }
    }

    private fun sync(rebuildQueue: Boolean) {
        val c = controller ?: return
        val item = c.currentMediaItem
        val track = item?.toTrack()
        val dur = c.duration.let { if (it == C.TIME_UNSET || it < 0) (track?.durationSec ?: 0L) * 1000L else it }
        _state.value = PlayerUi(
            track, c.isPlaying, c.playbackState == Player.STATE_BUFFERING, dur, c.shuffleModeEnabled, c.repeatMode,
            c.hasNextMediaItem(), c.hasPreviousMediaItem(), c.currentMediaItemIndex, c.mediaItemCount
        )
        _position.value = c.currentPosition
        if (rebuildQueue) {
            val cur = c.currentMediaItemIndex
            _queue.value = (0 until c.mediaItemCount).map { QueueItem(c.getMediaItemAt(it).toTrack(), it == cur) }
        }
        if (track?.id != lastId) {
            lastId = track?.id
            track?.let { MusicLibrary.addHistory(it) }
        }
    }

    private fun run(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else { pending.addLast(block); connect() }
    }

    // ---------------------------------------------------------------- fila e reprodução

    fun playQueue(tracks: List<Track>, start: Int) {
        if (tracks.isEmpty()) return
        run { c ->
            c.setMediaItems(tracks.map { it.toMediaItem() }, start.coerceIn(0, tracks.lastIndex), 0L)
            c.prepare(); c.play()
        }
    }

    fun playTrack(track: Track) = playQueue(listOf(track), 0)

    fun enqueue(track: Track, next: Boolean) = run { c ->
        val empty = c.mediaItemCount == 0
        if (next && !empty) c.addMediaItem(c.currentMediaItemIndex + 1, track.toMediaItem()) else c.addMediaItem(track.toMediaItem())
        if (empty) { c.prepare(); c.play() } else MusicEvents.emit(if (next) "Tocará a seguir" else "Adicionada à fila")
    }

    fun togglePlay() = run { c ->
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0, 0L)
            c.play()
        }
    }

    fun next() = run { it.seekToNext() }
    fun previous() = run { it.seekToPrevious() }
    fun seekTo(ms: Long) = run { it.seekTo(ms); _position.value = ms }
    fun toggleShuffle() = run { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = run {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
    fun skipTo(index: Int) = run { it.seekTo(index, 0L); it.play() }
    fun removeAt(index: Int) = run { it.removeMediaItem(index) }
    fun move(from: Int, to: Int) = run { c -> if (to in 0 until c.mediaItemCount) c.moveMediaItem(from, to) }
    fun stop() = run { it.stop(); it.clearMediaItems() }

    // ---------------------------------------------------------------- volume e ducking

    fun setUserVolume(v: Float) { userVolume = v.coerceIn(0f, 1f); applyVolume() }
    val volume: Float get() = userVolume

    private fun applyVolume() {
        val c = controller ?: return
        c.volume = userVolume * (if (duck) MusicLibrary.prefs.duckLevel else 1f)
    }

    /** Reduz a música enquanto a voz ao vivo ou um pad estiver tocando; volta com um pequeno atraso. */
    fun setDuck(on: Boolean) {
        duckJob?.cancel()
        if (on == duck) return
        duckJob = scope.launch {
            if (!on) delay(600)
            duck = on
            val c = controller ?: return@launch
            val target = userVolume * (if (on) MusicLibrary.prefs.duckLevel else 1f)
            val start = c.volume
            repeat(8) { i -> c.volume = start + (target - start) * (i + 1) / 8f; delay(20) }
        }
    }

    fun release() {
        ticker?.cancel(); duckJob?.cancel()
        controller?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        controller = null; future = null
    }
}
