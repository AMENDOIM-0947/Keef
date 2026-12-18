package com.soundpad.studio.ui.main

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.data.LookSettings
import com.soundpad.studio.music.MusicEvents
import com.soundpad.studio.music.MusicFx
import com.soundpad.studio.music.MusicLibrary
import com.soundpad.studio.music.Track
import com.soundpad.studio.ui.components.Ico
import com.soundpad.studio.ui.editor.EditorDialog
import com.soundpad.studio.ui.music.AddToPlaylistDialog
import com.soundpad.studio.ui.music.LibraryScreen
import com.soundpad.studio.ui.music.MiniPlayer
import com.soundpad.studio.ui.music.MusicActions
import com.soundpad.studio.ui.music.MusicHomeScreen
import com.soundpad.studio.ui.music.MusicViewModel
import com.soundpad.studio.ui.music.NowPlayingScreen
import com.soundpad.studio.ui.music.PadPickerDialog
import com.soundpad.studio.ui.music.PlaylistDetailScreen
import com.soundpad.studio.ui.music.SearchScreen
import com.soundpad.studio.ui.splash.SplashScreen
import com.soundpad.studio.ui.theme.LocalPalette
import com.soundpad.studio.ui.theme.ParticleField
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Ações que dependem da Activity (seletores de arquivo, permissões). Imutável: não causa recomposição. */
@Immutable
class UiActions(
    val pickAudio: (Int) -> Unit,
    val toggleRecord: () -> Unit,
    val toggleLive: () -> Unit,
    val pickWallpaper: () -> Unit,
    val pickFont: () -> Unit
)

private class NavItem(@DrawableRes val icon: Int, val label: String)
private val NavItems = listOf(
    NavItem(R.drawable.ic_home, "Início"),
    NavItem(R.drawable.ic_search, "Buscar"),
    NavItem(R.drawable.ic_folder_music, "Biblioteca"),
    NavItem(R.drawable.ic_grid, "Pads")
)

/**
 * Casca do app: fundo (gradiente/wallpaper), 4 abas (Início, Buscar, Biblioteca, Pads), mini-player fixo acima
 * da navegação, "Tocando agora" em tela cheia, Ajustes e diálogos globais.
 */
