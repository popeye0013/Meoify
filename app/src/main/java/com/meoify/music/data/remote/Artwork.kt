package com.meoify.music.data.remote

/**
 * Upgrades artwork URLs to the best resolution the source serves.
 *
 * `lh3.googleusercontent.com` / `yt3.ggpht.com` URLs are the square album and
 * artist covers used by YouTube Music; the `=w…-h…` suffix controls the size.
 * `i.ytimg.com/vi/<id>/…default.jpg` URLs are video stills (4:3 frames from a
 * music video). They are fine for playlist covers, but [songArt] never returns
 * one for a song: songs use album artwork from the music catalogue instead.
 */
object Artwork {

    private val GOOGLE_SIZE = Regex("=w\\d+-h\\d+")
    private val GOOGLE_SQUARE = Regex("=s\\d+(-[a-z0-9]+)*$")
    private val YT_VIDEO_ID = Regex("/vi(?:_webp)?/([^/]+)/")
    private val BARE_VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")

    /** True when [url] is a music-video still rather than real cover art. */
    fun isVideoStill(url: String?): Boolean {
        val lower = url?.lowercase() ?: return false
        return lower.contains("ytimg.com") || lower.contains("img.youtube.com")
    }

    /**
     * Cover art for a song, never a video frame.
     *
     * Returns null for video stills so [com.meoify.music.data.CoverArtResolver]
     * can fetch the song's album cover from a music catalogue. General media
     * such as playlist covers should use [highRes] or [candidates] instead.
     */
    fun songArt(url: String?): String? = highRes(url)?.takeUnless { isVideoStill(url) }

    /**
     * The best video frame for [url], used only as a last resort when no album
     * artwork could be found. Returns null for real covers so callers can keep
     * the two kinds of artwork separate.
     */
    fun still(url: String?): String? = highRes(url)?.takeIf { isVideoStill(it) }

    /**
     * A video frame for a song that arrived without any thumbnail, so its tile
     * is not left blank. Only 11-character YouTube ids are accepted.
     */
    fun stillForVideo(videoId: String?): String? {
        val id = videoId?.trim().orEmpty()
        if (!BARE_VIDEO_ID.matches(id)) return null
        return "https://i.ytimg.com/vi/$id/hqdefault.jpg"
    }

    /**
     * URLs for [url], best quality first.
     *
     * Album and artist covers only have one source, but video stills can be
     * served at several sizes. The largest version (`maxresdefault`) does not
     * exist for every upload, so the always-present `hqdefault` follows it and
     * the image simply falls back when the big one is missing.
     */
    fun candidates(url: String?): List<String> {
        val original = normalizeUrl(url) ?: return emptyList()
        val high = highRes(original) ?: return listOf(original)
        if (!isVideoStill(high)) {
            val medium = if (original.contains("googleusercontent.com") || original.contains("ggpht.com")) {
                GOOGLE_SIZE.replace(original, "=w544-h544").let {
                    if (it == original) GOOGLE_SQUARE.replace(original, "=s544") else it
                }
            } else {
                null
            }
            return listOfNotNull(high, medium, original).distinct()
        }
        val videoId = YT_VIDEO_ID.find(high)?.groupValues?.getOrNull(1) ?: return listOf(high, original).distinct()
        return listOf(
            "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
            "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
            "https://img.youtube.com/vi/$videoId/hqdefault.jpg",
            "https://i.ytimg.com/vi/$videoId/mqdefault.jpg",
        ).distinct()
    }

    /** The highest quality version of a cover or still URL. */
    fun highRes(url: String?): String? {
        val normalized = normalizeUrl(url) ?: return null
        return when {
            normalized.contains("googleusercontent.com") || normalized.contains("ggpht.com") ->
                GOOGLE_SIZE.replace(normalized, "=w1200-h1200")
                    .let { upgraded ->
                        if (upgraded == normalized) GOOGLE_SQUARE.replace(normalized, "=s1200") else upgraded
                    }

            isVideoStill(normalized) -> normalized
                // maxresdefault is missing for many uploads and leaves a blank
                // tile, so use the size YouTube always generates here. Songs
                // resolve their real album art separately.
                .replace("maxresdefault", "hqdefault")
                .replace("sddefault", "hqdefault")
                .replace("mqdefault", "hqdefault")
                .replace("/default.jpg", "/hqdefault.jpg")

            else -> normalized
        }
    }

    private fun normalizeUrl(url: String?): String? {
        val trimmed = url?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return when {
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("http://") -> "https://${trimmed.removePrefix("http://")}"
            else -> trimmed
        }
    }
}
