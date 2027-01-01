package com.meoify.music.ui.screens.home

import com.meoify.music.ui.components.MeoifyIcons

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meoify.music.data.remote.Artwork
import com.meoify.music.MeoifyApplication
import com.meoify.music.data.model.AccountInfo
import com.meoify.music.data.model.MediaCard as MediaCardModel
import com.meoify.music.data.model.HomeShelf
import com.meoify.music.data.model.MediaKind
import com.meoify.music.data.model.Track
import com.meoify.music.data.model.UiState
import com.meoify.music.ui.components.ArtistCard
import com.meoify.music.ui.components.MediaCard
import com.meoify.music.ui.components.MixCard
import com.meoify.music.ui.components.SectionHeader
import com.meoify.music.ui.components.ProfileAvatar
import com.meoify.music.ui.components.ShimmerBox
import com.meoify.music.ui.components.ArtworkImage
import com.meoify.music.ui.components.SongCard
import com.meoify.music.ui.components.connectedGridItemShape
import com.meoify.music.ui.components.connectedHorizontalItemShape
import com.meoify.music.ui.components.connectedVerticalItemShape
import com.meoify.music.ui.components.rememberTrackCover
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalBottomContentInset
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.navigation.LocalPlayerState
import com.meoify.music.ui.navigation.LocalYtLikedCount
import com.meoify.music.ui.navigation.LocalYtPlaylists
import com.meoify.music.ui.screens.player.ListenTogetherSheet
import com.meoify.music.ui.viewmodel.HomeViewModel
import com.meoify.music.ui.viewmodel.ProfileViewModel
import com.meoify.music.ui.viewmodel.ProfileViewModelFactory
import com.meoify.music.util.greetingForHour
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenLogin: () -> Unit = {},
) {
    val context = LocalContext.current
    val appContainer = (context.applicationContext as MeoifyApplication).container
    val viewModel: HomeViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(appContainer.repository) as T
    })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val isOfflineFromVm by viewModel.isOffline.collectAsStateWithLifecycle()
    val library = LocalLibrary.current
    val actions = LocalAppActions.current
    val playerState = LocalPlayerState.current
    val currentTrackId = playerState.track?.id
    val settings by appContainer.settings.settings.collectAsStateWithLifecycle()
    val listenTogetherSession by appContainer.listenTogether.session.collectAsStateWithLifecycle()
    val ytPlaylists = LocalYtPlaylists.current
    val ytLikedCount = LocalYtLikedCount.current
    val profileViewModel: ProfileViewModel = viewModel(
        factory = ProfileViewModelFactory(appContainer.repository),
    )
    val account by profileViewModel.account.collectAsStateWithLifecycle()
    val profileLoading by profileViewModel.loading.collectAsStateWithLifecycle()

    var showProfileSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var editProfile by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                val dest = File(context.filesDir, "local_avatar.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                appContainer.settings.setLocalAvatarPath(dest.absolutePath)
                actions.showSnackbar("Profile photo updated")
            }.onFailure {
                actions.showSnackbar("Couldn't load selected image")
            }
        }
    }
    var showListenTogether by remember { mutableStateOf(false) }
    var deviceOffline by remember { mutableStateOf(false) }

    androidx.compose.runtime.DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        fun checkOnline(): Boolean {
            val net = cm?.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
        deviceOffline = !checkOnline()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                deviceOffline = false
            }

            override fun onLost(network: Network) {
                deviceOffline = !checkOnline()
            }
        }
        runCatching { cm?.registerDefaultNetworkCallback(callback) }
        onDispose {
            runCatching { cm?.unregisterNetworkCallback(callback) }
        }
    }

    LaunchedEffect(settings.ytCookies) {
        if (settings.ytCookies != null) profileViewModel.refresh(force = true) else profileViewModel.clear()
    }

    val showOfflineModal = state is UiState.Error || isOfflineFromVm || deviceOffline || settings.offlineMode
    val pullState = rememberPullToRefreshState()
    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = viewModel::refresh,
            state = pullState,
            indicator = {
                @OptIn(ExperimentalMaterial3ExpressiveApi::class)
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullState,
                    isRefreshing = refreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            // Keep the last row scrollable above the floating mini player and
            // tab bar; the content itself draws behind them.
            contentPadding = PaddingValues(bottom = LocalBottomContentInset.current),
        ) {
            item {
                HomeHeader(
                    account = account,
                    signedIn = settings.ytCookies != null,
                    localName = settings.localProfileName,
                    localAvatar = settings.localAvatarPath?.let { File(it) },
                    listenTogetherActive = listenTogetherSession.connected,
                    offlineMode = settings.offlineMode,
                    onToggleOfflineMode = { enabled ->
                        appContainer.settings.setOfflineMode(enabled)
                        actions.showSnackbar(
                            if (enabled) "Offline mode enabled" else "Offline mode disabled",
                        )
                    },
                    onOpenEqualizer = {
                        actions.openEqualizer()
                    },
                    onOpenProfile = { showProfileSheet = true },
                    onOpenListenTogether = { showListenTogether = true },
                    onOpenSettings = actions.openSettings,
                    onSearch = { query -> actions.search(query) },
                    onOpenMood = { mood ->
                        if (mood.equals("Podcasts", ignoreCase = true)) {
                            actions.openBrowse("FEmusic_podcasts", null, "Podcasts", "Shows & episodes")
                        } else {
                            actions.openBrowse("mood:$mood", null, mood, "Moods & genres")
                        }
                    },
                )
            }

            when (val s = state) {
                UiState.Loading -> {
                    item { HomeLoading() }
                }

                is UiState.Error -> {
                    item { HomeLoading() }
                }

                is UiState.Success -> {
                    val feed = s.value
                    val quickTracks = (library.recent + feed.quickPicks).distinctBy { it.id }.take(6)
                    val madeForYou = feed.communityPlaylists.filterNot { it.title.contains("liked", ignoreCase = true) }
                    val quickPicks = feed.quickPicks.take(6)
                    val trendingTracks = (if (feed.quickPicks.size > quickPicks.size) {
                        feed.quickPicks.drop(quickPicks.size).take(10)
                    } else {
                        feed.quickPicks.take(10)
                    }).ifEmpty {
                        (feed.shelves + feed.personalShelves)
                            .flatMap { it.tracks }
                            .ifEmpty { library.recent }
                            .distinctBy { it.id }
                            .take(10)
                    }

                    if (quickTracks.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Recently played",
                                subtitle = if (settings.recentListStyle) {
                                    "Jump back into your recent tracks"
                                } else {
                                    "A collage from your recent picks"
                                },
                                pillStyle = false,
                            )
                        }
                        if (settings.recentListStyle) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    quickTracks.forEachIndexed { idx, track ->
                                        val isCurrent = track.id == currentTrackId
                                        Surface(
                                            onClick = {
                                                actions.playTracks(quickTracks, idx, "Recently played")
                                            },
                                            shape = connectedVerticalItemShape(
                                                idx,
                                                quickTracks.size,
                                                outer = 20.dp,
                                                inner = 6.dp,
                                            ),
                                            color = if (isCurrent) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerLow
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                ArtworkImage(
                                                    url = rememberTrackCover(track),
                                                    contentDescription = track.title,
                                                    modifier = Modifier
                                                        .size(46.dp)
                                                        .clip(RoundedCornerShape(12.dp)),
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = track.title,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                                        color = if (isCurrent) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        },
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
                                                if (isCurrent) {
                                                    Icon(
                                                        imageVector = MeoifyIcons.GraphicEq,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            item {
                                HomeCollage(
                                    tracks = quickTracks,
                                    onPlay = { track ->
                                        actions.playTracks(
                                            quickTracks,
                                            quickTracks.indexOf(track).coerceAtLeast(0),
                                            "Recently played",
                                        )
                                    },
                                )
                            }
                        }
                    }

                    val rawShelves = feed.shelves.filterNot {
                        it.isEmpty ||
                            it.title.isBlank() ||
                            it.title.contains("listen again", ignoreCase = true) ||
                            it.title.contains("song mixes", ignoreCase = true)
                    }
                    val featuredQuickPicksShelf = rawShelves.firstOrNull {
                        it.title.equals("Quick picks", ignoreCase = true)
                    }
                    val featuredMadeForYouShelf = rawShelves.firstOrNull {
                        it.title.equals("Made for you", ignoreCase = true) ||
                            it.title.contains("from the community", ignoreCase = true) ||
                            it.title.contains("community playlists", ignoreCase = true)
                    }
                    val shownTitles = mutableSetOf<String>()

                    if (featuredQuickPicksShelf != null) {
                        shownTitles += featuredQuickPicksShelf.title.lowercase()
                        item(key = "featured_quick_picks") {
                            HomeShelfSection(
                                shelf = featuredQuickPicksShelf,
                                currentTrackId = currentTrackId,
                                actions = actions,
                            )
                        }
                    } else if (quickPicks.isNotEmpty()) {
                        shownTitles += "quick picks"
                        item {
                            SectionHeader(
                                title = "Quick picks",
                                subtitle = "Trending songs worth playing now",
                                pillStyle = false,
                                topGap = 10.dp,
                            )
                        }
                        item {
                            QuickPicksRail(
                                tracks = quickPicks,
                                currentTrackId = currentTrackId,
                                onPlay = { index ->
                                    actions.playTracks(quickPicks, index, "Quick picks")
                                },
                                onMore = { track -> actions.openTrackMenu(track, null) },
                            )
                        }
                    }

                    if (featuredMadeForYouShelf != null) {
                        shownTitles += featuredMadeForYouShelf.title.lowercase()
                        item(key = "featured_made_for_you") {
                            HomeShelfSection(
                                shelf = featuredMadeForYouShelf,
                                currentTrackId = currentTrackId,
                                actions = actions,
                            )
                        }
                    } else if (madeForYou.isNotEmpty()) {
                        shownTitles += "made for you"
                        item {
                            SectionHeader(
                                title = "Made for you",
                                subtitle = "Playlists tailored to your taste",
                                pillStyle = false,
                                topGap = 10.dp,
                            )
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                itemsIndexed(madeForYou, key = { _, it -> it.id }) { idx, card ->
                                    MixCard(
                                        card = card,
                                        onClick = { openCard(card, actions) },
                                        shape = connectedHorizontalItemShape(idx, madeForYou.size),
                                    )
                                }
                            }
                        }
                    }

                    if (trendingTracks.isNotEmpty()) {
                        shownTitles += "trending now"
                        item {
                            SectionHeader(
                                title = "Trending now",
                                subtitle = "What everyone is playing",
                                pillStyle = false,
                                topGap = 10.dp,
                            )
                        }
                        val trendingRows = trendingTracks.chunked(2)
                        itemsIndexed(
                            items = trendingRows,
                            key = { _, row -> "trending_" + row.joinToString("|") { it.id } },
                        ) { rowIdx, row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                row.forEachIndexed { colIdx, track ->
                                    val index = trendingTracks.indexOf(track)
                                    SongCard(
                                        track = track,
                                        isCurrent = currentTrackId == track.id,
                                        onClick = {
                                            actions.playTracks(trendingTracks, index, "Trending now")
                                        },
                                        onMoreClick = { actions.openTrackMenu(track, null) },
                                        modifier = Modifier.weight(1f),
                                        rank = index + 1,
                                        shape = connectedGridItemShape(
                                            row = rowIdx,
                                            col = colIdx,
                                            rows = trendingRows.size,
                                            cols = 2,
                                            outer = 20.dp,
                                            inner = 6.dp,
                                        ),
                                    )
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    val shelves = rawShelves.filterNot {
                        it.title.lowercase() in shownTitles ||
                            it.title.equals("trending now", ignoreCase = true) ||
                            it.title.equals("trending", ignoreCase = true)
                    }
                    shelves.forEach { shownTitles += it.title.lowercase() }
                    if (shelves.isNotEmpty()) {
                        itemsIndexed(shelves, key = { idx, it -> "shelf_${idx}_${it.title}" }) { _, shelf ->
                            HomeShelfSection(
                                shelf = shelf,
                                currentTrackId = currentTrackId,
                                actions = actions,
                            )
                        }
                    }

                    if ("new releases" !in shownTitles && feed.newReleases.isNotEmpty()) {
                        shownTitles += "new releases"
                        item {
                            SectionHeader(
                                title = "New releases",
                                subtitle = "Fresh albums from the catalogue",
                                pillStyle = false,
                                topGap = 10.dp,
                            )
                        }
                        item {
                            CatalogCardRail(
                                cards = feed.newReleases,
                                badge = "NEW",
                                onOpen = { card -> actions.openAlbum(card.id) },
                            )
                        }
                    }

                    val personal = feed.personalShelves.filterNot {
                        it.isEmpty ||
                            it.title.isBlank() ||
                            it.title.contains("listen again", ignoreCase = true) ||
                            it.title.contains("song mixes", ignoreCase = true) ||
                            it.title.lowercase() in shownTitles
                    }
                    itemsIndexed(personal, key = { idx, it -> "personal_${idx}_${it.title}" }) { _, shelf ->
                        HomeShelfSection(
                            shelf = shelf,
                            currentTrackId = currentTrackId,
                            actions = actions,
                        )
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
        }

        OfflineHomeModal(
            visible = showOfflineModal,
            retrying = refreshing || state is UiState.Loading,
            onPlayOfflineSongs = { actions.openLibraryDownloads() },
            onRetryConnection = {
                if (settings.offlineMode) {
                    appContainer.settings.setOfflineMode(false)
                }
                if (state is UiState.Success) {
                    viewModel.refresh()
                } else {
                    viewModel.load(true)
                }
            },
        )
    }

    if (showProfileSheet) {
        val signedIn = settings.ytCookies != null
        val displayName = account?.displayName
            ?: settings.localProfileName
            ?: AccountInfo.realName(settings.accountName)
            ?: "Your profile"
        val subtitle = if (signedIn) {
            listOfNotNull(
                account?.handle?.removePrefix("@")?.trim()?.takeIf { it.isNotBlank() }?.let { "@$it" },
                account?.email?.trim()?.takeIf { it.isNotBlank() },
            ).joinToString(" · ").ifBlank { "Signed in to YouTube Music" }
        } else if (!settings.localProfileName.isNullOrBlank()) {
            "Local profile · not signed in"
        } else {
            "No account connected"
        }
        UserProfilePopupSheet(
            name = displayName,
            subtitle = subtitle,
            avatarUrl = account?.avatarUrl ?: settings.localAvatarPath?.let { File(it) },
            initials = account?.initials ?: settings.localProfileName?.trim()?.take(1)?.uppercase(),
            signedIn = signedIn,
            connectedServices = buildList {
                if (signedIn) add("YouTube Music")
            },
            likedCount = if (signedIn && ytLikedCount > 0) ytLikedCount else library.liked.size,
            playlistCount = if (signedIn && ytPlaylists.isNotEmpty()) ytPlaylists.size else library.playlists.size,
            playsCount = library.listeningHistory.size,
            profileLoading = profileLoading,
            onDismiss = { showProfileSheet = false },
            onEditProfile = {
                showProfileSheet = false
                nameDraft = settings.localProfileName.orEmpty()
                editProfile = true
            },
            onRefresh = {
                profileViewModel.refresh(force = true)
                actions.showSnackbar("Refreshing profile…")
            },
            onSignIn = {
                showProfileSheet = false
                onOpenLogin()
            },
            onSignOut = {
                showProfileSheet = false
                showSignOutDialog = true
            },
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            icon = { Icon(MeoifyIcons.Logout, contentDescription = null) },
            title = { Text("Sign out?") },
            text = { Text("You'll be signed out of YouTube Music. Your local library and playlists stay on this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        appContainer.settings.logoutYouTube()
                        profileViewModel.clear()
                        actions.showSnackbar("Signed out of YouTube Music")
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Text("Sign out", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                FilledTonalButton(
                    onClick = { showSignOutDialog = false },
                    shape = RoundedCornerShape(50),
                ) { Text("Cancel") }
            },
        )
    }

    if (editProfile) {
        ModalBottomSheet(
            onDismissRequest = { editProfile = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProfileAvatar(
                        name = nameDraft.ifBlank { "Profile" },
                        url = settings.localAvatarPath?.let { File(it) },
                        initials = nameDraft.trim().take(1).uppercase().ifBlank { "M" },
                        size = 64.dp,
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local profile",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Shown around Meoify while you're not signed in",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("Display name") },
                    placeholder = { Text("Your name") },
                    leadingIcon = { Icon(MeoifyIcons.Person, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = { avatarPicker.launch("image/*") },
                        shape = RoundedCornerShape(50),
                    ) {
                        Icon(
                            MeoifyIcons.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (settings.localAvatarPath == null) "Add photo" else "Change photo")
                    }
                    if (settings.localAvatarPath != null) {
                        TextButton(
                            onClick = {
                                appContainer.settings.setLocalAvatarPath(null)
                                actions.showSnackbar("Profile photo removed")
                            },
                        ) {
                            Text("Remove")
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(
                        onClick = { editProfile = false },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            appContainer.settings.setLocalProfileName(nameDraft)
                            editProfile = false
                            actions.showSnackbar(
                                if (nameDraft.isBlank()) "Local profile cleared" else "Local profile saved",
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }

    if (showListenTogether) {
        ListenTogetherSheet(onDismiss = { showListenTogether = false })
    }
}

private fun openCard(card: MediaCardModel, actions: com.meoify.music.ui.navigation.AppActions) {
    when (card.kind) {
        MediaKind.ALBUM -> actions.openAlbum(card.id)
        MediaKind.PLAYLIST, MediaKind.MIX -> actions.openPlaylist(card.id)
        MediaKind.ARTIST -> actions.openArtist(card.id)
        else -> actions.search(card.title)
    }
}

/** Shape collage built from the songs a person plays most (3x2 organic shape grid, zero gaps). */
@Composable
private fun HomeCollage(
    tracks: List<Track>,
    onPlay: (Track) -> Unit,
) {
    val items = tracks.take(6)
    if (items.isEmpty()) return
    val rows = items.chunked(3)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEachIndexed { rowIdx, rowTracks ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowTracks.forEachIndexed { colIdx, track ->
                    val globalIdx = rowIdx * 3 + colIdx
                    val shape = when (globalIdx) {
                        0, 2, 4 -> CircleShape
                        1 -> RoundedCornerShape(32.dp)
                        3 -> RoundedCornerShape(30.dp)
                        else -> RoundedCornerShape(28.dp)
                    }
                    ArtworkImage(
                        url = track.thumbnailUrl,
                        contentDescription = "Play ${track.title}",
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(shape)
                            .clickable { onPlay(track) },
                    )
                }
                repeat(3 - rowTracks.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** One titled Home row. Songs and cards can share the same heading. */
@Composable
private fun HomeShelfSection(
    shelf: HomeShelf,
    currentTrackId: String?,
    actions: com.meoify.music.ui.navigation.AppActions,
) {
    val allArtists = shelf.items.isNotEmpty() && shelf.items.all { it.kind == MediaKind.ARTIST }
    val useCatalogCards = shelf.items.isNotEmpty() && !allArtists
    val resolvedSubtitle = shelf.subtitle?.takeIf { it.isNotBlank() } ?: "Curated picks for you"
    if (useCatalogCards) {
        SectionHeader(title = shelf.title, subtitle = resolvedSubtitle, pillStyle = false, topGap = 10.dp)
        CatalogCardRail(cards = shelf.items) { card -> openCard(card, actions) }
        return
    }

    if (shelf.tracks.isNotEmpty()) {
        SectionHeader(title = shelf.title, subtitle = resolvedSubtitle, pillStyle = false, topGap = 10.dp)
        QuickPicksRail(
            tracks = shelf.tracks,
            currentTrackId = currentTrackId,
            onPlay = { index -> actions.playTracks(shelf.tracks, index, shelf.title) },
            onMore = { track -> actions.openTrackMenu(track, null) },
        )
    }
    if (shelf.items.isNotEmpty()) {
        if (shelf.tracks.isEmpty()) {
            SectionHeader(title = shelf.title, subtitle = resolvedSubtitle, pillStyle = false, topGap = 10.dp)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(shelf.items, key = { it.id }) { card ->
                if (card.kind == MediaKind.ARTIST) {
                    ArtistCard(card = card, onClick = { actions.openArtist(card.id) })
                } else {
                    MediaCard(
                        card = card,
                        onClick = { openCard(card, actions) },
                        width = 150.dp,
                    )
                }
            }
        }
    }
}


/**
 * SongCard-style rail for album/playlist cards, matching "More of what you
 * like": the same 152dp card, square artwork and title/subtitle below.
 */
@Composable
private fun CatalogCardRail(
    cards: List<MediaCardModel>,
    badge: String? = null,
    onOpen: (MediaCardModel) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        itemsIndexed(cards, key = { idx, it -> "${it.id}_$idx" }) { idx, card ->
            val cardShape = connectedHorizontalItemShape(idx, cards.size, outer = 20.dp, inner = 6.dp)
            Surface(
                onClick = { onOpen(card) },
                shape = cardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.width(152.dp),
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .padding(8.dp)
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        if (!card.thumbnailUrl.isNullOrBlank()) {
                            ArtworkImage(
                                url = card.thumbnailUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (badge != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                        Surface(
                            onClick = { onOpen(card) },
                            shape = CircleShape,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                                .size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    MeoifyIcons.PlayArrow,
                                    contentDescription = "Play ${card.title}",
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    )
                    Text(
                        text = card.subtitle.orEmpty().ifBlank { "Playlist" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun HomeHeader(
    account: AccountInfo?,
    signedIn: Boolean,
    localName: String?,
    localAvatar: Any?,
    listenTogetherActive: Boolean,
    offlineMode: Boolean,
    onToggleOfflineMode: (Boolean) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenListenTogether: () -> Unit,
    onOpenSettings: () -> Unit,
    onSearch: (String) -> Unit,
    onOpenMood: (String) -> Unit,
) {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    var profileMenuOpen by remember { mutableStateOf(false) }
    val displayName = account?.displayName
        ?: localName
        ?: if (signedIn) "YouTube Music" else "Meoify Guest"
    val avatarUrl = account?.avatarUrl ?: localAvatar
    val initials = account?.initials ?: localName?.trim()?.take(1)?.uppercase()
    val statusText = when {
        signedIn -> account?.handle?.removePrefix("@")?.trim()?.takeIf { it.isNotBlank() }?.let { "@$it" }
            ?: "Signed in"
        !localName.isNullOrBlank() -> "Local profile"
        else -> "Not signed in"
    }

    Column(modifier = Modifier.padding(top = 8.dp, bottom = 0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Meoify",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "${greetingForHour(hour)} · what do you want to hear today?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(modifier = Modifier.padding(start = 2.dp)) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { profileMenuOpen = true },
                ) {
                    ProfileAvatar(
                        name = account?.displayName
                            ?: localName
                            ?: if (signedIn) "YouTube Music" else null,
                        url = avatarUrl,
                        initials = initials,
                        size = 38.dp,
                        ring = signedIn,
                    )
                }
                if (listenTogetherActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981)),
                    )
                }
                if (profileMenuOpen) {
                    val scheme = MaterialTheme.colorScheme
                    val modalBg = scheme.surfaceContainerLow
                    val modalCard = scheme.surfaceContainerHigh
                    val modalCloseBg = scheme.surfaceContainerHighest
                    val modalText = scheme.onSurface
                    val modalSubtext = scheme.onSurfaceVariant
                    val profileName = account?.displayName ?: localName ?: "Akash :)"
                    val profileHandle = account?.handle
                        ?.removePrefix("@")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { "@$it" }
                        ?: ""

                    val prefsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ModalBottomSheet(
                        onDismissRequest = { profileMenuOpen = false },
                        sheetState = prefsSheetState,
                        containerColor = modalBg,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(start = 20.dp, end = 20.dp, bottom = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // Header: Preferences + circular close (X)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Preferences",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = modalText,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    onClick = { profileMenuOpen = false },
                                    shape = CircleShape,
                                    color = modalCloseBg,
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = MeoifyIcons.Close,
                                            contentDescription = "Close preferences",
                                            tint = modalText,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            // Profile Card
                            Surface(
                                onClick = {
                                    profileMenuOpen = false
                                    onOpenProfile()
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = modalCard,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ProfileAvatar(
                                        name = profileName,
                                        url = avatarUrl,
                                        initials = initials ?: profileName.take(1).uppercase(),
                                        size = 48.dp,
                                        ring = signedIn,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profileName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = modalText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (profileHandle.isNotBlank()) {
                                            Text(
                                                text = profileHandle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = modalSubtext,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = MeoifyIcons.KeyboardArrowRight,
                                        contentDescription = "Open profile",
                                        tint = modalSubtext,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(2.dp))

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                            // 1. MeoJam (Beta)
                            PreferencesMenuRow(
                                icon = MeoifyIcons.Group,
                                title = "MeoJam (Beta)",
                                subtitle = if (listenTogetherActive) {
                                    "Live session active"
                                } else {
                                    "Listen together with friends"
                                },
                                iconBg = scheme.primaryContainer,
                                iconTint = if (listenTogetherActive) scheme.primary else scheme.onPrimaryContainer,
                                titleColor = modalText,
                                subtitleColor = modalSubtext,
                                badgeDot = listenTogetherActive,
                                shape = connectedVerticalItemShape(0, 4, outer = 20.dp, inner = 6.dp),
                                onClick = {
                                    profileMenuOpen = false
                                    onOpenListenTogether()
                                },
                            )

                            // 2. Spatial & EQ
                            PreferencesMenuRow(
                                icon = MeoifyIcons.GraphicEq,
                                title = "Spatial & EQ",
                                subtitle = "Dolby-inspired DSP Engine",
                                iconBg = scheme.secondaryContainer,
                                iconTint = scheme.onSecondaryContainer,
                                titleColor = modalText,
                                subtitleColor = modalSubtext,
                                shape = connectedVerticalItemShape(1, 4, outer = 20.dp, inner = 6.dp),
                                onClick = {
                                    profileMenuOpen = false
                                    onOpenEqualizer()
                                },
                            )

                            // 3. Offline mode (with working toggle switch)
                            PreferencesMenuRow(
                                icon = MeoifyIcons.CloudOff,
                                title = "Offline mode",
                                subtitle = if (offlineMode) {
                                    "Play downloaded songs only"
                                } else {
                                    "Stream and download normally"
                                },
                                iconBg = scheme.tertiaryContainer,
                                iconTint = scheme.onTertiaryContainer,
                                titleColor = modalText,
                                subtitleColor = modalSubtext,
                                shape = connectedVerticalItemShape(2, 4, outer = 20.dp, inner = 6.dp),
                                trailing = {
                                    Switch(
                                        checked = offlineMode,
                                        onCheckedChange = onToggleOfflineMode,
                                    )
                                },
                                onClick = { onToggleOfflineMode(!offlineMode) },
                            )

                            // 4. Settings
                            PreferencesMenuRow(
                                icon = MeoifyIcons.Settings,
                                title = "Settings",
                                subtitle = "Theme, audio quality & backups",
                                iconBg = scheme.surfaceContainerHighest,
                                iconTint = scheme.primary,
                                titleColor = modalText,
                                subtitleColor = modalSubtext,
                                shape = connectedVerticalItemShape(3, 4, outer = 20.dp, inner = 6.dp),
                                onClick = {
                                    profileMenuOpen = false
                                    onOpenSettings()
                                },
                            )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            onClick = { onSearch("") },
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    MeoifyIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Search songs, albums, artists",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val chips = listOf(
                "Podcasts",
                "Pop",
                "Chill",
                "Workout",
                "Focus",
                "Party",
                "Energize",
                "Romance",
                "Relax",
            )
            itemsIndexed(chips) { _, chip ->
                com.meoify.music.ui.components.PillChip(
                    label = chip,
                    selected = false,
                    onClick = { onOpenMood(chip) },
                )
            }
        }
    }
}

@Composable
private fun FeaturedCard(card: MediaCardModel, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(190.dp)
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        ArtworkImage(
            url = card.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.86f)),
                    ),
                ),
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PICKED FOR YOU",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.78f),
                )
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = card.subtitle ?: "Picked from your listening",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            FilledIconButton(
                onClick = onClick,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black,
                ),
                modifier = Modifier.size(48.dp),
            ) {
                Icon(MeoifyIcons.PlayArrow, contentDescription = "Play")
            }
        }
    }
}

@Composable
private fun QuickPicksRail(
    tracks: List<Track>,
    currentTrackId: String?,
    onPlay: (Int) -> Unit,
    onMore: (Track) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
            SongCard(
                track = track,
                isCurrent = track.id == currentTrackId,
                onClick = { onPlay(index) },
                onMoreClick = { onMore(track) },
                modifier = Modifier.width(152.dp),
                shape = connectedHorizontalItemShape(index, tracks.size, outer = 20.dp, inner = 6.dp),
            )
        }
    }
}

@Composable
private fun QuickAccessGrid(
    tracks: List<Track>,
    currentTrackId: String?,
    onPlay: (Track) -> Unit,
) {
    val actions = com.meoify.music.ui.navigation.LocalAppActions.current
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tracks.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { track ->
                    val cover = rememberTrackCover(track)
                    val current = track.id == currentTrackId
                    Surface(
                        onClick = { if (current) actions.openPlayer() else onPlay(track) },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ArtworkImage(
                                url = cover,
                                fallbackUrl = Artwork.songArt(track?.thumbnailUrl),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            )
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (current) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 10.dp, end = 12.dp),
                            )
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HomeLoading() {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Featured playlist.
        ShimmerBox(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .height(190.dp)
                .clip(RoundedCornerShape(28.dp)),
        )
        // Jump back in tiles.
        ShimmerBox(
            Modifier
                .fillMaxWidth(0.38f)
                .height(24.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        repeat(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(2) {
                    ShimmerBox(
                        Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(RoundedCornerShape(18.dp)),
                    )
                }
            }
        }
        // Quick picks rail.
        ShimmerBox(
            Modifier
                .fillMaxWidth(0.42f)
                .height(24.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                ShimmerBox(
                    Modifier
                        .weight(1f)
                        .aspectRatio(0.72f)
                        .clip(RoundedCornerShape(20.dp)),
                )
            }
        }
        // Made for you rail.
        ShimmerBox(
            Modifier
                .fillMaxWidth(0.42f)
                .height(24.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                ShimmerBox(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp)),
                )
            }
        }
        // Trending grid.
        ShimmerBox(
            Modifier
                .fillMaxWidth(0.42f)
                .height(24.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
        repeat(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(2) {
                    Column(modifier = Modifier.weight(1f)) {
                        ShimmerBox(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(20.dp)),
                        )
                        Spacer(Modifier.height(8.dp))
                        ShimmerBox(Modifier.fillMaxWidth(0.8f).height(14.dp))
                        Spacer(Modifier.height(6.dp))
                        ShimmerBox(Modifier.fillMaxWidth(0.5f).height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PreferencesMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    iconBg: Color,
    iconTint: Color,
    titleColor: Color,
    subtitleColor: Color,
    badgeDot: Boolean = false,
    shape: Shape = RoundedCornerShape(16.dp),
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh
    Surface(
        onClick = onClick,
        shape = shape,
        color = cardBg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Box(
            modifier = Modifier
                .size(40.dp)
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
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = titleColor,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        } else if (badgeDot) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF10B981)),
            )
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun UserProfilePopupSheet(
    name: String,
    subtitle: String,
    avatarUrl: Any?,
    initials: String?,
    signedIn: Boolean,
    connectedServices: List<String>,
    likedCount: Int,
    playlistCount: Int,
    playsCount: Int,
    profileLoading: Boolean,
    onDismiss: () -> Unit,
    onEditProfile: () -> Unit,
    onRefresh: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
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
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = MeoifyIcons.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        ProfileAvatar(
                            name = name,
                            url = avatarUrl,
                            initials = initials ?: name.take(1).uppercase(),
                            size = 64.dp,
                            ring = signedIn,
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (signedIn) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (signedIn) MeoifyIcons.Verified else MeoifyIcons.Person,
                                    contentDescription = null,
                                    tint = if (signedIn) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (subtitle.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (connectedServices.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                connectedServices.forEach { service ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            text = service,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val metrics = listOf(
                    likedCount to "Liked",
                    playlistCount to "Playlists",
                    playsCount to "Plays",
                )
                metrics.forEachIndexed { idx, (value, label) ->
                    Surface(
                        shape = connectedHorizontalItemShape(idx, metrics.size, outer = 20.dp, inner = 6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ProfileSummaryMetric(value = value, label = label)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (signedIn) {
                    Surface(
                        onClick = onRefresh,
                        shape = connectedHorizontalItemShape(0, 2, outer = 20.dp, inner = 6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = MeoifyIcons.Refresh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (profileLoading) "Refreshing…" else "Refresh",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Surface(
                        onClick = onSignOut,
                        shape = connectedHorizontalItemShape(1, 2, outer = 20.dp, inner = 6.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = MeoifyIcons.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Sign out",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = onEditProfile,
                        shape = connectedHorizontalItemShape(0, 2, outer = 20.dp, inner = 6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = MeoifyIcons.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Edit profile",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Surface(
                        onClick = onSignIn,
                        shape = connectedHorizontalItemShape(1, 2, outer = 20.dp, inner = 6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = MeoifyIcons.Login,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Sign in",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSummaryMetric(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
