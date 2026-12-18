package com.soundpad.studio.music

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

/**
 * Downloads de áudio em segundo plano (até 2 simultâneos), em blocos com cabeçalho Range
 * (evita o limite de velocidade do YouTube e permite mostrar progresso real).
 * Os arquivos ficam em Android/data/<pacote>/files/Music (sem permissão de armazenamento).
 */
object DownloadHub {
    private const val CHUNK = 1_048_576L
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sem = Semaphore(2)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val _states = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val states: StateFlow<Map<String, DownloadState>> = _states.asStateFlow()

    fun init(ctx: Context) { app = ctx.applicationContext }

    fun dir(): File =
        app.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: File(app.filesDir, "downloads").apply { mkdirs() }

    private fun setState(id: String, s: DownloadState?) = _states.update { m -> if (s == null) m - id else m + (id to s) }

    fun enqueue(track: Track) {
        if (MusicLibrary.localPathFor(track.id) != null) { MusicEvents.emit("“${track.title}” já está baixada."); return }
        if (jobs.containsKey(track.id)) return
        setState(track.id, DownloadState(DlStatus.QUEUED, track = track))
        runCatching { ContextCompat.startForegroundService(app, Intent(app, DownloadService::class.java)) }
        jobs[track.id] = scope.launch {
            try {
                sem.withPermit { download(track) }
                setState(track.id, null)
                MusicEvents.emit("Download concluído: ${track.title}")
            } catch (e: CancellationException) {
                setState(track.id, null)
                throw e
            } catch (e: Exception) {
                setState(track.id, DownloadState(DlStatus.ERROR, 0f, e.message, track))
                MusicEvents.emit("Falha ao baixar “${track.title}”: ${e.message ?: "erro de rede"}")
            } finally {
                jobs.remove(track.id)
            }
        }
    }

    fun cancel(id: String) { jobs[id]?.cancel(); setState(id, null) }
    fun dismissError(id: String) = setState(id, null)

    private suspend fun download(track: Track) {
        setState(track.id, DownloadState(DlStatus.RUNNING, 0f, track = track))
        val r = YtClient.resolveAudio(track.id)
        val safe = track.title.replace(Regex("[^A-Za-z0-9 _.-]"), "").trim().take(60).ifBlank { "musica" }
        val dest = File(dir().apply { mkdirs() }, "$safe [${track.id}].${r.ext}")
        val part = File(dest.path + ".part")
        part.delete()
        var offset = 0L
        var total = -1L
        var lastReported = -1
        try {
            part.outputStream().use { out ->
                while (true) {
                    coroutineContext.ensureActive()
                    val req = okhttp3.Request.Builder().url(r.url).header("User-Agent", YtClient.UA)
                        .header("Range", "bytes=$offset-${offset + CHUNK - 1}").build()
                    var got = 0L
                    var whole = false
                    YtClient.http.newCall(req).execute().use { resp ->
                        if (resp.code == 416) { whole = true; return@use }          // além do fim: terminou
                        if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                        val range = resp.header("Content-Range")
                        if (range != null) total = range.substringAfter('/').toLongOrNull() ?: total
                        else if (resp.code == 200) { total = resp.body?.contentLength() ?: -1L; whole = true } // servidor ignorou o Range
                        val body = resp.body ?: throw IOException("Resposta vazia")
                        body.byteStream().use { input ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                coroutineContext.ensureActive()
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                got += n
                                if (total > 0) {
                                    val pct = (((offset + got) * 100) / total).toInt()
                                    if (pct != lastReported) { lastReported = pct; setState(track.id, DownloadState(DlStatus.RUNNING, pct / 100f, track = track)) }
                                }
                            }
                        }
                    }
                    offset += got
                    if (whole || got == 0L || (total in 1..offset)) break
                }
            }
            if (offset < 1024) throw IOException("Arquivo vazio")
            dest.delete()
            if (!part.renameTo(dest)) throw IOException("Não foi possível salvar o arquivo")
        } catch (e: Exception) {
            part.delete()
            throw e
        }
        MusicLibrary.addDownload(DownloadedTrack(track, dest.absolutePath, dest.length(), r.ext, System.currentTimeMillis()))
    }

    fun delete(id: String) {
        MusicLibrary.data.value.downloads.firstOrNull { it.track.id == id }?.let { runCatching { File(it.path).delete() } }
        MusicLibrary.removeDownload(id)
    }

    /** Copia o arquivo baixado para a pasta pública Música/SoundPad Studio (Android 10+, sem permissão). */
    fun exportToMusic(d: DownloadedTrack): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val src = File(d.path)
        if (!src.exists()) return false
        return runCatching {
            val resolver = app.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, src.name)
                put(MediaStore.Audio.Media.MIME_TYPE, if (d.ext == "m4a") "audio/mp4" else "audio/webm")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/SoundPad Studio")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { o -> src.inputStream().use { it.copyTo(o) } }
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }
}
