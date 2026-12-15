package com.soundpad.studio.ui.main

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.ui.components.Ico
import com.soundpad.studio.ui.components.IconTap
import com.soundpad.studio.ui.theme.LocalPalette

/** Aba "Mesa": cabeçalho, voz ao vivo compacta + presets, barra de ações e a grade de pads. */
@Composable
fun HomeScreen(vm: MainViewModel, ui: UiState, gridState: LazyGridState, actions: UiActions, onEdit: (Int) -> Unit) {
    val pal = LocalPalette.current
    val s = ui.settings
    // State (não delegado): só os itens que realmente mudam de estado recompõem ao tocar um pad
    val activeState = vm.active.collectAsState()
    val cols = when (s.gridSize) { 8 -> 2; 12 -> 3; else -> 4 }
    val pads = remember(ui.pads, s.gridSize) { ui.pads.take(s.gridSize) }

    Column(Modifier.fillMaxSize()) {
        HomeHeader(ui, vm)
        LiveStrip(vm, ui, actions.toggleLive)
        Spacer(Modifier.height(8.dp))
        PresetChips(vm, s.live.preset)
        PadsToolbar(vm, ui, actions.toggleRecord)

        LazyVerticalGrid(
            GridCells.Fixed(cols), Modifier.weight(1f), state = gridState,
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(pads, key = { it.id }, contentType = { "pad" }) { pad ->
                val isActive by remember(pad.id) { derivedStateOf { pad.id in activeState.value } }
                val color = if (pad.color != 0L) Color(pad.color) else pal.pads[pad.id % pal.pads.size]
                PadView(
                    pad, pad.id + 1, color, isActive, s.stage, cols >= 4,
                    onTrigger = { vm.trigger(pad.id) },
                    onEmptyTap = { actions.pickAudio(pad.id) },
                    onEdit = { onEdit(pad.id) },
                    onSwap = { actions.pickAudio(pad.id) }
                )
            }
        }
    }
}

@Composable
private fun HomeHeader(ui: UiState, vm: MainViewModel) {
    val pal = LocalPalette.current
    val s = ui.settings
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo_small), "Logo", Modifier.size(42.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("SoundPad Studio", fontSize = 19.sp, fontWeight = FontWeight.Black, color = pal.onBg, maxLines = 1)
            Text(if (s.stage) "Modo Palco · edição travada" else "Mesa de som", fontSize = 12.sp,
                color = if (s.stage) pal.accent else pal.muted, maxLines = 1)
        }
        IconTap(if (s.musicEnabled) R.drawable.ic_pause else R.drawable.ic_play, "Música de fundo", vm::toggleMusic,
            highlight = if (s.musicEnabled) pal.primary else null, iconSize = 20.dp, box = 40.dp)
        Spacer(Modifier.width(8.dp))
        IconTap(if (s.stage) R.drawable.ic_lock else R.drawable.ic_unlock, "Modo Palco", { vm.edit { it.copy(stage = !it.stage) } },
            highlight = if (s.stage) pal.accent else null, iconSize = 22.dp, box = 40.dp)
    }
}

@Composable
private fun PadsToolbar(vm: MainViewModel, ui: UiState, onRecord: () -> Unit) {
    val pal = LocalPalette.current
    val s = ui.settings
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Pads", fontSize = 20.sp, fontWeight = FontWeight.Black, color = pal.onBg)
            Text(if (s.stage) "toque para tocar" else "toque: tocar · segure: editar", fontSize = 11.sp, color = pal.muted)
        }
        Row(
            Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(pal.secondary.copy(alpha = 0.2f))
                .clickable { vm.edit { it.copy(overlap = !it.overlap) } }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Ico(if (s.overlap) R.drawable.ic_layers else R.drawable.ic_scissors, 18.dp)
            Spacer(Modifier.width(6.dp))
            Text(if (s.overlap) "Sobrepor" else "Corte", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.onBg, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        IconTap(R.drawable.ic_rec, if (ui.recording) "Parar gravação" else "Gravar", onRecord,
            highlight = if (ui.recording) LiveRed else null, iconSize = 22.dp, box = 40.dp)
        Spacer(Modifier.width(8.dp))
        IconTap(R.drawable.ic_stop, "Parar tudo", vm::stopAll, highlight = Color(0xFFFF3D57), iconSize = 22.dp, box = 40.dp)
    }
}
