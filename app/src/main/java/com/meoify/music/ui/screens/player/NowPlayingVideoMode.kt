package com.meoify.music.ui.screens.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import coil3.compose.AsyncImage
import com.meoify.music.data.model.Track
import com.meoify.music.data.model.VideoQuality
import com.meoify.music.data.remote.InnerTube
import com.meoify.music.data.remote.ResolvedVideo
import com.meoify.music.data.remote.StreamResolver
import com.meoify.music.data.remote.VideoQualityStream
import com.meoify.music.data.remote.VideoSearchCandidate
import com.meoify.music.ui.components.ArtworkImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class PlayerMediaMode { SONG, VIDEO }

private enum class VideoSeekSide { LEFT, RIGHT }

/**
 * LastWave-Native frosted pill switcher ("Song" | "Video") for the Now Playing top bar.
 */
@Composable
fun SongVideoPillSwitcher(
    isVideoActive: Boolean,
    onModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.28f),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(false to "Song", true to "Video").forEach { (videoMode, label) ->
                val selected = isVideoActive == videoMode
                val bg by animateColorAsState(
                    targetValue = if (selected) Color.White.copy(alpha = 0.26f) else Color.Transparent,
                    animationSpec = tween(200),
                    label = "pillBg",
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
                    animationSpec = tween(200),
                    label = "pillText",
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { onModeChange(videoMode) }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = textColor,
                    )
                }
            }
        }
    }
}

/**
 * Exact port of LastWave-Native's SyncedCoverVideoPlayer:
 * - Audio from PlayerConnection stays the driving master clock (never paused or restarted on switch).
 * - Video ExoPlayer runs muted (volume = 0f) using adaptive or muxed video streams.
 * - 50ms PLL sync loop keeps video tightly locked to audio positionMs/isPlaying.
 * - Hardware decoder black-screen guard steps down resolution in onTracksChanged if video track isn't selected.
 */
