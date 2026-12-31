package com.meoify.music.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

class MusicApiException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * A tiny InnerTube client for the YouTube Music web client.
 * It only uses read endpoints: browse, search, next and suggestions.
 */
class InnerTube(private val client: OkHttpClient) {

    @Volatile
    private var visitorData: String? = null

    @Volatile
    private var cookies: String? = null

    @Volatile
    private var cachedVersionDay: String? = null

    @Volatile
    private var cachedVersion: String? = null

    fun setCookies(raw: String?) {
        cookies = raw
    }

    private fun sapisid(): String? {
        val raw = cookies ?: return null
        raw.split(';').forEach { part ->
            val trimmed = part.trim()
            val idx = trimmed.indexOf('=')
            if (idx > 0) {
                val name = trimmed.substring(0, idx).trim()
                val value = trimmed.substring(idx + 1).trim()
                if ((name == "SAPISID" || name == "__Secure-3PAPISID") && value.isNotBlank()) {
                    return value
                }
            }
        }
        return null
    }

    private fun authHeader(): String? {
        val sid = sapisid() ?: return null
        val ts = System.currentTimeMillis() / 1000
        val input = "$ts $sid https://music.youtube.com"
        val sha1 = MessageDigest.getInstance("SHA-1")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH $ts" + "_" + sha1
    }

    suspend fun browse(browseId: String, params: String? = null): JsonObject {
        return post(
            "browse",
            buildJsonObject {
                put("browseId", browseId)
                if (params != null) put("params", params)
            },
        )
    }

    /** Fetches the next batch of rows for a browse page. */
    suspend fun browseContinuation(token: String): JsonObject {
        return post("browse", buildJsonObject { put("continuation", token) })
    }

    suspend fun search(query: String, params: String? = null): JsonObject {
        return post(
            "search",
            buildJsonObject {
                put("query", query)
                if (params != null) put("params", params)
            },
        )
    }

    suspend fun suggestions(input: String): JsonObject {
        return post("music/get_search_suggestions", buildJsonObject { put("input", input) })
    }

    suspend fun next(videoId: String, playlistId: String? = null): JsonObject {
        return post(
            "next",
            buildJsonObject {
                put("videoId", videoId)
                if (playlistId != null) put("playlistId", playlistId)
            },
        )
    }

    /**
     * The account menu holds the signed-in user's name, email and avatar.
     * It is only useful when cookies are set; YTMusicParser.parseAccount is
     * defensive about the many shapes this response takes.
     */
    suspend fun accountMenu(): JsonObject {
        return post("account/account_menu", buildJsonObject { })
    }

    /** One authenticated play-tracking ping, plus the session that produced it. */
    data class HistoryPlayback(
        val trackingUrl: String,
        val visitorData: String?,
    )

    /**
     * Asks the authenticated player for the per-play tracking URL used to
     * register a listen in YouTube Music history. Anonymous responses return a
     * URL whose ping is accepted but never recorded, so this returns null when
     * no cookies are present.
     *
     * The visitor id is returned with the URL because YouTube only credits the
     * listen to the account when the ping carries the same visitor id as the
     * player call that produced it.
     */
    suspend fun historyPlayback(videoId: String): HistoryPlayback? {
        if (cookies.isNullOrBlank()) return null
        // Make sure a visitor id exists before asking for the tracking URL.
        if (visitorData.isNullOrBlank()) runCatching { post("browse", buildJsonObject { put("browseId", "FEmusic_home") }) }
        val root = post(
            "player",
            buildJsonObject {
                put("videoId", videoId)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
                // Same shape ytmusicapi sends: the player needs a playback
                // context before it hands out a usable tracking URL.
                putJsonObject("playbackContext") {
                    putJsonObject("contentPlaybackContext") {
                        put("signatureTimestamp", System.currentTimeMillis() / 1000 - 1)
                    }
                }
            },
        )
        val url = root["playbackTracking"]
            ?.jsonObject
            ?.get("videostatsPlaybackUrl")
            ?.jsonObject
            ?.get("baseUrl")
            ?.jsonPrimitive
            ?.contentOrNull
            ?.takeIf { it.startsWith("https://") }
            ?: return null
        val pingVisitor = root["responseContext"]
            ?.jsonObject
            ?.get("visitorData")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: visitorData
        return HistoryPlayback(url, pingVisitor)
    }

