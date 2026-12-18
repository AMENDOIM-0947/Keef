package com.soundpad.studio.ui.music

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.soundpad.studio.music.DownloadHub
import com.soundpad.studio.music.DownloadedTrack
import com.soundpad.studio.music.MusicController
import com.soundpad.studio.music.MusicEvents
import com.soundpad.studio.music.MusicLibrary
import com.soundpad.studio.music.MusicPrefs
import com.soundpad.studio.music.PlaylistPage
import com.soundpad.studio.music.SearchFilter
import com.soundpad.studio.music.SearchItem
import com.soundpad.studio.music.Track
import com.soundpad.studio.music.YtClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.File

@Immutable
data class HomeSection(val title: String, val query: String, val tracks: List<Track>? = null, val failed: Boolean = false)

@Immutable
data class SearchUi(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.SONGS,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val items: List<SearchItem> = emptyList(),
    val next: Page? = null,
    val error: String? = null,
    val suggestions: List<String> = emptyList(),
    val searched: Boolean = false
)

enum class ListKind { LOCAL, PLAYLIST, ARTIST }

/** Lista aberta em tela cheia (playlist local, playlist do YouTube ou músicas de um artista). */
@Immutable
data class OpenList(
    val title: String,
    val kind: ListKind,
    val ref: String,                 // id da playlist local, URL da playlist ou nome do artista
    val tracks: List<Track> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val next: Page? = null,
    val error: Boolean = false
)

class MusicViewModel(app: Application) : AndroidViewModel(app) {
    val player = MusicController(app, viewModelScope)
    val library = MusicLibrary.data
    val downloads = DownloadHub.states

    // ---------------------------------------------------------------- Início (seções por busca no YouTube Music)
    private val _home = MutableStateFlow(
        listOf(
            HomeSection("Em alta no Brasil", "músicas mais tocadas brasil"),
            HomeSection("Sertanejo", "sertanejo hits"),
            HomeSection("Funk", "funk hits"),
            HomeSection("Pop internacional", "pop hits internacional"),
            HomeSection("Rock clássico", "rock clássico"),
            HomeSection("Eletrônica", "eletrônica dance hits"),
            HomeSection("Rap nacional", "rap nacional"),
            HomeSection("Lo-fi para relaxar", "lofi hip hop")
        )
    )
    val home = _home.asStateFlow()
    private val homeMutex = Mutex()

    init { player.connect() }

