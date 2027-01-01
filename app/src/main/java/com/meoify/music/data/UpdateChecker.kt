package com.meoify.music.data

import com.meoify.music.data.model.DeveloperInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Looks up the newest published Meoify release on GitHub.
 *
 * GitHub releases are the single source of truth for both the update prompt
 * and the in-app changelog, so the two always show the same notes.
 */
object UpdateChecker {

    data class Release(
        val version: String,
        val url: String,
        val apkUrl: String? = null,
        /** Changelog bullets, newest release first. */
        val notes: List<String> = emptyList(),
        /** ISO publish date from GitHub or the manifest, when available. */
        val published: String? = null,
        /** True when GitHub marks this release as a pre-release (e.g. nightly). */
        val isPrerelease: Boolean = false,
        /** Short git commit SHA extracted from nightly release notes, when available. */
        val buildSha: String? = null,
    ) {
        /** Unique identifier per build so skipping one nightly does not mute future nightlies. */
        val updateKey: String
            get() = when {
                isPrerelease && !buildSha.isNullOrBlank() -> "$version:$buildSha"
                isPrerelease && !published.isNullOrBlank() -> "$version:$published"
                else -> version
            }
    }

    private const val RELEASES_URL = "https://github.com/${DeveloperInfo.HANDLE}/Meoify/releases"

    /**
     * GitHub's release feed. Unlike the REST API it is not limited to 60
     * anonymous requests per hour, so it is used whenever the API is rate
     * limited, blocked by a network, or otherwise unavailable.
     */
    private const val ATOM_URL = "$RELEASES_URL.atom"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun latest(includePrereleases: Boolean = false): Release? = withContext(Dispatchers.IO) {
        if (includePrereleases) {
            val releases = fromGitHubReleases(limit = 10, includePrereleases = true)
            releases.firstOrNull { it.isPrerelease } ?: releases.firstOrNull()
                ?: fromAtomFeed(limit = 10).let { feed ->
                    feed.firstOrNull { it.isPrerelease } ?: feed.firstOrNull()
                }
        } else {
            fromGitHubApi() ?: fromAtomFeed(limit = 10)
                .firstOrNull { !it.isPrerelease }
        }
    }

    private fun fromGitHubApi(): Release? = runCatching {
        val request = Request.Builder()
            .url("https://api.github.com/repos/${DeveloperInfo.HANDLE}/Meoify/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Meoify-Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@runCatching null
            val root = json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
            parseGithubRelease(root)
        }
    }.getOrNull()

    /**
     * Fetches the [limit] most recent GitHub releases (newest first) with their
     * changelogs, so people can read what changed across updates before they
     * decide to download. The releases endpoint is public for this repository.
     */
    suspend fun history(
        limit: Int = 10,
        includePrereleases: Boolean = false,
    ): List<Release> = withContext(Dispatchers.IO) {
        val fromApi = fromGitHubReleases(limit = limit, includePrereleases = includePrereleases)
        fromApi.ifEmpty {
            fromAtomFeed(limit).let { feed ->
                if (includePrereleases) feed else feed.filterNot {
                    it.version.equals("nightly", ignoreCase = true)
                }
            }
        }
    }

