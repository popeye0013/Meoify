package com.meoify.music.ui.screens.player

import com.meoify.music.ui.components.MeoifyIcons

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meoify.music.ui.navigation.LocalDownloads
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.meoify.music.ui.components.connectedHorizontalItemShape
import com.meoify.music.ui.components.connectedVerticalItemShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meoify.music.data.remote.Artwork
import com.meoify.music.data.model.StreamDetails
import com.meoify.music.data.model.Track
import com.meoify.music.playback.SleepTimerOption
import com.meoify.music.playback.SleepTimerState
import com.meoify.music.ui.components.ArtworkImage
import com.meoify.music.ui.components.rememberTrackCover
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.theme.ArtworkColorCache
import com.meoify.music.util.formatDuration

/**
 * The now-playing three-dot menu, presented as a modal sheet instead of a small
 * dropdown. It keeps the player actions (share, video, sleep timer) and adds
 * like/playlist shortcuts plus a readable song-details section.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NowPlayingSheet(
    track: Track,
    source: String,
    streamDetails: StreamDetails?,
    sleepTimer: SleepTimerState,
    sleepLeftMinutes: Int?,
    lyricsPreviewEnabled: Boolean,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleLyricsPreview: () -> Unit,
    onOpenVideo: () -> Unit,
    onSleepTimer: () -> Unit,
) {
    val actions = LocalAppActions.current
    val library = LocalLibrary.current
    val haptic = LocalHapticFeedback.current
    val cover = rememberTrackCover(track)
    val liked = library.isLiked(track.id)
    val downloads by LocalDownloads.current.collectAsStateWithLifecycle()
    val isDownloaded = downloads.any { it.track.id == track.id }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDetails by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary
    val primaryBg = scheme.primaryContainer
    val secondaryBg = scheme.secondaryContainer
    val tertiaryBg = scheme.tertiaryContainer
    val neutralBg = scheme.surfaceContainerHighest

    // Close the sheet first so the next surface (queue, timer, link) opens on a
    // clean stack rather than behind a still-animating sheet.
    fun closeThen(block: () -> Unit) {
        onDismiss()
        block()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    ArtworkImage(
                        url = cover,
                        fallbackUrl = Artwork.songArt(track?.thumbnailUrl),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.6.sp,
                        color = accent,
                    )
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist.ifBlank { "Unknown artist" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                QuickAction(
                    icon = if (liked) Icons.Filled.Favorite else MeoifyIcons.FavoriteBorder,
                    label = if (liked) "Liked" else "Like",
                    active = liked,
                    accent = accent,
                    iconBg = primaryBg,
                    shape = connectedHorizontalItemShape(0, 4, outer = 20.dp, inner = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    actions.toggleLike(track)
                }
                QuickAction(
                    icon = MeoifyIcons.LibraryMusic,
                    label = "Add to playlist",
                    accent = accent,
                    iconBg = secondaryBg,
                    shape = connectedHorizontalItemShape(1, 4, outer = 20.dp, inner = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    closeThen(onAddToPlaylist)
                }
                QuickAction(
                    icon = MeoifyIcons.Share,
                    label = "Share",
                    accent = accent,
                    iconBg = neutralBg,
                    shape = connectedHorizontalItemShape(2, 4, outer = 20.dp, inner = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    closeThen(onShare)
                }
                val sleepTimed = sleepTimer.option as? SleepTimerOption.AfterMinutes
                val endsAt = sleepTimer.endsAtMs
                var liveNowMs by remember(endsAt) { mutableStateOf(System.currentTimeMillis()) }
                LaunchedEffect(endsAt) {
                    if (endsAt == null) return@LaunchedEffect
                    while (true) {
                        liveNowMs = System.currentTimeMillis()
                        if (liveNowMs >= endsAt) break
                        kotlinx.coroutines.delay(1_000L)
                    }
                }
                val sleepRemainingMs = if (sleepTimed != null && endsAt != null) {
                    (endsAt - liveNowMs).coerceAtLeast(0L)
                } else {
                    0L
                }
                val sleepTotalMs = (sleepTimed?.minutes ?: 0).toLong() * 60_000L
                val sleepProgress = if (sleepTotalMs > 0L) {
                    (sleepRemainingMs.toFloat() / sleepTotalMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val sleepLabel = if (sleepTimed != null && endsAt != null) {
                    val totalSec = (sleepRemainingMs / 1000L).toInt()
                    val m = totalSec / 60
                    val s = totalSec % 60
                    String.format(java.util.Locale.US, "%d:%02d", m, s)
                } else {
                    "Sleep"
                }
                QuickAction(
                    icon = MeoifyIcons.Timer,
                    label = sleepLabel,
                    active = sleepTimer.isActive,
                    progress = if (sleepTimed != null && endsAt != null) sleepProgress else null,
                    accent = accent,
                    iconBg = tertiaryBg,
                    shape = connectedHorizontalItemShape(3, 4, outer = 20.dp, inner = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    closeThen(onSleepTimer)
                }
            }

            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SheetAction(
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    label = "Play next",
                    supporting = "Skip to the next song in your queue",
                    iconBg = primaryBg,
                    tint = scheme.onPrimaryContainer,
                    shape = connectedVerticalItemShape(0, 7, outer = 20.dp, inner = 6.dp),
                ) {
                    closeThen { actions.skipNext() }
                }
                SheetAction(
                    icon = MeoifyIcons.QueueMusic,
                    label = "Add to queue",
                    supporting = "Put this song at the end of the queue",
                    iconBg = secondaryBg,
                    tint = scheme.onSecondaryContainer,
                    shape = connectedVerticalItemShape(1, 7, outer = 20.dp, inner = 6.dp),
                ) {
                    closeThen { actions.addToQueue(track) }
                }
                SheetAction(
                    icon = if (isDownloaded) MeoifyIcons.OfflinePin else MeoifyIcons.Download,
                    label = if (isDownloaded) "Remove download" else "Download song",
                    supporting = if (isDownloaded) "Delete offline audio file from device" else "Save for offline playback",
                    iconBg = tertiaryBg,
                    tint = scheme.onTertiaryContainer,
                    shape = connectedVerticalItemShape(2, 7, outer = 20.dp, inner = 6.dp),
                ) {
                    closeThen { actions.toggleDownload(track) }
                }
                SheetAction(
                    icon = Icons.Rounded.VideoLibrary,
                    label = "Open video",
                    supporting = "Watch on YouTube Music",
                    iconBg = tertiaryBg,
                    tint = scheme.onTertiaryContainer,
                    shape = connectedVerticalItemShape(3, 7, outer = 20.dp, inner = 6.dp),
                ) {
                    closeThen(onOpenVideo)
                }
                SheetAction(
                    icon = Icons.Rounded.Lyrics,
                    label = if (lyricsPreviewEnabled) "Lyrics on" else "Lyrics off",
                    supporting = "Show synced lyrics on Now Playing",
                    iconBg = primaryBg,
                    tint = if (lyricsPreviewEnabled) accent else scheme.onPrimaryContainer,
                    shape = connectedVerticalItemShape(4, 7, outer = 20.dp, inner = 6.dp),
                ) {
                    closeThen(onToggleLyricsPreview)
                }
                SheetAction(
                    icon = MeoifyIcons.Timer,
                    label = "Sleep timer",
                    supporting = when (sleepTimer.option) {
                        SleepTimerOption.Off -> "Stop playback automatically"
                        is SleepTimerOption.AfterMinutes -> sleepLeftMinutes?.let { "$it min left" }
                            ?: "Stop playback automatically"
                        SleepTimerOption.EndOfTrack -> "End of current track"
                        SleepTimerOption.EndOfQueue -> "End of current queue"
                    },
                    iconBg = tertiaryBg,
                    tint = if (sleepTimer.isActive) accent else scheme.onTertiaryContainer,
                    shape = connectedVerticalItemShape(5, 7, outer = 20.dp, inner = 6.dp),
                ) {
                    closeThen(onSleepTimer)
                }
                SheetAction(
                    icon = Icons.Rounded.Info,
                    label = "Song details",
                    supporting = "Title, artist, album and more",
                    iconBg = neutralBg,
                    tint = scheme.onSurface,
                    shape = connectedVerticalItemShape(6, 7, outer = 20.dp, inner = 6.dp),
                ) {
                    showDetails = true
                }
            }
        }
    }

    if (showDetails) {
        val detailsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDetails = false },
            sheetState = detailsSheetState,
            containerColor = scheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Song details",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )

                // Track header card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = scheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ArtworkImage(
                            url = cover,
                            contentDescription = track.title,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = track.artist.ifBlank { "Unknown artist" },
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Connected metadata cards
                val trackRows = buildList<Triple<String, String, (() -> Unit)?>> {
                    add(Triple("Title", track.title, null))
                    add(
                        Triple(
                            "Artist",
                            track.artist.ifBlank { "Unknown artist" },
                            track.artistId?.let { id ->
                                { showDetails = false; closeThen { actions.openArtist(id) } }
                            },
                        ),
                    )
                    track.album?.takeIf { it.isNotBlank() }?.let { album ->
                        add(
                            Triple(
                                "Album",
                                album,
                                track.albumId?.let { id ->
                                    { showDetails = false; closeThen { actions.openAlbum(id) } }
                                },
                            ),
                        )
                    }
                    add(
                        Triple(
                            "Duration",
                            if (track.durationMs > 0) formatDuration(track.durationMs, showHours = true) else "—",
                            null,
                        ),
                    )
                    track.plays?.takeIf { it.isNotBlank() }?.let { plays ->
                        add(Triple("Plays", plays, null))
                    }
                    add(Triple("Explicit", if (track.explicit) "Yes" else "No", null))
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    trackRows.forEachIndexed { idx, (label, value, onClick) ->
                        Surface(
                            onClick = { onClick?.invoke() },
                            enabled = onClick != null,
                            shape = connectedVerticalItemShape(idx, trackRows.size, outer = 20.dp, inner = 6.dp),
                            color = scheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.width(84.dp),
                                )
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (onClick != null) scheme.primary else scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                if (onClick != null) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Connected technical/source cards
                val techRows = buildList<Pair<String, String>> {
                    add("Video ID" to track.id)
                    add("Source" to source.ifBlank { "—" })
                    if (streamDetails != null) {
                        add("Stream" to streamDetails.summary)
                        if (streamDetails.note != null) {
                            add("Note" to streamDetails.note!!)
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    techRows.forEachIndexed { idx, (label, value) ->
                        Surface(
                            shape = connectedVerticalItemShape(idx, techRows.size, outer = 20.dp, inner = 6.dp),
                            color = scheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.width(84.dp),
                                )
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                FilledTonalButton(
                    onClick = { showDetails = false },
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) { Text("Close", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    progress: Float? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    iconBg: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "sleep_ring_progress",
    )
    Column(
        modifier = modifier
            .clip(shape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (active) {
                        if (progress != null) accent.copy(alpha = 0.16f) else accent
                    } else {
                        iconBg
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (progress != null) {
                val trackColor = accent.copy(alpha = 0.25f)
                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 3.5.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                    val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
                    )
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = stroke,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        ),
                    )
                }
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) {
                    if (progress != null) accent else MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SheetAction(
    icon: ImageVector,
    label: String,
    supporting: String,
    iconBg: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(14.dp),
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = shape,
        color = cardBg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = MeoifyIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp),
        )
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val rowModifier = Modifier
        .fillMaxWidth()
        .then(
            if (onClick != null) {
                Modifier
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                    .padding(horizontal = 8.dp)
            } else {
                Modifier.padding(horizontal = 20.dp)
            },
        )
        .padding(vertical = 9.dp)
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (onClick != null) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (onClick != null) {
            Icon(
                imageVector = MeoifyIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
