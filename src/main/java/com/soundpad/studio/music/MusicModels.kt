package com.soundpad.studio.music

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.Serializable

/** Faixa (YouTube / YouTube Music). [id] é o videoId de 11 caracteres. */
@Immutable
@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val thumb: String? = null,
    val durationSec: Long = 0
)

@Immutable
@Serializable
data class Playlist(val id: String, val name: String, val tracks: List<Track> = emptyList())

@Immutable
@Serializable
data class DownloadedTrack(
    val track: Track,
    val path: String,
    val bytes: Long,
    val ext: String,
    val addedAt: Long
)

@Immutable
@Serializable
data class MusicPrefs(
    val autoplay: Boolean = true,        // continua tocando recomendadas ao fim da fila
    val duckLive: Boolean = true,        // reduz o volume enquanto a voz ao vivo está ligada
    val duckPads: Boolean = true,        // reduz o volume enquanto um pad toca
    val duckLevel: Float = 0.3f,         // volume durante a redução (0..1)
    val useEq: Boolean = true,           // aplica o equalizador do app à música
    val volume: Float = 1f
)

@Immutable
@Serializable
data class LibraryData(
    val favorites: List<Track> = emptyList(),
    val history: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val downloads: List<DownloadedTrack> = emptyList(),
    val recentQueries: List<String> = emptyList(),
    val prefs: MusicPrefs = MusicPrefs()
)

enum class DlStatus { QUEUED, RUNNING, ERROR }

@Immutable
data class DownloadState(val status: DlStatus, val progress: Float = 0f, val error: String? = null, val track: Track? = null)

/** Mensagens curtas (toasts) vindas do player, do autoplay e dos downloads. */
object MusicEvents {
    private val _flow = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val flow: SharedFlow<String> = _flow.asSharedFlow()
    fun emit(message: String) { _flow.tryEmit(message) }
}
