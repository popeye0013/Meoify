package com.meoify.music.ui.screens.stats

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meoify.music.MeoifyApplication
import com.meoify.music.data.model.Track
import com.meoify.music.data.model.UiState
import com.meoify.music.data.remote.LastFmClient
import com.meoify.music.ui.components.TrackCard
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalBottomContentInset
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.navigation.LocalPlayerState
import java.util.Locale

private data class ListTrack(
    val title: String,
    val artist: String,
    val album: String?,
    val imageUrl: String?,
    val caption: String?,
    val nowPlaying: Boolean,
    val localTrack: Track? = null,
)

@Composable
fun LastFmStatsScreen() {
    val app = LocalContext.current.applicationContext as MeoifyApplication
    val settings by app.container.settings.settings.collectAsStateWithLifecycle()
    val library = LocalLibrary.current
    val player = LocalPlayerState.current
    val actions = LocalAppActions.current
    val colors = MaterialTheme.colorScheme
    val lastFmConnected = settings.lastfmSessionKey != null
    var state by remember { mutableStateOf<UiState<LastFmClient.UserStats>>(UiState.Loading) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var listMode by remember { mutableStateOf("Recent") }

    LaunchedEffect(refreshKey, lastFmConnected) {
        if (!lastFmConnected) { state = UiState.Loading; return@LaunchedEffect }
        state = UiState.Loading
        state = runCatching { app.container.repository.lastFmStats() }.fold(
            onSuccess = { UiState.Success(it) },
            onFailure = { UiState.Error(it.message?.takeIf(String::isNotBlank) ?: "Couldn't load Last.fm stats.") },
        )
    }
    LaunchedEffect(player.track?.id, lastFmConnected) {
        if (!lastFmConnected || refreshKey == 0 || player.track == null) return@LaunchedEffect
        runCatching { app.container.repository.lastFmStats() }.onSuccess { state = UiState.Success(it) }
    }

    val username = if (lastFmConnected) settings.lastfmUsername ?: "Last.fm" else "Local listening"
    val avatarUrl = listOf(
        settings.accountAvatarUrl,
        settings.localAvatarPath,
        (state as? UiState.Success)?.value?.avatarUrl?.takeIf { lastFmConnected },
    ).firstOrNull { !it.isNullOrBlank() }
    val listeningMs = library.listeningHistory.sumOf { if (it.listenedMs > 0) it.listenedMs else it.durationMs }
    val bottomInset = LocalBottomContentInset.current

    fun localTrackFor(title: String, artist: String): Track? {
        fun matches(t: Track) = t.title.equals(title, true) && t.artist.equals(artist, true)
        return library.recent.firstOrNull(::matches)
            ?: library.liked.firstOrNull(::matches)
            ?: library.playlists.asSequence().flatMap { it.tracks.asSequence() }.firstOrNull(::matches)
            ?: library.listeningHistory.asSequence()
                .filter { it.title.equals(title, true) && it.artist.equals(artist, true) }
                .map { Track(it.trackId, it.title, it.artist, null, it.album, null, it.durationMs, null, it.thumbnailUrl) }
                .firstOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colors.background),
        contentPadding = PaddingValues(bottom = bottomInset),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Statistics", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = colors.onBackground)
                    Text("Your listening at a glance", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Surface(onClick = { refreshKey++ }, shape = CircleShape, color = colors.surfaceContainerHigh, modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Refresh, "Refresh", tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
                }
            }
        }

        if (!lastFmConnected) {
            val history = library.listeningHistory
            val recentRows: List<ListTrack> = history.sortedByDescending { it.timestampMs }
                .distinctBy { e -> "${e.title.trim().lowercase()}::${e.artist.trim().lowercase()}" }.take(50)
                .map { e -> ListTrack(e.title, e.artist, e.album, e.thumbnailUrl, null, false, Track(e.trackId, e.title, e.artist, null, e.album, null, e.durationMs, null, e.thumbnailUrl)) }
            val topRows = history.groupBy { "${it.title.trim().lowercase()}::${it.artist.trim().lowercase()}" }
                .map { (_, items) -> val e = items.maxByOrNull { it.timestampMs }!!; Pair(e, items.size) }
                .sortedByDescending { pair: Pair<com.meoify.music.data.model.ListeningEvent, Int> -> pair.second }.take(50)
                .map { pair -> val e = pair.first; ListTrack(e.title, e.artist, e.album, e.thumbnailUrl, "${formatCount(pair.second)} plays", false, Track(e.trackId, e.title, e.artist, null, e.album, null, e.durationMs, null, e.thumbnailUrl)) }
            val rows = if (listMode == "Recent") recentRows else topRows
            val scrobblesCount = history.size
            val tracksCount = history.distinctBy { e -> "${e.title.trim().lowercase()}::${e.artist.trim().lowercase()}" }.size
            val artistsCount = history.map { e -> e.artist.trim().lowercase() }.filter { it.isNotBlank() }.distinct().size
            val albumsCount = history.mapNotNull { e -> e.album?.trim()?.lowercase()?.takeIf(String::isNotBlank) }.distinct().size
            fun menuTrack(row: ListTrack): Track = row.localTrack ?: Track("", row.title, row.artist, row.album, thumbnailUrl = row.imageUrl)
            fun isCurrent(row: ListTrack): Boolean { val c = player.track ?: return false; if (row.localTrack?.id == c.id) return true; return c.title.equals(row.title, true) && c.artist.equals(row.artist, true) }
            val activeIndex = rows.indexOfFirst(::isCurrent)

            item { StatsHero(username = if (settings.ytCookies != null) "YouTube Music" else "Local profile", listeningMs = listeningMs, scrobbles = scrobblesCount) }
            item { MetricsGrid(tracksCount, artistsCount, albumsCount) }
            item { ListModeChips(listMode = listMode, onSelect = { listMode = it }) }
            if (rows.isEmpty()) item { EmptyState("No listening history yet.") }
            else itemsIndexed(rows) { index, row ->
                val track = menuTrack(row); val active = index == activeIndex
                TrackCard(track = track, isCurrent = active,
                    onClick = { if (track.id.isNotBlank()) actions.playTracks(listOf(track), 0, "Statistics") else actions.openTrackMenu(track, null) },
                    onMoreClick = { actions.openTrackMenu(track, null) },
                    containerColor = if (active) colors.tertiaryContainer else null)
            }
        } else when (val current = state) {
            UiState.Loading -> item { Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            is UiState.Error -> item {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(current.message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { refreshKey++ }) { Text("Retry") }
                }
            }
            is UiState.Success -> {
                val stats = current.value
                val rows = if (listMode == "Recent") {
                    stats.recent.distinctBy { "${it.title.trim().lowercase()}::${it.artist.trim().lowercase()}" }.map { scrobble ->
                        val fallback = stats.tracks.firstOrNull { top -> top.name.equals(scrobble.title, true) && top.artist?.equals(scrobble.artist, true) != false }?.imageUrl
                        ListTrack(scrobble.title, scrobble.artist, scrobble.album, scrobble.imageUrl ?: fallback, if (scrobble.nowPlaying) null else scrobble.playedAt ?: scrobble.album, scrobble.nowPlaying, localTrackFor(scrobble.title, scrobble.artist))
                    }
                } else {
                    stats.tracks.distinctBy { "${it.name.trim().lowercase()}::${(it.artist ?: "").trim().lowercase()}" }.map { track ->
                        ListTrack(track.name, track.artist ?: "Unknown artist", null, track.imageUrl, "${formatCount(track.playCount)} plays", false, localTrackFor(track.name, track.artist ?: "Unknown artist"))
                    }
                }
                fun menuTrack(row: ListTrack): Track = row.localTrack ?: Track("", row.title, row.artist, row.album, thumbnailUrl = row.imageUrl)
                fun isCurrent(row: ListTrack): Boolean { val c = player.track ?: return false; if (row.localTrack?.id == c.id) return true; return c.title.equals(row.title, true) && c.artist.equals(row.artist, true) }
                val activeIndex = rows.indexOfFirst { row -> (listMode == "Recent" && row.nowPlaying) || isCurrent(row) }

                item { StatsHero(username = "@$username", listeningMs = listeningMs, scrobbles = stats.scrobbles) }
                item { MetricsGrid(stats.trackCount, stats.artistCount, stats.albumCount) }
                item { ListModeChips(listMode = listMode, onSelect = { listMode = it }) }
                if (rows.isEmpty()) item { EmptyState(if (listMode == "Recent") "No scrobbles yet." else "No top tracks yet.") }
                else itemsIndexed(rows) { index, row ->
                    val track = menuTrack(row); val active = index == activeIndex
                    TrackCard(track = track, isCurrent = active,
                        onClick = { if (track.id.isNotBlank()) actions.playTracks(listOf(track), 0, "Statistics") else actions.openTrackMenu(track, null) },
                        onMoreClick = { actions.openTrackMenu(track, null) },
                        containerColor = if (active) colors.tertiaryContainer else null)
                }
            }
        }
    }
}

