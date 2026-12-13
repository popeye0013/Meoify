package com.meoify.music.ui.screens.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meoify.music.MeoifyApplication
import com.meoify.music.data.model.Track
import com.meoify.music.data.model.UiState
import com.meoify.music.ui.components.connectedVerticalItemShape
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalBottomContentInset
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.navigation.LocalPlayerState
import com.meoify.music.ui.navigation.LocalSignedIn
import com.meoify.music.util.formatDuration

/**
 * Overview of what the person has been listening to, plus YouTube Music recent
 * listening activity (including Now Playing) when a YouTube account is signed in.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ListeningStatsScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as MeoifyApplication
    val library = LocalLibrary.current
    val actions = LocalAppActions.current
    val playerState = LocalPlayerState.current
    val signedIn = LocalSignedIn.current

    val appSettings by app.container.settings.settings.collectAsStateWithLifecycle()
    val selectedRange = remember(appSettings.statsRange) {
        runCatching { StatsRange.valueOf(appSettings.statsRange) }.getOrDefault(StatsRange.ALL)
    }
    var selectedSort by rememberSaveable { mutableStateOf(StatsSort.TIME) }
    var showWeekActivity by rememberSaveable { mutableStateOf(true) }
    var showRhythm by rememberSaveable { mutableStateOf(true) }
    var showTopAlbums by rememberSaveable { mutableStateOf(true) }
    var showRecentPlays by rememberSaveable { mutableStateOf(true) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showShareStatsSheet by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }

    var ytHistoryRefreshTick by remember { mutableIntStateOf(0) }
    var ytHistoryState by remember { mutableStateOf<UiState<List<Track>>>(UiState.Loading) }

    LaunchedEffect(signedIn, ytHistoryRefreshTick) {
        if (!signedIn) {
            ytHistoryState = UiState.Success(emptyList())
            return@LaunchedEffect
        }
        ytHistoryState = UiState.Loading
        ytHistoryState = runCatching {
            app.container.repository.historyTracks(limit = 20)
        }.fold(
            onSuccess = { UiState.Success(it) },
            onFailure = { UiState.Error(it.message ?: "Couldn't load YouTube Music history.") },
        )
    }

    val state = remember(
        library.listeningHistory,
        library.recent,
        library.liked,
        selectedRange,
        selectedSort,
    ) {
        ListeningStatsEngine.compute(
            events = library.listeningHistory,
            recentFallback = library.recent,
            likedFallback = emptyList(),
            range = selectedRange,
            sort = selectedSort,
        )
    }

    val playableTopTracks = remember(state.topTracks) {
        state.topTracks.mapNotNull { it.track }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 20.dp,
                bottom = LocalBottomContentInset.current + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Statistics",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp),
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Your listening at a glance.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { showShareStatsSheet = true },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share stats to Instagram Story",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Surface(
                            onClick = { showOptionsSheet = true },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "More stats options",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                StatsRangeSelector(
                    selected = selectedRange,
                    onSelect = { app.container.settings.setStatsRange(it.name) },
                )
            }

            item {
                StatsSectionHeader(
                    title = "Listening overview",
                    subtitle = "Total time, plays, and active streak.",
                )
            }
            item {
                ListeningHeroCard(state = state, range = selectedRange)
            }

            if (signedIn) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatsSectionHeader(
                            title = "Recent listening activity",
                            subtitle = "Now playing & your YouTube Music history.",
                        )
                        Surface(
                            onClick = { ytHistoryRefreshTick++ },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh recent activity",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                if (playerState.track != null) {
                    item {
                        NowPlayingActivityCard(
                            playerState = playerState,
                            onClick = actions.openPlayer,
                        )
                    }
                }

                when (val hs = ytHistoryState) {
                    UiState.Loading -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    com.meoify.music.ui.components.ExpressiveLoadingIndicator(modifier = Modifier.size(20.dp))
                                    Text(
                                        text = "Loading YouTube Music activity…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = hs.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { ytHistoryRefreshTick++ }) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        val currentId = playerState.track?.id
                        val items = hs.value.filterNot { it.id == currentId }.take(10)
                        if (items.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    items.forEachIndexed { index, track ->
                                        val rowShape = connectedVerticalItemShape(
                                            index = index,
                                            count = items.size,
                                            outer = 20.dp,
                                            inner = 6.dp,
                                        )
                                        Surface(
                                            shape = rowShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            RecentPlayRow(
                                                title = track.title,
                                                artist = track.subtitle.ifBlank { track.artist.ifBlank { "Unknown artist" } },
                                                artworkUrl = track.thumbnailUrl,
                                                trailingLabel = if (track.durationMs > 0L) {
                                                    formatDuration(track.durationMs)
                                                } else {
                                                    "YT Music"
                                                },
                                                onClick = {
                                                    actions.playTracks(items, index, "Recent listening activity")
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (playerState.track == null) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "No recent YouTube Music plays found yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (playerState.track != null) {
                item {
                    NowPlayingActivityCard(
                        playerState = playerState,
                        onClick = actions.openPlayer,
                    )
                }
            }

            if (!state.hasData) {
                item {
                    if (selectedRange != StatsRange.ALL && library.listeningHistory.isNotEmpty()) {
                        NoPlaysInRangeNotice(
                            onShowAllTime = { app.container.settings.setStatsRange(StatsRange.ALL.name) },
                        )
                    } else {
                        StatsEmptyState()
                    }
                }
            } else {
                if (state.usingRecentFallback) {
                    item { StatsEstimateNote() }
                }

                item {
                    StatsSectionHeader(
                        title = "Highlights",
                        subtitle = "Key averages and listening milestones.",
                    )
                }
                item {
                    StatsHighlightsRow(state = state)
                }

                if (showWeekActivity) {
                    item {
                        StatsSectionHeader(
                            title = "Weekly activity",
                            subtitle = "Daily listening over the last 7 days.",
                        )
                    }
                    item {
                        WeekActivityCard(
                            bars = state.weekBars,
                            weekTotalLabel = state.weekTotalLabel,
                        )
                    }
                }

                if (showRhythm && !state.usingRecentFallback && state.timeSlots.isNotEmpty()) {
                    item {
                        StatsSectionHeader(
                            title = "Listening rhythm",
                            subtitle = "When you listen most during the day.",
                        )
                    }
                    item {
                        ListeningRhythmCard(
                            slots = state.timeSlots,
                            peakBadge = state.peakTimeBadge,
                        )
                    }
                }

                if (state.topArtists.isNotEmpty()) {
                    item {
                        StatsSectionHeader(
                            title = "Top artists",
                            subtitle = if (selectedSort == StatsSort.TIME) {
                                "Sorted by listening time."
                            } else {
                                "Sorted by total plays."
                            },
                        )
                    }
                    item {
                        TopArtistSpotlight(artist = state.topArtists.first())
                    }
                    if (state.topArtists.size > 1) {
                        val restArtists = state.topArtists.drop(1)
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                restArtists.forEachIndexed { index, artist ->
                                    TopArtistRow(
                                        rank = index + 2,
                                        artist = artist,
                                        shape = connectedVerticalItemShape(
                                            index = index,
                                            count = restArtists.size,
                                            outer = 20.dp,
                                            inner = 6.dp,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.topTracks.isNotEmpty()) {
                    item {
                        StatsSectionHeader(
                            title = "Top tracks",
                            subtitle = "Tap any song to play it right away.",
                        )
                    }
                    val firstTrackItem = state.topTracks.first()
                    item {
                        val firstTrack = firstTrackItem.track
                        TopTrackSpotlight(
                            track = firstTrackItem,
                            onClick = if (firstTrack != null && playableTopTracks.isNotEmpty()) {
                                {
                                    val startIndex = playableTopTracks
                                        .indexOfFirst { it.id == firstTrack.id }
                                        .coerceAtLeast(0)
                                    actions.playTracks(playableTopTracks, startIndex, "Top tracks")
                                }
                            } else {
                                null
                            },
                        )
                    }
                    if (state.topTracks.size > 1) {
                        val restTracks = state.topTracks.drop(1)
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                restTracks.forEachIndexed { index, item ->
                                    val track = item.track
                                    TopTrackRow(
                                        rank = index + 2,
                                        track = item,
                                        shape = connectedVerticalItemShape(
                                            index = index,
                                            count = restTracks.size,
                                            outer = 20.dp,
                                            inner = 6.dp,
                                        ),
                                        onClick = if (track != null && playableTopTracks.isNotEmpty()) {
                                            {
                                                val startIndex = playableTopTracks
                                                    .indexOfFirst { it.id == track.id }
                                                    .coerceAtLeast(0)
                                                actions.playTracks(playableTopTracks, startIndex, "Top tracks")
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (showTopAlbums && state.topAlbums.isNotEmpty()) {
                    item {
                        StatsSectionHeader(
                            title = "Top albums",
                            subtitle = "The records behind those plays.",
                        )
                    }
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                        ) {
                            itemsIndexed(state.topAlbums) { index, album ->
                                TopAlbumCard(rank = index + 1, album = album)
                            }
                        }
                    }
                }

                if (showRecentPlays && !signedIn && state.recentPlays.isNotEmpty()) {
                    item {
                        StatsSectionHeader(
                            title = "Recent listening activity",
                            subtitle = "Latest tracks recorded on this device.",
                        )
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.recentPlays.forEach { recent ->
                                RecentPlayRow(
                                    title = recent.title,
                                    artist = recent.artist,
                                    artworkUrl = recent.artworkUrl,
                                    trailingLabel = "${recent.listenedLabel} · ${formatRelativeStatsTime(recent.playedAtMs)}",
                                    onClick = recent.track?.let { track ->
                                        { actions.playTracks(listOf(track), 0, "Recent listening activity") }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showShareStatsSheet) {
        ShareStatsStorySheet(
            state = state,
            range = selectedRange,
            onDismiss = { showShareStatsSheet = false },
            onFeedback = actions.showSnackbar,
        )
    }

    if (showOptionsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showOptionsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Stats options",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )

                Text(
                    text = "Time period",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val ranges = StatsRange.entries
                    ranges.forEachIndexed { idx, range ->
                        com.meoify.music.ui.components.PillChip(
                            label = range.label,
                            selected = selectedRange == range,
                            shape = com.meoify.music.ui.components.connectedHorizontalItemShape(
                                idx,
                                ranges.size,
                                outer = 18.dp,
                                inner = 6.dp,
                            ),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { app.container.settings.setStatsRange(range.name) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                        )
                    }
                }

                Text(
                    text = "Rank top lists by",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val sorts = StatsSort.entries
                    sorts.forEachIndexed { idx, sort ->
                        com.meoify.music.ui.components.PillChip(
                            label = sort.label,
                            selected = selectedSort == sort,
                            shape = com.meoify.music.ui.components.connectedHorizontalItemShape(
                                idx,
                                sorts.size,
                                outer = 18.dp,
                                inner = 6.dp,
                            ),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { selectedSort = sort },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }

                val toggleCount = if (!signedIn) 4 else 3
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatsOptionToggle(
                        title = "Show 7-day activity",
                        subtitle = "Display the daily listening bar chart",
                        checked = showWeekActivity,
                        shape = connectedVerticalItemShape(0, toggleCount, outer = 20.dp, inner = 6.dp),
                        onCheckedChange = { showWeekActivity = it },
                    )
                    StatsOptionToggle(
                        title = "Show listening rhythm",
                        subtitle = "Break down plays by time of day",
                        checked = showRhythm,
                        shape = connectedVerticalItemShape(1, toggleCount, outer = 20.dp, inner = 6.dp),
                        onCheckedChange = { showRhythm = it },
                    )
                    StatsOptionToggle(
                        title = "Show top albums",
                        subtitle = "Include top albums carousel",
                        checked = showTopAlbums,
                        shape = connectedVerticalItemShape(2, toggleCount, outer = 20.dp, inner = 6.dp),
                        onCheckedChange = { showTopAlbums = it },
                    )
                    if (!signedIn) {
                        StatsOptionToggle(
                            title = "Show recent activity",
                            subtitle = "List your latest plays on this device",
                            checked = showRecentPlays,
                            shape = connectedVerticalItemShape(3, toggleCount, outer = 20.dp, inner = 6.dp),
                            onCheckedChange = { showRecentPlays = it },
                        )
                    }
                }

                if (signedIn) {
                    StatsOptionAction(
                        icon = Icons.Rounded.Refresh,
                        title = "Refresh YouTube Music activity",
                        onClick = {
                            showOptionsSheet = false
                            ytHistoryRefreshTick++
                        },
                    )
                }

                StatsOptionAction(
                    icon = Icons.Rounded.DeleteSweep,
                    title = "Clear on-device listening history",
                    onClick = {
                        showOptionsSheet = false
                        confirmClearHistory = true
                    },
                )
            }
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear listening history?") },
            text = {
                Text("This removes your on-device play history used for recents and statistics.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearHistory = false
                        actions.clearRecent()
                        actions.showSnackbar("Listening history cleared")
                    },
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StatsOptionToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun StatsOptionAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun NoPlaysInRangeNotice(onShowAllTime: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
        ) {
            Text(
                text = "No plays in this period",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Nothing was played in the selected range. Your older listening history is still here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = onShowAllTime,
                contentPadding = PaddingValues(horizontal = 0.dp),
            ) {
                Text("Show all time")
            }
        }
    }
}
