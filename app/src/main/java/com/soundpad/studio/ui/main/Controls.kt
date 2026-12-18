package com.soundpad.studio.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.ui.theme.LocalPalette

@Composable
fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String, onChange: (Float) -> Unit) {
    Column {
        Row {
            Text(label, Modifier.weight(1f), fontSize = 13.sp)
            Text(valueText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Slider(value.coerceIn(range.start, range.endInclusive), onChange, valueRange = range)
    }
}

@Composable
fun SectionTitle(text: String) =
    Text(text, fontWeight = FontWeight.Black, fontSize = 13.sp, color = LocalPalette.current.accent)

@Composable
fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp)
        Switch(checked, onChange)
    }
}

/** Cartão padrão das telas de configuração (cantos arredondados, superfície semitransparente). */
@Composable
fun SettingCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val pal = LocalPalette.current
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(pal.card.copy(alpha = 0.88f)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content
    )
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    val pal = LocalPalette.current
    Column(modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.Black, color = pal.onBg)
        if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = pal.muted)
    }
}

/** Controle segmentado (estilo abas em pílula). */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val pal = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(24.dp)).background(pal.card.copy(alpha = 0.8f)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(20.dp))
                    .background(if (sel) pal.primary.copy(alpha = 0.25f) else Color.Transparent)
                    .border(if (sel) 1.dp else 0.dp, if (sel) pal.primary else Color.Transparent, RoundedCornerShape(20.dp))
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center
            ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (sel) pal.primary else pal.muted) }
        }
    }
}

/** Página interna (com seta de voltar) usada nos submenus de Ajustes. */
@Composable
fun PageScaffold(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val pal = LocalPalette.current
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)).clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) { Text("←", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = pal.onBg) }
            Spacer(Modifier.width(12.dp))
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.Black, color = pal.onBg)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = { OutlinedTextField(text, { text = it.take(24) }, singleLine = true, label = { Text("Nome") }) },
        confirmButton = { TextButton({ onOk(text.trim()) }) { Text("OK") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } }
    )
}

/** Seletor de cor HSV (matiz, saturação, brilho) com prévia. Devolve ARGB como Long. */
@Composable
fun ColorPickDialog(initial: Color, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var h by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var v by remember { mutableFloatStateOf(hsv[2]) }
    val color = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, sat, v)))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Escolher cor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(color))
                LabeledSlider("Matiz", h, 0f..360f, "${h.toInt()}°") { h = it }
                LabeledSlider("Saturação", sat, 0f..1f, "${(sat * 100).toInt()}%") { sat = it }
                LabeledSlider("Brilho", v, 0f..1f, "${(v * 100).toInt()}%") { v = it }
            }
        },
        confirmButton = { TextButton({ onPick(color.toArgb().toLong() and 0xFFFFFFFFL) }) { Text("Aplicar") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } }
    )
}
