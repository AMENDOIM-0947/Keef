package com.soundpad.studio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.soundpad.studio.ui.main.MainScreen
import com.soundpad.studio.ui.main.MainViewModel
import com.soundpad.studio.ui.splash.SplashScreen
import com.soundpad.studio.ui.theme.SoundPadTheme

private fun hasPermission(ctx: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED

/** Permissões da voz ao vivo: mic (obrigatória) + Bluetooth (Android 12+) + notificação do serviço (Android 13+). */
private fun livePermissions(): List<String> = buildList {
    add(Manifest.permission.RECORD_AUDIO)
    if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
}

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val ui by vm.ui.collectAsState()
            val ctx = LocalContext.current
            var splashDone by rememberSaveable { mutableStateOf(false) }
            var pendingPad by remember { mutableIntStateOf(-1) }

            // Seletor de arquivos filtrado somente para MP3 e OGG
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null && pendingPad >= 0) vm.importToPad(pendingPad, uri)
            }
            val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
                if (ok) vm.startRecording()
                else Toast.makeText(ctx, "Permissão de microfone negada", Toast.LENGTH_SHORT).show()
            }
            val livePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                if (hasPermission(ctx, Manifest.permission.RECORD_AUDIO)) vm.requestLive()
                else Toast.makeText(ctx, "Permissão de microfone negada", Toast.LENGTH_SHORT).show()
            }
            LaunchedEffect(Unit) { vm.messages.collect { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() } }
            // A música de fundo só entra depois da introdução (idempotente)
            LaunchedEffect(splashDone, ui.loaded) { if (splashDone && ui.loaded) vm.onIntroFinished() }

            val onLiveToggle: () -> Unit = {
                if (ui.liveOn) {
                    vm.stopLive()
                } else {
                    val missing = livePermissions().filter { !hasPermission(ctx, it) }
                    if (missing.isEmpty()) vm.requestLive() else livePermissionLauncher.launch(missing.toTypedArray())
                }
            }

            SoundPadTheme(ui.settings.font) {
                Box(Modifier.fillMaxSize().background(Color(0xFF05050C))) {
                    // a intro só começa depois que as configurações (intro escolhida) foram carregadas
                    if (ui.loaded) {
                        AnimatedVisibility(
                            visible = splashDone,
                            enter = fadeIn(tween(700)) + scaleIn(tween(700), initialScale = 0.94f)
                        ) {
                            MainScreen(
                                vm,
                                onPick = { id ->
                                    pendingPad = id
                                    picker.launch(arrayOf("audio/mpeg", "audio/ogg", "application/ogg"))
                                },
                                onRecordToggle = {
                                    if (ui.recording) vm.stopRecording()
                                    else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onLiveToggle = onLiveToggle
                            )
                        }
                        AnimatedVisibility(
                            visible = !splashDone,
                            exit = fadeOut(tween(700)) + scaleOut(tween(700), targetScale = 1.12f)
                        ) {
                            SplashScreen(ui.settings.introStyle, onStart = { vm.playIntroSound() }, onFinished = { splashDone = true })
                        }
                    }
                }
            }
        }
    }
}
