package com.meoify.music.ui.screens.player

import com.meoify.music.ui.components.MeoifyIcons

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import com.meoify.music.data.model.Track
import com.meoify.music.data.remote.Artwork
import com.meoify.music.data.remote.TrackLyrics
import com.meoify.music.playback.PlayerUiState
import com.meoify.music.playback.SleepTimerOption
import com.meoify.music.playback.isBluetoothAudio
import com.meoify.music.ui.components.TrackCard
import com.meoify.music.ui.components.VolumeSheet
import com.meoify.music.ui.components.batteryColor
import com.meoify.music.ui.components.batteryIcon
import com.meoify.music.ui.components.outputIcon
import com.meoify.music.ui.components.outputLabel
import com.meoify.music.ui.components.ArtworkImage
import com.meoify.music.ui.components.rememberTrackCover
import com.meoify.music.ui.navigation.AppActions
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalPlayerState
import com.meoify.music.ui.theme.ArtworkColorCache
import com.meoify.music.util.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun PlayerScreen(
    onClose: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
) {
    val state = LocalPlayerState.current
    val activity = LocalContext.current as? Activity
    val app = (LocalContext.current.applicationContext as com.meoify.music.MeoifyApplication)
    val actions = LocalAppActions.current
    val context = LocalContext.current
    val track = state.track
    val cover = rememberTrackCover(track)
    val scheme = MaterialTheme.colorScheme
    // The player is drawn over its own artwork-tinted backdrop, so it follows
    // the active light/dark/dynamic scheme instead of always being dark.
    val darkPlayer = scheme.background.luminance() < 0.5f

    var accent by remember(track?.id) { mutableStateOf(ArtworkColorCache.fallbackColor(track?.title ?: "meoify")) }
    LaunchedEffect(cover, track?.title) { accent = ArtworkColorCache.extract(cover, track?.title ?: "meoify") }

    // Preload adjacent queue tracks' artwork so skipping next/previous shows art immediately.
    val preloadContext = LocalContext.current
    LaunchedEffect(state.queueIndex, state.queue) {
        val loader = coil3.SingletonImageLoader.get(preloadContext)
        val indices = listOf(state.queueIndex + 1, state.queueIndex + 2, state.queueIndex - 1)
        for (i in indices) {
            val upcoming = state.queue.getOrNull(i) ?: continue
            val raw = Artwork.songArt(upcoming.thumbnailUrl) ?: upcoming.thumbnailUrl
            val urls = (Artwork.candidates(raw) + listOfNotNull(raw, upcoming.thumbnailUrl)).distinct().take(4)
            for (u in urls) {
                if (u.isNotBlank()) {
                    loader.enqueue(
                        coil3.request.ImageRequest.Builder(preloadContext)
                            .data(u)
                            .build(),
                    )
                }
            }
        }
    }

    val appSettings by app.container.settings.settings.collectAsStateWithLifecycle()
    val lyricsPreview = appSettings.lyricsPreview
    val blurPlayerBackground = appSettings.blurPlayerBackground && !cover.isNullOrBlank()
    val blurPlayerExpansion = appSettings.blurPlayerExpansion
    val blurLyricsScreen = appSettings.blurLyricsScreen && !cover.isNullOrBlank()

    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showVolume by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var lyrics by remember { mutableStateOf<TrackLyrics?>(null) }
    var lyricsLoading by remember { mutableStateOf(false) }

    val swipeScope = rememberCoroutineScope()

    // Swipe down on the artwork to return to the mini player. An Animatable
    // keeps the content glued to the finger while dragging and gives a soft
    // spring-back when the gesture is released before the threshold.
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val dismissThreshold = with(density) { 96.dp.toPx() }
    val skipThreshold = with(density) { 84.dp.toPx() }
    val dismissOffset = remember { Animatable(0f) }
    val coverSwipeOffset = remember { Animatable(0f) }
    var dismissTriggered by remember { mutableStateOf(false) }

    fun settleDismissSwipe() {
        if (dismissTriggered) return
        swipeScope.launch {
            dismissOffset.animateTo(0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium))
        }
    }

    val screenWidthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val hasNextTrack = state.queueIndex in 0 until state.queue.lastIndex
    val hasPrevTrack = state.queueIndex > 0

    fun settleCoverSwipe() {
        swipeScope.launch {
            coverSwipeOffset.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 300,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                ),
            )
        }
    }

    fun completeCoverSwipe(direction: Int, onCommit: () -> Unit) {
        swipeScope.launch {
            coverSwipeOffset.animateTo(
                targetValue = direction * screenWidthPx,
                animationSpec = tween(
                    durationMillis = 340,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                ),
            )
            onCommit()
            coverSwipeOffset.snapTo(0f)
        }
    }

    // Keep the remaining sleep time fresh while the timer runs.
    val sleepEndsAtMs = state.sleepTimer.endsAtMs
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sleepEndsAtMs) {
        while (sleepEndsAtMs != null) {
            nowMs = System.currentTimeMillis()
            delay(30_000)
        }
    }
    val sleepLeftMinutes = state.sleepTimer.remainingMinutes(nowMs)

    DisposableEffect(activity, darkPlayer, showLyrics, blurLyricsScreen) {
        val view = activity?.window?.decorView ?: return@DisposableEffect onDispose { }
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val oldStatus = controller.isAppearanceLightStatusBars
        val oldNav = controller.isAppearanceLightNavigationBars
        val lightBars = !darkPlayer
        controller.isAppearanceLightStatusBars = lightBars
        controller.isAppearanceLightNavigationBars = lightBars
        onDispose {
            controller.isAppearanceLightStatusBars = oldStatus
            controller.isAppearanceLightNavigationBars = oldNav
        }
    }

    // Load lyrics for the current track so the Now Playing preview (and the
    // full lyrics view) can show synced text in real time.
    LaunchedEffect(track?.id) {
        lyrics = null
        lyricsLoading = false
        if (track == null) return@LaunchedEffect
        if (showLyrics) lyricsLoading = true
        val loaded = withContext(Dispatchers.IO) {
            runCatching { app.container.repository.trackLyrics(track) }.getOrNull()
        }
        lyrics = loaded
        lyricsLoading = false
    }

    BackHandler(enabled = showLyrics) { showLyrics = false }

    if (showVolume) {
        VolumeSheet(
            selectedOutputType = state.outputType,
            selectedOutputDeviceId = state.outputDeviceId,
            bluetoothBattery = state.bluetoothBattery,
            onSelectDevice = app.container.player::selectAudioDevice,
            onRefreshBattery = app.container.player::refreshBluetoothBattery,
            onDismiss = { showVolume = false },
        )
    }

    if (showSleepTimer) {
        SleepTimerDialog(
            sleepTimer = state.sleepTimer,
            sleepLeftMinutes = sleepLeftMinutes,
            hasTrack = track != null,
            hasQueue = state.queue.isNotEmpty(),
            onSelect = { option ->
                actions.sleepTimer(option)
                actions.showSnackbar(
                    when (option) {
                        SleepTimerOption.Off -> "Sleep timer off"
                        is SleepTimerOption.AfterMinutes -> "Sleep timer set for ${option.minutes} minutes"
                        SleepTimerOption.EndOfTrack -> "Playback will pause at the end of the current track"
                        SleepTimerOption.EndOfQueue -> "Playback will pause at the end of the current queue"
                    },
                )
            },
            onDismiss = { showSleepTimer = false },
        )
    }

    fun openVideoInBrowser(t: Track) {
        val view = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=${t.id}"))
        val chooser = Intent.createChooser(view, "Open video")
        runCatching { context.startActivity(chooser) }
            .onFailure { actions.showSnackbar("No app available to open the video") }
    }

    fun openVideo() {
        val t = track ?: return
        // Meoify itself verifies music.youtube.com links, so a plain ACTION_VIEW
        // resolves back to us (and only shows "song links aren't supported").
        // Target the YouTube Music app directly, then fall back to a browser on
        // www.youtube.com, which Meoify does not handle.
        val ytMusic = Intent(
            Intent.ACTION_VIEW,
            android.net.Uri.parse("https://music.youtube.com/watch?v=${t.id}"),
        ).apply { setPackage("com.google.android.apps.youtube.music") }
        if (ytMusic.resolveActivity(context.packageManager) != null) {
            runCatching { context.startActivity(ytMusic) }
                .onFailure { openVideoInBrowser(t) }
        } else {
            openVideoInBrowser(t)
        }
    }

    fun shareTrack() {
        if (track != null) showShareSheet = true
    }

    val showLyricsBlur = showLyrics && blurLyricsScreen
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .then(
                if (showLyricsBlur) Modifier else Modifier.background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = if (darkPlayer) 0.50f else 0.20f),
                            scheme.background.copy(alpha = 0.92f),
                            scheme.background,
                        ),
                    ),
                )
            ),
    ) {
        if (showLyricsBlur) {
            ArtworkImage(
                url = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = 1.12f; scaleY = 1.12f; alpha = 0.55f }
                    .blur(appSettings.blurIntensity.dp),
            )
            Box(Modifier.fillMaxSize().background(scheme.background.copy(alpha = if (darkPlayer) 0.45f else 0.30f)))
        } else if (blurPlayerBackground) {
            ArtworkImage(
                url = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.14f
                        scaleY = 1.14f
                        alpha = 0.55f
                    }
                    .blur(appSettings.blurIntensity.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.background.copy(alpha = if (darkPlayer) 0.58f else 0.48f)),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showLyrics) Modifier.navigationBarsPadding() else Modifier.statusBarsPadding()
                        .navigationBarsPadding()
                )
                .graphicsLayer {
                    val progress = (dismissOffset.value / dismissThreshold).coerceIn(0f, 1f)
                    translationY = dismissOffset.value
                    alpha = 1f - progress * 0.25f
                    scaleX = 1f - progress * 0.04f
                    scaleY = 1f - progress * 0.04f
                },
        ) {
            AnimatedVisibility(
                visible = !showLyrics,
                enter = fadeIn(tween(260)) + slideInVertically(
                    animationSpec = tween(320, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
                ) { -it / 2 },
                exit = fadeOut(tween(180)) + slideOutVertically(
                    animationSpec = tween(220, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)),
                ) { -it / 2 },
            ) {
                NowPlayingHeader(
                    source = state.sourceTitle,
                    onClose = onClose,
                    onMenuClick = { menuOpen = true },
                    onShare = ::shareTrack,
                    onShowQueue = { showQueue = true },
                    onOpenVideo = ::openVideo,
                    sleepLeftMinutes = sleepLeftMinutes,
                    onSleepTimer = { showSleepTimer = true },
                )
            }

            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = {
                    val easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                    if (targetState) {
                        (slideInVertically(tween(380, easing = easing)) { it / 3 } +
                            fadeIn(tween(300, easing = easing))) togetherWith
                            (slideOutVertically(tween(280, easing = easing)) { -it / 6 } +
                                fadeOut(tween(220, easing = easing)))
                    } else {
                        (slideInVertically(tween(340, easing = easing)) { -it / 6 } +
                            fadeIn(tween(280, easing = easing))) togetherWith
                            (slideOutVertically(tween(340, easing = easing)) { it / 3 } +
                                fadeOut(tween(220, easing = easing)))
                    }
                },
                label = "lyrics_transition",
                modifier = Modifier.weight(1f),
            ) { lyricsOpen ->
                if (lyricsOpen) {
                    LyricsView(
                        lyrics = lyrics,
                        loading = lyricsLoading,
                        positionMs = state.positionMs,
                        durationMs = state.durationMs,
                        isPlaying = state.isPlaying,
                        trackTitle = track?.title.orEmpty(),
                        trackArtist = track?.artist.orEmpty(),
                        artworkUrl = cover,
                        accent = accent,
                        blurBackground = blurLyricsScreen,
                        onBack = { showLyrics = false },
                        onSeek = actions.seekTo,
                        onTogglePlay = actions.togglePlayPause,
                        onNext = actions.skipNext,
                        onPrevious = actions.skipPrevious,
                        onFeedback = actions.showSnackbar,
                    )
                } else {
                    PlayerMainContent(
                        state = state,
                        track = track,
                        lyrics = lyrics,
                        lyricsPreviewEnabled = lyricsPreview,
                        actions = actions,
                        accent = accent,
                        onShowLyrics = { showLyrics = true },
                        onShowQueue = { showQueue = true },
                        onShowVolume = { showVolume = true },
                        coverOffsetX = coverSwipeOffset.value,
                        coverSkipThreshold = skipThreshold,
                        artworkSwipeModifier = Modifier.pointerInput(hasNextTrack, hasPrevTrack) {
                            var dragAxisHorizontal: Boolean? = null
                            var horizontalThresholdCrossed = false
                            val velocityTracker = VelocityTracker()
                            detectDragGestures(
                                onDragStart = {
                                    dismissTriggered = false
                                    dragAxisHorizontal = null
                                    horizontalThresholdCrossed = false
                                    velocityTracker.resetTracking()
                                },
                                onDrag = { change, dragAmount ->
                                    if (dragAxisHorizontal == null) {
                                        val dx = kotlin.math.abs(dragAmount.x)
                                        val dy = kotlin.math.abs(dragAmount.y)
                                        if (dx > 4f || dy > 4f) {
                                            dragAxisHorizontal = dx > dy
                                        }
                                    }
                                    when (dragAxisHorizontal) {
                                        true -> {
                                            change.consume()
                                            velocityTracker.addPointerInputChange(change)
                                            val rawNext = coverSwipeOffset.value + dragAmount.x
                                            val canMove = (rawNext < 0f && hasNextTrack) || (rawNext > 0f && hasPrevTrack)
                                            val dampedDelta = if (canMove) dragAmount.x else dragAmount.x * 0.25f
                                            val nextX = (coverSwipeOffset.value + dampedDelta)
                                                .coerceIn(-screenWidthPx * 0.9f, screenWidthPx * 0.9f)
                                            swipeScope.launch { coverSwipeOffset.snapTo(nextX) }
                                            val crossed = canMove && kotlin.math.abs(nextX) >= skipThreshold
                                            if (crossed && !horizontalThresholdCrossed) {
                                                horizontalThresholdCrossed = true
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else if (!crossed) {
                                                horizontalThresholdCrossed = false
                                            }
                                        }

                                        false -> {
                                            if (dragAmount.y > 0f && !dismissTriggered) {
                                                change.consume()
                                                val next = (dismissOffset.value + dragAmount.y)
                                                    .coerceAtMost(dismissThreshold * 1.6f)
                                                swipeScope.launch { dismissOffset.snapTo(next) }
                                                if (next >= dismissThreshold) {
                                                    dismissTriggered = true
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onClose()
                                                }
                                            }
                                        }

                                        null -> Unit
                                    }
                                },
                                onDragEnd = {
                                    if (dragAxisHorizontal == true) {
                                        val offset = coverSwipeOffset.value
                                        val vx = velocityTracker.calculateVelocity().x
                                        val flingThreshold = 450f
                                        val minFlingDist = with(density) { 24.dp.toPx() }
                                        when {
                                            hasNextTrack && (offset <= -skipThreshold || (vx <= -flingThreshold && offset <= -minFlingDist)) -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                completeCoverSwipe(-1, actions.skipNext)
                                            }

                                            hasPrevTrack && (offset >= skipThreshold || (vx >= flingThreshold && offset >= minFlingDist)) -> {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                completeCoverSwipe(1, actions.skipPrevious)
                                            }

                                            else -> settleCoverSwipe()
                                        }
                                    } else {
                                        settleDismissSwipe()
                                    }
                                    dragAxisHorizontal = null
                                    horizontalThresholdCrossed = false
                                },
                                onDragCancel = {
                                    settleCoverSwipe()
                                    settleDismissSwipe()
                                    dragAxisHorizontal = null
                                    horizontalThresholdCrossed = false
                                },
                            )
                        },
                    )
                }
            }
        }
    }


    if (showQueue) {
        QueueSheet(
            state = state,
            onDismiss = { showQueue = false },
            onPlayAt = { index ->
                showQueue = false
                actions.playTracks(state.queue, index, state.sourceTitle)
            },
            onMore = { track -> actions.openTrackMenu(track, null) },
            onMove = { from, to -> actions.moveQueueItem(from, to) },
            onRemove = { index -> actions.removeFromQueue(index) },
            onClearUpcoming = actions.clearUpcoming,
            onPrevious = actions.skipPrevious,
        )
    }

    if (menuOpen && track != null) {
        NowPlayingSheet(
            track = track,
            source = state.sourceTitle,
            streamDetails = state.streamDetails,
            sleepTimer = state.sleepTimer,
            sleepLeftMinutes = sleepLeftMinutes,
            onDismiss = { menuOpen = false },
            onShare = ::shareTrack,
            onAddToPlaylist = { onAddToPlaylist(track) },
            lyricsPreviewEnabled = lyricsPreview,
            onToggleLyricsPreview = {
                swipeScope.launch {
                    app.container.settings.setLyricsPreview(!lyricsPreview)
                }
            },
            onOpenVideo = ::openVideo,
            onSleepTimer = { showSleepTimer = true },
        )
    }

    if (showShareSheet && track != null) {
        ShareStorySheet(
            track = track,
            onDismiss = { showShareSheet = false },
            onFeedback = actions.showSnackbar,
        )
    }


}

