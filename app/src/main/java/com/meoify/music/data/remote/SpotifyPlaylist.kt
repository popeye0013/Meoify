package com.meoify.music.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID

/** One song as Spotify's public playlist page describes it. */
data class SpotifyTrack(
    val title: String,
    val artist: String,
    val durationMs: Long = 0L,
)

data class SpotifyPlaylist(
    val name: String,
    val tracks: List<SpotifyTrack>,
    val coverUrl: String? = null,
)

/**
 * Fetches public Spotify playlists and albums for Meoify:
 * 1. Loads `https://open.spotify.com/embed/$type/$id` and parses `__NEXT_DATA__`.
 * 2. Extracts the first up-to-100 tracks plus the anonymous `accessToken`.
 * 3. If `type == "playlist"` and `trackList.size >= 100`, obtains a `client-token`
 *    from `https://clienttoken.spotify.com/v1/clienttoken` and paginates all
 *    remaining tracks via `https://api-partner.spotify.com/pathfinder/v2/query`.
 */
class SpotifyPlaylistClient(private val client: OkHttpClient) {

    private val tokenMutex = Mutex()
    private var cachedClientToken: String? = null
    private var clientTokenExpiresAtMs: Long = 0L

    /** Extracts a playlist or album id from an open.spotify.com link or a spotify: URI. */
    fun parseTarget(raw: String): Pair<String, String>? {
        val value = raw.trim()
        if (value.isBlank()) return null
        Regex("""spotify:(playlist|album):([A-Za-z0-9]+)""", RegexOption.IGNORE_CASE).find(value)?.let {
            return it.groupValues[1].lowercase() to it.groupValues[2]
        }
        Regex("""spotify\.com/(?:[a-zA-Z0-9_-]+/)?(playlist|album)/([A-Za-z0-9]+)""", RegexOption.IGNORE_CASE).find(value)?.let {
            return it.groupValues[1].lowercase() to it.groupValues[2]
        }
        if (value.matches(Regex("""^[A-Za-z0-9]{22}$"""))) {
            return "playlist" to value
        }
        return null
    }

    /** Extracts a playlist id from an open.spotify.com link or a spotify: URI. */
    fun playlistId(raw: String): String? = parseTarget(raw)?.second

    suspend fun playlist(raw: String): SpotifyPlaylist = withContext(Dispatchers.IO) {
        val (type, id) = parseTarget(raw)
            ?: throw MusicApiException("Couldn't find a Spotify playlist or album id in that link.")
        loadFromEmbed(type, id)
    }

    private suspend fun loadFromEmbed(type: String, id: String): SpotifyPlaylist {
        val embedReq = Request.Builder()
            .url("https://open.spotify.com/embed/$type/$id")
            .header("User-Agent", UA)
            .header("Accept", "text/html")
            .get()
            .build()

        val html = executeRequest(embedReq, "Spotify $type not found")
        val nextData = NEXT_DATA.find(html)?.groupValues?.getOrNull(1)
            ?: throw MusicApiException("Could not parse Spotify embed payload.")

        val root = runCatching { json.parseToJsonElement(nextData).jsonObject }
            .getOrElse { throw MusicApiException("Could not parse Spotify embed payload.", it) }

        val entity = root["props"]
            ?.asObject()?.get("pageProps")
            ?.asObject()?.get("state")
            ?.asObject()?.get("data")
            ?.asObject()?.get("entity")
            ?.asObject()
            ?: findObjectWithKey(root, "trackList")
            ?: throw MusicApiException("Spotify metadata not found in embed.")

        val title = entity["name"]?.readString()
            ?: entity["title"]?.readString()
            ?: if (type == "playlist") "Spotify playlist" else "Spotify album"
        val coverUrl = (entity["coverArt"]?.asObject()?.get("sources") as? JsonArray)
            ?.firstOrNull()?.asObject()?.get("url")?.readString()

        val trackList = entity["trackList"] as? JsonArray ?: JsonArray(emptyList())
        val tracks = mutableListOf<SpotifyTrack>()

        for (item in trackList) {
            val track = item.asObject()?.toTrack() ?: continue
            tracks += track
        }

        if (type == "playlist" && trackList.size >= 100) {
            val accessToken = root["props"]
                ?.asObject()?.get("pageProps")
                ?.asObject()?.get("state")
                ?.asObject()?.get("settings")
                ?.asObject()?.get("session")
                ?.asObject()?.get("accessToken")
                ?.readString()
                ?.takeIf { it.isNotBlank() }
                ?: throw MusicApiException("Spotify session token missing; could not load all tracks.")

            paginatePlaylistTracks(id, accessToken, trackList.size, tracks)
        }

        if (tracks.isEmpty()) {
            throw MusicApiException("No playable tracks found in this Spotify $type.")
        }

        return SpotifyPlaylist(name = title, tracks = tracks, coverUrl = coverUrl)
    }

