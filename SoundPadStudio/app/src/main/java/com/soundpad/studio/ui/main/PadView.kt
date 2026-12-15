package com.soundpad.studio.ui.main

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.data.PadConfig
import com.soundpad.studio.ui.components.Ico
import kotlin.math.abs
import kotlin.math.sin

private val PadBase = Color(0xE60B0B14)
private val PadShape = RoundedCornerShape(18.dp)

/**
 * Pad otimizado: animações (escala, brilho) são lidas SOMENTE em graphicsLayer/drawBehind (fase de layer/desenho),
 * então tocar um pad não recompõe nada além deste item; o loop infinito da onda só existe enquanto o pad toca.
 */
@Composable
fun PadView(
    pad: PadConfig,
    number: Int,
    color: Color,
    active: Boolean,
    stage: Boolean,
    compact: Boolean,
    onTrigger: () -> Unit,
    onEmptyTap: () -> Unit,
    onEdit: () -> Unit,
    onSwap: () -> Unit
) {
    val view = LocalView.current
    var menu by remember { mutableStateOf(false) }
    val trig by rememberUpdatedState(onTrigger)
    val emptyTap by rememberUpdatedState(onEmptyTap)
    val empty = pad.isEmpty

    val scale by animateFloatAsState(
        if (active) 0.94f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "padScale"
    )
    val glow by animateFloatAsState(if (active) 1f else 0f, tween(180), label = "glow")
    val tint = remember(color) { Brush.verticalGradient(listOf(color.copy(alpha = 0.20f), Color.Transparent)) }

    // Modo Palco: dispara no toque inicial (latência mínima) e desativa o long press.
    val gesture = if (stage) {
        Modifier.pointerInput(pad.audioPath, true) {
            detectTapGestures(onPress = {
                if (!pad.isEmpty) { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); trig() }
            })
        }
    } else {
        Modifier.pointerInput(pad.audioPath, false) {
            detectTapGestures(
                onTap = {
                    if (pad.isEmpty) emptyTap() else { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); trig() }
                },
                onLongPress = {
                    if (!pad.isEmpty) { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); menu = true }
                }
            )
        }
    }

    Box(
        Modifier.aspectRatio(1f)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .drawBehind {
                // brilho neon (3 traços com alfa decrescente)
                val base = if (empty) 0.10f else 0.26f
                for (i in 1..3) drawRoundRect(
                    color.copy(alpha = (base + 0.45f * glow) / (i + 0.5f)),
                    cornerRadius = CornerRadius(18.dp.toPx() + i * 2.dp.toPx()),
                    topLeft = Offset(-i * 2.5.dp.toPx(), -i * 2.5.dp.toPx()),
                    size = Size(size.width + i * 5.dp.toPx(), size.height + i * 5.dp.toPx()),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
            .clip(PadShape)
            .drawBehind {
                drawRect(PadBase)
                drawRect(tint)
                if (glow > 0f) drawRect(color.copy(alpha = 0.28f * glow))
            }
            .border(2.dp, color.copy(alpha = if (empty) 0.35f else 0.95f), PadShape)
            .then(gesture)
    ) {
        if (active) ActivePadOverlay(color)

        // número do pad: canto superior esquerdo, sempre fora da área central
        Text("$number", Modifier.align(Alignment.TopStart).padding(start = 9.dp, top = 6.dp),
            color = color.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Bold)

        if (empty) {
            Ico(R.drawable.ic_add, if (compact) 28.dp else 36.dp, Modifier.align(Alignment.Center), alpha = 0.7f)
        } else {
            // ícone e nome empilhados no centro: nunca se sobrepõem, o nome trunca com reticências
            Column(
                Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Ico(R.drawable.ic_wave_a, if (compact) 26.dp else 34.dp, alpha = if (active) 0.25f else 1f)
                Spacer(Modifier.height(4.dp))
                Text(pad.name.ifBlank { "Pad $number" }, color = Color.White, fontSize = if (compact) 10.sp else 12.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                if (pad.volume > 1f) Text("+${((pad.volume - 1f) * 100).toInt()}%", color = color, fontSize = 9.sp)
            }
        }

        // Menu contextual (animação nativa de escala/fade) com exatamente duas opções
        if (menu) DropdownMenu(expanded = true, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Editar") },
                leadingIcon = { Ico(R.drawable.ic_scissors, 22.dp) },
                onClick = { menu = false; onEdit() }
            )
            DropdownMenuItem(
                text = { Text("Trocar Áudio") },
                leadingIcon = { Ico(R.drawable.ic_sync, 22.dp) },
                onClick = { menu = false; onSwap() }
            )
        }
    }
}

/** Pulso + onda sonora ativa. Existe apenas enquanto o pad toca. */
@Composable
private fun ActivePadOverlay(color: Color) {
    val inf = rememberInfiniteTransition(label = "padWave")
    val phase = inf.animateFloat(0f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing)), label = "ph")
    Canvas(Modifier.fillMaxSize()) {
        val p = phase.value
        drawCircle(color.copy(alpha = 0.35f * (1f - p)), radius = size.minDimension * (0.2f + 0.45f * p), center = center)
        val n = 9
        val w = size.width / (n * 2.2f)
        for (i in 0 until n) {
            val h = size.height * (0.12f + 0.28f * abs(sin((p * 2f + i * 0.35f) * 3.14159f)))
            drawRoundRect(
                color.copy(alpha = 0.85f),
                Offset(size.width * 0.5f + (i - n / 2f) * w * 2.2f, size.height * 0.5f - h / 2),
                Size(w, h), CornerRadius(w / 2)
            )
        }
    }
}
