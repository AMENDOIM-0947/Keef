package com.soundpad.studio.music

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/** Biblioteca local: favoritos, histórico, playlists, downloads e preferências de música. Persistida em JSON. */
@OptIn(FlowPreview::class)
object MusicLibrary {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _data = MutableStateFlow(LibraryData())
    val data: StateFlow<LibraryData> = _data.asStateFlow()
    private var file: File? = null

    val prefs: MusicPrefs get() = _data.value.prefs

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.filesDir, "music/library.json").also { it.parentFile?.mkdirs() }
        file = f
        runCatching { if (f.exists()) _data.value = json.decodeFromString<LibraryData>(f.readText()) }
        scope.launch {
            _data.drop(1).debounce(600).collect { d ->
                runCatching {
                    val tmp = File(f.path + ".tmp")
                    tmp.writeText(json.encodeToString(d))
                    tmp.renameTo(f)
                }
            }
        }
    }

    private fun update(f: (LibraryData) -> LibraryData) = _data.update(f)

    // ---- favoritos
    fun isFavorite(id: String) = _data.value.favorites.any { it.id == id }
    fun toggleFavorite(t: Track) = update { d ->
        if (d.favorites.any { it.id == t.id }) d.copy(favorites = d.favorites.filter { it.id != t.id })
        else d.copy(favorites = listOf(t) + d.favorites)
    }

    // ---- histórico (máx. 100, sem repetir a mesma faixa)
    fun addHistory(t: Track) = update { d -> d.copy(history = (listOf(t) + d.history.filter { it.id != t.id }).take(100)) }
    fun clearHistory() = update { it.copy(history = emptyList()) }

    // ---- buscas recentes
    fun addQuery(q: String) = update { d -> d.copy(recentQueries = (listOf(q) + d.recentQueries.filter { !it.equals(q, true) }).take(12)) }
    fun clearQueries() = update { it.copy(recentQueries = emptyList()) }

    // ---- playlists locais
    fun createPlaylist(name: String): String {
        val id = UUID.randomUUID().toString()
        update { it.copy(playlists = it.playlists + Playlist(id, name.ifBlank { "Minha playlist" })) }
        return id
    }
    fun renamePlaylist(id: String, name: String) = update { d -> d.copy(playlists = d.playlists.map { if (it.id == id) it.copy(name = name) else it }) }
    fun deletePlaylist(id: String) = update { d -> d.copy(playlists = d.playlists.filter { it.id != id }) }
    fun addToPlaylist(id: String, t: Track) = update { d ->
        d.copy(playlists = d.playlists.map { p -> if (p.id == id && p.tracks.none { it.id == t.id }) p.copy(tracks = p.tracks + t) else p })
    }
    fun removeFromPlaylist(id: String, trackId: String) = update { d ->
        d.copy(playlists = d.playlists.map { p -> if (p.id == id) p.copy(tracks = p.tracks.filter { it.id != trackId }) else p })
    }

    // ---- downloads
    fun localPathFor(id: String): String? =
        _data.value.downloads.firstOrNull { it.track.id == id && File(it.path).exists() }?.path
    fun addDownload(d: DownloadedTrack) = update { s -> s.copy(downloads = listOf(d) + s.downloads.filter { it.track.id != d.track.id }) }
    fun removeDownload(id: String) = update { s -> s.copy(downloads = s.downloads.filter { it.track.id != id }) }

    // ---- preferências
    fun editPrefs(f: (MusicPrefs) -> MusicPrefs) = update { it.copy(prefs = f(it.prefs)) }
}
