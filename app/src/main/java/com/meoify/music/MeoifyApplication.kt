package com.meoify.music

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import com.meoify.music.data.CoverArtResolver
import com.meoify.music.data.MusicRepository
import com.meoify.music.data.YtLibrarySync
import com.meoify.music.data.backup.BackupManager
import com.meoify.music.data.backup.BackupNotifications
import com.meoify.music.data.backup.BackupScheduler
import com.meoify.music.data.backup.StatsGistBackup
import com.meoify.music.data.local.DownloadStore
import com.meoify.music.data.local.LibraryStore
import com.meoify.music.data.local.PlaybackStore
import com.meoify.music.data.local.SettingsStore
import com.meoify.music.data.remote.StreamResolver
import com.meoify.music.download.DownloadManager
import com.meoify.music.download.DownloadNotifications
import com.meoify.music.playback.AudioEngineController
import com.meoify.music.playback.HistorySync
import com.meoify.music.playback.ListenTogetherManager
import com.meoify.music.playback.PlayerConnection
import coil3.disk.DiskCache
import coil3.disk.directory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /**
     * True while the Meoify activity is visible. The playback service uses it
     * to decide whether an idle (paused) session should keep running.
     */
    @Volatile
    var inForeground: Boolean = false

    val settings = SettingsStore(appContext)
    val library = LibraryStore(appContext)
    val backupManager by lazy { BackupManager(appContext, settings, library) }
    val statsGistBackup by lazy { StatsGistBackup(settings, library) }
    val playback = PlaybackStore(appContext)
    val repository = MusicRepository(settings, library, offlineDir = appContext.filesDir)
    val coverArt = CoverArtResolver(repository, appContext)
    val ytLibrary = YtLibrarySync(repository, library)
    val streamResolver = StreamResolver(appContext, settings)
    val downloadStore = DownloadStore(appContext)
    val downloadManager = DownloadManager(
        context = appContext,
        store = downloadStore,
        resolver = streamResolver,
        onTrackDownloaded = { track -> runCatching { repository.trackLyrics(track) } },
    )
    val player = PlayerConnection(
        appContext,
        streamResolver,
        library,
        coverArt,
        playback,
        downloadManager,
        settings,
        onFetchRadioQueue = { track -> repository.radioQueue(track) },
    )

    // Broadcasts playlist ids whose contents changed, so open detail screens
    // can refresh instead of showing stale rows after an add/remove.
    val playlistChanges = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val playlistTrackRemovals = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 16)
    val historySync = HistorySync(player, repository, settings) { ytLibrary.notePlayed() }
    val listenTogether by lazy { ListenTogetherManager(player, settings) }
    val audioEngine by lazy { AudioEngineController(appContext) }
}

class MeoifyApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        DownloadNotifications.createChannels(this)
        BackupNotifications.createChannel(this)
        clearStaleCache()
        container = AppContainer(this)
        // Pre-warm the Home feed immediately off the main thread so startup is instant.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { container.repository.home() }
        }
        startAutoBackupSchedule()
    }

    private fun startAutoBackupSchedule() {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val initial = container.settings.current()
            BackupScheduler.scheduleLocal(this@MeoifyApplication, initial.localBackupFrequency)
            BackupScheduler.scheduleGist(this@MeoifyApplication, initial.gistBackupFrequency)
            BackupScheduler.runAutoBackupIfDue(this@MeoifyApplication)
        }
    }

    /**
     * Opening the app starts with a clean cache, so stale artwork and leftover
     * temporary files never build up between sessions. This runs off the main
     * thread and stays silent: the artwork cache is recreated as covers load.
     */
    private fun clearStaleCache() {
        val root = cacheDir
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                root.listFiles()?.forEach { entry ->
                    if (entry.name == "download-export" && ::container.isInitialized && container.downloadManager.isRunning()) {
                        return@forEach
                    }
                    runCatching {
                        if (entry.isDirectory) entry.deleteRecursively() else entry.delete()
                    }
                }
                File(root, "download-export").mkdirs()
            }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val artworkDir = File(context.cacheDir, ARTWORK_CACHE_DIR)
        // Keep decoded artwork on disk across launches so previously seen
        // covers load instantaneously.
        return ImageLoader.Builder(context)
            .diskCache {
                DiskCache.Builder()
                    .directory(artworkDir)
                    .maxSizeBytes(80L * 1024 * 1024)
                    .build()
            }
            .crossfade(false)
            .build()
    }

    private companion object {
        const val ARTWORK_CACHE_DIR = "artwork"
    }
}
