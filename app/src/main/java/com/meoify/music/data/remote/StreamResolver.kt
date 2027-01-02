package com.meoify.music.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.meoify.music.data.local.SettingsStore
import com.meoify.music.data.model.AudioQuality
import com.meoify.music.data.model.AudioSource
import com.meoify.music.data.model.Track
import com.meoify.music.data.model.VideoQuality
import com.metrolist.innertubex.InnerTube as InnerTubeX
import com.metrolist.innertubex.extraction.AudioQuality as ItxAudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.PlayableStream
import com.metrolist.innertubex.extraction.YouTubeStreams
import com.metrolist.innertubex.extraction.potoken.WebViewTokenProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class ResolvedAudio(
    val url: String,
    /** Bitrate in kbps reported by the source. */
    val bitrateKbps: Int?,
    val format: String,
    /** Set for DASH/HLS manifests so ExoPlayer picks the right media source. */
    val mimeType: String? = null,
    val source: AudioSource = AudioSource.YOUTUBE_MUSIC,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    /** Extra context, such as an offline copy, shown in song details. */
    val note: String? = null,
)

data class VideoQualityStream(
    val height: Int,
    val label: String,
    val url: String,
)

data class VideoSearchCandidate(
    val videoId: String,
    val title: String,
    val channel: String,
    val durationLabel: String?,
    val thumbnailUrl: String?,
)

data class ResolvedVideo(
    val url: String,
    val audioUrl: String? = null,
    val fallbackMuxedUrl: String? = null,
    val qualityLabel: String? = null,
    val hasAudio: Boolean = true,
    val videoTitle: String? = null,
    val resolvedVideoId: String? = null,
    val streams: List<VideoQualityStream> = emptyList(),
)

class StreamUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Resolves playable audio and video URLs using InnerTubeX (`MetrolistGroup/innertubex`).
 *
 * Keeps a single [YouTubeStreams] instance alive for the app so player scripts,
 * visitor data, PO tokens, and client health are cached across tracks.
 */
