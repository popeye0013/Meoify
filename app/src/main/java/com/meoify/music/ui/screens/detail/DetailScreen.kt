package com.meoify.music.ui.screens.detail

import com.meoify.music.ui.components.MeoifyIcons

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meoify.music.MeoifyApplication
import com.meoify.music.data.model.DetailPage
import com.meoify.music.data.model.MediaKind
import com.meoify.music.data.model.PlaylistEdit
import com.meoify.music.data.model.UiState
import com.meoify.music.data.model.extractPlaylistOwner
import com.meoify.music.playback.PlayerUiState
import com.meoify.music.ui.components.ArtistCard
import com.meoify.music.ui.components.MediaCard
import com.meoify.music.ui.components.PillChip
import com.meoify.music.ui.components.ArtworkImage
import com.meoify.music.ui.components.DownloadOptionsSheet
import com.meoify.music.ui.components.PlaylistActionSheet
import com.meoify.music.ui.components.PlaylistEditorSheet
import com.meoify.music.ui.components.SectionHeader
import com.meoify.music.ui.components.TrackCard
import com.meoify.music.ui.components.connectedGridItemShape
import com.meoify.music.ui.components.connectedHorizontalItemShape
import com.meoify.music.ui.components.connectedVerticalItemShape
import com.meoify.music.ui.navigation.Destination
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalBottomContentInset
import com.meoify.music.ui.navigation.LocalDownloads
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.navigation.LocalPlayerState
import com.meoify.music.ui.screens.downloads.DownloadQueueScreen
import com.meoify.music.ui.screens.downloads.DownloadsScreen
import com.meoify.music.ui.screens.equalizer.EqualizerScreen
import com.meoify.music.ui.theme.ArtworkColorCache
import com.meoify.music.ui.viewmodel.DetailViewModel
import com.meoify.music.ui.viewmodel.DetailViewModelFactory
import kotlinx.coroutines.launch

@Composable
fun DetailScreen(destination: Destination, onBack: () -> Unit) {
    val appContainer = (androidx.compose.ui.platform.LocalContext.current.applicationContext as MeoifyApplication).container
    val library = LocalLibrary.current
    val actions = LocalAppActions.current
    val playerState = LocalPlayerState.current

    when (destination) {
        is Destination.Downloads -> {
            DownloadsScreen(onBack = onBack)
            return
        }
        is Destination.DownloadQueue -> {
            DownloadQueueScreen(onBack = onBack)
            return
        }
        is Destination.Equalizer -> {
            EqualizerScreen(onBack = onBack)
            return
        }
        else -> Unit
    }

    val page: DetailPage? = when (destination) {
        is Destination.Liked -> DetailPage(
            id = "liked",
            kind = MediaKind.PLAYLIST,
            title = "Liked Songs",
            subtitle = "${library.liked.size} songs",
            tracks = library.liked,
        )

        is Destination.LocalPlaylist -> {
            val pl = library.playlists.firstOrNull { it.id == destination.id }
            val count = pl?.tracks?.size ?: 0
            val subtitle = listOfNotNull(
                "Playlist",
                pl?.creator?.takeIf { it.isNotBlank() },
                "$count ${if (count == 1) "song" else "songs"}",
            ).joinToString(" • ")
            DetailPage(
                id = destination.id,
                kind = MediaKind.PLAYLIST,
                title = pl?.name ?: "Playlist",
                subtitle = subtitle,
                thumbnailUrl = pl?.artworkUrl,
                tracks = pl?.tracks ?: emptyList(),
                owned = true,
            )
        }

        else -> null
    }

    if (page != null) {
        DetailContent(
            loadedPage = page,
            onBack = onBack,
            actions = actions,
            playerState = playerState,
            destination = destination,
        )
        return
    }

    // Key the ViewModel by destination: reusing one instance across different playlists/albums
    // kept showing the previously opened page.
    val viewModel: DetailViewModel = viewModel(
        key = destination.key,
        factory = DetailViewModelFactory(appContainer.repository, destination, appContainer.downloadManager),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Reload the page when returning to it or when a song is removed elsewhere.
    LaunchedEffect(destination.key) {
        viewModel.refresh()
    }
    LaunchedEffect(destination) {
        launch {
            appContainer.playlistTrackRemovals.collect { (targetId, trackId) ->
                val currentId = (viewModel.state.value as? UiState.Success)?.value?.id
                if (currentId != null && currentId.removePrefix("VL") == targetId.removePrefix("VL")) {
                    viewModel.removeTrackLocally(trackId)
                }
            }
        }
        appContainer.playlistChanges.collect { changedId ->
            val currentId = (viewModel.state.value as? UiState.Success)?.value?.id
            if (currentId != null && currentId.removePrefix("VL") == changedId.removePrefix("VL")) {
                viewModel.refresh()
            }
        }
    }
    when (val s = state) {
        UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                com.meoify.music.ui.components.ExpressiveLoadingIndicator()
            }
        }

        is UiState.Error -> {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(s.message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = viewModel::load) { Text("Try again") }
            }
        }

        is UiState.Success -> {
            DetailContent(
                loadedPage = s.value,
                onBack = onBack,
                actions = actions,
                playerState = playerState,
                destination = destination,
            )
        }
    }
}

