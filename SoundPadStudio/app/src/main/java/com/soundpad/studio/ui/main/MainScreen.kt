package com.soundpad.studio.ui.main

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import com.soundpad.studio.ui.components.Ico
import com.soundpad.studio.ui.components.IconTap
import com.soundpad.studio.ui.editor.EditorDialog
import com.soundpad.studio.ui.splash.SplashScreen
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
    var previewIntro by remember { mutableStateOf(false) }
    val cols = when (s.gridSize) { 8 -> 2; 12 -> 3; else -> 4 }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0xFF1C1445), 0.38f to pal.bg, 1f to pal.bg))) {
        ParticleField(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Header(s.stage, { vm.edit { it.copy(stage = !it.stage) } }) { sheetTab = 0; sheet = true }
            MusicRow(vm, ui)
            Spacer(Modifier.height(10.dp))
            LiveBar(vm, ui, onLiveToggle) { sheetTab = 3; sheet = true }

            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Pads", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = pal.onBg, modifier = Modifier.weight(1f))
                Text(if (s.stage) "toque para tocar" else "toque: tocar · segure: editar", fontSize = 11.sp, color = pal.muted)
            }

            LazyVerticalGrid(
                GridCells.Fixed(cols), Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(ui.pads.take(s.gridSize), key = { it.id }) { pad ->
                    val color = if (pad.color != 0L) Color(pad.color) else pal.pads[pad.id % pal.pads.size]
                    PadView(
                        pad, pad.id + 1, color, pad.id in active, s.stage, compact = cols >= 4,
                        onTrigger = { vm.trigger(pad.id) },
                        onEmptyTap = { onPick(pad.id) },
                        onEdit = { editing = pad.id },
                        onSwap = { onPick(pad.id) }
                    )
                }
            }

            BottomBar(vm, ui, onRecordToggle) { sheetTab = 1; sheet = true }
        }

        editing?.let { EditorDialog(vm, it) { editing = null } }
        if (sheet) SettingsSheet(vm, ui, sheetTab, onPreviewIntro = { sheet = false; previewIntro = true }) { sheet = false }
        if (ui.recordedFile != null) AssignDialog(ui, vm)
        if (ui.liveWarning) LiveWarningDialog(vm)
        if (previewIntro) Box(Modifier.fillMaxSize()) {
            SplashScreen(s.introStyle, onStart = { vm.playIntroSound() }, onFinished = { previewIntro = false })
        }
    }
}

@Composable
private fun Header(stage: Boolean, onStage: () -> Unit, onSettings: () -> Unit) {
    val pal = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo), "Logo", Modifier.size(44.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("SoundPad Studio", fontSize = 20.sp, fontWeight = FontWeight.Black, color = pal.onBg, maxLines = 1)
            Text(if (stage) "Modo Palco · edição travada" else "Mesa de som", fontSize = 12.sp,
                color = if (stage) pal.accent else pal.muted, maxLines = 1)
        }
        IconTap(if (stage) R.drawable.ic_lock else R.drawable.ic_unlock, "Modo Palco", onStage, highlight = if (stage) pal.accent else null)
        Spacer(Modifier.width(10.dp))
        IconTap(R.drawable.ic_settings, "Configurações", onSettings)
    }
}

/** Mini-player da música de fundo: play/pausa + volume. */
@Composable
private fun MusicRow(vm: MainViewModel, ui: UiState) {
    val pal = LocalPalette.current
    val on = ui.settings.musicEnabled
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp))
            .background(pal.card.copy(alpha = 0.75f)).padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTap(if (on) R.drawable.ic_pause else R.drawable.ic_play, if (on) "Pausar música" else "Tocar música",
            vm::toggleMusic, iconSize = 20.dp, box = 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.width(100.dp)) {
            Text("Música de fundo", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.onBg, maxLines = 1)
            Text(if (on) "Tocando" else "Pausada", fontSize = 10.sp, color = pal.muted)
        }
        Ico(R.drawable.ic_vol, 20.dp, alpha = 0.8f)
        Slider(ui.settings.musicVolume, vm::setMusicVolume, Modifier.weight(1f).padding(start = 8.dp, end = 6.dp))
    }
}

@Composable
private fun BottomBar(vm: MainViewModel, ui: UiState, onRecordToggle: () -> Unit, onOpenFx: () -> Unit) {
    val pal = LocalPalette.current
    val s = ui.settings
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(pal.surface).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BarItem(if (s.overlap) R.drawable.ic_layers else R.drawable.ic_scissors, if (s.overlap) "SOBREPOR" else "CORTE",
            pal.secondary, Modifier.weight(1f)) { vm.edit { it.copy(overlap = !it.overlap) } }
        BarItem(R.drawable.ic_stop, "STOP ALL", Color(0xFFFF3D57), Modifier.weight(1.2f), filled = true) { vm.stopAll() }
        BarItem(R.drawable.ic_rec, if (ui.recording) "PARAR" else "REC", if (ui.recording) Color(0xFFFF1744) else pal.accent,
            Modifier.weight(1f), pulse = ui.recording) { onRecordToggle() }
        BarItem(R.drawable.ic_sliders, "EQ / FX", pal.primary, Modifier.weight(1f)) { onOpenFx() }
    }
}

@Composable
private fun BarItem(
    @DrawableRes icon: Int, label: String, color: Color, modifier: Modifier,
    filled: Boolean = false, pulse: Boolean = false, onClick: () -> Unit
) {
    val inf = rememberInfiniteTransition(label = "bar")
    val a by inf.animateFloat(0.4f, 1f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "a")
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.height(62.dp).clip(shape)
            .background(color.copy(alpha = if (filled) 0.26f else 0.10f))
            .border(if (pulse) 2.dp else 1.dp, color.copy(alpha = if (pulse) a else 0.45f), shape)
            .clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Ico(icon, 24.dp)
        Spacer(Modifier.height(4.dp))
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
