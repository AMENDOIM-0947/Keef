package com.soundpad.studio.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.data.IntroStyle
import com.soundpad.studio.ui.components.Ico
import com.soundpad.studio.ui.music.MusicViewModel
import com.soundpad.studio.music.MusicLibrary
import com.soundpad.studio.ui.theme.LocalPalette
import kotlin.math.roundToInt

/** Aba "Ajustes": hub de cartões (estilo console) que abre páginas internas; o botão Voltar fecha a página. */
@Composable
fun SettingsScreen(vm: MainViewModel, ui: UiState, actions: UiActions, music: MusicViewModel, onPreviewIntro: () -> Unit, onClose: () -> Unit) {
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = page != null) { page = null }
    when (page) {
        null -> SettingsHub(onClose) { page = it }
        "style" -> PageScaffold("Estilo e visuais", { page = null }) { StylePage(vm, ui) }
        "colors" -> PageScaffold("Cores", { page = null }) { ColorsPage(vm, ui) }
        "wallpaper" -> PageScaffold("Wallpaper", { page = null }) { WallpaperPage(vm, ui, actions) }
        "fonts" -> PageScaffold("Fontes", { page = null }) { FontPage(vm, ui, actions) }
        "music" -> PageScaffold("Música e introdução", { page = null }) { MusicIntroPage(vm, ui, onPreviewIntro) }
        "ytmusic" -> PageScaffold("Música online", { page = null }) { OnlineMusicPage(music) }
        else -> PageScaffold("Mesa e desempenho", { page = null }) { TablePage(vm, ui) }
    }
}

@Composable
private fun SettingsHub(onClose: () -> Unit, onOpen: (String) -> Unit) {
    val pal = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(start = 12.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f)).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Text("←", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = pal.onBg)
            }
            ScreenTitle("Ajustes", "Personalize o app do seu jeito")
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("Estilo", "Visuais prontos e partículas", R.drawable.ic_wand, null, pal.primary, Modifier.weight(1f)) { onOpen("style") }
                HubTile("Cores", "Fundo, destaque, bordas dos pads", R.drawable.ic_palette, null, pal.accent, Modifier.weight(1f)) { onOpen("colors") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("Wallpaper", "Foto da galeria como fundo", R.drawable.ic_layers, null, pal.secondary, Modifier.weight(1f)) { onOpen("wallpaper") }
                HubTile("Fontes", "Prontas ou importe .ttf/.otf", null, "Aa", pal.primary, Modifier.weight(1f)) { onOpen("fonts") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("Música e intro", "Fundo, jingle e 3 introduções", R.drawable.ic_headphones, null, pal.accent, Modifier.weight(1f)) { onOpen("music") }
                HubTile("Mesa", "Pads, volume e desempenho", R.drawable.ic_mixer, null, pal.secondary, Modifier.weight(1f)) { onOpen("table") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile("Música online", "YouTube, downloads e mixer", R.drawable.ic_file_music, null, pal.primary, Modifier.weight(1f)) { onOpen("ytmusic") }
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HubTile(title: String, subtitle: String, icon: Int?, glyph: String?, color: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    val pal = LocalPalette.current
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.height(136.dp).clip(shape)
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.34f), pal.card.copy(alpha = 0.92f))))
            .border(1.dp, color.copy(alpha = 0.35f), shape).clickable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(color.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
            if (icon != null) Ico(icon, 26.dp) else Text(glyph.orEmpty(), fontSize = 20.sp, fontWeight = FontWeight.Black, color = pal.onBg)
        }
        Column {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Black, color = pal.onBg, maxLines = 1)
            Text(subtitle, fontSize = 11.sp, color = pal.muted, maxLines = 2)
        }
    }
}

