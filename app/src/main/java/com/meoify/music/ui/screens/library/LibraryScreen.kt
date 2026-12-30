package com.meoify.music.ui.screens.library

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.meoify.music.MeoifyApplication
import com.meoify.music.data.model.LocalPlaylist
import com.meoify.music.data.model.MediaCard as MediaCardModel
import com.meoify.music.data.model.MediaKind
import com.meoify.music.data.model.Track
import com.meoify.music.data.model.extractPlaylistOwner
import com.meoify.music.ui.components.ArtworkImage
import com.meoify.music.ui.components.MediaCard
import com.meoify.music.ui.components.PlaylistListCard
import com.meoify.music.ui.components.SectionHeader
import com.meoify.music.ui.components.ShimmerBox
import com.meoify.music.ui.components.TrackCard
import com.meoify.music.ui.components.TrackRow
import com.meoify.music.ui.components.connectedGridItemShape
import com.meoify.music.ui.components.connectedHorizontalItemShape
import com.meoify.music.ui.components.connectedVerticalItemShape
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalBottomContentInset
import com.meoify.music.ui.navigation.LocalDownloads
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.navigation.LocalPlayerState
import com.meoify.music.ui.navigation.LocalSignedIn
import com.meoify.music.ui.navigation.LocalYtLoading
import com.meoify.music.ui.navigation.LocalYtPlaylists
import com.meoify.music.ui.theme.ArtworkColorCache

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onShowCreatePlaylist: (Boolean) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    selectDownloadsSignal: Int = 0,
    onConsumedDownloadsSignal: () -> Unit = {},
) {
    val library = LocalLibrary.current
    val downloads by LocalDownloads.current.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val context = LocalContext.current
    val app = context.applicationContext as MeoifyApplication
    val settings by app.container.settings.settings.collectAsStateWithLifecycle()
    val downloadPrefs by app.container.downloadManager.preferences.collectAsStateWithLifecycle()
    val ytPlaylists = LocalYtPlaylists.current
    val ytLibraryState by app.container.ytLibrary.state.collectAsStateWithLifecycle()
    val ytLikedCount = com.meoify.music.ui.navigation.LocalYtLikedCount.current
    val ytLoading = LocalYtLoading.current
    val signedIn = LocalSignedIn.current
    val liveTrackCounts by app.container.repository.playlistTrackCounts.collectAsStateWithLifecycle()
    val currentTrackId = LocalPlayerState.current.track?.id
    val defaultOwnerName = remember(signedIn, settings.accountName, settings.localProfileName) {
        if (signedIn) {
            settings.accountName?.takeIf { it.isNotBlank() } ?: "Meoify"
        } else {
            settings.localProfileName?.takeIf { it.isNotBlank() } ?: "You"
        }
    }
    val likedArtists = remember(library.liked) {
        library.liked
            .mapNotNull { it.artist.trim().takeIf { name -> name.isNotBlank() } }
            .groupBy { it.lowercase() }
            .entries
            .sortedByDescending { it.value.size }
            .take(8)
            .map { it.value.first() }
    }
    val moodOptions = listOf("Chill", "Party", "Throwback", "Focus", "Romantic", "Workout")

    // Sorting applies to both YouTube Music and local playlists.
    var librarySearchOpen by rememberSaveable { mutableStateOf(false) }
    var libraryQuery by rememberSaveable { mutableStateOf("") }
    val query = libraryQuery.trim()
    val sortMode = runCatching { LibrarySort.valueOf(settings.librarySort) }
        .getOrDefault(LibrarySort.NAME)
    var showSortSheet by remember { mutableStateOf(false) }
    val filteredPlaylists = remember(
        ytPlaylists,
        sortMode,
        query,
        liveTrackCounts,
        ytLikedCount,
        library.liked.size,
        defaultOwnerName,
    ) {
        val enriched = ytPlaylists.map { card ->
            val bareId = card.id.removePrefix("VL")
            val subtitle = if (bareId == "LM") {
                "Auto playlist"
            } else {
                val exactCount = liveTrackCounts[bareId]
                val owner = extractSubtitleOwner(card.subtitle) ?: defaultOwnerName
                val count = exactCount ?: songCountOrNull(card.subtitle)
                val typeLabel = if (card.kind == MediaKind.MIX || bareId.startsWith("RD")) {
                    "Mix"
                } else {
                    "Playlist"
                }
                formatLibrarySubtitle(
                    typeLabel = typeLabel,
                    username = owner,
                    trackCount = count,
                )
            }
            card.copy(subtitle = subtitle)
        }
        sortCards(enriched, sortMode)
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
    }
    val sortedLocalPlaylists = remember(library.playlists, sortMode, query) {
        sortLocalPlaylists(library.playlists, sortMode)
            .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
    }
    val trackedPlaylists by app.container.downloadManager.trackedPlaylists.collectAsStateWithLifecycle()
    val downloadedPlaylistIds = remember(trackedPlaylists, downloads, library.playlists) {
        val trackedIds = trackedPlaylists.map { it.id }.toSet()
        val downloadedTrackIds = downloads.map { it.track.id }.toSet()
        val localDownloadedIds = library.playlists
            .filter { it.tracks.isNotEmpty() && it.tracks.all { t -> t.id in downloadedTrackIds } }
            .map { it.id }
        trackedIds + localDownloadedIds
    }
    val filteredLiked = remember(signedIn, ytLibraryState.songs, library.liked, query, sortMode) {
        val source = if (signedIn && ytLibraryState.songs.isNotEmpty()) {
            (ytLibraryState.songs + library.liked).distinctBy { it.id }
        } else {
            library.liked
        }
        val matching = if (query.isBlank()) source
        else source.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true)
        }
        sortTracks(matching, sortMode)
    }
    val filteredRecent = remember(library.recent, query) {
        if (query.isBlank()) library.recent
        else library.recent.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true)
        }
    }
    val filteredAlbums = remember(
        signedIn,
        ytLibraryState.albums,
        liveTrackCounts,
        query,
        sortMode,
    ) {
        val savedAlbums = if (signedIn) {
            ytLibraryState.albums.map { card ->
                val artist = extractSubtitleOwner(card.subtitle)
                val count = liveTrackCounts[card.id] ?: songCountOrNull(card.subtitle)
                card.copy(
                    subtitle = formatLibrarySubtitle(
                        typeLabel = "Album",
                        username = artist,
                        trackCount = count,
                    ),
                )
            }
        } else {
            emptyList()
        }
        val queried = if (query.isBlank()) savedAlbums else savedAlbums.filter {
            it.title.contains(query, ignoreCase = true) ||
                (it.subtitle?.contains(query, ignoreCase = true) == true)
        }
        sortCards(queried, sortMode)
    }
    val filteredArtists = remember(signedIn, ytLibraryState.artists, library.liked, library.recent, query, sortMode) {
        val ytArtists = if (signedIn) ytLibraryState.artists else emptyList()
        val trackArtists = (library.liked + library.recent)
            .mapNotNull { track ->
                val id = track.artistId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val name = track.artist.trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
                MediaCardModel(
                    id = id,
                    kind = MediaKind.ARTIST,
                    title = name,
                    subtitle = "Artist",
                    thumbnailUrl = com.meoify.music.data.remote.Artwork.songArt(track.thumbnailUrl)
                        ?: track.thumbnailUrl,
                    round = true,
                )
            }
        val combined = (ytArtists + trackArtists).distinctBy { it.id }
        val queried = if (query.isBlank()) combined else combined.filter {
            it.title.contains(query, ignoreCase = true)
        }
        sortCards(queried, sortMode)
    }
    val filteredDownloads = remember(downloads, query, sortMode) {
        val matching = downloads.filter { entry ->
            query.isBlank() ||
                entry.track.title.contains(query, ignoreCase = true) ||
                entry.track.artist.contains(query, ignoreCase = true)
        }
        when (sortMode) {
            LibrarySort.NAME -> matching.sortedBy { it.track.title.trim().lowercase() }
            LibrarySort.RECENT -> matching.sortedByDescending { it.downloadedAt }
            LibrarySort.SONGS -> matching.sortedByDescending { it.track.durationMs }
        }
    }

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPermission = granted
    }
    var deviceFiles by remember { mutableStateOf<List<Track>>(emptyList()) }
    var deviceFilesLoading by remember { mutableStateOf(false) }
    var deviceFilesRefreshKey by remember { mutableIntStateOf(0) }
    val filteredDeviceFiles = remember(deviceFiles, query, sortMode) {
        val matching = if (query.isBlank()) deviceFiles else deviceFiles.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                (it.album?.contains(query, ignoreCase = true) == true)
        }
        sortTracks(matching, sortMode)
    }

    var filterName by rememberSaveable { mutableStateOf(LibraryFilter.All.name) }
    var switchedFromOffline by rememberSaveable { mutableStateOf(false) }
    var deviceOnline by remember { mutableStateOf(true) }
    androidx.compose.runtime.DisposableEffect(context) {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        fun checkOnline(): Boolean {
            val net = cm?.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        deviceOnline = checkOnline()
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                deviceOnline = true
            }

            override fun onLost(network: android.net.Network) {
                deviceOnline = checkOnline()
            }
        }
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(callback) } }
    }
    LaunchedEffect(selectDownloadsSignal) {
        if (selectDownloadsSignal > 0) {
            filterName = LibraryFilter.Downloads.name
            switchedFromOffline = true
            onConsumedDownloadsSignal()
        }
    }
    LaunchedEffect(settings.offlineMode, deviceOnline) {
        if (switchedFromOffline && !settings.offlineMode && deviceOnline) {
            filterName = LibraryFilter.All.name
            switchedFromOffline = false
        }
    }
    val rawFilter = runCatching { LibraryFilter.valueOf(filterName) }.getOrDefault(LibraryFilter.All)
    val filter = when {
        settings.offlineMode -> LibraryFilter.Downloads
        rawFilter == LibraryFilter.DeviceFiles && !downloadPrefs.showDeviceFiles -> LibraryFilter.All
        else -> rawFilter
    }
    // The layout lives in settings so it survives opening a playlist and
    // coming back to the Library tab.
    val gridView = settings.libraryGridView
    var menuTarget by remember { mutableStateOf<PlaylistTarget?>(null) }
    var renameTarget by remember { mutableStateOf<PlaylistTarget?>(null) }
    var deleteTarget by remember { mutableStateOf<PlaylistTarget?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var showCreateMenu by remember { mutableStateOf(false) }
    var showSmartMixPrompt by remember { mutableStateOf(false) }
    var smartMixMoods by remember { mutableStateOf(false) }
    var smartMixArtists by remember { mutableStateOf(false) }
    var selectedMoods by remember { mutableStateOf(moodOptions.toSet()) }
    var selectedArtists by remember { mutableStateOf(emptySet<String>()) }
    var generatingMixes by remember { mutableStateOf(false) }
    var showImportSourceSheet by remember { mutableStateOf(false) }
    var selectedImportSource by remember { mutableStateOf(ImportSource.SPOTIFY) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importUrlDraft by remember { mutableStateOf("") }
    var importTitleDraft by remember { mutableStateOf("") }
    var importFileName by remember { mutableStateOf<String?>(null) }
    var importingPlaylist by remember { mutableStateOf(false) }
    var importStatus by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(filter, hasAudioPermission, deviceFilesRefreshKey) {
        if (filter == LibraryFilter.DeviceFiles && hasAudioPermission) {
            deviceFilesLoading = true
            deviceFiles = withContext(Dispatchers.IO) { scanDeviceAudioFiles(context) }
            deviceFilesLoading = false
        }
    }

    LaunchedEffect(filterName) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.scrollToItem(0)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = LocalBottomContentInset.current),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (librarySearchOpen) {
                    OutlinedTextField(
                        value = libraryQuery,
                        onValueChange = { libraryQuery = it },
                        placeholder = { Text("Search in library") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Text(
                        text = "Your Library",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                }
                val searchContainer = if (librarySearchOpen) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
                val searchContent = if (librarySearchOpen) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                }
                Surface(
                    onClick = {
                        if (librarySearchOpen) {
                            librarySearchOpen = false
                            libraryQuery = ""
                        } else {
                            librarySearchOpen = true
                        }
                    },
                    shape = CircleShape,
                    color = searchContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (librarySearchOpen) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = if (librarySearchOpen) {
                                "Close library search"
                            } else {
                                "Search in library"
                            },
                            tint = searchContent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = { showCreateMenu = true },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Create or import playlist",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        stickyHeader {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                val visibleFilters = if (settings.offlineMode) {
                    listOf(LibraryFilter.Downloads)
                } else {
                    LibraryFilter.entries.filter {
                        it != LibraryFilter.DeviceFiles || downloadPrefs.showDeviceFiles
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(visibleFilters, key = { _, it -> it.name }) { idx, f ->
                        com.meoify.music.ui.components.PillChip(
                            label = when (f) {
                                LibraryFilter.All -> "All"
                                LibraryFilter.Playlists -> "Playlists"
                                LibraryFilter.Songs -> "Tracks"
                                LibraryFilter.Albums -> "Albums"
                                LibraryFilter.Artists -> "Artists"
                                LibraryFilter.DeviceFiles -> "Device files"
                                LibraryFilter.Downloads -> "Downloads"
                            },
                            selected = filter == f,
                            shape = connectedHorizontalItemShape(
                                index = idx,
                                count = visibleFilters.size,
                                outer = 20.dp,
                                inner = 6.dp,
                            ),
                            onClick = {
                                filterName = f.name
                                switchedFromOffline = false
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { showSortSheet = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "Sort library",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Sort: ${sortMode.label}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    val showRefresh = signedIn || filter == LibraryFilter.DeviceFiles
                    val iconCount = if (showRefresh) 2 else 1
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showRefresh) {
                            Surface(
                                onClick = {
                                    if (filter == LibraryFilter.DeviceFiles) {
                                        deviceFilesRefreshKey++
                                    } else {
                                        app.container.ytLibrary.refresh()
                                    }
                                },
                                shape = connectedHorizontalItemShape(0, iconCount, outer = 20.dp, inner = 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val refreshing = ytLoading || deviceFilesLoading
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = if (refreshing) "Refreshing library" else "Refresh library",
                                        tint = if (refreshing) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = { app.container.settings.setLibraryGridView(!gridView) },
                            shape = connectedHorizontalItemShape(
                                iconCount - 1,
                                iconCount,
                                outer = 20.dp,
                                inner = 6.dp,
                            ),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (gridView) Icons.Filled.ViewList else Icons.Filled.GridView,
                                    contentDescription = if (gridView) "Show as list" else "Show as grid",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
            }
        }

        when (filter) {
            LibraryFilter.All -> {
                if (!signedIn) {
                    item {
                        LikedSongsRow(
                            count = library.liked.size,
                            onClick = actions.openLiked,
                        )
                    }
                }

                val allPlaylists = if (signedIn) {
                    filteredPlaylists
                } else {
                    sortedLocalPlaylists.map { it.toCard(defaultOwnerName) }
                }
                val combinedCards = sortCards(allPlaylists + filteredAlbums, sortMode)

                if (signedIn && combinedCards.isEmpty() && ytLoading) {
                    items(3) { YtPlaylistSkeleton() }
                } else if (combinedCards.isEmpty()) {
                    item {
                        EmptyLibrary(
                            title = if (query.isBlank()) "Your library is empty" else "Nothing matches “$query”",
                            message = if (query.isBlank()) {
                                "Playlists and albums you save appear here."
                            } else {
                                "Try a different name."
                            },
                            action = if (query.isBlank()) "New playlist" else null,
                            onAction = { if (query.isBlank()) onShowCreatePlaylist(true) },
                        )
                    }
                } else if (gridView) {
                    val rows = combinedCards.chunked(2)
                    itemsIndexed(
                        items = rows,
                        key = { _, row -> "all_grid_" + row.joinToString("|") { "${it.kind}_${it.id}" } },
                    ) { rowIdx, row ->
                        PlaylistGridRow(
                            row = row,
                            rowIdx = rowIdx,
                            totalRows = rows.size,
                            selectedIds = emptySet(),
                            downloadedIds = downloadedPlaylistIds,
                            onOpen = { card ->
                                when {
                                    card.kind == MediaKind.ALBUM -> actions.openAlbum(card.id)
                                    signedIn -> actions.openPlaylist(card.id)
                                    else -> actions.openLocalPlaylist(card.id)
                                }
                            },
                            onLongPress = null,
                        )
                    }
                } else {
                    itemsIndexed(
                        items = combinedCards,
                        key = { _, it -> "all_list_${it.kind}_${it.id}" },
                    ) { idx, card ->
                        PlaylistListCard(
                            card = card,
                            selected = false,
                            downloaded = card.id in downloadedPlaylistIds,
                            shape = connectedVerticalItemShape(idx, combinedCards.size, outer = 18.dp, inner = 6.dp),
                            onClick = {
                                when {
                                    card.kind == MediaKind.ALBUM -> actions.openAlbum(card.id)
                                    signedIn -> actions.openPlaylist(card.id)
                                    else -> actions.openLocalPlaylist(card.id)
                                }
                            },
                            onLongClick = null,
                        )
                    }
                }
            }

            LibraryFilter.Playlists -> {
                if (!signedIn) {
                    item {
                        LikedSongsRow(
                            count = library.liked.size,
                            onClick = actions.openLiked,
                        )
                    }
                }

                if (signedIn) {
                    when {
                        filteredPlaylists.isEmpty() && ytLoading -> items(3) {
                            YtPlaylistSkeleton()
                        }

                        filteredPlaylists.isEmpty() -> item {
                            EmptyLibrary(
                                title = if (query.isBlank()) "No playlists on this account" else "No playlists match “$query”",
                                message = if (query.isBlank()) {
                                    "Playlists you create in Meoify are saved straight to your YouTube Music account."
                                } else {
                                    "Try a different name."
                                },
                                action = "New playlist",
                                onAction = { onShowCreatePlaylist(true) },
                            )
                        }

                        gridView -> run {
                            val playlistRows = filteredPlaylists.chunked(2)
                            itemsIndexed(
                                items = playlistRows,
                                key = { _, row -> "yt_" + row.joinToString("|") { it.id } },
                            ) { rowIdx, row ->
                                PlaylistGridRow(
                                    row = row,
                                    rowIdx = rowIdx,
                                    totalRows = playlistRows.size,
                                    selectedIds = emptySet(),
                                    downloadedIds = downloadedPlaylistIds,
                                    onOpen = { card -> actions.openPlaylist(card.id) },
                                    onLongPress = null,
                                )
                            }
                        }

                        else -> itemsIndexed(filteredPlaylists, key = { _, it -> it.id }) { idx, card ->
                            PlaylistListCard(
                                card = card,
                                selected = false,
                                downloaded = card.id in downloadedPlaylistIds,
                                shape = connectedVerticalItemShape(idx, filteredPlaylists.size, outer = 18.dp, inner = 6.dp),
                                onClick = { actions.openPlaylist(card.id) },
                                onLongClick = null,
                            )
                        }
                    }
                } else {
                    if (sortedLocalPlaylists.isEmpty()) {
                        item {
                            EmptyLibrary(
                                title = if (query.isBlank()) "Create your first playlist" else "No playlists match “$query”",
                                message = if (query.isBlank()) {
                                    "Collect the songs you love and keep them in one place."
                                } else {
                                    "Try a different name."
                                },
                                action = "New playlist",
                                onAction = { onShowCreatePlaylist(true) },
                            )
                        }
                    } else if (gridView) {
                        val localRows = sortedLocalPlaylists.chunked(2)
                        itemsIndexed(
                            items = localRows,
                            key = { _, row -> "local_" + row.joinToString("|") { it.id } },
                        ) { rowIdx, row ->
                            PlaylistGridRow(
                                row = row.map { it.toCard(defaultOwnerName) },
                                rowIdx = rowIdx,
                                totalRows = localRows.size,
                                selectedIds = emptySet(),
                                downloadedIds = downloadedPlaylistIds,
                                onOpen = { card -> actions.openLocalPlaylist(card.id) },
                                onLongPress = null,
                            )
                        }
                    } else {
                        itemsIndexed(sortedLocalPlaylists, key = { _, it -> it.id }) { idx, playlist ->
                            PlaylistListCard(
                                card = playlist.toCard(defaultOwnerName),
                                selected = false,
                                downloaded = playlist.id in downloadedPlaylistIds,
                                shape = connectedVerticalItemShape(idx, sortedLocalPlaylists.size, outer = 18.dp, inner = 6.dp),
                                onClick = { actions.openLocalPlaylist(playlist.id) },
                                onLongClick = null,
                            )
                        }
                    }
                }
            }

            LibraryFilter.Songs -> {
                if (filteredLiked.isEmpty()) {
                    item {
                        EmptyLibrary(
                            title = if (query.isBlank()) "No liked songs yet" else "No songs match “$query”",
                            message = if (query.isBlank()) {
                                "Tap the heart on any song to save it here."
                            } else {
                                "Try a different name or artist."
                            },
                            action = null,
                            onAction = {},
                        )
                    }
                } else if (gridView) {
                    val songRows = filteredLiked.chunked(2)
                    itemsIndexed(songRows, key = { rowIdx, row -> "song_${rowIdx}_${row.first().id}" }) { rowIdx, row ->
                        TrackGridRow(
                            row = row,
                            rowIdx = rowIdx,
                            totalRows = songRows.size,
                            onClick = { track ->
                                val idx = filteredLiked.indexOf(track).coerceAtLeast(0)
                                actions.playTracks(filteredLiked, idx, "Liked Songs")
                            },
                            onLongClick = { track -> actions.openTrackMenu(track, null) },
                        )
                    }
                } else {
                    itemsIndexed(filteredLiked, key = { idx, track -> "${track.id}_$idx" }) { idx, track ->
                        TrackCard(
                            track = track,
                            isCurrent = currentTrackId == track.id,
                            shape = connectedVerticalItemShape(idx, filteredLiked.size),
                            onClick = {
                                actions.playTracks(filteredLiked, idx, "Liked Songs")
                            },
                            onMoreClick = { actions.openTrackMenu(track, null) },
                        )
                    }
                }
            }

            LibraryFilter.Albums -> {
                if (signedIn && filteredAlbums.isEmpty() && ytLoading) {
                    items(3) { YtPlaylistSkeleton() }
                } else if (filteredAlbums.isEmpty()) {
                    item {
                        EmptyLibrary(
                            title = if (query.isBlank()) "No albums yet" else "No albums match “$query”",
                            message = if (query.isBlank()) {
                                "Saved albums from YouTube Music and albums from your songs appear here."
                            } else {
                                "Try a different name."
                            },
                            action = null,
                            onAction = {},
                        )
                    }
                } else if (gridView) {
                    val albumRows = filteredAlbums.chunked(2)
                    itemsIndexed(albumRows, key = { _, row -> "album_" + row.joinToString("|") { it.id } }) { rowIdx, row ->
                        PlaylistGridRow(
                            row = row,
                            rowIdx = rowIdx,
                            totalRows = albumRows.size,
                            selectedIds = emptySet(),
                            downloadedIds = emptySet(),
                            onOpen = { card -> actions.openAlbum(card.id) },
                            onLongPress = null,
                        )
                    }
                } else {
                    itemsIndexed(filteredAlbums, key = { _, it -> "album_${it.id}" }) { idx, card ->
                        PlaylistListCard(
                            card = card,
                            selected = false,
                            downloaded = false,
                            shape = connectedVerticalItemShape(idx, filteredAlbums.size, outer = 18.dp, inner = 6.dp),
                            onClick = { actions.openAlbum(card.id) },
                            onLongClick = null,
                        )
                    }
                }
            }

            LibraryFilter.Artists -> {
                if (signedIn && filteredArtists.isEmpty() && ytLoading) {
                    items(3) { YtPlaylistSkeleton() }
                } else if (filteredArtists.isEmpty()) {
                    item {
                        EmptyLibrary(
                            title = if (query.isBlank()) "No artists yet" else "No artists match “$query”",
                            message = if (query.isBlank()) {
                                "Artists you follow on YouTube Music or listen to appear here."
                            } else {
                                "Try a different name."
                            },
                            action = null,
                            onAction = {},
                        )
                    }
                } else if (gridView) {
                    val artistRows = filteredArtists.chunked(2)
                    itemsIndexed(artistRows, key = { _, row -> "artist_" + row.joinToString("|") { it.id } }) { rowIdx, row ->
                        PlaylistGridRow(
                            row = row,
                            rowIdx = rowIdx,
                            totalRows = artistRows.size,
                            selectedIds = emptySet(),
                            downloadedIds = emptySet(),
                            onOpen = { card -> actions.openArtist(card.id) },
                            onLongPress = null,
                        )
                    }
                } else {
                    itemsIndexed(filteredArtists, key = { _, it -> "artist_${it.id}" }) { idx, card ->
                        PlaylistListCard(
                            card = card,
                            selected = false,
                            downloaded = false,
                            shape = connectedVerticalItemShape(idx, filteredArtists.size, outer = 18.dp, inner = 6.dp),
                            onClick = { actions.openArtist(card.id) },
                            onLongClick = null,
                        )
                    }
                }
            }

            LibraryFilter.DeviceFiles -> {
                if (!hasAudioPermission) {
                    item {
                        EmptyLibrary(
                            title = "Access device audio",
                            message = "Allow Meoify to scan audio files stored on this device.",
                            action = "Allow access",
                            onAction = { audioPermissionLauncher.launch(audioPermission) },
                        )
                    }
                } else if (deviceFilesLoading && filteredDeviceFiles.isEmpty()) {
                    items(4) { YtPlaylistSkeleton() }
                } else if (filteredDeviceFiles.isEmpty()) {
                    item {
                        EmptyLibrary(
                            title = if (query.isBlank()) "No device audio files" else "No files match “$query”",
                            message = if (query.isBlank()) {
                                "MP3, FLAC, M4A and other audio files on your device appear here."
                            } else {
                                "Try a different title, artist, or album."
                            },
                            action = "Refresh",
                            onAction = { deviceFilesRefreshKey++ },
                        )
                    }
                } else if (gridView) {
                    val fileRows = filteredDeviceFiles.chunked(2)
                    itemsIndexed(fileRows, key = { rowIdx, row -> "dev_${rowIdx}_${row.first().id}" }) { rowIdx, row ->
                        TrackGridRow(
                            row = row,
                            rowIdx = rowIdx,
                            totalRows = fileRows.size,
                            onClick = { track ->
                                val idx = filteredDeviceFiles.indexOf(track).coerceAtLeast(0)
                                actions.playTracks(filteredDeviceFiles, idx, "Device files")
                            },
                            onLongClick = { track -> actions.openTrackMenu(track, null) },
                        )
                    }
                } else {
                    itemsIndexed(filteredDeviceFiles, key = { idx, track -> "${track.id}_$idx" }) { idx, track ->
                        TrackCard(
                            track = track,
                            isCurrent = currentTrackId == track.id,
                            shape = connectedVerticalItemShape(idx, filteredDeviceFiles.size),
                            onClick = {
                                actions.playTracks(filteredDeviceFiles, idx, "Device files")
                            },
                            onMoreClick = { actions.openTrackMenu(track, null) },
                        )
                    }
                }
            }

            LibraryFilter.Downloads -> {
                if (filteredDownloads.isEmpty()) {
                    item {
                        EmptyLibrary(
                            title = if (query.isBlank()) "No downloads yet" else "No downloads match “$query”",
                            message = if (query.isBlank()) {
                                "Download a song from its menu to play it without a connection."
                            } else {
                                "Try a different title or artist."
                            },
                            action = "View download queue",
                            onAction = { actions.openDownloadQueue() },
                        )
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${filteredDownloads.size} offline song${if (filteredDownloads.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { actions.openDownloadQueue() }) { Text("Queue") }
                        }
                    }
                    if (gridView) {
                        val downloadTracks = filteredDownloads.map { it.track }
                        val downloadRows = downloadTracks.chunked(2)
                        itemsIndexed(downloadRows, key = { rowIdx, row -> "dl_${rowIdx}_${row.first().id}" }) { rowIdx, row ->
                            TrackGridRow(
                                row = row,
                                rowIdx = rowIdx,
                                totalRows = downloadRows.size,
                                onClick = { track ->
                                    val idx = downloadTracks.indexOf(track).coerceAtLeast(0)
                                    actions.playTracks(downloadTracks, idx, "Downloads")
                                },
                                onLongClick = { track -> actions.openTrackMenu(track, null) },
                            )
                        }
                    } else {
                        itemsIndexed(filteredDownloads, key = { idx, entry -> "download_${entry.track.id}_$idx" }) { idx, entry ->
                            TrackCard(
                                track = entry.track,
                                isCurrent = currentTrackId == entry.track.id,
                                shape = connectedVerticalItemShape(idx, filteredDownloads.size),
                                onClick = {
                                    actions.playTracks(
                                        filteredDownloads.map { it.track },
                                        idx,
                                        "Downloads",
                                    )
                                },
                                onMoreClick = { actions.openTrackMenu(entry.track, null) },
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(28.dp)) }
    }

    if (showSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Sort playlists by",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                val sorts = LibrarySort.entries
                sorts.forEachIndexed { idx, option ->
                    val selected = option == sortMode
                    Surface(
                        onClick = {
                            app.container.settings.setLibrarySort(option.name)
                            showSortSheet = false
                        },
                        shape = connectedVerticalItemShape(idx, sorts.size, outer = 20.dp, inner = 6.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = option.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            if (selected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateMenu) {
        ModalBottomSheet(onDismissRequest = { showCreateMenu = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Text(
                    text = "Add to library",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LibraryCreateOption(
                        icon = Icons.Filled.PlaylistAdd,
                        title = "Create playlist",
                        description = "Create a playlist with songs or episodes.",
                        shape = connectedVerticalItemShape(0, 3, outer = 20.dp, inner = 6.dp),
                    ) {
                        showCreateMenu = false
                        onShowCreatePlaylist(true)
                    }
                    LibraryCreateOption(
                        icon = Icons.Filled.LibraryMusic,
                        title = "Import playlist",
                        description = "Import from Spotify, Apple Music, YouTube, Deezer, Tidal, Amazon or files.",
                        shape = connectedVerticalItemShape(1, 3, outer = 20.dp, inner = 6.dp),
                    ) {
                        showCreateMenu = false
                        showImportSourceSheet = true
                    }
                    LibraryCreateOption(
                        icon = Icons.Filled.AutoAwesome,
                        title = "Smart mixes",
                        description = "Generate mood and genre mixes from your liked songs.",
                        shape = connectedVerticalItemShape(2, 3, outer = 20.dp, inner = 6.dp),
                    ) {
                        showCreateMenu = false
                        selectedMoods = moodOptions.toSet()
                        selectedArtists = likedArtists.toSet()
                        smartMixMoods = false
                        smartMixArtists = false
                        showSmartMixPrompt = true
                    }
                }
            }
        }
    }

    menuTarget?.let { target ->
        PlaylistMenu(
            target = target,
            onDismiss = { menuTarget = null },
            onRename = {
                menuTarget = null
                renameValue = target.title
                renameTarget = target
            },
            onDelete = {
                menuTarget = null
                deleteTarget = target
            },
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename playlist") },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameValue.isNotBlank()) actions.renamePlaylist(target.id, renameValue.trim())
                        renameTarget = null
                    },
                    enabled = renameValue.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete playlist?") },
            text = {
                Text(
                    if (target.fromYouTube) {
                        "“${target.title}” will be deleted from your YouTube Music account. This can't be undone."
                    } else {
                        "“${target.title}” will be removed from your library. This can't be undone."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    actions.deletePlaylist(target.id)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }

    val smartMixReady = (smartMixMoods || smartMixArtists) &&
        (!smartMixMoods || selectedMoods.isNotEmpty()) &&
        (!smartMixArtists || selectedArtists.isNotEmpty())

    if (showSmartMixPrompt) {
        AlertDialog(
            onDismissRequest = { if (!generatingMixes) showSmartMixPrompt = false },
            icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null) },
            title = { Text("Generate smart mixes?") },
            text = {
                Column {
                    Text(
                        "Meoify will look at your liked songs and build playlists by mood " +
                            "(chill, focus, workout and more) and by your most-liked artists. " +
                            "Each mix is saved to your library.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Generate", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        com.meoify.music.ui.components.PillChip(
                            label = "Mood mixes",
                            selected = smartMixMoods,
                            shape = connectedHorizontalItemShape(0, 2, outer = 18.dp, inner = 6.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            onClick = {
                                smartMixMoods = !smartMixMoods
                                selectedMoods = emptySet()
                                if (smartMixMoods) smartMixArtists = false
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        )
                        com.meoify.music.ui.components.PillChip(
                            label = "Artist mixes",
                            selected = smartMixArtists,
                            shape = connectedHorizontalItemShape(1, 2, outer = 18.dp, inner = 6.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            onClick = {
                                smartMixArtists = !smartMixArtists
                                selectedArtists = emptySet()
                                if (smartMixArtists) smartMixMoods = false
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                    if (!smartMixMoods && !smartMixArtists) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Select at least one type of mix.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (smartMixMoods) {
                        SmartMixChipRow("Moods", moodOptions, selectedMoods) { mood ->
                            selectedMoods = if (mood in selectedMoods) selectedMoods - mood else selectedMoods + mood
                        }
                    }
                    if (smartMixArtists) {
                        SmartMixChipRow("Artists from your liked songs", likedArtists, selectedArtists) { artist ->
                            selectedArtists = if (artist in selectedArtists) {
                                selectedArtists - artist
                            } else {
                                selectedArtists + artist
                            }
                        }
                        if (likedArtists.isEmpty()) {
                            Text(
                                "Like a few songs to see artists here.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (!smartMixReady && (smartMixMoods || smartMixArtists)) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Pick at least one mood or artist.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (generatingMixes) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Searching the catalogue and building mixes…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (library.liked.isEmpty()) {
                            showSmartMixPrompt = false
                            actions.showSnackbar("Like a few songs first, then try again")
                            return@TextButton
                        }
                        if (!smartMixReady) {
                            return@TextButton
                        }
                        generatingMixes = true
                        scope.launch {
                            val result = runCatching {
                                app.container.repository.generateSmartMixes(
                                    liked = library.liked,
                                    includeMoods = smartMixMoods,
                                    includeArtists = smartMixArtists,
                                    selectedMoods = selectedMoods.toList(),
                                    selectedArtists = selectedArtists.toList(),
                                )
                            }
                            generatingMixes = false
                            showSmartMixPrompt = false
                            result.fold(
                                onSuccess = { mixes ->
                                    if (mixes.isEmpty()) {
                                        actions.showSnackbar("Not enough liked songs to build mixes")
                                        return@fold
                                    }
                                    if (signedIn) {
                                        // Local playlists are hidden while signed
                                        // in, so create the mixes on the account.
                                        var created = 0
                                        mixes.forEach { mix ->
                                            val id = app.container.ytLibrary
                                                .createPlaylist(mix.title, mix.tracks)
                                            if (id != null) created++
                                        }
                                        if (created > 0) app.container.ytLibrary.refresh()
                                        actions.showSnackbar(
                                            if (created == 0) {
                                                "Couldn't create smart mixes on YouTube Music"
                                            } else {
                                                "Created $created smart mix${if (created == 1) "" else "es"} on YouTube Music"
                                            },
                                        )
                                    } else {
                                        mixes.forEach { mix ->
                                            app.container.library.savePlaylist(
                                                mix.title,
                                                mix.tracks,
                                                isMix = true,
                                            )
                                        }
                                        actions.showSnackbar(
                                            "Created ${mixes.size} smart mix${if (mixes.size == 1) "" else "es"}",
                                        )
                                    }
                                },
                                onFailure = { actions.showSnackbar("Couldn't generate smart mixes") },
                            )
                        }
                    },
                    enabled = !generatingMixes && smartMixReady,
                ) { Text(if (generatingMixes) "Generating…" else "Generate") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSmartMixPrompt = false },
                    enabled = !generatingMixes,
                ) { Text("Cancel") }
            },
        )
    }

    if (showImportSourceSheet) {
        val importSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scheme = MaterialTheme.colorScheme
        ModalBottomSheet(
            onDismissRequest = { showImportSourceSheet = false },
            sheetState = importSheetState,
            containerColor = scheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Import playlist",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Choose a platform link or playlist file to import",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                ImportSource.entries.forEachIndexed { idx, source ->
                    val (bg, tint) = when (idx % 4) {
                        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
                        1 -> scheme.secondaryContainer to scheme.onSecondaryContainer
                        2 -> scheme.tertiaryContainer to scheme.onTertiaryContainer
                        else -> scheme.surfaceContainerHighest to scheme.primary
                    }
                    Surface(
                        onClick = {
                            selectedImportSource = source
                            importUrlDraft = ""
                            importTitleDraft = ""
                            importFileName = null
                            importStatus = null
                            showImportSourceSheet = false
                            showImportDialog = true
                        },
                        shape = connectedVerticalItemShape(idx, ImportSource.entries.size, outer = 20.dp, inner = 6.dp),
                        color = scheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(bg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = source.icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = source.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = source.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }

    val importProgress by com.meoify.music.data.PlaylistImportService.progress.collectAsStateWithLifecycle()
    var startedBackgroundImport by remember { mutableStateOf(false) }
    LaunchedEffect(importProgress, showImportDialog) {
        if (startedBackgroundImport && importProgress == null) {
            startedBackgroundImport = false
            showImportDialog = false
        }
    }

    if (showImportDialog) {
        var analysis by remember { mutableStateOf<com.meoify.music.data.MusicRepository.PlaylistAnalysis?>(null) }
        var analyzingPlaylist by remember { mutableStateOf(false) }
        val activeImport = importProgress
        val filePicker = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                val resolver = context.contentResolver
                val name = runCatching {
                    resolver.query(uri, null, null, null, null)?.use { c ->
                        val col = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (c.moveToFirst() && col >= 0) c.getString(col) else null
                    }
                }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
                val content = runCatching {
                    resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (!content.isNullOrBlank()) {
                    importFileName = name
                    if (importTitleDraft.isBlank() && !name.isNullOrBlank()) {
                        importTitleDraft = name.substringBeforeLast('.')
                    }
                    importUrlDraft = content
                    analysis = null
                } else {
                    actions.showSnackbar("Couldn't read that file")
                }
            }
        }

        AlertDialog(
            onDismissRequest = {
                if (!analyzingPlaylist) showImportDialog = false
            },
            icon = { Icon(selectedImportSource.icon, contentDescription = null) },
            title = { Text("Import from ${selectedImportSource.title}") },
            text = {
                Column {
                    if (activeImport != null) {
                        Text(
                            text = activeImport.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(10.dp))
                        if (activeImport.total > 0) {
                            LinearProgressIndicator(
                                progress = { (activeImport.done.toFloat() / activeImport.total).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = activeImport.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                    Text(
                        if (selectedImportSource == ImportSource.FILE_OR_TEXT) {
                            "Choose a CSV, TSV, M3U, M3U8, or JSON file, or paste your playlist text below."
                        } else {
                            "Paste a ${selectedImportSource.title} link and tap Analyze to preview details before importing."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    if (selectedImportSource == ImportSource.FILE_OR_TEXT) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                onClick = {
                                    filePicker.launch(
                                        arrayOf("text/*", "application/json", "audio/x-mpegurl", "*/*"),
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = importFileName ?: "Choose file",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = importTitleDraft,
                            onValueChange = {
                                importTitleDraft = it
                                analysis = null
                            },
                            label = { Text("Playlist name (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !importingPlaylist && !analyzingPlaylist,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = importUrlDraft,
                        onValueChange = {
                            importUrlDraft = it
                            analysis = null
                        },
                        label = {
                            Text(if (selectedImportSource == ImportSource.FILE_OR_TEXT) "Playlist text" else "Playlist link")
                        },
                        placeholder = { Text(selectedImportSource.placeholder) },
                        leadingIcon = { Icon(selectedImportSource.icon, contentDescription = null) },
                        singleLine = selectedImportSource != ImportSource.FILE_OR_TEXT,
                        maxLines = if (selectedImportSource == ImportSource.FILE_OR_TEXT) 5 else 1,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !importingPlaylist && !analyzingPlaylist,
                    )

                    if (analyzingPlaylist || importingPlaylist) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        importStatus?.let { status ->
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    analysis?.let { info ->
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!info.coverUrl.isNullOrBlank()) {
                                            ArtworkImage(
                                                url = info.coverUrl,
                                                contentDescription = info.title,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.PlaylistAdd,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(26.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = info.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                        ) {
                                            Text(
                                                text = info.source,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                                            Text(
                                                text = "Tracks",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "${info.trackCount}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                                            Text(
                                                text = "Duration",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            val totalSec = info.totalDurationMs / 1000L
                                            val hrs = totalSec / 3600L
                                            val mins = (totalSec % 3600L) / 60L
                                            val secs = totalSec % 60L
                                            val durLabel = when {
                                                info.totalDurationMs <= 0L -> "—"
                                                hrs > 0L -> "${hrs}h ${mins}m"
                                                else -> "${mins}m ${secs}s"
                                            }
                                            Text(
                                                text = durLabel,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                                            Text(
                                                text = "Visibility",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = info.privacy,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            },
            confirmButton = {
                val currentAnalysis = analysis
                if (activeImport != null) {
                    TextButton(
                        onClick = { showImportDialog = false },
                    ) { Text("Hide") }
                } else if (currentAnalysis == null) {
                    TextButton(
                        onClick = {
                            val raw = importUrlDraft.trim()
                            if (raw.isBlank()) {
                                actions.showSnackbar(
                                    if (selectedImportSource == ImportSource.FILE_OR_TEXT) {
                                        "Choose a file or paste playlist text first"
                                    } else {
                                        "Paste a playlist link first"
                                    },
                                )
                                return@TextButton
                            }
                            analyzingPlaylist = true
                            importStatus = "Analyzing playlist…"
                            scope.launch {
                                val result = runCatching {
                                    if (selectedImportSource == ImportSource.FILE_OR_TEXT) {
                                        app.container.repository.analyzePlaylistText(
                                            text = raw,
                                            title = importTitleDraft,
                                            fileName = importFileName,
                                        )
                                    } else {
                                        app.container.repository.analyzePlaylist(raw)
                                    }
                                }
                                analyzingPlaylist = false
                                importStatus = null
                                result.fold(
                                    onSuccess = { analysis = it },
                                    onFailure = { error ->
                                        actions.showSnackbar(
                                            error.message?.takeIf { it.isNotBlank() }
                                                ?: "Couldn't analyze that playlist",
                                        )
                                    },
                                )
                            }
                        },
                        enabled = !analyzingPlaylist,
                    ) { Text(if (analyzingPlaylist) "Analyzing…" else "Analyze") }
                } else {
                    TextButton(
                        onClick = {
                            startedBackgroundImport = true
                            com.meoify.music.data.PlaylistImportService.start(
                                context = context,
                                analysis = currentAnalysis,
                                signedIn = signedIn,
                            )
                        },
                    ) { Text("Import") }
                }
            },
            dismissButton = {
                if (activeImport == null) {
                    TextButton(
                        onClick = { showImportDialog = false },
                        enabled = !analyzingPlaylist,
                    ) { Text("Cancel") }
                }
            },
        )
    }

}

@Composable
private fun SmartMixChipRow(
    label: String,
    options: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
) {
    if (options.isEmpty()) return
    Column {
        Spacer(Modifier.height(10.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(options, key = { _, it -> it }) { idx, option ->
                com.meoify.music.ui.components.PillChip(
                    label = option,
                    selected = option in selected,
                    shape = connectedHorizontalItemShape(idx, options.size, outer = 18.dp, inner = 6.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    onClick = { onToggle(option) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun LibraryCreateOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(18.dp),
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        }
    }
}

private data class PlaylistTarget(
    val id: String,
    val title: String,
    val songCount: Int?,
    val fromYouTube: Boolean,
)

enum class LibraryFilter { All, Playlists, Songs, Albums, Artists, Downloads, DeviceFiles }

private enum class ImportSource(
    val title: String,
    val subtitle: String,
    val placeholder: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    SPOTIFY(
        title = "Spotify",
        subtitle = "Paste a Spotify link",
        placeholder = "open.spotify.com/playlist/…",
        icon = Icons.Filled.LibraryMusic,
    ),
    APPLE_MUSIC(
        title = "Apple Music",
        subtitle = "Paste an Apple Music link",
        placeholder = "music.apple.com/…/playlist/pl.…",
        icon = Icons.Filled.Album,
    ),
    YOUTUBE_MUSIC(
        title = "YouTube Music",
        subtitle = "Import public playlists from YouTube or YouTube Music links",
        placeholder = "music.youtube.com/playlist?list=…",
        icon = Icons.Filled.MusicNote,
    ),
    DEEZER(
        title = "Deezer",
        subtitle = "Paste a Deezer link",
        placeholder = "deezer.com/playlist/…",
        icon = Icons.Filled.GraphicEq,
    ),
    TIDAL(
        title = "Tidal",
        subtitle = "Paste a Tidal link",
        placeholder = "tidal.com/browse/playlist/…",
        icon = Icons.Filled.Waves,
    ),
    AMAZON_MUSIC(
        title = "Amazon Music",
        subtitle = "Paste an Amazon Music link",
        placeholder = "music.amazon.com/playlists/…",
        icon = Icons.Filled.QueueMusic,
    ),
    FILE_OR_TEXT(
        title = "File or text",
        subtitle = "Import playlist files (CSV, TSV, M3U, M3U8, JSON)",
        placeholder = "Artist - Song Title",
        icon = Icons.Filled.Description,
    ),
}

enum class LibrarySort(
    val label: String,
    val description: String,
) {
    NAME("Name", "Alphabetical order"),
    RECENT("Recents", "Newest playlists first"),
    SONGS("Song count", "Most songs first"),
}

private fun sortCards(
    cards: List<MediaCardModel>,
    sort: LibrarySort,
): List<MediaCardModel> = when (sort) {
    LibrarySort.NAME -> cards.sortedBy { it.title.trim().lowercase() }
    LibrarySort.RECENT -> cards // YouTube Music does not expose a created date
    LibrarySort.SONGS -> cards.sortedByDescending { songCount(it.subtitle) }
}

private fun sortLocalPlaylists(
    playlists: List<LocalPlaylist>,
    sort: LibrarySort,
): List<LocalPlaylist> = when (sort) {
    LibrarySort.NAME -> playlists.sortedBy { it.name.trim().lowercase() }
    LibrarySort.RECENT -> playlists.sortedByDescending { it.createdAt }
    LibrarySort.SONGS -> playlists.sortedByDescending { it.tracks.size }
}

private fun songCount(subtitle: String?): Int =
    songCountOrNull(subtitle) ?: 0

@Composable
private fun PlaylistGridRow(
    row: List<MediaCardModel>,
    rowIdx: Int = 0,
    totalRows: Int = 1,
    selectedIds: Set<String> = emptySet(),
    downloadedIds: Set<String> = emptySet(),
    onOpen: (MediaCardModel) -> Unit,
    onLongPress: ((MediaCardModel) -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        row.forEachIndexed { colIdx, card ->
            MediaCard(
                card = card,
                onClick = { onOpen(card) },
                onLongClick = onLongPress?.let { cb -> { cb(card) } },
                selected = card.id in selectedIds,
                downloaded = card.id in downloadedIds,
                shape = connectedGridItemShape(
                    row = rowIdx,
                    col = colIdx,
                    rows = totalRows,
                    cols = 2,
                    outer = 20.dp,
                    inner = 6.dp,
                ),
                modifier = Modifier.weight(1f),
                width = null,
            )
        }
        if (row.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun LikedSongsRow(count: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF7A122A), Color(0xFFFF7A9A))),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Liked Songs",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$count ${if (count == 1) "song" else "songs"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlaylistRow(
    playlist: LocalPlaylist,
    onClick: () -> Unit,
    onMenu: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                if (!playlist.artworkUrl.isNullOrBlank()) {
                    ArtworkImage(
                        url = playlist.artworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val pair = ArtworkColorCache.gradientPair(playlist.id)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(listOf(pair.first, pair.second))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.LibraryMusic,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${playlist.tracks.size} ${if (playlist.tracks.size == 1) "song" else "songs"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onMenu) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = "Playlist options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun YtPlaylistRow(
    card: MediaCardModel,
    onClick: () -> Unit,
    onMenu: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                if (!card.thumbnailUrl.isNullOrBlank()) {
                    ArtworkImage(
                        url = card.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val pair = ArtworkColorCache.gradientPair(card.id)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(listOf(pair.first, pair.second))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Filled.LibraryMusic,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = card.subtitle ?: "Playlist",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onMenu) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = "Playlist options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun YtPlaylistSkeleton() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShimmerBox(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(14.dp)),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp)),
            )
            Spacer(Modifier.height(6.dp))
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.3f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp)),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistMenu(
    target: PlaylistTarget,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            Text(
                text = target.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = when {
                    target.songCount != null ->
                        "${target.songCount} ${if (target.songCount == 1) "song" else "songs"}"
                    target.fromYouTube -> "Playlist on YouTube Music"
                    else -> "Playlist"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onRename)
                    .padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null)
                Spacer(Modifier.width(14.dp))
                Text("Rename playlist", style = MaterialTheme.typography.bodyLarge)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDelete)
                    .padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(14.dp))
                Text(
                    "Delete playlist",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/** A local playlist as the card model the Library renders. */
private fun LocalPlaylist.toCard(ownerName: String): MediaCardModel = MediaCardModel(
    id = id,
    kind = if (isMix) MediaKind.MIX else MediaKind.PLAYLIST,
    title = name,
    subtitle = formatLibrarySubtitle(
        typeLabel = if (isMix) "Mix" else "Playlist",
        username = creator?.takeIf { it.isNotBlank() } ?: ownerName,
        trackCount = tracks.size,
    ),
    thumbnailUrl = artworkUrl,
)

private fun formatLibrarySubtitle(
    typeLabel: String,
    username: String?,
    trackCount: Int?,
): String = buildList {
    add(typeLabel)
    username?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
    if (trackCount != null) {
        add("$trackCount ${if (trackCount == 1) "track" else "tracks"}")
    }
}.joinToString(" • ")

private fun extractSubtitleOwner(subtitle: String?): String? = extractPlaylistOwner(subtitle)

private fun songCountOrNull(subtitle: String?): Int? =
    Regex("""(\d+)\s+(?:songs?|tracks?)""", RegexOption.IGNORE_CASE)
        .find(subtitle.orEmpty())
        ?.groupValues
        ?.getOrNull(1)
        ?.toIntOrNull()

private fun sortTracks(
    tracks: List<Track>,
    sort: LibrarySort,
): List<Track> = when (sort) {
    LibrarySort.NAME -> tracks.sortedBy { it.title.trim().lowercase() }
    LibrarySort.RECENT -> tracks
    LibrarySort.SONGS -> tracks.sortedByDescending { it.durationMs }
}

@Composable
private fun TrackGridRow(
    row: List<Track>,
    rowIdx: Int,
    totalRows: Int,
    onClick: (Track) -> Unit,
    onLongClick: (Track) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        row.forEachIndexed { colIdx, track ->
            MediaCard(
                card = MediaCardModel(
                    id = track.id,
                    kind = MediaKind.TRACK,
                    title = track.title,
                    subtitle = track.artist.ifBlank { track.album ?: "Audio" },
                    thumbnailUrl = track.thumbnailUrl,
                ),
                onClick = { onClick(track) },
                onLongClick = { onLongClick(track) },
                shape = connectedGridItemShape(
                    row = rowIdx,
                    col = colIdx,
                    rows = totalRows,
                    cols = 2,
                    outer = 20.dp,
                    inner = 6.dp,
                ),
                modifier = Modifier.weight(1f),
                width = null,
            )
        }
        if (row.size == 1) Spacer(Modifier.weight(1f))
    }
}

private fun scanDeviceAudioFiles(context: android.content.Context): List<Track> {
    val results = mutableListOf<Track>()
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.DURATION,
    )
    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} > 0"
    val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
    runCatching {
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            sortOrder,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val artBaseUri = Uri.parse("content://media/external/audio/albumart")
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val title = cursor.getString(titleCol)?.trim().orEmpty().ifBlank { "Unknown track" }
                val rawArtist = cursor.getString(artistCol)?.trim().orEmpty()
                val artist = if (rawArtist == "<unknown>" || rawArtist.isBlank()) "Unknown artist" else rawArtist
                val rawAlbum = cursor.getString(albumCol)?.trim().orEmpty()
                val album = rawAlbum.takeIf { it.isNotBlank() && it != "<unknown>" }
                val albumId = cursor.getLong(albumIdCol)
                val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                val artUri = if (albumId > 0L) ContentUris.withAppendedId(artBaseUri, albumId).toString() else null
                results.add(
                    Track(
                        id = "device_$id",
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durationMs,
                        thumbnailUrl = artUri,
                        localUri = contentUri.toString(),
                    ),
                )
            }
        }
    }
    return results
}

@Composable
private fun EmptyLibrary(
    title: String,
    message: String,
    action: String?,
    onAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Filled.PlaylistAdd,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}
