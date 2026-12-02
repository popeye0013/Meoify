package com.meoify.music.ui.screens.player

import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.meoify.music.data.remote.InnerTube
import kotlinx.coroutines.delay

enum class PlayerMediaMode {
    MUSIC,
    VIDEO,
}

@Composable
fun NowPlayingModeSwitcher(
    mode: PlayerMediaMode,
    videoAvailable: Boolean,
    qualityLabel: String?,
    onSelectMode: (PlayerMediaMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
        modifier = modifier
            .focusable()
            .semantics { contentDescription = "Playback mode switcher" }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionLeft -> {
                            onSelectMode(PlayerMediaMode.MUSIC)
                            true
                        }
                        Key.DirectionRight -> {
                            if (videoAvailable) onSelectMode(PlayerMediaMode.VIDEO)
                            true
                        }
                        Key.Spacebar, Key.Enter -> {
                            val next = if (mode == PlayerMediaMode.MUSIC && videoAvailable) {
                                PlayerMediaMode.VIDEO
                            } else {
                                PlayerMediaMode.MUSIC
                            }
                            onSelectMode(next)
                            true
                        }
                        else -> false
                    }
                } else false
            },
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ModePillOption(
                selected = mode == PlayerMediaMode.MUSIC,
                enabled = true,
                icon = Icons.Filled.MusicNote,
                label = "Music",
                badge = null,
                a11yLabel = "Music mode",
                onClick = { onSelectMode(PlayerMediaMode.MUSIC) },
            )
            ModePillOption(
                selected = mode == PlayerMediaMode.VIDEO,
                enabled = videoAvailable,
                icon = if (videoAvailable) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                label = "Video",
                badge = if (videoAvailable) (qualityLabel ?: "Available") else null,
                a11yLabel = if (videoAvailable) "Video mode, video available" else "Video unavailable for this track",
                onClick = { if (videoAvailable) onSelectMode(PlayerMediaMode.VIDEO) },
            )
        }
    }
}

@Composable
private fun ModePillOption(
    selected: Boolean,
    enabled: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    badge: String?,
    a11yLabel: String,
    onClick: () -> Unit,
) {
    val bg = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        Color.Transparent
    }
    val fg = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .alpha(if (enabled) 1f else 0.42f)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                this.role = Role.Tab
                this.selected = selected
                this.contentDescription = a11yLabel
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = fg,
        )
        if (badge != null && !selected) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
