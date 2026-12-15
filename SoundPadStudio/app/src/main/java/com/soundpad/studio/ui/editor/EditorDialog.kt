package com.soundpad.studio.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.soundpad.studio.R
import com.soundpad.studio.data.PadConfig
import com.soundpad.studio.ui.main.LabeledSlider
import com.soundpad.studio.ui.main.MainViewModel
import com.soundpad.studio.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private fun fmt(ms: Long) = if (ms < 1000) "$ms ms" else "%.2f s".format(ms / 1000f)

@Composable
fun EditorDialog(vm: MainViewModel, padId: Int, onClose: () -> Unit) {
    val pal = LocalPalette.current
    val original = remember(padId) { vm.ui.value.pads[padId] }
    var cfg by remember { mutableStateOf(original) }
    val path = original.audioPath
    val dur = remember(path) { if (path != null) vm.durationMs(path) else 0L }
    val peaks by produceState<FloatArray?>(null, path) {
        value = if (path != null) withContext(Dispatchers.Default) { vm.peaks(path, 360) } else null
    }
    if (path == null || dur <= 0) { LaunchedEffect(Unit) { onClose() }; return }

    val start = cfg.trimStartMs
    val end = if (cfg.trimEndMs <= 0) dur else cfg.trimEndMs
    fun setTrim(s: Long, e: Long) {
        val ns = s.coerceIn(0, dur - 50); val ne = e.coerceIn(ns + 50, dur)
        val len = ne - ns
        cfg = cfg.copy(trimStartMs = ns, trimEndMs = if (ne >= dur) 0 else ne,
            fadeInMs = min(cfg.fadeInMs, len), fadeOutMs = min(cfg.fadeOutMs, len))
    }

    Dialog({ vm.stopAll(); onClose() }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = pal.bg) {
            Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.ic_wave_a), null, Modifier.size(34.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("EDITAR ÁUDIO", fontWeight = FontWeight.Black, color = pal.primary, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    IconButton({ vm.clearPad(padId); onClose() }) { Image(painterResource(R.drawable.ic_trash), "Remover áudio", Modifier.size(28.dp)) }
                }

                OutlinedTextField(cfg.name, { cfg = cfg.copy(name = it.take(14)) }, label = { Text("Nome do pad") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())

                // Cor individual
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (pal.pads + listOf(Color(0xFFFFFFFF))).forEach { c ->
                        val sel = cfg.color == (c.toArgb().toLong() and 0xFFFFFFFFL)
                        Box(Modifier.size(34.dp).clip(CircleShape).background(c)
                            .border(if (sel) 3.dp else 1.dp, if (sel) Color.White else Color.Black, CircleShape)
                            .clickable { cfg = cfg.copy(color = c.toArgb().toLong() and 0xFFFFFFFFL) })
                    }
                    Box(Modifier.size(34.dp).clip(CircleShape).border(1.dp, pal.onBg, CircleShape).clickable { cfg = cfg.copy(color = 0L) },
                        contentAlignment = Alignment.Center) { Text("A", fontSize = 12.sp) }
                }

                LabeledSlider("Volume / ganho do pad", cfg.volume, 0f..2f,
                    "${(cfg.volume * 100).toInt()}%" + if (cfg.volume > 1f) " (boost)" else "") { cfg = cfg.copy(volume = it) }

                Text("Forma de onda — arraste as alças para cortar", fontSize = 12.sp, color = pal.onBg.copy(alpha = 0.7f))
                Waveform(peaks, dur, start, end, cfg.fadeInMs, cfg.fadeOutMs, pal.primary, pal.accent) { s, e -> setTrim(s, e) }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Início: ${fmt(start)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Duração: ${fmt(end - start)}", fontSize = 13.sp)
                    Text("Fim: ${fmt(end)}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                // Ajuste fino (±10 ms)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Nudge("Início −10ms") { setTrim(start - 10, end) }
                    Nudge("Início +10ms") { setTrim(start + 10, end) }
                    Nudge("Fim −10ms") { setTrim(start, end - 10) }
                    Nudge("Fim +10ms") { setTrim(start, end + 10) }
                }

                val maxFade = max(1L, (end - start)).toFloat()
                LabeledSlider("Fade In", cfg.fadeInMs.toFloat(), 0f..min(maxFade, 5000f), fmt(cfg.fadeInMs)) { cfg = cfg.copy(fadeInMs = it.toLong()) }
                LabeledSlider("Fade Out", cfg.fadeOutMs.toFloat(), 0f..min(maxFade, 5000f), fmt(cfg.fadeOutMs)) { cfg = cfg.copy(fadeOutMs = it.toLong()) }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ vm.preview(cfg) }, Modifier.weight(1f)) { Text("▶ Ouvir") }
                    OutlinedButton({ vm.stopAll() }, Modifier.weight(1f)) { Text("■ Parar") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ vm.stopAll(); onClose() }, Modifier.weight(1f)) { Text("Cancelar") }
                    Button({ vm.stopAll(); vm.updatePad(cfg); onClose() }, Modifier.weight(1f)) { Text("Salvar") }
                }
            }
        }
    }
}

