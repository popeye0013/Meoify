package com.meoify.music.data.backup

import com.meoify.music.data.local.LibraryStore
import com.meoify.music.data.local.SettingsStore
import com.meoify.music.data.model.ListeningEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@Serializable
data class StatsGistPayload(
    val format: String = "meoify-stats-backup",
    val version: Int = 1,
    val updatedAt: Long = System.currentTimeMillis(),
    val events: List<ListeningEvent> = emptyList(),
)

data class GistSyncResult(
    val gistId: String,
    val totalEvents: Int,
    val mergedFromRemote: Int,
    val username: String? = null,
)

/**
 * Backs up and restores Meoify listening statistics (`ListeningEvent`s) to a
 * private (secret) GitHub Gist using the user's personal access token (`gist`
 * scope). Merges by `sessionId` so multiple devices combine cleanly.
 */
class StatsGistBackup(
    private val settings: SettingsStore,
    private val library: LibraryStore,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun verifyAndSaveToken(rawToken: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val token = rawToken.trim().takeIf { it.isNotBlank() }
                ?: error("GitHub token is empty")
            val username = fetchGitHubUsername(token)
                ?: error("Could not read GitHub username")
            settings.setGistBackupConfig(token = token, username = username)
            username
        }
    }

    suspend fun backupNow(): Result<GistSyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            val currentSettings = settings.current()
            val token = currentSettings.gistBackupToken?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: error("GitHub token is not set")

            val username = currentSettings.gistBackupUsername?.takeIf { it.isNotBlank() }
                ?: runCatching { fetchGitHubUsername(token) }.getOrNull()

            val targetGistId = currentSettings.gistBackupId?.takeIf { it.isNotBlank() }
                ?: findExistingStatsGistId(token)

            var mergedFromRemote = 0
            if (targetGistId != null) {
                val remotePayload = runCatching { fetchGistPayload(token, targetGistId) }.getOrNull()
                if (remotePayload != null && remotePayload.events.isNotEmpty()) {
                    mergedFromRemote = library.mergeListeningEvents(remotePayload.events)
                }
            }

            val allEvents = library.current().listeningHistory
            val now = System.currentTimeMillis()
            val content = json.encodeToString(
                StatsGistPayload(
                    updatedAt = now,
                    events = allEvents,
                ),
            )
            val bodyJson = buildJsonObject {
                put("description", DESCRIPTION)
                if (targetGistId == null) put("public", false)
                putJsonObject("files") {
                    putJsonObject(FILENAME) {
                        put("content", content)
                    }
                }
            }.toString()

            val url = if (targetGistId == null) {
                "https://api.github.com/gists"
            } else {
                "https://api.github.com/gists/$targetGistId"
            }
            val builder = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Meoify-Android")
            val req = if (targetGistId == null) {
                builder.post(bodyJson.toRequestBody(JSON_TYPE)).build()
            } else {
                builder.patch(bodyJson.toRequestBody(JSON_TYPE)).build()
            }

            val savedGistId = client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error(extractGitHubError(text, resp.code))
                }
                val obj = json.parseToJsonElement(text).jsonObject
                obj["id"]?.jsonPrimitive?.contentOrNull
                    ?: error("GitHub did not return a Gist ID")
            }

            settings.setGistBackupConfig(token, savedGistId, username)
            settings.setGistLastBackupAt(now)
            GistSyncResult(
                gistId = savedGistId,
                totalEvents = allEvents.size,
                mergedFromRemote = mergedFromRemote,
                username = username,
            )
        }
    }

    suspend fun restoreNow(): Result<GistSyncResult> = withContext(Dispatchers.IO) {
        runCatching {
            val currentSettings = settings.current()
            val token = currentSettings.gistBackupToken?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: error("GitHub token is not set")

            val username = currentSettings.gistBackupUsername?.takeIf { it.isNotBlank() }
                ?: runCatching { fetchGitHubUsername(token) }.getOrNull()

            val targetGistId = currentSettings.gistBackupId?.takeIf { it.isNotBlank() }
                ?: findExistingStatsGistId(token)
                ?: error("No Meoify stats Gist found on this GitHub account")

            val payload = fetchGistPayload(token, targetGistId)
            val merged = library.mergeListeningEvents(payload.events)
            settings.setGistBackupConfig(token, targetGistId, username)
            if (payload.updatedAt > 0L) {
                settings.setGistLastBackupAt(payload.updatedAt)
            }
            GistSyncResult(
                gistId = targetGistId,
                totalEvents = library.current().listeningHistory.size,
                mergedFromRemote = merged,
                username = username,
            )
        }
    }

    private fun fetchGitHubUsername(token: String): String? {
        val req = Request.Builder()
            .url("https://api.github.com/user")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Meoify-Android")
            .get()
            .build()
        return client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error(extractGitHubError(text, resp.code))
            }
            json.parseToJsonElement(text).jsonObject["login"]?.jsonPrimitive?.contentOrNull
        }
    }

    private fun findExistingStatsGistId(token: String): String? {
        val req = Request.Builder()
            .url("https://api.github.com/gists?per_page=30")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Meoify-Android")
            .get()
            .build()
        return client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error(extractGitHubError(text, resp.code))
            }
            val arr = json.parseToJsonElement(text).jsonArray
            arr.firstNotNullOfOrNull { item ->
                val obj = item.jsonObject
                val files = obj["files"]?.jsonObject
                if (files?.containsKey(FILENAME) == true) {
                    obj["id"]?.jsonPrimitive?.contentOrNull
                } else {
                    null
                }
            }
        }
    }

    private fun fetchGistPayload(token: String, gistId: String): StatsGistPayload {
        val req = Request.Builder()
            .url("https://api.github.com/gists/$gistId")
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Meoify-Android")
            .get()
            .build()
        val rawContent = client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error(extractGitHubError(text, resp.code))
            }
            val obj = json.parseToJsonElement(text).jsonObject
            val fileObj = obj["files"]?.jsonObject?.get(FILENAME)?.jsonObject
                ?: error("Backup file $FILENAME not found in Gist")
            val truncated = fileObj["truncated"]?.jsonPrimitive?.booleanOrNull == true
            val inlineContent = fileObj["content"]?.jsonPrimitive?.contentOrNull
            if (!truncated && !inlineContent.isNullOrBlank()) {
                inlineContent
            } else {
                val rawUrl = fileObj["raw_url"]?.jsonPrimitive?.contentOrNull
                    ?: error("Gist raw_url missing")
                val rawReq = Request.Builder()
                    .url(rawUrl)
                    .header("Authorization", "Bearer $token")
                    .header("User-Agent", "Meoify-Android")
                    .get()
                    .build()
                client.newCall(rawReq).execute().use { rawResp ->
                    if (!rawResp.isSuccessful) error("Failed to download Gist content (${rawResp.code})")
                    rawResp.body?.string().orEmpty()
                }
            }
        }
        return json.decodeFromString<StatsGistPayload>(rawContent)
    }

    private fun extractGitHubError(body: String, code: Int): String {
        val msg = runCatching {
            json.parseToJsonElement(body).jsonObject["message"]?.jsonPrimitive?.contentOrNull
        }.getOrNull()
        return if (!msg.isNullOrBlank()) "GitHub ($code): $msg" else "GitHub returned HTTP $code"
    }

    companion object {
        private const val FILENAME = "meoify-stats.json"
        private const val DESCRIPTION = "Meoify Listening Statistics Backup"
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
