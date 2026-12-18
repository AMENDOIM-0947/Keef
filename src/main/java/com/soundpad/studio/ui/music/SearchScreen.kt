package com.soundpad.studio.ui.music

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.music.SearchFilter
import com.soundpad.studio.music.SearchItem
import com.soundpad.studio.ui.main.ScreenTitle
import com.soundpad.studio.ui.theme.LocalPalette

/** Aba "Buscar": campo com sugestões, filtros (músicas, vídeos, playlists, artistas), resultados paginados. */
@Composable
fun SearchScreen(music: MusicViewModel, actions: MusicActions) {
    val pal = LocalPalette.current
    val s by music.search.collectAsState()
    val lib by music.library.collectAsState()
    val dls by music.downloads.collectAsState()
    val player by music.player.state.collectAsState()
    val focus: FocusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val favoriteIds = remember(lib.favorites) { lib.favorites.map { it.id }.toSet() }
    val downloadedIds = remember(lib.downloads) { lib.downloads.map { it.track.id }.toSet() }

    // carrega a próxima página quando o usuário se aproxima do fim da lista
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 4
        }
    }
    LaunchedEffect(nearEnd, s.items.size) { if (nearEnd && s.next != null && s.items.isNotEmpty()) music.loadMore() }

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Buscar", "YouTube e YouTube Music, sem anúncios do app")
        OutlinedTextField(
            value = s.query, onValueChange = music::onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            singleLine = true, shape = RoundedCornerShape(28.dp),
            placeholder = { Text("Artistas, músicas ou playlists") },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, tint = pal.muted) },
            trailingIcon = { if (s.query.isNotEmpty()) Text("✕", Modifier.clickable { music.onQueryChange(""); }.padding(12.dp), color = pal.muted) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { music.submit(); focus.clearFocus() })
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchFilter.entries.forEach { f ->
                FilterChip(selected = s.filter == f, onClick = { music.setFilter(f) }, label = { Text(f.label, fontSize = 12.sp, maxLines = 1) })
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                s.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = pal.primary)
                s.searched && s.items.isEmpty() ->
                    Text(s.error ?: "Nada encontrado.", Modifier.align(Alignment.Center).padding(24.dp), color = pal.muted)
                s.searched -> LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 16.dp)) {
                    itemsIndexed(s.items, key = { i, it ->
                        when (it) {
                            is SearchItem.TrackItem -> "t${it.track.id}#$i"
                            is SearchItem.PlaylistItem -> "p${it.url}#$i"
                            is SearchItem.ArtistItem -> "a${it.name}#$i"
                        }
                    }) { i, item ->
                        when (item) {
                            is SearchItem.TrackItem -> {
                                val t = item.track
                                TrackRow(
                                    t, t.id == player.track?.id, player.isPlaying, t.id in favoriteIds, t.id in downloadedIds, dls[t.id], actions,
                                    onClick = { actions.playList(listOf(t), 0) }   // autoplay completa a fila com recomendadas
                                )
                            }
                            is SearchItem.PlaylistItem -> ListRow(item.thumb, item.name, "Playlist · ${item.uploader}" + if (item.count > 0) " · ${item.count} faixas" else "", false) { actions.openPlaylist(item) }
                            is SearchItem.ArtistItem -> ListRow(item.thumb, item.name, "Artista", true) { actions.openArtist(item.name) }
                        }
                    }
                    if (s.loadingMore) item(key = "more") {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp), color = pal.primary) }
                    }
                }
                s.suggestions.isNotEmpty() -> LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(s.suggestions, key = { i, q -> "$q#$i" }) { _, q ->
                        Text(q, Modifier.fillMaxWidth().clickable { music.submit(q); focus.clearFocus() }.padding(horizontal = 20.dp, vertical = 14.dp), fontSize = 15.sp, color = pal.onBg)
                    }
                }
                else -> RecentQueries(lib.recentQueries, onPick = { music.submit(it); focus.clearFocus() })
            }
        }
    }
}

@Composable
private fun RecentQueries(queries: List<String>, onPick: (String) -> Unit) {
    val pal = LocalPalette.current
    if (queries.isEmpty()) {
        Text("Digite o nome de uma música, artista ou playlist.", Modifier.padding(24.dp), color = pal.muted)
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "title") { Text("Buscas recentes", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), fontWeight = FontWeight.Black, color = pal.onBg) }
        itemsIndexed(queries, key = { i, q -> "$q#$i" }) { _, q ->
            Text("↺  $q", Modifier.fillMaxWidth().clickable { onPick(q) }.padding(horizontal = 20.dp, vertical = 12.dp), fontSize = 15.sp, color = pal.onBg)
        }
    }
}