@Composable
private fun Nudge(label: String, onClick: () -> Unit) =
    OutlinedButton(onClick, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) { Text(label, fontSize = 10.sp, maxLines = 1) }

@Composable
private fun Waveform(
    peaks: FloatArray?, dur: Long, start: Long, end: Long, fadeIn: Long, fadeOut: Long,
    color: Color, accent: Color, onTrim: (Long, Long) -> Unit
) {
    val curStart by rememberUpdatedState(start)
    val curEnd by rememberUpdatedState(end)
    val cb by rememberUpdatedState(onTrim)
    var dragging by remember { mutableIntStateOf(0) } // 1 = início, 2 = fim

    Canvas(
        Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF0A0A12))
            .pointerInput(dur) {
                detectDragGestures(
                    onDragStart = { o ->
                        val xs = curStart.toFloat() / dur * size.width
                        val xe = curEnd.toFloat() / dur * size.width
                        dragging = if (abs(o.x - xs) <= abs(o.x - xe)) 1 else 2
                    },
                    onDrag = { change, _ ->
                        val ms = (change.position.x / size.width * dur).toLong().coerceIn(0, dur)
                        if (dragging == 1) cb(ms, curEnd) else cb(curStart, ms)
                    }
                )
            }
    ) {
        val w = size.width; val h = size.height; val mid = h / 2
        val xs = start.toFloat() / dur * w; val xe = end.toFloat() / dur * w
        peaks?.let { p ->
            val bw = w / p.size
            p.forEachIndexed { i, v ->
                val x = i * bw
                val inside = x + bw / 2 in xs..xe
                val bh = max(2f, v * h * 0.9f)
                drawRoundRect(if (inside) color else color.copy(alpha = 0.22f), Offset(x, mid - bh / 2),
                    Size(max(1f, bw * 0.7f), bh), CornerRadius(bw / 2))
            }
        }
        // curvas de fade
        val fiW = fadeIn.toFloat() / dur * w; val foW = fadeOut.toFloat() / dur * w
        if (fadeIn > 0) drawPath(Path().apply { moveTo(xs, h); lineTo(xs + fiW, 4f) }, accent, style = Stroke(3f))
        if (fadeOut > 0) drawPath(Path().apply { moveTo(xe - foW, 4f); lineTo(xe, h) }, accent, style = Stroke(3f))
        // alças
        for ((x, c) in listOf(xs to Color(0xFF00E676), xe to Color(0xFFFF5252))) {
            drawLine(c, Offset(x, 0f), Offset(x, h), strokeWidth = 4f)
            drawCircle(c, 12f, Offset(x, mid))
        }
    }
}
