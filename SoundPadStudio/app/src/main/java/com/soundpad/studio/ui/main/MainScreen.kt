package com.soundpad.studio.ui.main

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.soundpad.studio.R
import com.soundpad.studio.data.LookSettings
import com.soundpad.studio.ui.components.Ico
import com.soundpad.studio.ui.editor.EditorDialog
import com.soundpad.studio.ui.splash.SplashScreen
import com.soundpad.studio.ui.theme.LocalPalette
import com.soundpad.studio.ui.theme.ParticleField

/** Ações que dependem da Activity (seletores de arquivo, permissões). Imutável: não causa recomposição. */
@Immutable
class UiActions(
    val pickAudio: (Int) -> Unit,
    val toggleRecord: () -> Unit,
    val toggleLive: () -> Unit,
    val pickWallpaper: () -> Unit,
    val pickFont: () -> Unit
)

private class NavItem(@DrawableRes val icon: Int, val label: String)
private val NavItems = listOf(
    NavItem(R.drawable.ic_grid, "Mesa"),
    NavItem(R.drawable.ic_mic, "Voz"),
    NavItem(R.drawable.ic_eq, "Áudio"),
    NavItem(R.drawable.ic_settings, "Ajustes")
)

/** Casca do app: fundo (gradiente/wallpaper), 4 abas com navegação inferior e diálogos globais. */
@Composable
fun MainScreen(vm: MainViewModel, actions: UiActions) {
    val ui by vm.ui.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Int?>(null) }
    var previewIntro by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()   // preservado ao trocar de aba
    BackHandler(enabled = tab != 0) { tab = 0 }

    Box(Modifier.fillMaxSize()) {
        AppBackground(vm, ui.settings.look)
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.weight(1f)) {
                Crossfade(tab, animationSpec = tween(160), label = "tab") { t ->
                    when (t) {
                        0 -> HomeScreen(vm, ui, gridState, actions) { editing = it }
                        1 -> VoiceScreen(vm, ui, actions)
                        2 -> AudioScreen(vm, ui)
                        else -> SettingsScreen(vm, ui, actions) { previewIntro = true }
                    }
                }
            }
            BottomNav(tab) { tab = it }
        }

        editing?.let { EditorDialog(vm, it) { editing = null } }
        if (ui.recordedFile != null) AssignDialog(ui, vm)
        if (ui.liveWarning) LiveWarningDialog(vm)
        if (previewIntro) Box(Modifier.fillMaxSize()) {
            SplashScreen(ui.settings.introStyle, onStart = { vm.playIntroSound() }, onFinished = { previewIntro = false })
        }
    }
}

/** Fundo em camadas: gradiente do preset -> wallpaper (Crop) -> escurecimento ajustável -> faixas de proteção -> partículas. */
@Composable
private fun AppBackground(vm: MainViewModel, look: LookSettings) {
    val pal = LocalPalette.current
    val wall by vm.wallpaper.collectAsState()
    val brush = remember(pal.bg, pal.bg2) { Brush.verticalGradient(0f to pal.bg2, 0.4f to pal.bg, 1f to pal.bg) }
    Box(Modifier.fillMaxSize().background(brush))
    val bmp = wall
    if (bmp != null && look.wallpaper != null) {
        val img = remember(bmp) { bmp.asImageBitmap() }
        Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = look.dim)))
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.22f to Color.Transparent, 0.78f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f))
            )
        )
    }
    if (look.particles) ParticleField(Modifier.fillMaxSize())
}

@Composable
private fun BottomNav(selected: Int, onSelect: (Int) -> Unit) {
    val pal = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().background(pal.surface.copy(alpha = 0.97f)).padding(top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavItems.forEachIndexed { i, item ->
            val sel = i == selected
            Column(
                Modifier.weight(1f).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.width(60.dp).height(30.dp).clip(RoundedCornerShape(15.dp))
                        .background(if (sel) pal.primary.copy(alpha = 0.22f) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) { Ico(item.icon, 22.dp, alpha = if (sel) 1f else 0.55f) }
                Spacer(Modifier.height(2.dp))
                Text(item.label, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) pal.primary else pal.muted, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssignDialog(ui: UiState, vm: MainViewModel) {
    AlertDialog(
        onDismissRequest = vm::discardRecording,
        title = { Text("Atribuir gravação a qual pad?") },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ui.pads.take(ui.settings.gridSize).forEach { p ->
                    FilterChip(selected = p.isEmpty, onClick = { vm.assignRecording(p.id) }, label = { Text("${p.id + 1}") })
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = vm::discardRecording) { Text("Descartar") } }
    )
}
