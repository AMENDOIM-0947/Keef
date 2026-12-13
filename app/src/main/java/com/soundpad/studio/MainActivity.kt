package com.soundpad.studio

import android.Manifest
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.soundpad.studio.ui.main.MainScreen
import com.soundpad.studio.ui.main.MainViewModel
import com.soundpad.studio.ui.splash.SplashScreen
import com.soundpad.studio.ui.theme.SoundPadTheme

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
                if (ok) vm.startRecording() else Toast.makeText(ctx, "Permissão de microfone negada", Toast.LENGTH_SHORT).show()
            }
            LaunchedEffect(Unit) { vm.messages.collect { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() } }

            SoundPadTheme(ui.settings.theme, ui.settings.font) {
                Box(Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = splashDone,
                        enter = fadeIn(tween(700)) + scaleIn(tween(700), initialScale = 0.92f)
                    ) {
                        MainScreen(
                            vm,
                            onPick = { id ->
                                pendingPad = id
                                picker.launch(arrayOf("audio/mpeg", "audio/ogg", "application/ogg"))
                            },
                            onRecordToggle = {
                                if (ui.recording) vm.stopRecording() else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        )
                    }
                    AnimatedVisibility(
                        visible = !splashDone,
                        exit = fadeOut(tween(700)) + scaleOut(tween(700), targetScale = 1.15f)
                    ) { SplashScreen { splashDone = true } }
                }
            }
        }
    }
}
