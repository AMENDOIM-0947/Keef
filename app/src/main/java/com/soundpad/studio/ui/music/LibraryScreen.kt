package com.soundpad.studio.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.music.DownloadState
import com.soundpad.studio.music.MusicLibrary
import com.soundpad.studio.music.Playlist
import com.soundpad.studio.music.Track
import com.soundpad.studio.ui.main.NameDialog
import com.soundpad.studio.ui.main.Segmented
import com.soundpad.studio.ui.main.ScreenTitle
import com.soundpad.studio.ui.theme.LocalPalette

private fun fmtBytes(b: Long): String = when {
    b >= 1_048_576L * 1024 -> "%.1f GB".format(b / 1_073_741_824.0)
    b >= 1_048_576L -> "%.1f MB".format(b / 1_048_576.0)
    else -> "${b / 1024} KB"
}

/** Aba "Biblioteca": favoritos, playlists locais, downloads offline e histórico. */
@Composable
fun LibraryScreen(music: MusicViewModel, actions: MusicActions) {
    val pal = LocalPalette.current
    var seg by rememberSaveable { mutableIntStateOf(0) }
    val lib by music.library.collectAsState()
    val dls by music.downloads.collectAsState()
    val player by music.player.state.collectAsState()
    val favoriteIds = remember(lib.favorites) { lib.favorites.map { it.id }.toSet() }
    val downloadedIds = remember(lib.downloads) { lib.downloads.map { it.track.id }.toSet() }
    var newPlaylist by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Playlist?>(null) }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Biblioteca", "Favoritos, playlists e downloads offline")
        Segmented(listOf("Favoritos", "Playlists", "Downloads", "Histórico"), seg) { seg = it }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (seg) {
                0 -> TrackList(lib.favorites, "Nenhum favorito ainda.\nUse ⋮ > Favoritar em qualquer faixa.", true, player.track?.id, player.isPlaying, favoriteIds, downloadedIds, dls, actions)
                1 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                    item(key = "new") {
                        Button({ newPlaylist = true }, Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { Text("+ Nova playlist") }
                    }
                    if (lib.playlists.isEmpty()) item(key = "empty") {
                        Text("Crie playlists para organizar suas músicas.", Modifier.padding(16.dp), color = pal.muted)
                    }
                    itemsIndexed(lib.playlists, key = { _, p -> p.id }) { _, p ->
                        PlaylistRow(p, onOpen = { music.openLocalPlaylist(p.id) }, onRename = { renaming = p }, onDelete = { MusicLibrary.deletePlaylist(p.id) })
                    }
                }
                2 -> DownloadsTab(lib.downloads.map { it.track }, lib.downloads.sumOf { it.bytes }, dls, player.track?.id, player.isPlaying, favoriteIds, actions)
                else -> {
                    Column(Modifier.fillMaxSize()) {
                        if (lib.history.isNotEmpty()) TextButton({ MusicLibrary.clearHistory() }, Modifier.padding(horizontal = 8.dp)) { Text("Limpar histórico") }
                        TrackList(lib.history, "Você ainda não ouviu nada.", false, player.track?.id, player.isPlaying, favoriteIds, downloadedIds, dls, actions)
                    }
                }
            }
        }
    }
    if (newPlaylist) NameDialog("Nova playlist", "", { newPlaylist = false }) { MusicLibrary.createPlaylist(it); newPlaylist = false }
    renaming?.let { p -> NameDialog("Renomear playlist", p.name, { renaming = null }) { MusicLibrary.renamePlaylist(p.id, it); renaming = null } }
}

@Composable
private fun PlaylistRow(p: Playlist, onOpen: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    val pal = LocalPalette.current
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 16.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Cover(p.tracks.firstOrNull()?.thumb, Modifier.size(52.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = pal.onBg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${p.tracks.size} faixa(s)", fontSize = 12.sp, color = pal.muted)
        }
        Box {
            Text("⋮", Modifier.clickable { menu = true }.padding(horizontal = 14.dp, vertical = 6.dp), fontSize = 22.sp, color = pal.muted, fontWeight = FontWeight.Bold)
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Renomear") }, onClick = { menu = false; onRename() })
                DropdownMenuItem(text = { Text("Excluir playlist") }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

/** Lista de faixas com botões "Tocar tudo" / "Aleatório". */
@Composable
fun TrackList(
    tracks: List<Track>, emptyText: String, showPlayAll: Boolean, currentId: String?, playing: Boolean,
    favoriteIds: Set<String>, downloadedIds: Set<String>, dls: Map<String, DownloadState>, actions: MusicActions,
    onRemove: ((Track) -> Unit)? = null, state: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState()
) {
    val pal = LocalPalette.current
    if (tracks.isEmpty()) {
        Text(emptyText, Modifier.padding(24.dp), color = pal.muted)
        return
    }
    LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(bottom = 16.dp)) {
        if (showPlayAll) item(key = "playall") {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ actions.playList(tracks, 0) }) { Text("Tocar tudo") }
                OutlinedButton({ actions.playList(tracks.shuffled(), 0) }) { Text("Aleatório") }
            }
        }
        itemsIndexed(tracks, key = { i, t -> "${t.id}#$i" }) { i, t ->
            TrackRow(
                t, t.id == currentId, playing, t.id in favoriteIds, t.id in downloadedIds, dls[t.id], actions,
                onClick = { actions.playList(tracks, i) },
                onRemove = onRemove?.let { r -> { r(t) } }
            )
        }
    }
}

