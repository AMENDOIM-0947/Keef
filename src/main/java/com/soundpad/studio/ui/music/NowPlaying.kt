package com.soundpad.studio.ui.music

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.soundpad.studio.R
import com.soundpad.studio.music.DlStatus
import com.soundpad.studio.music.MusicLibrary
import com.soundpad.studio.ui.components.Ico
import com.soundpad.studio.ui.components.IconTap
import com.soundpad.studio.ui.main.LabeledSlider
import com.soundpad.studio.ui.main.MainViewModel
import com.soundpad.studio.ui.main.SectionTitle
import com.soundpad.studio.ui.main.ToggleRow
import com.soundpad.studio.ui.main.UiState
import com.soundpad.studio.ui.theme.LocalPalette
import kotlin.math.roundToInt

private fun fmtMs(ms: Long) = fmtSec((ms / 1000).coerceAtLeast(0))

/** Mini-player fixo acima da navegação (estilo Spotify). A barra fina lê a posição só na fase de desenho. */
@Composable
fun MiniPlayer(music: MusicViewModel, onExpand: () -> Unit) {
    val pal = LocalPalette.current
    val st by music.player.state.collectAsState()
    val pos = music.player.position.collectAsState()
    val track = st.track ?: return
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clip(RoundedCornerShape(16.dp))
            .background(pal.card.copy(alpha = 0.97f)).clickable(onClick = onExpand)
    ) {
        Row(Modifier.padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(track.thumb, Modifier.size(44.dp), 8.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(track.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.onBg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (st.buffering) "Carregando…" else track.artist, fontSize = 11.sp, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconTap(if (st.isPlaying) R.drawable.ic_pause else R.drawable.ic_play, if (st.isPlaying) "Pausar" else "Tocar",
                { music.player.togglePlay() }, iconSize = 22.dp, box = 42.dp)
            Spacer(Modifier.width(6.dp))
            IconTap(R.drawable.ic_ff, "Próxima", { music.player.next() }, iconSize = 20.dp, box = 40.dp)
        }
        val dur = st.durationMs.coerceAtLeast(1L)
        Canvas(Modifier.fillMaxWidth().height(2.dp)) {
            val f = (pos.value.toFloat() / dur).coerceIn(0f, 1f)
            drawRect(pal.primary.copy(alpha = 0.2f))
            drawRect(pal.primary, size = Size(size.width * f, size.height))
        }
    }
}

@Composable
private fun SeekBar(music: MusicViewModel, durationMs: Long) {
    val pal = LocalPalette.current
    val pos by music.player.position.collectAsState()
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val dur = durationMs.coerceAtLeast(1L)
    val value = if (dragging) dragValue else (pos.toFloat() / dur).coerceIn(0f, 1f)
    Column {
        Slider(
            value = value,
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = { music.player.seekTo((dragValue * dur).toLong()); dragging = false }
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text(fmtMs(if (dragging) (dragValue * dur).toLong() else pos), fontSize = 11.sp, color = pal.muted)
            Spacer(Modifier.weight(1f))
            Text(fmtMs(dur), fontSize = 11.sp, color = pal.muted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    music: MusicViewModel, vm: MainViewModel, ui: UiState, actions: MusicActions, onClose: () -> Unit
) {
    val pal = LocalPalette.current
    val st by music.player.state.collectAsState()
    val lib by music.library.collectAsState()
    val dls by music.downloads.collectAsState()
    var sheet by remember { mutableStateOf<String?>(null) } // "queue" | "eq" | "details"
    val track = st.track

    Box(Modifier.fillMaxSize().background(pal.bg)) {
        if (track?.thumb != null) {
            AsyncImage(track.thumb, null, Modifier.fillMaxSize().alpha(0.28f), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, pal.bg.copy(alpha = 0.85f), pal.bg))))

        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Text("⌄", fontSize = 30.sp, color = pal.onBg, fontWeight = FontWeight.Bold)
                }
                Text("Tocando agora", Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = pal.onBg)
                if (track != null) {
                    val fav = lib.favorites.any { it.id == track.id }
                    IconTap(R.drawable.ic_heart, "Favoritar", { actions.toggleFavorite(track) }, highlight = if (fav) pal.accent else null, iconSize = 22.dp, box = 44.dp)
                } else Spacer(Modifier.size(44.dp))
            }

            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                val side = minOf(maxWidth, maxHeight)
                Cover(track?.thumb, Modifier.size(side), 24.dp)
            }

            Text(track?.title ?: "—", fontSize = 22.sp, fontWeight = FontWeight.Black, color = pal.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(track?.artist.orEmpty(), fontSize = 14.sp, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            SeekBar(music, st.durationMs)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconTap(R.drawable.ic_shuffle, "Aleatório", { music.player.toggleShuffle() }, highlight = if (st.shuffle) pal.primary else null, iconSize = 22.dp)
                IconTap(R.drawable.ic_rew, "Anterior", { music.player.previous() }, iconSize = 26.dp, box = 52.dp)
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(pal.primary.copy(alpha = 0.22f)).border(2.dp, pal.primary, CircleShape)
                        .clickable { music.player.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    if (st.buffering) CircularProgressIndicator(Modifier.size(64.dp), strokeWidth = 2.dp, color = pal.primary)
                    Ico(if (st.isPlaying) R.drawable.ic_pause else R.drawable.ic_play, 34.dp)
                }
                IconTap(R.drawable.ic_ff, "Próxima", { music.player.next() }, iconSize = 26.dp, box = 52.dp)
                Box(contentAlignment = Alignment.Center) {
                    IconTap(R.drawable.ic_repeat, "Repetir", { music.player.cycleRepeat() },
                        highlight = if (st.repeat != Player.REPEAT_MODE_OFF) pal.primary else null, iconSize = 22.dp)
                    if (st.repeat == Player.REPEAT_MODE_ONE) Text("1", Modifier.align(Alignment.BottomEnd).padding(4.dp), fontSize = 10.sp, fontWeight = FontWeight.Black, color = pal.primary)
                }
            }

            Spacer(Modifier.height(14.dp))
            val downloaded = track?.let { lib.downloads.any { d -> d.track.id == it.id } } == true
            val dl = track?.let { dls[it.id] }
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                ActionItem(R.drawable.ic_layers, "Fila (${st.queueSize})") { sheet = "queue" }
                ActionItem(R.drawable.ic_eq, "EQ e mixer") { sheet = "eq" }
                ActionItem(R.drawable.ic_file_play, "Detalhes") { sheet = "details" }
                ActionItem(R.drawable.ic_down, when { downloaded -> "Enviar p/ Pad"; dl != null && dl.status != DlStatus.ERROR -> "Baixando"; else -> "Baixar" }) {
                    if (track != null) when {
                        downloaded -> actions.sendToPad(track)   // atalho: faixa baixada -> enviar para um Pad
                        dl != null && dl.status != DlStatus.ERROR -> actions.cancelDownload(track.id)
                        else -> actions.download(track)
                    }
                }
            }
        }
    }

    if (sheet != null) {
        ModalBottomSheet(
            onDismissRequest = { sheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = pal.surface
        ) {
            when (sheet) {
                "queue" -> QueueSheet(music)
                "eq" -> EqMixerSheet(music, vm, ui)
                else -> DetailsSheet(music, track?.id, track?.title.orEmpty(), track?.artist.orEmpty())
            }
        }
    }
}