@Composable
private fun NowPlayingHeader(
    source: String,
    onClose: () -> Unit,
    onMenuClick: () -> Unit,
    onShare: () -> Unit,
    onShowQueue: () -> Unit,
    onOpenVideo: () -> Unit,
    sleepLeftMinutes: Int?,
    onSleepTimer: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClose()
            },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    MeoifyIcons.KeyboardArrowDown,
                    contentDescription = "Close player",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "NOW PLAYING",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.8.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = source,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Surface(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onMenuClick()
            },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    MeoifyIcons.MoreVert,
                    contentDescription = "More options",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun SwipeableArtwork(
    track: Track?,
    prevTrack: Track?,
    nextTrack: Track?,
    cover: String?,
    accent: Color,
    side: androidx.compose.ui.unit.Dp,
    coverOffsetX: Float,
    coverSkipThreshold: Float,
) {
    val density = LocalDensity.current
    val spacingPx = with(density) { (side + 24.dp).toPx() }
    val adjacentTrack = when {
        coverOffsetX < -2f -> nextTrack
        coverOffsetX > 2f -> prevTrack
        else -> null
    }
    val adjacentCover = rememberTrackCover(adjacentTrack)
    Box(contentAlignment = Alignment.Center) {
        if (adjacentTrack != null) {
            val adjacentTranslation = if (coverOffsetX < 0f) {
                coverOffsetX + spacingPx
            } else {
                coverOffsetX - spacingPx
            }
            MotionCanvas(
                url = adjacentCover,
                fallbackUrl = adjacentTrack.thumbnailUrl ?: Artwork.songArt(adjacentTrack.thumbnailUrl),
                accent = accent,
                modifier = Modifier
                    .size(side)
                    .graphicsLayer {
                        translationX = adjacentTranslation
                        val progress = (kotlin.math.abs(coverOffsetX) / spacingPx).coerceIn(0f, 1f)
                        alpha = 0.55f + 0.45f * progress
                    }
                    .shadow(14.dp, RoundedCornerShape(28.dp), clip = false),
                cornerRadius = 28.dp,
            )
        }
        MotionCanvas(
            url = cover,
            fallbackUrl = track?.thumbnailUrl ?: Artwork.songArt(track?.thumbnailUrl),
            accent = accent,
            modifier = Modifier
                .size(side)
                .graphicsLayer {
                    translationX = coverOffsetX
                    alpha =
                        1f - (kotlin.math.abs(coverOffsetX) / (coverSkipThreshold * 2.8f)).coerceIn(0f, 0.25f)
                }
                .shadow(18.dp, RoundedCornerShape(28.dp), clip = false),
            cornerRadius = 28.dp,
        )
    }
}

