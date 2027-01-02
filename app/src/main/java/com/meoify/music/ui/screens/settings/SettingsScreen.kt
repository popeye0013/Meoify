package com.meoify.music.ui.screens.settings

import com.meoify.music.ui.components.MeoifyIcons

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meoify.music.BuildConfig
import com.meoify.music.MeoifyApplication
import com.meoify.music.R
import com.meoify.music.data.UpdateChecker
import com.meoify.music.data.backup.BackupManager
import com.meoify.music.data.model.AccountInfo
import com.meoify.music.data.model.AudioQuality
import com.meoify.music.data.model.BackupFrequency
import com.meoify.music.data.model.DeveloperInfo
import com.meoify.music.data.model.DownloadState
import com.meoify.music.data.model.SettingsLayoutMode
import com.meoify.music.data.model.ThemeMode
import com.meoify.music.data.model.ThemePreset
import com.meoify.music.data.model.formatDownloadBytes
import com.meoify.music.ui.components.AudioQualitySheet
import com.meoify.music.ui.components.ChangelogSheet
import com.meoify.music.ui.components.PillChip
import com.meoify.music.ui.components.ProfileAvatar
import com.meoify.music.ui.components.connectedHorizontalItemShape
import com.meoify.music.ui.components.connectedVerticalItemShape
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalBottomContentInset
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.theme.ArtworkColorCache
import com.meoify.music.ui.viewmodel.ProfileViewModel
import com.meoify.music.ui.viewmodel.ProfileViewModelFactory
import com.meoify.music.util.copyText
import com.meoify.music.util.openUpiPayment
import com.meoify.music.util.openUrl
import com.meoify.music.util.showTimedToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private enum class SettingsPage(val title: String) {
    APPEARANCE("Appearance"),
    PLAYBACK("Playback"),
    OFFLINE("Download & Offline"),
    SYNC("Data & Sync"),
    LIBRARY("Library"),
    BACKUP("Backup & Restore"),
    ABOUT("About"),
}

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
    var showProfileSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showDownloadQualitySheet by remember { mutableStateOf(false) }
    var showSettingsLayoutSheet by remember { mutableStateOf(false) }
    var showScheduleSheet by remember { mutableStateOf(false) }
    var showUpdateChannelSheet by remember { mutableStateOf(false) }
    var showTranslateProviderSheet by remember { mutableStateOf(false) }
    var showTranslateLanguageSheet by remember { mutableStateOf(false) }
    var showLyricsProviderSheet by remember { mutableStateOf(false) }
    var showThemePresetDialog by remember { mutableStateOf(false) }
    var showBlurSettingsDialog by remember { mutableStateOf(false) }
    var appearanceExpanded by rememberSaveable { mutableStateOf(false) }
    var playbackExpanded by rememberSaveable { mutableStateOf(false) }
    var offlineExpanded by rememberSaveable { mutableStateOf(false) }
    var syncExpanded by rememberSaveable { mutableStateOf(false) }
    var libraryExpanded by rememberSaveable { mutableStateOf(false) }
    var backupExpanded by rememberSaveable { mutableStateOf(false) }
    var supportExpanded by rememberSaveable { mutableStateOf(false) }
    var aboutExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedPage by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    var nameDraft by remember { mutableStateOf("") }

    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateRelease by remember { mutableStateOf<UpdateChecker.Release?>(null) }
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
        "smooth corners", "frosted glass", "liquid glass", "glass", "glassmorphism", "blur", "high refresh rate",
        "refresh", "show collage", "collage", "haptic feedback", "haptics", "settings layout", "page", "list", "layout",
    )
    val playbackKeys = arrayOf(
        "Playback", "audio", "quality", "low", "normal", "high", "always high",
        "youtube", "bitrate", "kbps", "data",
        "crossfade", "gapless", "normaliz", "replaygain", "volume", "fade",
        "battery optimization", "battery", "dynamic queue", "consistent volume",
        "external devices", "bluetooth", "headset", "connected devices", "car",
        "pin media player", "pin",
    )
    val offlineKeys = arrayOf(
        "Downloads", "Offline", "download", "downloads", "storage", "queue", "like",
        "device files", "wifi", "wi-fi", "recently played",
    )
    val syncKeys = arrayOf("Data & sync", "Sync", "YouTube Music history", "mirror", "history sync")
    val libraryKeys = arrayOf("Library", "clear", "recent", "searches", "listening", "history")
    val backupKeys = arrayOf("Backup", "restore", "export", "import", "json", "file")
    val developerKeys = arrayOf("Developer", "telegram", "contact", "github", "source")
    val aboutKeys = arrayOf(
        "About", "version", "update", "release", "app", "Meoify",
        "changelog", "recent", "what's new", "notes", "support", "upi", "chai", "donate",
    )
    val syncMatches = settings.ytCookies != null && matches(*syncKeys)
    val anyMatch = listOf(
        accountKeys, appearanceKeys, playbackKeys, offlineKeys,
        libraryKeys, backupKeys, developerKeys, aboutKeys,
    ).any { matches(*it) } || syncMatches

    val appearanceSummary = "Theme, dynamic colors, OLED black & visual effects"
    val crossfadeSeconds = crossfadeDraft.roundToInt().coerceIn(0, 12)
    val playbackSummary = "Audio quality, Spatial & EQ, crossfade & volume leveling"
    val offlineSummary = "Auto-downloads, storage cap, offline library & queue"
    val syncSummary = when {
        settings.ytCookies == null -> "Sign in to YouTube Music to sync listening activity"
        historyStatus != null -> historyStatus.orEmpty()
        else -> "Mirror listening activity & history with YouTube Music"
    }
    val librarySummary = "Manage recent searches and on-device play history"
    val backupSummary = "Export, restore & auto-backup (Local profile only)"
    val aboutSummary = "Version $versionName, updates, support & developer"

    val isPageMode = settings.settingsLayoutMode == SettingsLayoutMode.PAGE
    val activePage = if (isPageMode && searchQuery.isBlank()) selectedPage else null
    BackHandler(enabled = activePage != null) { selectedPage = null }
    LaunchedEffect(activePage) {
        runCatching { searchListState.scrollToItem(0) }
    }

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
                    onClick = {
                        if (activePage != null) selectedPage = null else onBack()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            MeoifyIcons.ArrowBack,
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
                        text = activePage?.title ?: "Settings",
                        style = if (activePage != null) {
                            MaterialTheme.typography.titleLarge
                        } else {
                            MaterialTheme.typography.headlineLarge
                        },
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
                            imageVector = if (searchOpen) MeoifyIcons.Close else MeoifyIcons.Search,
                            contentDescription = if (searchOpen) "Close settings search" else "Search settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        },
    ) { padding ->
        val smoothSlideEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
        AnimatedContent(
            targetState = activePage,
            transitionSpec = {
                val openingSubPage = targetState != null && initialState == null
                if (openingSubPage) {
                    (slideInHorizontally(
                        animationSpec = tween(360, easing = smoothSlideEasing),
                    ) { it } togetherWith slideOutHorizontally(
                        animationSpec = tween(340, easing = smoothSlideEasing),
                    ) { -it / 4 }).apply {
                        targetContentZIndex = 1f
                    }
                } else {
                    (slideInHorizontally(
                        animationSpec = tween(340, easing = smoothSlideEasing),
                    ) { -it / 4 } togetherWith slideOutHorizontally(
                        animationSpec = tween(360, easing = smoothSlideEasing),
                    ) { it }).apply {
                        targetContentZIndex = 0f
                    }
                }
            },
            label = "settings_subpage_slide",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { currentSubPage ->
            val pageOverride = if (isPageMode && searchQuery.isBlank()) currentSubPage else null
            val activePage = pageOverride
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
        LazyColumn(
            state = if (currentSubPage == null) searchListState else rememberLazyListState(),
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = 32.dp + LocalBottomContentInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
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
                            MeoifyIcons.Search,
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
            val showPageOverview = isPageMode && searchQuery.isBlank() && activePage == null
            if (showPageOverview) {
                item {
                    val profileName = account?.displayName
                        ?: settings.localProfileName?.takeIf { it.isNotBlank() }
                        ?: AccountInfo.realName(settings.accountName)
                        ?: "Akash :)"
                    val profileHandle = account?.handle
                        ?.removePrefix("@")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { "@$it" }
                        ?: ""
                    val avatarUrl = account?.avatarUrl ?: settings.accountAvatarUrl ?: settings.localAvatarPath
                    Surface(
                        onClick = { showProfileSheet = true },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ProfileAvatar(
                                name = profileName,
                                url = avatarUrl,
                                initials = account?.initials ?: profileName.take(1).uppercase(),
                                size = 48.dp,
                                ring = signedIn,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profileName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (profileHandle.isNotBlank()) {
                                    Text(
                                        text = profileHandle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Icon(
                                imageVector = MeoifyIcons.KeyboardArrowRight,
                                contentDescription = "Open profile",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                val generalPages = listOf(
                    Triple(SettingsPage.APPEARANCE, MeoifyIcons.ColorLens, appearanceSummary),
                    Triple(SettingsPage.PLAYBACK, MeoifyIcons.GraphicEq, playbackSummary),
                )
                val storagePages = buildList {
                    add(Triple(SettingsPage.OFFLINE, MeoifyIcons.Download, offlineSummary))
                    if (settings.ytCookies != null) {
                        add(Triple(SettingsPage.SYNC, MeoifyIcons.CloudSync, syncSummary))
                    }
                    add(Triple(SettingsPage.LIBRARY, MeoifyIcons.AutoAwesome, librarySummary))
                }
                val infoPages = listOf(
                    Triple(SettingsPage.BACKUP, MeoifyIcons.Backup, backupSummary),
                    Triple(SettingsPage.ABOUT, MeoifyIcons.Badge, aboutSummary),
                )
                item {
                    Spacer(Modifier.height(6.dp))
                    SettingsSectionLabel("General")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        generalPages.forEachIndexed { idx, (page, icon, summary) ->
                            ConnectedSettingItem(idx, generalPages.size) {
                                ActionRow(
                                    icon = icon,
                                    title = page.title,
                                    subtitle = summary,
                                    onClick = { selectedPage = page },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsSectionLabel("Storage & Sync")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        storagePages.forEachIndexed { idx, (page, icon, summary) ->
                            ConnectedSettingItem(idx, storagePages.size) {
                                ActionRow(
                                    icon = icon,
                                    title = page.title,
                                    subtitle = summary,
                                    onClick = { selectedPage = page },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsSectionLabel("Data & Info")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        infoPages.forEachIndexed { idx, (page, icon, summary) ->
                            ConnectedSettingItem(idx, infoPages.size) {
                                ActionRow(
                                    icon = icon,
                                    title = page.title,
                                    subtitle = summary,
                                    onClick = { selectedPage = page },
                                )
                            }
                        }
                    }
                }
            }
            if (!showPageOverview && ((activePage == null && matches(*appearanceKeys)) || activePage == SettingsPage.APPEARANCE)) {
            item {
                SettingsAccordionCard(
                    icon = MeoifyIcons.ColorLens,
                    title = "Appearance",
                    subtitle = appearanceSummary,
                    expanded = true,
                    standalone = true,
                    showHeader = activePage == null,
                    onToggle = { appearanceExpanded = !appearanceExpanded },
                ) {
                    SettingsSectionLabel("Theme & Colors")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ConnectedSettingItem(0, 4) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Theme",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val modes = ThemeMode.entries
                                    modes.forEachIndexed { index, mode ->
                                        val label = when (mode) {
                                            ThemeMode.SYSTEM -> "System"
                                            ThemeMode.DARK -> "Dark"
                                            ThemeMode.LIGHT -> "Light"
                                        }
                                        PillChip(
                                            label = label,
                                            selected = settings.themeMode == mode,
                                            shape = connectedHorizontalItemShape(
                                                index,
                                                modes.size,
                                                outer = 16.dp,
                                                inner = 6.dp,
                                            ),
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                            onClick = { app.container.settings.setThemeMode(mode) },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 9.dp),
                                        )
                                    }
                                }
                            }
                        }
                        ConnectedSettingItem(1, 4) {
                            ActionRow(
                                icon = MeoifyIcons.ColorLens,
                                title = "Theme Preset",
                                subtitle = "${settings.themePreset.label} · ${settings.themePreset.description}",
                                onClick = { showThemePresetDialog = true },
                            )
                        }
                        ConnectedSettingItem(2, 4) {
                            ToggleRow(
                                icon = MeoifyIcons.Album,
                                title = "Dynamic player colors",
                                subtitle = "Adapt app colors to the current album artwork",
                                checked = settings.useAlbumArtTheme,
                                onCheckedChange = { app.container.settings.setUseAlbumArtTheme(it) },
                            )
                        }
                        ConnectedSettingItem(3, 4) {
                            ToggleRow(
                                icon = MeoifyIcons.Contrast,
                                title = "Monochrome theme",
                                subtitle = "Use a clean grayscale palette across the app",
                                checked = settings.monochromeTheme,
                                onCheckedChange = { app.container.settings.setMonochromeTheme(it) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsSectionLabel("Display & Motion")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ConnectedSettingItem(0, 4) {
                            ToggleRow(
                                icon = MeoifyIcons.AutoAwesome,
                                title = "Use Smooth Corners",
                                subtitle = "Continuous corner curvature. May affect performance on low-end devices.",
                                checked = settings.smoothCorners,
                                onCheckedChange = { app.container.settings.setSmoothCorners(it) },
                            )
                        }
                        ConnectedSettingItem(1, 4) {
                            ActionRow(
                                icon = MeoifyIcons.BlurOn,
                                title = "Frosted Glass (Beta)",
                                subtitle = "Configure frosted glass and glassmorphism effects for player, nav bar, sheets, and lyrics",
                                onClick = { showBlurSettingsDialog = true },
                            )
                        }
                        ConnectedSettingItem(2, 4) {
                            ToggleRow(
                                icon = MeoifyIcons.Speed,
                                title = "High refresh rate",
                                subtitle = "Request the fastest refresh rate your display supports",
                                checked = settings.highRefreshRate,
                                onCheckedChange = { app.container.settings.setHighRefreshRate(it) },
                            )
                        }
                        ConnectedSettingItem(3, 4) {
                            ToggleRow(
                                icon = MeoifyIcons.DarkMode,
                                title = "Pure black",
                                subtitle = "True black surfaces for OLED screens",
                                checked = settings.pureBlack,
                                onCheckedChange = { app.container.settings.setPureBlack(it) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsSectionLabel("Interface & Feedback")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ConnectedSettingItem(0, 3) {
                            ToggleRow(
                                icon = MeoifyIcons.Vibration,
                                title = "Haptic feedback",
                                subtitle = "Play light feedback for gestures and controls",
                                checked = settings.hapticsEnabled,
                                onCheckedChange = { app.container.settings.setHapticsEnabled(it) },
                            )
                        }
                        ConnectedSettingItem(1, 3) {
                            ToggleRow(
                                icon = MeoifyIcons.GridView,
                                title = "Show Collage",
                                subtitle = "Display the shape collage in Recently played on Home",
                                checked = settings.showCollage,
                                onCheckedChange = { app.container.settings.setShowCollage(it) },
                            )
                        }
                        ConnectedSettingItem(2, 3) {
                            ActionRow(
                                icon = MeoifyIcons.Layers,
                                title = "Settings layout",
                                subtitle = "${settings.settingsLayoutMode.label} • Switch between a scrollable list or category pages",
                                onClick = { showSettingsLayoutSheet = true },
                            )
                        }
                    }
                }
            }
            }

            if (!showPageOverview && ((activePage == null && matches(*playbackKeys)) || activePage == SettingsPage.PLAYBACK)) {
            item {
                SettingsAccordionCard(
                    icon = MeoifyIcons.GraphicEq,
                    title = "Playback",
                    subtitle = playbackSummary,
                    expanded = true,
                    standalone = true,
                    showHeader = activePage == null,
                    onToggle = { playbackExpanded = !playbackExpanded },
                ) {
                    SettingsSectionLabel("Streaming & Quality")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ConnectedSettingItem(0, 2) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showQualitySheet = true }
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SettingsIconTile(icon = MeoifyIcons.HighQuality)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Audio quality",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "${settings.quality.title} • ${settings.quality.description}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    MeoifyIcons.KeyboardArrowRight,
                                    contentDescription = "Change audio quality",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        ConnectedSettingItem(1, 2) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { actions.openEqualizer() }
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SettingsIconTile(icon = MeoifyIcons.GraphicEq)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Spatial & EQ",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Dolby-inspired DSP Engine",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    MeoifyIcons.KeyboardArrowRight,
                                    contentDescription = "Open equalizer",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsSectionLabel("Audio & Behavior")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ConnectedSettingItem(0, 5) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SettingsIconTile(icon = MeoifyIcons.Tune)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Crossfade",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = if (crossfadeSeconds == 0) {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            },
                                        ) {
                                            Text(
                                                text = if (crossfadeSeconds == 0) "Off" else "$crossfadeSeconds s",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (crossfadeSeconds == 0) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Overlap the end of a song with the start of the next",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    val crossfadeFraction = (crossfadeDraft / 12f).coerceIn(0f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(36.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(22.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(crossfadeFraction.coerceAtLeast(if (crossfadeFraction > 0f) 0.06f else 0f))
                                                    .height(22.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.CenterEnd,
                                            ) {
                                                if (crossfadeFraction > 0.08f) {
                                                    Box(
                                                        modifier = Modifier
                                                            .padding(end = 6.dp)
                                                            .size(width = 4.dp, height = 10.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)),
                                                    )
                                                }
                                            }
                                        }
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
                                            colors = androidx.compose.material3.SliderDefaults.colors(
                                                thumbColor = Color.Transparent,
                                                activeTrackColor = Color.Transparent,
                                                inactiveTrackColor = Color.Transparent,
                                                activeTickColor = Color.Transparent,
                                                inactiveTickColor = Color.Transparent,
                                            ),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                        ConnectedSettingItem(1, 5) {
                            ToggleRow(
                                icon = MeoifyIcons.Timeline,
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
                        }
                        ConnectedSettingItem(2, 5) {
                            ToggleRow(
                                icon = MeoifyIcons.VolumeUp,
                                title = "Enable ReplayGain",
                                subtitle = "Normalize volume levels using ReplayGain metadata and loudness analysis",
                                checked = settings.volumeNormalization,
                                onCheckedChange = { app.container.settings.setVolumeNormalization(it) },
                            )
                        }
                        ConnectedSettingItem(3, 5) {
                            ToggleRow(
                                icon = MeoifyIcons.QueueMusic,
                                title = "Dynamic queue",
                                subtitle = "Get queue and radio updates based on your listening behaviour.",
                                checked = settings.dynamicQueue,
                                onCheckedChange = { app.container.settings.setDynamicQueue(it) },
                            )
                        }
                        ConnectedSettingItem(4, 5) {
                            ToggleRow(
                                icon = MeoifyIcons.Shuffle,
                                title = "Persistent shuffle",
                                subtitle = "Remember shuffle mode when restarting Meoify",
                                checked = settings.persistentShuffle,
                                onCheckedChange = { app.container.settings.setPersistentShuffle(it) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsSectionLabel("Lyrics")
                    val activeLyricsProvider = runCatching {
                        com.meoify.music.data.remote.LyricsProvider.valueOf(settings.lyricsProvider)
                    }.getOrDefault(com.meoify.music.data.remote.LyricsProvider.AUTO)
                    val lyricsItemCount = if (settings.translateLyrics) 6 else 4
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ConnectedSettingItem(0, lyricsItemCount) {
                            ActionRow(
                                icon = MeoifyIcons.Lyrics,
                                title = "Lyrics provider",
                                subtitle = "${activeLyricsProvider.label} • ${activeLyricsProvider.subtitle}",
                                onClick = { showLyricsProviderSheet = true },
                            )
                        }
                        ConnectedSettingItem(1, lyricsItemCount) {
                            ToggleRow(
                                icon = MeoifyIcons.Lyrics,
                                title = "Romanize lyrics",
                                subtitle = "Show non-Latin lyrics (Hindi, Tamil, Malayalam, Arabic, Korean, Japanese, Cyrillic, Greek) in Latin script",
                                checked = settings.romanizeLyrics,
                                onCheckedChange = { app.container.settings.setRomanizeLyrics(it) },
                            )
                        }
                        ConnectedSettingItem(2, lyricsItemCount) {
                            ToggleRow(
                                icon = MeoifyIcons.ViewAgenda,
                                title = "Center-aligned lyrics",
                                subtitle = "Center lyrics text on the full-screen Lyrics view",
                                checked = settings.centerAlignedLyrics,
                                onCheckedChange = { app.container.settings.setCenterAlignedLyrics(it) },
                            )
                        }
                        ConnectedSettingItem(3, lyricsItemCount) {
                            ToggleRow(
                                icon = MeoifyIcons.Public,
                                title = "Translate lyrics",
                                subtitle = "Translate visible lyrics with Google. Choose the provider and languages.",
                                checked = settings.translateLyrics,
                                onCheckedChange = { app.container.settings.setTranslateLyrics(it) },
                            )
                        }
                        if (settings.translateLyrics) {
                            val activeProvider = com.meoify.music.util.LyricTranslator.providerFromName(settings.translateProvider)
                            val activeLang = com.meoify.music.util.LyricTranslator.languageLabel(settings.translateLanguage)
                            ConnectedSettingItem(4, lyricsItemCount) {
                                ActionRow(
                                    icon = MeoifyIcons.CloudSync,
                                    title = "Translation provider",
                                    subtitle = "${activeProvider.label} • ${activeProvider.subtitle}",
                                    onClick = { showTranslateProviderSheet = true },
                                )
                            }
                            ConnectedSettingItem(5, lyricsItemCount) {
                                ActionRow(
                                    icon = MeoifyIcons.Tune,
                                    title = "Target language",
                                    subtitle = activeLang,
                                    onClick = { showTranslateLanguageSheet = true },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsSectionLabel("Devices & Background")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ConnectedSettingItem(0, 4) {
                            ToggleRow(
                                icon = MeoifyIcons.MusicNote,
                                title = "External playback",
                                subtitle = "Allow car Bluetooth & wired headsets to start playback",
                                checked = settings.allowExternalDevicesPlayback,
                                onCheckedChange = { app.container.settings.setAllowExternalDevicesPlayback(it) },
                            )
                        }
                        ConnectedSettingItem(1, 4) {
                            ToggleRow(
                                icon = MeoifyIcons.CloudSync,
                                title = "Connected devices",
                                subtitle = "Resume your active queue across car screens and smart speakers. When on, what you're playing may be visible on these shared screens.",
                                checked = settings.continueOnConnectedDevices,
                                onCheckedChange = { app.container.settings.setContinueOnConnectedDevices(it) },
                            )
                        }
                        ConnectedSettingItem(2, 4) {
                            ToggleRow(
                                icon = MeoifyIcons.PushPin,
                                title = "Pin media player",
                                subtitle = "Keep media player pinned in notifications and prevent background stop",
                                checked = settings.pinMediaPlayer,
                                onCheckedChange = { app.container.settings.setPinMediaPlayer(it) },
                            )
                        }
                        ConnectedSettingItem(3, 4) {
                            val powerManager = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                            val batteryOptimized = !powerManager.isIgnoringBatteryOptimizations(context.packageName)
                            ActionRow(
                                icon = MeoifyIcons.BatterySaver,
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
            }
            if (!showPageOverview && ((activePage == null && matches(*offlineKeys)) || activePage == SettingsPage.OFFLINE)) {
                item {
                    SettingsAccordionCard(
                        icon = MeoifyIcons.Download,
                        title = "Download & Offline",
                        subtitle = offlineSummary,
                        expanded = true,
                        standalone = true,
                        showHeader = activePage == null,
                        onToggle = { offlineExpanded = !offlineExpanded },
                    ) {
                        SettingsSectionLabel("Offline Storage")
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ConnectedSettingItem(0, 6) {
                                ToggleRow(
                                    icon = MeoifyIcons.FavoriteBorder,
                                    title = "Download liked songs",
                                    subtitle = "Save a song automatically when you like it",
                                    checked = downloadPrefs.autoDownloadOnLike,
                                    onCheckedChange = { app.container.downloadManager.setAutoDownloadOnLike(it) },
                                )
                            }
                            ConnectedSettingItem(1, 6) {
                                ToggleRow(
                                    icon = MeoifyIcons.History,
                                    title = "Recently played songs",
                                    subtitle = "We'll download up to 200 of your recently played songs.",
                                    checked = downloadPrefs.downloadRecentSongs,
                                    onCheckedChange = { enabled ->
                                        app.container.downloadManager.setDownloadRecentSongs(
                                            enabled = enabled,
                                            recentTracks = library.recent,
                                        )
                                    },
                                )
                            }
                            ConnectedSettingItem(2, 6) {
                                ToggleRow(
                                    icon = MeoifyIcons.Wifi,
                                    title = "Download over Wi-Fi only",
                                    subtitle = "Only download songs when connected to Wi-Fi",
                                    checked = downloadPrefs.wifiOnly,
                                    onCheckedChange = { app.container.downloadManager.setWifiOnly(it) },
                                )
                            }
                            ConnectedSettingItem(3, 6) {
                                ToggleRow(
                                    icon = MeoifyIcons.Folder,
                                    title = "Show device files",
                                    subtitle = "Show all audio files on your device",
                                    checked = downloadPrefs.showDeviceFiles,
                                    onCheckedChange = { app.container.downloadManager.setShowDeviceFiles(it) },
                                )
                            }
                            ConnectedSettingItem(4, 6) {
                                val dlQualityLabel = when (downloadPrefs.downloadQuality) {
                                    AudioQuality.LOW -> "Low"
                                    AudioQuality.NORMAL -> "Medium"
                                    AudioQuality.HIGH -> "High"
                                    AudioQuality.ALWAYS_HIGH -> "High"
                                }
                                ActionRow(
                                    icon = MeoifyIcons.HighQuality,
                                    title = "Audio quality",
                                    subtitle = "$dlQualityLabel • Quality for downloaded songs",
                                    onClick = { showDownloadQualitySheet = true },
                                )
                            }
                            ConnectedSettingItem(5, 6) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SettingsIconTile(icon = MeoifyIcons.Download)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                "Offline storage limit",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = if (downloadPrefs.maxOfflineMiB == 0) {
                                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                                } else {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                },
                                            ) {
                                                Text(
                                                    text = if (downloadPrefs.maxOfflineMiB == 0) {
                                                        "Unlimited"
                                                    } else {
                                                        "${downloadPrefs.maxOfflineMiB} MiB"
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (downloadPrefs.maxOfflineMiB == 0) {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    } else {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    },
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            "${formatDownloadBytes(offlineBytes)} saved offline",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        val offlineFraction = (offlineLimitDraft / 4096f).coerceIn(0f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(36.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(22.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(offlineFraction.coerceAtLeast(if (offlineFraction > 0f) 0.06f else 0f))
                                                        .height(22.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary),
                                                    contentAlignment = Alignment.CenterEnd,
                                                ) {
                                                    if (offlineFraction > 0.08f) {
                                                        Box(
                                                            modifier = Modifier
                                                                .padding(end = 6.dp)
                                                                .size(width = 4.dp, height = 10.dp)
                                                                .clip(CircleShape)
                                                                .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)),
                                                        )
                                                    }
                                                }
                                            }
                                            Slider(
                                                value = offlineLimitDraft,
                                                onValueChange = { offlineLimitDraft = it },
                                                onValueChangeFinished = {
                                                    app.container.downloadManager.setMaxOfflineMiB(offlineLimitDraft.toInt())
                                                },
                                                valueRange = 0f..4096f,
                                                steps = 15,
                                                colors = androidx.compose.material3.SliderDefaults.colors(
                                                    thumbColor = Color.Transparent,
                                                    activeTrackColor = Color.Transparent,
                                                    inactiveTrackColor = Color.Transparent,
                                                    activeTickColor = Color.Transparent,
                                                    inactiveTickColor = Color.Transparent,
                                                ),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        SettingsSectionLabel("Library & Queue")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Surface(
                                onClick = actions.openDownloads,
                                shape = connectedHorizontalItemShape(0, 2, outer = 20.dp, inner = 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = MeoifyIcons.Download,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Downloads",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "${downloads.size} • ${formatDownloadBytes(offlineBytes)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            Surface(
                                onClick = actions.openDownloadQueue,
                                shape = connectedHorizontalItemShape(1, 2, outer = 20.dp, inner = 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = MeoifyIcons.QueueMusic,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Queue",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (activeDownloadCount > 0) "$activeDownloadCount active" else "Idle",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!showPageOverview && ((activePage == null && syncMatches) || (activePage == SettingsPage.SYNC && settings.ytCookies != null))) {
                item {
                    SettingsAccordionCard(
                        icon = MeoifyIcons.CloudSync,
                        title = "Data & Sync",
                        subtitle = syncSummary,
                        expanded = true,
                        standalone = true,
                        showHeader = activePage == null,
                        onToggle = { syncExpanded = !syncExpanded },
                    ) {
                        SettingsSectionLabel("YouTube Music")
                        SettingsInnerCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            ToggleRow(
                                icon = MeoifyIcons.CloudSync,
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
            if (!showPageOverview && ((activePage == null && matches(*libraryKeys)) || activePage == SettingsPage.LIBRARY)) {
                item {
                    SettingsAccordionCard(
                        icon = MeoifyIcons.AutoAwesome,
                        title = "Library",
                        subtitle = librarySummary,
                        expanded = true,
                        standalone = true,
                        showHeader = activePage == null,
                        onToggle = { libraryExpanded = !libraryExpanded },
                    ) {
                        SettingsSectionLabel("History & Cleanup")
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ConnectedSettingItem(0, 2) {
                                ActionRow(
                                    icon = MeoifyIcons.SearchOff,
                                    title = "Clear recent searches",
                                    subtitle = "Remove saved search terms from your device",
                                    onClick = actions.clearRecentSearches,
                                )
                            }
                            ConnectedSettingItem(1, 2) {
                                ActionRow(
                                    icon = MeoifyIcons.DeleteSweep,
                                    title = "Clear listening history",
                                    subtitle = "Remove on-device play history used for recents and stats",
                                    onClick = actions.clearRecent,
                                )
                            }
                        }
                    }
                }
            }

            if (!showPageOverview && ((activePage == null && matches(*backupKeys)) || activePage == SettingsPage.BACKUP)) {
                item {
                    SettingsAccordionCard(
                        icon = MeoifyIcons.Backup,
                        title = "Backup & restore",
                        subtitle = backupSummary,
                        expanded = true,
                        standalone = true,
                        showHeader = activePage == null,
                        onToggle = { backupExpanded = !backupExpanded },
                    ) {
                        SettingsSectionLabel("Manual")
                        Text(
                            text = "For Local profile only. YouTube Music data syncs with your account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Surface(
                                onClick = { backupLauncher.launch(backupManager.suggestedFileName()) },
                                shape = connectedHorizontalItemShape(0, 2, outer = 20.dp, inner = 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = MeoifyIcons.Backup,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Backup",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "Export JSON",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Surface(
                                onClick = { restoreLauncher.launch("application/json") },
                                shape = connectedHorizontalItemShape(1, 2, outer = 20.dp, inner = 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = MeoifyIcons.Restore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Restore",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "Import JSON",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        SettingsSectionLabel("Automatic")
                        val autoBackupRowCount = if (settings.localAutoBackup) 2 else 1
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                shape = connectedVerticalItemShape(0, autoBackupRowCount, outer = 20.dp, inner = 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                    ToggleRow(
                                        icon = MeoifyIcons.Backup,
                                        title = "Auto backup",
                                        subtitle = if (settings.localLastBackupAt > 0L) {
                                            val fmt = java.text.SimpleDateFormat("MMM d, h:mm a", java.util.Locale.getDefault())
                                            "Last backup: ${fmt.format(java.util.Date(settings.localLastBackupAt))}"
                                        } else {
                                            "Automatically save JSON to Downloads/Meoify"
                                        },
                                        checked = settings.localAutoBackup,
                                        onCheckedChange = { enabled ->
                                            app.container.settings.setLocalAutoBackup(enabled)
                                            actions.showSnackbar(
                                                if (enabled) {
                                                    "Auto backup scheduled for 9:00 AM"
                                                } else {
                                                    "Auto backup turned off"
                                                },
                                            )
                                        },
                                    )
                                }
                            }
                            if (settings.localAutoBackup) {
                                Surface(
                                    shape = connectedVerticalItemShape(1, autoBackupRowCount, outer = 20.dp, inner = 6.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                                        ActionRow(
                                            icon = MeoifyIcons.Schedule,
                                            title = "Schedule",
                                            subtitle = "${settings.localBackupFrequency.label} • Runs automatically when you open the app",
                                            onClick = { showScheduleSheet = true },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!showPageOverview && ((activePage == null && matches(*aboutKeys, *developerKeys)) || activePage == SettingsPage.ABOUT)) {
                item {
                    SettingsAccordionCard(
                        icon = MeoifyIcons.Badge,
                        title = "About",
                        subtitle = aboutSummary,
                        expanded = true,
                        standalone = true,
                        showHeader = activePage == null,
                        onToggle = { aboutExpanded = !aboutExpanded },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                shape = connectedVerticalItemShape(0, 2, outer = 20.dp, inner = 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                                                    MeoifyIcons.Badge,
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
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Purr-fectly tuned: Spotify’s flow, YouTube’s catalog, and Material 3 design.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            ConnectedSettingItem(1, 2) {
                                ActionRow(
                                    icon = MeoifyIcons.Code,
                                    title = "Source Code",
                                    subtitle = "github.com/${DeveloperInfo.HANDLE}/Meoify",
                                    onClick = { context.openUrl(DeveloperInfo.REPO_URL) },
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        SettingsSectionLabel("Updates")
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ConnectedSettingItem(0, 3) {
                                ActionRow(
                                    icon = MeoifyIcons.Tune,
                                    title = "Update channel",
                                    subtitle = if (settings.includePrereleases) {
                                        "Pre-releases • Includes nightly and pre-release builds"
                                    } else {
                                        "Latest • Stable releases only"
                                    },
                                    onClick = { showUpdateChannelSheet = true },
                                )
                            }
                            ConnectedSettingItem(1, 3) {
                                ActionRow(
                                    icon = MeoifyIcons.Refresh,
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
                                            val latest = UpdateChecker.latest(
                                                includePrereleases = settings.includePrereleases,
                                            )
                                            checkingUpdate = false
                                            when {
                                                latest == null -> actions.showSnackbar(
                                                    "Couldn't check for updates — try again later",
                                                )
                                                UpdateChecker.shouldOfferUpdate(
                                                    release = latest,
                                                    installedVersion = versionName,
                                                    isInstalledPrerelease = BuildConfig.IS_PRERELEASE,
                                                    installedSha = BuildConfig.BUILD_SHA,
                                                    includePrereleases = settings.includePrereleases,
                                                ) -> updateRelease = latest
                                                else -> actions.showSnackbar("Meoify is up to date ($versionName)")
                                            }
                                        }
                                    },
                                )
                            }
                            ConnectedSettingItem(2, 3) {
                                ActionRow(
                                    icon = MeoifyIcons.History,
                                    title = "Recent updates",
                                    subtitle = if (settings.includePrereleases) {
                                        "Last 5 releases including pre-releases"
                                    } else {
                                        "Changelogs for the last 5 releases"
                                    },
                                    onClick = { showChangelog = true },
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        SettingsSectionLabel("Support")
                        SettingsInnerCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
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
                                    context.showTimedToast(DeveloperInfo.UPI_ID)
                                },
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Behind the Code",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                        )
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                DeveloperCard(onOpen = { url -> context.openUrl(url) })
                            }
                        }
                    }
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
            icon = { Icon(MeoifyIcons.Refresh, contentDescription = null) },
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
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        updateRelease = null
                        context.openUrl(pendingUpdate.apkUrl ?: pendingUpdate.url)
                    },
                    shape = RoundedCornerShape(50),
                ) { Text("Download") }
            },
            dismissButton = {
                FilledTonalButton(
                    onClick = { updateRelease = null },
                    shape = RoundedCornerShape(50),
                ) { Text("Later") }
            },
        )
    }

    if (showChangelog) {
        ChangelogSheet(onDismiss = { showChangelog = false })
    }

    if (showLyricsProviderSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLyricsProviderSheet = false },
            sheetState = sheetState,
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
                    text = "Lyrics provider",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Choose where synced lyrics are loaded from",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val providers = com.meoify.music.data.remote.LyricsProvider.entries
                providers.forEachIndexed { idx, provider ->
                    val selected = settings.lyricsProvider == provider.name
                    Surface(
                        onClick = {
                            app.container.settings.setLyricsProvider(provider.name)
                            showLyricsProviderSheet = false
                        },
                        shape = connectedVerticalItemShape(idx, providers.size, outer = 20.dp, inner = 6.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = provider.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = provider.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            RadioButton(
                                selected = selected,
                                onClick = null,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTranslateProviderSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showTranslateProviderSheet = false },
            sheetState = sheetState,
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
                    text = "Translation provider",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Choose which service translates visible lyrics",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val providers = com.meoify.music.util.LyricTranslator.Provider.entries
                providers.forEachIndexed { idx, provider ->
                    val selected = settings.translateProvider == provider.name
                    Surface(
                        onClick = {
                            app.container.settings.setTranslateProvider(provider.name)
                            showTranslateProviderSheet = false
                        },
                        shape = connectedVerticalItemShape(idx, providers.size, outer = 20.dp, inner = 6.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = provider.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = provider.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            RadioButton(
                                selected = selected,
                                onClick = null,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTranslateLanguageSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showTranslateLanguageSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column {
                    Text(
                        text = "Target language",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Translate visible lyrics into",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val languages = com.meoify.music.util.LyricTranslator.supportedLanguages
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    languages.forEachIndexed { idx, lang ->
                        val selected = settings.translateLanguage.equals(lang.code, ignoreCase = true)
                        Surface(
                            onClick = {
                                app.container.settings.setTranslateLanguage(lang.code)
                                showTranslateLanguageSheet = false
                            },
                            shape = connectedVerticalItemShape(idx, languages.size, outer = 20.dp, inner = 6.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${lang.label} (${lang.code.uppercase()})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                RadioButton(
                                    selected = selected,
                                    onClick = null,
                                )
                            }
                        }
                    }
                }
            }
        }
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

    if (showDownloadQualitySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDownloadQualitySheet = false },
            sheetState = sheetState,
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
                    text = "Download audio quality",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Choose audio quality for downloaded songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val options = listOf(
                    Triple(AudioQuality.LOW, "Low", "48 kbps • Smallest file size"),
                    Triple(AudioQuality.NORMAL, "Medium", "128 kbps • Balanced size and clarity"),
                    Triple(AudioQuality.HIGH, "High", "256 kbps • Best clarity, larger files"),
                )
                options.forEachIndexed { idx, (quality, title, subtitle) ->
                    val selected = downloadPrefs.downloadQuality == quality ||
                        (downloadPrefs.downloadQuality == AudioQuality.ALWAYS_HIGH && quality == AudioQuality.HIGH)
                    Surface(
                        onClick = {
                            app.container.downloadManager.setDownloadQuality(quality)
                            showDownloadQualitySheet = false
                        },
                        shape = connectedVerticalItemShape(idx, options.size, outer = 20.dp, inner = 6.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            RadioButton(
                                selected = selected,
                                onClick = null,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showScheduleSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showScheduleSheet = false },
            sheetState = sheetState,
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
                    text = "Backup schedule",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Runs automatically once per selected period when you open the app",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val freqs = BackupFrequency.entries.filterNot { it == BackupFrequency.NEVER }
                freqs.forEachIndexed { idx, freq ->
                    val selected = settings.localBackupFrequency == freq
                    val desc = when (freq) {
                        BackupFrequency.DAILY -> "Once every day around 9:00 AM"
                        BackupFrequency.WEEKLY -> "Once every week around 9:00 AM"
                        BackupFrequency.MONTHLY -> "Once every month around 9:00 AM"
                        BackupFrequency.NEVER -> ""
                    }
                    Surface(
                        onClick = {
                            app.container.settings.setLocalBackupFrequency(freq)
                            showScheduleSheet = false
                        },
                        shape = connectedVerticalItemShape(idx, freqs.size, outer = 20.dp, inner = 6.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = freq.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            RadioButton(
                                selected = selected,
                                onClick = null,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showUpdateChannelSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showUpdateChannelSheet = false },
            sheetState = sheetState,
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
                    text = "Update channel",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Choose which releases appear in updates and Recent updates",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val channelOptions = listOf(
                    Triple(false, "Latest", "Stable releases only (recommended)"),
                    Triple(true, "Pre-releases", "Includes nightly and early test builds"),
                )
                channelOptions.forEachIndexed { idx, (includePre, title, desc) ->
                    val selected = settings.includePrereleases == includePre
                    Surface(
                        onClick = {
                            app.container.settings.setIncludePrereleases(includePre)
                            showUpdateChannelSheet = false
                        },
                        shape = connectedVerticalItemShape(idx, channelOptions.size, outer = 20.dp, inner = 6.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            RadioButton(
                                selected = selected,
                                onClick = null,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettingsLayoutSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsLayoutSheet = false },
            sheetState = sheetState,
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
                    text = "Settings layout",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Choose how settings are organized",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val layoutOptions = listOf(
                    Triple(SettingsLayoutMode.LIST, "List", "All settings sections in a single scrollable list"),
                    Triple(SettingsLayoutMode.PAGE, "Page", "Category overview that opens each section as a page"),
                )
                layoutOptions.forEachIndexed { idx, (mode, title, subtitle) ->
                    val selected = settings.settingsLayoutMode == mode
                    Surface(
                        onClick = {
                            app.container.settings.setSettingsLayoutMode(mode)
                            if (mode == SettingsLayoutMode.LIST) {
                                selectedPage = null
                            }
                            showSettingsLayoutSheet = false
                        },
                        shape = connectedVerticalItemShape(idx, layoutOptions.size, outer = 20.dp, inner = 6.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            RadioButton(
                                selected = selected,
                                onClick = null,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProfileSheet) {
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
        com.meoify.music.ui.screens.home.UserProfilePopupSheet(
            name = displayName,
            subtitle = subtitle,
            avatarUrl = account?.avatarUrl ?: settings.localAvatarPath?.let { File(it) },
            initials = account?.initials ?: settings.localProfileName?.trim()?.take(1)?.uppercase(),
            signedIn = signedIn,
            connectedServices = buildList {
                if (signedIn) add("YouTube Music")
            },
            likedCount = if (signedIn && ytLibrary.likedCount > 0) ytLibrary.likedCount else library.liked.size,
            playlistCount = if (signedIn && ytLibrary.playlists.isNotEmpty()) ytLibrary.playlists.size else library.playlists.size,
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
                        app.container.settings.logoutYouTube()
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
                FilledTonalButton(
                    onClick = { restoreUri = null },
                    shape = RoundedCornerShape(50),
                ) { Text("Cancel") }
            },
        )
    }

    if (showBlurSettingsDialog) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showBlurSettingsDialog = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Frosted Glass (Beta)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Glassmorphism and frosted blur effects across Meoify",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                val allFrostedOn = settings.blurPlayerBackground &&
                    settings.blurPlayerExpansion &&
                    settings.blurLyricsScreen &&
                    settings.blurMiniPlayer &&
                    settings.blurNavBar &&
                    settings.blurSheetsAndDialogs &&
                    settings.blurSearchBar &&
                    settings.blurFilterPills &&
                    settings.blurCards &&
                    settings.blurPlayerControls &&
                    settings.blurHeaders &&
                    settings.blurDetailHero
                Surface(
                    onClick = { app.container.settings.setAllFrostedGlass(!allFrostedOn) },
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = androidx.compose.foundation.BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = MeoifyIcons.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable all",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "Turn on every frosted glass effect at once",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                        Switch(
                            checked = allFrostedOn,
                            onCheckedChange = { app.container.settings.setAllFrostedGlass(it) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ConnectedSettingItem(0, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.Album,
                            title = "Now Playing Background",
                            subtitle = "Blurred album art behind the player controls.",
                            checked = settings.blurPlayerBackground,
                            onCheckedChange = { app.container.settings.setBlurPlayerBackground(it) },
                        )
                    }
                    ConnectedSettingItem(1, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.OpenInFull,
                            title = "Player Expansion",
                            subtitle = "Progressive blur over app content when opening the player.",
                            checked = settings.blurPlayerExpansion,
                            onCheckedChange = { app.container.settings.setBlurPlayerExpansion(it) },
                        )
                    }
                    ConnectedSettingItem(2, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.Lyrics,
                            title = "Lyrics Screen",
                            subtitle = "Album art blur background on the lyrics screen.",
                            checked = settings.blurLyricsScreen,
                            onCheckedChange = { app.container.settings.setBlurLyricsScreen(it) },
                        )
                    }
                    ConnectedSettingItem(3, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.MusicNote,
                            title = "Mini Player",
                            subtitle = "Frosted album art blur behind the floating mini player.",
                            checked = settings.blurMiniPlayer,
                            onCheckedChange = { app.container.settings.setBlurMiniPlayer(it) },
                        )
                    }
                    ConnectedSettingItem(4, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.BlurOn,
                            title = "Navigation Bar",
                            subtitle = "Frosted translucent glass effect on the bottom navigation bar.",
                            checked = settings.blurNavBar,
                            onCheckedChange = { app.container.settings.setBlurNavBar(it) },
                        )
                    }
                    ConnectedSettingItem(5, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.Layers,
                            title = "Sheets & Popups",
                            subtitle = "Blur background content when track menus or sheets open.",
                            checked = settings.blurSheetsAndDialogs,
                            onCheckedChange = { app.container.settings.setBlurSheetsAndDialogs(it) },
                        )
                    }
                    ConnectedSettingItem(6, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.Search,
                            title = "Search Bar",
                            subtitle = "Frosted glass finish on the search bar and action buttons.",
                            checked = settings.blurSearchBar,
                            onCheckedChange = { app.container.settings.setBlurSearchBar(it) },
                        )
                    }
                    ConnectedSettingItem(7, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.Tune,
                            title = "Filter Pills",
                            subtitle = "Translucent frosted glass border on filter chips across the app.",
                            checked = settings.blurFilterPills,
                            onCheckedChange = { app.container.settings.setBlurFilterPills(it) },
                        )
                    }
                    ConnectedSettingItem(8, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.ViewAgenda,
                            title = "Cards & Lists",
                            subtitle = "Frosted translucent glass surface on track and playlist cards.",
                            checked = settings.blurCards,
                            onCheckedChange = { app.container.settings.setBlurCards(it) },
                        )
                    }
                    ConnectedSettingItem(9, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.GraphicEq,
                            title = "Now Playing Controls",
                            subtitle = "Frosted glass rim and tint on playback control buttons.",
                            checked = settings.blurPlayerControls,
                            onCheckedChange = { app.container.settings.setBlurPlayerControls(it) },
                        )
                    }
                    ConnectedSettingItem(10, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.GridView,
                            title = "Headers & Toolbars",
                            subtitle = "Translucent frosted glass tint on top headers and bars.",
                            checked = settings.blurHeaders,
                            onCheckedChange = { app.container.settings.setBlurHeaders(it) },
                        )
                    }
                    ConnectedSettingItem(11, 12) {
                        ToggleRow(
                            icon = MeoifyIcons.QueueMusic,
                            title = "Playlist & Detail Hero",
                            subtitle = "Frosted glass chips and actions on playlist and album pages.",
                            checked = settings.blurDetailHero,
                            onCheckedChange = { app.container.settings.setBlurDetailHero(it) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Glass Intensity",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "${settings.blurIntensity} dp",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Slider(
                            value = settings.blurIntensity.toFloat(),
                            onValueChange = { app.container.settings.setBlurIntensity(it.toInt()) },
                            valueRange = 12f..60f,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            app.container.settings.setAllFrostedGlass(false)
                            app.container.settings.setBlurIntensity(36)
                        },
                        shape = connectedHorizontalItemShape(0, 2, outer = 22.dp, inner = 6.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Reset", fontWeight = FontWeight.SemiBold) }
                    Button(
                        onClick = { showBlurSettingsDialog = false },
                        shape = connectedHorizontalItemShape(1, 2, outer = 22.dp, inner = 6.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Done", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    if (showThemePresetDialog) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showThemePresetDialog = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Theme Preset",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Choose a color palette for Meoify",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val presets = ThemePreset.entries
                    presets.forEachIndexed { idx, preset ->
                        val selected = settings.themePreset == preset
                        Surface(
                            onClick = {
                                app.container.settings.setThemePreset(preset)
                                showThemePresetDialog = false
                            },
                            shape = connectedVerticalItemShape(idx, presets.size, outer = 20.dp, inner = 6.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(
                                            preset.seedArgb?.let { Color(it.toInt()) }
                                                ?: MaterialTheme.colorScheme.primary,
                                        ),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                    Text(
                                        text = preset.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                if (selected) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(26.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = MeoifyIcons.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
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
                                imageVector = if (signedIn) MeoifyIcons.Verified else MeoifyIcons.Person,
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
                        Icon(MeoifyIcons.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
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
                            MeoifyIcons.Logout,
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
                        Icon(MeoifyIcons.Login, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign in")
                    }
                    Button(
                        onClick = onEditLocal,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(MeoifyIcons.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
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
                imageVector = if (active) MeoifyIcons.Verified else MeoifyIcons.Person,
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
            brandColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            onClick = { onOpen(DeveloperInfo.GITHUB_URL) },
        )
        SocialRow(
            label = "Telegram",
            value = DeveloperInfo.TELEGRAM_LABEL,
            icon = ImageVector.vectorResource(R.drawable.ic_telegram),
            brandColor = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
            onClick = { onOpen(DeveloperInfo.TELEGRAM_URL) },
        )
        SocialRow(
            label = "Buy me a chai",
            value = "buymeachaii.pages.dev",
            icon = MeoifyIcons.LocalCafe,
            brandColor = MaterialTheme.colorScheme.tertiaryContainer,
            iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
            onClick = { onOpen("https://buymeachaii.pages.dev") },
        )
    }
}

@Composable
private fun SocialRow(
    label: String,
    value: String,
    icon: ImageVector,
    brandColor: Color,
    iconTint: Color = Color.White,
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
                tint = iconTint,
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
            MeoifyIcons.ArrowOutward,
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
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = MeoifyIcons.VolunteerActivism,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp),
                    )
                }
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
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(
                onClick = onDonate,
                modifier = Modifier.weight(1f),
                shape = connectedHorizontalItemShape(0, 2, outer = 20.dp, inner = 6.dp),
            ) {
                Icon(MeoifyIcons.CurrencyRupee, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Donate with UPI")
            }
            FilledTonalButton(
                onClick = onCopy,
                shape = connectedHorizontalItemShape(1, 2, outer = 20.dp, inner = 6.dp),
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
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}

@Composable
private fun ConnectedSettingItem(
    index: Int,
    count: Int,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = connectedVerticalItemShape(index, count, outer = 20.dp, inner = 6.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsInnerCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}

@Composable
private fun SettingsSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 6.dp),
    )
}

@Composable
private fun SettingsListRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsIconTile(icon = icon, prominent = true)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = MeoifyIcons.KeyboardArrowRight,
                        contentDescription = "Open $title",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/** A Wrapped-style card whose header expands into its controls. */
@Composable
private fun SettingsAccordionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    standalone: Boolean = false,
    showHeader: Boolean = true,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (standalone) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (showHeader) 10.dp else 4.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showHeader) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsIconTile(icon = icon, prominent = true)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            content()
        }
        return
    }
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
                        imageVector = MeoifyIcons.KeyboardArrowDown,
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
    val paletteIndex = kotlin.math.abs(icon.name.hashCode()) % 4
    val (dynamicContainer, dynamicTint) = when (paletteIndex) {
        0 -> colors.primaryContainer to colors.onPrimaryContainer
        1 -> colors.secondaryContainer to colors.onSecondaryContainer
        2 -> colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.primary.copy(alpha = 0.14f) to colors.primary
    }
    val container = when {
        !enabled -> colors.surfaceContainerHigh
        prominent -> colors.primary
        else -> dynamicContainer
    }
    val tint = when {
        !enabled -> colors.onSurfaceVariant.copy(alpha = 0.4f)
        prominent -> colors.onPrimary
        else -> dynamicTint
    }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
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
                        MeoifyIcons.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        } else {
            Icon(
                MeoifyIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}




