package com.soundpad.studio.ui.main

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.data.VoicePresets
import com.soundpad.studio.ui.components.Ico
import com.soundpad.studio.ui.components.IconTap
import com.soundpad.studio.ui.theme.LocalPalette

/** Cartão da voz ao vivo: ícone, estado/rota, botão LIGAR/DESLIGAR, VU, mute e os 4 presets em 1 toque. */
@Composable
fun LiveBar(vm: MainViewModel, ui: UiState, onToggle: () -> Unit, onOpenSettings: () -> Unit) {
    val pal = LocalPalette.current
    val s = ui.settings.live
    val level by vm.liveLevel.collectAsState()
    val inf = rememberInfiniteTransition(label = "live")
    val blink by inf.animateFloat(0.4f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "blink")
    val on = ui.liveOn
    val c = if (on) Color(0xFFFF2D55) else pal.primary
    val shape = RoundedCornerShape(18.dp)

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(shape)
            .background(pal.card.copy(alpha = 0.85f))
            .border(1.dp, c.copy(alpha = if (on) blink else 0.25f), shape)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(c.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Ico(R.drawable.ic_mic, 26.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (on) "Voz ao vivo · ON" else "Voz ao vivo", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = pal.onBg, maxLines = 1)
                Text(ui.route.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (ui.route.hasExternal) pal.muted else pal.accent)
            }
            Spacer(Modifier.width(8.dp))
            if (on) {
                IconTap(if (ui.liveMuted) R.drawable.ic_mute else R.drawable.ic_mic_b, "Mutar microfone", vm::toggleLiveMute,
                    highlight = if (ui.liveMuted) pal.accent else null, iconSize = 22.dp, box = 40.dp)
                Spacer(Modifier.width(6.dp))
            }
            IconTap(R.drawable.ic_sliders, "Ajustes da voz", onOpenSettings, iconSize = 22.dp, box = 40.dp)
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(c).clickable(onClick = onToggle).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) { Text(if (on) "DESLIGAR" else "LIGAR", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1) }
        }
        if (on) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { if (ui.liveMuted) 0f else level },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = c, trackColor = c.copy(alpha = 0.18f)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            VoicePresets.all.forEach { p ->
                FilterChip(
                    selected = s.preset == p.id, onClick = { vm.applyLivePreset(p.id) },
                    label = { Text(p.short, fontSize = 11.sp, maxLines = 1, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center) },
                    modifier = Modifier.weight(1f)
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
