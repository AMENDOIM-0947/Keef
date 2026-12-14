package com.soundpad.studio.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.data.VoicePresets
import com.soundpad.studio.ui.theme.LocalPalette
import kotlin.math.roundToInt

/** Aba "Voz Live" das configurações: rota, ganhos, presets, EQ de voz, pitch, robô, gate, compressor e proteções. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveVoicePanel(vm: MainViewModel, ui: UiState) {
    val pal = LocalPalette.current
    val s = ui.settings.live
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Saída: ${ui.route.label}", fontWeight = FontWeight.Bold, color = if (ui.route.hasExternal) pal.primary else pal.accent)
        if (ui.liveOn) Text("Microfone: ${ui.liveInput.ifBlank { "padrão" }} · latência do app ≈ ${ui.liveLatencyMs} ms", fontSize = 12.sp)
        Text(
            "Bluetooth (A2DP) adiciona ~100–300 ms de atraso: é limitação do Android/Bluetooth. Para atraso mínimo, " +
                "use cabo P2/USB na mesa. O mic Bluetooth não é usado (derrubaria a qualidade); a captura é pelo " +
                "microfone do celular ou fone com fio/USB.",
            fontSize = 11.sp
        )

        LabeledSlider("Ganho de entrada (mic)", s.inGain, 0f..3f, "${(s.inGain * 100).roundToInt()}%") { v -> vm.editLive(false) { it.copy(inGain = v) } }
        LabeledSlider("Volume de saída", s.outGain, 0f..2f, "${(s.outGain * 100).roundToInt()}%") { v -> vm.editLive(false) { it.copy(outGain = v) } }

        Text("Presets", fontWeight = FontWeight.Black, fontSize = 13.sp, color = pal.accent)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VoicePresets.all.forEach { p -> FilterChip(s.preset == p.id, { vm.applyLivePreset(p.id) }, label = { Text(p.name) }) }
        }
        VoicePresets.all.firstOrNull { it.id == s.preset }?.let { Text(it.desc, fontSize = 12.sp) }
            ?: Text("Ajuste manual (personalizado)", fontSize = 12.sp)

        Text("Equalizador de voz", fontWeight = FontWeight.Black, fontSize = 13.sp, color = pal.accent)
        VoicePresets.bandNames.forEachIndexed { i, name ->
            val g = s.eqGains.getOrElse(i) { 0f }
            LabeledSlider(name, g, -12f..12f, "%+.1f dB".format(g)) { v ->
                vm.editLive { it.copy(eqGains = it.eqGains.mapIndexed { idx, old -> if (idx == i) v else old }) }
            }
        }

        Text("Modulação", fontWeight = FontWeight.Black, fontSize = 13.sp, color = pal.accent)
        LabeledSlider("Pitch (grave ↔ agudo)", s.pitchSemi, -12f..12f, "%+.1f st".format(s.pitchSemi)) { v -> vm.editLive { it.copy(pitchSemi = v) } }
        LabeledSlider("Efeito robô", s.robotMix, 0f..1f, "${(s.robotMix * 100).roundToInt()}%") { v -> vm.editLive { it.copy(robotMix = v) } }
        LabeledSlider("Frequência do robô", s.robotHz, 40f..300f, "${s.robotHz.roundToInt()} Hz") { v -> vm.editLive { it.copy(robotHz = v) } }

        Text("Dinâmica e proteção", fontWeight = FontWeight.Black, fontSize = 13.sp, color = pal.accent)
        ToggleRow("Noise gate (corta ruído de fundo)", s.gateEnabled) { v -> vm.editLive(false) { it.copy(gateEnabled = v) } }
        if (s.gateEnabled) LabeledSlider("Limiar do gate", s.gateDb, -70f..-20f, "%.0f dB".format(s.gateDb)) { v -> vm.editLive(false) { it.copy(gateDb = v) } }
        ToggleRow("Compressor", s.compEnabled) { v -> vm.editLive { it.copy(compEnabled = v) } }
        ToggleRow("Anti-microfonia automática", s.guard) { v -> vm.editLive(false) { it.copy(guard = v) } }
        ToggleRow("AEC/NS do sistema (aplica ao religar)", s.systemFx) { v -> vm.editLive(false) { it.copy(systemFx = v) } }
        Text("Dica: evite deixar o celular perto das caixas da mesa; o mic aberto + caixa = apito.", fontSize = 11.sp)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp)
        Switch(checked, onChange)
    }
}
