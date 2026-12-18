package com.soundpad.studio.ui.main

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.data.AppFont
import com.soundpad.studio.ui.theme.LocalPalette
import com.soundpad.studio.ui.theme.VisualPreset
import com.soundpad.studio.ui.theme.VisualPresets
import com.soundpad.studio.ui.theme.fontFamilyFor
import kotlin.math.roundToInt

// ---------------------------------------------------------------- Estilo (presets prontos)

@Composable
fun PresetGrid(selectedId: String, onSelect: (String) -> Unit) {
    VisualPresets.all.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { p -> PresetCard(p, p.id == selectedId, Modifier.weight(1f)) { onSelect(p.id) } }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun PresetCard(p: VisualPreset, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.height(92.dp).clip(shape).background(Brush.verticalGradient(listOf(p.bg2, p.bg)))
            .border(if (selected) 2.dp else 1.dp, if (selected) p.primary else Color.White.copy(alpha = 0.12f), shape)
            .clickable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(p.primary, p.secondary, p.accent).forEach { Box(Modifier.size(16.dp).clip(CircleShape).background(it)) }
            Spacer(Modifier.weight(1f))
            if (selected) Text("✓", color = p.primary, fontWeight = FontWeight.Black, fontSize = 16.sp)
        }
        Text(p.name, color = p.onBg, fontWeight = FontWeight.Black, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
fun StylePage(vm: MainViewModel, ui: UiState) {
    val look = ui.settings.look
    SectionTitle("Visuais prontos — toque para aplicar")
    PresetGrid(look.preset) { vm.setPreset(it) }
    SettingCard {
        ToggleRow("Partículas animadas", look.particles) { v -> vm.editLook { it.copy(particles = v) } }
        Text("Aplicar um visual pronto restaura as cores do preset; ajuste depois em Cores.", fontSize = 11.sp, color = LocalPalette.current.muted)
    }
}

// ---------------------------------------------------------------- Cores

private val QuickColors = listOf(
    0xFF00E5FF, 0xFF2F9BFF, 0xFF5C7CFF, 0xFF8F4DFF, 0xFFB400FF, 0xFFFF2BD6, 0xFFFF5CA8,
    0xFFFF3D57, 0xFFFF7A45, 0xFFFFC857, 0xFF9BF00B, 0xFF1ED760, 0xFF2EF2C0, 0xFFFFFFFF
)

@Composable
private fun ColorRow(label: String, stored: Long, effective: Color, onChange: (Long) -> Unit) {
    val pal = LocalPalette.current
    var open by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(effective).border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape))
            Spacer(Modifier.width(10.dp))
            Text(label, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (stored != 0L) TextButton({ onChange(0L) }) { Text("Padrão") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickColors.forEach { v ->
                val sel = stored == (v and 0xFFFFFFFFL)
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(Color(v))
                        .border(if (sel) 3.dp else 1.dp, if (sel) pal.onBg else Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable { onChange(v and 0xFFFFFFFFL) }
                )
            }
            Box(
                Modifier.size(32.dp).clip(CircleShape).border(1.dp, pal.onBg, CircleShape).clickable { open = true },
                contentAlignment = Alignment.Center
            ) { Text("+", fontWeight = FontWeight.Black, fontSize = 16.sp) }
        }
    }
    if (open) ColorPickDialog(effective, { open = false }) { onChange(it); open = false }
}

