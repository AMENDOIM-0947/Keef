package com.soundpad.studio.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Aba "Pads": soundboard (Mesa), voz ao vivo e EQ/FX dos pads, como seções de um controle segmentado. */
@Composable
fun PadsTab(vm: MainViewModel, ui: UiState, gridState: LazyGridState, actions: UiActions, onEdit: (Int) -> Unit) {
    var seg by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.height(10.dp))
        Segmented(listOf("Mesa", "Voz ao vivo", "EQ / FX"), seg) { seg = it }
        Box(Modifier.weight(1f)) {
            when (seg) {
                0 -> PadsDeskScreen(vm, ui, gridState, actions, onEdit)
                1 -> VoiceScreen(vm, ui, actions)
                else -> AudioScreen(vm, ui)
            }
        }
    }
}
