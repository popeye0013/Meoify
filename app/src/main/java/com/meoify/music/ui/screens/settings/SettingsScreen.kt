package com.meoify.music.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.BarChart
import com.meoify.music.ui.screens.stats.WrappedSheet
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meoify.music.MeoifyApplication
import com.meoify.music.R
import com.meoify.music.data.UpdateChecker
import com.meoify.music.data.backup.BackupManager
import com.meoify.music.data.model.AccountInfo
import com.meoify.music.data.model.DeveloperInfo
import com.meoify.music.data.model.DownloadState
import com.meoify.music.data.model.ThemeMode
import com.meoify.music.data.model.ThemePreset
import com.meoify.music.data.model.formatDownloadBytes
import com.meoify.music.ui.components.AudioQualitySheet
import com.meoify.music.ui.components.ChangelogSheet
import com.meoify.music.ui.components.ProfileAvatar
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalBottomContentInset
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.theme.ArtworkColorCache
import com.meoify.music.ui.viewmodel.ProfileViewModel
import com.meoify.music.ui.viewmodel.ProfileViewModelFactory
import com.meoify.music.util.copyText
import com.meoify.music.util.openUpiPayment
import com.meoify.music.util.openUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenLogin: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = (context.applicationContext as MeoifyApplication)
    val settings by app.container.settings.settings.collectAsStateWithLifecycle()
    val actions = LocalAppActions.current
    val library = LocalLibrary.current
    val ytLibrary by app.container.ytLibrary.state.collectAsStateWithLifecycle()
    val signedIn = settings.ytCookies != null
    val profileViewModel: ProfileViewModel = viewModel(
        factory = ProfileViewModelFactory(app.container.repository),
    )
    val account by profileViewModel.account.collectAsStateWithLifecycle()
    val profileLoading by profileViewModel.loading.collectAsStateWithLifecycle()
    val historyStatus by app.container.historySync.status.collectAsStateWithLifecycle()
    val scrobbleStatus by app.container.scrobbleSync.status.collectAsStateWithLifecycle()
    val downloads by app.container.downloadManager.downloads.collectAsStateWithLifecycle()
    val downloadQueue by app.container.downloadManager.queue.collectAsStateWithLifecycle()
    val downloadPrefs by app.container.downloadManager.preferences.collectAsStateWithLifecycle()
    val offlineBytes = downloads.sumOf { it.fileSize }
    val activeDownloadCount = downloadQueue.count {
        it.state == DownloadState.QUEUED || it.state == DownloadState.RUNNING
    }
    var offlineLimitDraft by remember(downloadPrefs.maxOfflineMiB) {
        mutableFloatStateOf(downloadPrefs.maxOfflineMiB.toFloat())
    }
    var crossfadeDraft by remember(settings.crossfadeSeconds) {
        mutableFloatStateOf(settings.crossfadeSeconds.toFloat())
    }

    // The Played count only changes when the account history does, so read it
    // again when Settings opens instead of showing the number from startup.
    LaunchedEffect(signedIn) {
        if (signedIn) app.container.ytLibrary.refreshPlayedCount()
    }

    // In Settings the search icon searches the settings themselves, not the
    // music catalogue.
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }
    val searchListState = rememberLazyListState()

    val scope = rememberCoroutineScope()
    val backupManager = remember(app) {
        BackupManager(app, app.container.settings, app.container.library)
    }

    var editProfile by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showScrobbleDialog by remember { mutableStateOf(false) }
    var showDisconnectLastFmDialog by remember { mutableStateOf(false) }
    var lastfmKeyDraft by remember { mutableStateOf("") }
    var lastfmSecretDraft by remember { mutableStateOf("") }
    var lastfmUserDraft by remember { mutableStateOf("") }
    var lastfmPasswordDraft by remember { mutableStateOf("") }
    var connectingLastFm by remember { mutableStateOf(false) }
    var lastfmError by remember { mutableStateOf<String?>(null) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showThemePresetDialog by remember { mutableStateOf(false) }
    var showBlurSettingsDialog by remember { mutableStateOf(false) }
    var appearanceExpanded by rememberSaveable { mutableStateOf(false) }
    var playbackExpanded by rememberSaveable { mutableStateOf(false) }
    var offlineExpanded by rememberSaveable { mutableStateOf(false) }
    var syncExpanded by rememberSaveable { mutableStateOf(false) }
    var scrobblingExpanded by rememberSaveable { mutableStateOf(false) }
    var libraryExpanded by rememberSaveable { mutableStateOf(false) }
    var backupExpanded by rememberSaveable { mutableStateOf(false) }
    var supportExpanded by rememberSaveable { mutableStateOf(false) }
    var aboutExpanded by rememberSaveable { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }

    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateRelease by remember { mutableStateOf<UpdateChecker.Release?>(null) }
    var showWrappedSheet by remember { mutableStateOf(false) }
    var showChangelog by remember { mutableStateOf(false) }
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "1.7.2" }
    }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        val dir = File(context.filesDir, "profile").apply { mkdirs() }
                        val file = File(dir, "avatar_${System.currentTimeMillis()}.jpg")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            file.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("Couldn't read the selected image")
                        dir.listFiles()?.filter { it != file }?.forEach { it.delete() }
                        file.absolutePath
                    }.getOrNull()
                }
                if (saved != null) {
                    app.container.settings.setLocalAvatarPath(saved)
                    actions.showSnackbar("Profile photo updated")
                } else {
                    actions.showSnackbar("Couldn't read that image")
                }
            }
        }
    }

    val backupLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) {
                scope.launch {
                    val count = runCatching { backupManager.exportTo(uri) }.getOrNull()
                    actions.showSnackbar(
                        if (count != null) {
                            "Backed up $count playlist${if (count == 1) "" else "s"}"
                        } else {
                            "Backup failed — try another location"
                        },
                    )
                }
            }
        }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) restoreUri = uri
    }

    LaunchedEffect(settings.ytCookies) {
        if (settings.ytCookies != null) profileViewModel.refresh(force = true)
    }

    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            kotlinx.coroutines.delay(80)
            runCatching { searchFocus.requestFocus() }
        } else {
            searchQuery = ""
        }
    }
    LaunchedEffect(searchQuery) {
        runCatching { searchListState.scrollToItem(0) }
    }

    fun matches(vararg keys: String): Boolean {
        val query = searchQuery.trim()
        if (query.isBlank()) return true
        return keys.any { it.contains(query, ignoreCase = true) }
    }

    val accountKeys = arrayOf(
        "Account", "profile", "avatar", "email", "name", "sign in", "sign out",
        "YouTube Music", "local", "liked", "playlists", "played", "stats",
    )
    val appearanceKeys = arrayOf(
        "Appearance", "theme", "dark", "light", "system", "theme preset",
        "colours", "colors", "wallpaper", "pure black", "OLED",
        "smooth corners", "blur settings", "blur", "high refresh rate",
        "refresh", "show collage", "collage", "haptic feedback", "haptics",
    )
    val playbackKeys = arrayOf(
        "Playback", "audio", "quality", "low", "normal", "high", "always high",
        "youtube", "bitrate", "kbps", "data",
        "crossfade", "gapless", "normaliz", "replaygain", "volume", "fade",
        "battery optimization", "battery",
    )
    val offlineKeys = arrayOf("Offline", "download", "downloads", "storage", "queue", "like")
    val syncKeys = arrayOf("Sync", "YouTube Music history", "mirror", "history sync")
    val scrobblingKeys = arrayOf(
        "Scrobbling", "scrobbl", "last.fm", "lastfm", "submit tracks",
    )
    val libraryKeys = arrayOf("Library", "clear", "recent", "searches", "listening", "history")
    val backupKeys = arrayOf("Backup", "restore", "export", "import", "json", "file")
    val supportKeys = arrayOf("Support", "donate", "UPI", "Google Pay", "contribution", "money")
    val developerKeys = arrayOf("Developer", "telegram", "contact", "github", "source")
    val aboutKeys = arrayOf(
        "About", "version", "update", "release", "app", "Meoify",
        "changelog", "recent", "what's new", "notes",
    )
    val syncMatches = settings.ytCookies != null && matches(*syncKeys)
    val anyMatch = listOf(
        accountKeys, appearanceKeys, playbackKeys, offlineKeys, scrobblingKeys,
        libraryKeys, backupKeys, supportKeys, developerKeys, aboutKeys,
    ).any { matches(*it) } || syncMatches

    val appearanceSummary = buildList {
        add(
            when (settings.themeMode) {
                ThemeMode.SYSTEM -> "System theme"
                ThemeMode.DARK -> "Dark theme"
                ThemeMode.LIGHT -> "Light theme"
            },
        )
        add(settings.themePreset.label)
        add(if (settings.smoothCorners) "Smooth corners" else "Standard corners")
        add(if (settings.pureBlack) "Pure black" else "Standard dark")
    }.joinToString(" · ")
    val crossfadeSeconds = crossfadeDraft.roundToInt().coerceIn(0, 12)
    val playbackSummary = buildList {
        add(settings.quality.title)
        add(if (crossfadeSeconds == 0) "No crossfade" else "Crossfade ${crossfadeSeconds}s")
        add(if (settings.volumeNormalization) "ReplayGain on" else "Original loudness")
    }.joinToString(" · ")
    val offlineSummary = buildList {
        add(if (downloadPrefs.autoDownloadOnLike) "Auto-download likes" else "Manual downloads")
        add(if (downloadPrefs.maxOfflineMiB == 0) "Unlimited" else "${downloadPrefs.maxOfflineMiB} MiB limit")
        add("${formatDownloadBytes(offlineBytes)} saved")
    }.joinToString(" · ")
    val syncSummary = when {
        settings.ytCookies == null -> "Sign in to YouTube Music first"
        historyStatus != null -> historyStatus.orEmpty()
        settings.historySync -> "History sync on"
        else -> "History sync off"
    }
    val scrobblingSummary = buildList {
        add(if (settings.lastfmSessionKey == null) "Not connected" else "Last.fm connected")
        add(if (settings.scrobblingEnabled) "Scrobbling on" else "Scrobbling off")
    }.joinToString(" · ")
    val librarySummary = "Clear searches and listening history"
    val backupSummary = "Export or import playlists and profile"
    val supportSummary = "Donate with UPI · no ads or tracking"
    val aboutSummary = buildList {
        add("Version $versionName")
        add("Updates and changelog")
        add("Developer links")
    }.joinToString(" · ")

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                if (searchOpen) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search settings") },
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                            .focusRequester(searchFocus),
                    )
                } else {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 14.dp),
                    )
                }
                Surface(
                    onClick = {
                        if (searchOpen) {
                            searchOpen = false
                            searchQuery = ""
                        } else {
                            searchOpen = true
                        }
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = if (searchOpen) "Close settings search" else "Search settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            state = searchListState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = 32.dp + LocalBottomContentInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!anyMatch) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "No settings match \"${searchQuery.trim()}\"",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Try theme, audio quality, backup or updates.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (matches(*accountKeys)) {
                item {
                    val displayName = account?.displayName
                        ?: settings.localProfileName
                        ?: AccountInfo.realName(settings.accountName)
                        ?: "Your profile"
                    val signedIn = settings.ytCookies != null
                    val accountDetails = buildList {
                        if (signedIn) {
                            account?.handle
                                ?.removePrefix("@")
                                ?.trim()
                                ?.takeIf { it.isNotBlank() }
                                ?.let { add("@$it") }
                            account?.email
                                ?.trim()
                                ?.takeIf { it.isNotBlank() }
                                ?.let { add(it) }
                            if (isEmpty()) add("Signed in to YouTube Music")
                        } else {
                            add(
                                if (settings.localProfileName != null) {
                                    "Local profile · not signed in"
                                } else {
                                    "No account connected"
                                },
                            )
                        }
                    }
                    ProfileCard(
                        name = displayName,
                        details = accountDetails,
                        avatarUrl = account?.avatarUrl
                            ?: settings.localAvatarPath?.let { File(it) },
                        initials = account?.initials
                            ?: settings.localProfileName?.trim()?.take(1)?.uppercase(),
                        signedIn = settings.ytCookies != null,
                        loading = profileLoading,
                        historyStatus = historyStatus,
                        onRefresh = { profileViewModel.refresh(force = true) },
                        onEditLocal = {
                            nameDraft = settings.localProfileName.orEmpty()
                            editProfile = true
                        },
                        onSignIn = onOpenLogin,
                        onSignOut = { showSignOutDialog = true },
                    )
                }
                item {
                    SettingsCard {
                        ActionRow(
                            icon = Icons.Filled.AutoGraph,
                            title = "Meoify Wrapped",
                            subtitle = "View top songs, artists & on-device listening stats",
                            onClick = { showWrappedSheet = true },
                            trailingRound = true,
                        )
                    }
                }
            }

            if (matches(*appearanceKeys)) {
            item {
                SettingsAccordionCard(
                    icon = Icons.Filled.ColorLens,
                    title = "Appearance",
                    subtitle = appearanceSummary,
                    expanded = appearanceExpanded || searchQuery.isNotBlank(),
                    onToggle = { appearanceExpanded = !appearanceExpanded },
                ) {
                    SettingsInnerCard {
                        Text(
                            text = "Theme",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                        ) {
                            ThemeMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = settings.themeMode == mode,
                                    onClick = { app.container.settings.setThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                                ) {
                                    Text(
                                        when (mode) {
                                            ThemeMode.SYSTEM -> "System"
                                            ThemeMode.DARK -> "Dark"
                                            ThemeMode.LIGHT -> "Light"
                                        },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        ActionRow(
                            icon = Icons.Filled.ColorLens,
                            title = "Theme Preset",
                            subtitle = "${settings.themePreset.label} · ${settings.themePreset.description}",
                            onClick = { showThemePresetDialog = true },
                        )
                        ToggleRow(
                            icon = Icons.Filled.Album,
                            title = "Dynamic player colors",
                            subtitle = "Adapt app colors to the current album artwork",
                            checked = settings.useAlbumArtTheme,
                            onCheckedChange = { app.container.settings.setUseAlbumArtTheme(it) },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsInnerCard {
                        ToggleRow(
                            icon = Icons.Filled.AutoAwesome,
                            title = "Use Smooth Corners",
                            subtitle = "Continuous corner curvature. May affect performance on low-end devices.",
                            checked = settings.smoothCorners,
                            onCheckedChange = { app.container.settings.setSmoothCorners(it) },
                        )
                        ActionRow(
                            icon = Icons.Filled.BlurOn,
                            title = "Blur Settings",
                            subtitle = "Configure blur effects for player, sheets, cards, and lyrics",
                            onClick = { showBlurSettingsDialog = true },
                        )
                        ToggleRow(
                            icon = Icons.Filled.Speed,
                            title = "High refresh rate",
                            subtitle = "Request the fastest refresh rate your display supports",
                            checked = settings.highRefreshRate,
                            onCheckedChange = { app.container.settings.setHighRefreshRate(it) },
                        )
                        ToggleRow(
                            icon = Icons.Filled.GridView,
                            title = "Show Collage",
                            subtitle = "Display the shape collage in Your Mix on Home",
                            checked = settings.showCollage,
                            onCheckedChange = { app.container.settings.setShowCollage(it) },
                        )
                        ToggleRow(
                            icon = Icons.Filled.Vibration,
                            title = "Haptic feedback",
                            subtitle = "Play light feedback for gestures and controls",
                            checked = settings.hapticsEnabled,
                            onCheckedChange = { app.container.settings.setHapticsEnabled(it) },
                        )
                        ToggleRow(
                            icon = Icons.Filled.DarkMode,
                            title = "Pure black",
                            subtitle = "True black surfaces for OLED screens",
                            checked = settings.pureBlack,
                            onCheckedChange = { app.container.settings.setPureBlack(it) },
                        )
                        ToggleRow(
                            icon = Icons.Filled.VisibilityOff,
                            title = "Transparent navigation bar",
                            subtitle = "Make the navigation bar and mini player translucent",
                            checked = settings.transparentNavBar,
                            onCheckedChange = { app.container.settings.setTransparentNavBar(it) },
                        )
                        if (settings.transparentNavBar) {
                            Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                                Text("Navigation bar transparency", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("${settings.navBarTransparency}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Slider(
                                    value = settings.navBarTransparency.toFloat(),
                                    onValueChange = { app.container.settings.setNavBarTransparency(it.roundToInt()) },
                                    valueRange = 20f..100f,
                                )
                            }
                        }
                    }
                }
            }
            }

            if (matches(*playbackKeys)) {
            item {
                SettingsAccordionCard(
                    icon = Icons.Filled.GraphicEq,
                    title = "Playback",
                    subtitle = playbackSummary,
                    expanded = playbackExpanded || searchQuery.isNotBlank(),
                    onToggle = { playbackExpanded = !playbackExpanded },
                ) {
                    SettingsInnerCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showQualitySheet = true }
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsIconTile(icon = Icons.Filled.HighQuality)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Audio quality",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = settings.quality.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = settings.quality.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Change audio quality",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsInnerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsIconTile(icon = Icons.Filled.GraphicEq)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Crossfade",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Overlap the end of a song with the start of the next",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Slider(
                                        value = crossfadeDraft,
                                        onValueChange = { crossfadeDraft = it },
                                        onValueChangeFinished = {
                                            val seconds = crossfadeDraft.roundToInt().coerceIn(0, 12)
                                            crossfadeDraft = seconds.toFloat()
                                            app.container.settings.setCrossfadeSeconds(seconds)
                                        },
                                        valueRange = 0f..12f,
                                        steps = 11,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (crossfadeSeconds == 0) "Off" else "$crossfadeSeconds s",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                        ToggleRow(
                            icon = Icons.Filled.Timeline,
                            title = "Gapless playback",
                            subtitle = if (crossfadeSeconds == 0) {
                                "Seamless transitions when the codec and device support them"
                            } else {
                                "Disabled while crossfade is on"
                            },
                            checked = settings.gaplessEnabled,
                            onCheckedChange = { app.container.settings.setGaplessEnabled(it) },
                            enabled = crossfadeSeconds == 0,
                        )
                        ToggleRow(
                            icon = Icons.Filled.VolumeUp,
                            title = "Enable ReplayGain",
                            subtitle = "Normalize volume levels using ReplayGain metadata and loudness analysis",
                            checked = settings.volumeNormalization,
                            onCheckedChange = { app.container.settings.setVolumeNormalization(it) },
                        )
                        val powerManager = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                        val batteryOptimized = !powerManager.isIgnoringBatteryOptimizations(context.packageName)
                        ActionRow(
                            icon = Icons.Filled.BatterySaver,
                            title = "Battery Optimization",
                            subtitle = if (batteryOptimized) {
                                "Restricted — tap to allow uninterrupted background playback"
                            } else {
                                "Disabled for Meoify"
                            },
                            onClick = {
                                if (!batteryOptimized) {
                                    actions.showSnackbar("Battery optimization is already disabled")
                                    return@ActionRow
                                }
                                val packageUri = Uri.parse("package:${context.packageName}")
                                val requestIntent = android.content.Intent(
                                    android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    packageUri,
                                )
                                val detailsIntent = android.content.Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    packageUri,
                                )
                                val settingsIntent = android.content.Intent(
                                    android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                                )
                                val opened = runCatching { context.startActivity(requestIntent) }.isSuccess ||
                                    runCatching { context.startActivity(detailsIntent) }.isSuccess ||
                                    runCatching { context.startActivity(settingsIntent) }.isSuccess
                                if (!opened) {
                                    actions.showSnackbar("Couldn't open battery settings")
                                }
                            },
                        )
                    }
                }
                }
            }
            if (matches(*offlineKeys)) {
                item {
                    SettingsAccordionCard(
                        icon = Icons.Filled.Download,
                        title = "Offline",
                        subtitle = offlineSummary,
                        expanded = offlineExpanded || searchQuery.isNotBlank(),
                        onToggle = { offlineExpanded = !offlineExpanded },
                    ) {
                        SettingsInnerCard {
                            ToggleRow(
                                icon = Icons.Filled.Favorite,
                                title = "Download liked songs",
                                subtitle = "Save a song automatically when you like it",
                                checked = downloadPrefs.autoDownloadOnLike,
                                onCheckedChange = { app.container.downloadManager.setAutoDownloadOnLike(it) },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        SettingsInnerCard {
                            Text(
                                "Offline storage limit",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                            )
                            Text(
                                if (downloadPrefs.maxOfflineMiB == 0) {
                                    "Unlimited • ${formatDownloadBytes(offlineBytes)} saved"
                                } else {
                                    "${downloadPrefs.maxOfflineMiB} MiB • ${formatDownloadBytes(offlineBytes)} saved"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                            Slider(
                                value = offlineLimitDraft,
                                onValueChange = { offlineLimitDraft = it },
                                onValueChangeFinished = {
                                    app.container.downloadManager.setMaxOfflineMiB(offlineLimitDraft.toInt())
                                },
                                valueRange = 0f..4096f,
                                steps = 15,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        SettingsInnerCard {
                            ActionRow(
                                icon = Icons.Filled.Download,
                                title = "Manage downloads",
                                subtitle = "${downloads.size} saved ${formatDownloadBytes(offlineBytes)}",
                                onClick = actions.openDownloads,
                            )
                            ActionRow(
                                icon = Icons.AutoMirrored.Filled.QueueMusic,
                                title = "Download queue",
                                subtitle = if (activeDownloadCount > 0) {
                                    "$activeDownloadCount in progress"
                                } else {
                                    "No downloads in progress"
                                },
                                onClick = actions.openDownloadQueue,
                            )
                        }
                    }
                }
            }

            if (syncMatches) {
                item {
                    SettingsAccordionCard(
                        icon = Icons.Filled.CloudSync,
                        title = "Sync",
                        subtitle = syncSummary,
                        expanded = syncExpanded || searchQuery.isNotBlank(),
                        onToggle = { syncExpanded = !syncExpanded },
                    ) {
                        SettingsInnerCard {
                            ToggleRow(
                                icon = Icons.Filled.CloudSync,
                                title = "YouTube Music history",
                                subtitle = when {
                                    historyStatus != null -> historyStatus.orEmpty()
                                    else -> "Mirror your listening to YouTube Music history"
                                },
                                checked = settings.historySync,
                                onCheckedChange = { app.container.settings.setHistorySync(it) },
                            )
                        }
                    }
                }
            }
            if (matches(*scrobblingKeys)) {
                item {
                    SettingsAccordionCard(
                        icon = Icons.Filled.History,
                        title = "Scrobbling",
                        subtitle = scrobblingSummary,
                        expanded = scrobblingExpanded || searchQuery.isNotBlank(),
                        onToggle = { scrobblingExpanded = !scrobblingExpanded },
                    ) {
                        SettingsInnerCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SettingsIconTile(icon = Icons.Filled.History)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Last.fm scrobbling",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = when {
                                            settings.lastfmSessionKey == null -> "Connect a Last.fm account first"
                                            scrobbleStatus != null -> scrobbleStatus.orEmpty()
                                            else -> "Submit tracks as you listen"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                }
                                Switch(
                                    checked = settings.scrobblingEnabled,
                                    enabled = settings.lastfmSessionKey != null,
                                    onCheckedChange = { app.container.settings.setScrobblingEnabled(it) },
                                    colors = expressiveSwitchColors(),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        SettingsInnerCard {
                            ActionRow(
                                icon = Icons.Filled.Person,
                                title = settings.lastfmUsername ?: "Last.fm account",
                                subtitle = when {
                                    settings.lastfmSessionKey == null ->
                                        "Connect your account to scrobble tracks as you listen."
                                    settings.scrobblingEnabled ->
                                        "Scrobbling is on. Tracks are sent as you listen."
                                    else ->
                                        "Scrobbling is off. Tracks won't be sent until you turn it on."
                                },
                                onClick = {
                                    lastfmKeyDraft = settings.lastfmApiKey.orEmpty()
                                    lastfmSecretDraft = settings.lastfmApiSecret.orEmpty()
                                    lastfmUserDraft = settings.lastfmUsername.orEmpty()
                                    lastfmPasswordDraft = ""
                                    lastfmError = null
                                    showScrobbleDialog = true
                                },
                            )
                            if (settings.lastfmSessionKey != null) {
                                Spacer(Modifier.height(6.dp))
                                FilledTonalButton(
                                    onClick = { showDisconnectLastFmDialog = true },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Disconnect Last.fm")
                                }
                            }
                        }
                    }
                }
            }

            if (matches(*libraryKeys)) {
                item {
                    SettingsAccordionCard(
                        icon = Icons.Filled.AutoAwesome,
                        title = "Library",
                        subtitle = librarySummary,
                        expanded = libraryExpanded || searchQuery.isNotBlank(),
                        onToggle = { libraryExpanded = !libraryExpanded },
                    ) {
                        SettingsInnerCard {
                            ActionRow(
                                icon = Icons.Filled.SearchOff,
                                title = "Clear recent searches",
                                subtitle = "Remove saved search terms from your device",
                                onClick = actions.clearRecentSearches,
                            )
                            ActionRow(
                                icon = Icons.Filled.DeleteSweep,
                                title = "Clear listening history",
                                subtitle = "Remove on-device play history used for recents and stats",
                                onClick = actions.clearRecent,
                            )
                        }
                    }
                }
            }

            if (matches(*backupKeys)) {
                item {
                    SettingsAccordionCard(
                        icon = Icons.Filled.Backup,
                        title = "Backup & restore",
                        subtitle = backupSummary,
                        expanded = backupExpanded || searchQuery.isNotBlank(),
                        onToggle = { backupExpanded = !backupExpanded },
                    ) {
                        SettingsInnerCard {
                            BackupTile(
                                icon = Icons.Filled.Backup,
                                title = "Backup",
                                subtitle = "Save playlists and profile to a JSON file",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { backupLauncher.launch(backupManager.suggestedFileName()) },
                            )
                            Spacer(Modifier.height(8.dp))
                            BackupTile(
                                icon = Icons.Filled.Restore,
                                title = "Restore",
                                subtitle = "Replace library data from a backup file",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { restoreLauncher.launch("application/json") },
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }

            if (matches(*supportKeys)) {
                item {
                    SettingsAccordionCard(
                        icon = Icons.Filled.CurrencyRupee,
                        title = "Support",
                        subtitle = supportSummary,
                        expanded = supportExpanded || searchQuery.isNotBlank(),
                        onToggle = { supportExpanded = !supportExpanded },
                    ) {
                        SettingsInnerCard {
                            DonateCard(
                                onDonate = {
                                    val started = context.openUpiPayment(
                                        upiId = DeveloperInfo.UPI_ID,
                                        payeeName = DeveloperInfo.PAYEE_NAME,
                                        note = DeveloperInfo.UPI_NOTE,
                                    )
                                    if (!started) {
                                        context.copyText("UPI ID", DeveloperInfo.UPI_ID)
                                        actions.showSnackbar("No UPI app found — UPI ID copied instead")
                                    }
                                },
                                onCopy = {
                                    val clipboard =
                                        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("UPI ID", DeveloperInfo.UPI_ID))
                                    Toast.makeText(context, DeveloperInfo.UPI_ID, Toast.LENGTH_LONG).show()
                                },
                            )
                        }
                    }
                }
            }

            if (matches(*aboutKeys, *developerKeys)) {
                item {
                    SettingsAccordionCard(
                        icon = Icons.Filled.Badge,
                        title = "About",
                        subtitle = aboutSummary,
                        expanded = aboutExpanded || searchQuery.isNotBlank(),
                        onToggle = { aboutExpanded = !aboutExpanded },
                    ) {
                        SettingsInnerCard {
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val appIcon = remember {
                                    runCatching {
                                        context.packageManager
                                            .getApplicationIcon(context.packageName)
                                            .toBitmap(144, 144)
                                            .asImageBitmap()
                                    }.getOrNull()
                                }
                                if (appIcon != null) {
                                    Image(
                                        bitmap = appIcon,
                                        contentDescription = "Meoify icon",
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                    )
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.Badge,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Meoify",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = "Version $versionName",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = "Purr-fectly tuned: Spotify’s flow, YouTube’s catalog, and Material 3 design.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        SettingsInnerCard {
                            ActionRow(
                                icon = Icons.Filled.Refresh,
                                title = "Check for updates",
                                subtitle = if (checkingUpdate) {
                                    "Checking GitHub for a newer release…"
                                } else {
                                    "Installed version $versionName"
                                },
                                onClick = {
                                    if (checkingUpdate) return@ActionRow
                                    checkingUpdate = true
                                    scope.launch {
                                        val latest = UpdateChecker.latest()
                                        checkingUpdate = false
                                        when {
                                            latest == null -> actions.showSnackbar(
                                                "Couldn't check for updates — try again later",
                                            )
                                            UpdateChecker.isNewer(latest.version, versionName) -> updateRelease = latest
                                            else -> actions.showSnackbar("Meoify is up to date ($versionName)")
                                        }
                                    }
                                },
                            )
                            ActionRow(
                                icon = Icons.Filled.History,
                                title = "Recent updates",
                                subtitle = "Changelogs for the last 10 releases",
                                onClick = { showChangelog = true },
                            )
                            ActionRow(
                                icon = Icons.Filled.Code,
                                title = "Source Code",
                                subtitle = "github.com/${DeveloperInfo.HANDLE}/Meoify",
                                onClick = { context.openUrl(DeveloperInfo.REPO_URL) },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        SettingsInnerCard {
                            DeveloperCard(onOpen = { url -> context.openUrl(url) })
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }

    val pendingUpdate = updateRelease
    if (pendingUpdate != null) {
        AlertDialog(
            onDismissRequest = { updateRelease = null },
            icon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
            title = { Text("Update available") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "Meoify ${pendingUpdate.version} is available. You are on " +
                            "$versionName.",
                    )
                    pendingUpdate.notes.forEach { note ->
                        Text(
                            text = "•  $note",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { showChangelog = true }) {
                        Text("View all updates")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        updateRelease = null
                        context.openUrl(pendingUpdate.apkUrl ?: pendingUpdate.url)
                    },
                ) { Text("Download") }
            },
            dismissButton = {
                TextButton(onClick = { updateRelease = null }) { Text("Later") }
            },
        )
    }

    if (showChangelog) {
        ChangelogSheet(onDismiss = { showChangelog = false })
    }

    if (showQualitySheet) {
        AudioQualitySheet(
            quality = settings.quality,
            onSelect = { quality ->
                scope.launch {
                    // Wait for DataStore before re-resolving so the new quality
                    // is used instead of the old one.
                    app.container.settings.setQuality(quality).join()
                    app.container.settings.settings.first { it.quality == quality }
                    actions.reloadCurrent()
                }
                showQualitySheet = false
            },
            onDismiss = { showQualitySheet = false },
        )
    }

    if (showDisconnectLastFmDialog) {
        AlertDialog(
            onDismissRequest = { showDisconnectLastFmDialog = false },
            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
            title = { Text("Disconnect Last.fm?") },
            text = {
                Text(
                    "Scrobbling will stop and your Last.fm session will be removed from this device. You can reconnect anytime.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        app.container.settings.clearLastFm()
                        showDisconnectLastFmDialog = false
                        actions.showSnackbar("Last.fm disconnected")
                    },
                ) {
                    Text("Disconnect", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisconnectLastFmDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showScrobbleDialog) {
        AlertDialog(
            onDismissRequest = { if (!connectingLastFm) showScrobbleDialog = false },
            icon = { Icon(Icons.Filled.CloudSync, contentDescription = null) },
            title = { Text("Connect Last.fm") },
            text = {
                Column {
                    Text(
                        "Create a Last.fm API application to get a key and shared secret, then sign in below. Only the session key is stored — your password is not.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = lastfmKeyDraft,
                        onValueChange = { lastfmKeyDraft = it },
                        label = { Text("API key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !connectingLastFm,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = lastfmSecretDraft,
                        onValueChange = { lastfmSecretDraft = it },
                        label = { Text("Shared secret") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !connectingLastFm,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = lastfmUserDraft,
                        onValueChange = { lastfmUserDraft = it },
                        label = { Text("Last.fm username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !connectingLastFm,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = lastfmPasswordDraft,
                        onValueChange = { lastfmPasswordDraft = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !connectingLastFm,
                    )
                    if (connectingLastFm) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (lastfmError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = lastfmError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val key = lastfmKeyDraft.trim()
                        val secret = lastfmSecretDraft.trim()
                        val user = lastfmUserDraft.trim()
                        val password = lastfmPasswordDraft
                        if (key.isBlank() || secret.isBlank() || user.isBlank() || password.isBlank()) {
                            lastfmError = "Fill in all four fields"
                            return@TextButton
                        }
                        connectingLastFm = true
                        lastfmError = null
                        scope.launch {
                            val result = runCatching {
                                app.container.repository.lastFmSession(key, secret, user, password)
                            }
                            connectingLastFm = false
                            result.fold(
                                onSuccess = { session ->
                                    app.container.settings.saveLastFm(key, secret, session.key, session.username)
                                    lastfmPasswordDraft = ""
                                    showScrobbleDialog = false
                                    actions.showSnackbar("Connected to Last.fm as ${session.username}")
                                },
                                onFailure = {
                                    lastfmError = it.message?.takeIf { msg -> msg.isNotBlank() }
                                        ?: "Couldn't connect to Last.fm"
                                },
                            )
                        }
                    },
                    enabled = !connectingLastFm,
                ) { Text(if (connectingLastFm) "Connecting…" else "Connect") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showScrobbleDialog = false },
                    enabled = !connectingLastFm,
                ) { Text("Cancel") }
            },
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
            title = { Text("Sign out?") },
            text = { Text("You'll be signed out of YouTube Music. Your local library and playlists stay on this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        app.container.settings.logoutYouTube()
                        profileViewModel.clear()
                        actions.showSnackbar("Signed out of YouTube Music")
                    },
                ) {
                    Text("Sign out", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) { Text("Cancel") }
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
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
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
                            Icons.Filled.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (settings.localAvatarPath == null) "Add photo" else "Change photo")
                    }
                    if (settings.localAvatarPath != null) {
                        TextButton(
                            onClick = {
                                app.container.settings.setLocalAvatarPath(null)
                                actions.showSnackbar("Profile photo removed")
                            },
                        ) {
                            Text("Remove")
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Saved with your .json backups.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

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
                            app.container.settings.setLocalProfileName(nameDraft)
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

    val pendingRestore = restoreUri
    if (pendingRestore != null) {
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text("Restore backup?") },
            text = {
                Text("This replaces your local playlists and local profile with the contents of the selected file.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        restoreUri = null
                        scope.launch {
                            val result = runCatching { backupManager.restoreFrom(pendingRestore) }.getOrNull()
                            actions.showSnackbar(
                                if (result != null) {
                                    "Restored ${result.playlists} playlist${if (result.playlists == 1) "" else "s"}" +
                                        if (result.profileName != null) " and local profile" else ""
                                } else {
                                    "Couldn't restore that file"
                                },
                            )
                        }
                    },
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { restoreUri = null }) { Text("Cancel") }
            },
        )
    }

    if (showBlurSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showBlurSettingsDialog = false },
            title = { Text("Blur Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToggleRow(
                        icon = Icons.Filled.Album,
                        title = "Now Playing Background Blur",
                        subtitle = "Use a blurred representation of album art behind the player controls.",
                        checked = settings.blurPlayerBackground,
                        onCheckedChange = { app.container.settings.setBlurPlayerBackground(it) },
                    )
                    ToggleRow(
                        icon = Icons.Filled.OpenInFull,
                        title = "Player Expansion Blur",
                        subtitle = "Apply a progressive blur to the app content when opening the player.",
                        checked = settings.blurPlayerExpansion,
                        onCheckedChange = { app.container.settings.setBlurPlayerExpansion(it) },
                    )
                    ToggleRow(
                        icon = Icons.Filled.Lyrics,
                        title = "Lyrics Screen Blur",
                        subtitle = "Apply album art blur background to the lyrics screen.",
                        checked = settings.blurLyricsScreen,
                        onCheckedChange = { app.container.settings.setBlurLyricsScreen(it) },
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showBlurSettingsDialog = false }) { Text("Done") } },
        )
    }

    if (showThemePresetDialog) {
        AlertDialog(
            onDismissRequest = { showThemePresetDialog = false },
            title = { Text("Theme Preset") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    ThemePreset.entries.forEach { preset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    app.container.settings.setThemePreset(preset)
                                    showThemePresetDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = settings.themePreset == preset,
                                onClick = {
                                    app.container.settings.setThemePreset(preset)
                                    showThemePresetDialog = false
                                },
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = preset.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemePresetDialog = false }) { Text("Close") }
            },
        )
    }

    if (showWrappedSheet) {
        WrappedSheet(onDismiss = { showWrappedSheet = false })
    }
}

@Composable
private fun ProfileCard(
    name: String,
    details: List<String>,
    avatarUrl: Any?,
    initials: String?,
    signedIn: Boolean,
    loading: Boolean,
    historyStatus: String? = null,
    onRefresh: () -> Unit,
    onEditLocal: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 10.dp, top = 20.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    ProfileAvatar(
                        name = name,
                        url = avatarUrl,
                        initials = initials ?: name.take(1).uppercase(),
                        size = 76.dp,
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
                            .size(26.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (signedIn) Icons.Filled.Verified else Icons.Filled.Person,
                                contentDescription = null,
                                tint = if (signedIn) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    details.take(3).forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(9.dp))
                    if (loading) {
                        SyncChip("Syncing account…", active = true)
                    }

                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (signedIn) {
                    FilledTonalButton(
                        onClick = onRefresh,
                        enabled = !loading,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Refresh")
                    }
                    FilledTonalButton(
                        onClick = onSignOut,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Sign out")
                    }
                } else {
                    Button(
                        onClick = onSignIn,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign in")
                    }
                    Button(
                        onClick = onEditLocal,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Edit profile")
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncChip(text: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (active) Icons.Filled.Verified else Icons.Filled.Person,
                contentDescription = null,
                tint = if (active) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (active) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun ProfileStat(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(26.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    )
}

@Composable
private fun DeveloperCard(onOpen: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val context = LocalContext.current
            val developerPhoto = remember {
                BitmapFactory.decodeResource(context.resources, R.drawable.meoify_developer)
                    ?.asImageBitmap()
            }
            ProfileAvatar(
                name = DeveloperInfo.NAME,
                url = null,
                image = developerPhoto,
                size = 54.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = DeveloperInfo.NAME,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "@${DeveloperInfo.HANDLE}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = "Developer",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        SocialRow(
            label = "GitHub",
            value = "github.com/${DeveloperInfo.HANDLE}",
            icon = ImageVector.vectorResource(R.drawable.ic_github),
            brandColor = Color(0xFF24292F),
            onClick = { onOpen(DeveloperInfo.GITHUB_URL) },
        )
        SocialRow(
            label = "Telegram",
            value = DeveloperInfo.TELEGRAM_LABEL,
            icon = ImageVector.vectorResource(R.drawable.ic_telegram),
            brandColor = Color(0xFF229ED9),
            onClick = { onOpen(DeveloperInfo.TELEGRAM_URL) },
        )
    }
}

@Composable
private fun SocialRow(
    label: String,
    value: String,
    icon: ImageVector,
    brandColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(brandColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.Filled.ArrowOutward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun DonateCard(
    onDonate: () -> Unit,
    onCopy: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp),
            ) {
                Icon(
                    Icons.Filled.CurrencyRupee,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(10.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "Support Meoify",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Free, no ads, no tracking",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "A donation helps cover the time spent building features and fixing bugs. Any amount is appreciated.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onDonate,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(18.dp),
            ) {
                Icon(Icons.Filled.CurrencyRupee, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Donate with UPI")
            }
            FilledTonalButton(
                onClick = onCopy,
                shape = RoundedCornerShape(18.dp),
            ) {
                Text("Copy")
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Works with Google Pay, PhonePe, Paytm and any other UPI app.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BackupTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsIconTile(icon = icon)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}


@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 2.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}

@Composable
private fun SettingsInnerCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
    }
}

/** A Wrapped-style card whose header expands into its controls. */
@Composable
private fun SettingsAccordionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    SettingsCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsIconTile(icon = icon, prominent = true)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.size(32.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    val chevronRotation by animateFloatAsState(
                        targetValue = if (expanded) 180f else 0f,
                        label = "settingsAccordionChevron",
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = chevronRotation },
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)))
                Spacer(Modifier.height(8.dp))
                content()
            }
        }
    }
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconTile(icon = icon, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                },
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = expressiveSwitchColors(),
        )
    }
}

@Composable
private fun expressiveSwitchColors() = SwitchDefaults.colors()

@Composable
private fun SettingsIconTile(icon: ImageVector, enabled: Boolean = true, prominent: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val container = if (enabled) colors.primaryContainer else colors.surfaceContainerHigh
    val tint = if (enabled) colors.onPrimaryContainer else colors.onSurfaceVariant.copy(alpha = 0.4f)
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    trailingRound: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconTile(icon = icon)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailingRound) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        } else {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}


