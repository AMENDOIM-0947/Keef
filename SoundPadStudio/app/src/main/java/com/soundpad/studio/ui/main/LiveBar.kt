package com.soundpad.studio.ui.main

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.data.VoicePresets
import com.soundpad.studio.ui.theme.LocalPalette

/** Controle principal da voz ao vivo: botão ON/OFF, VU meter, mute e os 4 presets em 1 toque. */
@Composable
fun LiveBar(vm: MainViewModel, ui: UiState, onToggle: () -> Unit, onOpenSettings: () -> Unit) {
    val pal = LocalPalette.current
    val s = ui.settings.live
    val level by vm.liveLevel.collectAsState()
    val inf = rememberInfiniteTransition(label = "live")
    val blink by inf.animateFloat(0.45f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "blink")
    val on = ui.liveOn
    val c = if (on) Color(0xFFFF1744) else pal.primary
    val shape = RoundedCornerShape(14.dp)

    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.weight(1f).height(48.dp).clip(shape)
                    .background(c.copy(alpha = if (on) 0.22f else 0.10f))
                    .border(2.dp, c.copy(alpha = if (on) blink else 0.7f), shape)
                    .clickable(onClick = onToggle).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(painterResource(R.drawable.ic_mic), null, Modifier.size(28.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (on) "VOZ AO VIVO: ON" else "VOZ AO VIVO: OFF", color = c, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    Text(ui.route.label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (ui.route.hasExternal) pal.onBg.copy(alpha = 0.8f) else pal.accent)
                }
                if (on) LinearProgressIndicator(
                    progress = { if (ui.liveMuted) 0f else level },
                    modifier = Modifier.width(56.dp), color = c, trackColor = c.copy(alpha = 0.2f)
                )
            }
            if (on) IconButton(onClick = vm::toggleLiveMute) {
                Image(painterResource(if (ui.liveMuted) R.drawable.ic_mute else R.drawable.ic_mic_b), "Mutar microfone", Modifier.size(28.dp))
            }
            IconButton(onClick = onOpenSettings) { Image(painterResource(R.drawable.ic_sliders), "Ajustes da voz", Modifier.size(28.dp)) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            VoicePresets.all.forEach { p ->
                FilterChip(
                    selected = s.preset == p.id, onClick = { vm.applyLivePreset(p.id) },
                    label = { Text(p.short, fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun LiveWarningDialog(vm: MainViewModel) {
    AlertDialog(
        onDismissRequest = vm::dismissLiveWarning,
        title = { Text("Nenhuma saída externa detectada") },
        text = {
            Text("O celular não está conectado à mesa G1 (Bluetooth), fone ou USB. Com o microfone aberto e o som saindo " +
                "pelo alto-falante do aparelho, vai haver microfonia (apito). Conecte a mesa e tente de novo.")
        },
        confirmButton = { TextButton({ vm.requestLive(force = true) }) { Text("Ativar mesmo assim") } },
        dismissButton = { TextButton(vm::dismissLiveWarning) { Text("Cancelar") } }
    )
}