fun NowPlayingVideoSurface(
    videoUrl: String?,
    audioUrl: String? = null,
    fallbackMuxedUrl: String? = null,
    loading: Boolean,
    error: String?,
    initialPositionMs: Long,
    initialPlaying: Boolean,
    volume: Float,
    onPlayerCreated: (ExoPlayer) -> Unit,
    onStateTick: (positionMs: Long, durationMs: Long, isPlaying: Boolean) -> Unit,
    onTogglePlay: () -> Unit,
    onPlaybackError: (String) -> Unit,
    onSwitchToMusic: () -> Unit,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var surfaceView by remember { mutableStateOf<SurfaceView?>(null) }
    var playerInstance by remember { mutableStateOf<ExoPlayer?>(null) }
    var useMuxedFallback by remember(videoUrl, audioUrl, fallbackMuxedUrl) { mutableStateOf(false) }
    var isBuffering by remember(videoUrl) { mutableStateOf(true) }
    var isPlayingNow by remember(videoUrl) { mutableStateOf(initialPlaying) }
    var flushedPausedFrame by remember(videoUrl) { mutableStateOf(false) }
    var videoAspect by remember(videoUrl) { mutableStateOf(16f / 9f) }

    val effectiveUrl = if (useMuxedFallback && !fallbackMuxedUrl.isNullOrBlank()) fallbackMuxedUrl else videoUrl
    val effectiveAudioUrl = if (useMuxedFallback) null else audioUrl

    DisposableEffect(effectiveUrl, effectiveAudioUrl) {
        if (effectiveUrl.isNullOrBlank()) {
            onDispose { }
        } else {
            val httpFactory = DefaultHttpDataSource.Factory()
                .setUserAgent(InnerTube.USER_AGENT)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(25_000)
                .setAllowCrossProtocolRedirects(true)
            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(15_000, 45_000, 500, 1_200)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()

            val exo = ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                .setLoadControl(loadControl)
                .build()
                .apply {
                    if (!effectiveAudioUrl.isNullOrBlank()) {
                        val msFactory = ProgressiveMediaSource.Factory(httpFactory)
                        val vSource = msFactory.createMediaSource(MediaItem.fromUri(effectiveUrl))
                        val aSource = msFactory.createMediaSource(MediaItem.fromUri(effectiveAudioUrl))
                        setMediaSource(MergingMediaSource(vSource, aSource))
                    } else {
                        setMediaItem(MediaItem.fromUri(effectiveUrl))
                    }
                    if (initialPositionMs > 0L) seekTo(initialPositionMs)
                    this.volume = volume
                    playWhenReady = initialPlaying
                    prepare()
                }

            exo.addListener(object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        val w = videoSize.width * videoSize.pixelWidthHeightRatio
                        val h = videoSize.height.toFloat()
                        val rotated = videoSize.unappliedRotationDegrees % 180 != 0
                        val aspect = if (rotated) h / w else w / h
                        if (aspect.isFinite() && aspect > 0f) {
                            videoAspect = aspect.coerceIn(0.5f, 2.4f)
                        }
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    // Force MediaCodec to render the paused keyframe on SurfaceView once ready.
                    if (playbackState == Player.STATE_READY && !exo.playWhenReady && !flushedPausedFrame) {
                        flushedPausedFrame = true
                        val cur = exo.currentPosition.coerceAtLeast(0L)
                        exo.seekTo(cur)
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    isPlayingNow = isPlaying
                    onStateTick(
                        exo.currentPosition.coerceAtLeast(0L),
                        exo.duration.coerceAtLeast(0L),
                        isPlaying,
                    )
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (!useMuxedFallback && !fallbackMuxedUrl.isNullOrBlank() && fallbackMuxedUrl != effectiveUrl) {
                        useMuxedFallback = true
                    } else {
                        onPlaybackError(error.localizedMessage ?: "Video stream failed")
                    }
                }
            })

            surfaceView?.let { sv ->
                exo.setVideoSurfaceView(sv)
                sv.tag = exo
            }
            playerInstance = exo
            onPlayerCreated(exo)

            onDispose {
                if (surfaceView?.tag === exo) surfaceView?.tag = null
                exo.clearVideoSurfaceView(null)
                exo.release()
                playerInstance = null
            }
        }
    }

    LaunchedEffect(playerInstance, initialPlaying) {
        val exo = playerInstance ?: return@LaunchedEffect
        if (initialPlaying && !exo.isPlaying) {
            exo.playWhenReady = true
            exo.play()
        }
    }

    LaunchedEffect(playerInstance, volume) {
        playerInstance?.volume = volume
    }

    LaunchedEffect(playerInstance) {
        val exo = playerInstance ?: return@LaunchedEffect
        while (true) {
            onStateTick(
                exo.currentPosition.coerceAtLeast(0L),
                exo.duration.coerceAtLeast(0L),
                exo.isPlaying,
            )
            delay(250)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(videoAspect)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        when {
            loading -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Loading video stream…",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
            }
            !error.isNullOrBlank() || videoUrl.isNullOrBlank() -> {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Filled.VideocamOff,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = error ?: "Video stream is unavailable for this track",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onSwitchToMusic) {
                            Text("Music mode")
                        }
                        OutlinedButton(onClick = onOpenExternal) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("YouTube")
                        }
                    }
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onTogglePlay() },
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        factory = { ctx ->
                            SurfaceView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                surfaceView = this
                                playerInstance?.let { exo ->
                                    exo.setVideoSurfaceView(this)
                                    tag = exo
                                }
                            }
                        },
                        update = { sv ->
                            surfaceView = sv
                            val exo = playerInstance
                            if (exo != null && sv.tag !== exo) {
                                exo.setVideoSurfaceView(sv)
                                sv.tag = exo
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (isBuffering) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
                    } else if (!isPlayingNow) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier.size(56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play video",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
