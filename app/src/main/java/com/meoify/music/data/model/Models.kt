package com.meoify.music.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class MediaKind {
    TRACK,
    ALBUM,
    PLAYLIST,
    ARTIST,
    VIDEO,
    MIX,
    BROWSE,
}

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String = "",
    val artistId: String? = null,
    val album: String? = null,
    val albumId: String? = null,
    val durationMs: Long = 0L,
    /** Playlist-item id; required by YouTube Music to remove a song from a playlist. */
    val setVideoId: String? = null,
    val thumbnailUrl: String? = null,
    val plays: String? = null,
    val explicit: Boolean = false,
    /** Content/file URI for local device audio files. */
    val localUri: String? = null,
) {
    val subtitle: String get() = listOfNotNull(artist.ifBlank { null }, album).joinToString(" • ")
}

@Serializable
data class MediaCard(
    val id: String,
    val kind: MediaKind,
    val title: String,
    val subtitle: String? = null,
    val thumbnailUrl: String? = null,
    val description: String? = null,
    val round: Boolean = false,
    val browseParams: String? = null,
)

/** The signed-in YouTube Music account, as far as the web client exposes it. */
data class AccountInfo(
    val name: String? = null,
    val email: String? = null,
    val handle: String? = null,
    val avatarUrl: String? = null,
) {
    val displayName: String
        get() = realName(this) ?: "You"

    val initials: String
        get() = displayName
            .split(' ', '.', '_', '-')
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercaseChar() }
            .joinToString("")
            .ifBlank { "M" }

    companion object {
        private const val GENERIC_NAME = "YouTube Music account"

        /** Rejects the placeholder written before the account lookup finishes. */
        fun realName(value: String?): String? = value?.trim()
            ?.takeIf { it.isNotBlank() && !it.equals(GENERIC_NAME, ignoreCase = true) }

        /** Best human-readable name from an account response, or null if absent. */
        fun realName(info: AccountInfo): String? =
            realName(info.name)
                ?: realName(info.email?.substringBefore('@'))
                ?: realName(info.handle?.removePrefix("@"))
    }
}

/** A titled row on Home, kept exactly as YouTube Music or Meoify named it. */
data class HomeShelf(
    val title: String,
    val subtitle: String? = null,
    val tracks: List<Track> = emptyList(),
    val items: List<MediaCard> = emptyList(),
) {
    val isEmpty: Boolean get() = tracks.isEmpty() && items.isEmpty()
}

data class HomeFeed(
    val quickPicks: List<Track> = emptyList(),
    val communityPlaylists: List<MediaCard> = emptyList(),
    val newReleases: List<MediaCard> = emptyList(),
    val topArtists: List<MediaCard> = emptyList(),
    val chartPlaylists: List<MediaCard> = emptyList(),
    /** Shelves sent by YouTube Music, in server order. */
    val shelves: List<HomeShelf> = emptyList(),
    /** Meoify's personalised shelves, shown after New releases. */
    val personalShelves: List<HomeShelf> = emptyList(),
)

/** A playlist parsed from a Spotify or YouTube Music link, before saving. */
data class ImportedPlaylist(
    val title: String,
    val tracks: List<Track>,
    val coverUrl: String? = null,
)

data class SearchResults(
    val query: String,
    val tracks: List<Track> = emptyList(),
    val albums: List<MediaCard> = emptyList(),
    val artists: List<MediaCard> = emptyList(),
    val playlists: List<MediaCard> = emptyList(),
    val communityPlaylists: List<MediaCard> = emptyList(),
    val featuredPlaylists: List<MediaCard> = emptyList(),
    val profiles: List<MediaCard> = emptyList(),
    val podcasts: List<MediaCard> = emptyList(),
)

