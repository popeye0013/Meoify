package com.meoify.music.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meoify.music.BuildConfig
import com.meoify.music.data.UpdateChecker
import com.meoify.music.util.openUrl

/**
 * Bottom sheet listing the changelogs of the 5 most recent releases. It fetches
 * the history on first composition so every caller (update prompt and Settings)
 * shares the same behaviour. Each entry can download its own APK.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangelogSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val settings = com.meoify.music.ui.navigation.LocalSettings.current
    val installedVersion = BuildConfig.VERSION_NAME
    var releases by remember { mutableStateOf<List<UpdateChecker.Release>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(settings.includePrereleases) {
        loading = true
        val remote = UpdateChecker.history(includePrereleases = settings.includePrereleases)
        val combined = if (remote.any { it.version == "3.8.2" }) {
            remote
        } else {
            listOf(LOCAL_3_8_2_RELEASE) + remote
        }
        releases = combined.take(5)
        loading = false
    }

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
                .padding(horizontal = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    MeoifyIcons.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Recent updates",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    val latestVersion = releases.firstOrNull()?.version
                    Text(
                        text = if (latestVersion == null) {
                            "Installed: $installedVersion"
                        } else {
                            "Installed: $installedVersion  •  Latest: $latestVersion"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            when {
                loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveLoadingIndicator()
                }

                releases.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Release history isn't available right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(releases, key = { it.version }) { release ->
                        ChangelogEntry(
                            release = release,
                            isInstalled = release.version == installedVersion,
                            isLatest = release.version == releases.firstOrNull()?.version,
                            onDownload = { context.openUrl(release.apkUrl ?: release.url) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangelogEntry(
    release: UpdateChecker.Release,
    isInstalled: Boolean,
    isLatest: Boolean,
    onDownload: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isInstalled) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            )
            .then(
                if (isInstalled) {
                    Modifier.border(
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        RoundedCornerShape(16.dp),
                    )
                } else {
                    Modifier
                }
            )
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Meoify ${release.version}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            val date = release.published?.take(10)
            if (!date.isNullOrBlank()) {
                Text(
                    text = date,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (isInstalled || isLatest || release.isPrerelease) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isInstalled) {
                    VersionBadge(text = "Installed", filled = true)
                }
                if (release.isPrerelease) {
                    VersionBadge(text = "Pre-release", filled = false)
                } else if (isLatest) {
                    VersionBadge(text = "Latest", filled = false)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (release.notes.isEmpty()) {
            Text(
                text = "No changelog for this release.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            release.notes.forEach { note ->
                Text(
                    text = "•  $note",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }

        TextButton(
            onClick = onDownload,
            modifier = Modifier.padding(top = 2.dp),
        ) {
            Text("Download this version")
        }
    }
}

@Composable
private fun VersionBadge(text: String, filled: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = if (filled) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.primary
        },
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (filled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
            )
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

private val LOCAL_3_8_2_RELEASE = UpdateChecker.Release(
    version = "3.8.2",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.8.2",
    notes = listOf(
        "✨ Smooth navigation & animations: Added smooth horizontal slide transitions for Home pills, Playlists, Search, Settings, and sub-settings, plus smoother Mini Player ↔ Now Playing, Lyrics open/close transitions, and an animated Time listened card in Stats.",
        "🎨 Rounded icons & Chips: Updated app, Settings, Preferences, and Audio Output icons to rounded designs; redesigned filter pills across Home, Stats, Library, and Search into clean outline-free Chips; and redesigned the Library Sort pill.",
        "🧊 Frosted Glass & Monochrome theme: Renamed Liquid glass to Frosted Glass (Beta) with glassmorphism styling, a highlighted Enable all toggle, and 3 new toggles (Now Playing Controls, Headers & Toolbars, and Playlist & Detail Hero); and added a Monochrome theme toggle in Appearance.",
        "🎵 Now Playing controls: Added a Material 3 Expressive playback bar with a large dynamic-color Play/Pause pill flanked by round Previous and Next buttons.",
        "🎙️ Podcasts support: Added Podcasts across Home, Search, and Library; fixed empty podcast lists, missing episode artwork, and saving podcasts directly to the Podcasts pill; and updated podcast pages to show the PODCAST badge and Add to podcast option.",
        "📂 Search, Library & Offline: Genre and mood pills in Search now open full pages of matching playlists; added a Local folders & scan sheet with Scan now, Show all, and per-folder toggles in Device files; and fixed downloaded Playlists appearing in offline mode.",
    ),
)

private val LOCAL_3_8_1_RELEASE = UpdateChecker.Release(
    version = "3.8.1",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.8.1",
    notes = listOf(
        "Library fix: Fixed Liked Songs not appearing under the All pill when using a local profile.",
        "Playlist labels: Renamed YouTube Music to Meoify in auto-generated playlist names and creator labels.",
        "Liquid glass (Beta): Added Search Bar, Filter Pills, and Cards & Lists toggles.",
        "Now Playing: Shuffle and Repeat buttons now highlight only their icons with the dynamic color when active instead of coloring the whole button.",
        "Support: Updated the UPI donation ID to paytmqr9whlurzpmu@paytm.",
    ),
)

private val LOCAL_3_8_0_RELEASE = UpdateChecker.Release(
    version = "3.8.0",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.8.0",
    notes = listOf(
        "Search upgrades: Added All as the default search pill to show Tracks, Albums, Artists, Playlists, and Profiles together; added Community playlists, Featured playlists, and Profiles pills; replaced Podcasts with Community under Browse; and matched the scrollable search pill design to the Home screen.",
        "Library & Home improvements: Added All as the default Library pill showing your sorted Playlists and Albums together, renamed Songs to Tracks in Search and Library, and updated Home's Pop pill to open a page of Pop playlists.",
        "Playlist saving & sync fixes: Added a Bookmark save icon on external playlists, renamed Save to playlist to Add to playlist in the 3-dot menu, fixed saving playlists so all songs are added to your YouTube Music library, fixed missing songs in signed-in YouTube Music playlists, and synced the playlist Shuffle button with Now Playing's shuffle toggle.",
        "Settings & theme defaults: Made Page the default Settings layout with your Profile card at the top, removed duplicate section headers inside Settings sub-pages, renamed Downloads to Download & Offline and Data & sync to Data & Sync, set System as the default app theme, and added a Pin media player toggle in Playback to keep media controls pinned in notifications.",
        "Playback, imports & navigation: Kept Dynamic queue playing continuously without duplicates, added background playlist import progress with notifications, fixed playback compatibility on older Bluetooth speakers, and removed cross-fade animations across screen transitions, the mini player title, and the player/lyrics toggle.",
    ),
)

private val LOCAL_3_7_12_RELEASE = UpdateChecker.Release(
    version = "3.7.12",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.7.12",
    notes = listOf(
        "Library upgrades: Added Artists, Podcasts, and Device files pills; fixed the Albums pill to show your saved YouTube Music albums; enabled Sort, Refresh, and List/Grid controls across all pills; and updated subtitles to show Playlist / Mix • Username • N tracks and Auto playlist under Liked Music.",
        "Downloads & offline controls: Added Audio quality (Low, Medium, High), Recently played songs (auto-downloads up to 200 recent tracks), Download over Wi-Fi only, and Show device files options under Downloads settings.",
        "Playback & Now Playing improvements: Added Dynamic queue, External playback, and Connected devices toggles; made Shuffle and Repeat survive app restarts; added smooth artwork swipes for next/previous tracks; fixed Play next in the Now Playing 3-dot menu; kept the artwork steady while lyrics update; and pinned the media notification & lock screen controls while music is playing.",
        "Settings, Home & backups: Added a Settings layout bottom sheet (List / Page), added Podcasts and Relax pills to Home, updated auto-backups to run once per selected period when opening the app, and added a smooth scale-and-fade transition when opening and closing playlists.",
    ),
)

private val LOCAL_3_7_11_RELEASE = UpdateChecker.Release(
    version = "3.7.11",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.7.11",
    notes = listOf(
        "Redesigned Profile & Preferences: Updated the Profile bottom sheet with connected metrics, Edit profile, Refresh, and Sign in / Sign out actions, removed the hardcoded @xkxexe handle on Local profiles, and added cleaner descriptions for MeoJam (Beta), Spatial & EQ (Dolby-inspired DSP Engine), Offline mode, and Settings.",
        "Organized Settings list: Divided Appearance, Playback, Downloads, Data & sync, Library, and Backup & restore with clear sub-section titles, renamed Offline to Downloads and Sync to Data & sync, and renamed backup Frequency to Schedule (Daily, Weekly, Monthly).",
        "About & Support updates: Moved UPI Support (popeye0013@nyes) into About, added a Buy me a chai link under Behind the Code, and updated the GitHub and Telegram icons to follow dynamic theme colors.",
        "MeoJam (Beta) UI polish: Added connected button groups to the MeoJam header, room code actions, quick replies, and Host card.",
    ),
)

private val LOCAL_3_7_10_RELEASE = UpdateChecker.Release(
    version = "3.7.10",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.7.10",
    notes = listOf(
        "Reliable offline downloads: Fixed songs getting stuck as Queued, added automatic fallback across alternate audio streams to prevent HTTP 403 download errors, kept active downloads alive in the background, restored the status bar icon while downloading, and added notification tunes when downloads start and finish.",
        "Playlist sorting & instant updates: Added a Sort option next to Tracks in playlists, fixed removed songs reappearing after going back and reopening a playlist, and updated playlist song counts in Library to match their real track counts.",
        "Liked Music sync: Synced your Liked Music auto-playlist directly with YouTube Music when signed in and showed the local Liked Songs entry only for Local profiles.",
        "UI & contrast polish: Unified filter chips and card backgrounds with the search bar, elevated the floating bottom navigation bar with a subtle border and shadow, updated Sort playlists by, Audio quality, Video quality, and Offline options sheets with connected card groups, and fixed Generate smart mixes pill contrast and sub-pill clearing.",
        "Faster startup & longer notices: Sped up app launch by deferring heavy initialization off the main thread, kept toasts and snackbars visible for 5 seconds, and fixed Rank top lists by (Time listened / Play count) in Stats.",
    ),
)

private val LOCAL_3_7_9_RELEASE = UpdateChecker.Release(
    version = "3.7.9",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.7.9",
    notes = listOf(
        "GitHub Gist stats backup: Back up and restore your listening statistics privately using GitHub Gist in Stats options, with your connected @username displayed and automatic play merging across devices.",
        "Scheduled 9:00 AM auto backups: Added Never, Daily, Weekly, and Monthly backup schedules around 9:00 AM for both GitHub Gist stats and local backups saved to Downloads/Meoify, plus detailed notifications when backups or restores finish.",
        "Redesigned Settings & sheets: Updated Appearance, Playback, Offline, Library, Backup & restore, About (with a new Behind the Code developer section), Liquid glass (Beta), and Theme Preset with connected card groups.",
        "Stats & Home fixes: Added connected card groups to Top albums and Recent listening activity, simplified Stats options, and fixed Trending now so it always appears on Home even when connected to YouTube Music.",
    ),
)

private val LOCAL_3_7_8_RELEASE = UpdateChecker.Release(
    version = "3.7.8",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.7.8",
    notes = listOf(
        "Connected Button Group UI expansion: Extended connected Button Group shapes to Downloads, Download Queue (action buttons and queued items), Library Songs, Library Albums grid, Smart Mixes (Moods and Artists from your liked songs pills), Stats options time period and sort pills, and Edit playlist Privacy & Comments pills with improved modal sheet contrast.",
        "Downloads UI polish: Added circular (CircleShape) backgrounds to the download, download queue, and delete icons across the Downloads and Download Queue screens.",
        "Track 3-dot menu typography: Updated track 3-dot menu item titles to bold (SemiBold) to match the playlist 3-dot menu.",
        "Playlist privacy & cover sync: Fixed playlist privacy (Private, Public, Unlisted) parsing and pill updates when switching visibility, and implemented YouTube Music custom playlist cover upload (playlist_custom_thumbnail + ACTION_SET_CUSTOM_THUMBNAIL) so uploaded cover photos sync to YouTube Music.",
    ),
)

private val LOCAL_3_7_7_RELEASE = UpdateChecker.Release(
    version = "3.7.7",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.7.7",
    notes = listOf(
        "Connected Button Group UI: Redesigned card, pill, and action groups across Home, Search, Library (playlists, Create menu, Import playlist, Smart mixes), Playlist actions, Track & Now Playing 3-dot menus, Queue, MeoJam (host/join & settings), Settings, Equalizer presets, Share sheets, and Listening Stats (highlights, Top artists 2–5, Top tracks 2–8, and Stats options).",
        "YouTube Music-style Browse detail pages: Home mood chips (Pop, Chill, Workout, Focus, Party, Energize, Romance) and Search Browse cards/genres (New releases, Charts, Moods & genres, Podcasts) now open dedicated detail pages instead of text searches.",
        "Home screen upgrades: Removed \"See all\" from Home titles, fixed Your favourite artists resolution from your listening history, deduplicated songs and playlists across shelves, and added new YouTube Music-style shelves (Charts & top playlists, Forgotten favourites, Chill & unwind, Energize, Focus & study, Party & dance, Recommended albums).",
        "Playlist improvements: Removed the bullet-separated metadata row under playlist titles, added Views to the playlist metadata pills, updated the playlist 3-dot menu subtitle to reflect live track count/duration/views/privacy, fixed playlist privacy & comment policy updates, and added a Change cover photo picker that syncs across local and YouTube Music playlists.",
        "Stats & Now Playing polish: Added a #1 TOP TRACK spotlight card matching #1 TOP ARTIST, and cleaned up the Now Playing 3-dot menu by removing icon card backgrounds and the divider line.",
        "Swipe haptics & UPI fix: Added haptic feedback to mini player swipe-up, Now Playing swipe-to-dismiss/skip, and tab pager swipes; fixed Google Pay UPI donations by using standard P2P intent parameters.",
        "120Hz & faster startup: Applied the highest supported display refresh rate immediately on launch and resume, pre-warmed the Home feed during startup, and persisted Coil's artwork disk cache across launches.",
    ),
)

private val LOCAL_3_7_6_RELEASE = UpdateChecker.Release(
    version = "3.7.6",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.7.6",
    notes = listOf(
        "Full playlist imports & cover artwork: Updated Spotify, YouTube Music, Apple Music, Deezer, Tidal, Amazon Music, and File/Text (CSV, TSV, M3U, M3U8, JSON) importers to load all tracks beyond 100 songs, import original playlist cover photos, and show an accurate redesigned Analyze preview card in Library.",
        "Offline Home modal: Added a Material 3 Expressive offline popup over the preloaded Home screen featuring an animated cable-chewing cat illustration, Play Offline Songs, and Retry Connection.",
        "Download queue fix: Fixed queued downloads getting stuck on \"Queued\" so transfers start immediately and resume automatically across restarts.",
        "Now Playing polish: Added horizontal swipe-to-skip/previous on the album cover and refined the Now Playing lyrics preview so full lyric lines remain visible.",
        "Dynamic 3-dot menus & playlist sync: Switched Now Playing and track 3-dot menus to pure Material 3 dynamic colors, added concise descriptions to playlist song menu actions, and made YouTube Music playlist song removals refresh silently without manual reloading.",
        "Stats & Home improvements: Persisted the selected Listening Stats time period across restarts, added card backgrounds to Top artists 2–5, kept the Home collage always enabled, removed \"Listen again\" and \"Song mixes\" from Home, placed \"Quick picks\" right after \"Recently played\" with all Home section titles visible, and limited Recent updates to the last 5 releases.",
        "Android 18 support: Updated targetSdk to 38 for Android 18 compatibility.",
    ),
)

private val LOCAL_3_7_5_RELEASE = UpdateChecker.Release(
    version = "3.7.5",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.7.5",
    notes = listOf(
        "MeoJam (Beta): Renamed Listen Together to MeoJam with a floating chat bubble, auto-scrolling chat, MeoJam settings dialog, animated sync button, and host Accept/Reject/Ignore join approvals.",
        "Material 3 Expressive loaders: Replaced standard spinners and pull-to-refresh indicators with Material 3 Expressive loading indicators.",
        "Full playlist import & analysis: Fixed large playlist imports on YouTube Music and added a pre-import Analyze view with visibility, track count, and total play time.",
        "Instant next-song artwork: Preloads adjacent queue artwork and keeps cached thumbnail placeholders visible when skipping tracks.",
        "Preferences sheet & dynamic menus: Redesigned Preferences as a bottom sheet, added descriptions to playlist 3-dot actions, and added dynamic color icon badges to Now Playing and Settings.",
        "Library upgrades: Added long-press playlist multi-select and delete, downloaded playlist badges, TrackCard styling in Songs, and original album artwork in Albums.",
        "Search Explore & history: Added YouTube Music-style Browse cards (New releases, Charts, Moods & genres, Podcasts) and focus-only recent searches with individual remove buttons.",
        "Stats & Equalizer: Shows total days in Time listened after 24 hours, aligns Stats card backgrounds with playlists, and fixes the Parametric Equalizer dB readout.",
        "UI polish: Unified pill filter chips across Home, Stats, Library, and Search, fixed the playlist status bar gradient seam, and refined Home and Stats subheading sizes.",
    ),
)

private val LOCAL_3_7_4_RELEASE = UpdateChecker.Release(
    version = "3.7.4",
    url = "https://github.com/popeye0013/Meoify/releases/tag/v3.7.4",
    notes = listOf(
        "Music / Video switch: Switch between Music and Video without losing your place.",
        "Audio engine: Improved sound processing with better bass, clarity, and loudness.",
        "Equalizer screen: New presets, AI auto-tune, and 10 or 31-band EQ.",
        "Spatial and room effects: Surround, vocal clarity, and room acoustics controls.",
        "Volume leveling: Keeps loudness consistent and prevents clipping.",
        "Less buffering: A 128 MB stream cache reduces playback stalls.",
        "Instagram Story sharing: Share tracks and listening stats as vertical cards.",
        "Listen Together reactions and chat: Send emojis and chat with everyone in the room.",
        "Host playback lock: Only the host can control playback when enabled.",
        "Better Listen Together sync: Keeps devices in step with less drift.",
        "Preferences menu: A new Home menu with Listen Together, Equalizer, Offline mode, and Settings.",
        "Offline mode: Blocks streaming and limits Library to Downloads.",
        "Stats upgrades: Adds a listening rhythm chart and recent activity.",
        "Smoother transitions: Sub-pages slide and fade in without layout jumps.",
        "Four new widgets: Pixel, Expressive, Compact Dark, and Responsive Grid styles.",
        "Widget polish: Notification badges, live previews, and a red placeholder for missing artwork.",
    ),
)
