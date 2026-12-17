package com.meoify.music.ui.components

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meoify.music.data.model.Track
import com.meoify.music.data.remote.Artwork
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalDownloads
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.theme.ArtworkColorCache

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackMenuSheet(
    track: Track,
    playlistId: String? = null,
    onDismiss: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    val actions = LocalAppActions.current
    val library = LocalLibrary.current
    val downloads by LocalDownloads.current.collectAsStateWithLifecycle()
    val isDownloaded = downloads.any { it.track.id == track.id }
    val isLikedContext = playlistId == "liked" || playlistId?.removePrefix("VL") == "LM"
    val liked = library.isLiked(track.id) || isLikedContext
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cover = rememberTrackCover(track)
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary
    val primaryBg = scheme.primaryContainer
    val secondaryBg = scheme.secondaryContainer
    val tertiaryBg = scheme.tertiaryContainer
    val neutralBg = scheme.surfaceContainerHighest

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.surfaceContainerHigh),
                ) {
                    ArtworkImage(
                        url = cover,
                        fallbackUrl = Artwork.songArt(track.thumbnailUrl),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            data class TrackMenuEntry(
                val icon: ImageVector,
                val label: String,
                val subtitle: String,
                val iconBg: Color,
                val iconTint: Color,
                val labelColor: Color = scheme.onSurface,
                val onClick: () -> Unit,
            )
            val entries = buildList {
                add(
                    TrackMenuEntry(
                        icon = if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        label = if (liked) "Remove from Liked Songs" else "Add to Liked Songs",
                        subtitle = if (liked) "Remove this song from your liked collection" else "Save this song to your liked collection",
                        iconBg = primaryBg,
                        iconTint = if (liked) accent else scheme.onPrimaryContainer,
                    ) {
                        actions.toggleLike(track)
                        onDismiss()
                    },
                )
                add(
                    TrackMenuEntry(
                        icon = if (isDownloaded) Icons.Filled.OfflinePin else Icons.Filled.Download,
                        label = if (isDownloaded) "Remove download" else "Download song",
                        subtitle = if (isDownloaded) "Delete offline audio file from device" else "Save for offline playback",
                        iconBg = tertiaryBg,
                        iconTint = scheme.onTertiaryContainer,
                    ) {
                        actions.toggleDownload(track)
                        onDismiss()
                    },
                )
                add(
                    TrackMenuEntry(
                        icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                        label = "Play next",
                        subtitle = "Queue right after the current track",
                        iconBg = secondaryBg,
                        iconTint = scheme.onSecondaryContainer,
                    ) {
                        actions.playNext(track)
                        onDismiss()
                    },
                )
                add(
                    TrackMenuEntry(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        label = "Add to queue",
                        subtitle = "Put this song at the end of the queue",
                        iconBg = neutralBg,
                        iconTint = scheme.onSurface,
                    ) {
                        actions.addToQueue(track)
                        onDismiss()
                    },
                )
                add(
                    TrackMenuEntry(
                        icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                        label = "Add to playlist",
                        subtitle = "Save to one of your playlists",
                        iconBg = primaryBg,
                        iconTint = scheme.onPrimaryContainer,
                    ) {
                        onAddToPlaylist()
                        onDismiss()
                    },
                )
                if (!playlistId.isNullOrBlank() && !isLikedContext) {
                    add(
                        TrackMenuEntry(
                            icon = Icons.Filled.Delete,
                            label = "Remove from this playlist",
                            subtitle = "Delete this song from the playlist",
                            iconBg = scheme.errorContainer,
                            iconTint = scheme.error,
                            labelColor = scheme.error,
                        ) {
                            actions.removeFromPlaylist(playlistId, track)
                            onDismiss()
                        },
                    )
                }
                track.albumId?.let { id ->
                    add(
                        TrackMenuEntry(
                            icon = Icons.Filled.Album,
                            label = "Go to album",
                            subtitle = "View tracks from this release",
                            iconBg = secondaryBg,
                            iconTint = scheme.onSecondaryContainer,
                        ) {
                            actions.openAlbum(id)
                            onDismiss()
                        },
                    )
                }
                track.artistId?.let { id ->
                    add(
                        TrackMenuEntry(
                            icon = Icons.Filled.Person,
                            label = "Go to artist",
                            subtitle = "View artist profile and releases",
                            iconBg = tertiaryBg,
                            iconTint = scheme.onTertiaryContainer,
                        ) {
                            actions.openArtist(id)
                            onDismiss()
                        },
                    )
                }
                add(
                    TrackMenuEntry(
                        icon = Icons.Filled.Share,
                        label = "Share",
                        subtitle = "Send a link to this song",
                        iconBg = neutralBg,
                        iconTint = scheme.onSurface,
                    ) {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "https://music.youtube.com/watch?v=${track.id}\n\n${track.title} — ${track.artist}",
                            )
                        }
                        context.startActivity(Intent.createChooser(send, "Share song"))
                        onDismiss()
                    },
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
            ) {
                entries.forEachIndexed { idx, entry ->
                    MenuItem(
                        icon = entry.icon,
                        label = entry.label,
                        subtitle = entry.subtitle,
                        iconBg = entry.iconBg,
                        iconTint = entry.iconTint,
                        labelColor = entry.labelColor,
                        shape = connectedVerticalItemShape(idx, entries.size, outer = 20.dp, inner = 6.dp),
                        onClick = entry.onClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuItem(
    icon: ImageVector,
    label: String,
    subtitle: String,
    iconBg: Color,
    iconTint: Color,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    shape: Shape = RoundedCornerShape(18.dp),
    onClick: () -> Unit,
) {
    val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh
    androidx.compose.material3.Surface(
        onClick = onClick,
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
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = labelColor,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    }
}
