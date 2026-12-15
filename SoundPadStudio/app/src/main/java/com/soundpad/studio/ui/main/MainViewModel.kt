package com.soundpad.studio.ui.main

import android.app.Application
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.soundpad.studio.audio.*
import com.soundpad.studio.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class UiState(
    val loaded: Boolean = false,
    val pads: List<PadConfig> = List(20) { PadConfig(it) },
    val settings: AppSettings = AppSettings(),
    val profiles: List<EqProfile> = EqPresets.builtIn,
    val musicPlaying: Boolean = false,
    val recording: Boolean = false,
    val recordedFile: String? = null,
    // Voz ao vivo
    val liveOn: Boolean = false,
    val liveMuted: Boolean = false,
    val liveWarning: Boolean = false,
    val liveInput: String = "",
    val liveLatencyMs: Int = 0,
    val route: RouteInfo = RouteInfo()
)

@OptIn(FlowPreview::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)
    private val engine = AudioEngine()
    private val music = ThemeMusic(app)
    private val recorder = QuickRecorder(app)
    private val appCtx: Application = app
    private val live = LiveVoiceEngine(app)
    val liveLevel = live.level
    private val deviceCb = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) = refreshRoute()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) = refreshRoute()
    }
    private val pcmCache = ConcurrentHashMap<String, ShortArray>()
    private val audioDir = File(app.filesDir, "audio").apply { mkdirs() }

    private val _ui = MutableStateFlow(UiState())
    val ui = _ui.asStateFlow()
    val active = engine.active
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    init {
        engine.start()
        live.onEvent = { _messages.tryEmit(it) }
        live.onFatal = { msg -> _messages.tryEmit(msg); markLiveStopped() }
        appCtx.getSystemService(AudioManager::class.java)
            ?.registerAudioDeviceCallback(deviceCb, Handler(Looper.getMainLooper()))
        refreshRoute()
        viewModelScope.launch {
            val snap = withContext(Dispatchers.IO) { repo.load() }
            var pads = List(20) { i -> snap.pads.firstOrNull { it.id == i } ?: PadConfig(i) }
            withContext(Dispatchers.Default) {
                for (p in pads) {
                    val path = p.audioPath ?: continue
                    if (File(path).exists() && !pcmCache.containsKey(path)) AudioDecoder.decode(path)?.let { pcmCache[path] = it }
                }
            }
            pads = pads.map { if (it.audioPath != null && !pcmCache.containsKey(it.audioPath)) PadConfig(it.id) else it }
            _ui.value = UiState(true, pads, snap.settings, EqPresets.builtIn + snap.customProfiles)
            music.setVolume(snap.settings.musicVolume)
            music.setMuted(snap.settings.musicMuted)
            applyParams()
            // Auto-save (debounce) de tudo: pads, cortes, fades, volumes, perfis de EQ, fonte e tema
            _ui.filter { it.loaded }.debounce(500).collect {
                withContext(Dispatchers.IO) { repo.save(it.pads, it.profiles.filter { p -> !p.builtIn }, it.settings) }
            }
        }
    }

    // ---------- Configurações ----------
    fun edit(f: (AppSettings) -> AppSettings) {
        _ui.update { it.copy(settings = f(it.settings)) }
        applyParams()
    }

    private fun applyParams() {
        val s = _ui.value.settings
        engine.setParams(
            FxParams(s.masterVolume, s.pitchSemi, s.speed, s.eqEnabled, s.eqGains, s.distEnabled, s.distMode,
                s.driveDb, s.bits, s.downsample, s.distMix, s.gateEnabled, s.gateDb)
        )
        pushLive()
    }

    fun setTheme(t: AppTheme) {
        edit { it.copy(theme = t) }
        val playing = music.play(t)
        _ui.update { it.copy(musicPlaying = playing) }
        if (t != AppTheme.STUDIO && !playing) _messages.tryEmit("Adicione o MP3 do tema em res/raw (theme_*.mp3)")
    }

    fun toggleMusic() { val p = music.togglePause(); _ui.update { it.copy(musicPlaying = p) } }
    fun setMusicVolume(v: Float) { music.setVolume(v); edit { it.copy(musicVolume = v) } }
    fun toggleMute() { val m = !_ui.value.settings.musicMuted; music.setMuted(m); edit { it.copy(musicMuted = m) } }

    // ---------- Pads ----------
    fun trigger(id: Int) {
        val pad = _ui.value.pads[id]
        val pcm = pad.audioPath?.let { pcmCache[it] } ?: return
        engine.play(id, pcm, pad, _ui.value.settings.overlap)
    }

    fun preview(cfg: PadConfig) {
        val pcm = cfg.audioPath?.let { pcmCache[it] } ?: return
        engine.play(cfg.id, pcm, cfg, overlap = false)
    }

    fun stopAll() = engine.stopAll(80)

    fun updatePad(p: PadConfig) = _ui.update { st -> st.copy(pads = st.pads.map { if (it.id == p.id) p else it }) }

    fun clearPad(id: Int) {
        val old = _ui.value.pads[id].audioPath
        engine.stopAll(20)
        updatePad(PadConfig(id))
        if (old != null) { pcmCache.remove(old); File(old).delete() }
    }

    fun peaks(path: String, bins: Int): FloatArray? = pcmCache[path]?.let { AudioDecoder.peaks(it, bins) }
    fun durationMs(path: String): Long = pcmCache[path]?.let { AudioDecoder.durationMs(it) } ?: 0L

    /** Importa MP3/OGG: copia para a pasta privada (nunca perde o caminho), decodifica e vincula ao pad. */
    fun importToPad(padId: Int, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val cr = getApplication<Application>().contentResolver
            val name = cr.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getColumnIndex(OpenableColumns.DISPLAY_NAME).let { i -> if (i >= 0) c.getString(i) else null } else null
            } ?: "audio"
            val mime = cr.getType(uri).orEmpty()
            val ext = name.substringAfterLast('.', "").lowercase()
            val isOgg = ext == "ogg" || mime.contains("ogg")
            val isMp3 = ext == "mp3" || mime == "audio/mpeg"
            if (!isOgg && !isMp3) { _messages.tryEmit("Formato não suportado. Use MP3 ou OGG."); return@launch }
            val dest = File(audioDir, "pad${padId}_${System.currentTimeMillis()}.${if (isOgg) "ogg" else "mp3"}")
            val ok = runCatching { cr.openInputStream(uri)!!.use { i -> dest.outputStream().use { o -> i.copyTo(o) } } }.isSuccess
            if (!ok) { dest.delete(); _messages.tryEmit("Não foi possível ler o arquivo."); return@launch }
            attach(padId, dest, name)
        }
    }

    private suspend fun attach(padId: Int, file: File, display: String) {
        val pcm = withContext(Dispatchers.Default) { AudioDecoder.decode(file.absolutePath) }
        if (pcm == null) { file.delete(); _messages.tryEmit("Não foi possível decodificar o áudio."); return }
        val old = _ui.value.pads[padId].audioPath
        pcmCache[file.absolutePath] = pcm
        if (old != null && old != file.absolutePath) { pcmCache.remove(old); File(old).delete() } // remove o áudio anterior
        val dur = AudioDecoder.durationMs(pcm)
        _ui.update { st ->
            st.copy(pads = st.pads.map {
                if (it.id == padId) it.copy(
                    audioPath = file.absolutePath, name = display.substringBeforeLast('.').take(14),
                    durationMs = dur, trimStartMs = 0, trimEndMs = 0, fadeInMs = 0, fadeOutMs = 0
                ) else it
            })
        }
    }

    // ---------- Gravador ----------
    fun startRecording() {
        if (_ui.value.liveOn) { _messages.tryEmit("Desligue a voz ao vivo para gravar."); return }
        val f = File(audioDir, "rec_${System.currentTimeMillis()}.m4a")
        if (recorder.start(f)) _ui.update { it.copy(recording = true) }
        else _messages.tryEmit("Não foi possível iniciar a gravação.")
    }

    fun stopRecording() {
        val f = recorder.stop()
        _ui.update { it.copy(recording = false, recordedFile = f?.absolutePath) }
        if (f == null) _messages.tryEmit("Gravação muito curta.")
    }

    fun assignRecording(padId: Int) {
        val p = _ui.value.recordedFile ?: return
        viewModelScope.launch { attach(padId, File(p), "Rec ${padId + 1}.m4a"); _ui.update { it.copy(recordedFile = null) } }
    }

    fun discardRecording() { _ui.value.recordedFile?.let { File(it).delete() }; _ui.update { it.copy(recordedFile = null) } }

    // ---------- EQ ----------
    fun selectProfile(id: String) {
        val p = _ui.value.profiles.firstOrNull { it.id == id } ?: return
        edit { it.copy(activeEq = id, eqGains = p.gains) }
    }

    fun setBand(i: Int, v: Float) = edit { s ->
        s.copy(activeEq = "custom_live", eqGains = s.eqGains.mapIndexed { idx, g -> if (idx == i) v else g })
    }

    fun saveProfile(name: String) {
        val id = UUID.randomUUID().toString()
        val p = EqProfile(id, name.ifBlank { "Meu perfil" }, _ui.value.settings.eqGains)
        _ui.update { it.copy(profiles = it.profiles + p) }
        edit { it.copy(activeEq = id) }
    }

    fun renameProfile(id: String, name: String) =
        _ui.update { st -> st.copy(profiles = st.profiles.map { if (it.id == id && !it.builtIn) it.copy(name = name) else it }) }

    fun deleteProfile(id: String) {
        _ui.update { st -> st.copy(profiles = st.profiles.filter { it.id != id || it.builtIn }) }
        if (_ui.value.settings.activeEq == id) selectProfile("flat")
    }

    // ---------- Voz ao vivo ----------
    private fun pushLive() {
        val st = _ui.value
        val s = st.settings.live
        live.params = LiveParams(
            s.inGain, s.outGain, s.pitchSemi, s.robotMix, s.robotHz, s.eqGains,
            s.gateEnabled, s.gateDb, s.compEnabled, s.compDb, s.compRatio, s.guard, st.liveMuted
        )
    }

    /** Edita a configuração ao vivo; [custom] marca o preset como "custom" quando o usuário mexe à mão. */
    fun editLive(custom: Boolean = true, f: (LiveSettings) -> LiveSettings) =
        edit { it.copy(live = f(it.live).let { l -> if (custom) l.copy(preset = "custom") else l }) }

    fun applyLivePreset(id: String) {
        val p = VoicePresets.all.firstOrNull { it.id == id } ?: return
        editLive(custom = false) {
            it.copy(preset = id, pitchSemi = p.pitch, robotMix = p.robotMix, robotHz = p.robotHz, eqGains = p.eq,
                compEnabled = p.comp, compDb = p.compDb, compRatio = p.compRatio)
        }
    }

    fun toggleLiveMute() { _ui.update { it.copy(liveMuted = !it.liveMuted) }; pushLive() }
    fun dismissLiveWarning() = _ui.update { it.copy(liveWarning = false) }

    private fun refreshRoute() {
        val r = AudioRoute.current(appCtx)
        val prev = _ui.value.route
        _ui.update { it.copy(route = r) }
        // Saída externa sumiu com o live ligado: o som cairia no alto-falante do celular => microfonia.
        if (_ui.value.liveOn && prev.hasExternal && !r.hasExternal) {
            stopLive()
            _messages.tryEmit("Saída externa desconectada — voz ao vivo desligada para evitar microfonia.")
        }
    }

    /** As permissões já devem ter sido concedidas pela Activity. */
    fun requestLive(force: Boolean = false) {
        if (_ui.value.liveOn) return
        if (_ui.value.recording) { _messages.tryEmit("Pare a gravação antes de ligar a voz ao vivo."); return }
        if (!force && !_ui.value.route.hasExternal) { _ui.update { it.copy(liveWarning = true) }; return }
        _ui.update { it.copy(liveWarning = false) }
        pushLive()
        val svc = Intent(appCtx, LiveVoiceService::class.java)
        runCatching { ContextCompat.startForegroundService(appCtx, svc) }
        if (live.start(_ui.value.settings.live.systemFx)) {
            _ui.update { it.copy(liveOn = true, liveInput = live.inputLabel, liveLatencyMs = live.latencyMs) }
        } else {
            appCtx.stopService(svc)
            _messages.tryEmit("Não foi possível iniciar o microfone ao vivo.")
        }
    }

    fun stopLive() { live.stop(); markLiveStopped() }

    private fun markLiveStopped() {
        appCtx.stopService(Intent(appCtx, LiveVoiceService::class.java))
        _ui.update { it.copy(liveOn = false) }
    }

    override fun onCleared() {
        runCatching { appCtx.getSystemService(AudioManager::class.java)?.unregisterAudioDeviceCallback(deviceCb) }
        live.stop(); markLiveStopped()
        engine.release(); music.release()
    }
}
