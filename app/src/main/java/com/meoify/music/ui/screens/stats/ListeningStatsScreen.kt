package com.meoify.music.ui.screens.stats

import com.meoify.music.ui.components.MeoifyIcons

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.meoify.music.MeoifyApplication
import com.meoify.music.data.backup.BackupNotifications
import com.meoify.music.data.model.BackupFrequency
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
    val selectedSort = remember(appSettings.statsSort) {
        runCatching { StatsSort.valueOf(appSettings.statsSort) }.getOrDefault(StatsSort.TIME)
    }
    val selectedHeroMetric = remember(appSettings.statsHeroMetric) {
        runCatching { StatsHeroMetric.valueOf(appSettings.statsHeroMetric) }.getOrDefault(StatsHeroMetric.TIME)
    }
    var showWeekActivity by rememberSaveable { mutableStateOf(true) }
    var showRhythm by rememberSaveable { mutableStateOf(true) }
    var showTopAlbums by rememberSaveable { mutableStateOf(true) }
    var showRecentPlays by rememberSaveable { mutableStateOf(true) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showShareStatsSheet by remember { mutableStateOf(false) }
    var showGistDialog by remember { mutableStateOf(false) }
    var showGistScheduleSheet by remember { mutableStateOf(false) }
    var gistBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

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
                                    imageVector = MeoifyIcons.Share,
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
                                    imageVector = MeoifyIcons.Tune,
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
                ListeningHeroCard(
                    state = state,
                    range = selectedRange,
                    heroMetric = selectedHeroMetric,
                )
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
                                    imageVector = MeoifyIcons.Refresh,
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
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                        TopArtistSpotlight(
                            artist = state.topArtists.first(),
                            sort = selectedSort,
                        )
                    }
                    if (state.topArtists.size > 1) {
                        val restArtists = state.topArtists.drop(1)
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                restArtists.forEachIndexed { index, artist ->
                                    TopArtistRow(
                                        rank = index + 2,
                                        artist = artist,
                                        sort = selectedSort,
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
                            subtitle = if (selectedSort == StatsSort.TIME) {
                                "Sorted by listening time · tap to play."
                            } else {
                                "Sorted by total plays · tap to play."
                            },
                        )
                    }
                    val firstTrackItem = state.topTracks.first()
                    item {
                        val firstTrack = firstTrackItem.track
                        TopTrackSpotlight(
                            track = firstTrackItem,
                            sort = selectedSort,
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
                                        sort = selectedSort,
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
                            subtitle = if (selectedSort == StatsSort.TIME) {
                                "Sorted by listening time."
                            } else {
                                "Sorted by total plays."
                            },
                        )
                    }
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp),
                        ) {
                            itemsIndexed(state.topAlbums) { index, album ->
                                TopAlbumCard(
                                    rank = index + 1,
                                    album = album,
                                    shape = com.meoify.music.ui.components.connectedHorizontalItemShape(
                                        index,
                                        state.topAlbums.size,
                                        outer = 22.dp,
                                        inner = 6.dp,
                                    ),
                                )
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
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.recentPlays.forEachIndexed { idx, recent ->
                                RecentPlayRow(
                                    title = recent.title,
                                    artist = recent.artist,
                                    artworkUrl = recent.artworkUrl,
                                    trailingLabel = "${recent.listenedLabel} · ${formatRelativeStatsTime(recent.playedAtMs)}",
                                    shape = connectedVerticalItemShape(
                                        idx,
                                        state.recentPlays.size,
                                        outer = 20.dp,
                                        inner = 6.dp,
                                    ),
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
                    .verticalScroll(rememberScrollState())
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
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val ranges = StatsRange.entries
                    itemsIndexed(ranges) { _, range ->
                        com.meoify.music.ui.components.PillChip(
                            label = range.label,
                            selected = selectedRange == range,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { app.container.settings.setStatsRange(range.name) },
                        )
                    }
                }

                Text(
                    text = "Overview card metric",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatsHeroMetric.entries.forEach { metric ->
                        com.meoify.music.ui.components.PillChip(
                            label = metric.label,
                            selected = selectedHeroMetric == metric,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { app.container.settings.setStatsHeroMetric(metric.name) },
                            modifier = Modifier.weight(1f),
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val sorts = StatsSort.entries
                    sorts.forEach { sort ->
                        com.meoify.music.ui.components.PillChip(
                            label = sort.label,
                            selected = selectedSort == sort,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { app.container.settings.setStatsSort(sort.name) },
                            modifier = Modifier.weight(1f),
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

                Text(
                    text = "GitHub Gist backup",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val gistConfigured = !appSettings.gistBackupToken.isNullOrBlank()
                if (!gistConfigured) {
                    Surface(
                        onClick = { showGistDialog = true },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Connect GitHub Gist",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Back up & sync stats to a private Gist",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    val lastBackupText = remember(appSettings.gistLastBackupAt, appSettings.gistBackupUsername) {
                        val userPrefix = appSettings.gistBackupUsername
                            ?.takeIf { it.isNotBlank() }
                            ?.let { "@$it • " }
                            .orEmpty()
                        if (appSettings.gistLastBackupAt > 0L) {
                            val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                            "${userPrefix}Last backup: ${fmt.format(Date(appSettings.gistLastBackupAt))}"
                        } else {
                            "${userPrefix}Ready to back up"
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = connectedVerticalItemShape(0, 3, outer = 20.dp, inner = 6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudUpload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appSettings.gistBackupUsername
                                            ?.takeIf { it.isNotBlank() }
                                            ?.let { "GitHub Gist (@$it)" }
                                            ?: "GitHub Gist connected",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = lastBackupText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (gistBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                }
                            }
                        }
                        StatsOptionToggle(
                            title = "Auto backup to Gist",
                            subtitle = "Automatically sync stats in the background",
                            checked = appSettings.gistAutoBackup,
                            shape = connectedVerticalItemShape(1, 3, outer = 20.dp, inner = 6.dp),
                            onCheckedChange = { enabled ->
                                app.container.settings.setGistAutoBackup(enabled)
                            },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            GistActionChip(
                                icon = Icons.Rounded.CloudUpload,
                                label = "Back up",
                                enabled = !gistBusy,
                                shape = com.meoify.music.ui.components.connectedHorizontalItemShape(
                                    0,
                                    3,
                                    outer = 18.dp,
                                    inner = 6.dp,
                                ),
                                onClick = {
                                    gistBusy = true
                                    scope.launch {
                                        val res = app.container.statsGistBackup.backupNow()
                                        gistBusy = false
                                        res.fold(
                                            onSuccess = {
                                                BackupNotifications.showGistBackupComplete(
                                                    context,
                                                    it.totalEvents,
                                                    it.mergedFromRemote,
                                                    it.username,
                                                )
                                                val extra = if (it.mergedFromRemote > 0) " (+${it.mergedFromRemote} merged)" else ""
                                                actions.showSnackbar("Backed up ${it.totalEvents} plays to Gist$extra")
                                            },
                                            onFailure = {
                                                actions.showSnackbar(it.message ?: "Gist backup failed")
                                            },
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            GistActionChip(
                                icon = Icons.Rounded.CloudDownload,
                                label = "Restore",
                                enabled = !gistBusy,
                                shape = com.meoify.music.ui.components.connectedHorizontalItemShape(
                                    1,
                                    3,
                                    outer = 18.dp,
                                    inner = 6.dp,
                                ),
                                onClick = {
                                    gistBusy = true
                                    scope.launch {
                                        val res = app.container.statsGistBackup.restoreNow()
                                        gistBusy = false
                                        res.fold(
                                            onSuccess = {
                                                BackupNotifications.showGistRestoreComplete(
                                                    context,
                                                    it.totalEvents,
                                                    it.mergedFromRemote,
                                                    it.username,
                                                )
                                                actions.showSnackbar("Restored ${it.mergedFromRemote} plays (${it.totalEvents} total)")
                                            },
                                            onFailure = {
                                                actions.showSnackbar(it.message ?: "Gist restore failed")
                                            },
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            GistActionChip(
                                icon = Icons.Rounded.Key,
                                label = "Token",
                                enabled = !gistBusy,
                                shape = com.meoify.music.ui.components.connectedHorizontalItemShape(
                                    2,
                                    3,
                                    outer = 18.dp,
                                    inner = 6.dp,
                                ),
                                onClick = { showGistDialog = true },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (appSettings.gistAutoBackup) {
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                onClick = { showGistScheduleSheet = true },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = MeoifyIcons.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Schedule",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "${appSettings.gistBackupFrequency.label} • Runs automatically when connected",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(
                                        imageVector = MeoifyIcons.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGistScheduleSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showGistScheduleSheet = false },
            sheetState = sheetState,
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
                    text = "Backup schedule",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Runs automatically once per selected period when you open the app with a connection",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val freqs = BackupFrequency.entries.filterNot { it == BackupFrequency.NEVER }
                freqs.forEachIndexed { idx, freq ->
                    val selected = appSettings.gistBackupFrequency == freq
                    val desc = when (freq) {
                        BackupFrequency.DAILY -> "Once every day around 9:00 AM"
                        BackupFrequency.WEEKLY -> "Once every week around 9:00 AM"
                        BackupFrequency.MONTHLY -> "Once every month around 9:00 AM"
                        BackupFrequency.NEVER -> ""
                    }
                    Surface(
                        onClick = {
                            app.container.settings.setGistBackupFrequency(freq)
                            showGistScheduleSheet = false
                        },
                        shape = connectedVerticalItemShape(idx, freqs.size, outer = 20.dp, inner = 6.dp),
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
                                    text = freq.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = desc,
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
                                    imageVector = MeoifyIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGistDialog) {
        var tokenInput by remember { mutableStateOf(appSettings.gistBackupToken.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showGistDialog = false },
            title = { Text("GitHub Gist backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter a GitHub Personal Access Token with the gist scope. Meoify stores your stats in a private (secret) Gist named meoify-stats.json.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("GitHub token") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!appSettings.gistBackupToken.isNullOrBlank()) {
                        Button(
                            onClick = {
                                app.container.settings.clearGistBackup()
                                showGistDialog = false
                                actions.showSnackbar("GitHub Gist disconnected")
                            },
                            shape = RoundedCornerShape(50),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        ) { Text("Disconnect", maxLines = 1) }
                    }
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(
                        onClick = { showGistDialog = false },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    ) { Text("Cancel", maxLines = 1) }
                    Button(
                        onClick = {
                            val trimmed = tokenInput.trim()
                            gistBusy = true
                            showGistDialog = false
                            scope.launch {
                                val res = app.container.statsGistBackup.verifyAndSaveToken(trimmed)
                                gistBusy = false
                                res.fold(
                                    onSuccess = { username ->
                                        actions.showSnackbar("Connected to GitHub as @$username")
                                    },
                                    onFailure = {
                                        app.container.settings.setGistBackupConfig(trimmed)
                                        actions.showSnackbar("Token saved (couldn't fetch username)")
                                    },
                                )
                            }
                        },
                        enabled = tokenInput.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                    ) { Text("Save", maxLines = 1) }
                }
            },
        )
    }
}

@Composable
private fun GistActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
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