@Composable
fun ColorsPage(vm: MainViewModel, ui: UiState) {
    val look = ui.settings.look
    val pal = LocalPalette.current
    // prévia ao vivo
    SettingCard {
        SectionTitle("Prévia")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xE60B0B14))
                    .border(2.dp, pal.pads[0], RoundedCornerShape(14.dp))
            )
            Box(Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(pal.primary).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text("Botão", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
            Box(Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(pal.secondary.copy(alpha = 0.3f)).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text("Chip", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
    SettingCard {
        ColorRow("Fundo", look.bg, pal.bg) { v -> vm.editLook { it.copy(bg = v) } }
        ColorRow("Superfície (cartões)", look.surface, pal.surface) { v -> vm.editLook { it.copy(surface = v) } }
        ColorRow("Destaque / botões", look.primary, pal.primary) { v -> vm.editLook { it.copy(primary = v) } }
        ColorRow("Cor secundária", look.secondary, pal.secondary) { v -> vm.editLook { it.copy(secondary = v) } }
        ColorRow("Cor extra (avisos, detalhes)", look.accent, pal.accent) { v -> vm.editLook { it.copy(accent = v) } }
        ColorRow("Bordas dos pads (todos)", look.padColor, pal.pads[0]) { v -> vm.editLook { it.copy(padColor = v) } }
    }
    OutlinedButton(vm::resetColors) { Text("Restaurar cores do preset") }
    Text("A cor de cada pad individual continua editável no editor do pad (segure o pad > Editar).", fontSize = 11.sp, color = pal.muted)
}

// ---------------------------------------------------------------- Wallpaper

@Composable
fun WallpaperPage(vm: MainViewModel, ui: UiState, actions: UiActions) {
    val look = ui.settings.look
    val pal = LocalPalette.current
    val wall by vm.wallpaper.collectAsState()
    val thumb = remember(wall) { wall?.asImageBitmap() }
    SettingCard {
        SectionTitle("Foto de fundo")
        Box(Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(18.dp)).background(pal.bg), contentAlignment = Alignment.Center) {
            if (thumb != null) {
                Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = look.dim)))
            } else Text("Sem wallpaper", color = pal.muted, fontSize = 13.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(actions.pickWallpaper) { Text("Escolher foto") }
            OutlinedButton(vm::clearWallpaper, enabled = look.wallpaper != null) { Text("Remover") }
        }
        LabeledSlider("Escurecer o fundo (legibilidade)", look.dim, 0f..0.9f, "${(look.dim * 100).roundToInt()}%") { v -> vm.editLook { it.copy(dim = v) } }
        Text("A foto é reduzida e salva no app. Aumente o escurecimento se textos e ícones ficarem difíceis de ler.", fontSize = 11.sp, color = pal.muted)
    }
    SectionTitle("Fundos prontos")
    PresetGrid(look.preset) { vm.setPreset(it) }
}

// ---------------------------------------------------------------- Fontes

@Composable
private fun FontCard(label: String, family: FontFamily, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val pal = LocalPalette.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape).background(if (selected) pal.primary.copy(alpha = 0.2f) else pal.card.copy(alpha = 0.88f))
            .border(if (selected) 2.dp else 1.dp, if (selected) pal.primary else Color.White.copy(alpha = 0.1f), shape)
            .clickable(onClick = onClick).padding(14.dp)
    ) {
        Text("Aa Pad 123", fontFamily = family, fontSize = 22.sp, color = pal.onBg, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, color = if (selected) pal.primary else pal.muted, maxLines = 1)
    }
}

@Composable
fun FontPage(vm: MainViewModel, ui: UiState, actions: UiActions) {
    val s = ui.settings
    val pal = LocalPalette.current
    val custom by vm.customFont.collectAsState()
    val presets = remember { AppFont.entries.filter { it != AppFont.CUSTOM } }
    val families = remember { presets.associateWith { fontFamilyFor(it, null) } }
    SectionTitle("Fontes prontas")
    presets.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { f -> FontCard(f.label, families.getValue(f), s.font == f, Modifier.weight(1f)) { vm.setFont(f) } }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    SectionTitle("Importar fonte baixada do navegador")
    SettingCard {
        Text("Baixe um arquivo .ttf ou .otf pelo navegador e escolha-o na pasta Downloads. A fonte fica salva no app.", fontSize = 12.sp, color = pal.muted)
        Button(actions.pickFont) { Text("Escolher arquivo de fonte") }
        val tf = custom
        if (tf != null && s.look.customFontPath != null) {
            val fam = remember(tf) { fontFamilyFor(AppFont.CUSTOM, tf) }
            FontCard(s.look.customFontName.ifBlank { "Minha fonte" }, fam, s.font == AppFont.CUSTOM, Modifier.fillMaxWidth()) { vm.setFont(AppFont.CUSTOM) }
        }
    }
}
