package com.meoify.music.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.meoify.music.data.local.SettingsStore
import com.meoify.music.data.model.AudioQuality
import com.meoify.music.data.model.AudioSource
import com.meoify.music.data.model.Track
import com.meoify.music.data.model.VideoQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NPRequest
import org.schabi.newpipe.extractor.downloader.Response as NPResponse
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class ResolvedAudio(
    val url: String,
    /** Bitrate in kbps reported by the source. */
    val bitrateKbps: Int?,
    val format: String,
    /** Set for DASH manifests so ExoPlayer picks the DASH media source. */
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
 * Resolves a playable audio URL for a track.
 *
 * Every tier uses YouTube Music through NewPipeExtractor. Low and Normal pick
 * the best stream under their bitrate ceiling; High lowers that ceiling on
 * metered or congested connections, while Always High keeps the 256 kbps target
 * regardless of the network.
 */
class StreamResolver(
    context: Context,
    private val settings: SettingsStore,
) {

    private val appContext = context.applicationContext

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .build()

    private val cache = ConcurrentHashMap<String, CachedAudio>()
    private val videoCache = ConcurrentHashMap<String, CachedVideo>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    @Volatile
    private var newPipeReady = false
    private val newPipeInitLock = Any()

    private fun ensureNewPipeInitialized() {
        if (newPipeReady) return
        synchronized(newPipeInitLock) {
            if (newPipeReady) return
            NewPipe.init(
                NewPipeDownloader(client),
                Localization("en", "US"),
                ContentCountry("US"),
            )
            newPipeReady = true
        }
    }

    suspend fun resolve(
        track: Track,
        force: Boolean = false,
        qualityOverride: AudioQuality? = null,
    ): ResolvedAudio = withContext(Dispatchers.IO) {
        if (settings.settings.value.offlineMode) {
            throw StreamUnavailableException("Offline mode is enabled — play downloaded tracks.")
        }
        val quality = qualityOverride ?: settings.settings.value.quality
        // The cache key includes the quality and connection bucket so changing
        // either takes effect on the next track instead of waiting for the TTL.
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
            val audio = extract(track.id, quality)
            cache[key] = CachedAudio(audio, System.currentTimeMillis())
            audio
        }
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

    private fun bitrateCap(quality: AudioQuality): Int = when (quality) {
        AudioQuality.LOW -> 48_000
        AudioQuality.NORMAL -> 128_000
        AudioQuality.HIGH -> if (isMeteredConnection() || isCongestedConnection()) 128_000 else 256_000
        AudioQuality.ALWAYS_HIGH -> 256_000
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

    suspend fun resolveCandidates(track: Track, force: Boolean = false): List<ResolvedAudio> =
        withContext(Dispatchers.IO) {
            if (settings.settings.value.offlineMode) {
                throw StreamUnavailableException("Offline mode is enabled — play downloaded tracks.")
            }
            val quality = settings.settings.value.quality
            val candidates = extractCandidates(track.id, quality, includeWebFallback = force)
            candidates.firstOrNull()?.let { first ->
                cache[cacheKey(track.id, quality)] = CachedAudio(first, System.currentTimeMillis())
            }
            candidates
        }

    private fun extract(videoId: String, quality: AudioQuality): ResolvedAudio {
        return extractCandidates(videoId, quality, includeWebFallback = false).first()
    }

    private fun extractCandidates(
        videoId: String,
        quality: AudioQuality,
        includeWebFallback: Boolean,
    ): List<ResolvedAudio> {
        ensureNewPipeInitialized()
        val cap = bitrateCap(quality)
        return try {
            val musicInfo = runCatching {
                StreamInfo.getInfo(ServiceList.YouTube, "https://music.youtube.com/watch?v=$videoId")
            }.getOrNull()
            val musicStreams = musicInfo?.audioStreams?.filter { !it.url.isNullOrBlank() }.orEmpty()
            val webStreams = if (musicStreams.isEmpty() || includeWebFallback) {
                runCatching {
                    StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
                        .audioStreams
                        .filter { !it.url.isNullOrBlank() }
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val available = (musicStreams + webStreams).distinctBy { it.url }
            if (available.isEmpty()) {
                throw StreamUnavailableException("This track can't be streamed right now.")
            }

            fun bitrateOf(stream: AudioStream): Int =
                stream.averageBitrate.takeIf { it > 0 } ?: stream.bitrate

            // Prefer progressive HTTP audio streams so both playback and offline
            // downloads get a direct audio URL instead of a DASH manifest.
            val progressive = available.filter { it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
            val pool = progressive.ifEmpty { available }
            val underCap = pool.filter { bitrateOf(it) <= cap }.sortedByDescending { bitrateOf(it) }
            val overCap = pool.filter { bitrateOf(it) > cap }.sortedBy { bitrateOf(it) }
            val ordered = (underCap + overCap).distinctBy { it.url }
            if (ordered.isEmpty()) {
                throw StreamUnavailableException("This track can't be streamed right now.")
            }

            ordered.mapNotNull { stream ->
                val streamUrl = stream.url ?: return@mapNotNull null
                val bitrate = bitrateOf(stream)
                ResolvedAudio(
                    url = streamUrl,
                    // NewPipe reports bits/sec; ResolvedAudio uses kbps.
                    bitrateKbps = if (bitrate > 0) (bitrate + 500) / 1_000 else null,
                    format = stream.format?.name ?: "audio",
                    source = AudioSource.YOUTUBE_MUSIC,
                )
            }
        } catch (e: StreamUnavailableException) {
            throw e
        } catch (e: Exception) {
            throw StreamUnavailableException(
                "Couldn't get a stream for this track. It may be unavailable in your region.",
                e,
            )
        }
    }

    suspend fun resolveVideo(
        videoId: String,
        title: String = "",
        artist: String = "",
        quality: VideoQuality = settings.settings.value.videoQuality,
        overrideVideoId: String? = null,
    ): ResolvedVideo? = withContext(Dispatchers.IO) {
        val targetId = overrideVideoId?.takeIf { it.isNotBlank() } ?: videoId
        if (targetId.isBlank() || targetId.startsWith("local_")) return@withContext null
        val cacheKey = "$targetId|${quality.name}"
        val cached = videoCache[cacheKey]
        if (cached != null && System.currentTimeMillis() - cached.createdAt < CACHE_TTL_MS) {
            return@withContext cached.video
        }
        runCatching {
            ensureNewPipeInitialized()
            val baseInfo = try {
                StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$targetId")
            } catch (_: Exception) {
                StreamInfo.getInfo(ServiceList.YouTube, "https://music.youtube.com/watch?v=$targetId")
            }

            // Tier 1: YouTube Music /next counterpart OMV lookup.
            // Tier 2: Scored YouTube video search when the track is an Art Track (- Topic / auto-generated).
            var info = baseInfo
            if (overrideVideoId.isNullOrBlank()) {
                val desc = baseInfo.description?.content.orEmpty()
                val uploader = baseInfo.uploaderName.orEmpty()
                val isArtTrack = uploader.contains("- Topic", ignoreCase = true) ||
                        desc.contains("Auto-generated by YouTube", ignoreCase = true) ||
                        desc.contains("Provided to YouTube", ignoreCase = true)
                val hasDirectStreams = baseInfo.videoStreams.any { !it.url.isNullOrBlank() } ||
                        baseInfo.videoOnlyStreams.any { !it.url.isNullOrBlank() }

                val counterpartId = findCounterpartVideoId(videoId)
                if (!counterpartId.isNullOrBlank() && counterpartId != videoId) {
                    val mvInfo = runCatching {
                        StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$counterpartId")
                    }.getOrNull()
                    if (mvInfo != null && (mvInfo.videoStreams.any { !it.url.isNullOrBlank() } || mvInfo.videoOnlyStreams.any { !it.url.isNullOrBlank() })) {
                        info = mvInfo
                    }
                } else if ((isArtTrack || !hasDirectStreams) && title.isNotBlank()) {
                    val mvInfo = findMusicVideoInfo(title, artist, videoId)
                    if (mvInfo != null && (mvInfo.videoStreams.any { !it.url.isNullOrBlank() } || mvInfo.videoOnlyStreams.any { !it.url.isNullOrBlank() })) {
                        info = mvInfo
                    }
                }
            }

            fun parseHeight(res: String?): Int =
                Regex("\\d+").find(res.orEmpty())?.value?.toIntOrNull() ?: 0

            val muxed = info.videoStreams.filter { !it.url.isNullOrBlank() && !it.isVideoOnly }
            val videoOnly = info.videoOnlyStreams.filter { !it.url.isNullOrBlank() }
            val mp4Muxed = muxed.filter { it.format?.name?.contains("MPEG", ignoreCase = true) == true }
                .ifEmpty { muxed }
            val mp4Adaptive = videoOnly.filter { it.format?.name?.contains("MPEG", ignoreCase = true) == true }
                .ifEmpty { videoOnly }

            // Because SyncedCoverVideoPlayer plays video muted (volume = 0f) while PlayerConnection
            // drives the audio clock, both adaptive videoOnlyStreams and muxed streams work directly.
            val allStreams = (mp4Adaptive + mp4Muxed)
                .mapNotNull { stream ->
                    val streamUrl = stream.url ?: return@mapNotNull null
                    val h = parseHeight(stream.resolution)
                    if (h <= 0) return@mapNotNull null
                    VideoQualityStream(
                        height = h,
                        label = "${h}p",
                        url = streamUrl,
                    )
                }
                .distinctBy { it.height }
                .sortedByDescending { it.height }

            val cap = quality.maxHeight
            val chosen = allStreams
                .filter { it.height <= cap }
                .maxByOrNull { it.height }
                ?: allStreams.minByOrNull { it.height }

            val fallbackMuxedUrl = mp4Muxed.maxByOrNull { parseHeight(it.resolution) }?.url
            val resolved = if (chosen != null) {
                ResolvedVideo(
                    url = chosen.url,
                    audioUrl = null,
                    fallbackMuxedUrl = fallbackMuxedUrl ?: chosen.url,
                    qualityLabel = chosen.label,
                    hasAudio = false,
                    videoTitle = info.name,
                    resolvedVideoId = info.id ?: targetId,
                    streams = allStreams,
                )
            } else {
                val firstAny = mp4Muxed.firstOrNull() ?: mp4Adaptive.firstOrNull() ?: return@runCatching null
                val firstUrl = firstAny.url ?: return@runCatching null
                ResolvedVideo(
                    url = firstUrl,
                    audioUrl = null,
                    fallbackMuxedUrl = fallbackMuxedUrl ?: firstUrl,
                    qualityLabel = firstAny.resolution ?: "Auto",
                    hasAudio = false,
                    videoTitle = info.name,
                    resolvedVideoId = info.id ?: targetId,
                    streams = emptyList(),
                )
            }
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
            ensureNewPipeInitialized()
            val query = listOf(title, artist, "music video")
                .filter { it.isNotBlank() }
                .joinToString(" ")
            val extractor = ServiceList.YouTube.getSearchExtractor(query)
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .take(12)
                .mapNotNull { item ->
                    val id = extractYouTubeId(item.url) ?: return@mapNotNull null
                    val durationSec = item.duration
                    val durationLabel = if (durationSec > 0) {
                        val m = durationSec / 60
                        val s = durationSec % 60
                        "%d:%02d".format(m, s)
                    } else null
                    VideoSearchCandidate(
                        videoId = id,
                        title = item.name.orEmpty(),
                        channel = item.uploaderName.orEmpty(),
                        durationLabel = durationLabel,
                        thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url,
                    )
                }
        }.getOrDefault(emptyList())
    }

    private fun extractYouTubeId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val patterns = listOf(
            Regex("[?&]v=([A-Za-z0-9_-]{11})"),
            Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
            Regex("youtube\\.com/shorts/([A-Za-z0-9_-]{11})"),
        )
        return patterns.firstNotNullOfOrNull { it.find(url)?.groupValues?.getOrNull(1) }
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
        val body = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.string() ?: return@runCatching null
        }
        val root = Json { ignoreUnknownKeys = true }.parseToJsonElement(body).jsonObject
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
                    ?.get("videoId")?.jsonPrimitive?.content
                if (!id.isNullOrBlank() && id != audioVideoId) return@runCatching id
            }
        }
        null
    }.getOrNull()

    private fun findMusicVideoInfo(title: String, artist: String, excludeId: String): StreamInfo? {
        return runCatching {
            val cleanArtist = artist.substringBefore(",").substringBefore("&").trim()
            val query = "$title $cleanArtist official music video".trim()
            val searchInfo = SearchInfo.getInfo(
                ServiceList.YouTube.getSearchExtractor(query, listOf("videos"), ""),
            )
            val unwanted =
                listOf("lyrics", "lyric", "audio", "live", "remix", "cover", "karaoke", "gaming", "gameplay", "shorts")
            val candidates = searchInfo.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filter { item ->
                    val up = item.uploaderName.orEmpty()
                    item.duration > 30L && !up.contains("- Topic", ignoreCase = true)
                }
                .sortedByDescending { item ->
                    val t = item.name.orEmpty().lowercase()
                    val up = item.uploaderName.orEmpty().lowercase()
                    var score = 0
                    if ("official music video" in t || "official video" in t) score += 50
                    else if ("music video" in t || "mv" in t) score += 25
                    if ("vevo" in up || cleanArtist.lowercase().replace(" ", "") in up.replace(" ", "")) score += 30
                    if (unwanted.any { it in t && it !in title.lowercase() }) score -= 60
                    score
                }
            for (candidate in candidates.take(4)) {
                val url = candidate.url ?: continue
                val id = Regex("(?:v=|/)([A-Za-z0-9_-]{11})(?:[?&/]|$)").find(url)?.groupValues?.getOrNull(1)
                    ?: continue
                if (id == excludeId) continue
                val info = runCatching {
                    StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$id")
                }.getOrNull()
                if (info != null) return@runCatching info
            }
            null
        }.getOrNull()
    }

    private class CachedAudio(val audio: ResolvedAudio, val createdAt: Long)
    private class CachedVideo(val video: ResolvedVideo, val createdAt: Long)

    private companion object {
        const val CACHE_TTL_MS = 20 * 60 * 1000L
    }
}

private class NewPipeDownloader(private val client: OkHttpClient) : Downloader() {

    override fun execute(request: NPRequest): NPResponse {
        val body = request.dataToSend()?.let { data ->
            val type = request.headers()["Content-Type"]?.firstOrNull()
                ?.substringBefore(';')?.trim()
                ?.toMediaType()
                ?: "application/json; charset=utf-8".toMediaType()
            data.toRequestBody(type)
        }

        val builder = Request.Builder()
            .url(request.url())
            .method(request.httpMethod(), body)

        request.headers().forEach { (name, values) ->
            if (name.equals("Content-Length", true) ||
                name.equals("Host", true) ||
                name.equals("Connection", true) ||
                name.equals("Accept-Encoding", true)
            ) {
                return@forEach
            }
            values.forEach { value -> builder.addHeader(name, value) }
        }
        if (request.headers()["User-Agent"].isNullOrEmpty()) {
            builder.header("User-Agent", InnerTube.USER_AGENT)
        }
        if (request.headers()["Accept-Language"].isNullOrEmpty()) {
            builder.header("Accept-Language", "en-US,en;q=0.9")
        }

        try {
            client.newCall(builder.build()).execute().use { response ->
                return NPResponse(
                    response.code,
                    response.message,
                    response.headers.toMultimap(),
                    response.body?.string(),
                    response.request.url.toString(),
                )
            }
        } catch (e: Exception) {
            throw java.io.IOException("Network request failed", e)
        }
    }
}
