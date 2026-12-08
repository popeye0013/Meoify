package com.meoify.music.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Base64
import java.util.Locale

data class ExternalTrack(
    val title: String,
    val artist: String = "",
    val durationMs: Long = 0L,
    val videoId: String? = null,
)

data class ExternalPlaylist(
    val title: String,
    val source: String,
    val tracks: List<ExternalTrack>,
    val coverUrl: String? = null,
)

/**
 * Link-to-playlist and file/text playlist importers for Meoify:
 * Apple Music, Deezer, Tidal, Amazon Music, and CSV/TSV/M3U/M3U8/JSON/plain text.
 */
class ExternalPlaylistImporters(private val client: OkHttpClient) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Volatile
    private var cachedAppleToken: String? = null

    @Volatile
    private var appleTokenExpirySec: Long = 0L

    suspend fun importFromLink(raw: String): ExternalPlaylist = withContext(Dispatchers.IO) {
        val value = raw.trim()
        when {
            isAppleMusicUrl(value) -> importAppleMusic(value)
            isDeezerUrl(value) -> importDeezer(value)
            isTidalUrl(value) -> importTidal(value)
            isAmazonMusicUrl(value) -> importAmazonMusic(value)
            else -> throw MusicApiException("Unsupported playlist link.")
        }
    }

    fun isAppleMusicUrl(raw: String): Boolean {
        val lower = raw.trim().lowercase()
        return lower.contains("music.apple.com") || lower.startsWith("pl.")
    }

    fun isDeezerUrl(raw: String): Boolean {
        val lower = raw.trim().lowercase()
        return lower.contains("deezer.com") || lower.contains("deezer.page.link")
    }

    fun isTidalUrl(raw: String): Boolean = raw.trim().lowercase().contains("tidal.com")

    fun isAmazonMusicUrl(raw: String): Boolean {
        val lower = raw.trim().lowercase()
        return lower.contains("music.amazon.") || lower.matches(Regex("^b0[a-z0-9]{8}$"))
    }

    // --- Apple Music ---

    private fun importAppleMusic(raw: String): ExternalPlaylist {
        val trimmed = raw.trim()
        val playlistMatch = Regex(
            """music\.apple\.com(?:/([a-z]{2}))?/playlist/(?:[^/]+/)?(pl\.[a-zA-Z0-9_-]+)""",
            RegexOption.IGNORE_CASE
        ).find(trimmed)
        val albumMatch =
            Regex("""music\.apple\.com(?:/([a-z]{2}))?/album/(?:[^/]+/)?(\d+)""", RegexOption.IGNORE_CASE).find(trimmed)
        val directPl = Regex("""(pl\.[a-zA-Z0-9_-]+)""").find(trimmed)?.groupValues?.get(1)

        val (storefront, id, isAlbum) = when {
            playlistMatch != null -> Triple(
                playlistMatch.groupValues[1].ifBlank { Locale.getDefault().country.ifBlank { "us" } }.lowercase(),
                playlistMatch.groupValues[2],
                false,
            )

            albumMatch != null -> Triple(
                albumMatch.groupValues[1].ifBlank { Locale.getDefault().country.ifBlank { "us" } }.lowercase(),
                albumMatch.groupValues[2],
                true,
            )

            directPl != null -> Triple(Locale.getDefault().country.ifBlank { "us" }.lowercase(), directPl, false)
            else -> throw MusicApiException("Couldn't find an Apple Music playlist or album ID.")
        }

        val token = getAppleDevToken()
            ?: throw MusicApiException("Couldn't authenticate with Apple Music.")

        val endpoint = if (isAlbum) {
            "https://api.music.apple.com/v1/catalog/$storefront/albums/$id"
        } else {
            "https://api.music.apple.com/v1/catalog/$storefront/playlists/$id"
        }
        val metaBody = getText(
            endpoint,
            mapOf("Authorization" to "Bearer $token", "Origin" to "https://music.apple.com"),
        ) ?: throw MusicApiException("Apple Music item not found.")

        val metaRoot = json.parseToJsonElement(metaBody).jsonObject
        val item = (metaRoot["data"] as? JsonArray)?.firstOrNull()?.asObject()
            ?: throw MusicApiException("Apple Music playlist data was empty.")
        val attrs = item["attributes"]?.asObject()
        val title = attrs?.get("name")?.readStr() ?: if (isAlbum) "Apple Music album" else "Apple Music playlist"
        val albumArtist = attrs?.get("artistName")?.readStr().orEmpty()
        val coverUrl = attrs?.get("artwork")?.asObject()?.get("url")?.readStr()
            ?.replace("{w}", "600")
            ?.replace("{h}", "600")

        val tracks = mutableListOf<ExternalTrack>()
        if (isAlbum) {
            var page = item["relationships"]?.asObject()?.get("tracks")?.asObject()
            var rounds = 0
            while (page != null && rounds < 50 && tracks.size < 10_000) {
                val data = page["data"] as? JsonArray ?: break
                for (t in data) {
                    val tAttrs = t.asObject()?.get("attributes")?.asObject() ?: continue
                    val name = tAttrs["name"]?.readStr()?.trim()?.takeIf { it.isNotBlank() } ?: continue
                    val artist = tAttrs["artistName"]?.readStr()?.trim() ?: albumArtist
                    val dur = tAttrs["durationInMillis"]?.readLong() ?: 0L
                    tracks += ExternalTrack(name, artist, dur)
                }
                val next = page["next"]?.readStr() ?: break
                val nextUrl = if (next.startsWith("/")) "https://api.music.apple.com$next" else next
                val nextBody = getText(
                    nextUrl,
                    mapOf("Authorization" to "Bearer $token", "Origin" to "https://music.apple.com"),
                ) ?: break
                page = json.parseToJsonElement(nextBody).jsonObject
                rounds++
            }
        } else {
            var nextUrl: String? = "https://api.music.apple.com/v1/catalog/$storefront/playlists/$id/tracks?limit=100"
            var rounds = 0
            while (nextUrl != null && rounds < 100 && tracks.size < 10_000) {
                val body = getText(
                    nextUrl,
                    mapOf("Authorization" to "Bearer $token", "Origin" to "https://music.apple.com"),
                ) ?: break
                val root = json.parseToJsonElement(body).jsonObject
                val data = root["data"] as? JsonArray ?: break
                for (t in data) {
                    val tAttrs = t.asObject()?.get("attributes")?.asObject() ?: continue
                    val name = tAttrs["name"]?.readStr()?.trim()?.takeIf { it.isNotBlank() } ?: continue
                    val artist = tAttrs["artistName"]?.readStr()?.trim().orEmpty()
                    val dur = tAttrs["durationInMillis"]?.readLong() ?: 0L
                    tracks += ExternalTrack(name, artist, dur)
                }
                val next = root["next"]?.readStr()
                nextUrl = next?.let { if (it.startsWith("/")) "https://api.music.apple.com$it" else it }
                rounds++
            }
        }

        if (tracks.isEmpty()) throw MusicApiException("No tracks found in that Apple Music link.")
        return ExternalPlaylist(title = title, source = "Apple Music", tracks = tracks, coverUrl = coverUrl)
    }

    private fun getAppleDevToken(): String? {
        val now = System.currentTimeMillis() / 1000L
        cachedAppleToken?.let { if (appleTokenExpirySec - now > 300L) return it }
        val html = getText("https://music.apple.com/browse") ?: return null
        val bundle = Regex("""/assets/index[^"'\s]*\.js""").find(html)?.value ?: return null
        val js = getText("https://music.apple.com$bundle") ?: return null
        val jwt = Regex("""eyJ[A-Za-z0-9_-]{20,}\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""").find(js)?.value ?: return null
        var exp = now + 86_400L
        runCatching {
            val parts = jwt.split('.')
            if (parts.size >= 2) {
                val payload = String(Base64.getUrlDecoder().decode(parts[1]))
                exp = json.parseToJsonElement(payload).jsonObject["exp"]?.readLong() ?: exp
            }
        }
        cachedAppleToken = jwt
        appleTokenExpirySec = exp
        return jwt
    }

    // --- Deezer ---

    private fun importDeezer(raw: String): ExternalPlaylist {
        var trimmed = raw.trim()
        if (trimmed.contains("deezer.page.link", ignoreCase = true)) {
            val req = Request.Builder().url(trimmed).header("User-Agent", InnerTube.USER_AGENT).get().build()
            client.newCall(req).execute().use { res ->
                trimmed = res.request.url.toString()
            }
        }
        val playlistMatch = Regex("""deezer\.com(?:/[a-z]{2})?/playlist/(\d+)""", RegexOption.IGNORE_CASE).find(trimmed)
        val albumMatch = Regex("""deezer\.com(?:/[a-z]{2})?/album/(\d+)""", RegexOption.IGNORE_CASE).find(trimmed)
        val (isAlbum, id) = when {
            playlistMatch != null -> false to playlistMatch.groupValues[1]
            albumMatch != null -> true to albumMatch.groupValues[1]
            else -> throw MusicApiException("Couldn't find a Deezer playlist or album ID.")
        }

        val apiBase = if (isAlbum) "https://api.deezer.com/album/$id" else "https://api.deezer.com/playlist/$id"
        val body = getText(apiBase) ?: throw MusicApiException("Deezer item not found.")
        val root = json.parseToJsonElement(body).jsonObject
        if (root.containsKey("error")) {
            val msg = root["error"]?.asObject()?.get("message")?.readStr() ?: "Deezer API error"
            throw MusicApiException(msg)
        }

        val title = root["title"]?.readStr() ?: if (isAlbum) "Deezer album" else "Deezer playlist"
        val coverUrl = root["picture_xl"]?.readStr()
            ?: root["picture_big"]?.readStr()
            ?: root["picture_medium"]?.readStr()
            ?: root["picture"]?.readStr()
            ?: root["cover_xl"]?.readStr()
            ?: root["cover_big"]?.readStr()
            ?: root["cover_medium"]?.readStr()
            ?: root["cover"]?.readStr()
        val albumArtist = root["artist"]?.asObject()?.get("name")?.readStr().orEmpty()
        val tracks = mutableListOf<ExternalTrack>()

        if (!isAlbum) {
            val initial = root["tracks"]?.asObject()?.get("data") as? JsonArray
            initial?.forEach { item ->
                val obj = item.asObject() ?: return@forEach
                val t = obj["title"]?.readStr()?.trim()?.takeIf { it.isNotBlank() } ?: return@forEach
                val a = obj["artist"]?.asObject()?.get("name")?.readStr()?.trim().orEmpty()
                val d = (obj["duration"]?.readLong() ?: 0L) * 1000L
                tracks += ExternalTrack(t, a, d)
            }
        }

        var nextUrl: String? = if (isAlbum) {
            "https://api.deezer.com/album/$id/tracks"
        } else {
            root["tracks"]?.asObject()?.get("next")?.readStr()
        }
        var rounds = 0
        while (nextUrl != null && rounds < 200 && tracks.size < 10_000) {
            val pageBody = getText(nextUrl) ?: break
            val pageRoot = json.parseToJsonElement(pageBody).jsonObject
            val data = pageRoot["data"] as? JsonArray ?: break
            for (item in data) {
                val obj = item.asObject() ?: continue
                val t = obj["title"]?.readStr()?.trim()?.takeIf { it.isNotBlank() } ?: continue
                val a = obj["artist"]?.asObject()?.get("name")?.readStr()?.trim() ?: albumArtist
                val d = (obj["duration"]?.readLong() ?: 0L) * 1000L
                tracks += ExternalTrack(t, a, d)
            }
            nextUrl = pageRoot["next"]?.readStr()
            rounds++
        }

        if (tracks.isEmpty()) throw MusicApiException("No tracks found in that Deezer link.")
        return ExternalPlaylist(title = title, source = "Deezer", tracks = tracks, coverUrl = coverUrl)
    }

    // --- Tidal ---

    private fun importTidal(raw: String): ExternalPlaylist {
        val trimmed = raw.trim()
        val pl = Regex("""tidal\.com(?:/browse)?/playlist/([a-f0-9-]+)""", RegexOption.IGNORE_CASE).find(trimmed)
        val al = Regex("""tidal\.com(?:/browse)?/album/(\d+)""", RegexOption.IGNORE_CASE).find(trimmed)
        val tr = Regex("""tidal\.com(?:/browse)?/track/(\d+)""", RegexOption.IGNORE_CASE).find(trimmed)

        val embedUrl = when {
            pl != null -> "https://embed.tidal.com/playlists/${pl.groupValues[1]}"
            al != null -> "https://embed.tidal.com/albums/${al.groupValues[1]}"
            tr != null -> "https://embed.tidal.com/tracks/${tr.groupValues[1]}"
            else -> throw MusicApiException("Couldn't find a Tidal playlist, album, or track ID.")
        }
        val html = getText(embedUrl) ?: throw MusicApiException("Tidal item not found.")
        val title = Regex("""<meta\s+property="og:title"\s+content="([^"]+)"""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.trim()
            ?: Regex("""<title>([^<]+)</title>""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1)?.replace(" | TIDAL", "")?.trim()
            ?: "Tidal playlist"
        val coverUrl = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.trim()

        val tracks = mutableListOf<ExternalTrack>()
        val nextData = Regex("""<script id="__NEXT_DATA__"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)
        if (nextData != null) {
            val root = runCatching { json.parseToJsonElement(nextData).jsonObject }.getOrNull()
            val pageProps = root?.get("props")?.asObject()?.get("pageProps")?.asObject()
            val list = pageProps?.get("playlist")?.asObject()?.get("tracks") as? JsonArray
                ?: pageProps?.get("album")?.asObject()?.get("tracks") as? JsonArray
                ?: pageProps?.get("tracks") as? JsonArray
                ?: JsonArray(emptyList())
            for (item in list) {
                val obj = item.asObject() ?: continue
                val t = obj["title"]?.readStr()?.trim()?.takeIf { it.isNotBlank() } ?: continue
                val a = (obj["artists"] as? JsonArray)?.firstOrNull()?.asObject()?.get("name")?.readStr()?.trim()
                    ?: obj["artist"]?.asObject()?.get("name")?.readStr()?.trim()
                    ?: ""
                val d = (obj["duration"]?.readLong() ?: 0L) * 1000L
                tracks += ExternalTrack(t, a, d)
            }
            if (tracks.isEmpty()) {
                val singleTrack = pageProps?.get("track")?.asObject()
                val t = singleTrack?.get("title")?.readStr()?.trim()
                val a = singleTrack?.get("artist")?.asObject()?.get("name")?.readStr()?.trim().orEmpty()
                if (!t.isNullOrBlank()) tracks += ExternalTrack(t, a)
            }
        }
        if (tracks.isEmpty()) throw MusicApiException("Couldn't extract tracks from that Tidal link.")
        return ExternalPlaylist(title = title, source = "Tidal", tracks = tracks, coverUrl = coverUrl)
    }

    // --- Amazon Music ---

    private fun importAmazonMusic(raw: String): ExternalPlaylist {
        val trimmed = raw.trim()
        val url = if (trimmed.matches(Regex("""^B0[A-Z0-9]{8}$""", RegexOption.IGNORE_CASE))) {
            "https://music.amazon.com/albums/$trimmed"
        } else if (trimmed.startsWith("music.amazon.", ignoreCase = true)) {
            "https://$trimmed"
        } else {
            trimmed
        }
        val html = getText(url) ?: throw MusicApiException("Amazon Music page not found.")
        val tracks = mutableListOf<ExternalTrack>()
        var title = "Amazon Music playlist"
        val coverUrl = Regex("""<meta\s+property="og:image"\s+content="([^"]+)"""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.get(1)?.trim()

        val ldMatches = Regex("""<script type="application/ld\+json">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(html)
        for (match in ldMatches) {
            val root = runCatching { json.parseToJsonElement(match.groupValues[1]).jsonObject }.getOrNull() ?: continue
            root["name"]?.readStr()?.takeIf { it.isNotBlank() }?.let { title = it }
            val list = root["trackList"] as? JsonArray
                ?: root["tracks"] as? JsonArray
                ?: root["itemListElement"] as? JsonArray
                ?: continue
            for (item in list) {
                val obj = item.asObject() ?: continue
                val t = obj["name"]?.readStr()?.trim()?.takeIf { it.isNotBlank() } ?: continue
                val a = obj["byArtist"]?.asObject()?.get("name")?.readStr()?.trim()
                    ?: obj["artist"]?.readStr()?.trim()
                    ?: ""
                tracks += ExternalTrack(t, a)
            }
            if (tracks.isNotEmpty()) break
        }
        if (tracks.isEmpty()) throw MusicApiException("Couldn't extract tracks from that Amazon Music link.")
        return ExternalPlaylist(title = title, source = "Amazon Music", tracks = tracks, coverUrl = coverUrl)
    }

    // --- File or Text Parser (CSV, TSV, M3U, M3U8, JSON, plain text) ---

    fun parseTextOrFile(
        text: String,
        title: String = "Imported playlist",
        fileName: String? = null,
    ): ExternalPlaylist {
        val cleaned = text.removePrefix("\uFEFF").trim()
        if (cleaned.isBlank()) throw MusicApiException("Paste playlist text or pick a file first.")
        val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()

        val tracks = when {
            ext == "json" || cleaned.startsWith("[") || cleaned.startsWith("{") -> parseJson(cleaned)
            ext == "m3u" || ext == "m3u8" || cleaned.startsWith("#EXTM3U", true) || cleaned.contains(
                "#EXTINF:",
                true
            ) ->
                parseM3u(cleaned)

            ext == "csv" || ext == "tsv" || cleaned.contains('\t') || cleaned.contains(',') || cleaned.contains(';') ->
                parseDelimited(cleaned, preferTabs = ext == "tsv")

            else -> parsePlainText(cleaned)
        }
        if (tracks.isEmpty()) throw MusicApiException("No tracks recognized in that file or text.")
        return ExternalPlaylist(
            title = title.trim().ifBlank { fileName?.substringBeforeLast('.') ?: "Imported playlist" },
            source = if (fileName != null) "File (${ext.uppercase().ifBlank { "TEXT" }})" else "Text",
            tracks = tracks.take(10_000),
        )
    }

    private fun parseJson(text: String): List<ExternalTrack> {
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull() ?: return emptyList()
        val array = when (root) {
            is JsonArray -> root
            is JsonObject -> root["tracks"] ?: root["songs"] ?: root["items"] ?: root["data"]
            else -> null
        } as? JsonArray ?: return emptyList()

        return array.mapNotNull { el ->
            val obj = el.asObject() ?: return@mapNotNull null
            val title = listOf("title", "name", "trackName", "track_name", "song", "songTitle")
                .firstNotNullOfOrNull { obj[it]?.readStr()?.trim()?.takeIf { s -> s.isNotBlank() } }
            val artist = listOf("artist", "artistName", "artist_name", "artists", "creator", "author")
                .firstNotNullOfOrNull { key ->
                    when (val v = obj[key]) {
                        is JsonArray -> v.mapNotNull {
                            it.asObject()?.get("name")?.readStr() ?: it.readStr()
                        }.joinToString(", ").takeIf { it.isNotBlank() }

                        else -> v?.readStr()?.trim()?.takeIf { it.isNotBlank() }
                    }
                }.orEmpty()
            val ref = listOf("videoId", "video_id", "youtubeId", "youtube_id", "url", "uri", "link")
                .firstNotNullOfOrNull { obj[it]?.readStr()?.trim() }
            val videoId = ref?.let(::extractYoutubeId)
            if (title == null && videoId == null) null else ExternalTrack(title.orEmpty(), artist, 0L, videoId)
        }
    }

    private fun parseM3u(text: String): List<ExternalTrack> {
        val out = mutableListOf<ExternalTrack>()
        var pending: Pair<String, String>? = null
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isBlank()) continue
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val info = line.substringAfter(',', "").trim()
                pending = splitArtistTitle(info)
                continue
            }
            if (line.startsWith("#")) continue
            val ytId = extractYoutubeId(line)
            if (pending != null) {
                out += ExternalTrack(pending.second, pending.first, 0L, ytId)
                pending = null
            } else if (ytId != null) {
                out += ExternalTrack("", "", 0L, ytId)
            } else {
                val base = line.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
                val (a, t) = splitArtistTitle(base)
                if (t.isNotBlank()) out += ExternalTrack(t, a)
            }
        }
        pending?.let { out += ExternalTrack(it.second, it.first) }
        return out
    }

    private fun parseDelimited(text: String, preferTabs: Boolean): List<ExternalTrack> {
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return emptyList()
        val sep = when {
            preferTabs || lines.first().contains('\t') -> '\t'
            lines.first().contains(';') && !lines.first().contains(',') -> ';'
            else -> ','
        }
        val rows = lines.map { splitCsvLine(it, sep) }
        val header = rows.first().map { it.trim().lowercase() }
        val hasHeader = header.any {
            it in setOf(
                "title",
                "track",
                "track name",
                "song",
                "name",
                "artist",
                "artist name",
                "artists"
            )
        }
        val titleIdx =
            header.indexOfFirst { it in setOf("title", "track", "track name", "song", "name") }.takeIf { it >= 0 } ?: 0
        val artistIdx =
            header.indexOfFirst { it in setOf("artist", "artist name", "artists", "artist(s)") }.takeIf { it >= 0 } ?: 1
        val idIdx = header.indexOfFirst { it in setOf("videoid", "video_id", "youtubeid", "url", "link") }

        val dataRows = if (hasHeader) rows.drop(1) else rows
        return dataRows.mapNotNull { cols ->
            val t = cols.getOrNull(titleIdx)?.trim().orEmpty()
            val a = cols.getOrNull(artistIdx)?.trim().orEmpty()
            val vid = if (idIdx >= 0) cols.getOrNull(idIdx)?.let(::extractYoutubeId) else null
            if (t.isBlank() && vid == null) null else ExternalTrack(t, a, 0L, vid)
        }
    }

    private fun parsePlainText(text: String): List<ExternalTrack> {
        return text.lineSequence().mapNotNull { raw ->
            val line = raw.trim().replace(Regex("""^\s*(?:\[\d+]|\d+[\.\-\):\s]+)\s*"""), "")
            if (line.isBlank()) return@mapNotNull null
            val ytId = extractYoutubeId(line)
            if (ytId != null) return@mapNotNull ExternalTrack("", "", 0L, ytId)
            val (a, t) = splitArtistTitle(line)
            if (t.isBlank()) null else ExternalTrack(t, a)
        }.toList()
    }

    private fun splitArtistTitle(raw: String): Pair<String, String> {
        val parts = raw.split(" - ", limit = 2)
        return if (parts.size == 2) parts[0].trim() to parts[1].trim() else "" to raw.trim()
    }

    private fun splitCsvLine(line: String, sep: Char): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == sep && !inQuotes -> {
                    result += sb.toString()
                    sb.clear()
                }

                else -> sb.append(ch)
            }
        }
        result += sb.toString()
        return result
    }

    private fun extractYoutubeId(raw: String): String? {
        Regex("""(?:v=|youtu\.be/|shorts/)([A-Za-z0-9_-]{11})""").find(raw)?.let { return it.groupValues[1] }
        return raw.trim().takeIf { it.matches(Regex("""^[A-Za-z0-9_-]{11}$""")) }
    }

    private fun getText(url: String, headers: Map<String, String> = emptyMap()): String? = runCatching {
        val b = Request.Builder().url(url).header("User-Agent", InnerTube.USER_AGENT)
        headers.forEach { (k, v) -> b.header(k, v) }
        client.newCall(b.get().build()).execute().use { res ->
            if (!res.isSuccessful) return@runCatching null
            res.body?.string()
        }
    }.getOrNull()

    private fun JsonElement.asObject(): JsonObject? = this as? JsonObject
    private fun JsonElement.readStr(): String? = (this as? JsonPrimitive)?.contentOrNull
    private fun JsonElement.readLong(): Long? = (this as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
}
