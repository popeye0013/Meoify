package com.meoify.music.data.remote

import com.meoify.music.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class LyricLine(
    val timeMs: Long,
    val text: String,
)

@Serializable
data class TrackLyrics(
    val lines: List<LyricLine> = emptyList(),
    val plain: String? = null,
    val synced: Boolean = false,
) {
    val isEmpty: Boolean get() = lines.isEmpty() && plain.isNullOrBlank()
}

/** One LRCLIB result, kept with the metadata used to match it to a track. */
internal data class LyricsCandidate(
    val title: String,
    val artist: String,
    val album: String?,
    val durationMs: Long,
    val lyrics: TrackLyrics,
)

/**
 * Synced lyrics from LRCLIB, with a plain-text fallback.
 * Network failures are deliberately soft: the player shows "lyrics unavailable"
 * rather than failing playback.
 *
 * LRCLIB search often returns live, karaoke and cover versions of the same
 * song. Picking the first synced result makes the lyrics drift out of time, so
 * results are scored with the same title/artist/duration rules used for
 * artwork, and the closest recording wins.
 */
enum class LyricsProvider(val label: String, val subtitle: String) {
    AUTO("Auto", "Try BetterLyrics, then LRCLIB automatically"),
    BETTER_LYRICS("BetterLyrics", "Time-synced TTML lyrics from BetterLyrics"),
    LRCLIB("LRCLIB", "Community synced & plain lyrics"),
    YOUTUBE_MUSIC("YouTube Music", "Prefer YouTube Music metadata / LRCLIB fallback"),
}

class LyricsApi(private val client: OkHttpClient) {

    private val cache = ConcurrentHashMap<String, TrackLyrics>()

    suspend fun load(
        track: Track,
        provider: LyricsProvider = LyricsProvider.AUTO,
    ): TrackLyrics = withContext(Dispatchers.IO) {
        val cacheKey = "${provider.name}|${track.id}"
        cache[cacheKey]?.let { return@withContext it }

        // Try all providers, keeping the first plain result as a fallback while
        // continuing to look for properly time-synced lyrics.
        val order = when (provider) {
            LyricsProvider.AUTO -> listOf(
                LyricsProvider.YOUTUBE_MUSIC,
                LyricsProvider.LRCLIB,
                LyricsProvider.BETTER_LYRICS,
            )
            LyricsProvider.BETTER_LYRICS -> listOf(LyricsProvider.BETTER_LYRICS, LyricsProvider.LRCLIB, LyricsProvider.YOUTUBE_MUSIC)
            LyricsProvider.LRCLIB -> listOf(LyricsProvider.LRCLIB, LyricsProvider.BETTER_LYRICS, LyricsProvider.YOUTUBE_MUSIC)
            LyricsProvider.YOUTUBE_MUSIC -> listOf(LyricsProvider.YOUTUBE_MUSIC, LyricsProvider.LRCLIB, LyricsProvider.BETTER_LYRICS)
        }
        var result: TrackLyrics? = null
        var plainFallback: TrackLyrics? = null
        for (p in order) {
            val attempt = runCatching {
                when (p) {
                    LyricsProvider.BETTER_LYRICS -> fetchBetterLyrics(track)
                    LyricsProvider.LRCLIB -> fetchLrcLib(track)
                    LyricsProvider.YOUTUBE_MUSIC -> fetchYouTubeMusicLyrics(track.id)
                    LyricsProvider.AUTO -> null
                }
            }.getOrNull()
            if (attempt != null && !attempt.isEmpty) {
                if (attempt.synced && attempt.lines.isNotEmpty()) {
                    result = attempt
                    break
                } else if (plainFallback == null) {
                    plainFallback = attempt
                }
            }
        }
        if (result == null) {
            val extras = listOf(
                { fetchLyricsPlus(track, source = null) },
                { fetchLyricsPlus(track, source = "apple") },
                { fetchLyricsPlus(track, source = "spotify") },
                { fetchKuGouLyrics(track) },
                { fetchSimpMusicLyrics(track.id) },
                { fetchTextylLyrics(track) },
                { fetchGeniusLyrics(track) },
                { fetchLyricsOvh(track) },
            )
            for (fetcher in extras) {
                val attempt = runCatching { fetcher() }.getOrNull()
                if (attempt != null && !attempt.isEmpty) {
                    if (attempt.synced && attempt.lines.isNotEmpty()) {
                        result = attempt
                        break
                    } else if (plainFallback == null) {
                        plainFallback = attempt
                    }
                }
            }
        }
        val finalResult = result ?: plainFallback ?: TrackLyrics()
        // Don't cache a miss: a timeout must not hide lyrics for the rest of
        // the session. Reopening the lyrics view retries.
        if (!finalResult.isEmpty) {
            if (cache.size > 80) cache.clear()
            cache[cacheKey] = finalResult
        }
        finalResult
    }

