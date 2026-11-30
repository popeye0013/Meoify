package com.meoify.music.data.remote

import com.meoify.music.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.MessageDigest

/**
 * Minimal Last.fm scrobbling client.
 *
 * Uses the official mobile-session flow: authenticate once with the user's
 * Last.fm username and password to obtain a session key, then sign every
 * submission with the app's API secret. The password is never stored; only the
 * returned session key is kept in Settings.
 */
class LastFmClient(private val client: OkHttpClient) {

    data class Session(val key: String, val username: String)

    data class RecentScrobble(
        val title: String,
        val artist: String,
        val album: String?,
        val imageUrl: String?,
        val playedAt: String?,
        val nowPlaying: Boolean,
    )

    data class TopStat(
        val name: String,
        val artist: String?,
        val playCount: Int,
        val imageUrl: String?,
    )

    data class UserStats(
        val username: String,
        val avatarUrl: String?,
        val scrobbles: Int,
        val trackCount: Int,
        val artistCount: Int,
        val albumCount: Int,
        val recent: List<RecentScrobble>,
        val tracks: List<TopStat>,
        val artists: List<TopStat>,
        val albums: List<TopStat>,
    )

    suspend fun mobileSession(
        apiKey: String,
        apiSecret: String,
        username: String,
        password: String,
    ): Session = withContext(Dispatchers.IO) {
        val params = mapOf(
            "method" to "auth.getMobileSession",
            "api_key" to apiKey,
            "username" to username,
            "password" to password,
        )
        val root = call(params, apiSecret)
        val session = root["session"]?.jsonObject
            ?: throw MusicApiException(lastFmError(root) ?: "Last.fm didn't return a session.")
        val key = session["key"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: throw MusicApiException("Last.fm didn't return a session key.")
        val name = session["name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: username
        Session(key = key, username = name)
    }

    suspend fun updateNowPlaying(
        apiKey: String,
        apiSecret: String,
        sessionKey: String,
        track: Track,
    ): Boolean = withContext(Dispatchers.IO) {
        val params = mutableMapOf(
            "method" to "track.updateNowPlaying",
            "api_key" to apiKey,
            "sk" to sessionKey,
            "artist" to track.artist,
            "track" to track.title,
        )
        track.album?.takeIf { it.isNotBlank() }?.let { params["album"] = it }
        if (track.durationMs > 0) params["duration"] = (track.durationMs / 1000).toString()
        runCatching { call(params, apiSecret); true }.getOrDefault(false)
    }

    suspend fun scrobble(
        apiKey: String,
        apiSecret: String,
        sessionKey: String,
        track: Track,
        timestampSeconds: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        val params = mutableMapOf(
            "method" to "track.scrobble",
            "api_key" to apiKey,
            "sk" to sessionKey,
            "artist[0]" to track.artist,
            "track[0]" to track.title,
            "timestamp[0]" to timestampSeconds.toString(),
        )
        track.album?.takeIf { it.isNotBlank() }?.let { params["album[0]"] = it }
        if (track.durationMs > 0) params["duration[0]"] = (track.durationMs / 1000).toString()
        runCatching { call(params, apiSecret); true }.getOrDefault(false)
    }

    /** Reads the four public profile sections shown on the Stats tab. */
    suspend fun userStats(
        apiKey: String,
        apiSecret: String,
        username: String,
    ): UserStats = withContext(Dispatchers.IO) {
        val infoRoot = call(
            mapOf(
                "method" to "user.getInfo",
                "api_key" to apiKey,
                "user" to username,
            ),
            apiSecret,
        )
        val recentRoot = call(
            mapOf(
                "method" to "user.getRecentTracks",
                "api_key" to apiKey,
                "user" to username,
                "limit" to "12",
                "extended" to "1",
            ),
            apiSecret,
        )
        val tracksRoot = call(
            mapOf(
                "method" to "user.getTopTracks",
                "api_key" to apiKey,
                "user" to username,
                "limit" to "8",
                "period" to "overall",
            ),
            apiSecret,
        )
        val artistsRoot = call(
            mapOf(
                "method" to "user.getTopArtists",
                "api_key" to apiKey,
                "user" to username,
                "limit" to "8",
                "period" to "overall",
            ),
            apiSecret,
        )
        val albumsRoot = call(
            mapOf(
                "method" to "user.getTopAlbums",
                "api_key" to apiKey,
                "user" to username,
                "limit" to "8",
                "period" to "overall",
            ),
            apiSecret,
        )
        UserStats(
            username = username,
            avatarUrl = (infoRoot["user"] as? JsonObject)?.profileImageUrl(),
            scrobbles = (infoRoot["user"] as? JsonObject)
                ?.text("playcount")?.toIntOrNull() ?: 0,
            trackCount = tracksRoot.attrTotal("toptracks"),
            artistCount = artistsRoot.attrTotal("topartists"),
            albumCount = albumsRoot.attrTotal("topalbums"),
            recent = parseRecent(recentRoot),
            tracks = parseTop(tracksRoot, "toptracks", "track", withArtist = true),
            artists = parseTop(artistsRoot, "topartists", "artist", withArtist = false),
            albums = parseTop(albumsRoot, "topalbums", "album", withArtist = true),
        )
    }

    private fun parseRecent(root: JsonObject): List<RecentScrobble> =
        root.children("recenttracks", "track").mapNotNull { item ->
            val title = item.text("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val artist = item.nestedText("artist", "#text")
                ?: item.nestedText("artist", "name")
                ?: "Unknown artist"
            RecentScrobble(
                title = title,
                artist = artist,
                album = item.nestedText("album", "#text")?.takeIf { it.isNotBlank() },
                imageUrl = item.imageUrl(),
                playedAt = item.nestedText("date", "#text")?.takeIf { it.isNotBlank() },
                nowPlaying = (item["@attr"] as? JsonObject)?.text("nowplaying") == "true",
            )
        }

    private fun parseTop(
        root: JsonObject,
        parent: String,
        child: String,
        withArtist: Boolean,
    ): List<TopStat> = root.children(parent, child).mapNotNull { item ->
        val name = item.text("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val artist = if (withArtist) {
            item.nestedText("artist", "#text") ?: item.nestedText("artist", "name")
        } else {
            null
        }
        TopStat(
            name = name,
            artist = artist?.takeIf { it.isNotBlank() },
            playCount = item.text("playcount")?.toIntOrNull() ?: 0,
            imageUrl = item.imageUrl(),
        )
    }

    private fun JsonObject.children(parent: String, child: String): List<JsonObject> {
        val container = this[parent] as? JsonObject ?: return emptyList()
        return when (val node = container[child]) {
            is JsonArray -> node.mapNotNull { it as? JsonObject }
            is JsonObject -> listOf(node)
            else -> emptyList()
        }
    }

    private fun JsonObject.text(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonObject.attrTotal(parent: String): Int {
        val attr = (this[parent] as? JsonObject)?.get("@attr") as? JsonObject ?: return 0
        return attr.text("total")?.toIntOrNull() ?: 0
    }

    private fun JsonObject.nestedText(parent: String, key: String): String? =
        (this[parent] as? JsonObject)?.text(key)

    private fun JsonObject.imageUrl(): String? =
        (this["image"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.text("#text") }
            ?.filterNot { it.contains("2a96cbd8b46e442fc41c2b86b821562f", ignoreCase = true) }
            ?.lastOrNull { it.startsWith("http") }
            ?.replace("http://", "https://")

    private fun JsonObject.profileImageUrl(): String? =
        (this["image"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.text("#text") }
            ?.filterNot { it.contains("2a96cbd8b46e442fc41c2b86b821562f", ignoreCase = true) }
            ?.lastOrNull { it.startsWith("http") }
            ?.replace("http://", "https://")

    /** Posts a signed request and returns the parsed JSON response. */
    private fun call(params: Map<String, String>, apiSecret: String): JsonObject {
        val signed = params.toMutableMap()
        signed["api_sig"] = signature(signed, apiSecret)
        signed["format"] = "json"

        val body = FormBody.Builder().apply {
            signed.forEach { add(it.key, it.value) }
        }.build()
        val request = Request.Builder()
            .url(ENDPOINT)
            .post(body)
            .header("User-Agent", InnerTube.USER_AGENT)
            .build()

        val response = try {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw MusicApiException("Last.fm returned ${response.code}")
                }
                text
            }
        } catch (e: MusicApiException) {
            throw e
        } catch (e: IOException) {
            throw MusicApiException("Couldn't reach Last.fm.", e)
        }

        val root = runCatching { Json.parseToJsonElement(response).jsonObject }
            .getOrElse { throw MusicApiException("Couldn't read Last.fm's response.") }
        if (root.containsKey("error")) {
            throw MusicApiException(lastFmError(root) ?: "Last.fm rejected the request.")
        }
        return root
    }

    private fun signature(params: Map<String, String>, secret: String): String {
        val raw = params.toSortedMap()
            .map { (key, value) -> "$key$value" }
            .joinToString("") + secret
        val bytes = MessageDigest.getInstance("MD5").digest(raw.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun lastFmError(root: kotlinx.serialization.json.JsonObject): String? =
        root["message"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }

    private companion object {
        const val ENDPOINT = "https://ws.audioscrobbler.com/2.0/"
    }
}