@Composable
private fun ActionItem(icon: Int, label: String, onClick: () -> Unit) {
    val pal = LocalPalette.current
    Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Ico(icon, 24.dp)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, color = pal.muted, maxLines = 1)
    }
}

@Composable
private fun QueueSheet(music: MusicViewModel) {
    val pal = LocalPalette.current
    val queue by music.player.queue.collectAsState()
    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Fila de reprodução", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Black, color = pal.onBg)
            TextButton({ music.player.stop() }) { Text("Limpar") }
        }
        if (queue.isEmpty()) Text("A fila está vazia.", Modifier.padding(20.dp), color = pal.muted)
        LazyColumn(Modifier.heightIn(max = 460.dp)) {
            itemsIndexed(queue, key = { i, q -> "${q.track.id}#$i" }) { i, q ->
                Row(Modifier.fillMaxWidth().clickable { music.player.skipTo(i) }.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Cover(q.track.thumb, Modifier.size(44.dp), 8.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(q.track.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (q.current) pal.primary else pal.onBg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(q.track.artist, fontSize = 11.sp, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("↑", Modifier.clickable { music.player.move(i, i - 1) }.padding(10.dp), fontSize = 18.sp, color = pal.muted)
                    Text("↓", Modifier.clickable { music.player.move(i, i + 1) }.padding(10.dp), fontSize = 18.sp, color = pal.muted)
                    Text("✕", Modifier.clickable { music.player.removeAt(i) }.padding(10.dp), fontSize = 16.sp, color = pal.accent)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EqMixerSheet(music: MusicViewModel, vm: MainViewModel, ui: UiState) {
    val lib by music.library.collectAsState()
    val prefs = lib.prefs
    val s = ui.settings
    var vol by remember { mutableFloatStateOf(music.player.volume) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("EQ e mixer da música", fontSize = 18.sp, fontWeight = FontWeight.Black, color = LocalPalette.current.onBg)
        LabeledSlider("Volume da música", vol, 0f..1f, "${(vol * 100).roundToInt()}%") { vol = it; music.player.setUserVolume(it) }
        ToggleRow("Reprodução automática (recomendadas)", prefs.autoplay) { v -> music.editPrefs { it.copy(autoplay = v) } }

        SectionTitle("Equalizador (o mesmo dos pads)")
        ToggleRow("Aplicar o EQ do app à música", prefs.useEq) { v -> music.editPrefs { it.copy(useEq = v) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ui.profiles.forEach { p -> FilterChip(s.activeEq == p.id, { vm.selectProfile(p.id) }, label = { Text(p.name) }) }
        }
        com.soundpad.studio.data.EqPresets.bandsHz.forEachIndexed { i, hz ->
            val g = s.eqGains.getOrElse(i) { 0f }
            LabeledSlider(if (hz >= 1000) "${hz / 1000f} kHz" else "$hz Hz", g, -12f..12f, "%+.1f dB".format(g)) { vm.setBand(i, it) }
        }

        SectionTitle("Mixer: prioridade para a voz e os pads")
        ToggleRow("Reduzir a música com a voz ao vivo ligada", prefs.duckLive) { v -> music.editPrefs { it.copy(duckLive = v) } }
        ToggleRow("Reduzir a música quando um pad tocar", prefs.duckPads) { v -> music.editPrefs { it.copy(duckPads = v) } }
        LabeledSlider("Volume durante a redução", prefs.duckLevel, 0f..1f, "${(prefs.duckLevel * 100).roundToInt()}%") { v -> music.editPrefs { it.copy(duckLevel = v) } }
    }
}

@Composable
private fun DetailsSheet(music: MusicViewModel, id: String?, title: String, artist: String) {
    val pal = LocalPalette.current
    val description by produceState<String?>(null, id) { value = if (id != null) music.description(id) else "" }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Black, color = pal.onBg)
        Text(artist, fontSize = 13.sp, color = pal.muted)
        Text("Descrição / letra (quando o vídeo traz)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.accent)
        when (val d = description) {
            null -> CircularProgressIndicator(Modifier.size(24.dp), color = pal.primary)
            else -> Text(d.ifBlank { "Sem descrição disponível." }, fontSize = 13.sp, color = pal.onBg)
        }
    }
}