    /**
     * Registers one listen in the signed-in account's YouTube Music history by
     * GET-ing the tracking URL, exactly as ytmusicapi's `add_history_item` does.
     * Returns the HTTP status; 204 means YouTube accepted the ping.
     *
     * The ping deliberately repeats the visitor id and the SAPISIDHASH
     * authorization of the player call: without them YouTube answers 204 but
     * never writes the item to the account's history.
     */
    suspend fun submitHistoryPlayback(
        trackingBaseUrl: String,
        cpn: String,
        visitorData: String? = null,
    ): Int = withContext(Dispatchers.IO) {
        val base = trackingBaseUrl.toHttpUrlOrNull() ?: return@withContext 0
        if (!base.isHttps || (base.host != "youtube.com" && !base.host.endsWith(".youtube.com"))) {
            return@withContext 0
        }
        val url = base.newBuilder()
            .setQueryParameter("ver", "2")
            .setQueryParameter("c", "WEB_REMIX")
            .setQueryParameter("cpn", cpn)
            .build()
        val visitor = visitorData ?: this@InnerTube.visitorData
        val request = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", USER_AGENT)
            .header("Accept", "*/*")
            .header("Origin", "https://music.youtube.com")
            .header("X-Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("X-Youtube-Client-Name", "67")
            .header("X-Youtube-Client-Version", clientVersion())
            .apply { authHeader()?.let { header("Authorization", it) } }
            .apply { if (cookies != null) header("X-Goog-AuthUser", "0") }
            .apply { visitor?.takeIf { it.isNotBlank() }?.let { header("X-Goog-Visitor-Id", it) } }
            .header("Cookie", cookies?.takeIf { it.isNotBlank() } ?: "SOCS=CAI")
            .build()
        try {
            client.newCall(request).execute().use { it.code }
        } catch (e: IOException) {
            throw MusicApiException("Couldn't reach YouTube Music history.", e)
        }
    }

    /** Adds or removes a song from the account's Liked music (LM). */
    suspend fun rateSong(videoId: String, liked: Boolean): Boolean = runCatching {
        val endpoint = if (liked) "like/like" else "like/removelike"
        post(
            endpoint,
            buildJsonObject {
                putJsonObject("target") { put("videoId", videoId) }
            },
        )
        // The like endpoint usually answers with a status field, but some
        // sessions only return a response context. A 2xx response is enough.
        true
    }.getOrDefault(false)

    /** Adds or removes a playlist or podcast show from the account's library. */
    suspend fun ratePlaylist(playlistId: String, liked: Boolean): Boolean = runCatching {
        val bare = playlistId.removePrefix("VL").removePrefix("MPSPP")
        val endpoint = if (liked) "like/like" else "like/removelike"
        post(
            endpoint,
            buildJsonObject {
                putJsonObject("target") { put("playlistId", bare) }
            },
        )
        true
    }.getOrDefault(false)

    /** Creates a private playlist in the account and returns its id. */
    suspend fun createPlaylist(
        title: String,
        videoIds: List<String> = emptyList(),
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): String? {
        val cleanIds = videoIds.filter { it.isNotBlank() }.distinct()
        val initialBatch = cleanIds.take(50)
        val total = cleanIds.size
        var root = runCatching {
            post(
                "playlist/create",
                buildJsonObject {
                    put("title", title)
                    put("description", "")
                    put("privacyStatus", "PRIVATE")
                    if (initialBatch.isNotEmpty()) {
                        putJsonArray("videoIds") { initialBatch.forEach { add(it) } }
                    }
                },
            )
        }.getOrNull()
        var playlistId = root?.get("playlistId")?.jsonPrimitive?.contentOrNull
        val addedInitial = playlistId != null
        if (playlistId == null && initialBatch.isNotEmpty()) {
            root = runCatching {
                post(
                    "playlist/create",
                    buildJsonObject {
                        put("title", title)
                        put("description", "")
                        put("privacyStatus", "PRIVATE")
                    },
                )
            }.getOrNull()
            playlistId = root?.get("playlistId")?.jsonPrimitive?.contentOrNull
        }
        val finalId = playlistId ?: return null
        var uploaded = if (addedInitial) initialBatch.size else 0
        if (total > 0) onProgress(uploaded, total)
        val remaining = if (addedInitial) cleanIds.drop(50) else cleanIds
        if (remaining.isNotEmpty()) {
            for (chunk in remaining.chunked(25)) {
                val ok = addVideosBatch(finalId, chunk)
                if (!ok && chunk.size > 1) {
                    for (sub in chunk.chunked(5)) {
                        if (addVideosBatch(finalId, sub)) {
                            uploaded = (uploaded + sub.size).coerceAtMost(total)
                            onProgress(uploaded, total)
                        } else if (sub.size > 1) {
                            for (vid in sub) {
                                if (addVideosBatch(finalId, listOf(vid))) {
                                    uploaded = (uploaded + 1).coerceAtMost(total)
                                    onProgress(uploaded, total)
                                }
                                kotlinx.coroutines.delay(40L)
                            }
                        }
                        kotlinx.coroutines.delay(80L)
                    }
                } else {
                    if (ok) {
                        uploaded = (uploaded + chunk.size).coerceAtMost(total)
                        onProgress(uploaded, total)
                    }
                    kotlinx.coroutines.delay(120L)
                }
            }
        }
        return finalId
    }

    private suspend fun addVideosBatch(playlistId: String, videoIds: List<String>): Boolean = runCatching {
        post(
            "browse/edit_playlist",
            buildJsonObject {
                put("playlistId", playlistId.removePrefix("VL"))
                putJsonArray("actions") {
                    videoIds.forEach { vid ->
                        addJsonObject {
                            put("action", "ACTION_ADD_VIDEO")
                            put("addedVideoId", vid)
                        }
                    }
                }
            },
        )
        true
    }.getOrDefault(false)

    suspend fun deletePlaylist(playlistId: String): Boolean = runCatching {
        post(
            "playlist/delete",
            buildJsonObject { put("playlistId", playlistId.removePrefix("VL")) },
        )
        true
    }.getOrDefault(false)

    suspend fun renamePlaylist(playlistId: String, title: String): Boolean = runCatching {
        post(
            "browse/edit_playlist",
            buildJsonObject {
                put("playlistId", playlistId.removePrefix("VL"))
                putJsonArray("actions") {
                    addJsonObject {
                        put("action", "ACTION_SET_PLAYLIST_NAME")
                        put("playlistName", title)
                    }
                }
            },
        )
    }.isSuccess

    /**
     * Updates the parts of a playlist the signed-in account owns. Only the
     * fields that are passed are sent, so an edit never clears a description
     * or changes privacy by accident.
     */
    suspend fun editPlaylist(
        playlistId: String,
        title: String? = null,
        description: String? = null,
        privacy: String? = null,
    ): Boolean = runCatching {
        val bareId = playlistId.removePrefix("VL")
        val actions = buildJsonArray {
            if (title != null) {
                addJsonObject {
                    put("action", "ACTION_SET_PLAYLIST_NAME")
                    put("playlistName", title)
                }
            }
            if (description != null) {
                addJsonObject {
                    put("action", "ACTION_SET_PLAYLIST_DESCRIPTION")
                    put("playlistDescription", description)
                }
            }
            if (privacy != null) {
                addJsonObject {
                    put("action", "ACTION_SET_PLAYLIST_PRIVACY")
                    put("playlistPrivacy", privacy.uppercase())
                }
            }
        }
        if (actions.isEmpty()) return@runCatching true
        val root = post(
            "browse/edit_playlist",
            buildJsonObject {
                put("playlistId", bareId)
                put("actions", actions)
            },
        )
        val ok = root["status"]?.jsonPrimitive?.contentOrNull != "STATUS_FAILED"
        if (!ok && privacy != null) {
            // Retry privacy on its own if combined edit was rejected.
            val privacyRoot = post(
                "browse/edit_playlist",
                buildJsonObject {
                    put("playlistId", bareId)
                    putJsonArray("actions") {
                        addJsonObject {
                            put("action", "ACTION_SET_PLAYLIST_PRIVACY")
                            put("playlistPrivacy", privacy.uppercase())
                        }
                    }
                },
            )
            return@runCatching privacyRoot["status"]?.jsonPrimitive?.contentOrNull != "STATUS_FAILED"
        }
        ok
    }.getOrDefault(false)

    /**
     * Applies the playlist comment setting. YouTube Music only publishes this
     * for some accounts and regions, so the request is sent on its own and a
     * rejection must not roll back a title, description or privacy change.
     */
    suspend fun setPlaylistComments(playlistId: String, comments: String): Boolean = runCatching {
        val root = post(
            "browse/edit_playlist",
            buildJsonObject {
                put("playlistId", playlistId.removePrefix("VL"))
                putJsonArray("actions") {
                    addJsonObject {
                        put("action", "ACTION_SET_PLAYLIST_COMMENTS")
                        put("playlistComments", comments.uppercase())
                    }
                }
            },
        )
        root["status"]?.jsonPrimitive?.contentOrNull != "STATUS_FAILED"
    }.getOrDefault(false)

    /**
     * Uploads a custom cover image via YouTube Music's Scotty resumable upload
     * endpoint and binds the resulting encrypted blob id to the playlist.
     */
    suspend fun setPlaylistCover(playlistId: String, imageBytes: ByteArray): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                if (imageBytes.isEmpty()) return@runCatching false
                val version = clientVersion()
                val startReq = Request.Builder()
                    .url("https://music.youtube.com/playlist_image_upload/playlist_custom_thumbnail")
                    .post(ByteArray(0).toRequestBody(null))
                    .header("Origin", "https://music.youtube.com")
                    .header("Referer", "https://music.youtube.com/")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("User-Agent", USER_AGENT)
                    .header("X-Youtube-Client-Name", "67")
                    .header("X-Youtube-Client-Version", version)
                    .header("X-Goog-Upload-Command", "start")
                    .header("X-Goog-Upload-Protocol", "resumable")
                    .header("X-Goog-Upload-Header-Content-Length", imageBytes.size.toString())
                    .header("X-Goog-Upload-Header-Content-Type", "image/jpeg")
                    .header("X-Goog-Upload-Raw-Size", imageBytes.size.toString())
                    .apply { authHeader()?.let { header("Authorization", it) } }
                    .apply { if (cookies != null) header("X-Goog-AuthUser", "0") }
                    .header("Cookie", cookies?.takeIf { it.isNotBlank() } ?: "SOCS=CAI")
                    .apply { visitorData?.let { header("X-Goog-Visitor-Id", it) } }
                    .build()

                val rawUploadUrl = client.newCall(startReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        android.util.Log.w("InnerTube", "Cover upload start failed: ${resp.code}")
                        return@runCatching false
                    }
                    resp.header("X-Goog-Upload-URL")
                }?.takeIf { it.isNotBlank() } ?: run {
                    android.util.Log.w("InnerTube", "Cover upload start missing X-Goog-Upload-URL")
                    return@runCatching false
                }
                val uploadUrl = if (rawUploadUrl.startsWith("/")) {
                    "https://music.youtube.com$rawUploadUrl"
                } else {
                    rawUploadUrl
                }