@Serializable
data class DetailPage(
    val id: String,
    val kind: MediaKind,
    val title: String,
    val subtitle: String? = null,
    val thumbnailUrl: String? = null,
    val description: String? = null,
    val tracks: List<Track> = emptyList(),
    val sections: List<DetailSection> = emptyList(),
    val roundArt: Boolean = false,
    /** The signed-in account created this playlist, so it can be edited. */
    val owned: Boolean = false,
    /** PUBLIC, UNLISTED or PRIVATE for an owned playlist. */
    val privacy: String? = null,
    /** ON, PAUSED or OFF when YouTube Music exposes the setting. */
    val comments: String? = null,
    /** Playlist view count label (e.g. "1.2M views") when exposed by YouTube Music. */
    val views: String? = null,
)

/** The editable metadata of a playlist, as shown on YouTube Music. */
data class PlaylistEdit(
    val title: String,
    val description: String = "",
    val privacy: String = "PRIVATE",
    val comments: String = "ON",
    val artworkUri: String? = null,
)

@Serializable
data class DetailSection(
    val title: String,
    val items: List<MediaCard> = emptyList(),
    val tracks: List<Track> = emptyList(),
)

@Serializable
data class LocalPlaylist(
    val id: String,
    val name: String,
    val tracks: List<Track> = emptyList(),
    val createdAt: Long = 0L,
    val coverUrl: String? = null,
    val isMix: Boolean = false,
    val creator: String? = null,
    val sourceId: String? = null,
) {
    val artworkUrl: String?
        get() = coverUrl?.takeIf { it.isNotBlank() }
            ?: tracks.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
}

/** Extracts the playlist creator/artist name from a YouTube Music subtitle string. */
fun extractPlaylistOwner(subtitle: String?): String? {
    val parts = subtitle.orEmpty()
        .split("•", "·")
        .map { it.trim() }
        .filter { it.isNotBlank() }
    val typeLabels = setOf(
        "playlist",
        "album",
        "single",
        "ep",
        "mix",
        "podcast",
        "show",
        "auto playlist",
        "community playlist",
        "public",
        "unlisted",
        "private",
    )
    val countRegex = Regex(
        """^[\d,.]+[KMBkmb]?\s+(songs?|tracks?|episodes?|views?|listeners?|plays?|likes?|saves?)$""",
        RegexOption.IGNORE_CASE,
    )
    val yearRegex = Regex("""^\d{4}$""")
    val durationRegex = Regex(
        """^\d+\+?\s*(hr|hrs|hour|hours|min|mins|minute|minutes|sec|secs|second|seconds)([\s,]+\d+\s*(hr|hrs|hour|hours|min|mins|minute|minutes|sec|secs|second|seconds))*$""",
        RegexOption.IGNORE_CASE,
    )
    val clockDurationRegex = Regex("""^\d+:\d{2}(:\d{2})?$""")
    return parts.firstOrNull { part ->
        part.lowercase() !in typeLabels &&
            !countRegex.matches(part) &&
            !yearRegex.matches(part) &&
            !durationRegex.matches(part) &&
            !clockDurationRegex.matches(part)
    }?.let { owner ->
        if (owner.equals("YouTube Music", ignoreCase = true)) "Meoify" else owner
    }
}

data class LibraryData(
    val liked: List<Track> = emptyList(),
    val playlists: List<LocalPlaylist> = emptyList(),
    val recent: List<Track> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val listeningHistory: List<ListeningEvent> = emptyList(),
    val playlistCovers: Map<String, String> = emptyMap(),
) {
    fun isLiked(trackId: String): Boolean = liked.any { it.id == trackId }
}

enum class ThemeMode { SYSTEM, DARK, LIGHT }

enum class AudioQuality(
    val title: String,
    val tag: String,
    val shortLabel: String,
    val description: String,
) {
    LOW(
        title = "Low",
        tag = "48 kbps",
        shortLabel = "Low",
        description = "Uses the least mobile data and storage space. Best for weak connections or tight data limits, with noticeable compression in sound detail.",
    ),
    NORMAL(
        title = "Normal",
        tag = "128 kbps",
        shortLabel = "Normal",
        description = "The default setting. Balances everyday sound quality with moderate data and storage usage.",
    ),
    HIGH(
        title = "High",
        tag = "256 kbps",
        shortLabel = "High",
        description = "Aims for the highest bitrate available on YouTube Music, using more data and storage. It can dynamically lower the bitrate if your connection becomes unstable to keep playback smooth.",
    ),
    ALWAYS_HIGH(
        title = "Always High",
        tag = "256 kbps",
        shortLabel = "Always High",
        description = "Pushes 256 kbps even when your internet connection is weak or fluctuating. This uses high data (around 115 MB per hour) and can cause buffering or stuttering on poor connections rather than dropping quality.",
    ),
}

