package com.meoify.music.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInCubic
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.Dialog
import kotlin.math.roundToInt
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meoify.music.BuildConfig
import com.meoify.music.data.UpdateChecker
import com.meoify.music.data.model.Track
import com.meoify.music.ui.components.ChangelogSheet
import com.meoify.music.ui.components.MeoifyIcons
import com.meoify.music.ui.components.MiniPlayer
import com.meoify.music.ui.navigation.Destination
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalBottomContentInset
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.navigation.LocalPlayerState
import com.meoify.music.ui.screens.detail.DetailScreen
import com.meoify.music.ui.screens.home.HomeScreen
import com.meoify.music.ui.screens.library.LibraryScreen
import com.meoify.music.ui.screens.login.YouTubeLoginScreen
import com.meoify.music.ui.screens.onboarding.WelcomeScreen
import com.meoify.music.ui.screens.player.PlayerScreen
import com.meoify.music.ui.screens.search.SearchScreen
import com.meoify.music.ui.screens.stats.ListeningStatsScreen
import com.meoify.music.ui.screens.settings.SettingsScreen
import com.meoify.music.ui.theme.SmoothCornerShape
import com.meoify.music.util.openUrl
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private sealed interface ShellScreen {
    data object Login : ShellScreen
    data object Onboarding : ShellScreen
    data object Settings : ShellScreen
    data object Tabs : ShellScreen
    data class Detail(val destination: Destination) : ShellScreen
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeoifyScaffold(
    tab: Tab,
    onTabChange: (Tab) -> Unit,
    detailStack: androidx.compose.runtime.snapshots.SnapshotStateList<Destination>,
    showPlayer: Boolean,
    onShowPlayerChange: (Boolean) -> Unit,
    pendingSearch: String?,
    onConsumedPending: () -> Unit,
    trackMenuTrack: Track?,
    trackMenuPlaylistId: String?,
    onTrackMenuDismiss: () -> Unit,
    addToPlaylistTrack: Track?,
    onAddToPlaylistDismiss: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    showCreatePlaylist: Boolean,
    onShowCreatePlaylist: (Boolean) -> Unit,
    newPlaylistName: String,
    onNewPlaylistNameChange: (String) -> Unit,
    settingsOpen: Boolean,
    libraryDownloadsSignal: Int = 0,
    onConsumedLibraryDownloadsSignal: () -> Unit = {},
    onSettingsOpenChange: (Boolean) -> Unit,
    onDetailDismissed: (Destination) -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    val actions = LocalAppActions.current
    var loginOpen by remember { mutableStateOf(false) }

    fun closeDetail() {
        if (detailStack.isNotEmpty()) {
            onDetailDismissed(detailStack.removeAt(detailStack.lastIndex))
        }
    }

    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.meoify.music.MeoifyApplication
    val settings by app.container.settings.settings.collectAsStateWithLifecycle()
    val ltSession by app.container.listenTogether.session.collectAsStateWithLifecycle()
    var showBubbleChat by remember { mutableStateOf(false) }
    LaunchedEffect(ltSession.connected, ltSession.chatBubbleEnabled) {
        if (!ltSession.connected || !ltSession.chatBubbleEnabled) {
            showBubbleChat = false
        }
    }
    val playerState = LocalPlayerState.current
    val library = LocalLibrary.current

    val statsVisible = true
    val pagerTabs = remember(statsVisible) {
        buildList {
            add(Tab.Home)
            if (statsVisible) add(Tab.Stats)
            add(Tab.Library)
            add(Tab.Search)
        }
    }
    LaunchedEffect(statsVisible, tab) {
        if (!statsVisible && tab == Tab.Stats) onTabChange(Tab.Home)
    }

    val hasBack =
        showPlayer || trackMenuTrack != null || detailStack.isNotEmpty() || tab != Tab.Home || settingsOpen || loginOpen
    BackHandler(enabled = hasBack) {
        when {
            showPlayer -> onShowPlayerChange(false)
            trackMenuTrack != null -> onTrackMenuDismiss()
            loginOpen -> loginOpen = false
            detailStack.isNotEmpty() -> closeDetail()
            settingsOpen -> onSettingsOpenChange(false)
            tab != Tab.Home -> onTabChange(Tab.Home)
        }
    }

    // Chrome is available on the main tabs and in Settings. Opening a
    // playlist/album/artist drops the tab bar so the detail page owns the
    // bottom of the screen.
    val chromeAllowed = settings.onboardingCompleted && !loginOpen && !showPlayer
    val showMiniPlayer = chromeAllowed && playerState.track != null
    val showNavBar = chromeAllowed && !settingsOpen && detailStack.isEmpty()
    val showBottomBar = showMiniPlayer || showNavBar
    var lastContentTab by remember { mutableStateOf(if (tab == Tab.Search) Tab.Home else tab) }
    LaunchedEffect(tab) {
        if (tab != Tab.Search) lastContentTab = tab
    }

    // Check on launch and again whenever the app comes back to the foreground,
    // so a release published while Meoify is still in memory is not missed.
    // Resumes are throttled to one check a minute to stay well inside GitHub's
    // anonymous API quota.
    var latestRelease by remember { mutableStateOf<UpdateChecker.Release?>(null) }
    var pendingUpdate by remember { mutableStateOf<UpdateChecker.Release?>(null) }
    var promptShown by remember { mutableStateOf(false) }
    var showChangelog by remember { mutableStateOf(false) }
    var updateCheckTick by remember { mutableIntStateOf(0) }
    var lastUpdateCheckAt by remember { mutableLongStateOf(0L) }
    var lastCheckedPrereleases by remember { mutableStateOf(settings.includePrereleases) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        updateCheckTick++
    }

    LaunchedEffect(settings.onboardingCompleted, settings.includePrereleases, updateCheckTick) {
        if (!settings.onboardingCompleted) return@LaunchedEffect
        val now = System.currentTimeMillis()
        val channelChanged = settings.includePrereleases != lastCheckedPrereleases
        if (!channelChanged && lastUpdateCheckAt != 0L && now - lastUpdateCheckAt < 60_000L) {
            return@LaunchedEffect
        }
        lastCheckedPrereleases = settings.includePrereleases
        // Record the attempt only after it finishes. If an ON_RESUME tick cancels
        // this effect mid-check, the restarted effect must still be allowed to
        // run; otherwise the auto popup is silently skipped on cold start.
        val latest = try {
            UpdateChecker.latest(includePrereleases = settings.includePrereleases)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            if (isActive) lastUpdateCheckAt = System.currentTimeMillis()
        } ?: return@LaunchedEffect
        val shouldOffer = UpdateChecker.shouldOfferUpdate(
            release = latest,
            installedVersion = BuildConfig.VERSION_NAME,
            isInstalledPrerelease = BuildConfig.IS_PRERELEASE,
            installedSha = BuildConfig.BUILD_SHA,
            includePrereleases = settings.includePrereleases,
        )
        if (shouldOffer &&
            latest.updateKey != settings.skippedUpdateVersion
        ) {
            if (latestRelease?.updateKey != latest.updateKey) promptShown = false
            latestRelease = latest
        }
    }

    val onHome = settings.onboardingCompleted && !loginOpen && !settingsOpen &&
            !showPlayer && detailStack.isEmpty() && tab == Tab.Home

    LaunchedEffect(onHome, latestRelease?.updateKey) {
        val release = latestRelease ?: return@LaunchedEffect
        if (!onHome || promptShown) return@LaunchedEffect
        delay(3_000)
        promptShown = true
        pendingUpdate = release
    }

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val navigationBarInset = with(density) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    }
    var chromeHeightPx by remember { mutableIntStateOf(0) }
    val chromeHeight = with(density) { chromeHeightPx.toDp() }
    // The chrome floats over the page instead of reserving an opaque strip:
    // lists add this inset to their own content so the last row can still
    // scroll clear of the pills, while everything else stays visible behind
    // them (and behind the transparent system navigation bar).
    val contentBottomInset = if (showBottomBar) chromeHeight else navigationBarInset
    val outerBottomPadding = 0.dp

    val screenTarget: ShellScreen = when {
        loginOpen -> ShellScreen.Login
        !settings.onboardingCompleted -> ShellScreen.Onboarding
        settingsOpen -> ShellScreen.Settings
        detailStack.isNotEmpty() -> ShellScreen.Detail(detailStack.last())
        else -> ShellScreen.Tabs
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val blurExpansion = (showPlayer && settings.blurPlayerExpansion) ||
                (settings.blurSheetsAndDialogs && (trackMenuTrack != null || addToPlaylistTrack != null || showCreatePlaylist))
        val blurRadius = (settings.blurIntensity * 0.5f).coerceIn(6f, 32f).dp
        Scaffold(
            modifier = Modifier.then(if (blurExpansion) Modifier.blur(blurRadius) else Modifier),
            containerColor = MaterialTheme.colorScheme.background,
            // Detail pages draw their own header behind the status bar so the
            // artwork colour reaches the top edge instead of leaving a strip.
            // The bottom inset is left out on purpose: pages continue behind
            // the system navigation bar, which stays transparent.
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    snackbarHostState,
                    modifier = Modifier.padding(
                        bottom = if (showBottomBar) chromeHeight else outerBottomPadding,
                    ),
                )
            },
        ) { padding ->
            val contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layoutDirection),
                top = padding.calculateTopPadding(),
                end = padding.calculateEndPadding(layoutDirection),
                bottom = outerBottomPadding,
            )
            CompositionLocalProvider(LocalBottomContentInset provides contentBottomInset) {
                val playlistOverlay = (screenTarget as? ShellScreen.Detail)?.takeIf {
                    it.destination is Destination.Playlist ||
                        it.destination is Destination.LocalPlaylist ||
                        it.destination is Destination.Liked ||
                        it.destination is Destination.Album ||
                        it.destination is Destination.Artist ||
                        it.destination is Destination.Browse
                }
                val settingsOverlay = screenTarget == ShellScreen.Settings
                var lastPlaylistOverlay by remember { mutableStateOf<ShellScreen.Detail?>(null) }
                if (playlistOverlay != null) {
                    lastPlaylistOverlay = playlistOverlay
                }
                val baseTarget = if (playlistOverlay != null || settingsOverlay) ShellScreen.Tabs else screenTarget
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentPadding),
                ) {
                    when (val target = baseTarget) {
                            // Login wins over onboarding: tapping "Sign in" on the
                            // welcome screen must actually open the sign-in page.
                            ShellScreen.Login -> YouTubeLoginScreen(
                                onBack = { loginOpen = false },
                                onSignedIn = {
                                    app.container.settings.setOnboardingCompleted(true)
                                    loginOpen = false
                                },
                            )

                            ShellScreen.Onboarding -> WelcomeScreen(
                                onSignIn = { loginOpen = true },
                                onCreateLocalProfile = { name ->
                                    app.container.settings.setLocalProfileName(name)
                                    app.container.settings.setOnboardingCompleted(true)
                                },
                            )

                            ShellScreen.Settings -> SettingsScreen(
                                onBack = { onSettingsOpenChange(false) },
                                onOpenLogin = { loginOpen = true },
                            )

                            is ShellScreen.Detail -> DetailScreen(
                                destination = target.destination,
                                onBack = { closeDetail() },
                            )

                            ShellScreen.Tabs -> {
                                val tabs = pagerTabs.filterNot { it == Tab.Search }
                                val displayTab = if (tab == Tab.Search) lastContentTab else tab
                                val pagerState = rememberPagerState(
                                    initialPage = tabs.indexOf(displayTab).coerceAtLeast(0),
                                ) { tabs.size }
                                LaunchedEffect(displayTab, tabs) {
                                    val page = tabs.indexOf(displayTab).coerceAtLeast(0)
                                    if (pagerState.currentPage != page) {
                                        pagerState.animateScrollToPage(
                                            page = page,
                                            animationSpec = tween(
                                                durationMillis = 360,
                                                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                                            ),
                                        )
                                    }
                                }
                                // Only commit the tab after a swipe settles, so
                                // swiping several pages does not fight the
                                // pager's own animation.
                                val pagerHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                                LaunchedEffect(pagerState) {
                                    var previousPage = pagerState.settledPage
                                    snapshotFlow { pagerState.settledPage }.collect { page ->
                                        if (page != previousPage) {
                                            previousPage = page
                                            pagerHaptic.performHapticFeedback(
                                                androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove,
                                            )
                                        }
                                        if (tab != Tab.Search) {
                                            tabs.getOrNull(page)?.let(onTabChange)
                                        }
                                    }
                                }
                                HorizontalPager(
                                    state = pagerState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .windowInsetsPadding(
                                            WindowInsets.systemBars.only(
                                                WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
                                            ),
                                        ),
                                    userScrollEnabled = showNavBar && tab != Tab.Search,
                                    // Compose the neighbouring tab before the
                                    // finger moves, so the first swipe frame is
                                    // not spent building a heavy screen.
                                    beyondViewportPageCount = 1,
                                ) { page ->
                                    when (tabs[page]) {
                                        Tab.Home -> HomeScreen(
                                            onOpenLogin = { loginOpen = true },
                                        )
                                        Tab.Search -> SearchScreen(
                                            pendingSearch = pendingSearch,
                                            onConsumedPending = onConsumedPending,
                                            onBack = { onTabChange(Tab.Home) },
                                        )

                                        Tab.Library -> LibraryScreen(
                                            onShowCreatePlaylist = onShowCreatePlaylist,
                                            onAddToPlaylist = onAddToPlaylist,
                                            selectDownloadsSignal = libraryDownloadsSignal,
                                            onConsumedDownloadsSignal = onConsumedLibraryDownloadsSignal,
                                        )

                                        Tab.Stats -> ListeningStatsScreen()
                                    }
                                }
                            }
                    }
                    AnimatedVisibility(
                        visible = tab == Tab.Search && baseTarget == ShellScreen.Tabs,
                        enter = slideInHorizontally(
                            animationSpec = tween(
                                durationMillis = 380,
                                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                            ),
                        ) { it },
                        exit = slideOutHorizontally(
                            animationSpec = tween(
                                durationMillis = 340,
                                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                            ),
                        ) { it },
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(
                                    WindowInsets.systemBars.only(
                                        WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
                                    ),
                                ),
                            color = MaterialTheme.colorScheme.background,
                        ) {
                            SearchScreen(
                                pendingSearch = pendingSearch,
                                onConsumedPending = onConsumedPending,
                                onBack = { onTabChange(lastContentTab) },
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = settingsOverlay,
                        enter = slideInHorizontally(
                            animationSpec = tween(
                                durationMillis = 380,
                                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                            ),
                        ) { it },
                        exit = slideOutHorizontally(
                            animationSpec = tween(
                                durationMillis = 340,
                                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                            ),
                        ) { it },
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background,
                        ) {
                            SettingsScreen(
                                onBack = { onSettingsOpenChange(false) },
                                onOpenLogin = { loginOpen = true },
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = playlistOverlay != null,
                        enter = slideInHorizontally(
                            animationSpec = tween(
                                durationMillis = 380,
                                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                            ),
                        ) { it },
                        exit = slideOutHorizontally(
                            animationSpec = tween(
                                durationMillis = 340,
                                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                            ),
                        ) { it },
                    ) {
                        val activeDetail = playlistOverlay ?: lastPlaylistOverlay
                        if (activeDetail != null) {
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.background,
                            ) {
                                DetailScreen(
                                    destination = activeDetail.destination,
                                    onBack = { closeDetail() },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Only the pills paint; the column behind them is fully transparent so
        // the page shows through the gaps and the navigation bar area.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { chromeHeightPx = it.height },
        ) {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = fadeIn(tween(300, easing = LinearOutSlowInEasing)) +
                    slideInVertically(tween(400, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) { it / 2 },
                exit = fadeOut(tween(220, easing = FastOutLinearInEasing)) +
                    slideOutVertically(tween(320, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f))) { it / 2 },
            ) {
                Column {
                    AnimatedVisibility(
                        visible = showMiniPlayer,
                        enter = slideInVertically(tween(380, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) { it } +
                            fadeIn(tween(280, easing = LinearOutSlowInEasing)),
                        exit = slideOutVertically(tween(300, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f))) { it } +
                            fadeOut(tween(220, easing = FastOutLinearInEasing)),
                    ) {
                        // The tab bar already handles the navigation bar inset.
                        // When it is hidden (playlist pages, Settings) the mini
                        // player has to clear the system bar itself.
                        Box(
                            modifier = if (showNavBar) {
                                Modifier
                            } else {
                                Modifier.navigationBarsPadding()
                            },
                        ) {
                            MiniPlayer(onOpen = { onShowPlayerChange(true) })
                        }
                    }
                    AnimatedVisibility(
                        visible = showNavBar,
                        enter = fadeIn(tween(200)) +
                                scaleIn(tween(240), initialScale = 0.94f),
                        exit = fadeOut(tween(120)),
                    ) {
                        val selectTab: (Tab) -> Unit = { selected ->
                            if (detailStack.isNotEmpty()) detailStack.clear()
                            onTabChange(selected)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MeoifyNavigationBar(
                                tab = tab,
                                statsVisible = statsVisible,
                                hasDetail = detailStack.isNotEmpty(),
                                smoothCorners = settings.smoothCorners,
                                onSelect = selectTab,
                            )
                            Spacer(Modifier.width(10.dp))
                            SearchNavigationButton(
                                selected = tab == Tab.Search && detailStack.isEmpty(),
                                smoothCorners = settings.smoothCorners,
                                onClick = { selectTab(Tab.Search) },
                            )
                        }
                    }
                }
            }
        }
    }

    AnimatedVisibility(
        visible = showPlayer,
        enter = fadeIn(tween(320, easing = LinearOutSlowInEasing)) +
            scaleIn(
                tween(440, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
                initialScale = 0.96f,
            ) +
            slideInVertically(tween(460, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))) { it },
        exit = fadeOut(tween(300, easing = FastOutLinearInEasing)) +
            scaleOut(
                tween(380, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)),
                targetScale = 0.96f,
            ) +
            slideOutVertically(tween(400, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f))) { it },
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black,
        ) {
            PlayerScreen(
                onClose = { onShowPlayerChange(false) },
                onAddToPlaylist = onAddToPlaylist,
            )
        }
    }

    if (ltSession.connected && ltSession.chatBubbleEnabled) {
        var bubbleOffsetX by remember { mutableFloatStateOf(0f) }
        var bubbleOffsetY by remember { mutableFloatStateOf(0f) }
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(
                onClick = { showBubbleChat = !showBubbleChat },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = 152.dp)
                    .offset { IntOffset(bubbleOffsetX.roundToInt(), bubbleOffsetY.roundToInt()) }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            bubbleOffsetX += dragAmount.x
                            bubbleOffsetY += dragAmount.y
                        }
                    }
                    .size(54.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(com.meoify.music.R.drawable.ic_missing_artwork),
                        contentDescription = "Open MeoJam chat",
                        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }

    if (ltSession.isHost && ltSession.pendingJoinRequests.isNotEmpty()) {
        val req = ltSession.pendingJoinRequests.first()
        AlertDialog(
            onDismissRequest = { app.container.listenTogether.ignoreJoinRequest(req.requesterId) },
            title = { Text("Join request", fontWeight = FontWeight.Bold) },
            text = { Text("${req.requesterName} wants to join your MeoJam session.") },
            confirmButton = {
                TextButton(onClick = { app.container.listenTogether.acceptJoinRequest(req.requesterId) }) {
                    Text("Accept")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { app.container.listenTogether.ignoreJoinRequest(req.requesterId) }) {
                        Text("Ignore")
                    }
                    TextButton(onClick = { app.container.listenTogether.rejectJoinRequest(req.requesterId) }) {
                        Text("Reject", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
        )
    }

    if (showBubbleChat && ltSession.connected) {
        var draft by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showBubbleChat = false }) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MeoJam Chat",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            ltSession.roomCode?.let { code ->
                                Text(
                                    text = "Room $code",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        androidx.compose.material3.IconButton(
                            onClick = { showBubbleChat = false },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(MeoifyIcons.Close, contentDescription = "Close chat")
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 260.dp),
                    ) {
                        val msgs = ltSession.messages.takeLast(30)
                        if (msgs.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No messages yet — say hi!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                msgs.forEach { msg ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text(
                                            text = if (msg.isSystem) "•" else "${msg.senderName}:",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (msg.isSystem) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (msg.isSystem) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        androidx.compose.material3.OutlinedTextField(
                            value = draft,
                            onValueChange = { if (it.length <= 160) draft = it },
                            placeholder = { Text("Message room…") },
                            singleLine = true,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            onClick = {
                                if (draft.isNotBlank()) {
                                    app.container.listenTogether.sendChatMessage(draft)
                                    draft = ""
                                }
                            },
                            shape = CircleShape,
                            color = if (draft.isNotBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.size(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send",
                                    tint = if (draft.isNotBlank()) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (trackMenuTrack != null) {
        com.meoify.music.ui.components.TrackMenuSheet(
            track = trackMenuTrack!!,
            playlistId = trackMenuPlaylistId,
            onDismiss = onTrackMenuDismiss,
            onAddToPlaylist = { onAddToPlaylist(trackMenuTrack!!) },
        )
    }

    if (addToPlaylistTrack != null) {
        com.meoify.music.ui.components.AddToPlaylistDialog(
            track = addToPlaylistTrack!!,
            onDismiss = onAddToPlaylistDismiss,
        )
    }

    if (showCreatePlaylist) {
        com.meoify.music.ui.components.CreatePlaylistDialog(
            name = newPlaylistName,
            signedIn = settings.ytCookies != null,
            onNameChange = onNewPlaylistNameChange,
            onConfirm = {
                val name = newPlaylistName.trim()
                if (name.isNotEmpty()) actions.createPlaylist(name)
                onShowCreatePlaylist(false)
                onNewPlaylistNameChange("")
            },
            onDismiss = {
                onShowCreatePlaylist(false)
                onNewPlaylistNameChange("")
            },
        )
    }

    val pending = pendingUpdate
    if (pending != null) {
        val context = LocalContext.current
        AlertDialog(
            onDismissRequest = { pendingUpdate = null },
            icon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
            title = { Text("Update available") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Meoify ${pending.version} is ready. You are on " +
                                "${BuildConfig.VERSION_NAME}.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    pending.notes.forEach { note ->
                        Text(
                            text = "•  $note",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingUpdate = null
                        context.openUrl(pending.apkUrl ?: pending.url)
                    },
                    shape = RoundedCornerShape(50),
                ) { Text("Download") }
            },
            dismissButton = {
                FilledTonalButton(
                    onClick = {
                        pendingUpdate = null
                        app.container.settings.setSkippedUpdateVersion(pending.updateKey)
                    },
                    shape = RoundedCornerShape(50),
                ) { Text("Skip") }
            },
        )
    }

    if (showChangelog) {
        ChangelogSheet(onDismiss = { showChangelog = false })
    }
}

@Composable
private fun MeoifyNavigationBar(
    tab: Tab,
    statsVisible: Boolean,
    hasDetail: Boolean,
    smoothCorners: Boolean,
    onSelect: (Tab) -> Unit,
) {
    val tabs = remember(statsVisible) {
        buildList {
            add(Tab.Home)
            if (statsVisible) add(Tab.Stats)
            add(Tab.Library)
        }
    }
    // Search lives in its own bar, so it never selects an item here.
    val selectedIndex = if (hasDetail) -1 else tabs.indexOf(tab)
    val density = LocalDensity.current
    // Bounds are captured in the row's own coordinate space so the selection
    // pill can follow the item while its label grows or shrinks.
    val itemBounds = remember { mutableStateMapOf<Int, Rect>() }
    val targetBounds = itemBounds[selectedIndex]

    val pillOffset by animateIntOffsetAsState(
        targetValue = targetBounds?.let {
            IntOffset(it.left.roundToInt(), it.top.roundToInt())
        } ?: IntOffset.Zero,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
        label = "navPillOffset",
    )
    val pillWidth by animateIntAsState(
        targetValue = targetBounds?.width?.roundToInt() ?: 0,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
        label = "navPillWidth",
    )
    val pillHeight = targetBounds?.height?.roundToInt() ?: 0
    val pillAlpha by animateFloatAsState(
        targetValue = if (targetBounds != null) 1f else 0f,
        animationSpec = tween(180),
        label = "navPillAlpha",
    )

    val colors = MaterialTheme.colorScheme
    val capsuleShape = remember(smoothCorners) {
        if (smoothCorners) SmoothCornerShape(28.dp) else CircleShape
    }
    val settings = com.meoify.music.ui.navigation.LocalSettings.current
    val transparent = settings.transparentNavBar || settings.blurNavBar
    val navAlpha = if (settings.blurNavBar) {
        0.58f
    } else {
        (settings.navBarTransparency / 100f).coerceIn(0f, 1f)
    }
    val navBorder = if (settings.blurNavBar) {
        androidx.compose.foundation.BorderStroke(0.75.dp, colors.onSurface.copy(alpha = 0.16f))
    } else {
        androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
    }
    Surface(
        color = if (transparent) colors.surfaceContainerHighest.copy(alpha = navAlpha) else colors.surfaceContainerHighest,
        shape = capsuleShape,
        border = navBorder,
        tonalElevation = if (transparent && !settings.blurNavBar) 0.dp else 6.dp,
        shadowElevation = if (transparent) 4.dp else 14.dp,
        modifier = Modifier,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            // Sliding selection pill: it glides between items instead of
            // fading in place, and resizes with the selected item.
            Box(
                modifier = Modifier
                    .offset { pillOffset }
                    .size(
                        width = with(density) { pillWidth.toDp() },
                        height = with(density) { pillHeight.toDp() },
                    )
                    .graphicsLayer { alpha = pillAlpha }
                    .clip(CircleShape)
                    .background(colors.primary),
            )
            Row(
                modifier = Modifier,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { item ->
                    val index = tabs.indexOf(item)
                    val selected = tab == item && !hasDetail
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            colors.onPrimary
                        } else {
                            colors.onSurfaceVariant
                        },
                        animationSpec = tween(240),
                        label = "navContentColor",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1f,
                        animationSpec = spring(
                            dampingRatio = 0.45f,
                            stiffness = 600f,
                        ),
                        label = "navIconScale",
                    )
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    val pressScale by animateFloatAsState(
                        targetValue = if (pressed) 0.93f else 1f,
                        animationSpec = spring(
                            dampingRatio = 0.5f,
                            stiffness = 900f,
                        ),
                        label = "navPressScale",
                    )
                    Row(
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = pressScale
                                scaleY = pressScale
                            }
                            .onGloballyPositioned { coords ->
                                itemBounds[index] = coords.boundsInParent()
                            }
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                onClick = { onSelect(item) },
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = when (item) {
                                Tab.Home -> MeoifyIcons.Feed
                                Tab.Stats -> MeoifyIcons.Stats
                                Tab.Library -> MeoifyIcons.Library
                                Tab.Search -> MeoifyIcons.Search
                            },
                            contentDescription = navLabel(item),
                            tint = contentColor,
                            modifier = Modifier
                                .size(23.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                        AnimatedVisibility(
                            visible = selected,
                            enter = fadeIn(tween(160)) + expandHorizontally(tween(200)),
                            exit = fadeOut(tween(120)) + shrinkHorizontally(tween(160)),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = navLabel(item),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Search stays in the pager, but its own button floats beside the capsule. */
@Composable
private fun SearchNavigationButton(
    selected: Boolean,
    smoothCorners: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val settings = com.meoify.music.ui.navigation.LocalSettings.current
    val transparent = settings.transparentNavBar || settings.blurNavBar
    val navAlpha = if (settings.blurNavBar) {
        0.58f
    } else {
        (settings.navBarTransparency / 100f).coerceIn(0f, 1f)
    }
    val navBorder = when {
        selected -> null
        settings.blurNavBar -> androidx.compose.foundation.BorderStroke(0.75.dp, colors.onSurface.copy(alpha = 0.16f))
        else -> androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.65f))
    }
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.primary else if (transparent) colors.surfaceContainerHighest.copy(alpha = navAlpha) else colors.surfaceContainerHighest,
        animationSpec = tween(200),
        label = "searchNavColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSurfaceVariant,
        animationSpec = tween(200),
        label = "searchNavContentColor",
    )
    val buttonShape = remember(smoothCorners) {
        if (smoothCorners) SmoothCornerShape(28.dp) else CircleShape
    }
    Surface(
        onClick = onClick,
        color = containerColor,
        shape = buttonShape,
        border = navBorder,
        tonalElevation = if (transparent && !settings.blurNavBar) 0.dp else 6.dp,
        shadowElevation = if (transparent) 4.dp else 14.dp,
        modifier = Modifier.size(56.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = MeoifyIcons.Search,
                contentDescription = "Search",
                tint = contentColor,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private fun navLabel(tab: Tab): String = when (tab) {
    Tab.Home -> "Feed"
    Tab.Search -> "Search"
    Tab.Library -> "Library"
    Tab.Stats -> "Stats"
}
