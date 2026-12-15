package com.soundpad.studio.ui.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.data.IntroStyle
import com.soundpad.studio.ui.theme.ParticleField
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val Cyan = Color(0xFF00E5FF)
private val Purple = Color(0xFFB400FF)

/** Introdução escolhida nas configurações. Toque na tela para pular. */
@Composable
fun SplashScreen(style: IntroStyle, onStart: () -> Unit, onFinished: () -> Unit) {
    val start by rememberUpdatedState(onStart)
    val finish by rememberUpdatedState(onFinished)
    var done by remember { mutableStateOf(false) }
    fun end() { if (!done) { done = true; finish() } }

    LaunchedEffect(style) {
        start()
        delay(when (style) { IntroStyle.PULSE -> 2500L; IntroStyle.WAVE -> 3000L; IntroStyle.MINIMAL -> 2400L })
        end()
    }
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { end() } }) {
        when (style) {
            IntroStyle.PULSE -> PulseIntro()
            IntroStyle.WAVE -> WaveIntro()
            IntroStyle.MINIMAL -> MinimalIntro()
        }
    }
}

@Composable
private fun Logo(modifier: Modifier) =
    Image(painterResource(R.drawable.logo), "SoundPad Studio", modifier)

/** Intro 1 — impacto: logo "bate" na tela, flash, ondas de choque e raios. */
@Composable
private fun PulseIntro() {
    val scale = remember { Animatable(2.4f) }
    val alpha = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    val ring1 = remember { Animatable(0f) }
    val ring2 = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(140)) }
        launch { scale.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium)) }
        delay(170)
        launch { flash.snapTo(0.7f); flash.animateTo(0f, tween(520)) }
        launch { shake.snapTo(1f); shake.animateTo(0f, tween(520, easing = LinearOutSlowInEasing)) }
        launch { ring1.animateTo(1f, tween(1000, easing = FastOutSlowInEasing)) }
        launch { delay(220); ring2.animateTo(1f, tween(1000, easing = FastOutSlowInEasing)) }
        launch { delay(450); title.animateTo(1f, tween(500)) }
    }
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF1B0F3A), Color(0xFF05050C)))),
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height / 2)
            val maxR = size.maxDimension * 0.6f
            for ((p, w) in listOf(ring1.value to 6f, ring2.value to 3f)) {
                if (p > 0f && p < 1f) drawCircle(lerp(Cyan, Purple, p).copy(alpha = (1f - p) * 0.9f), p * maxR + 80.dp.toPx(),
                    c, style = Stroke(w.dp.toPx() * (1f - p) + 1f))
            }
            val p = ring1.value
            if (p > 0f && p < 1f) for (i in 0 until 28) {
                val a = i * (2 * PI / 28).toFloat()
                val r0 = 110.dp.toPx() + p * maxR * 0.7f
                val len = (1f - p) * 46.dp.toPx()
                drawLine(Cyan.copy(alpha = (1f - p) * 0.8f), c + Offset(cos(a) * r0, sin(a) * r0),
                    c + Offset(cos(a) * (r0 + len), sin(a) * (r0 + len)), strokeWidth = 3.dp.toPx())
            }
        }
        Logo(Modifier.size(280.dp).graphicsLayer {
            scaleX = scale.value; scaleY = scale.value; this.alpha = alpha.value
            translationX = sin(shake.value * 38f) * shake.value * 14.dp.toPx()
        })
        Canvas(Modifier.fillMaxSize()) { drawRect(Color.White.copy(alpha = flash.value * 0.55f)) }
        Text("SOUNDPAD STUDIO", Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp).graphicsLayer { this.alpha = title.value },
            color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp, letterSpacing = 7.sp)
    }
}

/** Intro 2 — neon: anéis sonoros concêntricos pulsando, partículas e equalizador animado. */
@Composable
private fun WaveIntro() {
    val scale = remember { Animatable(0.15f) }
    val alpha = remember { Animatable(0f) }
    val rot = remember { Animatable(-12f) }
    val inf = rememberInfiniteTransition(label = "wave")
    val phase by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "phase")
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(500)) }
        launch { rot.animateTo(0f, spring(0.5f, Spring.StiffnessVeryLow)) }
        launch { scale.animateTo(1f, spring(dampingRatio = 0.36f, stiffness = Spring.StiffnessLow)) }
    }
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF1A1040), Color(0xFF05050C)))),
        contentAlignment = Alignment.Center) {
        ParticleField(Modifier.fillMaxSize(), 40)
        Canvas(Modifier.fillMaxSize()) {
            val maxR = size.maxDimension * 0.55f
            val c = Offset(size.width / 2, size.height / 2)
            for (k in 0 until 5) {
                val p = (phase + k / 5f) % 1f
                drawCircle(lerp(Cyan, Purple, p).copy(alpha = (1f - p) * 0.55f * alpha.value), p * maxR + 90.dp.toPx(), c,
                    style = Stroke((4f - 3f * p).dp.toPx()))
            }
            // equalizador neon na base
            val bars = 25; val bw = size.width / (bars * 1.6f)
            for (i in 0 until bars) {
                val h = size.height * 0.16f * (0.15f + 0.85f * abs(sin((phase * 2f + i * 0.32f) * PI.toFloat()))) * alpha.value
                val x = (i + 0.3f) * size.width / bars
                drawRoundRect(lerp(Cyan, Purple, i / (bars - 1f)).copy(alpha = 0.85f), Offset(x, size.height - 70.dp.toPx() - h),
                    Size(bw, h), CornerRadius(bw / 2))
            }
        }
        val beat = 1f + 0.025f * sin(phase * 4f * PI.toFloat())
        Logo(Modifier.size(280.dp).graphicsLayer {
            scaleX = scale.value * beat; scaleY = scale.value * beat; this.alpha = alpha.value; rotationZ = rot.value
        })
    }
}

/** Intro 3 — minimalista: fade suave, linha fina que cresce e tipografia limpa. */
@Composable
private fun MinimalIntro() {
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.9f) }
    val line = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, tween(900)) }
        launch { scale.animateTo(1f, tween(1200, easing = FastOutSlowInEasing)) }
        launch { delay(500); line.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
        launch { delay(800); title.animateTo(1f, tween(700)) }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF07070C)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Logo(Modifier.size(200.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value; this.alpha = alpha.value })
            Spacer(Modifier.height(28.dp))
            Box(Modifier.width((140f * line.value).dp).height(2.dp).background(Brush.horizontalGradient(listOf(Cyan, Purple))))
            Spacer(Modifier.height(18.dp))
            Text("SOUNDPAD STUDIO", Modifier.graphicsLayer { this.alpha = title.value },
                color = Color.White.copy(alpha = 0.9f), fontWeight = FontWeight.Light, fontSize = 14.sp, letterSpacing = 9.sp)
        }
    }
}
