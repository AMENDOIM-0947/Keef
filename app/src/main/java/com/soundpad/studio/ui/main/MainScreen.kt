package com.soundpad.studio.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.data.AppTheme
import com.soundpad.studio.ui.editor.EditorDialog
import com.soundpad.studio.ui.theme.LocalPalette
import com.soundpad.studio.ui.theme.ParticleField

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(vm: MainViewModel, onPick: (Int) -> Unit, onRecordToggle: () -> Unit, onLiveToggle: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val active by vm.active.collectAsState()
    val pal = LocalPalette.current
    val s = ui.settings
    var editing by remember { mutableStateOf<Int?>(null) }
    var sheet by remember { mutableStateOf(false) }
    var sheetTab by remember { mutableIntStateOf(0) }
    val cols = when (s.gridSize) { 8 -> 2; 12 -> 3; else -> 4 }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(pal.bg, pal.bg2)))) {
        ParticleField(s.theme, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 12.dp)) {
            // Cabeçalho com a logo
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.logo), "Logo", Modifier.size(46.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("SOUNDPAD", color = pal.primary, fontWeight = FontWeight.Black, fontSize = 18.sp, letterSpacing = 2.sp)
                    Text("STUDIO", color = pal.secondary, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 6.sp)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { vm.edit { it.copy(stage = !it.stage) } }) {
                    Image(painterResource(if (s.stage) R.drawable.ic_lock else R.drawable.ic_unlock), "Modo Palco", Modifier.size(30.dp))
                }
                IconButton(onClick = { sheetTab = 0; sheet = true }) { Image(painterResource(R.drawable.ic_settings), "Configurações", Modifier.size(30.dp)) }
            }
            if (s.stage) Text("MODO PALCO — edição travada", color = pal.accent, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))

            // Temas sazonais
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeChip(null, R.drawable.ic_mixer, "Padrão", s.theme == AppTheme.STUDIO, Color(0xFF00E5FF), Modifier.weight(1f)) { vm.setTheme(AppTheme.STUDIO) }
                ThemeChip("🎃", null, "Halloween", s.theme == AppTheme.HALLOWEEN, Color(0xFFFF7A00), Modifier.weight(1f)) { vm.setTheme(AppTheme.HALLOWEEN) }
                ThemeChip("🎄", null, "Natal", s.theme == AppTheme.CHRISTMAS, Color(0xFFFF3B3B), Modifier.weight(1f)) { vm.setTheme(AppTheme.CHRISTMAS) }
                ThemeChip("🎆", null, "Ano Novo", s.theme == AppTheme.NEWYEAR, Color(0xFFFFD700), Modifier.weight(1f)) { vm.setTheme(AppTheme.NEWYEAR) }
            }

            // Controle da música de tema
            AnimatedVisibility(s.theme != AppTheme.STUDIO) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = vm::toggleMusic) {
                        Image(painterResource(if (ui.musicPlaying) R.drawable.ic_pause else R.drawable.ic_play), "Pausar música", Modifier.size(28.dp))
                    }
                    IconButton(onClick = vm::toggleMute) {
                        Image(painterResource(if (s.musicMuted) R.drawable.ic_mute else R.drawable.ic_vol), "Mutar música", Modifier.size(28.dp))
                    }
                    Slider(s.musicVolume, vm::setMusicVolume, Modifier.weight(1f))
                }
            }

            LiveBar(vm, ui, onLiveToggle) { sheetTab = 3; sheet = true }

            LazyVerticalGrid(
                GridCells.Fixed(cols), Modifier.weight(1f),
                contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(ui.pads.take(s.gridSize), key = { it.id }) { pad ->
                    val color = if (pad.color != 0L) Color(pad.color) else pal.pads[pad.id % pal.pads.size]
                    PadView(
                        pad, pad.id + 1, color, pad.id in active, s.stage,
                        onTrigger = { vm.trigger(pad.id) },
                        onEmptyTap = { onPick(pad.id) },
                        onEdit = { editing = pad.id },
                        onSwap = { onPick(pad.id) }
                    )
                }
            }

            // Barra inferior
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(if (s.overlap) R.drawable.ic_layers else R.drawable.ic_scissors,
                    if (s.overlap) "SOBREPOR" else "CORTE", pal.secondary, Modifier.weight(1f)) { vm.edit { it.copy(overlap = !it.overlap) } }
                ActionButton(R.drawable.ic_stop, "STOP ALL", Color(0xFFFF3D57), Modifier.weight(1.3f)) { vm.stopAll() }
                ActionButton(R.drawable.ic_rec, if (ui.recording) "PARAR" else "REC",
                    if (ui.recording) Color(0xFFFF1744) else pal.accent, Modifier.weight(1f), pulse = ui.recording) { onRecordToggle() }
                ActionButton(R.drawable.ic_sliders, "EQ/FX", pal.primary, Modifier.weight(1f)) { sheetTab = 1; sheet = true }
            }
        }

        editing?.let { EditorDialog(vm, it) { editing = null } }
        if (sheet) SettingsSheet(vm, ui, sheetTab) { sheet = false }
        if (ui.recordedFile != null) AssignDialog(ui, vm)
        if (ui.liveWarning) LiveWarningDialog(vm)
    }
}

@Composable
private fun ThemeChip(emoji: String?, icon: Int?, label: String, selected: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) color.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.05f), label = "chip")
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.clip(shape).background(bg).border(if (selected) 2.dp else 1.dp, if (selected) color else color.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (emoji != null) Text(emoji, fontSize = 22.sp) else Image(painterResource(icon!!), null, Modifier.size(26.dp))
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, color = if (selected) color else Color.White.copy(alpha = 0.85f))
    }
}

@Composable
private fun ActionButton(icon: Int, label: String, color: Color, modifier: Modifier, pulse: Boolean = false, onClick: () -> Unit) {
    val inf = rememberInfiniteTransition(label = "act")
    val a by inf.animateFloat(0.4f, 1f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "a")
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.height(60.dp).clip(shape).background(color.copy(alpha = 0.16f))
            .border(2.dp, color.copy(alpha = if (pulse) a else 0.8f), shape).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Image(painterResource(icon), null, Modifier.size(26.dp))
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Black, color = color, maxLines = 1)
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
