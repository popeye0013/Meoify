package com.meoify.music.ui.screens.search

import com.meoify.music.ui.components.MeoifyIcons

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meoify.music.MeoifyApplication
import com.meoify.music.data.model.SearchResults
import com.meoify.music.data.model.UiState
import com.meoify.music.data.remote.YTMusicParser.SearchFilter
import com.meoify.music.ui.components.ArtistCard
import com.meoify.music.ui.components.MediaCard
import com.meoify.music.ui.components.ShimmerBox
import com.meoify.music.ui.components.TrackCard
import com.meoify.music.ui.components.connectedGridItemShape
import com.meoify.music.ui.components.connectedHorizontalItemShape
import com.meoify.music.ui.components.connectedVerticalItemShape
import com.meoify.music.ui.navigation.LocalAppActions
import com.meoify.music.ui.navigation.LocalBottomContentInset
import com.meoify.music.ui.navigation.LocalPlayerState
import com.meoify.music.ui.navigation.LocalLibrary
import com.meoify.music.ui.viewmodel.SearchViewModel

@Composable
fun SearchScreen(
    pendingSearch: String?,
    onConsumedPending: () -> Unit,
    onBack: () -> Unit = {},
) {
    val app = LocalContext.current.applicationContext as MeoifyApplication
    val container = app.container
    val viewModel: SearchViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
            SearchViewModel(container.repository, container.library) as T
    })
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val library = LocalLibrary.current
    val actions = LocalAppActions.current
    val focusRequester = remember { FocusRequester() }
    var searchFocused by remember { mutableStateOf(false) }

    val voiceSearch = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) viewModel.runSearch(spoken)
        }
    }

    fun startVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Search YouTube Music")
        }
        val launched = runCatching { voiceSearch.launch(intent) }.isSuccess
        if (!launched) actions.showSnackbar("Voice search isn't available on this device")
    }

    LaunchedEffect(pendingSearch) {
        if (pendingSearch != null) {
            if (pendingSearch.isBlank()) {
                // Opened from the Settings search button: put the caret in the
                // field so the keyboard is ready without a second tap. The
                // small delay lets the screen transition finish first.
                kotlinx.coroutines.delay(120)
                runCatching { focusRequester.requestFocus() }
            } else {
                viewModel.runSearch(pendingSearch)
            }
            onConsumedPending()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SearchHeader(
            query = query,
            onQueryChange = viewModel::setQuery,
            onSearch = { viewModel.runSearch() },
            onClear = viewModel::clear,
            onBack = onBack,
            onVoice = ::startVoiceSearch,
            focusRequester = focusRequester,
            onFocusChanged = { searchFocused = it },
        )

        FilterRow(
            filter = filter,
            onFilterChange = viewModel::setFilter,
        )

        when {
            query.isBlank() -> BrowseAll(
                recentSearches = library.recentSearches,
                showRecent = searchFocused,
                onSearch = { viewModel.runSearch(it) },
                onRemoveRecent = actions.removeRecentSearch,
                onClearRecent = actions.clearRecentSearches,
            )

            shouldShowSuggestions(query, results, suggestions) -> Suggestions(
                query = query.trim(),
                suggestions = suggestions,
                onPick = { viewModel.runSearch(it) },
            )

            else -> SearchResultsBody(
                filter = filter,
                results = results,
                query = query,
                onRetry = { viewModel.runSearch() },
            )
        }
    }
}

private fun shouldShowSuggestions(
    query: String,
    results: UiState<SearchResults>,
    suggestions: List<String>,
): Boolean {
    if (query.isBlank()) return false
    val committedQuery = (results as? UiState.Success)?.value?.query.orEmpty()
    return query.trim() != committedQuery && (suggestions.isNotEmpty() || results !is UiState.Loading)
}

