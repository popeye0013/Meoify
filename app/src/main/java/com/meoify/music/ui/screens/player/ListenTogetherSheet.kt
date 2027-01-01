package com.meoify.music.ui.screens.player

import com.meoify.music.ui.components.MeoifyIcons

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meoify.music.MeoifyApplication
import com.meoify.music.playback.PlayerUiState
import com.meoify.music.playback.SessionChatMessage
import com.meoify.music.playback.SessionPeer
import com.meoify.music.playback.SessionState
import com.meoify.music.ui.components.ArtworkImage
import com.meoify.music.ui.components.ProfileAvatar
import com.meoify.music.ui.components.connectedHorizontalItemShape
import com.meoify.music.ui.components.connectedVerticalItemShape
import com.meoify.music.ui.components.rememberTrackCover
import com.meoify.music.ui.navigation.LocalPlayerState
import java.io.File
import kotlin.random.Random

private val QuickReactions = listOf("🔥", "❤️", "🎧", "🙌", "✨", "🎵")
private val QuickReplies = listOf("Great track!", "Queue next?", "Vibe check", "Turn it up!")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListenTogetherSheet(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as MeoifyApplication
    val listenTogether = app.container.listenTogether
    val session by listenTogether.session.collectAsStateWithLifecycle()
    val playerState = LocalPlayerState.current
    val clipboard = LocalClipboardManager.current

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var suggestedCode by remember { mutableStateOf(generateRoomCode()) }
    var joinCode by remember { mutableStateOf("") }
    var hostControlsOnlyDraft by remember { mutableStateOf(false) }
    var showMeoJamSettings by remember { mutableStateOf(false) }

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
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
        ) {
            ListenTogetherHeader(
                session = session,
                onSync = {
                    if (session.isHost) {
                        listenTogether.syncEveryoneToHost()
                    } else {
                        listenTogether.requestSyncWithHost()
                    }
                },
                onOpenSettings = { showMeoJamSettings = true },
            )

            Spacer(Modifier.height(16.dp))

            AnimatedContent(
                targetState = session.connected,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "ListenTogetherState",
            ) { isConnected ->
                if (isConnected) {
                    ConnectedSessionView(
                        session = session,
                        playerState = playerState,
                        onTogglePlayPause = { app.container.player.togglePlayPause() },
                        onSkipNext = { app.container.player.skipNext() },
                        onCopyCode = {
                            session.roomCode?.let { code ->
                                clipboard.setText(AnnotatedString(code))
                            }
                        },
                        onShareCode = {
                            session.roomCode?.let { code ->
                                shareRoomCode(context, code)
                            }
                        },
                        onSendReaction = { listenTogether.sendReaction(it) },
                        onSendMessage = { listenTogether.sendChatMessage(it) },
                        onLeave = { listenTogether.disconnect() },
                    )
                } else {
                    JoinOrHostSessionView(
                        suggestedCode = suggestedCode,
                        joinCode = joinCode,
                        hostControlsOnly = hostControlsOnlyDraft,
                        isConnecting = session.isConnecting,
                        errorMessage = session.error,
                        onRegenerateCode = { suggestedCode = generateRoomCode() },
                        onHostControlsOnlyChange = { hostControlsOnlyDraft = it },
                        onJoinCodeChange = { input ->
                            if (input.length <= 6 && input.all { it.isDigit() }) {
                                joinCode = input
                            }
                        },
                        onPasteCode = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                                .filter { it.isDigit() }
                                .take(6)
                            if (pasted.isNotEmpty()) joinCode = pasted
                        },
                        onHost = { listenTogether.hostSession(suggestedCode, hostControlsOnlyDraft) },
                        onJoin = { listenTogether.joinSession(joinCode) },
                        onCopy = { clipboard.setText(AnnotatedString(suggestedCode)) },
                        onShare = { shareRoomCode(context, suggestedCode) },
                    )
                }
            }
        }
    }
    if (showMeoJamSettings && session.connected) {
        ModalBottomSheet(
            onDismissRequest = { showMeoJamSettings = false },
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
                    text = "MeoJam settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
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
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Chat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chat bubble",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Show floating chat bubble on screen",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = session.chatBubbleEnabled,
                            onCheckedChange = { listenTogether.setChatBubbleEnabled(it) },
                        )
                    }
                }
                Surface(
                    shape = connectedVerticalItemShape(1, 3, outer = 20.dp, inner = 6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (session.hostControlsOnly) MeoifyIcons.Lock else Icons.Rounded.LockOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (session.hostControlsOnly) "Host-only controls" else "Everyone can control",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (session.isHost) {
                                    "Choose whether guests can change tracks or pause"
                                } else if (session.hostControlsOnly) {
                                    "Only the host can change tracks right now"
                                } else {
                                    "Anyone in the room can queue & control playback"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (session.isHost) {
                            Switch(
                                checked = session.hostControlsOnly,
                                onCheckedChange = { listenTogether.setHostControlsOnly(it) },
                            )
                        }
                    }
                }
                Button(
                    onClick = { showMeoJamSettings = false },
                    shape = connectedVerticalItemShape(2, 3, outer = 20.dp, inner = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ListenTogetherHeader(
    session: SessionState,
    onSync: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(
                    if (session.connected) {
                        Color(0xFF10B981).copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (session.connected) Icons.Rounded.CastConnected else Icons.Rounded.Group,
                contentDescription = null,
                tint = if (session.connected) {
                    Color(0xFF10B981)
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "MeoJam",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = if (session.connected) {
                    val listenerCount = 1 + session.peers.size
                    val role = if (session.isHost) "Hosting" else "Joined"
                    "$role · $listenerCount listener${if (listenerCount == 1) "" else "s"}"
                } else {
                    "Sync playback, vibes & live chat"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (session.connected) {
            val latency = session.latencyMs
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF10B981).copy(alpha = 0.14f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF10B981)),
                        )
                        Text(
                            text = if (latency != null) "${latency}ms" else "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF10B981),
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val syncRotation = remember { androidx.compose.animation.core.Animatable(0f) }
                    val syncScope = rememberCoroutineScope()
                    val syncHaptic = LocalHapticFeedback.current
                    Surface(
                        onClick = {
                            syncHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSync()
                            syncScope.launch {
                                syncRotation.snapTo(0f)
                                syncRotation.animateTo(
                                    targetValue = 360f,
                                    animationSpec = androidx.compose.animation.core.tween(
                                        durationMillis = 600,
                                        easing = androidx.compose.animation.core.FastOutSlowInEasing,
                                    ),
                                )
                            }
                        },
                        shape = connectedHorizontalItemShape(0, 2, outer = 18.dp, inner = 6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(width = 38.dp, height = 34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = if (session.isHost) "Send live sync pulse" else "Re-sync with host",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { rotationZ = syncRotation.value },
                            )
                        }
                    }
                    Surface(
                        onClick = onOpenSettings,
                        shape = connectedHorizontalItemShape(1, 2, outer = 18.dp, inner = 6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(width = 38.dp, height = 34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "MeoJam settings",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedSessionView(
    session: SessionState,
    playerState: PlayerUiState,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCopyCode: () -> Unit,
    onShareCode: () -> Unit,
    onSendReaction: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onLeave: () -> Unit,
) {
    var chatDraft by remember { mutableStateOf("") }
    val canControl = !session.hostControlsOnly || session.isHost

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Room Code Banner
        val roomShape = connectedVerticalItemShape(0, 3, outer = 22.dp, inner = 6.dp)
        Surface(
            shape = roomShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ROOM CODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = session.roomCode ?: "------",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 3.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        onClick = onCopyCode,
                        shape = connectedHorizontalItemShape(0, 2, outer = 18.dp, inner = 6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Copy room code",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Surface(
                        onClick = onShareCode,
                        shape = connectedHorizontalItemShape(1, 2, outer = 18.dp, inner = 6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                MeoifyIcons.Share,
                                contentDescription = "Share room code",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Latest reaction highlight
        AnimatedVisibility(
            visible = session.latestReaction != null,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
        ) {
            session.latestReaction?.let { reaction ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = reaction.emoji, fontSize = 20.sp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${reaction.senderName} reacted ${reaction.emoji}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }

        // Now Playing Synced Card
        playerState.track?.let { track ->
            val cover = rememberTrackCover(track)
            val npShape = connectedVerticalItemShape(1, 3, outer = 22.dp, inner = 6.dp)
            Surface(
                shape = npShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtworkImage(
                        url = cover,
                        contentDescription = track.title,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (canControl) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                onClick = onTogglePlayPause,
                                shape = connectedHorizontalItemShape(0, 2, outer = 18.dp, inner = 6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (playerState.isPlaying) MeoifyIcons.Pause else MeoifyIcons.PlayArrow,
                                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Surface(
                                onClick = onSkipNext,
                                shape = connectedHorizontalItemShape(1, 2, outer = 18.dp, inner = 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        MeoifyIcons.SkipNext,
                                        contentDescription = "Next track",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = MeoifyIcons.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Host only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Reaction Emoji Strip (connected button cards)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            QuickReactions.forEachIndexed { idx, emoji ->
                Surface(
                    onClick = { onSendReaction(emoji) },
                    shape = connectedHorizontalItemShape(idx, QuickReactions.size, outer = 18.dp, inner = 6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = emoji,
                        fontSize = 18.sp,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Permissions & Sync Controls
        // Room Feed & Quick Chat
        val feedShape = connectedVerticalItemShape(2, 3, outer = 22.dp, inner = 6.dp)
        Surface(
            shape = feedShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Room feed",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val recentMessages = session.messages.takeLast(5)
                if (recentMessages.isEmpty()) {
                    Text(
                        text = session.statusMessage ?: "No messages yet — say hi or drop a reaction!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        recentMessages.forEach { msg ->
                            RoomMessageRow(msg)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    QuickReplies.forEachIndexed { idx, reply ->
                        Surface(
                            onClick = { onSendMessage(reply) },
                            shape = connectedHorizontalItemShape(idx, QuickReplies.size, outer = 16.dp, inner = 6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                text = reply,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = chatDraft,
                        onValueChange = { if (it.length <= 160) chatDraft = it },
                        placeholder = { Text("Message the room…") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (chatDraft.isNotBlank()) {
                                    onSendMessage(chatDraft)
                                    chatDraft = ""
                                }
                            },
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalIconButton(
                        onClick = {
                            if (chatDraft.isNotBlank()) {
                                onSendMessage(chatDraft)
                                chatDraft = ""
                            }
                        },
                        enabled = chatDraft.isNotBlank(),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                    }
                }
            }
        }

        // Listeners + Leave Session connected group
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ParticipantsCard(
                session = session,
                shape = connectedVerticalItemShape(0, 2, outer = 22.dp, inner = 6.dp),
            )
            Button(
                onClick = onLeave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                shape = connectedVerticalItemShape(1, 2, outer = 22.dp, inner = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Leave Session", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RoomMessageRow(msg: SessionChatMessage) {
    when {
        msg.isSystem -> {
            Text(
                text = "• ${msg.text}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        msg.isReaction -> {
            Text(
                text = "${msg.senderName} ${msg.text}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        else -> {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "${msg.senderName}: ",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ParticipantsCard(
    session: SessionState,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(18.dp),
) {
    val selfName = session.selfName?.takeIf { it.isNotBlank() } ?: "You"
    val selfAvatar: Any? = session.selfAvatarUrl
        ?: session.selfLocalAvatarPath?.let { File(it) }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "LISTENERS (${1 + session.peers.size})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.8.sp,
            )
            ParticipantRow(
                name = "$selfName (You)",
                role = if (session.isHost) "Host" else "Listener",
                avatar = selfAvatar,
                highlighted = session.isHost,
            )
            if (session.peers.isNotEmpty()) {
                session.peers.forEach { peer: SessionPeer ->
                    ParticipantRow(
                        name = peer.name,
                        role = if (peer.isHost) "Host" else "Listener",
                        avatar = peer.avatarUrl,
                        highlighted = peer.isHost,
                    )
                }
            } else {
                Text(
                    text = if (session.isHost) {
                        "Share the room code so friends can join your queue"
                    } else {
                        "Connected to room ${session.roomCode.orEmpty()}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ParticipantRow(
    name: String,
    role: String,
    avatar: Any?,
    highlighted: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileAvatar(
            name = name,
            url = avatar,
            size = 36.dp,
            ring = highlighted,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = role,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun JoinOrHostSessionView(
    suggestedCode: String,
    joinCode: String,
    hostControlsOnly: Boolean,
    isConnecting: Boolean,
    errorMessage: String?,
    onRegenerateCode: () -> Unit,
    onHostControlsOnlyChange: (Boolean) -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onPasteCode: () -> Unit,
    onHost: () -> Unit,
    onJoin: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Host, 1 = Join

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        // Mode switcher (connected button cards)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf("Host a Room", "Join a Room").forEachIndexed { idx, label ->
                val active = selectedTab == idx
                Surface(
                    onClick = { selectedTab = idx },
                    shape = connectedHorizontalItemShape(idx, 2, outer = 20.dp, inner = 6.dp),
                    color = if (active) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (active) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }

        if (selectedTab == 0) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = connectedVerticalItemShape(0, 2, outer = 20.dp, inner = 6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "YOUR ROOM CODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    letterSpacing = 0.8.sp,
                                )
                                Text(
                                    text = suggestedCode,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 4.sp,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    onClick = onRegenerateCode,
                                    shape = connectedHorizontalItemShape(0, 3, outer = 18.dp, inner = 6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Casino,
                                            contentDescription = "New code",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Surface(
                                    onClick = onCopy,
                                    shape = connectedHorizontalItemShape(1, 3, outer = 18.dp, inner = 6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy code",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Surface(
                                    onClick = onShare,
                                    shape = connectedHorizontalItemShape(2, 3, outer = 18.dp, inner = 6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            MeoifyIcons.Share,
                                            contentDescription = "Share code",
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Host-only playback controls",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Guests listen along & chat without skipping",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = hostControlsOnly,
                                onCheckedChange = onHostControlsOnlyChange,
                            )
                        }
                    }
                }

                Button(
                    onClick = onHost,
                    enabled = !isConnecting,
                    shape = connectedVerticalItemShape(1, 2, outer = 20.dp, inner = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    if (isConnecting) {
                        com.meoify.music.ui.components.ExpressiveLoadingIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text("Start Hosting", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = connectedVerticalItemShape(0, 2, outer = 20.dp, inner = 6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "JOIN WITH CODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 0.8.sp,
                            )
                            Text(
                                text = "Ask the host for their 6-digit MeoJam code",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedTextField(
                            value = joinCode,
                            onValueChange = onJoinCodeChange,
                            label = { Text("6-digit room code") },
                            placeholder = { Text("123456") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            trailingIcon = {
                                IconButton(onClick = onPasteCode) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste code")
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Go,
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    if (joinCode.length >= 4 && !isConnecting) onJoin()
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Button(
                    onClick = onJoin,
                    enabled = joinCode.length >= 4 && !isConnecting,
                    shape = connectedVerticalItemShape(1, 2, outer = 20.dp, inner = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    if (isConnecting) {
                        com.meoify.music.ui.components.ExpressiveLoadingIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text("Join Session", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun generateRoomCode(): String = Random.nextInt(100000, 999999).toString()

private fun shareRoomCode(context: android.content.Context, code: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(
            Intent.EXTRA_TEXT,
            "Join my MeoJam session on Meoify! Room code: $code",
        )
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share Room Code"))
}