@Composable
fun MainScreen(vm: MainViewModel, music: MusicViewModel, actions: UiActions) {
    val ui by vm.ui.collectAsState()
    val lib by music.library.collectAsState()
    val player by music.player.state.collectAsState()
    val open by music.openList.collectAsState()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var nowPlaying by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var previewIntro by remember { mutableStateOf(false) }
    var addToPlaylistFor by remember { mutableStateOf<Track?>(null) }
    var sendToPadFor by remember { mutableStateOf<Track?>(null) }
    val gridState = rememberLazyGridState()   // preservado ao trocar de aba

    // ---- integração música <-> pads/voz/EQ ------------------------------------------------------------
    // 1) Ducking: reduz a música enquanto a voz ao vivo ou algum pad estiver ativo (configurável)
    LaunchedEffect(Unit) {
        combine(
            vm.active,
            vm.ui.map { it.liveOn && !it.liveMuted }.distinctUntilChanged(),
            music.library.map { it.prefs }.distinctUntilChanged()
        ) { active, live, prefs -> (prefs.duckPads && active.isNotEmpty()) || (prefs.duckLive && live) }
            .distinctUntilChanged()
            .collect { music.player.setDuck(it) }
    }
    // 2) O EQ do app (5 bandas) também equaliza a música
    LaunchedEffect(ui.settings.eqEnabled, ui.settings.eqGains, lib.prefs.useEq) {
        MusicFx.update(ui.settings.eqEnabled && lib.prefs.useEq, ui.settings.eqGains)
    }
    // 3) A música de fundo gerada por código fica muda enquanto o player toca
    LaunchedEffect(player.isPlaying) { vm.setPlayerActive(player.isPlaying) }

    val musicActions = remember(music) {
        MusicActions(
            playList = { l, i -> music.player.playQueue(l, i) },
            playNext = { music.player.enqueue(it, true) },
            enqueue = { music.player.enqueue(it, false) },
            toggleFavorite = { music.toggleFavorite(it) },
            download = { music.download(it) },
            cancelDownload = { music.cancelDownload(it) },
            addToPlaylist = { addToPlaylistFor = it },
            sendToPad = { sendToPadFor = it },
            exportDownload = { t -> MusicLibrary.data.value.downloads.firstOrNull { it.track.id == t.id }?.let { music.exportDownload(it) } },
            deleteDownload = { music.deleteDownload(it) },
            openPlaylist = { music.openRemotePlaylist(it.url, it.name) },
            openArtist = { music.openArtist(it) }
        )
    }

    // ---- botão Voltar (o último registrado tem prioridade) ----------------------------------------------
    BackHandler(enabled = tab != 0) { tab = 0 }
    BackHandler(enabled = showSettings) { showSettings = false }
    BackHandler(enabled = open != null) { music.closeList() }
    BackHandler(enabled = nowPlaying) { nowPlaying = false }

    Box(Modifier.fillMaxSize()) {
        AppBackground(vm, ui.settings.look)
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f)) {
                val o = open
                when {
                    showSettings -> SettingsScreen(vm, ui, actions, music, { previewIntro = true }, { showSettings = false })
                    o != null -> PlaylistDetailScreen(music, musicActions, o) { music.closeList() }
                    else -> Crossfade(tab, animationSpec = tween(160), label = "tab") { t ->
                        when (t) {
                            0 -> MusicHomeScreen(music, musicActions, ui.liveOn, { showSettings = true }, { tab = 3 })
                            1 -> SearchScreen(music, musicActions)
                            2 -> LibraryScreen(music, musicActions)
                            else -> PadsTab(vm, ui, gridState, actions) { editing = it }
                        }
                    }
                }
            }
            if (player.track != null) MiniPlayer(music) { nowPlaying = true }
            BottomNav(tab) { tab = it; showSettings = false; music.closeList() }
        }

        AnimatedVisibility(
            visible = nowPlaying,
            enter = slideInVertically(tween(320)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(260)) { it } + fadeOut(tween(200))
        ) { NowPlayingScreen(music, vm, ui, musicActions) { nowPlaying = false } }

        editing?.let { EditorDialog(vm, it) { editing = null } }
        if (ui.recordedFile != null) AssignDialog(ui, vm)
        if (ui.liveWarning) LiveWarningDialog(vm)

        addToPlaylistFor?.let { t ->
            AddToPlaylistDialog(
                t, lib.playlists,
                onPick = { id -> MusicLibrary.addToPlaylist(id, t); MusicEvents.emit("Adicionada à playlist"); addToPlaylistFor = null },
                onCreate = { name -> val id = MusicLibrary.createPlaylist(name); MusicLibrary.addToPlaylist(id, t); MusicEvents.emit("Playlist criada"); addToPlaylistFor = null },
                onDismiss = { addToPlaylistFor = null }
            )
        }
        sendToPadFor?.let { t ->
            PadPickerDialog(
                t, ui.pads.take(ui.settings.gridSize),
                onPick = { padId ->
                    val f = music.downloadedFile(t.id)
                    if (f != null) vm.sendFileToPad(padId, f, t.title) else MusicEvents.emit("Baixe a faixa primeiro.")
                    sendToPadFor = null
                },
                onDismiss = { sendToPadFor = null }
            )
        }
        if (previewIntro) Box(Modifier.fillMaxSize()) {
            SplashScreen(ui.settings.introStyle, onStart = { vm.playIntroSound() }, onFinished = { previewIntro = false })
        }
    }
}

/** Fundo em camadas: gradiente do preset -> wallpaper (Crop) -> escurecimento ajustável -> faixas de proteção -> partículas. */
@Composable
private fun AppBackground(vm: MainViewModel, look: LookSettings) {
    val pal = LocalPalette.current
    val wall by vm.wallpaper.collectAsState()
    val brush = remember(pal.bg, pal.bg2) { Brush.verticalGradient(0f to pal.bg2, 0.4f to pal.bg, 1f to pal.bg) }
    Box(Modifier.fillMaxSize().background(brush))
    val bmp = wall
    if (bmp != null && look.wallpaper != null) {
        val img = remember(bmp) { bmp.asImageBitmap() }
        Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = look.dim)))
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.22f to Color.Transparent, 0.78f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f))
            )
        )
    }
    if (look.particles) ParticleField(Modifier.fillMaxSize())
}

@Composable
private fun BottomNav(selected: Int, onSelect: (Int) -> Unit) {
    val pal = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().background(pal.surface.copy(alpha = 0.97f)).padding(top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavItems.forEachIndexed { i, item ->
            val sel = i == selected
            Column(
                Modifier.weight(1f).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.width(60.dp).height(30.dp).clip(RoundedCornerShape(15.dp))
                        .background(if (sel) pal.primary.copy(alpha = 0.22f) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) { Ico(item.icon, 22.dp, alpha = if (sel) 1f else 0.55f) }
                Spacer(Modifier.height(2.dp))
                Text(item.label, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) pal.primary else pal.muted, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssignDialog(ui: UiState, vm: MainViewModel) {
    AlertDialog(
        onDismissRequest = vm::discardRecording,
        title = { Text("Atribuir gravação a qual pad?") },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ui.pads.take(ui.settings.gridSize).forEach { p ->
                    FilterChip(selected = p.isEmpty, onClick = { vm.assignRecording(p.id) }, label = { Text("${p.id + 1}") })
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = vm::discardRecording) { Text("Descartar") } }
    )
}
