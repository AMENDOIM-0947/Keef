package com.soundpad.studio.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.music.Track
import com.soundpad.studio.ui.components.IconTap
import com.soundpad.studio.ui.main.LiveRed
import com.soundpad.studio.ui.theme.LocalPalette
import java.util.Calendar

/** Aba "Início": saudação, recentes, favoritos e seções por gênero carregadas sob demanda (só quando aparecem na tela). */
@Composable
fun MusicHomeScreen(music: MusicViewModel, actions: MusicActions, liveOn: Boolean, onOpenSettings: () -> Unit, onOpenLive: () -> Unit) {
    val lib by music.library.collectAsState()
    val sections by music.home.collectAsState()
    val player by music.player.state.collectAsState()
    val currentId = player.track?.id

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "header") { HomeTop(liveOn, onOpenSettings, onOpenLive) }
        if (lib.history.isNotEmpty()) item(key = "history") {
            TracksRow("Ouvidas recentemente", lib.history.take(15), currentId) { i -> actions.playList(lib.history.take(15), i) }
        }
        if (lib.favorites.isNotEmpty()) item(key = "favorites") {
            TracksRow("Seus favoritos", lib.favorites.take(15), currentId) { i -> actions.playList(lib.favorites.take(15), i) }
        }
        itemsIndexed(sections, key = { _, s -> s.title }) { i, s ->
            LaunchedEffect(s.title) { music.ensureSection(i) }   // só dispara quando o item entra na tela
            val tracks = s.tracks
            when {
                tracks == null -> LoadingRow(s.title)
                s.failed -> FailedRow(s.title) { music.retrySection(i) }
                else -> TracksRow(s.title, tracks, currentId) { idx -> actions.playList(tracks, idx) }
            }
        }
    }
}

@Composable
private fun HomeTop(liveOn: Boolean, onOpenSettings: () -> Unit, onOpenLive: () -> Unit) {
    val pal = LocalPalette.current
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) { in 5..11 -> "Bom dia"; in 12..17 -> "Boa tarde"; else -> "Boa noite" }
    }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(greeting, fontSize = 28.sp, fontWeight = FontWeight.Black, color = pal.onBg)
            Text("O que vamos ouvir hoje?", fontSize = 13.sp, color = pal.muted)
        }
        if (liveOn) {
            Box(
                Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(LiveRed.copy(alpha = 0.25f)).clickable(onClick = onOpenLive).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) { Text("● AO VIVO", color = LiveRed, fontWeight = FontWeight.Black, fontSize = 11.sp) }
            Spacer(Modifier.width(8.dp))
        }
        IconTap(R.drawable.ic_settings, "Ajustes", onOpenSettings, iconSize = 22.dp, box = 42.dp)
    }
}

@Composable
private fun TracksRow(title: String, tracks: List<Track>, currentId: String?, onPlay: (Int) -> Unit) {
    Column(Modifier.padding(bottom = 8.dp)) {
        SectionHeader(title)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(tracks, key = { _, t -> t.id }) { i, t -> TrackCard(t, t.id == currentId) { onPlay(i) } }
        }
    }
}

@Composable
private fun LoadingRow(title: String) {
    val pal = LocalPalette.current
    Column(Modifier.padding(bottom = 8.dp)) {
        SectionHeader(title)
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) { Box(Modifier.size(140.dp).clip(RoundedCornerShape(14.dp)).background(pal.card.copy(alpha = 0.6f))) }
        }
    }
}

@Composable
private fun FailedRow(title: String, onRetry: () -> Unit) {
    val pal = LocalPalette.current
    Column(Modifier.padding(bottom = 8.dp)) {
        SectionHeader(title)
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Não foi possível carregar.", fontSize = 12.sp, color = pal.muted, modifier = Modifier.weight(1f))
            TextButton(onRetry) { Text("Tentar de novo") }
        }
    }
}
