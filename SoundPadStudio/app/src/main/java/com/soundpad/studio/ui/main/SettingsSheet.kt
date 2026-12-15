package com.soundpad.studio.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.data.AppFont
import com.soundpad.studio.data.DistortionMode
import com.soundpad.studio.data.EqPresets
import com.soundpad.studio.data.IntroStyle
import com.soundpad.studio.ui.theme.LocalPalette
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(vm: MainViewModel, ui: UiState, initialTab: Int = 0, onPreviewIntro: () -> Unit = {}, onDismiss: () -> Unit) {
    val pal = LocalPalette.current
    val s = ui.settings
    var tab by remember { mutableIntStateOf(initialTab) }
    var dialog by remember { mutableStateOf<String?>(null) } // "save" | "rename"

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = pal.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        TabRow(tab, containerColor = pal.surface, contentColor = pal.primary) {
            listOf("Geral", "EQ Pads", "FX Pads", "Voz Live").forEachIndexed { i, t ->
                Tab(tab == i, { tab = i }, text = { Text(t, fontWeight = FontWeight.Bold) })
            }
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (tab) {
                0 -> {
                    Section("Fonte do aplicativo")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppFont.entries.forEach { f ->
                            FilterChip(s.font == f, { vm.edit { it.copy(font = f) } }, label = { Text(f.label) })
                        }
                    }
                    Section("Quantidade de pads")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(8, 12, 16, 20).forEach { n -> FilterChip(s.gridSize == n, { vm.edit { it.copy(gridSize = n) } }, label = { Text("$n") }) }
                    }
                    LabeledSlider("Volume mestre", s.masterVolume, 0f..1.5f, "${(s.masterVolume * 100).roundToInt()}%") { v -> vm.edit { it.copy(masterVolume = v) } }
                    Section("Música de fundo")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Tocar música de fundo", Modifier.weight(1f)); Switch(s.musicEnabled, { v -> vm.setMusicEnabled(v) })
                    }
                    LabeledSlider("Volume da música", s.musicVolume, 0f..1f, "${(s.musicVolume * 100).roundToInt()}%") { vm.setMusicVolume(it) }
                    Text("A música abaixa sozinha enquanto a voz ao vivo está ligada e não interfere nos pads.", fontSize = 11.sp)
                    Section("Introdução ao abrir o app")
                    IntroStyle.entries.forEach { st ->
                        Row(Modifier.fillMaxWidth().clickable { vm.setIntro(st) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(s.introStyle == st, { vm.setIntro(st) })
                            Column { Text(st.label, fontWeight = FontWeight.Bold); Text(st.desc, fontSize = 11.sp) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Som de introdução", Modifier.weight(1f)); Switch(s.introSound, { v -> vm.edit { it.copy(introSound = v) } })
                    }
                    OutlinedButton(onPreviewIntro) { Text("Ver prévia da introdução") }
                }
                1 -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Equalizador", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Switch(s.eqEnabled, { v -> vm.edit { it.copy(eqEnabled = v) } })
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ui.profiles.forEach { p -> FilterChip(s.activeEq == p.id, { vm.selectProfile(p.id) }, label = { Text(p.name) }) }
                    }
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
                2 -> {
                    Section("Modulador dos pads (varispeed)")
                    LabeledSlider("Pitch", s.pitchSemi, -12f..12f, "%+.1f st".format(s.pitchSemi)) { v -> vm.edit { it.copy(pitchSemi = v) } }
                    LabeledSlider("Velocidade / formant", s.speed, 0.5f..2f, "%.2fx".format(s.speed)) { v -> vm.edit { it.copy(speed = v) } }
                    Section("Distorção")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Ativar", Modifier.weight(1f)); Switch(s.distEnabled, { v -> vm.edit { it.copy(distEnabled = v) } })
                    }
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
                    Section("Redução de ruído (Noise Gate)")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Ativar", Modifier.weight(1f)); Switch(s.gateEnabled, { v -> vm.edit { it.copy(gateEnabled = v) } })
                    }
                    LabeledSlider("Limiar", s.gateDb, -80f..-10f, "%.0f dB".format(s.gateDb)) { v -> vm.edit { it.copy(gateDb = v) } }
                    OutlinedButton({ vm.edit { it.copy(pitchSemi = 0f, speed = 1f, distEnabled = false, gateEnabled = false) } }) { Text("Resetar efeitos") }
                }
                else -> LiveVoicePanel(vm, ui)
            }
            Spacer(Modifier.height(24.dp))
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

@Composable
private fun Section(t: String) = Text(t, fontWeight = FontWeight.Black, fontSize = 13.sp, color = LocalPalette.current.accent)

@Composable
fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String, onChange: (Float) -> Unit) {
    Column {
        Row { Text(label, Modifier.weight(1f), fontSize = 13.sp); Text(valueText, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        Slider(value.coerceIn(range.start, range.endInclusive), onChange, valueRange = range)
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = { OutlinedTextField(text, { text = it.take(24) }, singleLine = true, label = { Text("Nome") }) },
        confirmButton = { TextButton({ onOk(text.trim()) }) { Text("OK") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } }
    )
}