class StreamResolver(
    context: Context,
    private val settings: SettingsStore,
) {

    private val appContext = context.applicationContext

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .build()

    private val jsonParser = Json { ignoreUnknownKeys = true }

    private val ktorClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            engine {
                preconfigured = okHttp
            }
            install(ContentNegotiation) {
                json(jsonParser)
            }
        }
    }

    private val innerTubeX: InnerTubeX by lazy {
        InnerTubeX(httpClient = ktorClient)
    }

    private val streams: YouTubeStreams by lazy {
        YouTubeStreams(
            innerTube = innerTubeX,
            tokenProvider = WebViewTokenProvider(appContext),
        )
    }

    private val cache = ConcurrentHashMap<String, CachedAudio>()
    private val videoCache = ConcurrentHashMap<String, CachedVideo>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    suspend fun resolve(
        track: Track,
        force: Boolean = false,
        qualityOverride: AudioQuality? = null,
    ): ResolvedAudio = withContext(Dispatchers.IO) {
        if (settings.settings.value.offlineMode) {
            throw StreamUnavailableException("Offline mode is enabled — play downloaded tracks.")
        }
        val quality = qualityOverride ?: settings.settings.value.quality
        val key = cacheKey(track.id, quality)
        val cached = cache[key]
        if (!force && cached != null && System.currentTimeMillis() - cached.createdAt < CACHE_TTL_MS) {
            return@withContext cached.audio
        }

        val mutex = locks.getOrPut(key) { Mutex() }
        mutex.withLock {
            val again = cache[key]
            if (!force && again != null && System.currentTimeMillis() - again.createdAt < CACHE_TTL_MS) {
                return@withLock again.audio
            }
            val audio = extract(track.id, quality, excludedClients = emptySet())
            cache[key] = CachedAudio(audio, System.currentTimeMillis())
            audio
        }
    }

    suspend fun resolveCandidates(track: Track, force: Boolean = false): List<ResolvedAudio> =
        withContext(Dispatchers.IO) {
            if (settings.settings.value.offlineMode) {
                throw StreamUnavailableException("Offline mode is enabled — play downloaded tracks.")
            }
            val quality = settings.settings.value.quality
            val out = mutableListOf<ResolvedAudio>()
            val excluded = mutableSetOf<String>()
            val maxAttempts = if (force) 3 else 2
            var lastError: Exception? = null
            repeat(maxAttempts) {
                try {
                    val (audio, profileId) = extractWithProfile(track.id, quality, excluded)
                    if (out.none { it.url == audio.url }) out.add(audio)
                    if (profileId.isNotBlank()) excluded.add(profileId)
                } catch (e: Exception) {
                    lastError = e
                }
            }
            if (out.isEmpty()) {
                throw (lastError as? StreamUnavailableException)
                    ?: StreamUnavailableException("This track can't be streamed right now.", lastError)
            }
            cache[cacheKey(track.id, quality)] = CachedAudio(out.first(), System.currentTimeMillis())
            out
        }

    private suspend fun extract(
        videoId: String,
        quality: AudioQuality,
        excludedClients: Set<String>,
    ): ResolvedAudio = extractWithProfile(videoId, quality, excludedClients).first

    private suspend fun extractWithProfile(
        videoId: String,
        quality: AudioQuality,
        excludedClients: Set<String>,
    ): Pair<ResolvedAudio, String> {
        val itxQuality = mapAudioQuality(quality)
        val hints = ContentHints(wantVideo = false)
            .withStreamCapabilities(
                allowHls = true,
                allowSabr = false,
                allowBoundedRange = true,
                allowProgressive = true,
                allowWebmVideo = true,
            )
        return try {
            val playable = streams.resolve(
                videoId = videoId,
                hints = hints,
                audioQuality = itxQuality,
                excludedClients = excludedClients,
            )
            val s = playable.stream
            val url = when (playable) {
                is PlayableStream.Direct -> playable.audioUrl
                is PlayableStream.Hls -> playable.url
                is PlayableStream.Sabr -> s.audioUrl
            }
            if (url.isBlank()) {
                throw StreamUnavailableException("This track can't be streamed right now.")
            }
            val bitrateKbps = s.bitrate?.takeIf { it > 0 }?.let { (it + 500) / 1_000 }
            val mimeType = when (playable) {
                is PlayableStream.Hls -> "application/x-mpegURL"
                else -> s.mimeType
            }
            val format = s.mimeType?.substringAfter("/")?.substringBefore(";")?.uppercase() ?: "AUDIO"
            ResolvedAudio(
                url = url,
                bitrateKbps = bitrateKbps,
                format = format,
                mimeType = mimeType,
                source = AudioSource.YOUTUBE_MUSIC,
                sampleRateHz = s.sampleRate,
            ) to s.profileId
        } catch (e: StreamUnavailableException) {
            throw e
        } catch (e: Exception) {
            throw StreamUnavailableException(
                "Couldn't get a stream for this track. It may be unavailable in your region.",
                e,
            )
        }
    }

    private fun mapAudioQuality(quality: AudioQuality): ItxAudioQuality = when (quality) {
        AudioQuality.LOW -> ItxAudioQuality.LOW
        AudioQuality.NORMAL -> ItxAudioQuality.AUTO
        AudioQuality.HIGH -> if (isMeteredConnection() || isCongestedConnection()) ItxAudioQuality.AUTO else ItxAudioQuality.HIGH
        AudioQuality.ALWAYS_HIGH -> ItxAudioQuality.HIGH
    }

    private fun cacheKey(videoId: String, quality: AudioQuality): String {
        val connection = when {
            quality != AudioQuality.HIGH -> "fixed"
            isMeteredConnection() -> "mobile"
            isCongestedConnection() -> "congested"
            else -> "unmetered"
        }
        return "$videoId|${quality.name}|$connection"
    }

    private fun networkCapabilities(): NetworkCapabilities? {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null
        return manager.getNetworkCapabilities(manager.activeNetwork)
    }

    private fun isMeteredConnection(): Boolean {
        val capabilities = networkCapabilities() ?: return false
        return !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun isCongestedConnection(): Boolean {
        val capabilities = networkCapabilities() ?: return false
        return !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_CONGESTED)
    }

    suspend fun resolveVideo(
        videoId: String,
        title: String = "",
        artist: String = "",
        quality: VideoQuality = settings.settings.value.videoQuality,
        overrideVideoId: String? = null,
    ): ResolvedVideo? = withContext(Dispatchers.IO) {
        val baseId = overrideVideoId?.takeIf { it.isNotBlank() } ?: videoId
        if (baseId.isBlank() || baseId.startsWith("local_")) return@withContext null
        val targetId = if (overrideVideoId.isNullOrBlank()) {
            findCounterpartVideoId(videoId) ?: baseId
        } else {
            baseId
        }
        val cacheKey = "$targetId|${quality.name}"
        val cached = videoCache[cacheKey]
        if (cached != null && System.currentTimeMillis() - cached.createdAt < CACHE_TTL_MS) {
            return@withContext cached.video
        }
        runCatching {
            val hints = ContentHints(
                wantVideo = true,
                maxVideoHeight = quality.maxHeight,
            ).withStreamCapabilities(
                allowHls = true,
                allowSabr = false,
                allowBoundedRange = true,
                allowProgressive = true,
                allowWebmVideo = true,
            )
            val playable = streams.resolve(
                videoId = targetId,
                hints = hints,
                audioQuality = ItxAudioQuality.AUTO,
            )
            val s = playable.stream
            val videoUrl = when (playable) {
                is PlayableStream.Direct -> playable.videoUrl ?: playable.audioUrl
                is PlayableStream.Hls -> playable.url
                is PlayableStream.Sabr -> s.videoUrl ?: s.audioUrl
            }
            if (videoUrl.isBlank()) return@runCatching null
            val height = s.videoHeight ?: quality.maxHeight
            val label = "${height}p"
            val resolved = ResolvedVideo(
                url = videoUrl,
                audioUrl = s.audioUrl,
                fallbackMuxedUrl = s.audioUrl,
                qualityLabel = label,
                hasAudio = true,
                videoTitle = s.mediaMetadata?.title,
                resolvedVideoId = targetId,
                streams = listOf(VideoQualityStream(height = height, label = label, url = videoUrl)),
            )
            videoCache[cacheKey] = CachedVideo(resolved, System.currentTimeMillis())
            resolved
        }.getOrNull()
    }

    suspend fun searchVideoCandidates(
        title: String,
        artist: String,
    ): List<VideoSearchCandidate> = withContext(Dispatchers.IO) {
        if (title.isBlank()) return@withContext emptyList()
        runCatching {
            val query = listOf(title, artist, "music video")
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .replace("\"", "")
            val payload = """
                {
                  "query": "$query",
                  "context": {
                    "client": {
                      "clientName": "WEB",
                      "clientVersion": "2.20250101.00.00"
                    }
                  }
                }
            """.trimIndent()
            val req = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", InnerTube.USER_AGENT)
                .build()
            val body = okHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                resp.body?.string() ?: return@runCatching emptyList()
            }
            val root = jsonParser.parseToJsonElement(body).jsonObject
            val out = mutableListOf<VideoSearchCandidate>()
            collectVideoRenderers(root, out)
            out.take(12)
        }.getOrDefault(emptyList())
    }

    private fun collectVideoRenderers(
        element: kotlinx.serialization.json.JsonElement,
        out: MutableList<VideoSearchCandidate>,
    ) {
        if (out.size >= 12) return
        when (element) {
            is kotlinx.serialization.json.JsonObject -> {
                val vr = element["videoRenderer"] as? kotlinx.serialization.json.JsonObject
                if (vr != null) {
                    val id = vr["videoId"]?.jsonPrimitive?.contentOrNull
                    val title = vr["title"]?.jsonObject?.get("runs")?.jsonArray
                        ?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val channel = vr["ownerText"]?.jsonObject?.get("runs")?.jsonArray
                        ?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
                    val duration = vr["lengthText"]?.jsonObject?.get("simpleText")?.jsonPrimitive?.contentOrNull
                    val thumb = vr["thumbnail"]?.jsonObject?.get("thumbnails")?.jsonArray
                        ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                    if (!id.isNullOrBlank() && title.isNotBlank()) {
                        out.add(VideoSearchCandidate(id, title, channel, duration, thumb))
                    }
                    return
                }
                for ((_, value) in element) {
                    collectVideoRenderers(value, out)
                    if (out.size >= 12) return
                }
            }
            is kotlinx.serialization.json.JsonArray -> {
                for (item in element) {
                    collectVideoRenderers(item, out)
                    if (out.size >= 12) return
                }
            }
            else -> Unit
        }
    }

    private fun findCounterpartVideoId(audioVideoId: String): String? = runCatching {
        val payload = """
            {
              "videoId": "$audioVideoId",
              "context": {
                "client": {
                  "clientName": "WEB_REMIX",
                  "clientVersion": "1.20241120.01.00"
                }
              }
            }
        """.trimIndent()
        val req = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/next?prettyPrint=false")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", InnerTube.USER_AGENT)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .build()
        val body = okHttp.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.string() ?: return@runCatching null
        }
        val root = jsonParser.parseToJsonElement(body).jsonObject
        val tabs = root["contents"]?.jsonObject
            ?.get("singleColumnMusicWatchNextResultsRenderer")?.jsonObject
            ?.get("tabbedRenderer")?.jsonObject
            ?.get("watchNextTabbedResultsRenderer")?.jsonObject
            ?.get("tabs")?.jsonArray ?: return@runCatching null
        val contents = tabs.firstOrNull()?.jsonObject
            ?.get("tabRenderer")?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("musicQueueRenderer")?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("playlistPanelRenderer")?.jsonObject
            ?.get("contents")?.jsonArray ?: return@runCatching null
        for (entry in contents) {
            val wrapper = entry.jsonObject["playlistPanelVideoWrapperRenderer"]?.jsonObject ?: continue
            val counterparts = wrapper["counterpart"]?.jsonArray ?: continue
            for (cp in counterparts) {
                val id = cp.jsonObject["counterpartRenderer"]?.jsonObject
                    ?.get("playlistPanelVideoRenderer")?.jsonObject
                    ?.get("videoId")?.jsonPrimitive?.contentOrNull
                if (!id.isNullOrBlank() && id != audioVideoId) return@runCatching id
            }
        }
        null
    }.getOrNull()

    private class CachedAudio(val audio: ResolvedAudio, val createdAt: Long)
    private class CachedVideo(val video: ResolvedVideo, val createdAt: Long)

    private companion object {
        const val CACHE_TTL_MS = 20 * 60 * 1000L
    }
}
