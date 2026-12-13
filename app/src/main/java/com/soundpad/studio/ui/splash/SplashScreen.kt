package com.soundpad.studio.ui.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.soundpad.studio.R
import com.soundpad.studio.data.AppTheme
import com.soundpad.studio.ui.theme.ParticleField
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private val Cyan = Color(0xFF00E5FF)
private val Purple = Color(0xFFB400FF)

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val scale = remember { Animatable(0.15f) }
    val alpha = remember { Animatable(0f) }
    val rot = remember { Animatable(-12f) }
    val inf = rememberInfiniteTransition(label = "splash")
    val phase by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "phase")

    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(500)) }
        launch { rot.animateTo(0f, spring(0.5f, Spring.StiffnessVeryLow)) }
        launch { scale.animateTo(1f, spring(dampingRatio = 0.36f, stiffness = Spring.StiffnessLow)) }
        delay(3000)
        onFinished()
    }

    Box(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF1A1040), Color(0xFF05050C)))),
        contentAlignment = Alignment.Center
    ) {
        ParticleField(AppTheme.STUDIO, Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            val maxR = size.maxDimension * 0.55f
            val c = Offset(size.width / 2, size.height / 2)
            for (k in 0 until 5) {
                val p = (phase + k / 5f) % 1f
                drawCircle(
                    lerp(Cyan, Purple, p).copy(alpha = (1f - p) * 0.55f * alpha.value),
                    radius = p * maxR + 90.dp.toPx(), center = c,
                    style = Stroke(width = (4f - 3f * p).dp.toPx())
                )
            }
        }
        val beat = 1f + 0.025f * sin(phase * 2f * PI.toFloat() * 2f)
        Image(
            painterResource(R.drawable.logo), contentDescription = "SoundPad Studio",
            modifier = Modifier.size(280.dp).graphicsLayer {
                scaleX = scale.value * beat; scaleY = scale.value * beat
                this.alpha = alpha.value; rotationZ = rot.value
            }
        )
    }
}
