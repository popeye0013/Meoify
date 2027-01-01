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
    val isInstalledPrerelease = BuildConfig.IS_PRERELEASE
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
        // Always show pre-releases first when included, preserving order within each group.
        val sorted = combined.sortedByDescending { it.isPrerelease }
        releases = sorted.take(5)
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
                    val latestStable = releases.firstOrNull { !it.isPrerelease }?.version
                        ?: releases.firstOrNull()?.version
                    Text(
                        text = buildString {
                            append("Installed: ")
                            append(if (isInstalledPrerelease) "Pre-release" else installedVersion)
                            if (latestStable != null) {
                                append("  •  Latest: ")
                                append(latestStable)
                            }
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
                    val latestStableVersion = releases.firstOrNull { !it.isPrerelease }?.version
                    val firstPrereleaseVersion = releases.firstOrNull { it.isPrerelease }?.version
                    items(releases, key = { it.version }) { release ->
                        val isInstalled = if (isInstalledPrerelease && firstPrereleaseVersion != null) {
                            release.isPrerelease && release.version == firstPrereleaseVersion
                        } else {
                            !release.isPrerelease && release.version == installedVersion
                        }
                        ChangelogEntry(
                            release = release,
                            isInstalled = isInstalled,
                            isLatest = !release.isPrerelease && release.version == latestStableVersion,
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
        "✨ Smoother UI: Slide transitions across Home, Playlists, Search, and Settings, plus an animated Time listened card.",
        "🎨 Icons & Chips: Rounded icons, clean outline-free Chips, and a refreshed Library Sort pill.",
        "🧊 Frosted Glass & Monochrome: Renamed Liquid glass to Frosted Glass (Beta) with Enable all and 3 new toggles, plus a Monochrome theme.",
        "🎵 Now Playing & Lyrics: Expressive Play/Pause pill with round Previous/Next buttons, Romanize lyrics (Hindi, Tamil, Malayalam & more), Center-aligned lyrics, larger lyrics view, and Persistent shuffle.",
        "📡 Output & Cast: Redesigned Now Playing sheet with a Bluetooth | Cast switcher, live volume, and in-app device pairing.",
        "🎙️ Podcasts & Offline: Added Podcasts across the app, Local folders & scan, Search mood playlist pages, and fixed offline playlists.",
        "⚙️ Welcome, Sign-in & Settings: 4-page Welcome screen, redesigned YouTube Music sign-in with Browser cookies, split Settings titles, and Schedule / Update channel bottom sheets.",
    ),
)
