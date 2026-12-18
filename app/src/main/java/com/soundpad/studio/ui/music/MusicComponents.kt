package com.soundpad.studio.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.soundpad.studio.R
import com.soundpad.studio.music.DlStatus
import com.soundpad.studio.music.DownloadState
import com.soundpad.studio.music.SearchItem
import com.soundpad.studio.music.Track
import com.soundpad.studio.ui.components.Ico
import com.soundpad.studio.ui.theme.LocalPalette

/** Todas as ações possíveis sobre uma faixa, criadas uma única vez no shell (evita recomposição). */
@Immutable
class MusicActions(
    val playList: (List<Track>, Int) -> Unit,
    val playNext: (Track) -> Unit,
    val enqueue: (Track) -> Unit,
    val toggleFavorite: (Track) -> Unit,
    val download: (Track) -> Unit,
    val cancelDownload: (String) -> Unit,
    val addToPlaylist: (Track) -> Unit,
    val sendToPad: (Track) -> Unit,
    val exportDownload: (Track) -> Unit,
    val deleteDownload: (String) -> Unit,
    val openPlaylist: (SearchItem.PlaylistItem) -> Unit,
    val openArtist: (String) -> Unit
)

fun fmtSec(sec: Long): String {
    val h = sec / 3600; val m = (sec % 3600) / 60; val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/** Capa (miniatura remota com cache do Coil). Recorta no centro; fundo neutro enquanto carrega. */
@Composable
fun Cover(url: String?, modifier: Modifier, corner: Dp = 10.dp) {
    val pal = LocalPalette.current
    Box(modifier.clip(RoundedCornerShape(corner)).background(pal.card), contentAlignment = Alignment.Center) {
        if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Ico(R.drawable.ic_file_music, 26.dp, alpha = 0.6f)
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontSize = 20.sp, fontWeight = FontWeight.Black, color = LocalPalette.current.onBg)
}

/** Linha de faixa: capa, título/artista·duração, progresso de download e menu de ações. */
@Composable
fun TrackRow(
    track: Track,
    current: Boolean,
    playing: Boolean,
    favorite: Boolean,
    downloaded: Boolean,
    dl: DownloadState?,
    actions: MusicActions,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null
) {
    val pal = LocalPalette.current
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            Cover(track.thumb, Modifier.size(52.dp))
            if (current) Box(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                Text(if (playing) "▶" else "❚❚", color = pal.primary, fontSize = 14.sp, fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (current) pal.primary else pal.onBg,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            val dur = if (track.durationSec > 0) " · ${fmtSec(track.durationSec)}" else ""
            Text((if (downloaded) "↓ " else "") + track.artist + dur, fontSize = 12.sp, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (dl != null) {
            Box(Modifier.size(40.dp).clip(CircleShape).clickable { actions.cancelDownload(track.id) }, contentAlignment = Alignment.Center) {
                when {
                    dl.status == DlStatus.ERROR -> Text("!", color = pal.accent, fontWeight = FontWeight.Black)
                    dl.progress <= 0f -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = pal.primary)
                    else -> CircularProgressIndicator(progress = { dl.progress }, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = pal.primary)
                }
            }
        } else if (favorite) {
            Text("♥", color = pal.accent, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 6.dp))
        }
        Box(Modifier.size(40.dp).clip(CircleShape).clickable { menu = true }, contentAlignment = Alignment.Center) {
            Text("⋮", fontSize = 22.sp, color = pal.muted, fontWeight = FontWeight.Bold)
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Tocar a seguir") }, onClick = { menu = false; actions.playNext(track) })
                DropdownMenuItem(text = { Text("Adicionar à fila") }, onClick = { menu = false; actions.enqueue(track) })
                DropdownMenuItem(text = { Text(if (favorite) "Remover dos favoritos" else "Favoritar") }, onClick = { menu = false; actions.toggleFavorite(track) })
                DropdownMenuItem(text = { Text("Adicionar à playlist") }, onClick = { menu = false; actions.addToPlaylist(track) })
                if (downloaded) {
                    DropdownMenuItem(text = { Text("Enviar para um Pad") }, onClick = { menu = false; actions.sendToPad(track) })
                    DropdownMenuItem(text = { Text("Salvar em Músicas") }, onClick = { menu = false; actions.exportDownload(track) })
                    DropdownMenuItem(text = { Text("Excluir download") }, onClick = { menu = false; actions.deleteDownload(track.id) })
                } else if (dl != null) {
                    DropdownMenuItem(text = { Text("Cancelar download") }, onClick = { menu = false; actions.cancelDownload(track.id) })
                } else {
                    DropdownMenuItem(text = { Text("Baixar") }, onClick = { menu = false; actions.download(track) })
                }
                if (onRemove != null) DropdownMenuItem(text = { Text("Remover da lista") }, onClick = { menu = false; onRemove() })
            }
        }
    }
}

/** Cartão quadrado para as fileiras horizontais da tela Início. */
@Composable
fun TrackCard(track: Track, current: Boolean, onClick: () -> Unit) {
    val pal = LocalPalette.current
    Column(Modifier.width(140.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Cover(track.thumb, Modifier.size(140.dp), 14.dp)
        Text(track.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (current) pal.primary else pal.onBg, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(track.artist, fontSize = 11.sp, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Linha genérica (playlist / artista nos resultados de busca). */
@Composable
fun ListRow(thumb: String?, title: String, subtitle: String, round: Boolean, onClick: () -> Unit) {
    val pal = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Cover(thumb, Modifier.size(52.dp), if (round) 26.dp else 10.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = pal.onBg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 12.sp, color = pal.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("›", fontSize = 22.sp, color = pal.muted)
    }
}

/** Escolha de playlist local para adicionar uma faixa (ou criar uma nova na hora). */
@Composable
fun AddToPlaylistDialog(
    track: Track, playlists: List<com.soundpad.studio.music.Playlist>,
    onPick: (String) -> Unit, onCreate: (String) -> Unit, onDismiss: () -> Unit
) {
    var creating by remember { mutableStateOf(false) }
    if (creating) {
        com.soundpad.studio.ui.main.NameDialog("Nova playlist", "", { creating = false }) { onCreate(it); creating = false }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar à playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(track.title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                playlists.forEach { p ->
                    TextButton({ onPick(p.id) }, Modifier.fillMaxWidth()) { Text("${p.name}  (${p.tracks.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                TextButton({ creating = true }, Modifier.fillMaxWidth()) { Text("+ Nova playlist") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } }
    )
}

/** Escolha do pad de destino para uma música baixada. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PadPickerDialog(track: Track, pads: List<com.soundpad.studio.data.PadConfig>, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enviar para qual pad?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("“${track.title}” será copiada para o pad (até 5 min). Depois use Editar para cortar o trecho.", fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pads.forEach { p -> FilterChip(selected = p.isEmpty, onClick = { onPick(p.id) }, label = { Text("${p.id + 1}") }) }
                }
                Text("Pads destacados estão vazios; os demais serão substituídos.", fontSize = 11.sp)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } }
    )
}
