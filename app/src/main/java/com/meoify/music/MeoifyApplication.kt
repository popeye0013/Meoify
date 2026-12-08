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
    )

    // Broadcasts playlist ids whose contents changed, so open detail screens
    // can refresh instead of showing stale rows after an add/remove.
    val playlistChanges = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val historySync = HistorySync(player, repository, settings) { ytLibrary.notePlayed() }
    val listenTogether = ListenTogetherManager(player, settings)
    val audioEngine = AudioEngineController(appContext)
}

class MeoifyApplication : Application(), SingletonImageLoader.Factory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        DownloadNotifications.createChannels(this)
        clearStaleCache()
        container = AppContainer(this)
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
                    // Coil owns the artwork directory. It is cleared separately
                    // before the image loader opens its disk cache, which avoids
                    // deleting files out from under a live cache.
                    if (entry.name == ARTWORK_CACHE_DIR) return@forEach
                    runCatching {
                        if (entry.isDirectory) entry.deleteRecursively() else entry.delete()
                    }
                }
            }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val artworkDir = File(context.cacheDir, ARTWORK_CACHE_DIR)
        // Clear the previous artwork before Coil opens this directory. The app
        // asks for a fresh cache on every launch, and deleting it here keeps the
        // image loader from touching files that are already being removed.
        runCatching { artworkDir.deleteRecursively() }
        // Keep decoded artwork on disk so a cover seen once never has to be
        // downloaded again during this session.
        return ImageLoader.Builder(context)
            .diskCache {
                DiskCache.Builder()
                    .directory(artworkDir)
                    .maxSizeBytes(80L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    private companion object {
        const val ARTWORK_CACHE_DIR = "artwork"
    }
}
