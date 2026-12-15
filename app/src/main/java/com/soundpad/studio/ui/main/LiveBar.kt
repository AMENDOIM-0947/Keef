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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.data.VoicePresets
import com.soundpad.studio.ui.components.Ico
import com.soundpad.studio.ui.components.IconTap
import com.soundpad.studio.ui.theme.LocalPalette

val LiveRed = Color(0xFFFF2D55)

/**
 * Borda pulsante. A animação só existe enquanto [active] é verdadeiro, e o alfa é lido apenas na fase de
 * desenho: nenhuma recomposição por frame.
 */
@Composable
fun Modifier.pulseBorder(active: Boolean, color: Color, radius: Dp): Modifier {
    if (!active) return this.border(1.dp, color.copy(alpha = 0.25f), RoundedCornerShape(radius))
    val inf = rememberInfiniteTransition(label = "pulseBorder")
    val a = inf.animateFloat(0.35f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "a")
    return this.drawWithContent {
        drawContent()
        val inset = 1.dp.toPx()
        drawRoundRect(
            color.copy(alpha = a.value), Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset),
            CornerRadius(radius.toPx()), style = Stroke(2.dp.toPx())
        )
    }
}

/** VU meter isolado: só ele observa o nível (~15 Hz); o resto da tela não recompõe. */
@Composable
fun LiveMeter(vm: MainViewModel, muted: Boolean, color: Color, modifier: Modifier = Modifier) {
    val level = vm.liveLevel.collectAsState()
    LinearProgressIndicator(
        progress = { if (muted) 0f else level.value },
        modifier = modifier.height(4.dp).clip(RoundedCornerShape(2.dp)),
        color = color, trackColor = color.copy(alpha = 0.18f)
    )
}

/** Os 4 presets de voz em um toque (chips iguais). */
@Composable
fun PresetChips(vm: MainViewModel, selectedId: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        VoicePresets.all.forEach { p ->
            FilterChip(
                selected = selectedId == p.id, onClick = { vm.applyLivePreset(p.id) },
                label = { Text(p.short, fontSize = 11.sp, maxLines = 1, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Cartão compacto da voz ao vivo na Mesa: ícone, estado/rota, mute e botão LIGAR/DESLIGAR. */
@Composable
fun LiveStrip(vm: MainViewModel, ui: UiState, onToggle: () -> Unit) {
    val pal = LocalPalette.current
    val on = ui.liveOn
    val c = if (on) LiveRed else pal.primary
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(c.copy(alpha = 0.22f), pal.card.copy(alpha = 0.9f))))
            .pulseBorder(on, c, 20.dp).padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(c.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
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
                Spacer(Modifier.width(8.dp))
            }
            Box(
                Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(c).clickable(onClick = onToggle).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) { Text(if (on) "DESLIGAR" else "LIGAR", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1) }
        }
        if (on) {
            Spacer(Modifier.height(10.dp))
            LiveMeter(vm, ui.liveMuted, c, Modifier.fillMaxWidth())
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
