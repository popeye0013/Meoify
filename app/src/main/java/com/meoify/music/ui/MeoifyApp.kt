package com.meoify.music.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meoify.music.AppContainer
import com.meoify.music.data.model.AppSettings
import com.meoify.music.data.model.LibraryData
import com.meoify.music.data.model.MediaKind
import com.meoify.music.data.model.PlaylistEdit
import com.meoify.music.data.model.Track
import com.meoify.music.data.model.UiState
import com.meoify.music.data.model.extractPlaylistOwner
import com.meoify.music.download.DownloadService
import com.meoify.music.playback.PlayerUiState
import com.meoify.music.ui.navigation.AppActions
import com.meoify.music.ui.navigation.Destination
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalDownloads
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.navigation.LocalPlayerState
import com.meoify.music.ui.navigation.LocalSignedIn
import com.meoify.music.ui.navigation.LocalYtLikedCount
import com.meoify.music.ui.navigation.LocalYtLoading
import com.meoify.music.ui.navigation.LocalYtPlaylists
import com.meoify.music.ui.theme.MeoifyTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class Tab { Home, Search, Library, Stats }

private object NoOpHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

@Composable
fun MeoifyApp(
    container: AppContainer,
    initialLink: String? = null,
    onLinkConsumed: () -> Unit = {},
) {
    val library by container.library.library.collectAsStateWithLifecycle(initialValue = LibraryData())
    val playerState by container.player.state.collectAsStateWithLifecycle(initialValue = PlayerUiState())
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val ytState by container.ytLibrary.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val appContext = LocalContext.current.applicationContext

    val snackbarHostState = androidx.compose.material3.SnackbarHostState()
    var snackbarDismissJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun showTimedSnackbar(message: String, durationMs: Long = 5_000L) {
        snackbarDismissJob?.cancel()
        snackbarHostState.currentSnackbarData?.dismiss()
        val showJob = scope.launch {
            snackbarHostState.showSnackbar(
                message = message,
                duration = androidx.compose.material3.SnackbarDuration.Indefinite,
            )
        }
        snackbarDismissJob = scope.launch {
            kotlinx.coroutines.delay(durationMs)
            snackbarHostState.currentSnackbarData?.dismiss()
            showJob.cancel()
        }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Downloads still work if the person declines; progress stays in-app. */ }

    fun askForDownloadNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) {
        container.downloadManager.events.collect { message ->
            showTimedSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        com.meoify.music.data.PlaylistImportService.events.collect { message ->
            showTimedSnackbar(message)
        }
    }

    LaunchedEffect(settings.ytCookies) {
        container.repository.applyCookies(settings.ytCookies)
        if (settings.ytCookies != null) {
            container.ytLibrary.ensureLoaded()
        } else {
            container.ytLibrary.reset()
        }
    }

    LaunchedEffect(Unit) {
        container.player.events.collect { event ->
            showTimedSnackbar(
                when (event) {
                    is com.meoify.music.playback.PlaybackEvent.Message -> event.text
                    is com.meoify.music.playback.PlaybackEvent.Failure -> event.text
                },
            )
        }
    }

    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    val detailStack = remember { mutableStateListOf<Destination>() }
    var showPlayer by remember { mutableStateOf(false) }
    var pendingSearch by remember { mutableStateOf<String?>(null) }
    var trackMenuTrack by remember { mutableStateOf<Track?>(null) }
    var trackMenuPlaylistId by remember { mutableStateOf<String?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<Track?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var settingsOpen by remember { mutableStateOf(false) }
    var libraryDownloadsSignal by remember { mutableIntStateOf(0) }
    // Download screens opened from Settings should return there on back.
    var returnToSettingsFromDownloads by remember { mutableStateOf(false) }

    fun openDetail(destination: Destination) {
        returnToSettingsFromDownloads = false
        detailStack.add(destination)
    }

    fun openDownloadDestination(destination: Destination) {
        // Keep the return flag when navigating Downloads -> Download queue.
        if (settingsOpen) returnToSettingsFromDownloads = true
        settingsOpen = false
        detailStack.add(destination)
    }

    // Open music.youtube.com links that Android hands to Meoify. Playlists go
    // straight to their page, ?q= links start a search, and plain song links
    // fall back to a hint since Meoify needs a catalogue match first.
    LaunchedEffect(initialLink) {
        val link = initialLink ?: return@LaunchedEffect
        val uri = runCatching { android.net.Uri.parse(link) }.getOrNull()
        val host = uri?.host.orEmpty()
        if (host.endsWith("music.youtube.com")) {
            val listId = uri?.getQueryParameter("list")
            val query = uri?.getQueryParameter("q")
            val videoId = uri?.getQueryParameter("v")
            when {
                !listId.isNullOrBlank() -> {
                    settingsOpen = false
                    detailStack.clear()
                    detailStack.add(Destination.Playlist(listId))
                }

                !query.isNullOrBlank() -> {
                    settingsOpen = false
                    detailStack.clear()
                    tab = Tab.Search
                    pendingSearch = query
                }

                !videoId.isNullOrBlank() -> {
                    settingsOpen = false
                    detailStack.clear()
                    tab = Tab.Search
                    pendingSearch = null
                    showTimedSnackbar(
                        "Song links aren't supported yet — search for it in Meoify.",
                    )
                }
            }
        }
        onLinkConsumed()
    }

    val actions = remember(container, library, playerState) {
        AppActions(
            playTracks = { tracks, index, source ->
                container.player.playTracks(tracks, index, source)
                if (tracks.isNotEmpty()) {
                    container.library.addRecent(tracks.getOrNull(index) ?: tracks.first())
                }
            },
            playFromSearch = { seed, _ ->
                // Start the song right away; PlayerConnection's dynamic queue
                // appends related tracks automatically when enabled.
                container.player.playTracks(listOf(seed), 0, "Search")
                container.library.addRecent(seed)
            },
            playShuffled = { tracks, source ->
                if (tracks.isNotEmpty()) {
                    container.player.playTracks(tracks.shuffled(), 0, source)
                    container.library.addRecent(tracks.first())
                }
            },
            playNext = { track -> container.player.playNext(track) },
            addToQueue = { track -> container.player.addToQueue(track) },
            playNextTracks = { tracks ->
                if (tracks.isNotEmpty()) container.player.addTracksToQueue(tracks, playNext = true)
            },
            addTracksToQueue = { tracks ->
                if (tracks.isNotEmpty()) container.player.addTracksToQueue(tracks)
            },
            moveQueueItem = { from, to -> container.player.moveQueueItem(from, to) },
            playNextInQueue = { index -> container.player.playNextInQueue(index) },
            removeFromQueue = { index -> container.player.removeFromQueue(index) },
            clearQueue = { container.player.clearQueue() },
            clearUpcoming = { container.player.clearUpcoming() },
            toggleLike = { track ->
                val wasLiked = library.liked.any { it.id == track.id }
                val newLiked = !wasLiked
                if (!newLiked) {
                    container.repository.removeTrackFromCachedPlaylist("LM", track.id)
                    container.repository.removeTrackFromCachedPlaylist("VLLM", track.id)
                    container.playlistTrackRemovals.tryEmit("liked" to track.id)
                    container.playlistTrackRemovals.tryEmit("LM" to track.id)
                    container.playlistTrackRemovals.tryEmit("VLLM" to track.id)
                }
                if (container.repository.signedIn) {
                    scope.launch {
                        val ok = container.ytLibrary.setLiked(track, newLiked)
                        if (!ok) {
                            showTimedSnackbar(
                                "Couldn't update Liked Music on YouTube Music",
                            )
                        } else {
                            container.playlistChanges.tryEmit("LM")
                            container.playlistChanges.tryEmit("VLLM")
                            container.playlistChanges.tryEmit("liked")
                            container.downloadManager.onLikeChanged(track, newLiked)
                        }
                    }
                } else {
                    container.library.toggleLike(track)
                    container.playlistChanges.tryEmit("liked")
                    container.downloadManager.onLikeChanged(track, newLiked)
                }
            },
            togglePlayPause = { container.player.togglePlayPause() },
            reloadCurrent = { container.player.reloadCurrent() },
            pause = { container.player.pause() },
            sleepTimer = { option -> container.player.setSleepTimer(option) },
            skipNext = { container.player.skipNext() },
            skipPrevious = { container.player.skipPrevious() },
            toggleShuffle = { container.player.toggleShuffle() },
            cycleRepeat = { container.player.cycleRepeat() },
            seekTo = { pos -> container.player.seekTo(pos) },
            openTrackMenu = { track, playlistId ->
                trackMenuTrack = track
                trackMenuPlaylistId = playlistId
            },
            openAlbum = { id -> if (id != null) openDetail(Destination.Album(id)) },
            openArtist = { id -> if (id != null) openDetail(Destination.Artist(id)) },
            openPlaylist = { id -> openDetail(Destination.Playlist(id)) },
            openLiked = { openDetail(Destination.Liked) },
            openLocalPlaylist = { id -> openDetail(Destination.LocalPlaylist(id)) },
            openBrowse = { browseId, params, title, subtitle ->
                openDetail(Destination.Browse(browseId, params, title, subtitle))
            },
            openProfile = {
                returnToSettingsFromDownloads = false
                settingsOpen = true
            },
            openLibrary = {
                returnToSettingsFromDownloads = false
                detailStack.clear()
                tab = Tab.Library
            },
            openLibraryDownloads = {
                returnToSettingsFromDownloads = false
                settingsOpen = false
                detailStack.clear()
                tab = Tab.Library
                libraryDownloadsSignal++
            },
            openSettings = {
                returnToSettingsFromDownloads = false
                settingsOpen = true
            },
            openEqualizer = {
                openDownloadDestination(Destination.Equalizer)
            },
            search = { query ->
                returnToSettingsFromDownloads = false
                settingsOpen = false
                detailStack.clear()
                tab = Tab.Search
                pendingSearch = query
            },
            showSnackbar = { message -> showTimedSnackbar(message) },
            openPlayer = { showPlayer = true },
            isLiked = { id -> library.liked.any { it.id == id } },
            addToPlaylist = { id, track ->
                if (container.repository.signedIn && !id.startsWith("local_")) {
                    scope.launch {
                        val ok = container.ytLibrary.addToPlaylist(id, track)
                        if (!ok) showTimedSnackbar("Couldn't add to that playlist")
                    }
                } else {
                    container.library.addToPlaylist(id, track)
                }
            },
            removeFromPlaylist = { id, track ->
                val isLikedTarget = id == "liked" || id.removePrefix("VL") == "LM"
                if (isLikedTarget) {
                    container.repository.removeTrackFromCachedPlaylist("LM", track.id)
                    container.repository.removeTrackFromCachedPlaylist("VLLM", track.id)
                    container.playlistTrackRemovals.tryEmit("liked" to track.id)
                    container.playlistTrackRemovals.tryEmit("LM" to track.id)
                    container.playlistTrackRemovals.tryEmit("VLLM" to track.id)
                    if (container.repository.signedIn) {
                        scope.launch {
                            val ok = container.ytLibrary.setLiked(track, false)
                            if (ok) {
                                container.playlistChanges.tryEmit("LM")
                                container.playlistChanges.tryEmit("VLLM")
                                container.playlistChanges.tryEmit("liked")
                                container.downloadManager.onLikeChanged(track, false)
                                showTimedSnackbar("Removed from Liked Music")
                            } else {
                                showTimedSnackbar("Couldn't remove from Liked Music on YouTube Music")
                                container.playlistChanges.tryEmit("LM")
                            }
                        }
                    } else {
                        container.library.toggleLike(track)
                        container.playlistChanges.tryEmit("liked")
                        container.downloadManager.onLikeChanged(track, false)
                        showTimedSnackbar("Removed from Liked Songs")
                    }
                } else {
                    container.repository.removeTrackFromCachedPlaylist(id, track.id)
                    container.playlistTrackRemovals.tryEmit(id to track.id)
                    if (id.startsWith("local_")) {
                        container.library.removeFromPlaylist(id, track.id)
                        container.playlistChanges.tryEmit(id)
                        showTimedSnackbar("Removed from playlist")
                    } else {
                        scope.launch {
                            showTimedSnackbar("Removed from playlist")
                            val (ok, _) = container.repository.removeSongFromPlaylist(
                                id,
                                track.id,
                                track.setVideoId,
                            )
                            if (ok) {
                                container.playlistChanges.tryEmit(id)
                                container.ytLibrary.refresh()
                            } else {
                                showTimedSnackbar("Couldn't remove from YouTube Music playlist")
                                container.playlistChanges.tryEmit(id)
                            }
                        }
                    }
                }
            },
            createPlaylist = { name ->
                if (container.repository.signedIn) {
                    scope.launch {
                        val id = container.ytLibrary.createPlaylist(name)
                        showTimedSnackbar(
                            if (id != null) {
                                "Playlist created on YouTube Music"
                            } else {
                                "Couldn't create playlist"
                            },
                        )
                    }
                } else {
                    container.library.createPlaylist(name)
                    showTimedSnackbar("Playlist created")
                }
            },
            createPlaylistWithTrack = { name, track ->
                if (container.repository.signedIn) {
                    scope.launch {
                        val id = container.ytLibrary.createPlaylist(name, listOf(track))
                        showTimedSnackbar(
                            if (id != null) {
                                "Added to “$name” on YouTube Music"
                            } else {
                                "Couldn't create playlist"
                            },
                        )
                    }
                } else {
                    val id = container.library.createPlaylist(name)
                    container.library.addToPlaylist(id, track)
                }
            },
            savePlaylist = { name, tracks ->
                if (container.repository.signedIn) {
                    scope.launch {
                        val id = container.ytLibrary.createPlaylist(name, tracks)
                        showTimedSnackbar(
                            if (id != null) {
                                "Saved to YouTube Music"
                            } else {
                                "Couldn't save playlist"
                            },
                        )
                    }
                } else {
                    container.library.savePlaylist(name, tracks)
                    showTimedSnackbar("Saved to library")
                }
            },
            toggleSavePlaylist = { page ->
                val bare = page.id.removePrefix("VL")
                if (container.repository.signedIn) {
                    val currentYt = container.ytLibrary.state.value
                    val wasSaved = currentYt.playlists.any { it.id.removePrefix("VL") == bare }
                    scope.launch {
                        val ok = container.ytLibrary.setPlaylistSaved(page, saved = !wasSaved)
                        showTimedSnackbar(
                            when {
                                ok && !wasSaved -> "Saved to library"
                                ok && wasSaved -> "Removed from library"
                                else -> "Couldn't update library"
                            },
                        )
                    }
                } else {
                    val existing = library.playlists.firstOrNull {
                        it.sourceId == bare ||
                            (it.sourceId == null && !it.creator.isNullOrBlank() && it.name.equals(page.title, ignoreCase = true))
                    }
                    if (existing != null) {
                        container.library.deletePlaylist(existing.id)
                        showTimedSnackbar("Removed from library")
                    } else {
                        container.library.savePlaylist(
                            name = page.title,
                            tracks = page.tracks,
                            coverUrl = page.thumbnailUrl,
                            isMix = page.kind == MediaKind.MIX,
                            creator = extractPlaylistOwner(page.subtitle),
                            sourceId = bare,
                        )
                        showTimedSnackbar("Saved to library")
                    }
                }
            },
            deletePlaylist = { id ->
                if (container.repository.signedIn && !id.startsWith("local_")) {
                    scope.launch {
                        val ok = container.ytLibrary.deletePlaylist(id)
                        showTimedSnackbar(
                            if (ok) "Playlist deleted" else "Couldn't delete playlist",
                        )
                    }
                } else {
                    container.library.deletePlaylist(id)
                }
            },
            renamePlaylist = { id, name ->
                if (container.repository.signedIn && !id.startsWith("local_")) {
                    scope.launch {
                        val ok = container.ytLibrary.renamePlaylist(id, name)
                        if (!ok) showTimedSnackbar("Couldn't rename playlist")
                    }
                } else {
                    container.library.renamePlaylist(id, name)
                }
            },
            editPlaylist = { id, edit ->
                if (edit.artworkUri != null) {
                    container.library.setPlaylistCover(id, edit.artworkUri)
                }
                if (container.repository.signedIn && !id.startsWith("local_")) {
                    scope.launch {
                        val ok = container.ytLibrary.editPlaylist(
                            id = id,
                            title = edit.title,
                            description = edit.description,
                            privacy = edit.privacy,
                            comments = edit.comments,
                            coverPath = edit.artworkUri,
                        )
                        showTimedSnackbar(
                            if (ok) "Playlist updated" else "Couldn't update playlist",
                        )
                    }
                } else {
                    container.library.renamePlaylist(id, edit.title)
                    if (edit.artworkUri != null) {
                        container.library.setPlaylistArtwork(id, edit.artworkUri)
                    }
                    showTimedSnackbar("Playlist updated")
                }
            },
            clearRecentSearches = { container.library.clearRecentSearches() },
            removeRecentSearch = { container.library.removeRecentSearch(it) },
            clearRecent = {
                container.library.clearRecent()
                container.library.clearListeningHistory()
                container.player.resetListeningSession()
            },
            toggleDownload = { track ->
                askForDownloadNotifications()
                DownloadService.start(appContext)
                container.downloadManager.toggle(track)
            },
            downloadTracks = { tracks, source, playlistId ->
                askForDownloadNotifications()
                DownloadService.start(appContext)
                container.downloadManager.downloadAll(tracks, source, playlistId)
            },
            isDownloaded = { id -> container.downloadManager.downloads.value.any { it.track.id == id } },
            removeDownloaded = { id -> container.downloadManager.removeById(id) },
            clearDownloads = { container.downloadManager.clearAll() },
            openDownloads = { openDownloadDestination(Destination.Downloads) },
            openDownloadQueue = { openDownloadDestination(Destination.DownloadQueue) },
            trackPlaylistDownloads = { id, name, tracks ->
                askForDownloadNotifications()
                container.downloadManager.trackPlaylist(id, name, tracks)
            },
            untrackPlaylistDownloads = { id -> container.downloadManager.untrackPlaylist(id) },
        )
    }

    val platformHaptics = LocalHapticFeedback.current
    val rootView = LocalView.current
    LaunchedEffect(settings.hapticsEnabled, rootView) {
        rootView.isHapticFeedbackEnabled = settings.hapticsEnabled
        rootView.rootView?.isHapticFeedbackEnabled = settings.hapticsEnabled
    }
    val appHaptics = remember(settings.hapticsEnabled, platformHaptics) {
        if (settings.hapticsEnabled) platformHaptics else NoOpHapticFeedback
    }
    CompositionLocalProvider(
        LocalAppActions provides actions,
        LocalLibrary provides library,
        LocalDownloads provides container.downloadManager.downloads,
        LocalPlayerState provides playerState,
        LocalYtPlaylists provides ytState.playlists.map { card ->
            val customCover = library.playlistCovers[card.id.removePrefix("VL")]
            if (customCover != null) card.copy(thumbnailUrl = customCover) else card
        },
        LocalYtLoading provides ytState.loading,
        LocalYtLikedCount provides ytState.likedCount,
        LocalSignedIn provides (settings.ytCookies != null),
        com.meoify.music.ui.navigation.LocalSettings provides settings,
        LocalHapticFeedback provides appHaptics,
    ) {
        MeoifyTheme(settings = settings) {
        MeoifyScaffold(
            tab = tab,
            onTabChange = { tab = it },
            detailStack = detailStack,
            showPlayer = showPlayer,
            onShowPlayerChange = { showPlayer = it },
            pendingSearch = pendingSearch,
            onConsumedPending = { pendingSearch = null },
            trackMenuTrack = trackMenuTrack,
            trackMenuPlaylistId = trackMenuPlaylistId,
            onTrackMenuDismiss = {
                trackMenuTrack = null
                trackMenuPlaylistId = null
            },
            addToPlaylistTrack = addToPlaylistTrack,
            onAddToPlaylistDismiss = { addToPlaylistTrack = null },
            onAddToPlaylist = { addToPlaylistTrack = it },
            showCreatePlaylist = showCreatePlaylist,
            onShowCreatePlaylist = { showCreatePlaylist = it },
            newPlaylistName = newPlaylistName,
            onNewPlaylistNameChange = { newPlaylistName = it },
            settingsOpen = settingsOpen,
            libraryDownloadsSignal = libraryDownloadsSignal,
            onConsumedLibraryDownloadsSignal = { libraryDownloadsSignal = 0 },
            onSettingsOpenChange = { open ->
                settingsOpen = open
                if (!open) returnToSettingsFromDownloads = false
            },
            onDetailDismissed = { destination ->
                if (
                    destination is Destination.Downloads ||
                    destination is Destination.DownloadQueue ||
                    destination is Destination.Equalizer
                ) {
                    if (returnToSettingsFromDownloads) settingsOpen = true
                    returnToSettingsFromDownloads = false
                }
            },
            snackbarHostState = snackbarHostState,
        )
        }
    }
}