@Composable
private fun MusicIntroPage(vm: MainViewModel, ui: UiState, onPreviewIntro: () -> Unit) {
    val s = ui.settings
    SettingCard {
        SectionTitle("Música de fundo")
        ToggleRow("Tocar música de fundo", s.musicEnabled) { vm.setMusicEnabled(it) }
        LabeledSlider("Volume da música", s.musicVolume, 0f..1f, "${(s.musicVolume * 100).roundToInt()}%") { vm.setMusicVolume(it) }
        Text("A música abaixa sozinha enquanto a voz ao vivo está ligada e não interfere nos pads.", fontSize = 11.sp, color = LocalPalette.current.muted)
    }
    SettingCard {
        SectionTitle("Introdução ao abrir o app")
        IntroStyle.entries.forEach { st ->
            Row(Modifier.fillMaxWidth().clickable { vm.setIntro(st) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(s.introStyle == st, { vm.setIntro(st) })
                Column { Text(st.label, fontWeight = FontWeight.Bold); Text(st.desc, fontSize = 11.sp, color = LocalPalette.current.muted) }
            }
        }
        ToggleRow("Som de introdução (jingle)", s.introSound) { v -> vm.edit { it.copy(introSound = v) } }
        OutlinedButton(onPreviewIntro) { Text("Ver prévia da introdução") }
    }
}

@Composable
private fun TablePage(vm: MainViewModel, ui: UiState) {
    val s = ui.settings
    SettingCard {
        SectionTitle("Quantidade de pads")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(8, 12, 16, 20).forEach { n -> FilterChip(s.gridSize == n, { vm.edit { it.copy(gridSize = n) } }, label = { Text("$n") }) }
        }
        LabeledSlider("Volume mestre", s.masterVolume, 0f..1.5f, "${(s.masterVolume * 100).roundToInt()}%") { v -> vm.edit { it.copy(masterVolume = v) } }
    }
    SettingCard {
        SectionTitle("Desempenho")
        ToggleRow("Partículas animadas no fundo", s.look.particles) { v -> vm.editLook { it.copy(particles = v) } }
        Text("Desligue as partículas se quiser economizar bateria em aparelhos mais simples.", fontSize = 11.sp, color = LocalPalette.current.muted)
    }
}

@Composable
private fun OnlineMusicPage(music: MusicViewModel) {
    val pal = LocalPalette.current
    val lib by music.library.collectAsState()
    val prefs = lib.prefs
    SettingCard {
        SectionTitle("Reprodução")
        ToggleRow("Reprodução automática (recomendadas)", prefs.autoplay) { v -> music.editPrefs { it.copy(autoplay = v) } }
        ToggleRow("Aplicar o equalizador do app à música", prefs.useEq) { v -> music.editPrefs { it.copy(useEq = v) } }
    }
    SettingCard {
        SectionTitle("Mixer (prioridade para voz e pads)")
        ToggleRow("Reduzir a música com a voz ao vivo ligada", prefs.duckLive) { v -> music.editPrefs { it.copy(duckLive = v) } }
        ToggleRow("Reduzir a música quando um pad tocar", prefs.duckPads) { v -> music.editPrefs { it.copy(duckPads = v) } }
        LabeledSlider("Volume durante a redução", prefs.duckLevel, 0f..1f, "${(prefs.duckLevel * 100).roundToInt()}%") { v -> music.editPrefs { it.copy(duckLevel = v) } }
    }
    SettingCard {
        SectionTitle("Dados")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ MusicLibrary.clearHistory() }) { Text("Limpar histórico") }
            OutlinedButton({ MusicLibrary.clearQueries() }) { Text("Limpar buscas") }
        }
        Text("Downloads ficam em Android/data/com.soundpad.studio/files/Music (use ⋮ > Salvar em Músicas para copiar para a pasta pública).", fontSize = 11.sp, color = pal.muted)
    }
    Text(
        "A busca e a reprodução usam o NewPipeExtractor (código aberto) para acessar o YouTube sem chave de API. " +
            "Uso pessoal: respeite os direitos autorais e os Termos de Uso do YouTube. O app não é afiliado ao YouTube nem ao Google, " +
            "e a extração pode quebrar quando o YouTube mudar: nesse caso, atualize a versão do NewPipeExtractor.",
        fontSize = 11.sp, color = pal.muted
    )
}