    private suspend fun getClientToken(): String = tokenMutex.withLock {
        val now = System.currentTimeMillis()
        cachedClientToken?.takeIf { now < clientTokenExpiresAtMs }?.let { return@withLock it }

        val payload = buildJsonObject {
            put(
                "client_data",
                buildJsonObject {
                    put("client_version", APP_VERSION)
                    put("client_id", WEB_CLIENT_ID)
                    put(
                        "js_sdk_data",
                        buildJsonObject {
                            put("device_brand", "unknown")
                            put("device_model", "unknown")
                            put("os", "android")
                            put("os_version", "unknown")
                            put("device_id", UUID.randomUUID().toString())
                            put("device_type", "computer")
                        },
                    )
                },
            )
        }
        val bodyBytes = json.encodeToString(JsonObject.serializer(), payload).toByteArray(Charsets.UTF_8)

        var lastError: String? = null
        for (attempt in 1..3) {
            val req = Request.Builder()
                .url(CLIENT_TOKEN_URL)
                .header("User-Agent", UA)
                .header("Accept", "application/json")
                .header("Origin", "https://open.spotify.com")
                .header("Referer", "https://open.spotify.com/")
                .post(bodyBytes.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            try {
                client.newCall(req).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful && body.isNotBlank()) {
                        val root = json.parseToJsonElement(body).jsonObject
                        val grantedToken = root["granted_token"]?.jsonObject
                        val token = grantedToken?.get("token")?.jsonPrimitive?.contentOrNull
                        if (!token.isNullOrBlank()) {
                            val expiresAfterSec = grantedToken["expires_after_seconds"]
                                ?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 1209600L
                            cachedClientToken = token
                            clientTokenExpiresAtMs = now + (expiresAfterSec * 1000L) - 60_000L
                            return@withLock token
                        }
                        lastError = "Spotify client token missing in response"
                    } else {
                        lastError = "HTTP ${response.code}"
                    }
                }
            } catch (e: IOException) {
                lastError = e.message ?: "network error"
            }
            if (attempt < 3) delay(500L * attempt)
        }
        throw MusicApiException("Could not obtain Spotify client token ($lastError).")
    }

    private suspend fun paginatePlaylistTracks(
        playlistId: String,
        accessToken: String,
        initialOffset: Int,
        tracks: MutableList<SpotifyTrack>,
    ) {
        val clientToken = getClientToken()
        var offset = initialOffset
        var rateLimitRetries = 0

        while (tracks.size < MAX_PLAYLIST_TRACKS) {
            val variables = buildJsonObject {
                put("uri", "spotify:playlist:$playlistId")
                put("offset", offset)
                put("limit", PAGE_SIZE)
                put("includeEpisodeContentRatingsV2", true)
            }
            val requestBody = buildJsonObject {
                put("operationName", "fetchPlaylistContents")
                put("variables", variables)
                put(
                    "extensions",
                    buildJsonObject {
                        put(
                            "persistedQuery",
                            buildJsonObject {
                                put("version", 1)
                                put("sha256Hash", PLAYLIST_CONTENTS_HASH)
                            },
                        )
                    },
                )
            }

            val req = Request.Builder()
                .url(PATHFINDER_URL)
                .header("Authorization", "Bearer $accessToken")
                .header("client-token", clientToken)
                .header("Accept", "application/json")
                .header("Origin", "https://open.spotify.com")
                .header("Referer", "https://open.spotify.com/")
                .header("app-platform", "WebPlayer")
                .header("spotify-app-version", APP_VERSION)
                .header("User-Agent", UA)
                .post(
                    json.encodeToString(JsonObject.serializer(), requestBody)
                        .toByteArray(Charsets.UTF_8)
                        .toRequestBody(JSON_MEDIA_TYPE),
                )
                .build()

            val (code, retryAfterHeader, body) = try {
                client.newCall(req).execute().use { response ->
                    Triple(
                        response.code,
                        response.header("Retry-After")?.toLongOrNull(),
                        if (response.isSuccessful) response.body?.string() else null,
                    )
                }
            } catch (e: IOException) {
                throw MusicApiException("Couldn't reach Spotify while loading remaining tracks.", e)
            }

            if (code == 429) {
                val retryAfter = retryAfterHeader ?: 2L
                if (retryAfter in 1..5 && rateLimitRetries++ < 2) {
                    delay(retryAfter * 1000L)
                    continue
                }
                throw MusicApiException("Spotify rate limit reached while loading remaining tracks.")
            }
            rateLimitRetries = 0

            if (code !in 200..299 || body.isNullOrBlank()) {
                throw MusicApiException("Spotify returned HTTP $code while loading remaining tracks.")
            }

            val root = runCatching { json.parseToJsonElement(body).jsonObject }
                .getOrElse { throw MusicApiException("Failed to parse Spotify playlist page.", it) }

            val content = root["data"]
                ?.asObject()?.get("playlistV2")
                ?.asObject()?.get("content")
                ?.asObject()
                ?: throw MusicApiException("Incomplete Spotify playlist response.")

            val items = content["items"] as? JsonArray
                ?: throw MusicApiException("Incomplete Spotify playlist items.")
            val totalCount = content["totalCount"]?.asLong()?.toInt()
                ?: throw MusicApiException("Incomplete Spotify playlist totalCount.")

            if (offset >= totalCount) return
            if (items.isEmpty()) throw MusicApiException("Spotify returned an empty playlist page.")

            for (item in items) {
                val entry = item.asObject() ?: continue
                val wrapper = entry["itemV2"]?.asObject() ?: entry["track"]?.asObject() ?: entry
                val track = wrapper["data"]?.asObject() ?: wrapper
                val uri = track["uri"]?.readString()
                    ?: wrapper["_uri"]?.readString()
                    ?: wrapper["uri"]?.readString()
                    ?: ""
                val trackTitle = track["name"]?.readString()?.trim().orEmpty()
                if (uri.startsWith("spotify:local:") || trackTitle.isBlank()) continue
                val artistName = (track["artists"]?.asObject()?.get("items") as? JsonArray)
                    .orEmpty()
                    .mapNotNull { artist ->
                        artist.asObject()?.get("profile")?.asObject()?.get("name")?.readString()?.trim()
                    }
                    .filter { it.isNotBlank() }
                    .joinToString(", ")
                    .replace('\u00A0', ' ')
                val durationMs = track["duration"]?.asObject()?.get("totalMilliseconds")?.asLong()
                    ?: track["trackDuration"]?.asObject()?.get("totalMilliseconds")?.asLong()
                    ?: 0L
                tracks += SpotifyTrack(title = trackTitle, artist = artistName, durationMs = durationMs)
                if (tracks.size >= MAX_PLAYLIST_TRACKS) break
            }

            offset += items.size
            if (offset >= totalCount) return
        }
    }

    private suspend fun executeRequest(request: Request, notFoundMessage: String): String {
        var attempt = 0
        var backoffMs = 800L
        while (true) {
            attempt++
            try {
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful && body.isNotBlank()) return body
                    if ((response.code == 429 || response.code >= 500) && attempt < 4) {
                        val retryAfterSec = response.header("Retry-After")?.toLongOrNull()
                        val waitMs = if (retryAfterSec != null) {
                            (retryAfterSec * 1000L).coerceIn(500L, 10_000L)
                        } else {
                            backoffMs
                        }
                        delay(waitMs)
                        backoffMs *= 2
                        return@use
                    }
                    throw MusicApiException(
                        when (response.code) {
                            404 -> "$notFoundMessage (HTTP 404)."
                            401, 403 -> "That Spotify playlist is private."
                            429 -> "Spotify rate limit reached. Try again in a moment."
                            else -> "Spotify returned HTTP ${response.code}."
                        },
                    )
                }
            } catch (e: MusicApiException) {
                throw e
            } catch (e: IOException) {
                if (attempt >= 4) {
                    throw MusicApiException("Couldn't reach Spotify. Check your connection.", e)
                }
                delay(backoffMs)
                backoffMs *= 2
            }
        }
    }

    /** Visible for tests: turns an embed page into a playlist. */
    fun parse(html: String): SpotifyPlaylist {
        val nextData = NEXT_DATA.find(html)?.groupValues?.getOrNull(1)
            ?: throw MusicApiException("Spotify didn't send the playlist. Try the link again.")
        val root = runCatching { json.parseToJsonElement(nextData).jsonObject }
            .getOrElse { throw MusicApiException("Couldn't read the Spotify playlist.") }
        val entity = findObjectWithKey(root, "trackList")
            ?: throw MusicApiException("That link isn't a public Spotify playlist.")

        val name = entity["name"].readString()
            ?: entity["title"].readString()
            ?: "Spotify playlist"

        val tracks = (entity["trackList"] as? JsonArray).orEmpty()
            .mapNotNull { item -> item.asObject()?.toTrack() }

        return SpotifyPlaylist(name = name, tracks = tracks)
    }

    private fun JsonObject.toTrack(): SpotifyTrack? {
        val title = this["title"].readString()?.trim().orEmpty()
        if (title.isBlank()) return null

        val artist = this["subtitle"].readString()
            ?.let(::cleanArtist)
            .orEmpty()
            .ifBlank { artistsText() }

        val rawDuration = this["duration"]?.asLong()
            ?: this["durationMs"]?.asLong()
            ?: this["duration_ms"]?.asLong()
            ?: 0L
        val durationMs = if (rawDuration in 1..10_000) rawDuration * 1000 else rawDuration

        return SpotifyTrack(title = title, artist = artist, durationMs = durationMs)
    }

    private fun cleanArtist(raw: String): String =
        raw.replace('\u00A0', ' ')
            .substringBefore(" • ")
            .trim()

    private fun JsonObject.artistsText(): String {
        val artists = this["artists"] as? JsonArray ?: return ""
        return artists.mapNotNull { artist ->
            when (artist) {
                is JsonPrimitive -> artist.contentOrNull
                is JsonObject -> artist["name"].readString()
                else -> null
            }
        }.joinToString(", ")
    }

    private fun findObjectWithKey(element: JsonElement, key: String): JsonObject? {
        when (element) {
            is JsonObject -> {
                if (element.containsKey(key)) return element
                element.values.forEach { value ->
                    findObjectWithKey(value, key)?.let { return it }
                }
            }

            is JsonArray -> element.forEach { value ->
                findObjectWithKey(value, key)?.let { return it }
            }

            else -> Unit
        }
        return null
    }

    private fun JsonElement?.readString(): String? = when (this) {
        is JsonPrimitive -> contentOrNull?.takeIf { it.isNotBlank() }
        is JsonObject -> {
            this["name"].readString()
                ?: this["text"].readString()
                ?: this["title"].readString()
        }

        else -> null
    }

    private fun JsonElement?.asLong(): Long? = when (this) {
        is JsonPrimitive -> contentOrNull?.toLongOrNull()
        else -> null
    }

    private fun JsonElement?.asObject(): JsonObject? = this as? JsonObject

    private companion object {
        const val UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        const val CLIENT_TOKEN_URL = "https://clienttoken.spotify.com/v1/clienttoken"
        const val PATHFINDER_URL = "https://api-partner.spotify.com/pathfinder/v2/query"
        const val WEB_CLIENT_ID = "d8a5ed958d274c2e8ee717e6a4b0971d"
        const val APP_VERSION = "1.2.96.390.gd46a85db"
        const val PAGE_SIZE = 50
        const val MAX_PLAYLIST_TRACKS = 10_000
        const val PLAYLIST_CONTENTS_HASH =
            "e4b2953f160e58e38ac025d79b5a9b3aceee5c4c716598e9830bfceb69faff5f"

        val JSON_MEDIA_TYPE = "application/json".toMediaType()
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
        val NEXT_DATA = Regex(
            """<script[^>]*id="__NEXT_DATA__"[^>]*>(.*?)</script>""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
    }
}
