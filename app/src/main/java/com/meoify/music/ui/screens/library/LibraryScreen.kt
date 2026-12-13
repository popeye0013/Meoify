package com.meoify.music.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Podcasts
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
) {
    val library = LocalLibrary.current
    val downloads by LocalDownloads.current.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val context = LocalContext.current
    val app = context.applicationContext as MeoifyApplication
    val settings by app.container.settings.settings.collectAsStateWithLifecycle()
    val ytPlaylists = LocalYtPlaylists.current
    val ytLoading = LocalYtLoading.current
    val signedIn = LocalSignedIn.current
    val currentTrackId = LocalPlayerState.current.track?.id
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
    val filteredPlaylists = remember(ytPlaylists, sortMode, query) {
        sortCards(ytPlaylists, sortMode)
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
    val filteredLiked = remember(library.liked, query) {
        if (query.isBlank()) library.liked
        else library.liked.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true)
        }
    }
    val filteredRecent = remember(library.recent, query) {
        if (query.isBlank()) library.recent
        else library.recent.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true)
        }
    }
    val filteredDownloads = remember(downloads, query) {
        downloads.filter { entry ->
            query.isBlank() ||
                entry.track.title.contains(query, ignoreCase = true) ||
                entry.track.artist.contains(query, ignoreCase = true)
        }
    }

    var filterName by rememberSaveable { mutableStateOf(LibraryFilter.Playlists.name) }
    val filter = if (settings.offlineMode) LibraryFilter.Downloads else LibraryFilter.valueOf(filterName)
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
    var selectedPlaylistIds by remember { mutableStateOf(emptySet<String>()) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(filterName) {
        selectedPlaylistIds = emptySet()
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.scrollToItem(0)
        }
    }

    BackHandler(enabled = selectedPlaylistIds.isNotEmpty()) {
        selectedPlaylistIds = emptySet()
    }

    fun togglePlaylistSelection(id: String) {
        selectedPlaylistIds = if (id in selectedPlaylistIds) {
            selectedPlaylistIds - id
        } else {
            selectedPlaylistIds + id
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
                    LibraryFilter.entries
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(visibleFilters, key = { _, it -> it.name }) { idx, f ->
                        com.meoify.music.ui.components.PillChip(
                            label = when (f) {
                                LibraryFilter.Playlists -> "Playlists"
                                LibraryFilter.Songs -> "Songs"
                                LibraryFilter.Albums -> "Albums"
                                LibraryFilter.Downloads -> "Downloads"
                            },
                            selected = filter == f,
                            shape = connectedHorizontalItemShape(
                                index = idx,
                                count = visibleFilters.size,
                                outer = 20.dp,
                                inner = 6.dp,
                            ),
                            onClick = { filterName = f.name },
                        )
                    }
                }
                if (filter == LibraryFilter.Playlists) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { showSortSheet = true }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Sort,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = sortMode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { app.container.settings.setLibraryGridView(!gridView) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (gridView) Icons.Filled.ViewList else Icons.Filled.GridView,
                                contentDescription = if (gridView) "Show as list" else "Show as grid",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
            }
        }

        when (filter) {
            LibraryFilter.Playlists -> {
                item {
                    LikedSongsRow(
                        count = library.liked.size,
                        onClick = actions.openLiked,
                    )
                }

                if (selectedPlaylistIds.isNotEmpty() && filter == LibraryFilter.Playlists) {
                    item(key = "playlist_selection_bar") {
                        val allIds = if (signedIn) {
                            filteredPlaylists.map { it.id }.toSet()
                        } else {
                            sortedLocalPlaylists.map { it.id }.toSet()
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { selectedPlaylistIds = emptySet() },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Cancel selection")
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${selectedPlaylistIds.size} selected",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = {
                                        selectedPlaylistIds = if (selectedPlaylistIds.size == allIds.size) {
                                            emptySet()
                                        } else {
                                            allIds
                                        }
                                    },
                                ) {
                                    Text(if (selectedPlaylistIds.size == allIds.size) "None" else "All")
                                }
                                Spacer(Modifier.width(4.dp))
                                Surface(
                                    onClick = { showBulkDeleteConfirm = true },
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "Delete",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (signedIn) {
                    item {
                        SectionHeader(
                            title = "Playlists",
                            actionLabel = if (ytLoading) "Syncing…" else "Refresh",
                            onAction = { app.container.ytLibrary.refresh() },
                        )
                    }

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
                                    selectedIds = selectedPlaylistIds,
                                    downloadedIds = downloadedPlaylistIds,
                                    onOpen = { card ->
                                        if (selectedPlaylistIds.isNotEmpty()) {
                                            togglePlaylistSelection(card.id)
                                        } else {
                                            actions.openPlaylist(card.id)
                                        }
                                    },
                                    onLongPress = { card ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        togglePlaylistSelection(card.id)
                                    },
                                )
                            }
                        }

                        else -> itemsIndexed(filteredPlaylists, key = { _, it -> it.id }) { idx, card ->
                            PlaylistListCard(
                                card = card,
                                selected = card.id in selectedPlaylistIds,
                                downloaded = card.id in downloadedPlaylistIds,
                                shape = connectedVerticalItemShape(idx, filteredPlaylists.size, outer = 18.dp, inner = 6.dp),
                                onClick = {
                                    if (selectedPlaylistIds.isNotEmpty()) {
                                        togglePlaylistSelection(card.id)
                                    } else {
                                        actions.openPlaylist(card.id)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    togglePlaylistSelection(card.id)
                                },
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
                                row = row.map { playlist ->
                                    MediaCardModel(
                                        id = playlist.id,
                                        kind = MediaKind.PLAYLIST,
                                        title = playlist.name,
                                        subtitle = when (playlist.tracks.size) {
                                            0 -> "Playlist"
                                            1 -> "1 song"
                                            else -> "${playlist.tracks.size} songs"
                                        },
                                        thumbnailUrl = playlist.artworkUrl,
                                    )
                                },
                                rowIdx = rowIdx,
                                totalRows = localRows.size,
                                selectedIds = selectedPlaylistIds,
                                downloadedIds = downloadedPlaylistIds,
                                onOpen = { card ->
                                    if (selectedPlaylistIds.isNotEmpty()) {
                                        togglePlaylistSelection(card.id)
                                    } else {
                                        actions.openLocalPlaylist(card.id)
                                    }
                                },
                                onLongPress = { card ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    togglePlaylistSelection(card.id)
                                },
                            )
                        }
                    } else {
                        itemsIndexed(sortedLocalPlaylists, key = { _, it -> it.id }) { idx, playlist ->
                            PlaylistListCard(
                                card = playlist.toCard(),
                                selected = playlist.id in selectedPlaylistIds,
                                downloaded = playlist.id in downloadedPlaylistIds,
                                shape = connectedVerticalItemShape(idx, sortedLocalPlaylists.size, outer = 18.dp, inner = 6.dp),
                                onClick = {
                                    if (selectedPlaylistIds.isNotEmpty()) {
                                        togglePlaylistSelection(playlist.id)
                                    } else {
                                        actions.openLocalPlaylist(playlist.id)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    togglePlaylistSelection(playlist.id)
                                },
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
                data class LibraryAlbumEntry(
                    val id: String,
                    val title: String,
                    val fallbackArt: String?,
                )
                val albums = (filteredLiked + filteredRecent)
                    .mapNotNull { track ->
                        track.albumId?.let { id ->
                            LibraryAlbumEntry(
                                id = id,
                                title = track.album ?: "Album",
                                fallbackArt = com.meoify.music.data.remote.Artwork.songArt(track.thumbnailUrl)
                                    ?: track.thumbnailUrl,
                            )
                        }
                    }
                    .distinctBy { it.id }
                if (albums.isEmpty()) {
                    item {
                        EmptyLibrary(
                            title = "No albums yet",
                            message = "Albums from your liked and recent songs appear here.",
                            action = null,
                            onAction = {},
                        )
                    }
                } else {
                    item {
                        Text(
                            text = "From your library",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                    val albumRows = albums.chunked(2)
                    itemsIndexed(albumRows) { rowIdx, row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            row.forEachIndexed { colIdx, album ->
                                val originalArt by androidx.compose.runtime.produceState(
                                    initialValue = album.fallbackArt,
                                    key1 = album.id,
                                ) {
                                    val resolved = app.container.repository.albumArtwork(album.id)
                                    if (!resolved.isNullOrBlank()) value = resolved
                                }
                                MediaCard(
                                    card = MediaCardModel(
                                        id = album.id,
                                        kind = MediaKind.ALBUM,
                                        title = album.title,
                                        thumbnailUrl = originalArt,
                                    ),
                                    onClick = { actions.openAlbum(album.id) },
                                    shape = connectedGridItemShape(
                                        row = rowIdx,
                                        col = colIdx,
                                        rows = albumRows.size,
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

        item { Spacer(Modifier.height(28.dp)) }
    }

    if (showSortSheet) {
        ModalBottomSheet(onDismissRequest = { showSortSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    text = "Sort playlists by",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                LibrarySort.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                app.container.settings.setLibrarySort(option.name)
                                showSortSheet = false
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(option.label, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                option.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (option == sortMode) {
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

    if (showBulkDeleteConfirm && selectedPlaylistIds.isNotEmpty()) {
        val count = selectedPlaylistIds.size
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text(if (count == 1) "Delete playlist?" else "Delete $count playlists?") },
            text = {
                Text(
                    if (count == 1) {
                        "This playlist will be permanently deleted."
                    } else {
                        "These $count playlists will be permanently deleted."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val toDelete = selectedPlaylistIds.toList()
                        showBulkDeleteConfirm = false
                        selectedPlaylistIds = emptySet()
                        toDelete.forEach { actions.deletePlaylist(it) }
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) { Text("Cancel") }
            },
        )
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
                            onClick = {
                                smartMixMoods = !smartMixMoods
                                if (smartMixMoods) smartMixArtists = false
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        )
                        com.meoify.music.ui.components.PillChip(
                            label = "Artist mixes",
                            selected = smartMixArtists,
                            shape = connectedHorizontalItemShape(1, 2, outer = 18.dp, inner = 6.dp),
                            onClick = {
                                smartMixArtists = !smartMixArtists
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
                                            app.container.library.savePlaylist(mix.title, mix.tracks)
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

    if (showImportDialog) {
        var analysis by remember { mutableStateOf<com.meoify.music.data.MusicRepository.PlaylistAnalysis?>(null) }
        var analyzingPlaylist by remember { mutableStateOf(false) }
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
                if (!importingPlaylist && !analyzingPlaylist) showImportDialog = false
            },
            icon = { Icon(selectedImportSource.icon, contentDescription = null) },
            title = { Text("Import from ${selectedImportSource.title}") },
            text = {
                Column {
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
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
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
            },
            confirmButton = {
                val currentAnalysis = analysis
                if (currentAnalysis == null) {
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
                        enabled = !analyzingPlaylist && !importingPlaylist,
                    ) { Text(if (analyzingPlaylist) "Analyzing…" else "Analyze") }
                } else {
                    TextButton(
                        onClick = {
                            importingPlaylist = true
                            importStatus = if (currentAnalysis.isSpotify || currentAnalysis.externalTracks.isNotEmpty()) {
                                "Matching songs… 0 of ${currentAnalysis.trackCount}"
                            } else {
                                "Saving playlist…"
                            }
                            scope.launch {
                                val result = runCatching {
                                    app.container.repository.completePlaylistImport(currentAnalysis) { done, total ->
                                        if (total > 0) {
                                            scope.launch {
                                                importStatus = "Matching songs… $done of $total"
                                            }
                                        }
                                    }
                                }
                                importingPlaylist = false
                                importStatus = null
                                result.fold(
                                    onSuccess = { playlist ->
                                        showImportDialog = false
                                        val count = playlist.tracks.size
                                        val imported = "Imported “${playlist.title}” " +
                                            "($count track${if (count == 1) "" else "s"})"
                                        if (signedIn) {
                                            val id = app.container.ytLibrary
                                                .createPlaylist(playlist.title, playlist.tracks)
                                            if (id != null) {
                                                app.container.ytLibrary.refresh()
                                                actions.showSnackbar("$imported on YouTube Music")
                                            } else {
                                                app.container.library
                                                    .savePlaylist(playlist.title, playlist.tracks, playlist.coverUrl)
                                                actions.showSnackbar("$imported on this device")
                                            }
                                        } else {
                                            app.container.library
                                                .savePlaylist(playlist.title, playlist.tracks, playlist.coverUrl)
                                            actions.showSnackbar(imported)
                                        }
                                    },
                                    onFailure = { error ->
                                        actions.showSnackbar(
                                            error.message?.takeIf { it.isNotBlank() }
                                                ?: "Couldn't import that playlist",
                                        )
                                    },
                                )
                            }
                        },
                        enabled = !importingPlaylist,
                    ) { Text(if (importingPlaylist) "Importing…" else "Import") }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showImportDialog = false },
                    enabled = !importingPlaylist,
                ) { Text("Cancel") }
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

enum class LibraryFilter { Playlists, Songs, Albums, Downloads }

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
        icon = Icons.Filled.Podcasts,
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
    Regex("\\d+").find(subtitle.orEmpty())?.value?.toIntOrNull() ?: 0

@Composable
private fun PlaylistGridRow(
    row: List<MediaCardModel>,
    rowIdx: Int = 0,
    totalRows: Int = 1,
    selectedIds: Set<String> = emptySet(),
    downloadedIds: Set<String> = emptySet(),
    onOpen: (MediaCardModel) -> Unit,
    onLongPress: (MediaCardModel) -> Unit = {},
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
                onLongClick = { onLongPress(card) },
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
        color = MaterialTheme.colorScheme.surfaceContainerLow,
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
private fun LocalPlaylist.toCard(): MediaCardModel = MediaCardModel(
    id = id,
    kind = MediaKind.PLAYLIST,
    title = name,
    subtitle = when (tracks.size) {
        0 -> "Playlist"
        1 -> "1 song"
        else -> "${tracks.size} songs"
    },
    thumbnailUrl = artworkUrl,
)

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
