package com.meoify.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The playlist action sheet opened by the round three-dot button in the
 * playlist header. Items that cannot apply to the current playlist are hidden
 * instead of being shown disabled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistActionSheet(
    title: String,
    subtitle: String?,
    artworkUrl: String?,
    canEdit: Boolean,
    canSave: Boolean,
    canDelete: Boolean,
    canDownload: Boolean,
    hasTracks: Boolean,
    isPodcast: Boolean = false,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onShare: () -> Unit,
    onShuffle: () -> Unit,
    onStartMix: () -> Unit,
    onEdit: () -> Unit,
    onAddToQueue: () -> Unit,
    onDownloads: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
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
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!artworkUrl.isNullOrBlank()) {
                        ArtworkImage(
                            url = artworkUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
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

            val scheme = MaterialTheme.colorScheme
            data class ActionEntry(
                val icon: androidx.compose.ui.graphics.vector.ImageVector,
                val label: String,
                val subtitle: String,
                val enabled: Boolean = true,
                val iconBg: Color = scheme.surfaceContainerHigh,
                val tint: Color = scheme.onSurface,
                val labelColor: Color = scheme.onSurface,
                val onClick: () -> Unit,
            )
            val entries = buildList {
                add(ActionEntry(Icons.Rounded.PlaylistPlay, "Play next", "Queue right after the current track", hasTracks, scheme.primaryContainer, scheme.onPrimaryContainer, onClick = onPlayNext))
                add(ActionEntry(MeoifyIcons.Share, "Share", "Send a link to this playlist", true, scheme.secondaryContainer, scheme.onSecondaryContainer, onClick = onShare))
                add(ActionEntry(MeoifyIcons.Shuffle, "Shuffle play", "Play all tracks in random order", hasTracks, scheme.tertiaryContainer, scheme.onTertiaryContainer, onClick = onShuffle))
                add(ActionEntry(Icons.Rounded.Radio, "Start mix", "Create a radio mix from these songs", hasTracks, scheme.primaryContainer, scheme.onPrimaryContainer, onClick = onStartMix))
                if (canEdit) {
                    add(ActionEntry(MeoifyIcons.Edit, "Edit playlist", "Rename or update playlist details", true, scheme.secondaryContainer, scheme.onSecondaryContainer, onClick = onEdit))
                }
                add(ActionEntry(MeoifyIcons.QueueMusic, "Add to queue", "Append all tracks to the end of queue", hasTracks, scheme.surfaceContainerHighest, scheme.primary, onClick = onAddToQueue))
                if (canDownload) {
                    add(ActionEntry(MeoifyIcons.Download, "Offline options", "Download or manage offline tracks", true, scheme.tertiaryContainer, scheme.onTertiaryContainer, onClick = onDownloads))
                }
                if (canSave) {
                    add(
                        ActionEntry(
                            Icons.Rounded.LibraryAdd,
                            if (isPodcast) "Add to podcast" else "Add to playlist",
                            if (isPodcast) "Save this podcast to your library" else "Save a copy to your library",
                            true,
                            scheme.primaryContainer,
                            scheme.onPrimaryContainer,
                            onClick = onSave,
                        ),
                    )
                }
                if (canDelete) {
                    add(ActionEntry(MeoifyIcons.Delete, "Delete playlist", "Permanently remove this playlist", true, scheme.errorContainer, scheme.error, scheme.error, onClick = onDelete))
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                entries.forEachIndexed { idx, entry ->
                    SheetAction(
                        icon = entry.icon,
                        label = entry.label,
                        subtitle = entry.subtitle,
                        enabled = entry.enabled,
                        iconBg = entry.iconBg,
                        tint = entry.tint,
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
private fun SheetAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subtitle: String,
    enabled: Boolean = true,
    iconBg: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    shape: Shape = RoundedCornerShape(18.dp),
    onClick: () -> Unit,
) {
    val resolvedBg = if (enabled) iconBg else iconBg.copy(alpha = 0.38f)
    val resolvedTint = if (enabled) tint else tint.copy(alpha = 0.38f)
    val resolvedLabel = if (enabled) labelColor else labelColor.copy(alpha = 0.38f)
    val resolvedSub = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }
    val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh
    androidx.compose.material3.Surface(
        onClick = onClick,
        enabled = enabled,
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
                .background(resolvedBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = resolvedTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = resolvedLabel,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = resolvedSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    }
}
