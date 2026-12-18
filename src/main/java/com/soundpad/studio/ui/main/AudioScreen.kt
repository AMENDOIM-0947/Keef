package com.soundpad.studio.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.soundpad.studio.data.DistortionMode
import com.soundpad.studio.data.EqPresets
import kotlin.math.roundToInt

/** Aba "Áudio": EQ e efeitos globais dos pads (separados da voz ao vivo). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioScreen(vm: MainViewModel, ui: UiState) {
    val s = ui.settings
    var seg by rememberSaveable { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<String?>(null) } // "save" | "rename"

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Áudio dos pads", "Equalizador, modulação, distorção e noise gate")
        Segmented(listOf("Equalizador", "Efeitos"), seg) { seg = it }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (seg == 0) {
                SettingCard {
                    ToggleRow("Equalizador ativo", s.eqEnabled) { v -> vm.edit { it.copy(eqEnabled = v) } }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ui.profiles.forEach { p -> FilterChip(s.activeEq == p.id, { vm.selectProfile(p.id) }, label = { Text(p.name) }) }
                    }
                }
                SettingCard {
                    SectionTitle("Bandas")
                    EqPresets.bandsHz.forEachIndexed { i, hz ->
                        val g = s.eqGains.getOrElse(i) { 0f }
                        LabeledSlider(if (hz >= 1000) "${hz / 1000f} kHz" else "$hz Hz", g, -12f..12f, "%+.1f dB".format(g)) { vm.setBand(i, it) }
                    }
                    val current = ui.profiles.firstOrNull { it.id == s.activeEq }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ dialog = "save" }) { Text("Salvar perfil") }
                        if (current != null && !current.builtIn) {
                            OutlinedButton({ dialog = "rename" }) { Text("Renomear") }
                            OutlinedButton({ vm.deleteProfile(current.id) }) { Text("Excluir") }
                        }
                    }
                }
            } else {
                SettingCard {
                    SectionTitle("Modulador (varispeed)")
                    LabeledSlider("Pitch", s.pitchSemi, -12f..12f, "%+.1f st".format(s.pitchSemi)) { v -> vm.edit { it.copy(pitchSemi = v) } }
                    LabeledSlider("Velocidade / formant", s.speed, 0.5f..2f, "%.2fx".format(s.speed)) { v -> vm.edit { it.copy(speed = v) } }
                }
                SettingCard {
                    SectionTitle("Distorção")
                    ToggleRow("Ativar", s.distEnabled) { v -> vm.edit { it.copy(distEnabled = v) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(s.distMode == DistortionMode.OVERDRIVE, { vm.edit { it.copy(distMode = DistortionMode.OVERDRIVE) } }, label = { Text("Overdrive") })
                        FilterChip(s.distMode == DistortionMode.BITCRUSH, { vm.edit { it.copy(distMode = DistortionMode.BITCRUSH) } }, label = { Text("Bitcrush") })
                    }
                    LabeledSlider("Drive / Gain", s.driveDb, 0f..36f, "%.0f dB".format(s.driveDb)) { v -> vm.edit { it.copy(driveDb = v) } }
                    if (s.distMode == DistortionMode.BITCRUSH) {
                        LabeledSlider("Bits", s.bits.toFloat(), 2f..12f, "${s.bits} bits") { v -> vm.edit { it.copy(bits = v.roundToInt()) } }
                        LabeledSlider("Redução de taxa", s.downsample.toFloat(), 1f..16f, "1/${s.downsample}") { v -> vm.edit { it.copy(downsample = v.roundToInt()) } }
                    }
                    LabeledSlider("Mix (seco/molhado)", s.distMix, 0f..1f, "${(s.distMix * 100).roundToInt()}%") { v -> vm.edit { it.copy(distMix = v) } }
                }
                SettingCard {
                    SectionTitle("Redução de ruído (Noise Gate)")
                    ToggleRow("Ativar", s.gateEnabled) { v -> vm.edit { it.copy(gateEnabled = v) } }
                    LabeledSlider("Limiar", s.gateDb, -80f..-10f, "%.0f dB".format(s.gateDb)) { v -> vm.edit { it.copy(gateDb = v) } }
                }
                OutlinedButton({ vm.edit { it.copy(pitchSemi = 0f, speed = 1f, distEnabled = false, gateEnabled = false) } }) { Text("Resetar efeitos") }
            }
        }
    }

    when (dialog) {
        "save" -> NameDialog("Salvar perfil de EQ", "", { dialog = null }) { vm.saveProfile(it); dialog = null }
        "rename" -> {
            val cur = ui.profiles.firstOrNull { it.id == s.activeEq }
            if (cur != null) NameDialog("Renomear perfil", cur.name, { dialog = null }) { vm.renameProfile(cur.id, it); dialog = null }
        }
    }
}