@Composable
private fun DetailContent(
    loadedPage: DetailPage,
    onBack: () -> Unit,
    actions: com.meoify.music.ui.navigation.AppActions,
    playerState: PlayerUiState,
    destination: Destination,
) {
    // Edits are applied to this local copy so the header reflects a saved title
    // or privacy without waiting for a second network round-trip.
    var page by remember(loadedPage.id) { mutableStateOf(loadedPage) }
    LaunchedEffect(loadedPage) { page = loadedPage }
    val context = LocalContext.current
    val app = context.applicationContext as MeoifyApplication
    val downloads by LocalDownloads.current.collectAsStateWithLifecycle()
    val downloadedIds = remember(downloads) { downloads.map { it.track.id }.toSet() }
    val allDownloaded = page.tracks.isNotEmpty() && page.tracks.all { it.id in downloadedIds }
    val downloadManager = app.container.downloadManager
    val trackedPlaylists by downloadManager.trackedPlaylists.collectAsStateWithLifecycle()
    val isTracked = trackedPlaylists.any { it.id == page.id }

    val fallbackAccent = remember(page.id) { ArtworkColorCache.fallbackColor(page.id) }
    var accent by remember(page.id) { mutableStateOf(fallbackAccent) }
    LaunchedEffect(page.thumbnailUrl, page.id) {
        accent = ArtworkColorCache.extract(page.thumbnailUrl, page.id)
    }
    // Artwork colour arrives after the cover loads; ease into it instead of
    // snapping, so the header and status bar shift together.
    val headerAccent by animateColorAsState(
        targetValue = accent,
        animationSpec = tween(450),
        label = "headerAccent",
    )
    val background = MaterialTheme.colorScheme.background
    val statusBarPx = with(LocalDensity.current) {
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx()
    }

    val currentTrackId = playerState.track?.id
    val isCurrentPage = currentTrackId != null && page.tracks.any { it.id == currentTrackId }
    val isPlayingPage = isCurrentPage && playerState.isPlaying

    var showMenu by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showSave by remember { mutableStateOf(false) }
    val localPlaylistId = (destination as? Destination.LocalPlaylist)?.id
    val localId = localPlaylistId
    val isLocal = localId != null
    // Swipe-right is a playlist shortcut: adding the next song to the queue
    // makes sense there, while album and artist pages are browsed in order.
    val swipeRightToQueue = page.kind == MediaKind.PLAYLIST || page.kind == MediaKind.MIX
    val isLikedPage = destination is Destination.Liked || isLikedPlaylistId(page.id)
    LaunchedEffect(page.id, isLikedPage) {
        app.container.playlistTrackRemovals.collect { (targetId, trackId) ->
            val samePlaylist = targetId.removePrefix("VL") == page.id.removePrefix("VL") ||
                (isLikedPage && isLikedPlaylistId(targetId))
            if (samePlaylist) {
                page = page.copy(tracks = page.tracks.filterNot { it.id == trackId })
            }
        }
    }
    val likedTracks = com.meoify.music.ui.navigation.LocalLibrary.current.liked
    LaunchedEffect(isLikedPage, likedTracks) {
        if (isLikedPage) {
            val merged = (likedTracks + page.tracks.filter { pt ->
                likedTracks.any { it.id == pt.id }
            }).distinctBy { it.id }
            page = page.copy(
                tracks = merged,
                subtitle = "${merged.size} song${if (merged.size == 1) "" else "s"}",
            )
        }
    }
    // Downloading a playlist tracks its future additions; liked songs and albums
    // stay one-off bulk downloads.
    val downloadPlaylistId = localPlaylistId
        ?: if (!isLikedPage && page.kind == MediaKind.PLAYLIST) page.id else null
    // YouTube Music returns the editable header only for playlists the signed-in
    // account owns; local playlists are always editable.
    val canEdit = !isLikedPage && (localPlaylistId != null || page.owned)
    val canSortPlaylist = (page.kind == MediaKind.PLAYLIST || isLikedPage) && page.tracks.size > 1
    var trackSort by remember(page.id) { mutableStateOf(PlaylistTrackSort.DEFAULT) }
    var showTrackSortSheet by remember(page.id) { mutableStateOf(false) }
    val displayedTracks = remember(page.tracks, trackSort, canSortPlaylist) {
        if (!canSortPlaylist) {
            page.tracks
        } else {
            when (trackSort) {
                PlaylistTrackSort.DEFAULT -> page.tracks
                PlaylistTrackSort.TITLE -> page.tracks.sortedBy { it.title.lowercase() }
                PlaylistTrackSort.ARTIST -> page.tracks.sortedBy { it.artist.lowercase() }
                PlaylistTrackSort.SHORTEST -> page.tracks.sortedBy {
                    if (it.durationMs > 0L) it.durationMs else Long.MAX_VALUE
                }
                PlaylistTrackSort.LONGEST -> page.tracks.sortedByDescending { it.durationMs }
            }
        }
    }
    val canDelete = canEdit
    val ytPlaylists = com.meoify.music.ui.navigation.LocalYtPlaylists.current
    val currentLibrary = LocalLibrary.current
    val isSignedIn = com.meoify.music.ui.navigation.LocalSignedIn.current
    var locallyToggledSaved by remember(page.id) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(ytPlaylists, currentLibrary.playlists) {
        locallyToggledSaved = null
    }
    val isSaved = locallyToggledSaved ?: remember(
        page.id,
        page.title,
        page.owned,
        isSignedIn,
        ytPlaylists,
        currentLibrary.playlists,
    ) {
        val bareId = page.id.removePrefix("VL")
        if (page.owned) {
            false
        } else if (isSignedIn) {
            ytPlaylists.any { it.id.removePrefix("VL") == bareId }
        } else {
            currentLibrary.playlists.any {
                it.sourceId == bareId ||
                    (it.sourceId == null && !it.creator.isNullOrBlank() && it.name.equals(page.title, ignoreCase = true))
            }
        }
    }
    val canSave = page.tracks.isNotEmpty() &&
        localPlaylistId == null &&
        !isLikedPage &&
        !page.owned &&
        page.kind != MediaKind.ARTIST

    val isPodcastPage = remember(page.id, page.subtitle, localPlaylistId, currentLibrary.playlists) {
        val bare = page.id.removePrefix("VL")
        val localSourceId = localPlaylistId?.let { id ->
            currentLibrary.playlists.firstOrNull { it.id == id }?.sourceId
        }
        bare.startsWith("MPSP", ignoreCase = true) ||
            localSourceId?.startsWith("MPSP", ignoreCase = true) == true ||
            page.subtitle.orEmpty().contains("podcast", ignoreCase = true)
    }
    val kindLabel = when {
        isPodcastPage -> "Podcast"
        page.kind == MediaKind.ALBUM -> "Album"
        page.kind == MediaKind.PLAYLIST -> "Playlist"
        page.kind == MediaKind.ARTIST -> "Artist"
        else -> page.kind.name.lowercase().replaceFirstChar { it.uppercase() }
    }

    val listState = rememberLazyListState()
    val headerScroll = if (listState.firstVisibleItemIndex == 0) {
        listState.firstVisibleItemScrollOffset.toFloat()
    } else {
        0f
    }
    var headerHeightPx by remember(page.id) { mutableStateOf(0f) }
    // Same colour as the first gradient stop, so the status bar and the header
    // read as one surface. It melts back into the background as the hero
    // scrolls away, so the strip never floats above a flat list.
    val tintBlend = when {
        listState.firstVisibleItemIndex > 0 -> 1f
        headerHeightPx > 0f -> (headerScroll / headerHeightPx).coerceIn(0f, 1f)
        else -> 0f
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .drawWithContent {
                drawContent()
                if (statusBarPx > 0f && tintBlend > 0f) {
                    drawRect(
                        color = background.copy(alpha = tintBlend),
                        topLeft = Offset.Zero,
                        size = Size(size.width, statusBarPx),
                    )
                }
            },
        contentPadding = PaddingValues(bottom = LocalBottomContentInset.current),
    ) {
        item {
            val customCover = com.meoify.music.ui.navigation.LocalLibrary.current.playlistCovers[page.id.removePrefix("VL")]
            val displayPage = if (customCover != null && customCover != page.thumbnailUrl) {
                page.copy(thumbnailUrl = customCover)
            } else {
                page
            }
            DetailHeader(
                page = displayPage,
                kindLabel = kindLabel,
                accent = headerAccent,
                scrollOffset = headerScroll,
                isPlayingPage = isPlayingPage,
                shuffleActive = playerState.shuffle,
                canSave = canSave,
                isSaved = isSaved,
                onBack = onBack,
                onPlay = {
                    if (isCurrentPage) {
                        actions.togglePlayPause()
                    } else if (displayedTracks.isNotEmpty()) {
                        actions.playTracks(displayedTracks, 0, page.title)
                    }
                },
                onShuffle = {
                    if (isCurrentPage) {
                        actions.toggleShuffle()
                    } else if (displayedTracks.isNotEmpty()) {
                        if (!playerState.shuffle) actions.toggleShuffle()
                        actions.playShuffled(displayedTracks, page.title)
                    }
                },
                onSave = {
                    locallyToggledSaved = !isSaved
                    actions.toggleSavePlaylist(page)
                },
                onMenu = { showMenu = true },
                onHeightChange = { headerHeightPx = it.height.toFloat() },
            )
        }

        if (!page.description.isNullOrBlank()) {
            item {
                Text(
                    text = page.description.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }

        if (page.tracks.isEmpty() && page.sections.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Nothing here yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Songs you save will show up here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (displayedTracks.isNotEmpty()) {
            item(key = "tracks_section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Tracks",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (canSortPlaylist) {
                        Surface(
                            onClick = { showTrackSortSheet = true },
                            shape = CircleShape,
                            color = if (trackSort == PlaylistTrackSort.DEFAULT) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = "Sort songs by",
                                    tint = if (trackSort == PlaylistTrackSort.DEFAULT) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = if (trackSort == PlaylistTrackSort.DEFAULT) {
                                        "Sort"
                                    } else {
                                        trackSort.label
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (trackSort == PlaylistTrackSort.DEFAULT) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                )
                            }
                        }
                    }
                }
            }
            itemsIndexed(displayedTracks, key = { idx, track -> "${trackSort.name}_${track.id}_$idx" }) { idx, track ->
                TrackCard(
                    track = track,
                    isCurrent = currentTrackId == track.id,
                    onClick = { actions.playTracks(displayedTracks, idx, page.title) },
                    onMoreClick = { actions.openTrackMenu(
                        track,
                        when {
                            isLikedPage -> "liked"
                            localPlaylistId != null -> localPlaylistId
                            page.kind == MediaKind.PLAYLIST -> page.id
                            else -> null
                        },
                    ) },
                    onSwipeRight = if (swipeRightToQueue) {
                        { actions.addToQueue(track) }
                    } else {
                        null
                    },
                    shape = connectedVerticalItemShape(idx, displayedTracks.size),
                )
            }
        }

        page.sections.forEach { section ->
            item { SectionHeader(title = section.title) }
            if (section.items.isNotEmpty()) {
                val isBrowseCategories = section.items.all { it.kind == MediaKind.BROWSE }
                if (isBrowseCategories) {
                    val rows = section.items.chunked(2)
                    itemsIndexed(rows, key = { rowIdx, _ -> "${section.title}_cat_row_$rowIdx" }) { rowIdx, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            row.forEachIndexed { colIdx, card ->
                                val tileShape = connectedGridItemShape(
                                    row = rowIdx,
                                    col = colIdx,
                                    rows = rows.size,
                                    cols = 2,
                                    outer = 18.dp,
                                    inner = 6.dp,
                                )
                                Surface(
                                    onClick = {
                                        actions.openBrowse(card.id, card.browseParams, card.title, page.title)
                                    },
                                    shape = tileShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Text(
                                            text = card.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            itemsIndexed(section.items, key = { idx, it -> "${it.id}_$idx" }) { idx, card ->
                                when (card.kind) {
                                    MediaKind.ARTIST -> ArtistCard(card = card, onClick = { actions.openArtist(card.id) })
                                    else -> MediaCard(
                                        card = card,
                                        onClick = {
                                            when (card.kind) {
                                                MediaKind.ALBUM -> actions.openAlbum(card.id)
                                                MediaKind.PLAYLIST, MediaKind.MIX -> actions.openPlaylist(card.id)
                                                MediaKind.BROWSE -> actions.openBrowse(
                                                    card.id,
                                                    card.browseParams,
                                                    card.title,
                                                    page.title,
                                                )
                                                else -> actions.search(card.title)
                                            }
                                        },
                                        width = 150.dp,
                                        shape = connectedHorizontalItemShape(idx, section.items.size),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (section.tracks.isNotEmpty()) {
                itemsIndexed(section.tracks, key = { idx, track -> "${section.title}_${track.id}_$idx" }) { idx, track ->
                    TrackCard(
                        track = track,
                        isCurrent = currentTrackId == track.id,
                        onClick = { actions.playTracks(section.tracks, idx, section.title) },
                        onMoreClick = { actions.openTrackMenu(
                            track,
                            when {
                                isLikedPage -> "liked"
                                localPlaylistId != null -> localPlaylistId
                                page.kind == MediaKind.PLAYLIST -> page.id
                                else -> null
                            },
                        ) },
                        onSwipeRight = if (swipeRightToQueue) {
                            { actions.addToQueue(track) }
                        } else {
                            null
                        },
                        shape = connectedVerticalItemShape(idx, section.tracks.size),
                    )
                }
            }
        }

        item { Spacer(Modifier.height(28.dp)) }
    }

    if (showTrackSortSheet) {
        @OptIn(ExperimentalMaterial3Api::class)
        ModalBottomSheet(
            onDismissRequest = { showTrackSortSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Sort songs by",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
                val sorts = PlaylistTrackSort.entries
                sorts.forEachIndexed { idx, option ->
                    val selected = trackSort == option
                    Surface(
                        onClick = {
                            trackSort = option
                            showTrackSortSheet = false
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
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
                            if (selected) {
                                Icon(
                                    imageVector = MeoifyIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDownloadSheet) {
        DownloadOptionsSheet(
            title = page.title,
            trackCount = page.tracks.size,
            allDownloaded = allDownloaded,
            canTrack = downloadPlaylistId != null,
            isTracked = isTracked,
            onDismiss = { showDownloadSheet = false },
            onDownloadAll = {
                actions.downloadTracks(page.tracks, page.title, downloadPlaylistId)
                showDownloadSheet = false
            },
            onRemoveAll = {
                page.tracks.forEach { actions.removeDownloaded(it.id) }
                showDownloadSheet = false
            },
            onTrack = {
                actions.trackPlaylistDownloads(page.id, page.title, page.tracks)
                showDownloadSheet = false
            },
            onUntrack = {
                actions.untrackPlaylistDownloads(page.id)
                showDownloadSheet = false
            },
        )
    }

    if (showMenu) {
        val playlistLink = if (localPlaylistId == null && !isLikedPage) {
            "https://music.youtube.com/playlist?list=${page.id.removePrefix("VL")}"
        } else {
            null
        }
        val menuSubtitle = if (page.kind == MediaKind.PLAYLIST) {
            val totalMs = page.tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
            listOfNotNull(
                "${page.tracks.size} ${if (page.tracks.size == 1) "song" else "songs"}".takeIf { page.tracks.isNotEmpty() },
                durationLabel(totalMs),
                page.views,
                page.privacy?.lowercase()?.replaceFirstChar { it.uppercase() },
            ).joinToString(" • ").ifBlank { null }
        } else {
            page.subtitle
        }
        val menuCover = com.meoify.music.ui.navigation.LocalLibrary.current.playlistCovers[page.id.removePrefix("VL")]
            ?: page.thumbnailUrl
        PlaylistActionSheet(
            title = page.title,
            subtitle = menuSubtitle,
            artworkUrl = menuCover,
            canEdit = canEdit,
            canSave = canSave,
            canDelete = canDelete,
            canDownload = page.tracks.isNotEmpty() && page.kind != MediaKind.ARTIST,
            hasTracks = page.tracks.isNotEmpty(),
            isPodcast = isPodcastPage,
            onDismiss = { showMenu = false },
            onPlayNext = {
                showMenu = false
                actions.playNextTracks(page.tracks)
            },
            onShare = {
                showMenu = false
                val text = buildString {
                    append(page.title)
                    playlistLink?.let { append("\n").append(it) }
                    append("\n")
                    append("${page.tracks.size} ${if (page.tracks.size == 1) "song" else "songs"}")
                }
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(send, "Share playlist"))
                }
            },
            onShuffle = {
                showMenu = false
                actions.playShuffled(page.tracks, page.title)
            },
            onStartMix = {
                showMenu = false
                page.tracks.firstOrNull()?.let { seed ->
                    actions.playFromSearch(seed, page.tracks)
                }
            },
            onEdit = {
                showMenu = false
                showEdit = true
            },
            onAddToQueue = {
                showMenu = false
                actions.addTracksToQueue(page.tracks)
            },
            onDownloads = {
                showMenu = false
                showDownloadSheet = true
            },
            onSave = {
                showMenu = false
                if (isPodcastPage && !isSignedIn) {
                    (context.applicationContext as MeoifyApplication).container.library.savePlaylist(
                        name = page.title,
                        tracks = page.tracks,
                        coverUrl = page.thumbnailUrl,
                        isMix = false,
                        creator = null,
                        sourceId = page.id.removePrefix("VL").let { bare ->
                            if (bare.startsWith("MPSP", ignoreCase = true)) bare else "MPSP_$bare"
                        },
                    )
                    actions.showSnackbar("Saved to Podcasts")
                } else {
                    actions.savePlaylist(page.title, page.tracks)
                }
            },
            onDelete = {
                showMenu = false
                showDelete = true
            },
        )
    }

    if (showEdit) {
        val isLocal = localPlaylistId != null
        PlaylistEditorSheet(
            title = page.title,
            description = page.description.orEmpty(),
            privacy = page.privacy ?: "PRIVATE",
            comments = page.comments ?: "ON",
            artworkUrl = page.thumbnailUrl,
            editableDescription = !isLocal,
            editablePrivacy = !isLocal,
            editableComments = !isLocal,
            onDismiss = { showEdit = false },
            onSave = { edit: PlaylistEdit ->
                val local = localId
                if (local != null) {
                    actions.editPlaylist(local, edit)
                    page = page.copy(
                        title = edit.title,
                        thumbnailUrl = edit.artworkUri ?: page.thumbnailUrl,
                    )
                } else {
                    actions.editPlaylist(page.id, edit)
                    page = page.copy(
                        title = edit.title,
                        description = edit.description.ifBlank { null },
                        privacy = edit.privacy,
                        comments = edit.comments,
                        thumbnailUrl = edit.artworkUri ?: page.thumbnailUrl,
                    )
                }
                showEdit = false
            },
        )
    }

    if (showSave) {
        AlertDialog(
            onDismissRequest = { showSave = false },
            title = { Text("Add to library?") },
            text = {
                Text(
                    "“${page.title}” will be saved to your library with " +
                        "${page.tracks.size} ${if (page.tracks.size == 1) "song" else "songs"}.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    actions.savePlaylist(page.title, page.tracks)
                    actions.showSnackbar("Saved “${page.title}” to your library")
                    showSave = false
                }) { Text("Add") }
            },
            dismissButton = {
                FilledTonalButton(
                    onClick = { showSave = false },
                    shape = RoundedCornerShape(50),
                ) { Text("Cancel") }
            },
        )
    }

    if (showDelete && canDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete playlist?") },
            text = { Text("“${page.title}” will be removed from your library. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    actions.deletePlaylist(page.id)
                    showDelete = false
                    onBack()
                }) { Text("Delete") }
            },
            dismissButton = {
                FilledTonalButton(
                    onClick = { showDelete = false },
                    shape = RoundedCornerShape(50),
                ) { Text("Cancel") }
            },
        )
    }
}

/**
 * The playlist/album/artist hero.
 *
 * The header background starts directly below the status bar; [DetailContent]
 * paints the status bar with the same colour, so the two read as one surface.
 * Artwork, a tonal kind pill, the title, stat pills and the primary actions
 * follow in that order, tinted by the cover's dominant colour.
 */
@Composable
private fun DetailHeader(
    page: DetailPage,
    kindLabel: String,
    accent: Color,
    scrollOffset: Float,
    isPlayingPage: Boolean,
    shuffleActive: Boolean,
    canSave: Boolean,
    isSaved: Boolean,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onSave: () -> Unit,
    onMenu: () -> Unit,
    onHeightChange: (androidx.compose.ui.unit.IntSize) -> Unit,
) {
    val background = MaterialTheme.colorScheme.background
    val totalMs = page.tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
    val coverScale = 1f + (scrollOffset / 2400f).coerceIn(0f, 0.07f)
    val coverShape = if (page.roundArt || page.kind == MediaKind.ARTIST) {
        CircleShape
    } else {
        RoundedCornerShape(34.dp)
    }
    val kindIcon = when (page.kind) {
        MediaKind.ALBUM -> MeoifyIcons.Album
        MediaKind.ARTIST -> MeoifyIcons.Person
        else -> MeoifyIcons.LibraryMusic
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged(onHeightChange)
            .background(
                Brush.verticalGradient(
                    0f to accent.copy(alpha = 0.30f),
                    0.55f to background,
                    1f to background,
                ),
            )
            .statusBarsPadding()
            .padding(bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(44.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        CircleShape,
                    ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        MeoifyIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (page.kind != MediaKind.BROWSE) {
                Surface(
                    onClick = onMenu,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                    modifier = Modifier
                        .size(44.dp)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                            CircleShape,
                        ),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.MoreHoriz,
                            contentDescription = "Playlist options",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        if (page.kind == MediaKind.BROWSE) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = page.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Start,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )
            if (!page.subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = page.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                )
            }
            return@Column
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(268.dp)
                    .graphicsLayer {
                        scaleX = coverScale
                        scaleY = coverScale
                    }
                    .background(
                        Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.45f), Color.Transparent),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = coverScale
                        scaleY = coverScale
                    }
                    .size(212.dp)
                    .shadow(
                        elevation = 26.dp,
                        shape = coverShape,
                        clip = false,
                        ambientColor = accent,
                        spotColor = accent,
                    )
                    .clip(coverShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, Color.White.copy(alpha = 0.16f), coverShape),
                contentAlignment = Alignment.Center,
            ) {
                if (page.thumbnailUrl.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(accent, MaterialTheme.colorScheme.surfaceContainerHigh),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = kindIcon,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(80.dp),
                        )
                    }
                } else {
                    ArtworkImage(
                        url = page.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.20f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.border(1.dp, accent.copy(alpha = 0.35f), CircleShape),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = kindIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = kindLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = page.title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.4).sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        )
        if (!page.subtitle.isNullOrBlank() && page.kind != MediaKind.PLAYLIST) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = page.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
            )
        }
        val metaPills = buildList {
            if (page.kind == MediaKind.PLAYLIST) {
                extractPlaylistOwner(page.subtitle)?.let { owner ->
                    add(MeoifyIcons.Person to owner)
                }
            }
            if (page.tracks.isNotEmpty()) {
                add(
                    MeoifyIcons.LibraryMusic to
                        "${page.tracks.size} ${if (page.tracks.size == 1) "song" else "songs"}",
                )
            }
            durationLabel(totalMs)?.let { add(MeoifyIcons.Schedule to it) }
            page.views?.let { add(Icons.Rounded.Visibility to it) }
            page.privacy?.let { privacy ->
                val icon = when (privacy) {
                    "PUBLIC" -> MeoifyIcons.Public
                    "UNLISTED" -> Icons.Rounded.Link
                    else -> MeoifyIcons.Lock
                }
                add(icon to privacy.lowercase().replaceFirstChar { it.uppercase() })
            }
        }
        if (metaPills.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                metaPills.forEach { (icon, label) ->
                    MetaPill(
                        icon = icon,
                        label = label,
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        val actionCount = if (canSave) 3 else 2
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Button(
                onClick = onPlay,
                enabled = page.tracks.isNotEmpty(),
                shape = connectedHorizontalItemShape(0, actionCount, outer = 24.dp, inner = 6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(58.dp),
            ) {
                Icon(
                    imageVector = if (isPlayingPage) MeoifyIcons.Pause else MeoifyIcons.PlayArrow,
                    contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                Text(if (isPlayingPage) "Pause" else "Play", fontWeight = FontWeight.Bold)
            }
            HeaderAction(
                onClick = onShuffle,
                icon = MeoifyIcons.Shuffle,
                description = "Shuffle",
                enabled = page.tracks.isNotEmpty(),
                active = shuffleActive,
                shape = connectedHorizontalItemShape(1, actionCount, outer = 24.dp, inner = 6.dp),
            )
            if (canSave) {
                HeaderAction(
                    onClick = onSave,
                    icon = if (isSaved) Icons.Filled.Bookmark else MeoifyIcons.BookmarkBorder,
                    description = if (isSaved) "Saved to library" else "Save to library",
                    active = false,
                    tintOverride = if (isSaved) MaterialTheme.colorScheme.primary else null,
                    shape = connectedHorizontalItemShape(2, actionCount, outer = 24.dp, inner = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun HeaderAction(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean = true,
    active: Boolean = false,
    tintOverride: Color? = null,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp),
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f)
        },
        contentColor = if (active) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.size(58.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = tintOverride ?: androidx.compose.material3.LocalContentColor.current,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun MetaPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(50),
) {
    val frosted = com.meoify.music.ui.navigation.LocalSettings.current.blurDetailHero
    Surface(
        shape = shape,
        color = if (frosted) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
        },
        border = if (frosted) {
            androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.22f),
            )
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "1 hr 12 min" for a header stat, or null when no track reports a duration. */
private enum class PlaylistTrackSort(val label: String) {
    DEFAULT("Default"),
    TITLE("Title A–Z"),
    ARTIST("Artist A–Z"),
    SHORTEST("Shortest"),
    LONGEST("Longest"),
}

private fun isLikedPlaylistId(id: String?): Boolean =
    id == "liked" || id?.removePrefix("VL") == "LM"

private fun durationLabel(ms: Long): String? {
    if (ms <= 0L) return null
    val totalMinutes = (ms + 30_000L) / 60_000L
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "$hours hr $minutes min"
        hours > 0 -> "$hours hr"
        else -> "${minutes.coerceAtLeast(1)} min"
    }
}