    fun ensureSection(i: Int) {
        val s = _home.value.getOrNull(i) ?: return
        if (s.tracks != null && !s.failed) return
        viewModelScope.launch {
            homeMutex.withLock {   // uma por vez: evita rajada de requisições
                val cur = _home.value.getOrNull(i) ?: return@withLock
                if (cur.tracks != null && !cur.failed) return@withLock
                try {
                    val page = YtClient.search(cur.query, SearchFilter.SONGS)
                    val tracks = page.items.filterIsInstance<SearchItem.TrackItem>().map { it.track }.take(20)
                    setSection(i) { it.copy(tracks = tracks, failed = tracks.isEmpty()) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    setSection(i) { it.copy(tracks = emptyList(), failed = true) }
                }
            }
        }
    }

    fun retrySection(i: Int) { setSection(i) { it.copy(tracks = null, failed = false) }; ensureSection(i) }
    private fun setSection(i: Int, f: (HomeSection) -> HomeSection) =
        _home.update { l -> l.mapIndexed { idx, s -> if (idx == i) f(s) else s } }

    // ---------------------------------------------------------------- Busca
    private val _search = MutableStateFlow(SearchUi())
    val search = _search.asStateFlow()
    private var suggestJob: Job? = null
    private var searchJob: Job? = null

    private fun friendly(e: Exception) = when (e) {
        is ReCaptchaException -> "O YouTube pediu uma verificação. Tente novamente em instantes."
        else -> "Não foi possível buscar agora (${e.message ?: "sem conexão"})."
    }

    fun onQueryChange(q: String) {
        _search.update { it.copy(query = q, suggestions = if (q.length < 2) emptyList() else it.suggestions) }
        suggestJob?.cancel()
        if (q.length < 2) return
        suggestJob = viewModelScope.launch {
            delay(250)
            val s = YtClient.suggestions(q)
            _search.update { it.copy(suggestions = s) }
        }
    }

    fun setFilter(f: SearchFilter) {
        _search.update { it.copy(filter = f) }
        if (_search.value.searched) submit()
    }

    fun submit(q: String = _search.value.query) {
        val query = q.trim()
        if (query.isEmpty()) return
        MusicLibrary.addQuery(query)
        suggestJob?.cancel(); searchJob?.cancel()
        val filter = _search.value.filter
        _search.update { it.copy(query = query, loading = true, items = emptyList(), next = null, error = null, suggestions = emptyList(), searched = true) }
        searchJob = viewModelScope.launch {
            try {
                val p = YtClient.search(query, filter)
                _search.update { it.copy(loading = false, items = p.items, next = p.next, error = if (p.items.isEmpty()) "Nada encontrado para “$query”." else null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _search.update { it.copy(loading = false, error = friendly(e)) }
            }
        }
    }

    fun loadMore() {
        val s = _search.value
        val next = s.next ?: return
        if (s.loading || s.loadingMore) return
        _search.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            try {
                val p = YtClient.search(s.query, s.filter, next)
                _search.update { cur -> cur.copy(loadingMore = false, items = cur.items + p.items, next = p.next) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _search.update { it.copy(loadingMore = false, next = null) }
            }
        }
    }

    // ---------------------------------------------------------------- Listas abertas
    private val _open = MutableStateFlow<OpenList?>(null)
    val openList = _open.asStateFlow()

    fun openLocalPlaylist(id: String) {
        val p = MusicLibrary.data.value.playlists.firstOrNull { it.id == id } ?: return
        _open.value = OpenList(p.name, ListKind.LOCAL, id, p.tracks)
    }

    fun openRemotePlaylist(url: String, name: String) {
        _open.value = OpenList(name, ListKind.PLAYLIST, url, loading = true)
        viewModelScope.launch { loadList { YtClient.playlist(url) } }
    }

    fun openArtist(name: String) {
        _open.value = OpenList(name, ListKind.ARTIST, name, loading = true)
        viewModelScope.launch {
            loadList {
                val p = YtClient.search(name, SearchFilter.SONGS)
                PlaylistPage(name, p.items.filterIsInstance<SearchItem.TrackItem>().map { it.track }, p.next, name)
            }
        }
    }

    private suspend fun loadList(block: suspend () -> PlaylistPage) {
        try {
            val p = block()
            _open.update { it?.copy(loading = false, tracks = p.tracks, next = p.next, title = it.title.ifBlank { p.name }, error = p.tracks.isEmpty()) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _open.update { it?.copy(loading = false, error = true) }
        }
    }

    fun loadMoreOpen() {
        val o = _open.value ?: return
        val next = o.next ?: return
        if (o.loading || o.loadingMore || o.kind == ListKind.LOCAL) return
        _open.update { it?.copy(loadingMore = true) }
        viewModelScope.launch {
            try {
                val more: List<Track>
                val nextPage: Page?
                if (o.kind == ListKind.PLAYLIST) {
                    val p = YtClient.playlist(o.ref, next); more = p.tracks; nextPage = p.next
                } else {
                    val p = YtClient.search(o.ref, SearchFilter.SONGS, next)
                    more = p.items.filterIsInstance<SearchItem.TrackItem>().map { it.track }; nextPage = p.next
                }
                _open.update { it?.copy(loadingMore = false, tracks = it.tracks + more.filter { m -> it.tracks.none { t -> t.id == m.id } }, next = nextPage) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _open.update { it?.copy(loadingMore = false, next = null) }
            }
        }
    }

    fun closeList() { _open.value = null }

    /** Mantém a lista local aberta atualizada após remover/adicionar faixas. */
    fun refreshLocalOpen() {
        val o = _open.value ?: return
        if (o.kind != ListKind.LOCAL) return
        val p = MusicLibrary.data.value.playlists.firstOrNull { it.id == o.ref }
        if (p == null) _open.value = null else _open.update { it?.copy(title = p.name, tracks = p.tracks) }
    }

    // ---------------------------------------------------------------- Ações de biblioteca/downloads
    fun toggleFavorite(t: Track) = MusicLibrary.toggleFavorite(t)
    fun download(t: Track) = DownloadHub.enqueue(t)
    fun cancelDownload(id: String) = DownloadHub.cancel(id)
    fun deleteDownload(id: String) = DownloadHub.delete(id)
    fun editPrefs(f: (MusicPrefs) -> MusicPrefs) = MusicLibrary.editPrefs(f)

    fun exportDownload(d: DownloadedTrack) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = DownloadHub.exportToMusic(d)
            MusicEvents.emit(if (ok) "Salva em Música/SoundPad Studio" else "Disponível apenas no Android 10 ou superior.")
        }
    }

    fun downloadedFile(trackId: String): File? = MusicLibrary.localPathFor(trackId)?.let { File(it) }

    suspend fun description(id: String): String = withContext(Dispatchers.IO) { YtClient.description(id) }

    override fun onCleared() { player.release() }
}
