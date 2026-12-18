package com.soundpad.studio.music

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.soundpad.studio.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Dono do ExoPlayer. Expõe uma MediaSession: notificação de mídia, tela de bloqueio, botões de fone/Bluetooth.
 * As faixas do YouTube entram na fila com a URI `ytaudio:///<videoId>`; a URL real do stream só é descoberta
 * (e renovada) na hora de tocar, pelo ResolvingDataSource. Faixas baixadas tocam direto do arquivo local.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var autoplayJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        MusicLibrary.init(applicationContext)
        YtClient.init()

        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(YtClient.UA)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        val resolver = ResolvingDataSource.Resolver { spec ->
            val uri = spec.uri
            if (uri.scheme == "ytaudio") {
                val id = uri.lastPathSegment ?: throw IOException("Faixa inválida")
                spec.withUri(Uri.parse(YtClient.resolveAudio(id).url))
            } else spec
        }
        val dataSourceFactory = ResolvingDataSource.Factory(DefaultDataSource.Factory(this, http), resolver)

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(dataSourceFactory))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true
            )
            .setHandleAudioBecomingNoisy(true)     // pausa ao desconectar fone/Bluetooth
            .setWakeMode(C.WAKE_MODE_NETWORK)      // continua com a tela bloqueada
            .build()

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { maybeAutoplay() }
            override fun onAudioSessionIdChanged(audioSessionId: Int) { MusicFx.attach(audioSessionId) }
            override fun onPlayerError(error: PlaybackException) {
                MusicEvents.emit("Não foi possível tocar esta faixa. Pulando…")
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem(); player.prepare(); player.play()
                }
            }
        })
        MusicFx.attach(player.audioSessionId)

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(object : MediaSession.Callback {
                // Itens enviados por um MediaController chegam sem URI: recuperamos de requestMetadata.mediaUri.
                override fun onAddMediaItems(
                    mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>
                ): ListenableFuture<MutableList<MediaItem>> {
                    val resolved = mediaItems.map { item ->
                        item.buildUpon().setUri(item.requestMetadata.mediaUri ?: item.localConfiguration?.uri).build()
                    }.toMutableList()
                    return Futures.immediateFuture(resolved)
                }
            })
            .build()
    }

    /** Reprodução automática: perto do fim da fila, busca as recomendadas da faixa atual e anexa. */
    private fun maybeAutoplay() {
        if (!MusicLibrary.prefs.autoplay || player.repeatMode != Player.REPEAT_MODE_OFF) return
        val current = player.currentMediaItem?.mediaId ?: return
        val remaining = player.mediaItemCount - 1 - player.currentMediaItemIndex
        if (remaining > 1 || autoplayJob?.isActive == true) return
        autoplayJob = scope.launch {
            val recs = YtClient.related(current)
            val existing = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }.toSet()
            val fresh = recs.filter { it.id !in existing }.take(10)
            if (fresh.isNotEmpty()) player.addMediaItems(withContext(Dispatchers.Default) { fresh.map { it.toMediaItem() } })
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Se não estiver tocando, encerra o serviço quando o app é fechado
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        autoplayJob?.cancel()
        scope.cancel()
        session?.run { release() }
        session = null
        MusicFx.release()
        player.release()
        super.onDestroy()
    }
}