    /**
     * Queries LyricsPlus v2, which aggregates Apple Music, Spotify, and Musixmatch
     * time-synced lyrics. Pass [source] = "apple" or "spotify" to bias the upstream.
     */
    private fun fetchLyricsPlus(track: Track, source: String?): TrackLyrics? {
        val title = titlesFor(track).firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val artist = artistFor(track)
        val hosts = listOf(
            "https://lyricsplus.prjktla.workers.dev",
            "https://lyricsplus-seven.vercel.app",
        )
        for (host in hosts) {
            val url = "$host/v2/lyrics/get".toHttpUrl().newBuilder()
                .addQueryParameter("title", title)
                .apply {
                    if (artist.isNotBlank()) addQueryParameter("artist", artist)
                    track.album?.takeIf { it.isNotBlank() }?.let { addQueryParameter("album", it) }
                    if (track.durationMs > 0) addQueryParameter("duration", (track.durationMs / 1000).toString())
                    if (!source.isNullOrBlank()) addQueryParameter("source", source)
                }
                .build()
            val body = get(url.toString()) ?: continue
            val parsed = runCatching {
                val root = Json.parseToJsonElement(body).jsonObject
                val arr = root["lyrics"]?.jsonArray ?: return@runCatching null
                val lines = arr.mapNotNull { el ->
                    val obj = el.jsonObject
                    val timeMs = obj["time"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: return@mapNotNull null
                    val text = obj["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (text.isEmpty()) null else LyricLine(timeMs.coerceAtLeast(0L), text)
                }.sortedBy { it.timeMs }
                if (lines.isNotEmpty()) {
                    val synced = root["type"]?.jsonPrimitive?.contentOrNull?.equals("Plain", ignoreCase = true) != true
                    TrackLyrics(
                        lines = if (synced) lines else emptyList(),
                        plain = lines.joinToString("\n") { it.text },
                        synced = synced,
                    )
                } else {
                    null
                }
            }.getOrNull()
            if (parsed != null && !parsed.isEmpty) return parsed
        }
        return null
    }

    /** Fetches synced LRC lyrics from KuGou's public search & download API. */
    private fun fetchKuGouLyrics(track: Track): TrackLyrics? {
        val title = titlesFor(track).firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val artist = artistFor(track)
        val keyword = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" - ")
        val searchUrl = "https://lyrics.kugou.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("ver", "1")
            .addQueryParameter("man", "yes")
            .addQueryParameter("client", "pc")
            .addQueryParameter("keyword", keyword)
            .apply {
                if (track.durationMs > 0) addQueryParameter("duration", track.durationMs.toString())
            }
            .build()
        val searchBody = get(searchUrl.toString()) ?: return null
        return runCatching {
            val candidates = Json.parseToJsonElement(searchBody).jsonObject["candidates"]?.jsonArray
                ?: return@runCatching null
            val normTitle = MusicArtworkMatch.normalize(title)
            val normArtist = MusicArtworkMatch.normalize(artist)
            val matched = candidates.mapNotNull { el ->
                val obj = el.jsonObject
                val song = obj["song"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val singer = obj["singer"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val durMs = obj["duration"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
                val songNorm = MusicArtworkMatch.normalize(song)
                val singerNorm = MusicArtworkMatch.normalize(singer)
                val titleOk = songNorm == normTitle || songNorm.contains(normTitle) || normTitle.contains(songNorm)
                val artistOk = normArtist.isBlank() || singerNorm.contains(normArtist) || normArtist.contains(singerNorm)
                val durOk = track.durationMs <= 0L || durMs <= 0L || kotlin.math.abs(durMs - track.durationMs) <= 15_000L
                if (titleOk && artistOk && durOk) obj else null
            }.firstOrNull() ?: return@runCatching null
            val id = matched["id"]?.jsonPrimitive?.contentOrNull ?: return@runCatching null
            val accessKey = matched["accesskey"]?.jsonPrimitive?.contentOrNull ?: return@runCatching null
            val dlUrl = "https://lyrics.kugou.com/download".toHttpUrl().newBuilder()
                .addQueryParameter("ver", "1")
                .addQueryParameter("client", "pc")
                .addQueryParameter("id", id)
                .addQueryParameter("accesskey", accessKey)
                .addQueryParameter("fmt", "lrc")
                .addQueryParameter("charset", "utf8")
                .build()
            val dlBody = get(dlUrl.toString()) ?: return@runCatching null
            val b64 = Json.parseToJsonElement(dlBody).jsonObject["content"]?.jsonPrimitive?.contentOrNull
                ?: return@runCatching null
            val lrc = String(android.util.Base64.decode(b64, android.util.Base64.DEFAULT), Charsets.UTF_8)
            val lines = parseLrc(lrc)
            if (lines.isNotEmpty()) {
                TrackLyrics(lines = lines, plain = lines.joinToString("\n") { it.text }, synced = true)
            } else {
                val plain = lrc.lineSequence()
                    .map { it.replace(STAMP, "").trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("[") }
                    .joinToString("\n")
                if (plain.isNotBlank()) TrackLyrics(plain = plain, synced = false) else null
            }
        }.getOrNull()
    }

    /** Searches Genius and extracts public plain lyrics text from the song page. */
    private fun fetchGeniusLyrics(track: Track): TrackLyrics? {
        val title = titlesFor(track).lastOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val artist = artistFor(track)
        val q = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
        val searchUrl = "https://genius.com/api/search/multi".toHttpUrl().newBuilder()
            .addQueryParameter("q", q)
            .build()
        val searchBody = get(searchUrl.toString()) ?: return null
        val songUrl = runCatching {
            val sections = Json.parseToJsonElement(searchBody).jsonObject["response"]
                ?.jsonObject?.get("sections")?.jsonArray ?: return@runCatching null
            val songSection = sections.firstOrNull {
                it.jsonObject["type"]?.jsonPrimitive?.contentOrNull == "song"
            }?.jsonObject ?: return@runCatching null
            val normTitle = MusicArtworkMatch.normalize(title)
            val normArtist = MusicArtworkMatch.normalize(artist)
            songSection["hits"]?.jsonArray?.firstOrNull { hit ->
                val res = hit.jsonObject["result"]?.jsonObject ?: return@firstOrNull false
                val hitTitle = MusicArtworkMatch.normalize(res["title"]?.jsonPrimitive?.contentOrNull.orEmpty())
                val hitArtist = MusicArtworkMatch.normalize(res["primary_artist"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty())
                val titleOk = hitTitle == normTitle || hitTitle.contains(normTitle) || normTitle.contains(hitTitle)
                val artistOk = normArtist.isBlank() || hitArtist.contains(normArtist) || normArtist.contains(hitArtist)
                titleOk && artistOk
            }?.jsonObject?.get("result")?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: return null
        val html = runCatching {
            val req = Request.Builder()
                .url(songUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                resp.body?.string()
            }
        }.getOrNull() ?: return null
        val containerRegex = Regex("""<div[^>]*data-lyrics-container="true"[^>]*>(.*?)</div>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val text = containerRegex.findAll(html).joinToString("\n") { m ->
            m.groupValues[1]
                .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("""<[^>]+>"""), "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#x27;", "'")
                .replace("&#39;", "'")
                .trim()
        }.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        return if (text.isNotBlank()) TrackLyrics(plain = text, synced = false) else null
    }

    private fun fetchSimpMusicLyrics(videoId: String): TrackLyrics? {
        if (videoId.isBlank() || videoId.startsWith("local_") || videoId.startsWith("device_")) return null
        val body = get("https://api-lyrics.simpmusic.org/v1/$videoId") ?: return null
        return runCatching {
            val root = Json.parseToJsonElement(body).jsonObject
            val data = root["data"] as? JsonObject ?: root
            val synced = data["syncedLyrics"]?.jsonPrimitive?.contentOrNull
                ?: data["lrc"]?.jsonPrimitive?.contentOrNull
            val plain = data["plainLyrics"]?.jsonPrimitive?.contentOrNull
                ?: data["plain"]?.jsonPrimitive?.contentOrNull
            if (!synced.isNullOrBlank()) {
                val lines = parseLrc(synced)
                if (lines.isNotEmpty()) return@runCatching TrackLyrics(lines = lines, plain = plain, synced = true)
            }
            if (!plain.isNullOrBlank()) TrackLyrics(plain = plain, synced = false) else null
        }.getOrNull()
    }

    private fun fetchTextylLyrics(track: Track): TrackLyrics? {
        val title = titlesFor(track).lastOrNull() ?: return null
        val artist = artistFor(track)
        val q = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" ")
        if (q.isBlank()) return null
        val url = "https://api.textyl.co/api/lyrics".toHttpUrl().newBuilder()
            .addQueryParameter("q", q)
            .build()
        val body = get(url.toString()) ?: return null
        return runCatching {
            val arr = Json.parseToJsonElement(body).jsonArray
            val lines = arr.mapNotNull { el ->
                val obj = el.jsonObject
                val seconds = obj["seconds"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return@mapNotNull null
                val text = obj["lyrics"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (text.isEmpty()) null else LyricLine((seconds * 1_000.0).toLong().coerceAtLeast(0L), text)
            }.sortedBy { it.timeMs }
            if (lines.isNotEmpty()) {
                TrackLyrics(lines = lines, plain = lines.joinToString("\n") { it.text }, synced = true)
            } else {
                null
            }
        }.getOrNull()
    }

    private fun fetchLyricsOvh(track: Track): TrackLyrics? {
        val artist = artistFor(track).takeIf { it.isNotBlank() } ?: return null
        val title = titlesFor(track).firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val url = "https://api.lyrics.ovh/v1".toHttpUrl().newBuilder()
            .addPathSegment(artist)
            .addPathSegment(title)
            .build()
        val body = get(url.toString()) ?: return null
        return runCatching {
            val lyrics = Json.parseToJsonElement(body).jsonObject["lyrics"]?.jsonPrimitive?.contentOrNull?.trim()
            if (!lyrics.isNullOrBlank()) TrackLyrics(plain = lyrics, synced = false) else null
        }.getOrNull()
    }

    private fun fetchYouTubeMusicLyrics(videoId: String): TrackLyrics? {
        if (videoId.isBlank() || videoId.startsWith("local_") || videoId.startsWith("device_")) return null
        val jsonMedia = "application/json; charset=utf-8".toMediaType()
        val clientCtx = """{"client":{"clientName":"WEB_REMIX","clientVersion":"1.20250101.01.00","hl":"en","gl":"US"}}"""
        val nextReq = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/next")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Origin", "https://music.youtube.com")
            .post("""{"videoId":"$videoId","context":$clientCtx}""".toRequestBody(jsonMedia))
            .build()
        val nextBody = client.newCall(nextReq).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string().orEmpty()
        }
        // Locate the lyrics tab browseId (always starts with MPLYt_ on YouTube Music).
        val browseId = Regex(""""browseId"\s*:\s*"(MPLYt_[^"]+)"""").find(nextBody)?.groupValues?.get(1)
            ?: return null

        val browseReq = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/browse")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Origin", "https://music.youtube.com")
            .post("""{"browseId":"$browseId","context":$clientCtx}""".toRequestBody(jsonMedia))
            .build()
        val browseBody = client.newCall(browseReq).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string().orEmpty()
        }
        val root = runCatching { Json.parseToJsonElement(browseBody) }.getOrNull() ?: return null
        val text = findYtLyricsText(root)?.trim().orEmpty()
        if (text.isBlank()) return null
        return TrackLyrics(plain = text, synced = false)
    }

    private fun findYtLyricsText(element: kotlinx.serialization.json.JsonElement): String? {
        when (element) {
            is JsonObject -> {
                val shelf = element["musicDescriptionShelfRenderer"] as? JsonObject
                if (shelf != null) {
                    val runs = (shelf["description"] as? JsonObject)?.get("runs")
                    if (runs != null) {
                        val joined = runCatching {
                            runs.jsonArray.joinToString("") {
                                it.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            }
                        }.getOrNull()
                        if (!joined.isNullOrBlank()) return joined
                    }
                }
                for ((_, value) in element) {
                    findYtLyricsText(value)?.let { return it }
                }
            }
            is kotlinx.serialization.json.JsonArray -> {
                for (item in element) {
                    findYtLyricsText(item)?.let { return it }
                }
            }
            else -> Unit
        }
        return null
    }

    private fun fetchBetterLyrics(track: Track): TrackLyrics? {
        val artist = artistFor(track)
        for (title in titlesFor(track)) {
            val exactUrl = "https://lyrics-api.boidu.dev/getLyrics".toHttpUrl().newBuilder()
                .addQueryParameter("s", title)
                .apply {
                    if (artist.isNotBlank()) addQueryParameter("a", artist)
                    track.album?.takeIf { it.isNotBlank() }?.let { addQueryParameter("al", it) }
                    if (track.durationMs > 0) addQueryParameter("d", (track.durationMs / 1000).toString())
                }
                .build()
            parseBetterLyricsBody(get(exactUrl.toString()))?.let { return it }

            // Retry without album/duration when exact metadata misses.
            val looseUrl = "https://lyrics-api.boidu.dev/getLyrics".toHttpUrl().newBuilder()
                .addQueryParameter("s", title)
                .apply { if (artist.isNotBlank()) addQueryParameter("a", artist) }
                .build()
            parseBetterLyricsBody(get(looseUrl.toString()))?.let { return it }
        }
        return null
    }

    private fun parseBetterLyricsBody(body: String?): TrackLyrics? {
        if (body.isNullOrBlank()) return null
        val ttml = runCatching {
            Json.parseToJsonElement(body).jsonObject["ttml"]?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: return null
        val lines = parseTtml(ttml)
        return if (lines.isNotEmpty()) {
            TrackLyrics(
                lines = lines,
                plain = lines.joinToString("\n") { it.text },
                synced = true,
            )
        } else {
            null
        }
    }

    private fun parseTtml(ttml: String): List<LyricLine> {
        val pRegex = Regex("""<p[^>]*begin="([^"]+)"[^>]*>(.*?)</p>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val tagRegex = Regex("<[^>]+>")
        val out = mutableListOf<LyricLine>()
        pRegex.findAll(ttml).forEach { match ->
            val timeMs = parseTtmlTime(match.groupValues[1]) ?: return@forEach
            val text = match.groupValues[2]
                .replace(tagRegex, "")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .trim()
            if (text.isNotEmpty()) out.add(LyricLine(timeMs, text))
        }
        return out.sortedBy { it.timeMs }
    }

    private fun parseTtmlTime(raw: String): Long? {
        val s = raw.trim()
        if (s.endsWith("ms")) return s.removeSuffix("ms").toDoubleOrNull()?.toLong()
        if (s.endsWith("s")) return s.removeSuffix("s").toDoubleOrNull()?.times(1_000)?.toLong()
        val parts = s.split(":")
        return when (parts.size) {
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val sec = parts[1].toDoubleOrNull() ?: return null
                m * 60_000L + (sec * 1_000.0).toLong()
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val sec = parts[2].toDoubleOrNull() ?: return null
                h * 3_600_000L + m * 60_000L + (sec * 1_000.0).toLong()
            }
            else -> s.toDoubleOrNull()?.times(1_000)?.toLong()
        }
    }

    private fun fetchLrcLib(track: Track): TrackLyrics? {
        val exact = runCatching { fetchExact(track) }.getOrNull()
        if (exact?.synced == true && !exact.isEmpty) return exact

        val searched = runCatching { fetchSearch(track) }.getOrNull()
        if (searched != null && !searched.isEmpty) return searched

        return exact?.takeIf { !it.isEmpty }
    }

    private fun fetchExact(track: Track): TrackLyrics? {
        for (title in titlesFor(track)) {
            val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", title)
                .addQueryParameter("artist_name", artistFor(track))
                .apply {
                    track.album?.takeIf { it.isNotBlank() }?.let { addQueryParameter("album_name", it) }
                    if (track.durationMs > 0) addQueryParameter("duration", (track.durationMs / 1000).toString())
                }
                .build()
            val body = get(url.toString()) ?: continue
            val parsed = runCatching { parse(Json.parseToJsonElement(body).jsonObject) }.getOrNull()
            if (parsed != null && !parsed.isEmpty) return parsed
        }
        return null
    }

    private fun fetchSearch(track: Track): TrackLyrics? {
        val artist = artistFor(track)
        val candidates = mutableListOf<LyricsCandidate>()
        for (title in titlesFor(track)) {
            val builder = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", title)
            if (artist.isNotBlank()) builder.addQueryParameter("artist_name", artist)
            val body = get(builder.build().toString()) ?: continue

            val array = runCatching { Json.parseToJsonElement(body).jsonArray }.getOrNull() ?: continue
            candidates += array.mapNotNull { runCatching { candidate(it.jsonObject) }.getOrNull() }

            // Stop as soon as a result actually matches this recording. A
            // poorly matched live version should not stop the next query.
            val synced = candidates.filter { it.lyrics.synced }
            if (bestLyrics(track, synced) != null) break
        }
        val best = bestLyrics(track, candidates.filter { it.lyrics.synced })?.lyrics
            ?: bestLyrics(track, candidates)?.lyrics
        if (best != null && !best.isEmpty) return best

        // Broad query fallback for featuring artists / alternate titles.
        val qTitle = titlesFor(track).lastOrNull() ?: return null
        val queries = listOfNotNull(
            listOf(qTitle, artist).filter { it.isNotBlank() }.joinToString(" ").takeIf { it.isNotBlank() },
            qTitle.takeIf { it.isNotBlank() && artist.isNotBlank() },
        ).distinct()
        for (q in queries) {
            val broadUrl = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", q)
                .build()
            val broadBody = get(broadUrl.toString()) ?: continue
            val broadArr = runCatching { Json.parseToJsonElement(broadBody).jsonArray }.getOrNull() ?: continue
            val broadCandidates = broadArr.mapNotNull { runCatching { candidate(it.jsonObject) }.getOrNull() }
            val picked = bestLyrics(track, broadCandidates.filter { it.lyrics.synced })?.lyrics
                ?: bestLyrics(track, broadCandidates)?.lyrics
            if (picked != null && !picked.isEmpty) return picked
        }
        return null
    }

    /** Full title plus the cleaned song name, e.g. without "Official Video". */
    private fun titlesFor(track: Track): List<String> {
        val title = track.title.trim()
        if (title.isBlank()) return emptyList()
        val core = MusicArtworkMatch.coreTitle(title).ifBlank { title }
        return listOf(title, core).distinctBy { MusicArtworkMatch.normalize(it) }
    }

    private fun artistFor(track: Track): String =
        track.artist.substringBefore(",").removeSuffix(" - Topic").trim()

    private fun candidate(root: JsonObject): LyricsCandidate? {
        val title = root["trackName"]?.jsonPrimitive?.contentOrNull ?: return null
        val lyrics = parse(root)
        if (lyrics.isEmpty) return null
        val durationMs = root["duration"]?.jsonPrimitive?.contentOrNull
            ?.toDoubleOrNull()
            ?.times(1_000)
            ?.toLong()
            ?: 0L
        return LyricsCandidate(
            title = title,
            artist = root["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            album = root["albumName"]?.jsonPrimitive?.contentOrNull,
            durationMs = durationMs,
            lyrics = lyrics,
        )
    }

    /** The best matching candidate, using the artwork title/artist rules. */
    internal fun bestLyrics(track: Track, candidates: List<LyricsCandidate>): LyricsCandidate? {
        if (candidates.isEmpty()) return null
        val artworkCandidates = candidates.map { candidate ->
            ArtworkCandidate(
                title = candidate.title,
                artist = candidate.artist,
                album = candidate.album,
                durationMs = candidate.durationMs,
                artworkUrl = "",
            )
        }
        val best = MusicArtworkMatch.best(track, artworkCandidates) ?: return null
        return candidates[artworkCandidates.indexOf(best)]
    }

    private fun get(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Meoify/1.0.25 (Android)")
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()
        }
    }.getOrNull()

    private fun parse(root: JsonObject): TrackLyrics {
        val synced = root["syncedLyrics"]?.jsonPrimitive?.contentOrNull
        val plain = root["plainLyrics"]?.jsonPrimitive?.contentOrNull
        if (!synced.isNullOrBlank()) {
            val lines = parseLrc(synced)
            if (lines.isNotEmpty()) return TrackLyrics(lines = lines, plain = plain, synced = true)
        }
        return TrackLyrics(plain = plain)
    }

    /**
     * Parses LRC text, including multiple timestamps per line, 1–3 digit
     * fractions and the `[offset:±ms]` tag that many lyrics files use.
     */
    internal fun parseLrc(raw: String): List<LyricLine> {
        val offsetMs = OFFSET.find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val out = mutableListOf<LyricLine>()
        raw.lineSequence().forEach { line ->
            val matches = STAMP.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(STAMP, "").trim()
            if (text.isEmpty()) return@forEach
            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@forEach
                val seconds = match.groupValues[2].toLongOrNull() ?: return@forEach
                val fraction = match.groupValues[3]
                val millis = when (fraction.length) {
                    0 -> 0L
                    1 -> fraction.toLongOrNull()?.times(100) ?: 0L
                    2 -> fraction.toLongOrNull()?.times(10) ?: 0L
                    else -> fraction.take(3).toLongOrNull() ?: 0L
                }
                val time = minutes * 60_000 + seconds * 1_000 + millis + offsetMs
                out.add(LyricLine(time.coerceAtLeast(0L), text))
            }
        }
        return out.distinctBy { it.timeMs to it.text }.sortedBy { it.timeMs }
    }

    private companion object {
        val OFFSET = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
        val STAMP = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    }
}