@Composable
private fun StatsHero(username: String, listeningMs: Long, scrobbles: Int) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(28.dp),
        color = colors.primaryContainer,
    ) {
        Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(colors.primaryContainer, colors.tertiaryContainer.copy(alpha = 0.35f))))) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = colors.onPrimaryContainer.copy(alpha = 0.12f)) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Person, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(username, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(formatCount(scrobbles), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Black, color = colors.onPrimaryContainer)
                Text("Total plays", style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer.copy(alpha = 0.78f))
                Spacer(Modifier.height(14.dp))
                Surface(shape = RoundedCornerShape(14.dp), color = colors.surface.copy(alpha = 0.35f)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Headphones, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(formatListeningTime(listeningMs), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.onPrimaryContainer)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricsGrid(tracks: Int, artists: Int, albums: Int) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard("Tracks", formatCount(tracks), Icons.Filled.MusicNote, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f))
        MetricCard("Artists", formatCount(artists), Icons.Filled.Person, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Modifier.weight(1f))
        MetricCard("Albums", formatCount(albums), Icons.Filled.Album, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
    }
}

@Composable
private fun MetricCard(label: String, value: String, icon: ImageVector, container: Color, content: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(22.dp), color = container) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, null, tint = content.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(12.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = content, maxLines = 1)
            Text(label, style = MaterialTheme.typography.bodySmall, color = content.copy(alpha = 0.75f))
        }
    }
}

@Composable
private fun ListModeChips(listMode: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Listening activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        FilterChip(selected = listMode == "Recent", onClick = { onSelect("Recent") }, label = { Text("Recent") }, leadingIcon = { Icon(Icons.Rounded.History, null, Modifier.size(16.dp)) })
        FilterChip(selected = listMode == "Top tracks", onClick = { onSelect("Top tracks") }, label = { Text("Top") }, leadingIcon = { Icon(Icons.Rounded.TrendingUp, null, Modifier.size(16.dp)) })
    }
}

@Composable
private fun EmptyState(text: String) {
    Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Text(text, modifier = Modifier.padding(20.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatCount(value: Int): String = String.format(Locale.US, "%,d", value)

private fun formatListeningTime(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val days = totalMinutes / 1_440L
    val hours = (totalMinutes % 1_440L) / 60L
    val minutes = totalMinutes % 60L
    return buildString {
        if (days > 0) append("${days}d ")
        if (hours > 0 || days > 0) append("${hours}h ")
        append("${minutes}m played")
    }.trim()
}