    private fun fromGitHubReleases(
        limit: Int,
        includePrereleases: Boolean,
    ): List<Release> = runCatching {
        val request = Request.Builder()
            .url("https://api.github.com/repos/${DeveloperInfo.HANDLE}/Meoify/releases?per_page=$limit")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Meoify-Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@runCatching emptyList()
            json.parseToJsonElement(response.body?.string().orEmpty())
                .jsonArray
                .mapNotNull { (it as? JsonObject)?.let(::parseGithubRelease) }
                .filter { includePrereleases || !it.isPrerelease }
        }
    }.getOrElse { emptyList() }

    private fun fromAtomFeed(limit: Int): List<Release> = runCatching {
        val request = Request.Builder()
            .url(ATOM_URL)
            .header("User-Agent", "Meoify-Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@runCatching emptyList()
            parseAtomFeed(response.body?.string().orEmpty(), limit)
        }
    }.getOrElse { emptyList() }

    /**
     * Reads the public releases Atom feed. Each entry exposes the tag in its
     * link, the version in its title, and the changelog as escaped HTML.
     */
    internal fun parseAtomFeed(xml: String, limit: Int = 10): List<Release> {
        if (xml.isBlank()) return emptyList()
        return xml.split("<entry>")
            .drop(1)
            .mapNotNull { chunk -> parseAtomEntry(chunk.substringBefore("</entry>")) }
            .take(limit)
    }

    private fun parseAtomEntry(entry: String): Release? {
        val title = entry.substringAfter("<title>", "").substringBefore("</title>").trim()
        val link = entry.substringAfter("rel=\"alternate\"", "")
            .substringAfter("href=\"", "")
            .substringBefore("\"")
            .trim()
        val tag = link.substringAfterLast("/tag/", "")
            .ifBlank { title.removePrefix("Meoify").trim() }
        val version = tag.removePrefix("v").removePrefix("V").trim()
        if (version.isBlank()) return null
        val updated = entry.substringAfter("<updated>", "").substringBefore("</updated>").trim()
        val content = entry.substringAfter("<content type=\"html\">", "")
            .substringBefore("</content>")
        val isPrerelease = version.equals("nightly", ignoreCase = true) ||
            version.contains("nightly", ignoreCase = true) ||
            version.contains("pre", ignoreCase = true) ||
            version.contains("beta", ignoreCase = true) ||
            version.contains("alpha", ignoreCase = true)
        val unescapedContent = unescapeHtml(stripTags(unescapeHtml(content)))
        val sha = Regex("""\(`?([0-9a-fA-F]{7,40})`?\)""").find(unescapedContent)?.groupValues?.get(1)
        return Release(
            version = version,
            url = link.ifBlank { "$RELEASES_URL/tag/v$version" },
            notes = parseAtomNotes(content),
            published = updated.ifBlank { null },
            isPrerelease = isPrerelease,
            buildSha = sha,
        )
    }

    private fun parseAtomNotes(content: String): List<String> {
        if (content.isBlank()) return emptyList()
        // The feed escapes the HTML for XML, and the HTML escapes its own
        // entities, so the text is unescaped once before and once after tags
        // are stripped (e.g. "&amp;amp;" in the feed becomes "&" in the note).
        val html = unescapeHtml(content)
        val bullets = Regex("<li[^>]*>(.*?)</li>", RegexOption.DOT_MATCHES_ALL)
            .findAll(html)
            .map { match -> unescapeHtml(stripTags(match.groupValues[1])).trim() }
            .filter { it.isNotEmpty() }
            .take(8)
            .toList()
        return bullets.ifEmpty { parseNotes(unescapeHtml(stripTags(html))) }
    }

    private fun stripTags(value: String): String = value.replace(Regex("<[^>]+>"), "")

    private fun unescapeHtml(value: String): String = value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&amp;", "&")

    private fun parseGithubRelease(root: JsonObject): Release? {
        if (root["draft"]?.jsonPrimitive?.booleanOrNull == true) return null
        val tag = root["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
        if (tag.isBlank()) return null
        val assets = (root["assets"] as? JsonArray)?.mapNotNull { asset ->
            asset.jsonObject["browser_download_url"]?.jsonPrimitive?.contentOrNull
        }
        val prerelease = root["prerelease"]?.jsonPrimitive?.booleanOrNull == true
        val body = root["body"]?.jsonPrimitive?.contentOrNull
        val sha = Regex("""\(`([0-9a-fA-F]{7,40})`\)""").find(body.orEmpty())?.groupValues?.get(1)
        return Release(
            version = tag.removePrefix("v").removePrefix("V"),
            url = root["html_url"]?.jsonPrimitive?.contentOrNull ?: DeveloperInfo.REPO_URL,
            apkUrl = assets?.firstOrNull { it.endsWith(".apk", ignoreCase = true) },
            notes = parseNotes(body),
            published = root["published_at"]?.jsonPrimitive?.contentOrNull,
            isPrerelease = prerelease,
            buildSha = sha,
        )
    }

    /** True when [release] should be offered as an update over the currently installed build. */
    fun shouldOfferUpdate(
        release: Release,
        installedVersion: String,
        isInstalledPrerelease: Boolean,
        installedSha: String,
        includePrereleases: Boolean,
    ): Boolean {
        if (release.isPrerelease) {
            if (!includePrereleases) return false
            if (isInstalledPrerelease && installedSha.isNotBlank() && !release.buildSha.isNullOrBlank()) {
                return !release.buildSha.equals(installedSha, ignoreCase = true)
            }
            return true
        }
        return isNewer(release.version, installedVersion)
    }

    /** True when [candidate] is a newer dotted version than [current]. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = candidate.split(".", "-").mapNotNull { it.toIntOrNull() }
        val b = current.split(".", "-").mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Pulls the bullet lines (`- ...` / `* ...`) out of a release body. */
    internal fun parseNotes(body: String?): List<String> {
        if (body.isNullOrBlank()) return emptyList()
        return body.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("- ") || it.startsWith("* ") }
            .map { line ->
                line.removePrefix("- ")
                    .removePrefix("* ")
                    .replace("**", "")
                    .replace("`", "")
                    .trim()
            }
            .filter { it.isNotEmpty() }
            .take(8)
            .toList()
    }
}