@Composable
private fun PlayerMainContent(
    state: PlayerUiState,
    track: Track?,
    lyrics: TrackLyrics?,
    lyricsPreviewEnabled: Boolean,
    actions: AppActions,
    accent: Color,
    onShowLyrics: () -> Unit,
    onShowQueue: () -> Unit,
    onShowVolume: () -> Unit,
    coverOffsetX: Float = 0f,
    coverSkipThreshold: Float = 1f,
    artworkSwipeModifier: Modifier = Modifier,
) {
    val cover = rememberTrackCover(track)
    val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    if (wide) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(artworkSwipeModifier),
                contentAlignment = Alignment.Center,
            ) {
                val side = minOf(maxWidth, maxHeight)
                SwipeableArtwork(
                    track = track,
                    prevTrack = state.queue.getOrNull(state.queueIndex - 1),
                    nextTrack = state.queue.getOrNull(state.queueIndex + 1),
                    cover = cover,
                    accent = accent,
                    side = side,
                    coverOffsetX = coverOffsetX,
                    coverSkipThreshold = coverSkipThreshold,
                )
            }
            if (lyricsPreviewEnabled) {
                LyricsPreview(
                    lyrics = lyrics,
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(start = 12.dp),
                )
            }
            Spacer(Modifier.width(20.dp))
            PlayerControls(
                state = state,
                track = track,
                actions = actions,
                accent = accent,
                onShowLyrics = onShowLyrics,
                onShowVolume = onShowVolume,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp)
                .padding(bottom = 8.dp),
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 16.dp)
                    .then(artworkSwipeModifier),
                contentAlignment = Alignment.Center,
            ) {
                val side = minOf(maxWidth, maxHeight)
                SwipeableArtwork(
                    track = track,
                    prevTrack = state.queue.getOrNull(state.queueIndex - 1),
                    nextTrack = state.queue.getOrNull(state.queueIndex + 1),
                    cover = cover,
                    accent = accent,
                    side = side,
                    coverOffsetX = coverOffsetX,
                    coverSkipThreshold = coverSkipThreshold,
                )
            }
            if (lyricsPreviewEnabled) {
                LyricsPreview(
                    lyrics = lyrics,
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                )
            }
            PlayerControls(
                state = state,
                track = track,
                actions = actions,
                accent = accent,
                onShowLyrics = onShowLyrics,
                onShowVolume = onShowVolume,
            )
            QueueSwipeHandle(
                queueSize = state.queue.size,
                onOpen = onShowQueue,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Bottom edge of the now playing screen: swipe up (or tap) to view the queue. */
@Composable
private fun QueueSwipeHandle(
    queueSize: Int,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var dragUp by remember { mutableStateOf(0f) }
    val threshold = 56f
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, delta ->
                        if (delta < 0f) {
                            change.consume()
                            dragUp += -delta
                            if (dragUp >= threshold) {
                                dragUp = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpen()
                            }
                        } else {
                            dragUp = 0f
                        }
                    },
                    onDragEnd = { dragUp = 0f },
                    onDragCancel = { dragUp = 0f },
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = MeoifyIcons.KeyboardArrowUp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Queue · $queueSize ${if (queueSize == 1) "song" else "songs"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlayerControls(
    state: PlayerUiState,
    track: Track?,
    actions: AppActions,
    accent: Color,
    onSeekOverride: ((Long) -> Unit)? = null,
    onTogglePlayOverride: (() -> Unit)? = null,
    onShowLyrics: () -> Unit,
    onShowVolume: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val liked = track != null && actions.isLiked(track.id)
    val haptic = LocalHapticFeedback.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track?.title ?: "Nothing playing",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = track?.artist.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        track?.let { actions.toggleLike(it) }
                    },
                    shape = com.meoify.music.ui.components.connectedHorizontalItemShape(0, 2, outer = 22.dp, inner = 6.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    modifier = Modifier.size(width = 48.dp, height = 46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (liked) Icons.Filled.Favorite else MeoifyIcons.FavoriteBorder,
                            contentDescription = if (liked) "Remove from liked songs" else "Like",
                            tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShowLyrics()
                    },
                    shape = com.meoify.music.ui.components.connectedHorizontalItemShape(1, 2, outer = 22.dp, inner = 6.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    modifier = Modifier.size(width = 48.dp, height = 46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.FormatQuote,
                            contentDescription = "Lyrics",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        WavySeekBar(
            progress = state.progress,
            durationMs = state.durationMs,
            onSeek = onSeekOverride ?: actions.seekTo,
            modifier = Modifier.fillMaxWidth(),
            playing = state.isPlaying,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (state.durationMs > 0) formatDuration(state.positionMs) else "--:--",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (state.durationMs > 0) {
                    "-${formatDuration((state.durationMs - state.positionMs).coerceAtLeast(0L))}"
                } else {
                    "--:--"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(12.dp))

        val prevInteraction = remember { MutableInteractionSource() }
        val prevPressed by prevInteraction.collectIsPressedAsState()
        val prevScale by animateFloatAsState(
            targetValue = if (prevPressed) 0.84f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "prev_scale",
        )

        val playInteraction = remember { MutableInteractionSource() }
        val playPressed by playInteraction.collectIsPressedAsState()
        val playScale by animateFloatAsState(
            targetValue = if (playPressed) 0.92f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "play_scale",
        )

        val nextInteraction = remember { MutableInteractionSource() }
        val nextPressed by nextInteraction.collectIsPressedAsState()
        val nextScale by animateFloatAsState(
            targetValue = if (nextPressed) 0.84f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "next_scale",
        )

        val frostedControls = com.meoify.music.ui.navigation.LocalSettings.current.blurPlayerControls
        val tonalButtonColor = if (frostedControls) {
            Color.White.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        }
        val controlBorder = if (frostedControls) {
            androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
        } else {
            null
        }
        val tonalIconColor = MaterialTheme.colorScheme.onSurface

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.skipPrevious()
                },
                interactionSource = prevInteraction,
                shape = CircleShape,
                color = tonalButtonColor,
                border = controlBorder,
                modifier = Modifier
                    .size(64.dp)
                    .graphicsLayer {
                        scaleX = prevScale
                        scaleY = prevScale
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = MeoifyIcons.SkipPrevious,
                        contentDescription = "Previous",
                        tint = tonalIconColor,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    (onTogglePlayOverride ?: actions.togglePlayPause)()
                },
                interactionSource = playInteraction,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .height(72.dp)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    },
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.isPreparing || state.isBuffering) {
                        com.meoify.music.ui.components.ExpressiveLoadingIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                    } else {
                        Icon(
                            imageVector = if (state.isPlaying) MeoifyIcons.Pause else MeoifyIcons.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = if (state.isPlaying) "Pause" else "Play",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    actions.skipNext()
                },
                interactionSource = nextInteraction,
                shape = CircleShape,
                color = tonalButtonColor,
                border = controlBorder,
                modifier = Modifier
                    .size(64.dp)
                    .graphicsLayer {
                        scaleX = nextScale
                        scaleY = nextScale
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = MeoifyIcons.SkipNext,
                        contentDescription = "Next",
                        tint = tonalIconColor,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Material 3 Expressive icon pills: Shuffle | Audio Output | Repeat
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val shuffleActive = state.shuffle
            val shuffleShape = com.meoify.music.ui.components.connectedHorizontalItemShape(0, 3, outer = 24.dp, inner = 8.dp)
            Surface(
                onClick = actions.toggleShuffle,
                shape = shuffleShape,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        MeoifyIcons.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffleActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            val isBt = !state.muted && state.outputType.isBluetoothAudio()
            val outputShape = com.meoify.music.ui.components.connectedHorizontalItemShape(1, 3, outer = 24.dp, inner = 8.dp)
            Surface(
                onClick = onShowVolume,
                shape = outputShape,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (state.muted) {
                        Icon(
                            imageVector = MeoifyIcons.VolumeOff,
                            contentDescription = "Muted",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        val icon = if (isBt) MeoifyIcons.BluetoothAudio else when (state.outputType) {
                            android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET, android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> MeoifyIcons.Headphones
                            android.media.AudioDeviceInfo.TYPE_USB_DEVICE, android.media.AudioDeviceInfo.TYPE_USB_HEADSET, android.media.AudioDeviceInfo.TYPE_USB_ACCESSORY -> MeoifyIcons.Usb
                            else -> MeoifyIcons.Speaker
                        }
                        BadgedBox(
                            badge = {
                                if (isBt && state.bluetoothBattery != null) {
                                    Badge(
                                        containerColor = batteryColor(state.bluetoothBattery),
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ) {
                                        Text("${state.bluetoothBattery}%", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = "Volume and output device: ${outputLabel(state.outputType)}",
                                tint = if (isBt) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
                                },
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            val repeatActive = state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF
            val repeatShape = com.meoify.music.ui.components.connectedHorizontalItemShape(2, 3, outer = 24.dp, inner = 8.dp)
            Surface(
                onClick = actions.cycleRepeat,
                shape = repeatShape,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            MeoifyIcons.Repeat
                        },
                        contentDescription = "Repeat",
                        tint = if (repeatActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MotionCanvas(
    url: String?,
    fallbackUrl: String? = null,
    accent: Color,
    modifier: Modifier = Modifier,
    cornerRadius: androidx.compose.ui.unit.Dp = 14.dp,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
    ) {
        ArtworkImage(
            url = url,
            fallbackUrl = fallbackUrl,
            contentDescription = "Album artwork",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun WavySeekBar(
    progress: Float,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    playing: Boolean = true,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableStateOf(0f) }
    var lastTickBucket by remember { mutableStateOf(-1) }
    val haptic = LocalHapticFeedback.current
    val shown = (if (dragging) dragProgress else progress).coerceIn(0f, 1f)
    // Match the play/pause button so the seek bar reads as part of the same control.
    val progressColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f)
    val knobColor = MaterialTheme.colorScheme.onSurface
    val wave = rememberInfiniteTransition(label = "seekWave")
    val phase by wave.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "seekWavePhase",
    )
    // Freeze the wave while paused: the shape stays but nothing moves.
    val wavePhase = if (playing || dragging) phase else 0f

    Canvas(
        modifier = modifier
            .height(44.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeek(((offset.x / size.width).coerceIn(0f, 1f) * durationMs).toLong())
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragProgress = (offset.x / size.width).coerceIn(0f, 1f)
                        lastTickBucket = -1
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    onHorizontalDrag = { change, _ ->
                        dragProgress = (change.position.x / size.width).coerceIn(0f, 1f)
                        // One light tick per 5% of the track while scrubbing.
                        val bucket = (dragProgress * 20f).toInt()
                        if (bucket != lastTickBucket) {
                            lastTickBucket = bucket
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = {
                        dragging = false
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSeek((dragProgress * durationMs).toLong())
                    },
                    onDragCancel = {
                        dragging = false
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSeek((dragProgress * durationMs).toLong())
                    },
                )
            },
    ) {
        val centerY = size.height / 2f
        val progressX = size.width * shown
        val amplitude = 4.2.dp.toPx()
        val wavelength = size.width / 7.5f

        drawLine(
            color = trackColor,
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round,
        )

        if (progressX > 0f) {
            clipRect(right = progressX) {
                val path = Path()
                path.moveTo(0f, centerY)
                var x = 0f
                while (x <= size.width) {
                    val y = centerY + sin((x / wavelength) * 2f * PI + wavePhase).toFloat() * amplitude
                    path.lineTo(x, y)
                    x += 3f
                }
                drawPath(
                    path = path,
                    color = progressColor,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            drawPath(
                path = Path().apply {
                    moveTo(0f, centerY)
                    var x = 0f
                    while (x <= progressX) {
                        val y = centerY + sin((x / wavelength) * 2f * PI + wavePhase).toFloat() * amplitude
                        lineTo(x, y)
                        x += 3f
                    }
                },
                color = progressColor.copy(alpha = 0.35f),
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        drawCircle(
            color = progressColor.copy(alpha = 0.28f),
            radius = 15.dp.toPx(),
            center = Offset(progressX, centerY),
        )
        drawCircle(
            color = knobColor,
            radius = 8.5.dp.toPx(),
            center = Offset(progressX, centerY),
        )
        drawCircle(
            color = progressColor,
            radius = 4.6.dp.toPx(),
            center = Offset(progressX, centerY),
        )
    }
}

@Composable
private fun CircleAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 48.dp,
    background: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = CircleShape,
        color = background,
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(size * 0.46f),
            )
        }
    }
}

@Composable
private fun LyricsPreview(
    lyrics: TrackLyrics?,
    positionMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
) {
    val hasSynced = lyrics != null && lyrics.synced && lyrics.lines.isNotEmpty()
    val plainLines = remember(lyrics, hasSynced) {
        if (hasSynced || lyrics?.plain.isNullOrBlank()) {
            emptyList()
        } else {
            lyrics.plain.lines().map { it.trim() }.filter { it.isNotBlank() }
        }
    }
    val currentIndex = remember(lyrics, hasSynced, plainLines, positionMs, durationMs) {
        when {
            hasSynced -> lyrics!!.lines.indexOfLast { it.timeMs <= positionMs }
            plainLines.isNotEmpty() -> {
                if (durationMs > 0L) {
                    val progress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    (progress * plainLines.size).toInt().coerceIn(0, plainLines.lastIndex)
                } else {
                    0
                }
            }
            else -> -1
        }
    }
    val rawCurrent = when {
        hasSynced -> lyrics!!.lines.getOrNull(currentIndex)?.text?.trim().orEmpty()
        plainLines.isNotEmpty() -> plainLines.getOrNull(currentIndex).orEmpty()
        else -> ""
    }
    val rawNext = when {
        hasSynced -> lyrics!!.lines.getOrNull(currentIndex + 1)?.text?.trim().orEmpty()
        plainLines.isNotEmpty() -> plainLines.getOrNull(currentIndex + 1).orEmpty()
        else -> ""
    }
    val romanize = com.meoify.music.ui.navigation.LocalSettings.current.romanizeLyrics
    val current = if (romanize && rawCurrent.isNotBlank()) {
        com.meoify.music.util.LyricRomanizer.romanize(rawCurrent)
    } else {
        rawCurrent
    }
    val next = if (romanize && rawNext.isNotBlank()) {
        com.meoify.music.util.LyricRomanizer.romanize(rawNext)
    } else {
        rawNext
    }

    Box(
        modifier = modifier.height(64.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (current.isNotBlank() || next.isNotBlank()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (current.isNotBlank()) {
                    Text(
                        text = current,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (next.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = next,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricsView(
    lyrics: TrackLyrics?,
    loading: Boolean,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    trackTitle: String,
    trackArtist: String,
    artworkUrl: String?,
    accent: Color,
    blurBackground: Boolean = false,
    onBack: () -> Unit,
    onSeek: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val tapInteraction = remember { MutableInteractionSource() }
    val currentIndex = lyrics?.lines?.indexOfLast { it.timeMs <= positionMs } ?: -1
    var centered by remember(lyrics) { mutableStateOf(false) }

    var pickerMode by remember(trackTitle, lyrics) { mutableStateOf(false) }
    var selectedIndices by remember(trackTitle, lyrics) { mutableStateOf(emptySet<Int>()) }
    var showShareLyricsSheet by remember { mutableStateOf(false) }

    val lyricsSettings = com.meoify.music.ui.navigation.LocalSettings.current
    val romanize = lyricsSettings.romanizeLyrics
    val translateLyrics = lyricsSettings.translateLyrics
    val translateProvider = lyricsSettings.translateProvider
    val translateLanguage = lyricsSettings.translateLanguage
    val rawSelectableLines: List<String> = remember(lyrics, trackTitle, trackArtist) {
        when {
            lyrics != null && lyrics.synced && lyrics.lines.isNotEmpty() ->
                lyrics.lines.map { it.text.ifBlank { "♪" } }

            lyrics != null && !lyrics.plain.isNullOrBlank() ->
                lyrics.plain.lines().map { it.trim() }.filter { it.isNotBlank() }

            else -> listOf(
                "Turn up the night, let the rhythm take hold",
                "Every beat echoing stories untold",
                "Lost in the melody, floating through space",
                "Chasing the sound at our own steady pace",
                "Lights on the ceiling, the bass in the floor",
                "Playing \"${trackTitle.ifBlank { "this song" }}\" forevermore",
            )
        }
    }
    var translatedLyrics by remember(lyrics, translateLyrics, translateProvider, translateLanguage) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    LaunchedEffect(lyrics, translateLyrics, translateProvider, translateLanguage) {
        if (!translateLyrics) {
            translatedLyrics = emptyMap()
            return@LaunchedEffect
        }
        val targetLines = rawSelectableLines.map { it.trim() }.filter { it.isNotEmpty() && it != "♪" }.distinct()
        if (targetLines.isEmpty()) {
            translatedLyrics = emptyMap()
            return@LaunchedEffect
        }
        val provider = com.meoify.music.util.LyricTranslator.providerFromName(translateProvider)
        val accumulated = mutableMapOf<String, String>()
        // Stream translations in small chunks so the first visible lines appear immediately.
        for (chunk in targetLines.chunked(12)) {
            val partial = com.meoify.music.util.LyricTranslator.translateLines(
                lines = chunk,
                provider = provider,
                targetLanguage = translateLanguage,
            )
            if (partial.isNotEmpty()) {
                accumulated.putAll(partial)
                translatedLyrics = accumulated.toMap()
            }
        }
    }
    val selectableLines: List<String> = remember(rawSelectableLines, romanize) {
        rawSelectableLines.map { raw ->
            if (romanize && raw.isNotBlank()) com.meoify.music.util.LyricRomanizer.romanize(raw) else raw
        }
    }

    LaunchedEffect(lyrics, currentIndex, pickerMode) {
        if (pickerMode || currentIndex < 0) return@LaunchedEffect
        val target = (currentIndex - 2).coerceAtLeast(0)
        if (centered) {
            listState.animateScrollToItem(target)
        } else {
            listState.scrollToItem(target)
            centered = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 22.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            MeoifyIcons.KeyboardArrowDown,
                            contentDescription = "Back to player",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (pickerMode) "PICK UP TO 4 LINES" else "LYRICS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (pickerMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.6.sp,
                    )
                    Text(
                        text = trackTitle.ifBlank { "Now playing" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        pickerMode = !pickerMode
                        if (!pickerMode) selectedIndices = emptySet()
                    },
                    shape = CircleShape,
                    color = if (pickerMode) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (pickerMode) MeoifyIcons.Close else MeoifyIcons.Share,
                            contentDescription = if (pickerMode) "Cancel lyric selection" else "Select lyrics to share",
                            tint = if (pickerMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && !pickerMode -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        com.meoify.music.ui.components.ExpressiveLoadingIndicator(color = MaterialTheme.colorScheme.onSurface)
                    }

                    pickerMode -> LazyColumn(
                        contentPadding = PaddingValues(top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(selectableLines.size) { index ->
                            val lineText = selectableLines[index]
                            val selected = index in selectedIndices
                            val bg = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                            }
                            val fg = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                            }
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedIndices = if (selected) {
                                        selectedIndices - index
                                    } else if (selectedIndices.size < 4) {
                                        selectedIndices + index
                                    } else {
                                        onFeedback("You can select up to 4 lines")
                                        selectedIndices
                                    }
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = bg,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = lineText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = fg,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }

                    lyrics == null || lyrics.isEmpty -> Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Lyrics aren't available for this track.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    lyrics.synced && lyrics.lines.isNotEmpty() -> {
                        val centerAligned = com.meoify.music.ui.navigation.LocalSettings.current.centerAlignedLyrics
                        val lineAlign = if (centerAligned) TextAlign.Center else TextAlign.Start
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(vertical = 70.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(lyrics.lines.size) { index ->
                                val line = lyrics.lines[index]
                                val active = index == currentIndex
                                val rawText = line.text.ifBlank { "♪" }
                                val displayOriginal = if (romanize) {
                                    com.meoify.music.util.LyricRomanizer.romanize(rawText)
                                } else {
                                    rawText
                                }
                                val translatedLine = if (translateLyrics) {
                                    translatedLyrics[rawText.trim()]
                                        ?.takeIf { it.isNotBlank() && !it.equals(rawText.trim(), ignoreCase = true) }
                                } else {
                                    null
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            interactionSource = tapInteraction,
                                            indication = null,
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSeek(line.timeMs)
                                        }
                                        .padding(vertical = 10.dp),
                                ) {
                                    Text(
                                        text = displayOriginal,
                                        textAlign = lineAlign,
                                        style = if (active) {
                                            MaterialTheme.typography.headlineMedium.copy(
                                                fontSize = 28.sp,
                                                lineHeight = 35.sp,
                                                shadow = androidx.compose.ui.graphics.Shadow(
                                                    color = accent.copy(alpha = 0.85f),
                                                    blurRadius = 24f,
                                                ),
                                            )
                                        } else {
                                            MaterialTheme.typography.titleLarge.copy(
                                                fontSize = 20.sp,
                                                lineHeight = 26.sp,
                                            )
                                        },
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (active) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.40f)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (translatedLine != null) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = translatedLine,
                                            textAlign = lineAlign,
                                            style = if (active) {
                                                MaterialTheme.typography.bodyLarge.copy(
                                                    fontSize = 18.sp,
                                                    lineHeight = 24.sp,
                                                )
                                            } else {
                                                MaterialTheme.typography.bodyMedium.copy(
                                                    fontSize = 14.sp,
                                                    lineHeight = 19.sp,
                                                )
                                            },
                                            fontWeight = FontWeight.Medium,
                                            color = if (active) {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        val centerAligned = com.meoify.music.ui.navigation.LocalSettings.current.centerAlignedLyrics
                        val lineAlign = if (centerAligned) TextAlign.Center else TextAlign.Start
                        val plainLines = remember(lyrics.plain) {
                            lyrics.plain.orEmpty().lines().map { it.trim() }.filter { it.isNotBlank() }
                        }
                        val estimatedIndex = if (durationMs > 0L && plainLines.isNotEmpty()) {
                            ((positionMs.toFloat() / durationMs.toFloat()) * plainLines.size)
                                .toInt()
                                .coerceIn(0, plainLines.lastIndex)
                        } else {
                            0
                        }
                        LaunchedEffect(estimatedIndex, plainLines.size) {
                            if (plainLines.isNotEmpty() && estimatedIndex in plainLines.indices) {
                                listState.animateScrollToItem((estimatedIndex - 2).coerceAtLeast(0))
                            }
                        }
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(vertical = 70.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(plainLines.size) { index ->
                                val rawLine = plainLines[index]
                                val active = index == estimatedIndex
                                val displayOriginal = if (romanize) {
                                    com.meoify.music.util.LyricRomanizer.romanize(rawLine)
                                } else {
                                    rawLine
                                }
                                val translatedLine = if (translateLyrics) {
                                    translatedLyrics[rawLine]
                                        ?.takeIf { it.isNotBlank() && !it.equals(rawLine, ignoreCase = true) }
                                } else {
                                    null
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            interactionSource = tapInteraction,
                                            indication = null,
                                        ) {
                                            if (durationMs > 0L && plainLines.isNotEmpty()) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val targetMs = (durationMs * index / plainLines.size)
                                                onSeek(targetMs)
                                            }
                                        }
                                        .padding(vertical = 10.dp),
                                ) {
                                    Text(
                                        text = displayOriginal,
                                        textAlign = lineAlign,
                                        style = if (active) {
                                            MaterialTheme.typography.headlineMedium.copy(
                                                fontSize = 28.sp,
                                                lineHeight = 35.sp,
                                                shadow = androidx.compose.ui.graphics.Shadow(
                                                    color = accent.copy(alpha = 0.85f),
                                                    blurRadius = 24f,
                                                ),
                                            )
                                        } else {
                                            MaterialTheme.typography.titleLarge.copy(
                                                fontSize = 20.sp,
                                                lineHeight = 26.sp,
                                            )
                                        },
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (active) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.40f)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (translatedLine != null) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = translatedLine,
                                            textAlign = lineAlign,
                                            style = if (active) {
                                                MaterialTheme.typography.bodyLarge.copy(
                                                    fontSize = 18.sp,
                                                    lineHeight = 24.sp,
                                                )
                                            } else {
                                                MaterialTheme.typography.bodyMedium.copy(
                                                    fontSize = 14.sp,
                                                    lineHeight = 19.sp,
                                                )
                                            },
                                            fontWeight = FontWeight.Medium,
                                            color = if (active) {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = pickerMode && selectedIndices.isNotEmpty(),
                    enter = fadeIn() + androidx.compose.animation.scaleIn(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        initialScale = 0.85f,
                    ),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp),
                ) {
                    Surface(
                        onClick = { showShareLyricsSheet = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        tonalElevation = 8.dp,
                        shadowElevation = 10.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = MeoifyIcons.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Share Lyrics (${selectedIndices.size}/4)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            WavySeekBar(
                progress = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
                durationMs = durationMs,
                onSeek = onSeek,
                modifier = Modifier.fillMaxWidth(),
                playing = isPlaying,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatDuration(positionMs),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(56.dp),
                )

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircleAction(
                        icon = MeoifyIcons.SkipPrevious,
                        contentDescription = "Previous",
                        tint = MaterialTheme.colorScheme.onSurface,
                        size = 48.dp,
                        background = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        onClick = onPrevious,
                    )
                    Spacer(Modifier.width(14.dp))
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTogglePlay()
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) MeoifyIcons.Pause else MeoifyIcons.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    CircleAction(
                        icon = MeoifyIcons.SkipNext,
                        contentDescription = "Next",
                        tint = MaterialTheme.colorScheme.onSurface,
                        size = 48.dp,
                        background = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        onClick = onNext,
                    )
                }

                Text(
                    text = if (durationMs > 0) "-${formatDuration((durationMs - positionMs).coerceAtLeast(0L))}" else "--:--",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(56.dp),
                )
            }

            Spacer(Modifier.height(6.dp))
        }

        if (showShareLyricsSheet && selectedIndices.isNotEmpty()) {
            val chosen = selectedIndices.sorted().mapNotNull { selectableLines.getOrNull(it) }
            ShareLyricsStorySheet(
                trackTitle = trackTitle,
                trackArtist = trackArtist,
                artworkUrl = artworkUrl,
                selectedLines = chosen,
                onDismiss = { showShareLyricsSheet = false },
                onFeedback = onFeedback,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSheet(
    state: PlayerUiState,
    onDismiss: () -> Unit,
    onPlayAt: (Int) -> Unit,
    onMore: (Track) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClearUpcoming: () -> Unit,
    onPrevious: () -> Unit,
) {
    var draggingIndex by remember { mutableStateOf(-1) }
    var dragDistance by remember { mutableStateOf(0f) }
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val fallbackRowHeight = with(density) { 72.dp.toPx() }
    var rowHeight by remember { mutableStateOf(fallbackRowHeight) }
    val hasUpcoming = state.queueIndex in state.queue.indices &&
            state.queueIndex < state.queue.lastIndex

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Queue",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = state.sourceTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "${state.queue.size} songs",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                if (state.queueIndex > 0) {
                    Surface(
                        onClick = onPrevious,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = MeoifyIcons.SkipPrevious,
                                contentDescription = "Previous track",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                }
                if (hasUpcoming) {
                    Surface(
                        onClick = onClearUpcoming,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = MeoifyIcons.Delete,
                                contentDescription = "Clear upcoming songs",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
            if (state.queue.isNotEmpty()) {
                Text(
                    text = "Hold a song to reorder · Swipe right to remove",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
            ) {
                items(state.queue.size) { index ->
                    val track = state.queue[index]
                    val itemShape = com.meoify.music.ui.components.connectedVerticalItemShape(
                        index = index,
                        count = state.queue.size,
                        outer = 20.dp,
                        inner = 6.dp,
                    )
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.StartToEnd) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRemove(index)
                            }
                            false
                        },
                    )
                    val rowModifier = Modifier
                        .zIndex(if (draggingIndex == index) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (draggingIndex == index) dragDistance else 0f
                        }
                    SwipeToDismissBox(
                        state = dismissState,
                        modifier = rowModifier,
                        enableDismissFromStartToEnd = true,
                        enableDismissFromEndToStart = false,
                        backgroundContent = {
                            val dismissing = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd ||
                                    dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                            val dismissFraction = if (dismissing) dismissState.progress.coerceIn(0f, 1f) else 0f
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 2.dp)
                                    .clip(itemShape)
                                    .background(
                                        if (dismissFraction > 0f) {
                                            MaterialTheme.colorScheme.errorContainer.copy(
                                                alpha = (0.2f + dismissFraction * 0.8f).coerceIn(0f, 1f),
                                            )
                                        } else {
                                            Color.Transparent
                                        },
                                    ),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (dismissFraction > 0f) {
                                    Row(
                                        modifier = Modifier.padding(start = 22.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = MeoifyIcons.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer.copy(
                                                alpha = dismissFraction.coerceIn(0f, 1f),
                                            ),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "Remove",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onErrorContainer.copy(
                                                alpha = dismissFraction.coerceIn(0f, 1f),
                                            ),
                                        )
                                    }
                                }
                            }
                        },
                    ) {
                        TrackCard(
                            track = track,
                            isCurrent = track.id == state.track?.id,
                            onClick = { onPlayAt(index) },
                            onMoreClick = { onMore(track) },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = itemShape,
                            modifier = Modifier.pointerInput(index) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        draggingIndex = index
                                        dragDistance = 0f
                                        rowHeight = listState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.index == index }
                                            ?.size?.toFloat()
                                            ?.takeIf { it > 0f }
                                            ?: fallbackRowHeight
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragDistance += dragAmount.y
                                        val steps = (dragDistance / rowHeight).roundToInt()
                                        if (steps != 0) {
                                            val current = draggingIndex
                                            val max = listState.layoutInfo.totalItemsCount - 1
                                            val target = (current + steps).coerceIn(0, max)
                                            if (current >= 0 && target != current) {
                                                onMove(current, target)
                                                draggingIndex = target
                                            }
                                            dragDistance -= steps * rowHeight
                                        }
                                    },
                                    onDragEnd = {
                                        draggingIndex = -1
                                        dragDistance = 0f
                                    },
                                    onDragCancel = {
                                        draggingIndex = -1
                                        dragDistance = 0f
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
