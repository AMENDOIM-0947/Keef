package com.soundpad.studio.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.soundpad.studio.data.AppTheme
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private class Particle(val x: Float, val y: Float, val speed: Float, val size: Float, val phase: Float, val colorIdx: Int)

/** Partículas temáticas sutis: pontos neon (Estúdio), brasas (Halloween), neve (Natal), confete (Ano Novo). */
@Composable
fun ParticleField(theme: AppTheme, modifier: Modifier = Modifier) {
    val parts = remember {
        List(46) {
            Particle(Random.nextFloat(), Random.nextFloat(), 0.02f + Random.nextFloat() * 0.06f,
                1.5f + Random.nextFloat() * 3.5f, Random.nextFloat() * 6.28f, Random.nextInt(6))
        }
    }
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { n -> if (last != 0L) t += (n - last) / 1e9f; last = n }
    }
    val pal = LocalPalette.current
    Canvas(modifier) {
        val time = t
        val falling = theme == AppTheme.CHRISTMAS || theme == AppTheme.NEWYEAR
        for (p in parts) {
            val prog = (p.y + time * p.speed * (if (theme == AppTheme.NEWYEAR) 1.6f else 1f)) % 1f
            val yy = (if (falling) prog else 1f - prog) * size.height
            val xx = (p.x + sin(time * 0.6f + p.phase) * 0.025f) * size.width
            val r = p.size * density
            when (theme) {
                AppTheme.CHRISTMAS -> drawCircle(Color.White.copy(alpha = 0.55f), r * 0.8f, Offset(xx, yy))
                AppTheme.HALLOWEEN -> drawCircle(
                    pal.primary.copy(alpha = (0.15f + 0.5f * (1f - prog)).coerceIn(0f, 0.65f)), r * 0.7f, Offset(xx, yy)
                )
                AppTheme.NEWYEAR -> rotate(time * 120f * (p.phase - 3f) / 3f, Offset(xx, yy)) {
                    drawRect(pal.pads[p.colorIdx % pal.pads.size].copy(alpha = 0.7f),
                        Offset(xx - r, yy - r * 0.5f), Size(r * 2f, r))
                }
                AppTheme.STUDIO -> drawCircle(
                    pal.pads[p.colorIdx % pal.pads.size].copy(alpha = (0.12f + 0.22f * sin(time + p.phase).let { it * it })),
                    r, Offset(xx, yy)
                )
            }
        }
    }
}
