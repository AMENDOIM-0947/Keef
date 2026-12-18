package com.soundpad.studio.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.data.VoicePreset
import com.soundpad.studio.data.VoicePresets
import com.soundpad.studio.ui.components.Ico
import com.soundpad.studio.ui.theme.LocalPalette

/** Aba "Voz": cartão-herói com botão de microfone grande (estilo console), presets em cartões e controles. */
@Composable
fun VoiceScreen(vm: MainViewModel, ui: UiState, actions: UiActions) {
    val pal = LocalPalette.current
    val on = ui.liveOn
    val c = if (on) LiveRed else pal.primary
    val selected = ui.settings.live.preset

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenTitle("Voz ao vivo", "Fale no microfone e ouça pela mesa em tempo real")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // HERO
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(c.copy(alpha = 0.38f), pal.secondary.copy(alpha = 0.22f), pal.card.copy(alpha = 0.92f))))
                    .pulseBorder(on, c, 28.dp).padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(112.dp).clip(CircleShape).background(c.copy(alpha = 0.22f)).pulseBorder(on, c, 56.dp)
                        .clickable(onClick = actions.toggleLive),
                    contentAlignment = Alignment.Center
                ) { Ico(R.drawable.ic_mic, 56.dp) }
                Spacer(Modifier.height(14.dp))
                Text(
                    when { !on -> "Toque para ligar"; ui.liveMuted -> "Microfone mudo"; else -> "Transmitindo ao vivo" },
                    fontSize = 18.sp, fontWeight = FontWeight.Black, color = pal.onBg
                )
                Text(ui.route.label, fontSize = 12.sp, color = if (ui.route.hasExternal) pal.muted else pal.accent, textAlign = TextAlign.Center)
                if (on) {
                    Spacer(Modifier.height(14.dp))
                    LiveMeter(vm, ui.liveMuted, c, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Text("Mic: ${ui.liveInput.ifBlank { "padrão" }} · latência do app ≈ ${ui.liveLatencyMs} ms", fontSize = 11.sp, color = pal.muted)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.height(40.dp).clip(RoundedCornerShape(20.dp))
                            .background(if (ui.liveMuted) pal.accent.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.1f))
                            .clickable(onClick = vm::toggleLiveMute).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Ico(if (ui.liveMuted) R.drawable.ic_mute else R.drawable.ic_mic_b, 20.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(if (ui.liveMuted) "Reativar microfone" else "Mutar microfone", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.onBg)
                    }
                }
            }

            SectionTitle("Presets de voz")
            VoicePresets.all.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { p -> PresetCard(p, p.id == selected, Modifier.weight(1f)) { vm.applyLivePreset(p.id) } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            LiveVoicePanel(vm, ui)
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PresetCard(p: VoicePreset, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val pal = LocalPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.heightIn(min = 104.dp).clip(shape)
            .background(if (selected) pal.primary.copy(alpha = 0.22f) else pal.card.copy(alpha = 0.88f))
            .border(if (selected) 2.dp else 1.dp, if (selected) pal.primary else Color.White.copy(alpha = 0.08f), shape)
            .clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(p.name, fontSize = 14.sp, fontWeight = FontWeight.Black, color = if (selected) pal.primary else pal.onBg)
        Text(p.desc, fontSize = 11.sp, color = pal.muted, maxLines = 4)
    }
}