/** Where the currently playing stream actually came from. */
enum class AudioSource(val label: String) {
    YOUTUBE_MUSIC("YouTube Music"),
    LOCAL_FILE("Downloaded"),
}

/**
 * Display-ready description of the stream behind the current MediaItem.
 *
 * It is stored in the MediaItem metadata so the details survive a background
 * service restart and stay in sync with the song the controller is playing.
 */
data class StreamDetails(
    val source: String,
    val codec: String? = null,
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    /** Extra context, such as an offline copy, shown in song details. */
    val note: String? = null,
) {
    /** One-line summary used in the details sheet and song info. */
    val summary: String
        get() = buildList {
            add(source)
            codec?.takeIf { it.isNotBlank() }?.let { add(it) }
            if (bitDepth != null && sampleRateHz != null) {
                add("$bitDepth-bit / ${sampleRateHz / 1_000} kHz")
            }
            val kbps = bitrateKbps
            if (kbps != null && kbps > 0) add("$kbps kbps")
        }.joinToString(" • ")
}

/** Palette seeds exposed by the Theme Preset setting. */
enum class ThemePreset(
    val label: String,
    val description: String,
    val seedArgb: Long? = null,
) {
    DYNAMIC("Default (Dynamic)", "System wallpaper colors"),
    GREEN("Green", "Fresh green tones", 0xFF43A047L),
    PURPLE("Purple", "Violet and lavender tones", 0xFF8E24AAL),
    BLUE("Blue", "Cool blue tones", 0xFF1E88E5L),
    PINK("Pink", "Soft pink tones", 0xFFD81B60L),
    ORANGE("Orange", "Warm orange tones", 0xFFFB8C00L),
    YELLOW("Yellow", "Bright gold tones", 0xFFFDD835L),
    GRAY("Gray", "Neutral monochrome tones", 0xFF757575L),
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Palette source for the app theme engine. */
    val themePreset: ThemePreset = ThemePreset.DYNAMIC,
    /** When enabled, the app theme follows the current album artwork colors. */
    val useAlbumArtTheme: Boolean = false,
    /** When enabled, renders the app palette in grayscale monochrome. */
    val monochromeTheme: Boolean = false,
    val pureBlack: Boolean = false,
    /** Continuous corner curvature on the floating navigation capsule. */
    val smoothCorners: Boolean = false,
    /** Blur settings for player, sheets, cards, and lyrics. */
    val blurPlayerBackground: Boolean = false,
    val blurPlayerExpansion: Boolean = false,
    val blurLyricsScreen: Boolean = false,
    val blurMiniPlayer: Boolean = false,
    val blurNavBar: Boolean = false,
    val blurSheetsAndDialogs: Boolean = false,
    val blurSearchBar: Boolean = false,
    val blurFilterPills: Boolean = false,
    val blurCards: Boolean = false,
    val blurPlayerControls: Boolean = false,
    val blurHeaders: Boolean = false,
    val blurDetailHero: Boolean = false,
    /** Folder paths excluded from Library → Device files. */
    val excludedLocalFolders: Set<String> = emptySet(),
    /** Blur intensity radius in dp (12..60). */
    val blurIntensity: Int = 36,
    /** Makes navigation bar and mini player translucent. */
    val transparentNavBar: Boolean = true,
    /** Transparency amount for nav/mini player when enabled (0..100). */
    val navBarTransparency: Int = 90,
    /** Requests the display's highest supported refresh rate while the app is open. */
    val highRefreshRate: Boolean = true,
    /** Shows the shape collage on Home. */
    val showCollage: Boolean = false,
    /** Allows Compose haptics to reach the platform feedback service. */
    val hapticsEnabled: Boolean = true,
    val quality: AudioQuality = AudioQuality.NORMAL,
    /** 0 disables crossfade; otherwise 1-12 seconds of overlap. */
    val crossfadeSeconds: Int = 0,
    /** Requests gapless transitions when the device/codec supports them. */
    val gaplessEnabled: Boolean = true,
    /** Levels each track to a common loudness target while decoding PCM. */
    val volumeNormalization: Boolean = false,
    val historySync: Boolean = true,
    val ytCookies: String? = null,
    val accountName: String? = null,
    val accountAvatarUrl: String? = null,
    val localProfileName: String? = null,
    val localAvatarPath: String? = null,
    val libraryGridView: Boolean = false,
    /** Persisted Library sort mode (LibrarySort.name). */
    val librarySort: String = "RECENT",
    /** Persisted Listening Stats range (StatsRange.name). */
    val statsRange: String = "ALL",
    /** Persisted Listening Stats sort (StatsSort.name). */
    val statsSort: String = "PLAYS",
    /** Persisted Listening Stats overview hero metric (StatsHeroMetric.name). */
    val statsHeroMetric: String = "TIME",
    /** Shows synced lyrics beside the artwork on Now Playing. */
    val lyricsPreview: Boolean = false,
    /** Displays non-Latin lyrics transliterated to Latin script when enabled. */
    val romanizeLyrics: Boolean = false,
    /** Translates visible lyrics using the selected provider and target language. */
    val translateLyrics: Boolean = false,
    val translateProvider: String = "GOOGLE",
    val translateLanguage: String = "en",
    /** Centers lyrics lines inside the full-screen Lyrics view. */
    val centerAlignedLyrics: Boolean = false,
    /** Keeps shuffle mode enabled across app restarts. */
    val persistentShuffle: Boolean = true,
    val onboardingCompleted: Boolean = false,
    /** Version whose home-screen update popup was skipped; cleared by a newer release. */
    val skippedUpdateVersion: String? = null,
    val includePrereleases: Boolean = false,
    val offlineMode: Boolean = false,
    val videoQuality: VideoQuality = VideoQuality.AUTO,
    val gistBackupToken: String? = null,
    val gistBackupId: String? = null,
    val gistBackupUsername: String? = null,
    val gistAutoBackup: Boolean = false,
    val gistBackupFrequency: BackupFrequency = BackupFrequency.NEVER,
    val gistLastBackupAt: Long = 0L,
    val localAutoBackup: Boolean = false,
    val localBackupFrequency: BackupFrequency = BackupFrequency.NEVER,
    val localLastBackupAt: Long = 0L,
    val settingsLayoutMode: SettingsLayoutMode = SettingsLayoutMode.PAGE,
    val dynamicQueue: Boolean = true,
    val allowExternalDevicesPlayback: Boolean = true,
    val continueOnConnectedDevices: Boolean = true,
    val pinMediaPlayer: Boolean = false,
)

enum class SettingsLayoutMode(val label: String) {
    LIST("List"),
    PAGE("Page"),
}

enum class BackupFrequency(val label: String, val intervalDays: Long) {
    NEVER("Never", 0L),
    DAILY("Daily", 1L),
    WEEKLY("Weekly", 7L),
    MONTHLY("Monthly", 30L),
}

enum class VideoQuality(val title: String, val description: String, val maxHeight: Int) {
    AUTO("Auto (Up to 720p)", "Balances crisp video with fast loading", 720),
    LOW("Data Saver (360p)", "Uses minimal mobile data", 360),
    NORMAL("Standard (480p)", "Smooth playback on most connections", 480),
    HIGH("HD (720p)", "Sharp 720p video stream", 720),
    ULTRA("Full HD (1080p)", "Highest 1080p clarity when available", 1080),
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val value: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