@OptIn(UnstableApi::class)
@Composable
fun SyncedCoverVideoPlayer(
    track: Track,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    streamResolver: StreamResolver,
    initialQuality: VideoQuality,
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onCloseVideo: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var resolvedVideo by remember(track.id) { mutableStateOf<ResolvedVideo?>(null) }
    var overrideVideoId by remember(track.id) { mutableStateOf<String?>(null) }
    var selectedStream by remember(track.id) { mutableStateOf<VideoQualityStream?>(null) }
    var isLoading by remember(track.id) { mutableStateOf(true) }
    var errorMessage by remember(track.id) { mutableStateOf<String?>(null) }
    var isBuffering by remember(track.id) { mutableStateOf(false) }
    var hasRenderedFirstFrame by remember(track.id) { mutableStateOf(false) }
    var videoAspectRatio by remember(track.id) { mutableFloatStateOf(16f / 9f) }

    var showQualityDialog by remember { mutableStateOf(false) }
    var showPickerDialog by remember { mutableStateOf(false) }
    var candidates by remember(track.id) { mutableStateOf<List<VideoSearchCandidate>>(emptyList()) }
    var candidatesLoading by remember(track.id) { mutableStateOf(false) }

    var seekBubbleSide by remember { mutableStateOf<VideoSeekSide?>(null) }
    var seekBubbleVisible by remember { mutableStateOf(false) }

    val latestPositionMs by rememberUpdatedState(positionMs)
    val latestIsPlaying by rememberUpdatedState(isPlaying)

    // Load video streams whenever track or overrideVideoId changes
    var retryNonce by remember { mutableStateOf(0) }
    LaunchedEffect(track.id, overrideVideoId, retryNonce) {
        isLoading = true
        errorMessage = null
        hasRenderedFirstFrame = false
        val result = streamResolver.resolveVideo(
            videoId = track.id,
            title = track.title,
            artist = track.artist,
            quality = initialQuality,
            overrideVideoId = overrideVideoId,
        )
        if (result == null) {
            resolvedVideo = null
            selectedStream = null
            errorMessage = "No matching music video found"
        } else {
            resolvedVideo = result
            selectedStream = result.streams
                .filter { it.height <= initialQuality.maxHeight }
                .maxByOrNull { it.height }
                ?: result.streams.minByOrNull { it.height }
                ?: VideoQualityStream(
                    height = 720,
                    label = result.qualityLabel ?: "Auto",
                    url = result.url,
                )
        }
        isLoading = false
    }

    // Create muted ExoPlayer with YouTube-aware HTTP headers so CDN streams don't 403/stall
    val exoPlayer = remember(context) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(InnerTube.USER_AGENT)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(25_000)
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(
                mapOf(
                    "Referer" to "https://music.youtube.com/",
                    "Origin" to "https://music.youtube.com",
                ),
            )
        val mediaSourceFactory = DefaultMediaSourceFactory(
            DefaultDataSource.Factory(context, httpFactory),
        ).setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(5))

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_OFF
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0 && videoSize.width > 0) {
                    val ratio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    if (ratio in 0.4f..3.0f) {
                        videoAspectRatio = ratio
                    }
                }
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                isBuffering = false
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (!tracks.isEmpty && !tracks.isTypeSelected(C.TRACK_TYPE_VIDEO)) {
                    val streams = resolvedVideo?.streams.orEmpty()
                    val currentHeight = selectedStream?.height ?: Int.MAX_VALUE
                    val lower = streams.filter { it.height < currentHeight }.maxByOrNull { it.height }
                    if (lower != null) {
                        selectedStream = lower
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val streams = resolvedVideo?.streams.orEmpty()
                val currentHeight = selectedStream?.height ?: Int.MAX_VALUE
                val lower = streams.filter { it.height < currentHeight }.maxByOrNull { it.height }
                if (lower != null) {
                    selectedStream = lower
                } else {
                    errorMessage = error.localizedMessage ?: "Video playback error"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Prepare media item when selectedStream changes
    LaunchedEffect(selectedStream?.url) {
        val url = selectedStream?.url ?: return@LaunchedEffect
        hasRenderedFirstFrame = false
        isBuffering = true
        exoPlayer.setMediaItem(MediaItem.fromUri(url))
        exoPlayer.prepare()
        exoPlayer.seekTo(latestPositionMs.coerceAtLeast(0L))
        exoPlayer.playWhenReady = latestIsPlaying
    }

    // 50ms Phase-Locked Loop (PLL) sync to audio master clock
    LaunchedEffect(exoPlayer, selectedStream?.url) {
        while (isActive) {
            if (selectedStream != null && exoPlayer.playbackState != Player.STATE_IDLE) {
                val targetPlay = latestIsPlaying
                if (exoPlayer.playWhenReady != targetPlay) {
                    exoPlayer.playWhenReady = targetPlay
                }
                val masterPos = latestPositionMs.coerceAtLeast(0L)
                val videoPos = exoPlayer.currentPosition
                val driftMs = videoPos - masterPos

                if (!targetPlay) {
                    if (abs(driftMs) > 250L) {
                        exoPlayer.seekTo(masterPos)
                    }
                    if (exoPlayer.playbackParameters.speed != 1.0f) {
                        exoPlayer.setPlaybackSpeed(1.0f)
                    }
                } else {
                    when {
                        abs(driftMs) > 600L -> {
                            exoPlayer.seekTo(masterPos)
                            exoPlayer.setPlaybackSpeed(1.0f)
                        }
                        driftMs in 200L..600L -> exoPlayer.setPlaybackSpeed(0.85f)
                        driftMs in -600L..-200L -> exoPlayer.setPlaybackSpeed(1.15f)
                        driftMs in 60L..200L -> exoPlayer.setPlaybackSpeed(0.95f)
                        driftMs in -200L..-60L -> exoPlayer.setPlaybackSpeed(1.05f)
                        else -> {
                            if (exoPlayer.playbackParameters.speed != 1.0f) {
                                exoPlayer.setPlaybackSpeed(1.0f)
                            }
                        }
                    }
                }
            }
            delay(50L)
        }
    }

    // Auto-hide double-tap seek bubble
    LaunchedEffect(seekBubbleVisible, seekBubbleSide) {
        if (seekBubbleVisible) {
            delay(750L)
            seekBubbleVisible = false
        }
    }

    // Pulsing green dot for SYNCED badge
    val infiniteTransition = rememberInfiniteTransition(label = "syncedDot")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dotAlpha",
    )

    // Inline Cover Video Stage (square/letterboxed container inside PlayerScreen)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        // Artwork backdrop until first frame renders
        if (!hasRenderedFirstFrame) {
            ArtworkImage(
                url = track.thumbnailUrl,
                contentDescription = track.title,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.38f),
            )
        }

        // Video TextureView (renders inside Compose hardware layer, respects rounded clip & graphicsLayer)
        if (!isFullscreen && selectedStream != null && errorMessage == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(videoAspectRatio)
                    .align(Alignment.Center),
            ) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { textureView ->
                        exoPlayer.setVideoTextureView(textureView)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Double-tap left/right -10s / +10s gesture layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(positionMs, durationMs) {
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            val isRight = offset.x > size.width / 2f
                            val delta = if (isRight) 10_000L else -10_000L
                            val target = (positionMs + delta).coerceIn(0L, durationMs.coerceAtLeast(0L))
                            onSeekTo(target)
                            seekBubbleSide = if (isRight) VideoSeekSide.RIGHT else VideoSeekSide.LEFT
                            seekBubbleVisible = true
                        },
                        onTap = {
                            if (errorMessage == null && !isLoading) {
                                onPlayPause()
                            }
                        },
                    )
                },
        )

        // Subtle top gradient for legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                    ),
                ),
        )

        // Top overlay bar: SYNCED + Choose video | Quality + Fullscreen + Close
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF22C55E).copy(alpha = dotAlpha)),
                        )
                        Text(
                            text = "SYNCED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            ),
                            color = Color.White,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.clickable {
                        showPickerDialog = true
                        if (candidates.isEmpty() && !candidatesLoading) {
                            candidatesLoading = true
                            scope.launch {
                                candidates = streamResolver.searchVideoCandidates(track.title, track.artist)
                                candidatesLoading = false
                            }
                        }
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = "Choose video",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Choose video",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                selectedStream?.let { stream ->
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.clickable(enabled = (resolvedVideo?.streams?.size ?: 0) > 1) {
                            showQualityDialog = true
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hd,
                                contentDescription = "Quality",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stream.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(30.dp)
                        .clickable { onFullscreenChange(true) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Fullscreen",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(30.dp)
                        .clickable { onCloseVideo() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close video",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Double-tap seek indicator bubble
        AnimatedVisibility(
            visible = seekBubbleVisible && seekBubbleSide != null,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(if (seekBubbleSide == VideoSeekSide.RIGHT) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 28.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (seekBubbleSide == VideoSeekSide.RIGHT) {
                            Icons.Rounded.Forward10
                        } else {
                            Icons.Rounded.Replay10
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (seekBubbleSide == VideoSeekSide.RIGHT) "+10s" else "-10s",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }
        }

        // Center loading / error / paused play state
        when {
            isLoading || (isBuffering && !hasRenderedFirstFrame && errorMessage == null) -> {
                com.meoify.music.ui.components.ExpressiveLoadingIndicator(
                    color = Color.White,
                    modifier = Modifier.size(36.dp),
                )
            }
            errorMessage != null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(20.dp),
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { retryNonce++ },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.22f),
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                        Button(
                            onClick = {
                                showPickerDialog = true
                                if (candidates.isEmpty() && !candidatesLoading) {
                                    candidatesLoading = true
                                    scope.launch {
                                        candidates = streamResolver.searchVideoCandidates(track.title, track.artist)
                                        candidatesLoading = false
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black,
                            ),
                        ) {
                            Text("Choose video")
                        }
                    }
                }
            }
            !isPlaying -> {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.58f),
                    modifier = Modifier
                        .size(62.dp)
                        .clickable { onPlayPause() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
            }
        }
    }

    // Fullscreen Landscape Video Stage
    if (isFullscreen) {
        FullscreenLandscapeVideoStage(
            track = track,
            exoPlayer = exoPlayer,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            videoAspectRatio = videoAspectRatio,
            selectedStream = selectedStream,
            hasMultipleQualities = (resolvedVideo?.streams?.size ?: 0) > 1,
            dotAlpha = dotAlpha,
            onPlayPause = onPlayPause,
            onSeekTo = onSeekTo,
            onOpenQuality = { showQualityDialog = true },
            onOpenPicker = {
                showPickerDialog = true
                if (candidates.isEmpty() && !candidatesLoading) {
                    candidatesLoading = true
                    scope.launch {
                        candidates = streamResolver.searchVideoCandidates(track.title, track.artist)
                        candidatesLoading = false
                    }
                }
            },
            onDismiss = { onFullscreenChange(false) },
        )
    }

    // Quality picker dialog
    if (showQualityDialog) {
        val streams = resolvedVideo?.streams.orEmpty()
        VideoQualityDialog(
            streams = streams,
            selected = selectedStream,
            onSelect = { stream ->
                selectedStream = stream
                showQualityDialog = false
            },
            onDismiss = { showQualityDialog = false },
        )
    }

    // Candidate picker & YouTube link dialog
    if (showPickerDialog) {
        VideoCandidatePickerDialog(
            trackTitle = track.title,
            candidates = candidates,
            isLoading = candidatesLoading,
            activeVideoId = resolvedVideo?.resolvedVideoId,
            onSelectVideoId = { pickedId ->
                overrideVideoId = pickedId
                showPickerDialog = false
            },
            onDismiss = { showPickerDialog = false },
        )
    }
}

@Composable
private fun FullscreenLandscapeVideoStage(
    track: Track,
    exoPlayer: ExoPlayer,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    videoAspectRatio: Float,
    selectedStream: VideoQualityStream?,
    hasMultipleQualities: Boolean,
    dotAlpha: Float,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenQuality: () -> Unit,
    onOpenPicker: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var controlsVisible by remember { mutableStateOf(true) }
    var scrubPositionMs by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(controlsVisible, isPlaying) {
        if (controlsVisible && isPlaying) {
            delay(3200L)
            controlsVisible = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        DisposableEffect(activity, view) {
            val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            val window = activity?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())

            onDispose {
                controller?.show(WindowInsetsCompat.Type.systemBars())
                activity?.requestedOrientation = prevOrientation
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                ) {
                    controlsVisible = !controlsVisible
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .aspectRatio(videoAspectRatio, matchHeightConstraintsFirst = true),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { textureView ->
                        exoPlayer.setVideoTextureView(textureView)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(220)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.36f))
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.55f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF22C55E).copy(alpha = dotAlpha)),
                                    )
                                    Text(
                                        text = "SYNCED",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier.clickable { onOpenPicker() },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Text("Choose video", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                            }
                            selectedStream?.let { stream ->
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.55f),
                                    modifier = Modifier.clickable(enabled = hasMultipleQualities) { onOpenQuality() },
                                ) {
                                    Text(
                                        text = stream.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Rounded.FullscreenExit,
                                    contentDescription = "Exit fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }

                    // Center transport: -10s | Play/Pause | +10s
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { onSeekTo((positionMs - 10_000L).coerceAtLeast(0L)) },
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay10,
                                contentDescription = "Rewind 10s",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp),
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.24f),
                            modifier = Modifier
                                .size(68.dp)
                                .clickable { onPlayPause() },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(40.dp),
                                )
                            }
                        }

                        IconButton(
                            onClick = { onSeekTo((positionMs + 10_000L).coerceAtMost(durationMs.coerceAtLeast(0L))) },
                            modifier = Modifier.size(54.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forward10,
                                contentDescription = "Forward 10s",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }

                    // Bottom scrub bar
                    val safeDuration = durationMs.coerceAtLeast(1L)
                    val shownPos = scrubPositionMs ?: positionMs
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                    ) {
                        Slider(
                            value = (shownPos.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                            onValueChange = { frac ->
                                scrubPositionMs = (frac * safeDuration).toLong()
                            },
                            onValueChangeFinished = {
                                scrubPositionMs?.let(onSeekTo)
                                scrubPositionMs = null
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatVideoTime(shownPos),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                            )
                            Text(
                                text = formatVideoTime(durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoQualityDialog(
    streams: List<VideoQualityStream>,
    selected: VideoQualityStream?,
    onSelect: (VideoQualityStream) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Video Quality", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                streams.forEach { stream ->
                    val isSelected = stream.height == selected?.height
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(stream) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = isSelected, onClick = { onSelect(stream) })
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stream.label,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun VideoCandidatePickerDialog(
    trackTitle: String,
    candidates: List<VideoSearchCandidate>,
    isLoading: Boolean,
    activeVideoId: String?,
    onSelectVideoId: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var linkInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Choose Video", fontWeight = FontWeight.Bold)
                Text(
                    text = trackTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = linkInput,
                        onValueChange = { linkInput = it },
                        placeholder = { Text("Paste YouTube link or ID", maxLines = 1) },
                        leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            extractYouTubeVideoId(linkInput)?.let(onSelectVideoId)
                        },
                        enabled = extractYouTubeVideoId(linkInput) != null,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text("Load")
                    }
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        com.meoify.music.ui.components.ExpressiveLoadingIndicator()
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(candidates, key = { it.videoId }) { item ->
                            val isActive = item.videoId == activeVideoId
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectVideoId(item.videoId) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 88.dp, height = 50.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.Black),
                                    ) {
                                        AsyncImage(
                                            model = item.thumbnailUrl,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        item.durationLabel?.let { dur ->
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color.Black.copy(alpha = 0.78f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(4.dp),
                                            ) {
                                                Text(
                                                    text = dur,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = item.channel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    if (isActive) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

private fun extractYouTubeVideoId(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isBlank()) return null
    if (Regex("^[A-Za-z0-9_-]{11}$").matches(trimmed)) return trimmed
    val patterns = listOf(
        Regex("[?&]v=([A-Za-z0-9_-]{11})"),
        Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
        Regex("youtube\\.com/shorts/([A-Za-z0-9_-]{11})"),
        Regex("youtube\\.com/embed/([A-Za-z0-9_-]{11})"),
    )
    return patterns.firstNotNullOfOrNull { it.find(trimmed)?.groupValues?.getOrNull(1) }
}

private fun formatVideoTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