                val uploadReq = Request.Builder()
                    .url(uploadUrl)
                    .post(imageBytes.toRequestBody("image/jpeg".toMediaType()))
                    .header("Origin", "https://music.youtube.com")
                    .header("Referer", "https://music.youtube.com/")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("User-Agent", USER_AGENT)
                    .header("X-Youtube-Client-Name", "67")
                    .header("X-Youtube-Client-Version", version)
                    .header("X-Goog-Upload-Command", "upload, finalize")
                    .header("X-Goog-Upload-Offset", "0")
                    .apply { authHeader()?.let { header("Authorization", it) } }
                    .apply { if (cookies != null) header("X-Goog-AuthUser", "0") }
                    .header("Cookie", cookies?.takeIf { it.isNotBlank() } ?: "SOCS=CAI")
                    .apply { visitorData?.let { header("X-Goog-Visitor-Id", it) } }
                    .build()

                val blobId = client.newCall(uploadReq).execute().use { resp ->
                    val rawText = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        android.util.Log.w("InnerTube", "Cover upload finalize failed: ${resp.code} $rawText")
                        return@runCatching false
                    }
                    // Google Scotty endpoints often prefix JSON responses with )]}'
                    val cleaned = rawText.trimStart().removePrefix(")]}'").trimStart()
                    val obj = Json.parseToJsonElement(cleaned).jsonObject
                    listOf(
                        "encryptedBlobId",
                        "playlistScottyEncryptedBlobId",
                        "scottyEncryptedBlobId",
                        "blobId",
                    ).firstNotNullOfOrNull { key -> obj[key]?.jsonPrimitive?.contentOrNull }
                }?.takeIf { it.isNotBlank() } ?: run {
                    android.util.Log.w("InnerTube", "Cover upload finalize missing encryptedBlobId")
                    return@runCatching false
                }

                val root = post(
                    "browse/edit_playlist",
                    buildJsonObject {
                        put("playlistId", playlistId.removePrefix("VL"))
                        putJsonArray("actions") {
                            addJsonObject {
                                put("action", "ACTION_SET_CUSTOM_THUMBNAIL")
                                putJsonObject("addedCustomThumbnail") {
                                    put("playlistScottyEncryptedBlobId", blobId)
                                }
                            }
                        }
                    },
                )
                val ok = root["status"]?.jsonPrimitive?.contentOrNull != "STATUS_FAILED"
                if (!ok) {
                    android.util.Log.w("InnerTube", "ACTION_SET_CUSTOM_THUMBNAIL failed: $root")
                }
                ok
            }.onFailure { e ->
                android.util.Log.w("InnerTube", "setPlaylistCover error", e)
            }.getOrDefault(false)
        }

    suspend fun addToPlaylist(playlistId: String, videoId: String): Boolean = runCatching {
        post(
            "browse/edit_playlist",
            buildJsonObject {
                put("playlistId", playlistId.removePrefix("VL"))
                putJsonArray("actions") {
                    addJsonObject {
                        put("action", "ACTION_ADD_VIDEO")
                        put("addedVideoId", videoId)
                    }
                }
            },
        )
    }.isSuccess

    /**
     * Removes one entry from a playlist. YouTube Music identifies the entry by
     * its per-playlist `setVideoId`; sending only the video id is rejected.
     */
    /**
     * Returns (success, reason). `reason` is the HTTP status code or the
     * YouTube `status` field (or an exception message) so failures can be
     * surfaced instead of swallowed.
     */
    suspend fun removeFromPlaylist(
        playlistId: String,
        videoId: String,
        setVideoId: String?,
    ): Pair<Boolean, String> = runCatching {
        val root = post(
            "browse/edit_playlist",
            buildJsonObject {
                put("playlistId", playlistId.removePrefix("VL"))
                putJsonArray("actions") {
                    addJsonObject {
                        put("action", "ACTION_REMOVE_VIDEO")
                        put("removedVideoId", videoId)
                        setVideoId?.takeIf { it.isNotBlank() }?.let { put("setVideoId", it) }
                    }
                }
            },
        )
        val status = root["status"]?.jsonPrimitive?.contentOrNull
        val ok = status == null || !status.contains("FAILED", ignoreCase = true)
        ok to (status ?: "HTTP ok")
    }.getOrElse { false to (it.message ?: "exception") }

    private suspend fun post(endpoint: String, payload: JsonObject): JsonObject = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", clientVersion())
                    put("hl", "en")
                    put("gl", "US")
                    put("timeZone", "UTC")
                    put("utcOffsetMinutes", 0)
                    visitorData?.let { put("visitorData", it) }
                }
                putJsonObject("user") {
                    put("lockedSafetyMode", false)
                }
            }
            payload.forEach { (key, value) -> put(key, value) }
        }

        val request = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
            .post(body.toString().toRequestBody(JSON))
            .header("Content-Type", "application/json")
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("X-Youtube-Client-Name", "67")
            .header("X-Youtube-Client-Version", clientVersion())
            .apply { authHeader()?.let { header("Authorization", it) } }
            .apply { if (cookies != null) header("X-Goog-AuthUser", "0") }
            .header("Cookie", cookies?.takeIf { it.isNotBlank() } ?: "SOCS=CAI")
            .header("User-Agent", USER_AGENT)
            .apply { visitorData?.let { header("X-Goog-Visitor-Id", it) } }
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw MusicApiException("YouTube Music returned ${response.code}")
                }
                val root = runCatching { Json.parseToJsonElement(text).jsonObject }
                    .getOrElse { throw MusicApiException("Could not read the response from YouTube Music") }
                root["responseContext"]
                    ?.jsonObject
                    ?.get("visitorData")
                    ?.let { element ->
                        val value = element.toString().trim('"')
                        if (value.isNotBlank()) visitorData = value
                    }
                root
            }
        } catch (e: MusicApiException) {
            throw e
        } catch (e: IOException) {
            throw MusicApiException("No connection right now. Reconnect to get back to your music.", e)
        }
    }

    /**
     * YouTube Music rejects web-client requests whose version is stale, so the
     * version tracks the current UTC date the same way ytmusicapi does.
     */
    private fun clientVersion(): String {
        val day = LocalDate.now(ZoneOffset.UTC).format(DateTimeFormatter.BASIC_ISO_DATE)
        val cached = cachedVersion
        if (cached != null && cachedVersionDay == day) return cached
        val version = "1.$day.01.00"
        cachedVersionDay = day
        cachedVersion = version
        return version
    }

    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"

        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
