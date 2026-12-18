package com.soundpad.studio.music

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class SearchFilter(val label: String, val ytFilter: String) {
    SONGS("Músicas", YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
    VIDEOS("Vídeos", YoutubeSearchQueryHandlerFactory.VIDEOS),
    PLAYLISTS("Playlists", YoutubeSearchQueryHandlerFactory.PLAYLISTS),
    ARTISTS("Artistas", YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS)
}

sealed interface SearchItem {
    data class TrackItem(val track: Track) : SearchItem
    data class PlaylistItem(val url: String, val name: String, val uploader: String, val count: Long, val thumb: String?) : SearchItem
    data class ArtistItem(val name: String, val thumb: String?, val subscribers: Long) : SearchItem
}

class SearchPage(val items: List<SearchItem>, val next: Page?)
class PlaylistPage(val name: String, val tracks: List<Track>, val next: Page?, val url: String)

/** Stream de áudio já resolvido (a URL expira, por isso é guardada com validade). */
class Resolved(
    val url: String,
    val ext: String,
    val mime: String,
    val related: List<Track>,
    val description: String,
    val expiresAt: Long
)

/**
 * Acesso gratuito ao YouTube / YouTube Music via NewPipeExtractor (open-source, sem chave de API).
 * Todas as funções de rede são bloqueantes e devem rodar fora da thread principal (as versões `suspend` já fazem isso).
 */
object YtClient {
    const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
    private const val URL_TTL_MS = 4 * 60 * 60 * 1000L

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile private var ready = false
    private val cache = ConcurrentHashMap<String, Resolved>()

    fun init() {
        synchronized(this) {
            if (ready) return
            NewPipe.init(YtDownloader(http), Localization("pt", "BR"), ContentCountry("BR"))
            ready = true
        }
    }

    private class YtDownloader(private val client: OkHttpClient) : Downloader() {
        override fun execute(request: Request): Response {
            val method = request.httpMethod()
            var body = request.dataToSend()?.toRequestBody(null)
            if (body == null && (method == "POST" || method == "PUT" || method == "PATCH")) body = ByteArray(0).toRequestBody(null)
            val builder = okhttp3.Request.Builder().method(method, body).url(request.url()).addHeader("User-Agent", UA)
            request.headers().forEach { (name, values) ->
                builder.removeHeader(name)
                values.forEach { builder.addHeader(name, it) }
            }
            client.newCall(builder.build()).execute().use { resp ->
                if (resp.code == 429) throw ReCaptchaException("reCaptcha Challenge requested", request.url())
                val text = resp.body?.string()
                return Response(resp.code, resp.message, resp.headers.toMultimap(), text, resp.request.url.toString())
            }
        }
    }

    // ------------------------------------------------------------------ utilidades

    private val idRegex = Regex("(?:[?&]v=|youtu\\.be/|shorts/|embed/)([A-Za-z0-9_-]{11})")
    fun videoId(url: String): String? = idRegex.find(url)?.groupValues?.get(1)
    fun watchUrl(id: String) = "https://www.youtube.com/watch?v=$id"

    private fun bestThumb(images: List<Image>, id: String?): String? {
        val sorted = images.filter { it.url.isNotBlank() }.sortedBy { it.height }
        val pick = sorted.firstOrNull { it.height >= 180 } ?: sorted.lastOrNull()
        return pick?.url ?: id?.let { "https://i.ytimg.com/vi/$it/mqdefault.jpg" }
    }

    private fun StreamInfoItem.toTrack(): Track? {
        if (streamType != StreamType.VIDEO_STREAM && streamType != StreamType.AUDIO_STREAM) return null // ignora lives
        val id = videoId(url) ?: return null
        return Track(
            id = id,
            title = name.orEmpty().ifBlank { "Sem título" },
            artist = uploaderName.orEmpty().removeSuffix(" - Topic").ifBlank { "YouTube" },
            thumb = bestThumb(thumbnails, id),
            durationSec = duration.coerceAtLeast(0)
        )
    }

    private fun List<InfoItem>.toTracks(): List<Track> = filterIsInstance<StreamInfoItem>().mapNotNull { it.toTrack() }

    // ------------------------------------------------------------------ busca

    private fun mapItems(items: List<InfoItem>): List<SearchItem> = items.mapNotNull { item ->
        when (item) {
            is StreamInfoItem -> item.toTrack()?.let { SearchItem.TrackItem(it) }
            is PlaylistInfoItem -> SearchItem.PlaylistItem(item.url, item.name.orEmpty(), item.uploaderName.orEmpty(), item.streamCount, bestThumb(item.thumbnails, null))
            is ChannelInfoItem -> SearchItem.ArtistItem(item.name.orEmpty(), bestThumb(item.thumbnails, null), item.subscriberCount)
            else -> null
        }
    }

    suspend fun search(query: String, filter: SearchFilter, page: Page? = null): SearchPage = withContext(Dispatchers.IO) {
        init()
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery(query, listOf(filter.ytFilter), "")
        val result = if (page == null) {
            val ex = service.getSearchExtractor(handler)
            ex.fetchPage()
            ex.initialPage
        } else SearchInfo.getMoreItems(service, handler, page)
        SearchPage(mapItems(result.items), if (result.hasNextPage()) result.nextPage else null)
    }

    suspend fun suggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        init()
        runCatching { ServiceList.YouTube.suggestionExtractor.suggestionList(query).take(8) }.getOrDefault(emptyList())
    }

    suspend fun playlist(url: String, page: Page? = null): PlaylistPage = withContext(Dispatchers.IO) {
        init()
        if (page == null) {
            val info = PlaylistInfo.getInfo(ServiceList.YouTube, url)
            PlaylistPage(info.name.orEmpty(), info.relatedItems.toTracks(), if (info.hasNextPage()) info.nextPage else null, url)
        } else {
            val more = PlaylistInfo.getMoreItems(ServiceList.YouTube, url, page)
            PlaylistPage("", more.items.toTracks(), if (more.hasNextPage()) more.nextPage else null, url)
        }
    }

    // ------------------------------------------------------------------ stream de áudio

    private fun pickAudio(streams: List<AudioStream>): AudioStream? {
        val ok = streams.filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
        // M4A (AAC) é o mais compatível (decodificador dos pads, MediaStore, outros apps); depois WebM/Opus
        return ok.filter { it.format == MediaFormat.M4A }.maxByOrNull { it.averageBitrate }
            ?: ok.maxByOrNull { it.averageBitrate }
    }

    /** Bloqueante: usado pelo ResolvingDataSource do player e pelos downloads. Lança IOException se falhar. */
    @Synchronized
    fun resolveAudio(id: String): Resolved {
        cache[id]?.let { if (it.expiresAt > System.currentTimeMillis()) return it }
        init()
        try {
            val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl(id))
            val audio = pickAudio(info.audioStreams) ?: throw IOException("Esta faixa não tem áudio disponível.")
            val fmt = audio.format
            val r = Resolved(
                url = audio.content,
                ext = if (fmt == MediaFormat.M4A) "m4a" else "webm",
                mime = fmt?.mimeType ?: "audio/mp4",
                related = info.relatedItems.toTracks(),
                description = info.description?.content().orEmpty(),
                expiresAt = System.currentTimeMillis() + URL_TTL_MS
            )
            cache[id] = r
            return r
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException(e.message ?: "Falha ao extrair o áudio", e)
        }
    }

    suspend fun related(id: String): List<Track> = withContext(Dispatchers.IO) {
        runCatching { resolveAudio(id).related }.getOrDefault(emptyList())
    }

    suspend fun description(id: String): String = withContext(Dispatchers.IO) {
        runCatching { resolveAudio(id).description }.getOrDefault("")
    }

    fun audioUri(id: String): Uri = Uri.Builder().scheme("ytaudio").authority("t").appendPath(id).build()
}
