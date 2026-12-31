package com.meoify.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Offline actions for an album or playlist. The header uses one icon; the sheet
 * explains each action so bulk downloads and playlist syncing are discoverable
 * without crowding the page with two labelled buttons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadOptionsSheet(
    title: String,
    trackCount: Int,
    allDownloaded: Boolean,
    canTrack: Boolean,
    isTracked: Boolean,
    onDismiss: () -> Unit,
    onDownloadAll: () -> Unit,
    onRemoveAll: () -> Unit,
    onTrack: () -> Unit,
    onUntrack: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier.padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MeoifyIcons.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Offline options",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val items = buildList {
                if (allDownloaded) {
                    add(
                        OfflineActionItem(
                            icon = MeoifyIcons.Delete,
                            label = "Remove downloads",
                            description = "Delete the offline copies of these $trackCount songs from this device.",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = onRemoveAll,
                        ),
                    )
                } else {
                    add(
                        OfflineActionItem(
                            icon = MeoifyIcons.Download,
                            label = "Download all",
                            description = "Save $trackCount songs for playback without a connection.",
                            onClick = onDownloadAll,
                        ),
                    )
                }
                if (canTrack) {
                    if (isTracked) {
                        add(
                            OfflineActionItem(
                                icon = MeoifyIcons.OfflinePin,
                                label = "Stop keeping offline",
                                description = "Stop downloading songs added later. Songs already saved will stay.",
                                onClick = onUntrack,
                            ),
                        )
                    } else {
                        add(
                            OfflineActionItem(
                                icon = Icons.Rounded.Sync,
                                label = "Keep this playlist offline",
                                description = "Automatically save songs added to this playlist and remove ones deleted from it.",
                                onClick = onTrack,
                            ),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items.forEachIndexed { idx, action ->
                    OfflineAction(
                        icon = action.icon,
                        label = action.label,
                        description = action.description,
                        tint = action.tint,
                        shape = connectedVerticalItemShape(idx, items.size, outer = 20.dp, inner = 6.dp),
                        onClick = action.onClick,
                    )
                }
            }
        }
    }
}

private data class OfflineActionItem(
    val icon: ImageVector,
    val label: String,
    val description: String,
    val tint: Color = Color.Unspecified,
    val onClick: () -> Unit,
)

@Composable
private fun OfflineAction(
    icon: ImageVector,
    label: String,
    description: String,
    tint: Color = Color.Unspecified,
    shape: Shape = RoundedCornerShape(20.dp),
    onClick: () -> Unit,
) {
    val resolvedTint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurface else tint
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = resolvedTint)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = resolvedTint,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
