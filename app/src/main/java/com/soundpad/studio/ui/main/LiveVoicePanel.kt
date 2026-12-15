package com.soundpad.studio.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.data.VoicePresets
import com.soundpad.studio.ui.theme.LocalPalette
import kotlin.math.roundToInt

/** Controles detalhados da voz ao vivo: níveis, EQ de voz (5 bandas), modulação, dinâmica e proteções. */
@Composable
fun LiveVoicePanel(vm: MainViewModel, ui: UiState) {
    val pal = LocalPalette.current
    val s = ui.settings.live
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingCard {
            SectionTitle("Níveis")
            LabeledSlider("Ganho de entrada (mic)", s.inGain, 0f..3f, "${(s.inGain * 100).roundToInt()}%") { v -> vm.editLive(false) { it.copy(inGain = v) } }
            LabeledSlider("Volume de saída", s.outGain, 0f..2f, "${(s.outGain * 100).roundToInt()}%") { v -> vm.editLive(false) { it.copy(outGain = v) } }
        }
        SettingCard {
            SectionTitle("Equalizador de voz")
            VoicePresets.bandNames.forEachIndexed { i, name ->
                val g = s.eqGains.getOrElse(i) { 0f }
                LabeledSlider(name, g, -12f..12f, "%+.1f dB".format(g)) { v ->
                    vm.editLive { it.copy(eqGains = it.eqGains.mapIndexed { idx, old -> if (idx == i) v else old }) }
                }
            }
        }
        SettingCard {
            SectionTitle("Modulação")
            LabeledSlider("Pitch (grave ↔ agudo)", s.pitchSemi, -12f..12f, "%+.1f st".format(s.pitchSemi)) { v -> vm.editLive { it.copy(pitchSemi = v) } }
            LabeledSlider("Efeito robô", s.robotMix, 0f..1f, "${(s.robotMix * 100).roundToInt()}%") { v -> vm.editLive { it.copy(robotMix = v) } }
            LabeledSlider("Frequência do robô", s.robotHz, 40f..300f, "${s.robotHz.roundToInt()} Hz") { v -> vm.editLive { it.copy(robotHz = v) } }
        }
        SettingCard {
            SectionTitle("Dinâmica e proteção")
            ToggleRow("Noise gate (corta ruído de fundo)", s.gateEnabled) { v -> vm.editLive(false) { it.copy(gateEnabled = v) } }
            if (s.gateEnabled) LabeledSlider("Limiar do gate", s.gateDb, -70f..-20f, "%.0f dB".format(s.gateDb)) { v -> vm.editLive(false) { it.copy(gateDb = v) } }
            ToggleRow("Compressor", s.compEnabled) { v -> vm.editLive { it.copy(compEnabled = v) } }
            ToggleRow("Anti-microfonia automática", s.guard) { v -> vm.editLive(false) { it.copy(guard = v) } }
            ToggleRow("AEC/NS do sistema (aplica ao religar)", s.systemFx) { v -> vm.editLive(false) { it.copy(systemFx = v) } }
        }
        Text(
            "Bluetooth (A2DP) adiciona ~100–300 ms de atraso: limitação do Android/Bluetooth. Para atraso mínimo use cabo P2/USB. " +
                "O mic Bluetooth não é usado; a captura é pelo microfone do celular ou fone com fio/USB. " +
                "Evite deixar o celular perto das caixas: mic aberto + caixa = apito.",
            fontSize = 11.sp, color = pal.muted
        )
    }
}
