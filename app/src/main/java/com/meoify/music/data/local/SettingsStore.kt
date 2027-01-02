package com.meoify.music.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.meoify.music.data.backup.BackupScheduler
import com.meoify.music.data.model.AppSettings
import com.meoify.music.data.model.AudioQuality
import com.meoify.music.data.model.BackupFrequency
import com.meoify.music.data.model.SettingsLayoutMode
import com.meoify.music.data.model.ThemeMode
import com.meoify.music.data.model.ThemePreset
import com.meoify.music.data.model.VideoQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

private val Context.settingsStore by preferencesDataStore(name = "meoify_settings")

class SettingsStore(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        // The splash screen is drawn before DataStore has been read, so keep
        // its synchronous mirror up to date with the stored preference.
        scope.launch {
            context.settingsStore.data
                .catch { error ->
                    if (error is IOException) {
                        emit(androidx.datastore.preferences.core.emptyPreferences())
                    } else {
                        throw error
                    }
                }
                .collect { prefs ->
                    val presetName = prefs[Keys.themePreset]
                    val enabled = if (presetName == null) {
                        prefs[Keys.dynamic] ?: false
                    } else {
                        runCatching { ThemePreset.valueOf(presetName) }
                            .getOrDefault(ThemePreset.DYNAMIC) == ThemePreset.DYNAMIC
                    }
                    if (SplashPreferences.isDynamicColorEnabled(context) != enabled) {
                        SplashPreferences.setDynamicColorEnabled(context, enabled)
                    }
                }
        }
    }

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val dynamic = booleanPreferencesKey("dynamic_color")
        val themePreset = stringPreferencesKey("theme_preset")
        val useAlbumArtTheme = booleanPreferencesKey("use_album_art_theme")
        val pureBlack = booleanPreferencesKey("pure_black")
        val monochromeTheme = booleanPreferencesKey("monochrome_theme")
        val smoothCorners = booleanPreferencesKey("smooth_corners")
        val blurPlayerBackground = booleanPreferencesKey("blur_player_background")
        val blurPlayerExpansion = booleanPreferencesKey("blur_player_expansion")
        val blurLyricsScreen = booleanPreferencesKey("blur_lyrics_screen")
        val blurMiniPlayer = booleanPreferencesKey("blur_mini_player")
        val blurNavBar = booleanPreferencesKey("blur_nav_bar")
        val blurSheetsAndDialogs = booleanPreferencesKey("blur_sheets_and_dialogs")
        val blurSearchBar = booleanPreferencesKey("blur_search_bar")
        val blurFilterPills = booleanPreferencesKey("blur_filter_pills")
        val blurCards = booleanPreferencesKey("blur_cards")
        val blurPlayerControls = booleanPreferencesKey("blur_player_controls")
        val blurHeaders = booleanPreferencesKey("blur_headers")
        val blurDetailHero = booleanPreferencesKey("blur_detail_hero")
        val excludedLocalFolders = stringPreferencesKey("excluded_local_folders")
        val blurIntensity = intPreferencesKey("blur_intensity")
        val transparentNavBar = booleanPreferencesKey("transparent_nav_bar")
        val navBarTransparency = intPreferencesKey("nav_bar_transparency")
        val highRefreshRate = booleanPreferencesKey("high_refresh_rate")
        val showCollage = booleanPreferencesKey("show_collage")
        val hapticsEnabled = booleanPreferencesKey("haptics_enabled")
        val quality = stringPreferencesKey("quality")
        val crossfadeSeconds = intPreferencesKey("crossfade_seconds")
        val gapless = booleanPreferencesKey("gapless_playback")
        val volumeNormalization = booleanPreferencesKey("volume_normalization")
        val historySync = booleanPreferencesKey("history_sync")
        val onboarding = booleanPreferencesKey("onboarding_completed")
        val ytCookies = stringPreferencesKey("yt_cookies")
        val accountName = stringPreferencesKey("yt_account")
        val accountAvatarUrl = stringPreferencesKey("yt_account_avatar")
        val localProfileName = stringPreferencesKey("local_profile_name")
        val localAvatarPath = stringPreferencesKey("local_avatar_path")
        val libraryGrid = booleanPreferencesKey("library_grid")
        val librarySort = stringPreferencesKey("library_sort")
        val lyricsPreview = booleanPreferencesKey("lyrics_preview")
        val romanizeLyrics = booleanPreferencesKey("romanize_lyrics")
        val translateLyrics = booleanPreferencesKey("translate_lyrics")
        val translateProvider = stringPreferencesKey("translate_provider")
        val translateLanguage = stringPreferencesKey("translate_language")
        val lyricsProvider = stringPreferencesKey("lyrics_provider")
        val centerAlignedLyrics = booleanPreferencesKey("center_aligned_lyrics")
        val persistentShuffle = booleanPreferencesKey("persistent_shuffle")
        val skippedUpdate = stringPreferencesKey("skipped_update_version")
        val offlineMode = booleanPreferencesKey("offline_mode")
        val includePrereleases = booleanPreferencesKey("include_prereleases")
        val videoQuality = stringPreferencesKey("video_quality")
        val statsRange = stringPreferencesKey("stats_range")
        val statsSort = stringPreferencesKey("stats_sort")
        val statsHeroMetric = stringPreferencesKey("stats_hero_metric")
        val gistBackupToken = stringPreferencesKey("gist_backup_token")
        val gistBackupId = stringPreferencesKey("gist_backup_id")
        val gistBackupUsername = stringPreferencesKey("gist_backup_username")
        val gistAutoBackup = booleanPreferencesKey("gist_auto_backup")
        val gistBackupFrequency = stringPreferencesKey("gist_backup_frequency")
        val gistLastBackupAt = longPreferencesKey("gist_last_backup_at")
        val localAutoBackup = booleanPreferencesKey("local_auto_backup")
        val localBackupFrequency = stringPreferencesKey("local_backup_frequency")
        val localLastBackupAt = longPreferencesKey("local_last_backup_at")
        val settingsLayoutMode = stringPreferencesKey("settings_layout_mode")
        val dynamicQueue = booleanPreferencesKey("dynamic_queue")
        val allowExternalDevicesPlayback = booleanPreferencesKey("allow_external_devices_playback")
        val continueOnConnectedDevices = booleanPreferencesKey("continue_on_connected_devices")
        val pinMediaPlayer = booleanPreferencesKey("pin_media_player")
    }

    val settings: StateFlow<AppSettings> = context.settingsStore.data
        .catch { error -> if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw error }
        .map { prefs ->
            AppSettings(
                themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.theme] ?: "") }
                    .getOrDefault(ThemeMode.SYSTEM),
                themePreset = runCatching {
                    when (prefs[Keys.themePreset]) {
                        "SAGE" -> ThemePreset.GREEN
                        "PURPLE" -> ThemePreset.PURPLE
                        "BLUE" -> ThemePreset.BLUE
                        "ORANGE" -> ThemePreset.ORANGE
                        "YELLOW" -> ThemePreset.YELLOW
                        "GREY", "GRAY" -> ThemePreset.GRAY
                        else -> ThemePreset.valueOf(prefs[Keys.themePreset] ?: "")
                    }
                }.getOrDefault(ThemePreset.DYNAMIC),
                useAlbumArtTheme = prefs[Keys.useAlbumArtTheme] ?: false,
                pureBlack = prefs[Keys.pureBlack] ?: false,
                monochromeTheme = prefs[Keys.monochromeTheme] ?: false,
                smoothCorners = prefs[Keys.smoothCorners] ?: false,
                blurPlayerBackground = prefs[Keys.blurPlayerBackground] ?: false,
                blurPlayerExpansion = prefs[Keys.blurPlayerExpansion] ?: false,
                blurLyricsScreen = prefs[Keys.blurLyricsScreen] ?: false,
                blurMiniPlayer = prefs[Keys.blurMiniPlayer] ?: false,
                blurNavBar = prefs[Keys.blurNavBar] ?: false,
                blurSheetsAndDialogs = prefs[Keys.blurSheetsAndDialogs] ?: false,
                blurSearchBar = prefs[Keys.blurSearchBar] ?: false,
                blurFilterPills = prefs[Keys.blurFilterPills] ?: false,
                blurCards = prefs[Keys.blurCards] ?: false,
                blurPlayerControls = prefs[Keys.blurPlayerControls] ?: false,
                blurHeaders = prefs[Keys.blurHeaders] ?: false,
                blurDetailHero = prefs[Keys.blurDetailHero] ?: false,
                excludedLocalFolders = prefs[Keys.excludedLocalFolders]
                    ?.split('\n')
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    ?.toSet()
                    ?: emptySet(),
                blurIntensity = (prefs[Keys.blurIntensity] ?: 36).coerceIn(12, 60),
                transparentNavBar = prefs[Keys.transparentNavBar] ?: true,
                navBarTransparency = (prefs[Keys.navBarTransparency] ?: 90).coerceIn(0, 100),
                highRefreshRate = prefs[Keys.highRefreshRate] ?: true,
                showCollage = prefs[Keys.showCollage] ?: false,
                hapticsEnabled = prefs[Keys.hapticsEnabled] ?: true,
                quality = when (prefs[Keys.quality]) {
                    // Legacy names from older pickers, mapped to the nearest tier.
                    "HI_RES", "CD_LOSSLESS", "STANDARD", "STANDARD_320", "YOUTUBE",
                    "YOUTUBE_MUSIC", "HIGH_YOUTUBE" -> AudioQuality.HIGH
                    "AUTO", "HIFI", "MEDIUM" -> AudioQuality.NORMAL
                    "SAVER", "DATA_SAVER", "LOW" -> AudioQuality.LOW
                    else -> runCatching { AudioQuality.valueOf(prefs[Keys.quality] ?: "") }
                        .getOrDefault(AudioQuality.NORMAL)
                },
                crossfadeSeconds = (prefs[Keys.crossfadeSeconds] ?: 0).coerceIn(0, 12),
                gaplessEnabled = prefs[Keys.gapless] ?: true,
                volumeNormalization = prefs[Keys.volumeNormalization] ?: false,
                historySync = prefs[Keys.historySync] ?: true,
                onboardingCompleted = prefs[Keys.onboarding] ?: false,
                ytCookies = prefs[Keys.ytCookies],
                accountName = prefs[Keys.accountName],
                accountAvatarUrl = prefs[Keys.accountAvatarUrl],
                localProfileName = prefs[Keys.localProfileName],
                localAvatarPath = prefs[Keys.localAvatarPath],
                libraryGridView = prefs[Keys.libraryGrid] ?: false,
                librarySort = prefs[Keys.librarySort] ?: "RECENT",
                lyricsPreview = prefs[Keys.lyricsPreview] ?: false,
                romanizeLyrics = prefs[Keys.romanizeLyrics] ?: false,
                translateLyrics = prefs[Keys.translateLyrics] ?: false,
                translateProvider = prefs[Keys.translateProvider] ?: "GOOGLE",
                translateLanguage = prefs[Keys.translateLanguage] ?: "en",
                lyricsProvider = prefs[Keys.lyricsProvider] ?: "AUTO",
                centerAlignedLyrics = prefs[Keys.centerAlignedLyrics] ?: false,
                persistentShuffle = prefs[Keys.persistentShuffle] ?: true,
                skippedUpdateVersion = prefs[Keys.skippedUpdate],
                offlineMode = prefs[Keys.offlineMode] ?: false,
                includePrereleases = prefs[Keys.includePrereleases] ?: false,
                videoQuality = runCatching { VideoQuality.valueOf(prefs[Keys.videoQuality] ?: "") }
                    .getOrDefault(VideoQuality.AUTO),
                statsRange = prefs[Keys.statsRange] ?: "ALL",
                statsSort = prefs[Keys.statsSort] ?: "PLAYS",
                statsHeroMetric = prefs[Keys.statsHeroMetric] ?: "TIME",
                gistBackupToken = prefs[Keys.gistBackupToken],
                gistBackupId = prefs[Keys.gistBackupId],
                gistBackupUsername = prefs[Keys.gistBackupUsername],
                gistAutoBackup = prefs[Keys.gistAutoBackup] ?: false,
                gistBackupFrequency = runCatching {
                    BackupFrequency.valueOf(prefs[Keys.gistBackupFrequency] ?: "")
                }.getOrDefault(if (prefs[Keys.gistAutoBackup] == true) BackupFrequency.DAILY else BackupFrequency.NEVER),
                gistLastBackupAt = prefs[Keys.gistLastBackupAt] ?: 0L,
                localAutoBackup = prefs[Keys.localAutoBackup] ?: false,
                localBackupFrequency = runCatching {
                    BackupFrequency.valueOf(prefs[Keys.localBackupFrequency] ?: "")
                }.getOrDefault(if (prefs[Keys.localAutoBackup] == true) BackupFrequency.DAILY else BackupFrequency.NEVER),
                localLastBackupAt = prefs[Keys.localLastBackupAt] ?: 0L,
                settingsLayoutMode = runCatching {
                    SettingsLayoutMode.valueOf(prefs[Keys.settingsLayoutMode] ?: "")
                }.getOrDefault(SettingsLayoutMode.PAGE),
                dynamicQueue = prefs[Keys.dynamicQueue] ?: true,
                allowExternalDevicesPlayback = prefs[Keys.allowExternalDevicesPlayback] ?: true,
                continueOnConnectedDevices = prefs[Keys.continueOnConnectedDevices] ?: true,
                pinMediaPlayer = prefs[Keys.pinMediaPlayer] ?: false,
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, AppSettings())

    fun setThemeMode(mode: ThemeMode) = scope.launch {
        context.settingsStore.edit { it[Keys.theme] = mode.name }
    }

    /** Theme Preset is the only palette control; it also drives the splash theme. */
    fun setThemePreset(preset: ThemePreset) = scope.launch {
        val dynamic = preset == ThemePreset.DYNAMIC
        SplashPreferences.setDynamicColorEnabled(context, dynamic)
        context.settingsStore.edit {
            it[Keys.themePreset] = preset.name
            it[Keys.dynamic] = dynamic
        }
    }

    fun setUseAlbumArtTheme(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.useAlbumArtTheme] = enabled }
    }

    fun setPureBlack(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.pureBlack] = enabled }
    }

    fun setMonochromeTheme(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.monochromeTheme] = enabled }
    }

    fun setSmoothCorners(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.smoothCorners] = enabled }
    }

    fun setBlurPlayerBackground(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurPlayerBackground] = enabled }
    }

    fun setBlurPlayerExpansion(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurPlayerExpansion] = enabled }
    }

    fun setBlurLyricsScreen(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurLyricsScreen] = enabled }
    }

    fun setBlurMiniPlayer(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurMiniPlayer] = enabled }
    }

    fun setBlurNavBar(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurNavBar] = enabled }
    }

    fun setBlurSheetsAndDialogs(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurSheetsAndDialogs] = enabled }
    }

    fun setBlurSearchBar(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurSearchBar] = enabled }
    }

    fun setBlurFilterPills(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurFilterPills] = enabled }
    }

    fun setBlurCards(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurCards] = enabled }
    }

    fun setBlurPlayerControls(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurPlayerControls] = enabled }
    }

    fun setBlurHeaders(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurHeaders] = enabled }
    }

    fun setBlurDetailHero(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.blurDetailHero] = enabled }
    }

    fun setAllFrostedGlass(enabled: Boolean) = scope.launch {
        context.settingsStore.edit {
            it[Keys.blurPlayerBackground] = enabled
            it[Keys.blurPlayerExpansion] = enabled
            it[Keys.blurLyricsScreen] = enabled
            it[Keys.blurMiniPlayer] = enabled
            it[Keys.blurNavBar] = enabled
            it[Keys.blurSheetsAndDialogs] = enabled
            it[Keys.blurSearchBar] = enabled
            it[Keys.blurFilterPills] = enabled
            it[Keys.blurCards] = enabled
            it[Keys.blurPlayerControls] = enabled
            it[Keys.blurHeaders] = enabled
            it[Keys.blurDetailHero] = enabled
        }
    }

    fun setExcludedLocalFolders(folders: Set<String>) = scope.launch {
        context.settingsStore.edit { prefs ->
            val clean = folders.map { it.trim() }.filter { it.isNotBlank() }.sorted()
            if (clean.isEmpty()) {
                prefs.remove(Keys.excludedLocalFolders)
            } else {
                prefs[Keys.excludedLocalFolders] = clean.joinToString("\n")
            }
        }
    }

    fun setBlurIntensity(intensity: Int) = scope.launch {
        context.settingsStore.edit { it[Keys.blurIntensity] = intensity.coerceIn(12, 60) }
    }

    fun setTransparentNavBar(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.transparentNavBar] = enabled }
    }

    fun setNavBarTransparency(percent: Int) = scope.launch {
        context.settingsStore.edit { it[Keys.navBarTransparency] = percent.coerceIn(0, 100) }
    }


    fun setHighRefreshRate(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.highRefreshRate] = enabled }
    }

    fun setShowCollage(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.showCollage] = enabled }
    }

    fun setHapticsEnabled(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.hapticsEnabled] = enabled }
    }

    fun setQuality(quality: AudioQuality) = scope.launch {
        context.settingsStore.edit { it[Keys.quality] = quality.name }
    }

    /** 0 turns crossfade off; larger values overlap two tracks by that many seconds. */
    fun setCrossfadeSeconds(seconds: Int) = scope.launch {
        context.settingsStore.edit { it[Keys.crossfadeSeconds] = seconds.coerceIn(0, 12) }
    }

    fun setGaplessEnabled(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.gapless] = enabled }
    }

    fun setVolumeNormalization(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.volumeNormalization] = enabled }
    }

    fun setHistorySync(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.historySync] = enabled }
    }

    fun setYtCookies(cookies: String?) = scope.launch {
        context.settingsStore.edit {
            if (cookies == null) it.remove(Keys.ytCookies) else it[Keys.ytCookies] = cookies
        }
    }

    fun setAccountName(name: String?) = scope.launch {
        context.settingsStore.edit {
            if (name == null) it.remove(Keys.accountName) else it[Keys.accountName] = name
        }
    }

    fun setAccountAvatarUrl(url: String?) = scope.launch {
        context.settingsStore.edit {
            if (url == null) it.remove(Keys.accountAvatarUrl) else it[Keys.accountAvatarUrl] = url
        }
    }

    fun logoutYouTube() = scope.launch {
        context.settingsStore.edit {
            it.remove(Keys.ytCookies)
            it.remove(Keys.accountName)
            it.remove(Keys.accountAvatarUrl)
        }
    }

    fun setOnboardingCompleted(completed: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.onboarding] = completed }
    }

    fun setLocalProfileName(name: String?) = scope.launch {
        context.settingsStore.edit {
            val clean = name?.trim()?.takeIf { it.isNotBlank() }
            if (clean == null) it.remove(Keys.localProfileName) else it[Keys.localProfileName] = clean
        }
    }

    fun setLocalAvatarPath(path: String?) = scope.launch {
        context.settingsStore.edit {
            if (path == null) it.remove(Keys.localAvatarPath) else it[Keys.localAvatarPath] = path
        }
    }

    /** Remembers whether the Library playlists are shown as a grid. */
    fun setLibraryGridView(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.libraryGrid] = enabled }
    }

    fun setLibrarySort(mode: String) = scope.launch {
        context.settingsStore.edit { it[Keys.librarySort] = mode }
    }

    /** Remembers the synced-lyrics preview toggle on Now Playing. */
    fun setLyricsPreview(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.lyricsPreview] = enabled }
    }

    fun setRomanizeLyrics(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.romanizeLyrics] = enabled }
    }

    fun setTranslateLyrics(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.translateLyrics] = enabled }
    }

    fun setTranslateProvider(provider: String) = scope.launch {
        context.settingsStore.edit { it[Keys.translateProvider] = provider }
    }

    fun setTranslateLanguage(languageCode: String) = scope.launch {
        context.settingsStore.edit { it[Keys.translateLanguage] = languageCode }
    }

    fun setLyricsProvider(provider: String) = scope.launch {
        context.settingsStore.edit { it[Keys.lyricsProvider] = provider }
    }

    fun setCenterAlignedLyrics(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.centerAlignedLyrics] = enabled }
    }

    fun setPersistentShuffle(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.persistentShuffle] = enabled }
    }

    /** Remembers the release version whose home-screen update popup was skipped. */
    fun setSkippedUpdateVersion(version: String?) = scope.launch {
        context.settingsStore.edit {
            if (version == null) it.remove(Keys.skippedUpdate) else it[Keys.skippedUpdate] = version
        }
    }

    fun setOfflineMode(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.offlineMode] = enabled }
    }

    fun setIncludePrereleases(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.includePrereleases] = enabled }
    }

    fun setVideoQuality(quality: VideoQuality) = scope.launch {
        context.settingsStore.edit { it[Keys.videoQuality] = quality.name }
    }

    fun setStatsRange(range: String) = scope.launch {
        context.settingsStore.edit { it[Keys.statsRange] = range }
    }

    fun setStatsSort(sort: String) = scope.launch {
        context.settingsStore.edit { it[Keys.statsSort] = sort }
    }

    fun setStatsHeroMetric(metric: String) = scope.launch {
        context.settingsStore.edit { it[Keys.statsHeroMetric] = metric }
    }

    fun setGistBackupConfig(
        token: String?,
        gistId: String? = null,
        username: String? = null,
    ) = scope.launch {
        context.settingsStore.edit {
            val cleanToken = token?.trim()?.takeIf { t -> t.isNotBlank() }
            if (cleanToken == null) {
                it.remove(Keys.gistBackupToken)
            } else {
                it[Keys.gistBackupToken] = cleanToken
            }
            if (gistId != null) {
                val cleanId = gistId.trim().takeIf { id -> id.isNotBlank() }
                if (cleanId == null) it.remove(Keys.gistBackupId) else it[Keys.gistBackupId] = cleanId
            }
            if (username != null) {
                val cleanUser = username.trim().takeIf { u -> u.isNotBlank() }
                if (cleanUser == null) it.remove(Keys.gistBackupUsername) else it[Keys.gistBackupUsername] = cleanUser
            }
        }
    }

    fun setGistAutoBackup(enabled: Boolean) = scope.launch {
        val freq = if (enabled) BackupFrequency.DAILY else BackupFrequency.NEVER
        context.settingsStore.edit {
            it[Keys.gistAutoBackup] = enabled
            it[Keys.gistBackupFrequency] = freq.name
        }
        BackupScheduler.scheduleGist(context, freq)
    }

    fun setGistBackupFrequency(frequency: BackupFrequency) = scope.launch {
        val enabled = frequency != BackupFrequency.NEVER
        context.settingsStore.edit {
            it[Keys.gistBackupFrequency] = frequency.name
            it[Keys.gistAutoBackup] = enabled
        }
        BackupScheduler.scheduleGist(context, frequency)
    }

    fun setGistLastBackupAt(timestamp: Long) = scope.launch {
        context.settingsStore.edit { it[Keys.gistLastBackupAt] = timestamp }
    }

    fun clearGistBackup() = scope.launch {
        context.settingsStore.edit {
            it.remove(Keys.gistBackupToken)
            it.remove(Keys.gistBackupId)
            it.remove(Keys.gistBackupUsername)
            it.remove(Keys.gistAutoBackup)
            it.remove(Keys.gistBackupFrequency)
            it.remove(Keys.gistLastBackupAt)
        }
        BackupScheduler.scheduleGist(context, BackupFrequency.NEVER)
    }

    fun setLocalAutoBackup(enabled: Boolean) = scope.launch {
        val freq = if (enabled) BackupFrequency.DAILY else BackupFrequency.NEVER
        context.settingsStore.edit {
            it[Keys.localAutoBackup] = enabled
            it[Keys.localBackupFrequency] = freq.name
        }
        BackupScheduler.scheduleLocal(context, freq)
    }

    fun setLocalBackupFrequency(frequency: BackupFrequency) = scope.launch {
        val enabled = frequency != BackupFrequency.NEVER
        context.settingsStore.edit {
            it[Keys.localBackupFrequency] = frequency.name
            it[Keys.localAutoBackup] = enabled
        }
        BackupScheduler.scheduleLocal(context, frequency)
    }

    fun setLocalLastBackupAt(timestamp: Long) = scope.launch {
        context.settingsStore.edit { it[Keys.localLastBackupAt] = timestamp }
    }

    fun setSettingsLayoutMode(mode: SettingsLayoutMode) = scope.launch {
        context.settingsStore.edit { it[Keys.settingsLayoutMode] = mode.name }
    }

    fun setDynamicQueue(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.dynamicQueue] = enabled }
    }

    fun setAllowExternalDevicesPlayback(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.allowExternalDevicesPlayback] = enabled }
    }

    fun setContinueOnConnectedDevices(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.continueOnConnectedDevices] = enabled }
    }

    fun setPinMediaPlayer(enabled: Boolean) = scope.launch {
        context.settingsStore.edit { it[Keys.pinMediaPlayer] = enabled }
    }

    suspend fun current(): AppSettings = settings.first()
}
