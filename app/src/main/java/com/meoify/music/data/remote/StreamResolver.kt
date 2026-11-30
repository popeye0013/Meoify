package com.meoify.music.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.meoify.music.data.local.SettingsStore
import com.meoify.music.data.model.AudioQuality
import com.meoify.music.data.model.AudioSource
import com.meoify.music.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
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
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val cache = ConcurrentHashMap<String, CachedAudio>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    init {
        NewPipe.init(
            NewPipeDownloader(client),
            Localization("en", "US"),
            ContentCountry("US"),
        )
    }

    suspend fun resolve(track: Track, force: Boolean = false): ResolvedAudio = withContext(Dispatchers.IO) {
        val quality = settings.settings.value.quality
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

    private fun extract(videoId: String, quality: AudioQuality): ResolvedAudio {
        val cap = bitrateCap(quality)
        return try {
            val info = try {
                StreamInfo.getInfo(ServiceList.YouTube, "https://music.youtube.com/watch?v=$videoId")
            } catch (e: Exception) {
                StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
            }
            val available = info.audioStreams.filter { !it.url.isNullOrBlank() }
            if (available.isEmpty()) {
                throw StreamUnavailableException("This track can't be streamed right now.")
            }

            fun bitrateOf(stream: AudioStream): Int =
                stream.averageBitrate.takeIf { it > 0 } ?: stream.bitrate

            // Prefer the best stream that respects the tier's ceiling. If
            // YouTube has no stream below it, use the lowest one available so
            // playback still works rather than failing the track.
            val underCap = available.filter { bitrateOf(it) <= cap }
            val chosen = underCap.maxByOrNull { bitrateOf(it) }
                ?: available.minByOrNull { bitrateOf(it) }
                ?: throw StreamUnavailableException("This track can't be streamed right now.")

            val bitrate = bitrateOf(chosen)
            ResolvedAudio(
                url = chosen.url ?: throw StreamUnavailableException("This track can't be streamed right now."),
                // NewPipe reports bits/sec; ResolvedAudio uses kbps.
                bitrateKbps = if (bitrate > 0) (bitrate + 500) / 1_000 else null,
                format = chosen.format?.name ?: "audio",
                source = AudioSource.YOUTUBE_MUSIC,
            )
        } catch (e: StreamUnavailableException) {
            throw e
        } catch (e: Exception) {
            throw StreamUnavailableException(
                "Couldn't get a stream for this track. It may be unavailable in your region.",
                e,
            )
        }
    }

    private class CachedAudio(val audio: ResolvedAudio, val createdAt: Long)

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