@Composable
private fun SearchHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    onVoice: () -> Unit,
    focusRequester: FocusRequester,
    onFocusChanged: (Boolean) -> Unit,
) {
    val settings = com.meoify.music.ui.navigation.LocalSettings.current
    val glassOn = settings.blurSearchBar
    val glassAlpha = (0.76f - ((settings.blurIntensity - 12) / 48f) * 0.24f).coerceIn(0.52f, 0.76f)
    val glassColor = if (glassOn) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = glassAlpha)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val glassBorder = if (glassOn) {
        androidx.compose.foundation.BorderStroke(0.75.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f))
    } else {
        null
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = glassColor,
            border = glassBorder,
            modifier = Modifier.size(46.dp),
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
        Spacer(Modifier.width(10.dp))
        Surface(
            shape = RoundedCornerShape(50),
            color = glassColor,
            border = glassBorder,
            modifier = Modifier.weight(1f),
        ) {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text("Search", maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = onClear) {
                            Icon(MeoifyIcons.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = MaterialTheme.colorScheme.primary,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { onFocusChanged(it.isFocused) },
            )
        }
        Spacer(Modifier.width(10.dp))
        Surface(
            onClick = onVoice,
            shape = CircleShape,
            color = glassColor,
            border = glassBorder,
            modifier = Modifier.size(46.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.Mic,
                    contentDescription = "Search by voice",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun FilterRow(
    filter: SearchFilter,
    onFilterChange: (SearchFilter) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        itemsIndexed(SearchFilter.entries) { idx, option ->
            com.meoify.music.ui.components.PillChip(
                label = when (option) {
                    SearchFilter.ALL -> "All"
                    SearchFilter.SONGS -> "Tracks"
                    SearchFilter.ALBUMS -> "Albums"
                    SearchFilter.ARTISTS -> "Artists"
                    SearchFilter.PLAYLISTS -> "Playlists"
                    SearchFilter.COMMUNITY_PLAYLISTS -> "Community playlists"
                    SearchFilter.FEATURED_PLAYLISTS -> "Featured playlists"
                    SearchFilter.PROFILES -> "Profiles"
                    SearchFilter.PODCASTS -> "Podcasts"
                },
                leadingIcon = when (option) {
                    SearchFilter.ALL -> com.meoify.music.ui.components.MeoifyIcons.Explore
                    SearchFilter.SONGS -> com.meoify.music.ui.components.MeoifyIcons.MusicNote
                    SearchFilter.ALBUMS -> com.meoify.music.ui.components.MeoifyIcons.Album
                    SearchFilter.ARTISTS -> com.meoify.music.ui.components.MeoifyIcons.Person
                    SearchFilter.PLAYLISTS -> com.meoify.music.ui.components.MeoifyIcons.QueueMusic
                    SearchFilter.COMMUNITY_PLAYLISTS -> com.meoify.music.ui.components.MeoifyIcons.Public
                    SearchFilter.FEATURED_PLAYLISTS -> com.meoify.music.ui.components.MeoifyIcons.AutoAwesome
                    SearchFilter.PROFILES -> com.meoify.music.ui.components.MeoifyIcons.Verified
                    SearchFilter.PODCASTS -> com.meoify.music.ui.components.MeoifyIcons.Podcasts
                },
                selected = filter == option,
                shape = connectedHorizontalItemShape(
                    index = idx,
                    count = SearchFilter.entries.size,
                    outer = 20.dp,
                    inner = 6.dp,
                ),
                onClick = { onFilterChange(option) },
            )
        }
    }
}

@Composable
private fun BrowseAll(
    recentSearches: List<String>,
    showRecent: Boolean,
    onSearch: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val genres = listOf(
        "Pop" to scheme.primary,
        "Rock" to scheme.tertiary,
        "Hip-Hop" to scheme.secondary,
        "Lo-Fi" to scheme.primary,
        "Electronic" to scheme.tertiary,
        "Indie" to scheme.secondary,
        "R&B" to scheme.primary,
        "Bollywood" to scheme.tertiary,
        "Jazz" to scheme.secondary,
        "Metal" to scheme.primary,
        "Acoustic" to scheme.tertiary,
        "Chill" to scheme.secondary,
        "Anime" to scheme.primary,
        "Classical" to scheme.tertiary,
    )

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 28.dp + LocalBottomContentInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (showRecent && recentSearches.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            MeoifyIcons.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Recent searches",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onClearRecent) {
                            Text("Clear", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        recentSearches.forEach { recent ->
                            Surface(
                                onClick = { onSearch(recent) },
                                shape = CircleShape,
                                color = scheme.secondaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = recent,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .clickable { onRemoveRecent(recent) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            MeoifyIcons.Close,
                                            contentDescription = "Remove $recent",
                                            tint = scheme.onSecondaryContainer.copy(alpha = 0.78f),
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    MeoifyIcons.Explore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Browse",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        item {
            val actions = LocalAppActions.current
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ExploreCategoryCard(
                        title = "New releases",
                        subtitle = "Fresh drops",
                        icon = Icons.Rounded.NewReleases,
                        iconBg = scheme.primaryContainer,
                        iconTint = scheme.onPrimaryContainer,
                        shape = connectedGridItemShape(0, 0, 2, 2, outer = 22.dp, inner = 6.dp),
                        onClick = {
                            actions.openBrowse("FEmusic_new_releases", null, "New releases", "Fresh drops")
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ExploreCategoryCard(
                        title = "Charts",
                        subtitle = "Top trending",
                        icon = MeoifyIcons.TrendingUp,
                        iconBg = scheme.tertiaryContainer,
                        iconTint = scheme.onTertiaryContainer,
                        shape = connectedGridItemShape(0, 1, 2, 2, outer = 22.dp, inner = 6.dp),
                        onClick = {
                            actions.openBrowse("FEmusic_charts", null, "Charts", "Top trending")
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ExploreCategoryCard(
                        title = "Moods & genres",
                        subtitle = "Every vibe",
                        icon = MeoifyIcons.Mood,
                        iconBg = scheme.secondaryContainer,
                        iconTint = scheme.onSecondaryContainer,
                        shape = connectedGridItemShape(1, 0, 2, 2, outer = 22.dp, inner = 6.dp),
                        onClick = {
                            actions.openBrowse("FEmusic_moods_and_genres", null, "Moods & genres", "Every vibe")
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ExploreCategoryCard(
                        title = "Community",
                        subtitle = "Curated playlists",
                        icon = MeoifyIcons.Public,
                        iconBg = scheme.primaryContainer,
                        iconTint = scheme.primary,
                        shape = connectedGridItemShape(1, 1, 2, 2, outer = 22.dp, inner = 6.dp),
                        onClick = {
                            actions.openBrowse("FEmusic_community", null, "Community", "Curated playlists")
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            Text(
                text = "Genres & moods",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
            )
        }

        val genreRows = genres.chunked(2)
        items(genreRows.size) { rowIdx ->
            val row = genreRows[rowIdx]
            val actions = LocalAppActions.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.forEachIndexed { colIdx, (genre, accent) ->
                    GenreTile(
                        label = genre,
                        accent = accent,
                        shape = connectedGridItemShape(rowIdx, colIdx, genreRows.size, 2, outer = 18.dp, inner = 6.dp),
                        onClick = {
                            actions.openBrowse("mood:$genre", null, genre, "Moods & genres")
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ExploreCategoryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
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
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun GenreTile(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(54.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(26.dp)
                    .padding(start = 0.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(accent),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Suggestions(query: String, suggestions: List<String>, onPick: (String) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = 16.dp + LocalBottomContentInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Surface(
                onClick = { onPick(query) },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Search for “$query”",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        items(suggestions) { suggestion ->
            Surface(
                onClick = { onPick(suggestion) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
private fun SearchResultsBody(
    filter: SearchFilter,
    results: UiState<SearchResults>,
    query: String,
    onRetry: () -> Unit,
) {
    val actions = LocalAppActions.current
    val currentTrackId = LocalPlayerState.current.track?.id
    Box(modifier = Modifier.fillMaxSize()) {
        when (results) {
            UiState.Loading -> {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(7) {
                        ShimmerBox(
                            Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .clip(RoundedCornerShape(18.dp)),
                        )
                    }
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                Icons.Rounded.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = results.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                onClick = onRetry,
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary,
                            ) {
                                Text(
                                    text = "Try again",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }

            is UiState.Success -> {
                val data = results.value
                val isEmpty = data.tracks.isEmpty() && data.albums.isEmpty() &&
                    data.artists.isEmpty() && data.playlists.isEmpty() &&
                    data.communityPlaylists.isEmpty() && data.featuredPlaylists.isEmpty() &&
                    data.profiles.isEmpty() && data.podcasts.isEmpty()
                if (isEmpty) {
                    Box(
                        Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(34.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "No results for “$query”",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    return@Box
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = LocalBottomContentInset.current),
                ) {
                    when (filter) {
                        SearchFilter.ALL -> {
                            if (data.tracks.isNotEmpty()) {
                                item(key = "all_songs_header") {
                                    SearchSectionHeader("Tracks")
                                }
                                itemsIndexed(
                                    items = data.tracks,
                                    key = { index, track -> "all_${track.id}#$index" },
                                ) { idx, track ->
                                    TrackCard(
                                        track = track,
                                        isCurrent = currentTrackId == track.id,
                                        onClick = {
                                            actions.playFromSearch(track, data.tracks.drop(idx + 1))
                                        },
                                        onMoreClick = { actions.openTrackMenu(track, null) },
                                    )
                                }
                            }
                            if (data.artists.isNotEmpty()) {
                                item(key = "all_artists_header") {
                                    SearchSectionHeader("Artists")
                                }
                                items(
                                    items = data.artists.chunked(2),
                                    key = { row -> "all_art_" + row.joinToString("|") { it.id } },
                                ) { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        row.forEach { card ->
                                            Surface(
                                                shape = RoundedCornerShape(20.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                ArtistCard(
                                                    card = card,
                                                    onClick = { actions.openArtist(card.id) },
                                                    modifier = Modifier.padding(8.dp),
                                                )
                                            }
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                            if (data.albums.isNotEmpty()) {
                                item(key = "all_albums_header") {
                                    SearchSectionHeader("Albums")
                                }
                                items(
                                    items = data.albums.chunked(2),
                                    key = { row -> "all_alb_" + row.joinToString("|") { it.id } },
                                ) { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        row.forEach { card ->
                                            Surface(
                                                shape = RoundedCornerShape(20.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                MediaCard(
                                                    card = card,
                                                    onClick = { actions.openAlbum(card.id) },
                                                    modifier = Modifier.padding(8.dp),
                                                    width = null,
                                                )
                                            }
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                            val allPlaylists = (data.playlists + data.communityPlaylists + data.featuredPlaylists)
                                .distinctBy { it.id }
                            if (allPlaylists.isNotEmpty()) {
                                item(key = "all_playlists_header") {
                                    SearchSectionHeader("Playlists")
                                }
                                items(
                                    items = allPlaylists.chunked(2),
                                    key = { row -> "all_pl_" + row.joinToString("|") { it.id } },
                                ) { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        row.forEach { card ->
                                            Surface(
                                                shape = RoundedCornerShape(20.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                MediaCard(
                                                    card = card,
                                                    onClick = { actions.openPlaylist(card.id) },
                                                    modifier = Modifier.padding(8.dp),
                                                    width = null,
                                                )
                                            }
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                            if (data.podcasts.isNotEmpty()) {
                                item(key = "all_podcasts_header") {
                                    SearchSectionHeader("Podcasts")
                                }
                                items(
                                    items = data.podcasts.chunked(2),
                                    key = { row -> "all_pod_" + row.joinToString("|") { it.id } },
                                ) { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        row.forEach { card ->
                                            Surface(
                                                shape = RoundedCornerShape(20.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                MediaCard(
                                                    card = card,
                                                    onClick = { actions.openPlaylist(card.id) },
                                                    modifier = Modifier.padding(8.dp),
                                                    width = null,
                                                )
                                            }
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                            if (data.profiles.isNotEmpty()) {
                                item(key = "all_profiles_header") {
                                    SearchSectionHeader("Profiles")
                                }
                                items(
                                    items = data.profiles.chunked(2),
                                    key = { row -> "all_prof_" + row.joinToString("|") { it.id } },
                                ) { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        row.forEach { card ->
                                            Surface(
                                                shape = RoundedCornerShape(20.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                ArtistCard(
                                                    card = card,
                                                    onClick = { actions.openArtist(card.id) },
                                                    modifier = Modifier.padding(8.dp),
                                                )
                                            }
                                        }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        SearchFilter.SONGS -> itemsIndexed(
                            items = data.tracks,
                            // Search can return the same video twice; include the
                            // position so every row keeps its own click target.
                            key = { index, track -> "${track.id}#$index" },
                        ) { idx, track ->
                            TrackCard(
                                track = track,
                                isCurrent = currentTrackId == track.id,
                                onClick = {
                                    actions.playFromSearch(track, data.tracks.drop(idx + 1))
                                },
                                onMoreClick = { actions.openTrackMenu(track, null) },
                            )
                        }

                        SearchFilter.ALBUMS -> items(data.albums.chunked(2)) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { card ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        MediaCard(
                                            card = card,
                                            onClick = { actions.openAlbum(card.id) },
                                            modifier = Modifier.padding(8.dp),
                                            width = null,
                                        )
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }

                        SearchFilter.PLAYLISTS -> items(data.playlists.chunked(2)) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { card ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        MediaCard(
                                            card = card,
                                            onClick = { actions.openPlaylist(card.id) },
                                            modifier = Modifier.padding(8.dp),
                                            width = null,
                                        )
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }

                        SearchFilter.COMMUNITY_PLAYLISTS -> items(
                            data.communityPlaylists.ifEmpty { data.playlists }.chunked(2),
                        ) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { card ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        MediaCard(
                                            card = card,
                                            onClick = { actions.openPlaylist(card.id) },
                                            modifier = Modifier.padding(8.dp),
                                            width = null,
                                        )
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }

                        SearchFilter.FEATURED_PLAYLISTS -> items(
                            data.featuredPlaylists.ifEmpty { data.playlists }.chunked(2),
                        ) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { card ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        MediaCard(
                                            card = card,
                                            onClick = { actions.openPlaylist(card.id) },
                                            modifier = Modifier.padding(8.dp),
                                            width = null,
                                        )
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }

                        SearchFilter.PODCASTS -> items(data.podcasts.chunked(2)) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { card ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        MediaCard(
                                            card = card,
                                            onClick = { actions.openPlaylist(card.id) },
                                            modifier = Modifier.padding(8.dp),
                                            width = null,
                                        )
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }

                        SearchFilter.PROFILES -> items(data.profiles.chunked(2)) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { card ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        ArtistCard(
                                            card = card,
                                            onClick = { actions.openArtist(card.id) },
                                            modifier = Modifier.padding(8.dp),
                                        )
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }

                        SearchFilter.ARTISTS -> items(data.artists.chunked(2)) { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                row.forEach { card ->
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        ArtistCard(
                                            card = card,
                                            onClick = { actions.openArtist(card.id) },
                                            modifier = Modifier.padding(8.dp),
                                        )
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}
