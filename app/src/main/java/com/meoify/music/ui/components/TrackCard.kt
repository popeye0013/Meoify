package com.meoify.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meoify.music.data.remote.Artwork
import com.meoify.music.data.model.Track
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.util.formatDuration

/**
 * Song row wrapped in a tonal card, with artwork, a now-playing marker and the
 * track menu. Shared by playlist pages and search results so a song looks the
 * same wherever it appears.
 *
 * When [onSwipeRight] is set, dragging the row to the right adds the song to the
 * queue. The row snaps back afterwards instead of being dismissed: the gesture
 * is a shortcut, not a removal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackCard(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    showArtwork: Boolean = true,
    showDuration: Boolean = true,
    onSwipeRight: (() -> Unit)? = null,
    containerColor: Color? = null,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
    shape: Shape = RoundedCornerShape(18.dp),
) {
    if (onSwipeRight == null) {
        TrackCardBody(
            track = track,
            isCurrent = isCurrent,
            onClick = onClick,
            onMoreClick = onMoreClick,
            modifier = modifier,
            showArtwork = showArtwork,
            showDuration = showDuration,
            containerColor = containerColor,
            horizontalPadding = horizontalPadding,
            shape = shape,
        )
        return
    }

    val haptic = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.StartToEnd) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onSwipeRight()
            }
            // Never actually dismiss the row, so it springs back into place.
            false
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.fillMaxWidth(),
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = false,
        backgroundContent = {
            val swiping = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd ||
                dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            val swipeFraction = if (swiping) dismissState.progress.coerceIn(0f, 1f) else 0f
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPadding, vertical = 2.dp)
                    .clip(shape)
                    .background(
                        if (swipeFraction > 0f) {
                            MaterialTheme.colorScheme.primaryContainer.copy(
                                alpha = (0.2f + swipeFraction * 0.8f).coerceIn(0f, 1f),
                            )
                        } else {
                            Color.Transparent
                        },
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (swipeFraction > 0f) {
                    Row(
                        modifier = Modifier.padding(start = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(
                                alpha = swipeFraction.coerceIn(0f, 1f),
                            ),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Add to queue",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(
                                alpha = swipeFraction.coerceIn(0f, 1f),
                            ),
                        )
                    }
                }
            }
        },
    ) {
        TrackCardBody(
            track = track,
            isCurrent = isCurrent,
            onClick = onClick,
            onMoreClick = onMoreClick,
            showArtwork = showArtwork,
            showDuration = showDuration,
            containerColor = containerColor,
            horizontalPadding = horizontalPadding,
            shape = shape,
        )
    }
}

@Composable
private fun TrackCardBody(
    track: Track,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    showArtwork: Boolean = true,
    showDuration: Boolean = true,
    containerColor: Color? = null,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp,
    shape: Shape = RoundedCornerShape(18.dp),
) {
    val cover = rememberTrackCover(track)
    val actions = LocalAppActions.current
    val settings = com.meoify.music.ui.navigation.LocalSettings.current
    val glassOn = settings.blurCards
    val glassDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glassAlpha = (0.64f - ((settings.blurIntensity - 12) / 48f) * 0.28f).coerceIn(0.36f, 0.64f)
    val baseColor = containerColor ?: MaterialTheme.colorScheme.surfaceContainerHigh
    val resolvedColor = if (glassOn) baseColor.copy(alpha = glassAlpha) else baseColor
    Surface(
        onClick = { if (isCurrent) actions.openPlayer() else onClick() },
        shape = shape,
        color = resolvedColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = if (glassOn) {
            androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                brush = androidx.compose.ui.graphics.Brush.linearGradient(
                    if (glassDark) {
                        listOf(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.26f), androidx.compose.ui.graphics.Color.White.copy(alpha = 0.06f))
                    } else {
                        listOf(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.72f), MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f))
                    },
                ),
            )
        } else {
            null
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .then(
                    if (glassOn) {
                        Modifier.background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(
                                    androidx.compose.ui.graphics.Color.White.copy(alpha = if (glassDark) 0.08f else 0.28f),
                                    androidx.compose.ui.graphics.Color.Transparent,
                                ),
                            ),
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showArtwork) {
                Box(modifier = Modifier.size(46.dp)) {
                    ArtworkImage(
                        url = cover,
                        fallbackUrl = Artwork.songArt(track.thumbnailUrl) ?: track.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    )
                    if (isCurrent) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.42f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            NowPlayingBars(tint = androidx.compose.ui.graphics.Color.White)
                        }
                    }
                    DownloadedBadge(
                        trackId = track.id,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(
                    track.artist.takeIf { it.isNotBlank() },
                    track.album?.takeIf { it.isNotBlank() },
                ).joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (showDuration && track.durationMs > 0) {
                Text(
                    text = formatDuration(track.durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            IconButton(onClick = onMoreClick, modifier = Modifier.size(38.dp)) {
                Icon(
                    MeoifyIcons.MoreVert,
                    contentDescription = "More options for ${track.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
