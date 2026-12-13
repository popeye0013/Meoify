package com.meoify.music.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meoify.music.data.model.PlaylistEdit
import java.io.File

/**
 * The full YouTube Music playlist editor: profile (cover), title, description,
 * privacy and the comment policy. Local playlists only expose the title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistEditorSheet(
    title: String,
    description: String,
    privacy: String,
    comments: String,
    artworkUrl: String?,
    editableDescription: Boolean,
    editablePrivacy: Boolean,
    editableComments: Boolean,
    saving: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (PlaylistEdit) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var titleValue by remember { mutableStateOf(title) }
    var descriptionValue by remember { mutableStateOf(description) }
    var privacyValue by remember { mutableStateOf(normalizePrivacy(privacy)) }
    var commentsValue by remember { mutableStateOf(normalizeComments(comments)) }
    var coverPath by remember { mutableStateOf(artworkUrl) }
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val dir = File(context.filesDir, "playlist_covers").apply { mkdirs() }
                val dest = File(dir, "cover_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                coverPath = dest.absolutePath
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Edit playlist",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss, enabled = !saving) {
                    Icon(Icons.Filled.Close, contentDescription = "Close")
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Cover",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable(enabled = !saving) {
                            coverPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (coverPath.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Filled.LibraryMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp),
                        )
                    } else {
                        ArtworkImage(
                            url = coverPath,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(92.dp),
                        )
                    }
                }
                androidx.compose.material3.FilledTonalButton(
                    onClick = {
                        coverPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    enabled = !saving,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("Change cover")
                }
            }

            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = titleValue,
                onValueChange = { titleValue = it },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (editableDescription) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = descriptionValue,
                    onValueChange = { descriptionValue = it },
                    label = { Text("Description") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (editablePrivacy) {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Privacy",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val privacyOptions = listOf("PUBLIC" to "Public", "UNLISTED" to "Unlisted", "PRIVATE" to "Private")
                    privacyOptions.forEachIndexed { idx, (value, label) ->
                        PillChip(
                            label = label,
                            selected = privacyValue == value,
                            shape = connectedHorizontalItemShape(idx, privacyOptions.size, outer = 18.dp, inner = 6.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { privacyValue = value },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (privacyValue) {
                        "PUBLIC" -> "Anyone can search for and view"
                        "UNLISTED" -> "Anyone with the link can view"
                        else -> "Only you can view"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (editableComments) {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Comments",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val commentOptions = listOf("ON" to "On", "PAUSED" to "Paused", "OFF" to "Off")
                    commentOptions.forEachIndexed { idx, (value, label) ->
                        PillChip(
                            label = label,
                            selected = commentsValue == value,
                            shape = connectedHorizontalItemShape(idx, commentOptions.size, outer = 18.dp, inner = 6.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { commentsValue = value },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    onSave(
                        PlaylistEdit(
                            title = titleValue.trim(),
                            description = descriptionValue.trim(),
                            privacy = privacyValue,
                            comments = commentsValue,
                            artworkUri = coverPath?.takeIf { it != artworkUrl },
                        ),
                    )
                },
                enabled = titleValue.isNotBlank() && !saving,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (saving) {
                    ExpressiveLoadingIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PrivacyChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun CommentChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

private fun normalizePrivacy(value: String?): String = when (value?.uppercase()) {
    "PUBLIC" -> "PUBLIC"
    "UNLISTED" -> "UNLISTED"
    else -> "PRIVATE"
}

private fun normalizeComments(value: String?): String = when (value?.uppercase()) {
    "PAUSED" -> "PAUSED"
    "OFF" -> "OFF"
    else -> "ON"
}