@Composable
private fun DownloadsTab(
    downloaded: List<Track>, totalBytes: Long, dls: Map<String, DownloadState>, currentId: String?, playing: Boolean,
    favoriteIds: Set<String>, actions: MusicActions
) {
    val pal = LocalPalette.current
    val active = remember(dls) { dls.values.mapNotNull { st -> st.track?.let { it to st } } }
    if (active.isEmpty() && downloaded.isEmpty()) {
        Text("Nenhum download ainda.\nUse ⋮ > Baixar para ouvir offline e enviar a música para um Pad.", Modifier.padding(24.dp), color = pal.muted)
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        if (active.isNotEmpty()) {
            item(key = "activeTitle") { SectionHeader("Em andamento") }
            itemsIndexed(active, key = { _, a -> "dl${a.first.id}" }) { _, (t, st) ->
                TrackRow(t, false, false, t.id in favoriteIds, false, st, actions, onClick = {})
            }
        }
        if (downloaded.isNotEmpty()) {
            item(key = "doneTitle") {
                Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionHeader("Baixadas", Modifier.weight(1f))
                    Text(fmtBytes(totalBytes), fontSize = 12.sp, color = pal.muted)
                }
            }
            item(key = "playall") {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ actions.playList(downloaded, 0) }) { Text("Tocar tudo") }
                    OutlinedButton({ actions.playList(downloaded.shuffled(), 0) }) { Text("Aleatório") }
                }
            }
            itemsIndexed(downloaded, key = { i, t -> "d${t.id}#$i" }) { i, t ->
                TrackRow(t, t.id == currentId, playing, t.id in favoriteIds, true, null, actions, onClick = { actions.playList(downloaded, i) })
            }
        }
    }
}

/** Tela cheia de uma lista (playlist local, playlist do YouTube ou músicas de um artista). */
@Composable
fun PlaylistDetailScreen(music: MusicViewModel, actions: MusicActions, open: OpenList, onBack: () -> Unit) {
    val pal = LocalPalette.current
    val lib by music.library.collectAsState()
    val dls by music.downloads.collectAsState()
    val player by music.player.state.collectAsState()
    val favoriteIds = remember(lib.favorites) { lib.favorites.map { it.id }.toSet() }
    val downloadedIds = remember(lib.downloads) { lib.downloads.map { it.track.id }.toSet() }
    val tracks = if (open.kind == ListKind.LOCAL) lib.playlists.firstOrNull { it.id == open.ref }?.tracks ?: emptyList() else open.tracks
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 4
        }
    }
    LaunchedEffect(nearEnd, tracks.size) { if (nearEnd && open.next != null) music.loadMoreOpen() }
    val removeAction: ((Track) -> Unit)? = if (open.kind == ListKind.LOCAL) ({ t: Track -> MusicLibrary.removeFromPlaylist(open.ref, t.id) }) else null

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f)).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Text("←", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = pal.onBg)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(open.title, fontSize = 20.sp, fontWeight = FontWeight.Black, color = pal.onBg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(when (open.kind) { ListKind.LOCAL -> "Playlist local"; ListKind.PLAYLIST -> "Playlist do YouTube"; ListKind.ARTIST -> "Artista" } + " · ${tracks.size} faixa(s)",
                    fontSize = 12.sp, color = pal.muted)
            }
        }
        when {
            open.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = pal.primary) }
            open.error && tracks.isEmpty() -> Text("Não foi possível carregar esta lista.", Modifier.padding(24.dp), color = pal.muted)
            else -> TrackList(
                tracks, "Esta playlist está vazia.", true, player.track?.id, player.isPlaying, favoriteIds, downloadedIds, dls, actions,
                onRemove = removeAction,
                state = listState
            )
        }
    }
}
