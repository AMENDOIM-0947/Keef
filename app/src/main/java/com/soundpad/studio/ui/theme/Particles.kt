package com.soundpad.studio.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.sin
import kotlin.random.Random

private class Particle(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float, val colorIdx: Int)

/**
 * Partículas neon sutis. Otimizações: camada gráfica própria (o redesenho por frame não invalida o conteúdo por cima),
 * o tempo é lido só na fase de desenho (zero recomposição) e a lista de partículas é criada uma única vez.
 */
@Composable
fun ParticleField(modifier: Modifier = Modifier, count: Int = 24) {
    val parts = remember(count) {
        List(count) {
            Particle(Random.nextFloat(), Random.nextFloat(), 0.015f + Random.nextFloat() * 0.04f,
                1.2f + Random.nextFloat() * 2.8f, Random.nextFloat() * 6.28f, Random.nextInt(6))
        }
    }
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { n -> if (last != 0L) time.floatValue += (n - last) / 1e9f; last = n }
    }
    val pal = LocalPalette.current
    Canvas(modifier.graphicsLayer()) {
        val t = time.floatValue
        for (p in parts) {
            val prog = (p.y + t * p.speed) % 1f
            val yy = (1f - prog) * size.height
            val xx = (p.x + sin(t * 0.5f + p.phase) * 0.02f) * size.width
            val tw = sin(t + p.phase).let { it * it }
            drawCircle(pal.pads[p.colorIdx % pal.pads.size].copy(alpha = 0.10f + 0.20f * tw), p.size * density, Offset(xx, yy))
        }
    }
}
