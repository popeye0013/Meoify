package com.meoify.music.data

import com.meoify.music.data.local.LibraryStore
import com.meoify.music.data.model.DetailPage
import com.meoify.music.data.model.DetailSection
import com.meoify.music.data.model.HomeFeed
import com.meoify.music.data.model.HomeShelf
import com.meoify.music.data.model.ImportedPlaylist
import com.meoify.music.data.model.MediaCard
import com.meoify.music.data.model.MediaKind
import com.meoify.music.data.model.SearchResults
import com.meoify.music.data.model.Track
import com.meoify.music.data.remote.Artwork
import com.meoify.music.data.remote.ArtworkCandidate
import com.meoify.music.data.remote.ExternalPlaylistImporters
import com.meoify.music.data.remote.ExternalTrack
import com.meoify.music.data.remote.InnerTube
import com.meoify.music.data.remote.MusicArtworkMatch
import com.meoify.music.data.remote.MusicApiException
import com.meoify.music.data.remote.SpotifyPlaylistClient
import com.meoify.music.data.remote.SpotifyTrack
import java.net.URLDecoder
import com.meoify.music.data.remote.YTMusicParser
import com.meoify.music.data.remote.YTMusicParser.SearchFilter
import com.meoify.music.data.remote.YTMusicParser.findAll
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.meoify.music.data.local.SettingsStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class MusicRepository(
    private val settings: com.meoify.music.data.local.SettingsStore? = null,
    private val library: LibraryStore? = null,
    private val offlineDir: File? = null,
) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .build()

    private val innerTube = InnerTube(http)
    private val lyricsApi = com.meoify.music.data.remote.LyricsApi(http)
    private val spotifyArtwork = com.meoify.music.data.remote.SpotifyArtwork(http)
    private val appleArtwork = com.meoify.music.data.remote.AppleArtwork(http)
    private val spotifyPlaylists = SpotifyPlaylistClient(http)
    private val externalImporters = ExternalPlaylistImporters(http)
    private val settingsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Network results are cached in memory so reopening a screen, pulling to
    // refresh and the searches artwork resolution makes all reuse data that is
    // already on the device instead of hitting the network again.
    private val searchCache = ConcurrentHashMap<Pair<String, SearchFilter>, Pair<SearchResults, Long>>()
    private val pageCache = ConcurrentHashMap<Pair<String, String>, Pair<DetailPage, Long>>()
    private val _playlistTrackCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val playlistTrackCounts: StateFlow<Map<String, Int>> = _playlistTrackCounts.asStateFlow()

    fun updatePlaylistTrackCount(playlistId: String, count: Int) {
        val bare = playlistId.removePrefix("VL")
        _playlistTrackCounts.update { it + (bare to count.coerceAtLeast(0)) }
    }

    @Volatile
    private var cookiesPresent = false

    init {
        settings?.let { store ->
            settingsScope.launch {
                store.settings.collectLatest { s ->
                    applyCookies(s.ytCookies)
                }
            }
        }
    }

    /** Lets the login flow hand fresh cookies over without waiting for DataStore. */
    fun applyCookies(raw: String?) {
        cookiesPresent = !raw.isNullOrBlank()
        innerTube.setCookies(raw)
    }
    private val homeMutex = Mutex()
    private val albumArtCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val albumArtLocks = java.util.concurrent.ConcurrentHashMap<String, Mutex>()

    @Volatile
    private var cachedHome: Pair<HomeFeed, Long>? = null

    /**
     * Loads the home feed. [onBaseReady] is called as soon as the core shelves
     * are parsed, before the slower personalised searches finish, so the UI can
     * show content straight away and add the extra shelves a moment later.
     */
    suspend fun home(
        force: Boolean = false,
        onBaseReady: ((HomeFeed) -> Unit)? = null,
    ): HomeFeed = homeMutex.withLock {
        cachedHome?.takeIf { !force && System.currentTimeMillis() - it.second < HOME_TTL_MS }?.let {
            return it.first
        }

        var chartTracks: List<Track> = emptyList()
        val base = coroutineScope {
            val homeDeferred = async { innerTube.browse("FEmusic_home") }
            val extras = supervisorScope {
                listOf(
                    async { runCatching { innerTube.browse("FEmusic_new_releases") }.getOrNull() },
                    async { runCatching { innerTube.browse("FEmusic_charts") }.getOrNull() },
                ).map { it.await() }
            }

            val homeRoot = homeDeferred.await()
            val (quickPicks, communityPlaylists) = YTMusicParser.parseHome(homeRoot)
            val shelves = YTMusicParser.parseHomeShelves(homeRoot)
            val newReleases = extras.getOrNull(0)?.let { YTMusicParser.parseNewReleases(it) }.orEmpty()
            val chartRoot = extras.getOrNull(1)
            val charts = chartRoot?.let { YTMusicParser.parseCharts(it) }
            // Some accounts never receive YouTube Music's Quick picks shelf.
            // The charts page always has its top songs, so top the list up
            // with those rather than hiding Quick picks and Trending now.
            chartTracks = chartRoot?.let { YTMusicParser.parseTracks(it) }.orEmpty()
            val resolvedQuickPicks = (quickPicks + chartTracks)
                .distinctBy { it.id }
                .take(30)
            HomeFeed(
                quickPicks = resolvedQuickPicks,
                communityPlaylists = communityPlaylists,
                newReleases = newReleases,
                topArtists = charts?.first.orEmpty(),
                chartPlaylists = charts?.second.orEmpty(),
                shelves = shelves,
                personalShelves = emptyList(),
            )
        }

        if (base.quickPicks.isEmpty() && base.communityPlaylists.isEmpty() &&
            base.newReleases.isEmpty() && base.topArtists.isEmpty() &&
            base.shelves.isEmpty()
        ) {
            throw MusicApiException("YouTube Music didn't return any content. Pull down to try again.")
        }
        onBaseReady?.invoke(base)

        val libraryData = library?.current()
        val personalShelves = buildPersonalShelves(
            recent = libraryData?.recent.orEmpty(),
            liked = libraryData?.liked.orEmpty(),
            quickPicks = base.quickPicks,
            community = base.communityPlaylists,
            chartTracks = chartTracks,
            chartPlaylists = base.chartPlaylists,
            artists = base.topArtists,
            existing = base.shelves,
        )
        val feed = base.copy(personalShelves = personalShelves)

        cachedHome = feed to System.currentTimeMillis()
        return feed
    }

    /**
     * Builds Meoify's own titled shelves from listening history and YouTube
     * Music search. Each one is a normal HomeShelf so the UI renders every
     * title the same way, without any hidden or duplicate hardcoded sections.
     */
    private suspend fun buildPersonalShelves(
        recent: List<Track>,
        liked: List<Track>,
        quickPicks: List<Track>,
        community: List<MediaCard>,
        chartTracks: List<Track>,
        chartPlaylists: List<MediaCard>,
        artists: List<MediaCard>,
        existing: List<HomeShelf>,
    ): List<HomeShelf> = supervisorScope {
        val seeds = (recent + liked).distinctBy { it.id }
        val primary = seeds.firstOrNull() ?: quickPicks.firstOrNull()
        val secondary = seeds.getOrNull(1) ?: quickPicks.getOrNull(1) ?: primary
        val hits = runCatching { search("today's biggest hits", SearchFilter.SONGS) }
            .getOrNull()?.tracks.orEmpty().ifEmpty { chartTracks }.take(12)

        // Derive favourite artist names from listening history / likes, falling back to quick picks.
        val favouriteArtistNames = (recent + liked)
            .ifEmpty { quickPicks }
            .flatMap { track ->
                track.artist.split(",", "&", "feat.", "ft.", "·")
                    .map { it.trim() }
                    .filter { it.length >= 2 && !it.equals("Various Artists", ignoreCase = true) }
            }
            .groupingBy { it.lowercase() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(8)

        val resolvedFavArtists = async {
            favouriteArtistNames.map { name ->
                async {
                    runCatching { search(name, SearchFilter.ARTISTS) }
                        .getOrNull()?.artists?.firstOrNull()
                }
            }.mapNotNull { it.await() }
        }

        val because = async {
            primary?.let { runCatching { relatedTracks(it) }.getOrDefault(emptyList()) }.orEmpty().take(16)
        }
        val more = async {
            secondary?.let { runCatching { radioQueue(it) }.getOrDefault(emptyList()) }.orEmpty().take(16)
        }
        val mixes = async {
            community.filter { it.kind == MediaKind.MIX }.ifEmpty {
                runCatching { search("mixes", SearchFilter.PLAYLISTS) }
                    .getOrNull()?.playlists.orEmpty()
            }.take(12)
        }
        val radio = async {
            runCatching { search("popular radio", SearchFilter.PLAYLISTS) }
                .getOrNull()?.playlists.orEmpty().take(12)
        }
        val throwback = async {
            runCatching { search("throwback hits", SearchFilter.SONGS) }
                .getOrNull()?.tracks.orEmpty().take(10)
        }
        val bestArtists = async {
            runCatching { search("best of artists", SearchFilter.PLAYLISTS) }
                .getOrNull()?.playlists.orEmpty().take(12)
        }
        val chillPlaylists = async {
            runCatching { search("chill vibes playlist", SearchFilter.PLAYLISTS) }
                .getOrNull()?.playlists.orEmpty().take(12)
        }
        val energizePlaylists = async {
            runCatching { search("workout energize playlist", SearchFilter.PLAYLISTS) }
                .getOrNull()?.playlists.orEmpty().take(12)
        }
        val focusPlaylists = async {
            runCatching { search("focus study instrumental playlist", SearchFilter.PLAYLISTS) }
                .getOrNull()?.playlists.orEmpty().take(12)
        }
        val partyPlaylists = async {
            runCatching { search("party dance hits playlist", SearchFilter.PLAYLISTS) }
                .getOrNull()?.playlists.orEmpty().take(12)
        }
        val recommendedAlbums = async {
            runCatching { search("top albums", SearchFilter.ALBUMS) }
                .getOrNull()?.albums.orEmpty().take(12)
        }
        val forgotten = (liked + recent).distinctBy { it.id }.drop(4).shuffled().take(10)
            .ifEmpty {
                runCatching { search("classic hits", SearchFilter.SONGS) }
                    .getOrNull()?.tracks.orEmpty().take(10)
            }

        val combinedArtists = (resolvedFavArtists.await() + artists)
            .distinctBy { it.id }
            .filter { it.id.startsWith("UC") || it.kind == MediaKind.ARTIST }
            .take(12)

        val alreadyShown = existing.map { it.title.trim().lowercase() }.toSet()
        val usedTrackIds = (quickPicks.take(16).map { it.id } + existing.flatMap { s -> s.tracks.map { it.id } })
            .toMutableSet()
        val usedCardIds = existing.flatMap { s -> s.items.map { it.id } }.toMutableSet()
        buildList {
            fun addShelf(
                title: String,
                subtitle: String? = null,
                tracks: List<Track> = emptyList(),
                items: List<MediaCard> = emptyList(),
            ) {
                if (title.lowercase() in alreadyShown) return
                val uniqueTracks = tracks.distinctBy { it.id }.filter { it.id !in usedTrackIds }.take(10)
                val uniqueItems = items.distinctBy { it.id }.filter { it.id !in usedCardIds }.take(12)
                if (uniqueTracks.isNotEmpty() || uniqueItems.isNotEmpty()) {
                    usedTrackIds.addAll(uniqueTracks.map { it.id })
                    usedCardIds.addAll(uniqueItems.map { it.id })
                    add(HomeShelf(title, subtitle, uniqueTracks, uniqueItems))
                }
            }

            addShelf(
                "Because you listened to...",
                primary?.let { "Inspired by ${it.title}" },
                because.await(),
            )
            addShelf("Your top mixes", items = mixes.await())
            addShelf("More of what you like", tracks = more.await())
            addShelf("Today's biggest hits", tracks = hits)
            addShelf("Charts & top playlists", "What's topping the charts", items = chartPlaylists.take(12))
            addShelf(
                "Made for you",
                items = community.filter { it.kind == MediaKind.PLAYLIST || it.kind == MediaKind.MIX }.take(12),
            )
            addShelf("Forgotten favourites", "Songs you haven't played in a while", tracks = forgotten)
            addShelf("Chill & unwind", "Laid-back playlists for any moment", items = chillPlaylists.await())
            addShelf("Energize", "Upbeat mixes to keep you moving", items = energizePlaylists.await())
            addShelf("Focus & study", "Deep concentration & instrumental", items = focusPlaylists.await())
            addShelf("Party & dance", "Turn up the volume", items = partyPlaylists.await())
            addShelf("Popular radio", items = radio.await())
            addShelf("Recommended albums", "Albums you might love", items = recommendedAlbums.await())
            addShelf("Throwback", tracks = throwback.await())
            addShelf("Best of artists", items = bestArtists.await())
            addShelf("Your favourite artists", "Artists you listen to", items = combinedArtists)
        }
    }

    /**
     * Loads a YouTube Music browse page (New releases, Charts, Moods & genres,
     * Podcasts, or a mood/genre category) as a rich [DetailPage] with sections
     * and playable tracks instead of falling back to text search.
     */
    suspend fun browsePage(
        browseId: String,
        params: String?,
        title: String,
        subtitle: String? = null,
    ): DetailPage = coroutineScope {
        if (browseId == "FEmusic_podcasts") {
            val popularDef = async {
                runCatching { search("popular podcasts", SearchFilter.PODCASTS) }
                    .getOrNull()?.podcasts.orEmpty().take(20)
            }
            val trendingDef = async {
                runCatching { search("trending podcasts", SearchFilter.PODCASTS) }
                    .getOrNull()?.podcasts.orEmpty().take(20)
            }
            val techDef = async {
                runCatching { search("tech and culture podcasts", SearchFilter.PODCASTS) }
                    .getOrNull()?.podcasts.orEmpty().take(20)
            }
            val storiesDef = async {
                runCatching { search("comedy and storytelling podcasts", SearchFilter.PODCASTS) }
                    .getOrNull()?.podcasts.orEmpty().take(20)
            }
            val popular = popularDef.await()
            val seen = popular.map { it.id }.toMutableSet()
            val trending = trendingDef.await().filter { seen.add(it.id) }
            val tech = techDef.await().filter { seen.add(it.id) }
            val stories = storiesDef.await().filter { seen.add(it.id) }
            val sections = buildList {
                if (popular.isNotEmpty()) add(DetailSection("Popular podcasts", items = popular))
                if (trending.isNotEmpty()) add(DetailSection("Trending shows", items = trending))
                if (tech.isNotEmpty()) add(DetailSection("Tech & culture", items = tech))
                if (stories.isNotEmpty()) add(DetailSection("Comedy & stories", items = stories))
            }
            return@coroutineScope DetailPage(
                id = browseId,
                kind = MediaKind.BROWSE,
                title = title,
                subtitle = subtitle ?: "Shows & episodes",
                thumbnailUrl = popular.firstOrNull()?.thumbnailUrl
                    ?: trending.firstOrNull()?.thumbnailUrl,
                tracks = emptyList(),
                sections = sections,
            )
        }

        if (browseId == "FEmusic_community") {
            val communityDeferred = async {
                runCatching { search("community playlists", SearchFilter.PLAYLISTS) }
                    .getOrNull()?.playlists.orEmpty().take(20)
            }
            val curatedDeferred = async {
                runCatching { search("top playlists", SearchFilter.PLAYLISTS) }
                    .getOrNull()?.playlists.orEmpty().take(20)
            }
            val chillDeferred = async {
                runCatching { search("chill mix playlists", SearchFilter.PLAYLISTS) }
                    .getOrNull()?.playlists.orEmpty().take(20)
            }
            val hitsDeferred = async {
                runCatching { search("viral hits playlists", SearchFilter.PLAYLISTS) }
                    .getOrNull()?.playlists.orEmpty().take(20)
            }
            val communityPlaylists = communityDeferred.await()
            val seen = communityPlaylists.map { it.id }.toMutableSet()
            val curatedPlaylists = curatedDeferred.await().filter { seen.add(it.id) }
            val chillPlaylists = chillDeferred.await().filter { seen.add(it.id) }
            val hitsPlaylists = hitsDeferred.await().filter { seen.add(it.id) }
            val sections = buildList {
                if (communityPlaylists.isNotEmpty()) {
                    add(DetailSection("Community playlists", items = communityPlaylists))
                }
                if (curatedPlaylists.isNotEmpty()) {
                    add(DetailSection("Popular playlists", items = curatedPlaylists))
                }
                if (hitsPlaylists.isNotEmpty()) {
                    add(DetailSection("Trending playlists", items = hitsPlaylists))
                }
                if (chillPlaylists.isNotEmpty()) {
                    add(DetailSection("Mood & vibe playlists", items = chillPlaylists))
                }
            }
            return@coroutineScope DetailPage(
                id = browseId,
                kind = MediaKind.BROWSE,
                title = title,
                subtitle = subtitle ?: "Community playlists",
                thumbnailUrl = communityPlaylists.firstOrNull()?.thumbnailUrl
                    ?: curatedPlaylists.firstOrNull()?.thumbnailUrl,
                tracks = emptyList(),
                sections = sections,
            )
        }

        if (browseId.startsWith("mood:")) {
            val moodName = browseId.removePrefix("mood:").ifBlank { title }
            val playlistOnlyGenres = setOf(
                "pop",
                "rock",
                "hip-hop",
                "lo-fi",
                "electronic",
                "indie",
                "r&b",
                "bollywood",
                "jazz",
                "metal",
                "acoustic",
                "chill",
                "anime",
                "classical",
            )
            if (moodName.lowercase() in playlistOnlyGenres) {
                val mainDeferred = async {
                    runCatching { search("$moodName playlists", SearchFilter.PLAYLISTS) }
                        .getOrNull()?.playlists.orEmpty().take(20)
                }
                val hitsDeferred = async {
                    runCatching { search("$moodName hits playlists", SearchFilter.PLAYLISTS) }
                        .getOrNull()?.playlists.orEmpty().take(20)
                }
                val topDeferred = async {
                    runCatching { search("top $moodName playlists", SearchFilter.PLAYLISTS) }
                        .getOrNull()?.playlists.orEmpty().take(20)
                }
                val mixDeferred = async {
                    runCatching { search("$moodName mix playlists", SearchFilter.PLAYLISTS) }
                        .getOrNull()?.playlists.orEmpty().take(20)
                }
                val main = mainDeferred.await()
                val seen = main.map { it.id }.toMutableSet()
                val hits = hitsDeferred.await().filter { seen.add(it.id) }
                val top = topDeferred.await().filter { seen.add(it.id) }
                val mix = mixDeferred.await().filter { seen.add(it.id) }
                val sections = buildList {
                    if (main.isNotEmpty()) add(DetailSection("$moodName playlists", items = main))
                    if (hits.isNotEmpty()) add(DetailSection("$moodName hits", items = hits))
                    if (top.isNotEmpty()) add(DetailSection("Top $moodName", items = top))
                    if (mix.isNotEmpty()) add(DetailSection("$moodName mixes", items = mix))
                }
                return@coroutineScope DetailPage(
                    id = browseId,
                    kind = MediaKind.BROWSE,
                    title = title,
                    subtitle = subtitle ?: "$moodName playlists",
                    thumbnailUrl = main.firstOrNull()?.thumbnailUrl ?: hits.firstOrNull()?.thumbnailUrl,
                    tracks = emptyList(),
                    sections = sections,
                )
            }
            // First try matching a real YouTube Music Moods & Genres category.
            val moodRoot = runCatching { innerTube.browse("FEmusic_moods_and_genres") }.getOrNull()
            val matchedCategory = moodRoot
                ?.let { YTMusicParser.parseBrowseMoodCategories(it) }
                ?.firstOrNull { it.title.equals(moodName, ignoreCase = true) }
            if (matchedCategory != null) {
                val catPage = runCatching {
                    browsePage(
                        browseId = matchedCategory.id,
                        params = matchedCategory.browseParams,
                        title = matchedCategory.title,
                        subtitle = subtitle ?: "Moods & genres",
                    )
                }.getOrNull()
                if (catPage != null && (catPage.tracks.isNotEmpty() || catPage.sections.isNotEmpty())) {
                    return@coroutineScope catPage
                }
            }

            // Fallback: build a rich YouTube Music-style mood/genre detail page.
            val songsDeferred = async {
                runCatching { search("$moodName music", SearchFilter.SONGS) }.getOrNull()?.tracks.orEmpty().take(15)
            }
            val playlistsDeferred = async {
                runCatching { search("$moodName playlist", SearchFilter.PLAYLISTS) }.getOrNull()?.playlists.orEmpty().take(14)
            }
            val albumsDeferred = async {
                runCatching { search("$moodName albums", SearchFilter.ALBUMS) }.getOrNull()?.albums.orEmpty().take(12)
            }
            val tracks = songsDeferred.await()
            val playlists = playlistsDeferred.await()
            val albums = albumsDeferred.await()
            val sections = buildList {
                if (playlists.isNotEmpty()) add(DetailSection("$title playlists", items = playlists))
                if (albums.isNotEmpty()) add(DetailSection("$title albums", items = albums))
            }
            return@coroutineScope DetailPage(
                id = browseId,
                kind = MediaKind.BROWSE,
                title = title,
                subtitle = subtitle ?: "Moods & genres",
                thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl ?: playlists.firstOrNull()?.thumbnailUrl,
                tracks = tracks,
                sections = sections,
            )
        }

        val root = runCatching { innerTube.browse(browseId, params) }.getOrNull()
        val shelves = root?.let { YTMusicParser.parseHomeShelves(it) }.orEmpty()
        var tracks = root?.let { YTMusicParser.parseTracks(it) }.orEmpty().distinctBy { it.id }
        val newReleases = if (browseId == "FEmusic_new_releases" && root != null) {
            YTMusicParser.parseNewReleases(root)
        } else emptyList()
        val charts = if (browseId == "FEmusic_charts" && root != null) {
            YTMusicParser.parseCharts(root)
        } else null
        val moodCategories = if (browseId == "FEmusic_moods_and_genres" && root != null) {
            YTMusicParser.parseBrowseMoodCategories(root)
        } else emptyList()

        val sections = mutableListOf<DetailSection>()
        if (moodCategories.isNotEmpty()) {
            sections += DetailSection("Browse categories", items = moodCategories)
        }
        if (newReleases.isNotEmpty()) {
            sections += DetailSection("New albums & singles", items = newReleases)
        }
        if (charts != null) {
            if (charts.second.isNotEmpty()) sections += DetailSection("Top chart playlists", items = charts.second)
            if (charts.first.isNotEmpty()) sections += DetailSection("Top artists", items = charts.first)
        }
        shelves.forEach { shelf ->
            if (shelf.items.isNotEmpty() || shelf.tracks.isNotEmpty()) {
                sections += DetailSection(
                    title = shelf.title,
                    items = shelf.items,
                    tracks = shelf.tracks,
                )
                if (tracks.isEmpty() && shelf.tracks.isNotEmpty()) {
                    tracks = shelf.tracks
                }
            }
        }

        val thumb = tracks.firstOrNull()?.thumbnailUrl
            ?: sections.firstNotNullOfOrNull { s -> s.items.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl }

        DetailPage(
            id = browseId,
            kind = MediaKind.BROWSE,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumb,
            tracks = tracks,
            sections = sections,
        )
    }

    suspend fun search(query: String, filter: SearchFilter = SearchFilter.ALL): SearchResults = coroutineScope {
        val key = query.trim() to filter
        val now = System.currentTimeMillis()
        searchCache[key]?.takeIf { now - it.second < SEARCH_TTL_MS }?.let { return@coroutineScope it.first }

        if (filter == SearchFilter.ALL) {
            val songsDef = async {
                runCatching {
                    YTMusicParser.parseSearch(innerTube.search(query, FILTER_SONGS), SearchFilter.SONGS)
                }.getOrNull()
            }
            val albumsDef = async {
                runCatching {
                    YTMusicParser.parseSearch(innerTube.search(query, FILTER_ALBUMS), SearchFilter.ALBUMS)
                }.getOrNull()
            }
            val artistsDef = async {
                runCatching {
                    YTMusicParser.parseSearch(innerTube.search(query, FILTER_ARTISTS), SearchFilter.ARTISTS)
                }.getOrNull()
            }
            val playlistsDef = async {
                runCatching {
                    YTMusicParser.parseSearch(innerTube.search(query, FILTER_PLAYLISTS), SearchFilter.PLAYLISTS)
                }.getOrNull()
            }
            val communityDef = async {
                runCatching {
                    YTMusicParser.parseSearch(
                        innerTube.search(query, FILTER_COMMUNITY_PLAYLISTS),
                        SearchFilter.COMMUNITY_PLAYLISTS,
                    )
                }.getOrNull()
            }
            val featuredDef = async {
                runCatching {
                    YTMusicParser.parseSearch(
                        innerTube.search(query, FILTER_FEATURED_PLAYLISTS),
                        SearchFilter.FEATURED_PLAYLISTS,
                    )
                }.getOrNull()
            }
            val profilesDef = async {
                runCatching {
                    YTMusicParser.parseSearch(innerTube.search(query, FILTER_PROFILES), SearchFilter.PROFILES)
                }.getOrNull()
            }
            val podcastsDef = async {
                runCatching {
                    YTMusicParser.parseSearch(innerTube.search(query, FILTER_PODCASTS), SearchFilter.PODCASTS)
                }.getOrNull()
            }
            val songsRes = songsDef.await()
            val albumsRes = albumsDef.await()
            val artistsRes = artistsDef.await()
            val playlistsRes = playlistsDef.await()
            val communityRes = communityDef.await()
            val featuredRes = featuredDef.await()
            val profilesRes = profilesDef.await()
            val podcastsRes = podcastsDef.await()
            val combined = SearchResults(
                query = query,
                tracks = songsRes?.tracks.orEmpty().distinctBy { it.id },
                albums = albumsRes?.albums.orEmpty().distinctBy { it.id },
                artists = artistsRes?.artists.orEmpty().distinctBy { it.id },
                playlists = playlistsRes?.playlists.orEmpty().distinctBy { it.id },
                communityPlaylists = communityRes?.playlists.orEmpty().distinctBy { it.id },
                featuredPlaylists = featuredRes?.playlists.orEmpty().distinctBy { it.id },
                profiles = profilesRes?.artists.orEmpty().distinctBy { it.id },
                podcasts = podcastsRes?.playlists.orEmpty().distinctBy { it.id },
            )
            if (searchCache.size >= 120) searchCache.clear()
            searchCache[key] = combined to System.currentTimeMillis()
            return@coroutineScope combined
        }

        val params = when (filter) {
            SearchFilter.ALL -> null
            SearchFilter.SONGS -> FILTER_SONGS
            SearchFilter.ALBUMS -> FILTER_ALBUMS
            SearchFilter.ARTISTS -> FILTER_ARTISTS
            SearchFilter.PLAYLISTS -> FILTER_PLAYLISTS
            SearchFilter.COMMUNITY_PLAYLISTS -> FILTER_COMMUNITY_PLAYLISTS
            SearchFilter.FEATURED_PLAYLISTS -> FILTER_FEATURED_PLAYLISTS
            SearchFilter.PROFILES -> FILTER_PROFILES
            SearchFilter.PODCASTS -> FILTER_PODCASTS
        }
        val root = innerTube.search(query, params)
        val parsed = YTMusicParser.parseSearch(root, filter)
        val results = SearchResults(
            query = query,
            tracks = parsed.tracks,
            albums = parsed.albums,
            artists = parsed.artists,
            playlists = if (filter == SearchFilter.PODCASTS) emptyList() else parsed.playlists,
            podcasts = if (filter == SearchFilter.PODCASTS) parsed.playlists else emptyList(),
        )
        if (searchCache.size >= 120) searchCache.clear()
        searchCache[key] = results to System.currentTimeMillis()
        results
    }

    suspend fun suggestions(query: String): List<String> {
        if (query.isBlank()) return emptyList()
        return runCatching { YTMusicParser.parseSuggestions(innerTube.suggestions(query)) }
            .getOrDefault(emptyList())
    }

    /** Reuses a recently opened page so going back to a list is instant. */
    private suspend fun cachedPage(
        kind: String,
        id: String,
        load: suspend () -> DetailPage,
    ): DetailPage {
        val key = kind to id
        val now = System.currentTimeMillis()
        pageCache[key]?.takeIf { now - it.second < PAGE_TTL_MS }?.let { return it.first }
        val page = load()
        if (pageCache.size >= 40) pageCache.clear()
        pageCache[key] = page to System.currentTimeMillis()
        return page
    }

    fun invalidatePlaylistCache(playlistId: String) {
        val bare = playlistId.removePrefix("VL")
        pageCache.remove("playlist" to playlistId)
        pageCache.remove("playlist" to bare)
        pageCache.remove("playlist" to "VL$bare")
    }

    suspend fun album(albumId: String): DetailPage = cachedPage("album", albumId) {
        val root = innerTube.browse(albumId)
        YTMusicParser.parseAlbum(root, albumId)
    }

    suspend fun playlist(playlistId: String): DetailPage = cachedPage("playlist", playlistId) {
        val bare = playlistId.removePrefix("VL")
        val candidates = if (bare.startsWith("MPSP", ignoreCase = true)) {
            listOf(bare, "VL$bare").distinct()
        } else {
            listOf("VL$bare", bare).distinct()
        }
        var fallback: DetailPage? = null
        for (browseId in candidates) {
            val root = runCatching { innerTube.browse(browseId) }.getOrNull() ?: continue
            val page = runCatching { YTMusicParser.parsePlaylist(root, playlistId) }.getOrNull() ?: continue
            if (page.tracks.isNotEmpty()) {
                // Long playlists arrive in pages of ~100; keep asking for the
                // next batch so the whole playlist is visible.
                val full = page.copy(tracks = withContinuations(root, page.tracks))
                saveOfflinePlaylist(full)
                updatePlaylistTrackCount(playlistId, full.tracks.size)
                return@cachedPage full
            }
            fallback = page
        }
        fallback?.also {
            saveOfflinePlaylist(it)
            updatePlaylistTrackCount(playlistId, it.tracks.size)
        }
            ?: loadOfflinePlaylist(playlistId)?.also { updatePlaylistTrackCount(playlistId, it.tracks.size) }
            ?: throw MusicApiException("Couldn't load this playlist")
    }

    /**
     * Imports a playlist from a pasted Spotify or YouTube Music link.
     *
     * YouTube Music playlists are read directly. Spotify has no keyless public
     * playlist API, so its public embed page is read for the track list and
     * every song is then matched to a YouTube Music song. [onProgress] reports
     * matching progress so a long Spotify playlist can show a live count.
     */
    data class PlaylistAnalysis(
        val title: String,
        val source: String,
        val privacy: String,
        val isSpotify: Boolean,
        val coverUrl: String? = null,
        val spotifyTracks: List<SpotifyTrack> = emptyList(),
        val externalTracks: List<ExternalTrack> = emptyList(),
        val tracks: List<Track> = emptyList(),
    ) {
        val trackCount: Int
            get() = when {
                isSpotify -> spotifyTracks.size
                externalTracks.isNotEmpty() -> externalTracks.size
                else -> tracks.size
            }
        val totalDurationMs: Long
            get() = when {
                isSpotify -> spotifyTracks.sumOf { it.durationMs.coerceAtLeast(0L) }
                externalTracks.isNotEmpty() -> externalTracks.sumOf { it.durationMs.coerceAtLeast(0L) }
                else -> tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
            }
    }

    fun analyzePlaylistText(
        text: String,
        title: String = "Imported playlist",
        fileName: String? = null,
    ): PlaylistAnalysis {
        val parsed = externalImporters.parseTextOrFile(text, title, fileName)
        return PlaylistAnalysis(
            title = parsed.title,
            source = parsed.source,
            privacy = "Local",
            isSpotify = false,
            externalTracks = parsed.tracks,
        )
    }

    suspend fun analyzePlaylist(rawUrl: String): PlaylistAnalysis {
        val value = rawUrl.trim()
        if (value.isBlank()) {
            throw MusicApiException("Paste a playlist link.")
        }

        if (value.contains("spotify", ignoreCase = true) ||
            value.startsWith("spotify:", ignoreCase = true) ||
            spotifyPlaylists.parseTarget(value) != null
        ) {
            val spotify = spotifyPlaylists.playlist(value)
            if (spotify.tracks.isEmpty()) {
                throw MusicApiException("That Spotify playlist is empty or private.")
            }
            return PlaylistAnalysis(
                title = spotify.name.ifBlank { "Imported playlist" },
                source = "Spotify",
                privacy = "Public",
                isSpotify = true,
                coverUrl = spotify.coverUrl,
                spotifyTracks = spotify.tracks,
            )
        }

        if (externalImporters.isAppleMusicUrl(value) ||
            externalImporters.isDeezerUrl(value) ||
            externalImporters.isTidalUrl(value) ||
            externalImporters.isAmazonMusicUrl(value)
        ) {
            val external = externalImporters.importFromLink(value)
            if (external.tracks.isEmpty()) {
                throw MusicApiException("That ${external.source} playlist is empty or unavailable.")
            }
            return PlaylistAnalysis(
                title = external.title.ifBlank { "Imported playlist" },
                source = external.source,
                privacy = "Public",
                isSpotify = false,
                coverUrl = external.coverUrl,
                externalTracks = external.tracks,
            )
        }

        val id = youtubePlaylistId(value)
            ?: throw MusicApiException("Couldn't find a playlist ID in that link.")
        val page = playlist(id)
        if (page.tracks.isEmpty()) {
            throw MusicApiException("That playlist is empty or private.")
        }
        val privacyLabel = page.privacy
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.lowercase()
            ?.replaceFirstChar { it.uppercase() }
            ?: "Public"
        return PlaylistAnalysis(
            title = page.title.ifBlank { "Imported playlist" },
            source = "YouTube Music",
            privacy = privacyLabel,
            isSpotify = false,
            coverUrl = page.thumbnailUrl,
            tracks = page.tracks,
        )
    }

    suspend fun completePlaylistImport(
        analysis: PlaylistAnalysis,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): ImportedPlaylist {
        if (analysis.isSpotify) {
            val tracks = resolveSpotifyTracks(analysis.spotifyTracks, onProgress)
            if (tracks.isEmpty()) {
                throw MusicApiException("Couldn't match any songs from that Spotify playlist.")
            }
            return ImportedPlaylist(title = analysis.title, tracks = tracks, coverUrl = analysis.coverUrl)
        }
        if (analysis.externalTracks.isNotEmpty()) {
            val tracks = resolveExternalTracks(analysis.externalTracks, onProgress)
            if (tracks.isEmpty()) {
                throw MusicApiException("Couldn't match any songs from that ${analysis.source} playlist.")
            }
            return ImportedPlaylist(title = analysis.title, tracks = tracks, coverUrl = analysis.coverUrl)
        }
        return ImportedPlaylist(title = analysis.title, tracks = analysis.tracks, coverUrl = analysis.coverUrl)
    }

    private suspend fun resolveExternalTracks(
        songs: List<ExternalTrack>,
        onProgress: (done: Int, total: Int) -> Unit,
    ): List<Track> = coroutineScope {
        val total = songs.size
        val gate = Semaphore(6)
        var done = 0
        val progressLock = Mutex()

        songs.map { song ->
            async(Dispatchers.IO) {
                gate.withPermit {
                    val match = when {
                        !song.videoId.isNullOrBlank() && song.title.isNotBlank() -> Track(
                            id = song.videoId,
                            title = song.title,
                            artist = song.artist,
                            durationMs = song.durationMs,
                            thumbnailUrl = "https://i.ytimg.com/vi/${song.videoId}/hqdefault.jpg",
                        )
                        !song.videoId.isNullOrBlank() -> Track(
                            id = song.videoId,
                            title = song.videoId,
                            artist = song.artist,
                            durationMs = song.durationMs,
                            thumbnailUrl = "https://i.ytimg.com/vi/${song.videoId}/hqdefault.jpg",
                        )
                        else -> runCatching {
                            matchSpotifyTrack(SpotifyTrack(song.title, song.artist, song.durationMs))
                        }.getOrNull()
                    }
                    progressLock.withLock {
                        done++
                        onProgress(done, total)
                    }
                    match
                }
            }
        }.awaitAll().filterNotNull().distinctBy { it.id }
    }

    suspend fun importPlaylist(
        rawUrl: String,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): ImportedPlaylist {
        val analysis = analyzePlaylist(rawUrl)
        return completePlaylistImport(analysis, onProgress)
    }

    /** Searches YouTube Music for each Spotify song, preserving playlist order. */
    private suspend fun resolveSpotifyTracks(
        songs: List<SpotifyTrack>,
        onProgress: (done: Int, total: Int) -> Unit,
    ): List<Track> = coroutineScope {
        val total = songs.size
        val gate = Semaphore(6)
        var done = 0
        val progressLock = Mutex()

        songs.map { song ->
            async(Dispatchers.IO) {
                gate.withPermit {
                    val match = runCatching { matchSpotifyTrack(song) }.getOrNull()
                    progressLock.withLock {
                        done++
                        onProgress(done, total)
                    }
                    match
                }
            }
        }.awaitAll().filterNotNull().distinctBy { it.id }
    }

    private suspend fun matchSpotifyTrack(song: SpotifyTrack): Track? {
        val title = song.title.trim()
        if (title.isBlank()) return null
        val artist = song.artist.trim()
        val cleanTitle = cleanTrackTitleForSearch(title)
        val primaryArtist = primaryArtistForSearch(artist)

        // TuneMyMusic-style multi-pass search:
        // 1. Exact "Title Artist" in Songs
        // 2. Cleaned "Title PrimaryArtist" in Songs (strips feat., remastered, radio edit)
        // 3. Cleaned "Title PrimaryArtist" in All (catches covers, remixes, videos, OSTs)
        // 4. Cleaned "Title" in All
        val passes = buildList<Pair<String, Boolean>> {
            val exactQuery = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
            add(exactQuery to true)
            val cleanQuery = listOf(cleanTitle, primaryArtist).filter { it.isNotBlank() }.joinToString(" ")
            if (cleanQuery.isNotBlank() && !cleanQuery.equals(exactQuery, ignoreCase = true)) {
                add(cleanQuery to true)
            }
            if (cleanQuery.isNotBlank()) {
                add(cleanQuery to false)
            }
            if (cleanTitle.isNotBlank() && primaryArtist.isNotBlank()) {
                add(cleanTitle to false)
            }
        }

        val collected = mutableListOf<Track>()
        for ((query, songsOnly) in passes) {
            var res: List<Track>? = null
            for (attempt in 1..2) {
                res = runCatching {
                    if (songsOnly) {
                        search(query, SearchFilter.SONGS).tracks
                    } else {
                        YTMusicParser.parseTracks(innerTube.search(query, null))
                    }
                }.getOrNull()
                if (res != null) break
                delay(250L * attempt)
            }
            val found = res.orEmpty()
            if (found.isEmpty()) continue
            collected += found

            val probe = Track(
                id = "",
                title = cleanTitle.ifBlank { title },
                artist = primaryArtist.ifBlank { artist },
                durationMs = song.durationMs,
            )
            val candidates = found.map { result ->
                result to ArtworkCandidate(
                    title = result.title,
                    artist = result.artist,
                    album = result.album,
                    durationMs = result.durationMs,
                    artworkUrl = result.thumbnailUrl.orEmpty(),
                )
            }
            MusicArtworkMatch.best(probe, candidates.map { it.second })?.let { best ->
                return candidates.first { it.second === best }.first
            }
            val scored = candidates
                .map { it.first to MusicArtworkMatch.score(probe, it.second) }
                .maxByOrNull { it.second }
            if (scored != null && scored.second >= 25) {
                return scored.first
            }
        }

        return collected.firstOrNull()
    }

    private fun cleanTrackTitleForSearch(raw: String): String = raw
        .replace(Regex("""\s*[\(\[]\s*(?:feat\.?|ft\.?|featuring)\b[^\)\]]*[\)\]]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s*[\(\[]\s*(?:remaster(?:ed)?|radio edit|explicit|clean|album version|single version|bonus track|live|deluxe)[^\)\]]*[\)\]]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s+-\s+(?:remaster(?:ed)?|radio edit|single version|bonus track).*$""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s+"""), " ")
        .trim()

    private fun primaryArtistForSearch(raw: String): String = raw
        .split(Regex("""\s*(?:,|&|\bfeat\.?\b|\bft\.?\b|\bwith\b)\s*""", RegexOption.IGNORE_CASE))
        .firstOrNull { it.isNotBlank() }
        ?.trim()
        .orEmpty()

    /** Reads a playlist id from a YouTube link, or accepts a bare id. */
    internal fun youtubePlaylistId(raw: String): String? = playlistIdFromLink(raw)

    /** Appends every continuation row to [initial], with retry/backoff for large playlists. */
    private suspend fun withContinuations(
        firstPage: JsonObject,
        initial: List<Track>,
        max: Int = 10_000,
    ): List<Track> {
        val tracks = initial.toMutableList()
        var token = YTMusicParser.nextContinuation(firstPage)
        var rounds = 0
        while (token != null && tracks.size < max && rounds < 200) {
            var next: JsonObject? = null
            for (attempt in 1..3) {
                next = runCatching { innerTube.browseContinuation(token) }.getOrNull()
                if (next != null) break
                if (attempt < 3) delay(400L * attempt)
            }
            if (next == null) break
            val more = YTMusicParser.parseTracks(next)
            if (more.isNotEmpty()) {
                tracks += more
            }
            val nextToken = YTMusicParser.nextContinuation(next)
            if (nextToken.isNullOrBlank() || nextToken == token) break
            token = nextToken
            rounds++
        }
        return tracks.distinctBy { it.setVideoId ?: it.id }
    }

    /** High-resolution square cover art for an album, or null when unavailable. */
    suspend fun albumArtwork(albumId: String): String? {
        albumArtCache[albumId]?.let { return it }
        // Lock per album instead of around the whole cache: resolving covers
        // for a screen full of tracks then happens in parallel.
        val mutex = albumArtLocks.getOrPut(albumId) { Mutex() }
        return mutex.withLock {
            albumArtCache[albumId]?.let { return@withLock it }
            val url = runCatching { album(albumId).thumbnailUrl }.getOrNull()
                ?.let(com.meoify.music.data.remote.Artwork::songArt)
            if (!url.isNullOrBlank()) {
                if (albumArtCache.size > 400) albumArtCache.clear()
                if (albumArtLocks.size > 400) albumArtLocks.clear()
                albumArtCache[albumId] = url
            }
            url
        }
    }

    /**
     * Square album artwork for a song from a music catalogue.
     *
     * Spotify is tried first; Apple's public catalogue is the keyless backup
     * when Spotify search is unavailable or rate limited. If neither has a
     * match, YouTube Music itself is searched for the song and only a result
     * carrying real album art is used. A music-video frame is never returned.
     */
    suspend fun musicArtwork(track: Track): String? = coroutineScope {
        // Spotify and Apple are independent catalogues. Searching both at once
        // halves the wait when the first one has no match; Spotify's cover still
        // wins whenever both find one.
        val spotify = async(Dispatchers.IO) { runCatching { spotifyArtwork.cover(track) }.getOrNull() }
        val apple = async(Dispatchers.IO) { runCatching { appleArtwork.cover(track) }.getOrNull() }

        spotify.await()?.takeIf { it.isNotBlank() }?.let { return@coroutineScope it }
        apple.await()?.takeIf { it.isNotBlank() }?.let { return@coroutineScope it }
        // Last chance: YouTube Music's own catalogue, never a video frame.
        runCatching { youTubeArtwork(track) }.getOrNull()
    }

    /**
     * Finds album art from a YouTube Music search result.
     *
     * Search and library rows can be video uploads whose thumbnail is a video
     * still. Their title and uploader still name the song and artist, so the
     * catalogue is searched again and only results with square cover art are
     * kept. The relaxed match below lets a video title such as
     * `Kesariya - Arijit Singh Live` use the studio cover, while reaction
     * videos, podcasts and long compilations are still rejected.
     */
    private suspend fun youTubeArtwork(track: Track): String? = runCatching {
        if (track.durationMs > 20 * 60_000L) return@runCatching null
        val core = MusicArtworkMatch.coreTitle(track.title)
            .ifBlank { track.title }
        if (core.isBlank()) return@runCatching null

        val sameTitle = MusicArtworkMatch.normalize(core) ==
            MusicArtworkMatch.normalize(track.title)
        val withArtist = listOf(core, track.artist)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val queries = buildList {
            if (!sameTitle) add(core)
            add(withArtist)
            if (sameTitle) add(core)
        }.filter { it.isNotBlank() }
            .distinctBy { MusicArtworkMatch.normalize(it) }

        val candidates = mutableListOf<ArtworkCandidate>()
        for (query in queries) {
            val results = runCatching { search(query, SearchFilter.SONGS) }.getOrNull() ?: continue
            candidates += results.tracks.mapNotNull { result ->
                val cover = Artwork.songArt(result.thumbnailUrl)
                    ?: return@mapNotNull null
                ArtworkCandidate(
                    title = result.title,
                    artist = result.artist,
                    album = result.album,
                    durationMs = result.durationMs,
                    artworkUrl = cover,
                )
            }
            if (candidates.isNotEmpty()) break
        }
        if (candidates.isEmpty()) return@runCatching null

        MusicArtworkMatch.best(track, candidates)?.let {
            return@runCatching it.artworkUrl
        }

        val titleText = MusicArtworkMatch.words(track.title)
        val fullText = MusicArtworkMatch.words(
            track.title + " " + track.artist,
        )
        candidates.firstOrNull { candidate ->
            val candidateTitle = MusicArtworkMatch.normalize(candidate.title)
            val candidateArtist = MusicArtworkMatch.normalize(candidate.artist)
            candidateTitle.isNotBlank() &&
                candidateArtist.isNotBlank() &&
                titleText.containsPhrase(candidateTitle) &&
                fullText.containsArtistPhrase(candidateArtist) &&
                durationsFit(track.durationMs, candidate.durationMs)
        }?.artworkUrl
    }.getOrNull()

    private fun String.containsPhrase(phrase: String): Boolean =
        " $this ".contains(" $phrase ")

    /** True when an artist's name (or a two-word part of it) appears in [text]. */
    private fun String.containsArtistPhrase(artist: String): Boolean {
        val tokens = artist.split(' ').filter { it.isNotBlank() }
        if (tokens.isEmpty()) return false
        if (tokens.size == 1) return " $this ".contains(" ${tokens[0]} ")
        return tokens.windowed(2).any { (first, second) ->
            " $this ".contains(" $first $second ")
        }
    }

    private fun durationsFit(first: Long, second: Long): Boolean =
        first <= 0L || second <= 0L || kotlin.math.abs(first - second) <= 300_000L

    /**
     * The playlists saved in the signed-in person's YouTube Music library.
     * `FEmusic_liked_playlists` is the dedicated page; `FEmusic_library_landing`
     * is the fallback for accounts where the first page is empty or prompts for
     * sign-in. Returns an empty list when nobody is signed in.
     */
    suspend fun libraryPlaylists(): List<MediaCard> = browseLibrarySection(
        sources = listOf("FEmusic_liked_playlists", "FEmusic_library_landing"),
        parse = YTMusicParser::parseLibraryPlaylists,
    )

    suspend fun libraryAlbums(): List<MediaCard> = browseLibrarySection(
        sources = listOf("FEmusic_liked_albums", "FEmusic_library_landing"),
        parse = YTMusicParser::parseLibraryAlbums,
    )

    suspend fun libraryArtists(): List<MediaCard> = browseLibrarySection(
        sources = listOf(
            "FEmusic_library_corpus_track_artists",
            "FEmusic_library_corpus_artists",
            "FEmusic_library_landing",
        ),
        parse = YTMusicParser::parseLibraryArtists,
    )

    private suspend fun browseLibrarySection(
        sources: List<String>,
        parse: (kotlinx.serialization.json.JsonObject) -> List<MediaCard>,
    ): List<MediaCard> {
        if (!cookiesPresent) return emptyList()
        for (source in sources) {
            val root = runCatching { innerTube.browse(source) }.getOrNull() ?: continue
            val items = parse(root).toMutableList()
            if (items.isEmpty()) continue

            var token = YTMusicParser.nextContinuation(root)
            var rounds = 0
            while (token != null && items.size < 200 && rounds < 10) {
                val next = runCatching { innerTube.browseContinuation(token) }.getOrNull() ?: break
                val more = parse(next)
                if (more.isEmpty()) break
                items += more
                token = YTMusicParser.nextContinuation(next)
                rounds++
            }
            return items.distinctBy { it.id }
        }
        return emptyList()
    }

    suspend fun artist(artistId: String): DetailPage = cachedPage("artist", artistId) {
        val root = innerTube.browse(artistId)
        YTMusicParser.parseArtist(root, artistId)
    }

    suspend fun lyrics(videoId: String): String? {
        return lyricsCache[videoId]?.let { return it }
        val next = innerTube.next(videoId)
        val lyricsId = next.findAll("browseId").mapNotNull { it.toString().trim('"') }
            .firstOrNull { it.startsWith("MPLYt") }
            ?: return null
        val root = innerTube.browse(lyricsId)
        val text = YTMusicParser.parseLyrics(root) ?: return null
        if (lyricsCache.size > 30) lyricsCache.clear()
        lyricsCache[videoId] = text
        return text
    }

    suspend fun trackLyrics(track: Track): com.meoify.music.data.remote.TrackLyrics {
        val provider = runCatching {
            settings?.settings?.value?.lyricsProvider
                ?.let { com.meoify.music.data.remote.LyricsProvider.valueOf(it) }
        }.getOrNull() ?: com.meoify.music.data.remote.LyricsProvider.AUTO
        val lrc = runCatching { lyricsApi.load(track, provider) }.getOrDefault(com.meoify.music.data.remote.TrackLyrics())
        if (!lrc.isEmpty) {
            saveOfflineLyrics(track.id, lrc)
            return lrc
        }
        val fallback = runCatching { lyrics(track.id) }.getOrNull()
        if (!fallback.isNullOrBlank()) {
            val plain = com.meoify.music.data.remote.TrackLyrics(plain = fallback)
            saveOfflineLyrics(track.id, plain)
            return plain
        }
        return loadOfflineLyrics(track.id) ?: com.meoify.music.data.remote.TrackLyrics()
    }

    private val offlineJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun safeKey(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun saveOfflineLyrics(trackId: String, lyrics: com.meoify.music.data.remote.TrackLyrics) {
        val base = offlineDir ?: return
        if (lyrics.isEmpty) return
        runCatching {
            val dir = File(base, "offline_lyrics").apply { mkdirs() }
            File(dir, "${safeKey(trackId)}.json").writeText(offlineJson.encodeToString(lyrics))
        }
    }

    private fun loadOfflineLyrics(trackId: String): com.meoify.music.data.remote.TrackLyrics? {
        val base = offlineDir ?: return null
        return runCatching {
            val file = File(File(base, "offline_lyrics"), "${safeKey(trackId)}.json")
            if (!file.exists()) return null
            offlineJson.decodeFromString<com.meoify.music.data.remote.TrackLyrics>(file.readText())
        }.getOrNull()
    }

    private fun saveOfflinePlaylist(page: DetailPage) {
        val base = offlineDir ?: return
        if (page.tracks.isEmpty()) return
        runCatching {
            val dir = File(base, "offline_playlists").apply { mkdirs() }
            val bare = page.id.removePrefix("VL")
            File(dir, "${safeKey(bare)}.json").writeText(offlineJson.encodeToString(page))
        }
    }

    fun loadOfflinePlaylist(playlistId: String): DetailPage? {
        val base = offlineDir ?: return null
        return runCatching {
            val bare = playlistId.removePrefix("VL")
            val file = File(File(base, "offline_playlists"), "${safeKey(bare)}.json")
            if (!file.exists()) return null
            offlineJson.decodeFromString<DetailPage>(file.readText())
        }.getOrNull()
    }

    suspend fun relatedTracks(track: Track): List<Track> = runCatching {
        val results = search("${track.artist} ${track.title}", SearchFilter.SONGS)
        results.tracks.filterNot { it.id == track.id }.take(20)
    }.getOrDefault(emptyList())

    /**
     * Songs that belong with [track], taken from YouTube Music's own radio mix
     * for that song. The seed is left out so the result can be appended
     * directly as the "what plays next" queue after search playback.
     */
    suspend fun radioQueue(track: Track, limit: Int = 25): List<Track> = runCatching {
        val root = innerTube.next(track.id, "RDAMVM${track.id}")
        YTMusicParser.parseRadioQueue(root)
            .filterNot { it.id == track.id }
            .distinctBy { it.id }
            .take(limit)
    }.getOrDefault(emptyList())

    /**
     * Reads the signed-in account from YouTube Music. Returns null when we
     * are not signed in or the response did not carry an account section.
     */
    suspend fun account(): com.meoify.music.data.model.AccountInfo? {
        if (!cookiesPresent) return null
        val info = runCatching {
            com.meoify.music.data.remote.YTMusicParser.parseAccount(innerTube.accountMenu())
        }.getOrNull()
        if (info != null && settings != null) {
            // Replace the placeholder written during sign-in with the real
            // account name once YouTube Music exposes it. Existing installs get
            // repaired the next time the profile is loaded.
            settings.setAccountName(com.meoify.music.data.model.AccountInfo.realName(info))
            settings.setAccountAvatarUrl(info.avatarUrl)
        }
        return info
    }

    /** True when the app currently holds YouTube Music cookies. */
    val signedIn: Boolean get() = cookiesPresent

    /**
     * How many songs the account has played recently. YouTube Music exposes
     * this as the History page; we only need the number for the profile card.
     */
    suspend fun playedCount(limit: Int = 500): Int {
        if (!cookiesPresent) return 0
        return runCatching {
            val root = innerTube.browse("FEmusic_history")
            val ids = LinkedHashSet(YTMusicParser.historyVideoIds(root))
            var token = YTMusicParser.nextContinuation(root)
            var rounds = 0
            while (token != null && ids.size < limit && rounds < 5) {
                val next = runCatching { innerTube.browseContinuation(token) }.getOrNull()
                    ?: break
                ids += YTMusicParser.historyVideoIds(next)
                token = YTMusicParser.nextContinuation(next)
                rounds++
            }
            ids.size
        }.getOrDefault(0)
    }

    /**
     * Songs in the account's Liked music playlist, newest first. Returns null
     * when the request failed so callers can avoid overwriting a good mirror
     * with an empty list.
     */
    suspend fun likedSongs(limit: Int = 10_000): List<Track>? {
        if (!cookiesPresent) return null
        return runCatching {
            val root = innerTube.browse("VLLM")
            withContinuations(root, YTMusicParser.parseTracks(root), max = limit)
                .take(limit)
        }.getOrNull()
    }

    /**
     * All songs saved in the signed-in person's YouTube Music library
     * (`FEmusic_liked_videos`, falling back to `VLLM`).
     */
    suspend fun librarySongs(limit: Int = 10_000): List<Track>? {
        if (!cookiesPresent) return null
        val fromLibrary = runCatching {
            val root = innerTube.browse("FEmusic_liked_videos")
            withContinuations(root, YTMusicParser.parseTracks(root), max = limit)
                .take(limit)
        }.getOrNull()?.takeIf { it.isNotEmpty() }
        return fromLibrary ?: likedSongs(limit)
    }

    suspend fun setSongLiked(videoId: String, liked: Boolean): Boolean {
        if (!cookiesPresent) return false
        return runCatching { innerTube.rateSong(videoId, liked) }.getOrDefault(false)
    }

    suspend fun setPlaylistSaved(playlistId: String, saved: Boolean): Boolean {
        if (!cookiesPresent) return false
        return runCatching { innerTube.ratePlaylist(playlistId, saved) }.getOrDefault(false)
    }

    suspend fun createPlaylist(
        title: String,
        videoIds: List<String> = emptyList(),
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): String? {
        if (!cookiesPresent) return null
        return runCatching { innerTube.createPlaylist(title, videoIds, onProgress) }.getOrNull()
    }

    suspend fun deletePlaylist(playlistId: String): Boolean {
        if (!cookiesPresent) return false
        return runCatching { innerTube.deletePlaylist(playlistId) }.getOrDefault(false)
    }

    fun removeTrackFromCachedPlaylist(playlistId: String, trackId: String) {
        val bareId = playlistId.removePrefix("VL")
        var updatedCount: Int? = null
        listOf("playlist" to bareId, "playlist" to "VL$bareId").forEach { key ->
            val cached = pageCache[key] ?: return@forEach
            val updated = cached.first.copy(
                tracks = cached.first.tracks.filterNot { it.id == trackId },
            )
            updatedCount = updated.tracks.size
            pageCache[key] = updated to cached.second
        }
        val count = updatedCount ?: _playlistTrackCounts.value[bareId]?.let { (it - 1).coerceAtLeast(0) }
        if (count != null) {
            updatePlaylistTrackCount(bareId, count)
        }
    }

    suspend fun removeSongFromPlaylist(
        playlistId: String,
        videoId: String,
        setVideoId: String? = null,
    ): Pair<Boolean, String> {
        if (!cookiesPresent) return false to "not signed in"
        val fresh = runCatching {
            val bare = playlistId.removePrefix("VL")
            val root = innerTube.browse("VL$bare")
            YTMusicParser.parseTracks(root).firstOrNull { it.id == videoId }?.setVideoId
        }.getOrNull()
        val ids = listOfNotNull(fresh, setVideoId)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val reasons = mutableListOf<String>()
        for (id in ids) {
            val (ok, reason) = runCatching { innerTube.removeFromPlaylist(playlistId, videoId, id) }
                .getOrDefault(false to "exception")
            if (ok) {
                val bareId = playlistId.removePrefix("VL")
                pageCache.remove("playlist" to bareId)
                pageCache.remove("playlist" to "VL$bareId")
                return true to (reason.ifBlank { "ok (setVideoId=$id)" })
            }
            reasons += "$id -> $reason"
        }
        val (ok, reason) = runCatching { innerTube.removeFromPlaylist(playlistId, videoId, null) }
            .getOrDefault(false to "exception")
        if (ok) {
            val bareId = playlistId.removePrefix("VL")
            pageCache.remove("playlist" to bareId)
            pageCache.remove("playlist" to "VL$bareId")
            return true to (reason.ifBlank { "ok (no setVideoId)" })
        }
        reasons += "none -> $reason"
        return false to reasons.joinToString(" ; ")
    }

    suspend fun renamePlaylist(playlistId: String, title: String): Boolean {
        if (!cookiesPresent) return false
        return runCatching { innerTube.renamePlaylist(playlistId, title) }.getOrDefault(false)
    }

    /**
     * Saves the editable metadata of an owned playlist. Comment settings are
     * sent separately because YouTube Music exposes them inconsistently; a
     * rejected comment policy must not discard a saved title or privacy change.
     */
    suspend fun editPlaylist(
        playlistId: String,
        title: String? = null,
        description: String? = null,
        privacy: String? = null,
        comments: String? = null,
        coverPath: String? = null,
    ): Boolean {
        if (!cookiesPresent) return false
        val saved = runCatching {
            innerTube.editPlaylist(playlistId, title, description, privacy)
        }.getOrDefault(false)
        val commentsSaved = if (comments != null) {
            runCatching { innerTube.setPlaylistComments(playlistId, comments) }.getOrDefault(false)
        } else {
            false
        }
        val coverSaved = if (!coverPath.isNullOrBlank()) {
            val bytes = withContext(Dispatchers.IO) { readCoverJpegBytes(coverPath) }
            if (bytes != null) {
                runCatching { innerTube.setPlaylistCover(playlistId, bytes) }.getOrDefault(false)
            } else {
                false
            }
        } else {
            false
        }
        if (saved || commentsSaved || coverSaved) {
            val bareId = playlistId.removePrefix("VL")
            pageCache.remove("playlist" to bareId)
            pageCache.remove("playlist" to "VL$bareId")
        }
        val metadataOk = saved || commentsSaved
        return if (!coverPath.isNullOrBlank()) metadataOk && coverSaved else metadataOk
    }

    private fun readCoverJpegBytes(path: String): ByteArray? = runCatching {
        val file = File(path)
        if (!file.exists()) return null
        val decoded = BitmapFactory.decodeFile(file.absolutePath)
        if (decoded != null) {
            val maxDim = 1600
            val scale = minOf(
                1f,
                maxDim.toFloat() / decoded.width.coerceAtLeast(1),
                maxDim.toFloat() / decoded.height.coerceAtLeast(1),
            )
            val bitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                decoded
            }
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                if (bitmap !== decoded) bitmap.recycle()
                decoded.recycle()
                out.toByteArray()
            }
        } else {
            file.readBytes()
        }
    }.getOrNull()

    suspend fun addSongToPlaylist(playlistId: String, videoId: String): Boolean {
        if (!cookiesPresent) return false
        return runCatching { innerTube.addToPlaylist(playlistId, videoId) }.getOrDefault(false)
    }

    /**
     * Per-play YouTube tracking URL for the signed-in account, or null when
     * not signed in. Used only to register listens in YouTube Music history.
     */
    suspend fun historyPlayback(videoId: String): InnerTube.HistoryPlayback? {
        if (!cookiesPresent) return null
        return runCatching { innerTube.historyPlayback(videoId) }.getOrNull()
    }

    /** Sends the history ping. Returns the HTTP status, or 0 on an invalid URL. */
    suspend fun submitHistoryPlayback(
        trackingBaseUrl: String,
        cpn: String,
        visitorData: String? = null,
    ): Int = runCatching {
        innerTube.submitHistoryPlayback(trackingBaseUrl, cpn, visitorData)
    }.getOrDefault(0)

    private val lyricsCache = mutableMapOf<String, String>()

    /**
     * Recently played tracks from the signed-in YouTube Music account's
     * History page, newest first.
     */
    suspend fun historyTracks(limit: Int = 30): List<Track> {
        if (!cookiesPresent) return emptyList()
        return runCatching {
            val root = innerTube.browse("FEmusic_history")
            YTMusicParser.parseTracks(root)
                .distinctBy { it.id }
                .take(limit)
        }.getOrDefault(emptyList())
    }

    // --------------------------------------------------------- smart mixes

    /**
     * Builds mood/genre mixes from the person's liked songs. Mood mixes use the
     * catalogue search; artist mixes use YouTube Music's own radio for a liked
     * seed. Nothing is saved here — the caller decides which mixes to keep.
     */
    suspend fun generateSmartMixes(
        liked: List<Track>,
        perMix: Int = 15,
        includeMoods: Boolean = true,
        includeArtists: Boolean = true,
        selectedMoods: List<String> = DEFAULT_MOODS,
        selectedArtists: List<String>? = null,
    ): List<ImportedPlaylist> = supervisorScope {
        if (liked.isEmpty()) return@supervisorScope emptyList()

        val defaultTopArtists = liked
            .mapNotNull { it.artist.trim().takeIf { name -> name.isNotBlank() } }
            .groupingBy { it.lowercase() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key }
        val mixArtists = selectedArtists?.takeIf { it.isNotEmpty() } ?: defaultTopArtists

        val moods = selectedMoods.map { it.trim().lowercase() }.filter { it.isNotBlank() }
        val moodJobs = if (includeMoods) {
            moods.map { mood ->
                async(Dispatchers.IO) {
                    val artist = defaultTopArtists.firstOrNull()
                    val queries = listOfNotNull(
                        artist?.let { "$mood $it" },
                        "$mood hits",
                    )
                    val tracks = queries.firstNotNullOfOrNull { query ->
                        runCatching { search(query, SearchFilter.SONGS) }
                            .getOrNull()?.tracks?.takeIf { it.isNotEmpty() }
                    }.orEmpty().distinctBy { it.id }.take(perMix)
                    if (tracks.isEmpty()) null else ImportedPlaylist(
                        title = "Smart Mix: ${mood.replaceFirstChar { it.uppercaseChar() }}",
                        tracks = tracks,
                    )
                }
            }
        } else {
            emptyList()
        }

        val artistJobs = if (includeArtists) {
            mixArtists.map { artist ->
                async(Dispatchers.IO) {
                    val seed = liked.firstOrNull { it.artist.equals(artist, ignoreCase = true) }
                    val tracks = seed?.let { runCatching { radioQueue(it) }.getOrNull() }
                        .orEmpty().distinctBy { it.id }.take(perMix)
                    if (tracks.isEmpty()) null else ImportedPlaylist(
                        title = "Smart Mix: $artist",
                        tracks = tracks,
                    )
                }
            }
        } else {
            emptyList()
        }

        (moodJobs + artistJobs).awaitAll().filterNotNull()
    }

    private companion object {
        const val HOME_TTL_MS = 5 * 60 * 1000L
        const val SEARCH_TTL_MS = 2 * 60 * 1000L
        const val PAGE_TTL_MS = 5 * 60 * 1000L
        val DEFAULT_MOODS = listOf("Chill", "Party", "Throwback", "Focus", "Romantic", "Workout")
        const val FILTER_SONGS = "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"
        const val FILTER_ALBUMS = "EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D"
        const val FILTER_ARTISTS = "EgWKAQIgAWoKEAkQChAFEAMQBA%3D%3D"
        const val FILTER_PLAYLISTS = "EgWKAQIoAWoKEAkQChAFEAMQBA%3D%3D"
        const val FILTER_COMMUNITY_PLAYLISTS = "EgeKAQQoAEABagoQCRADEAQQBRAK"
        const val FILTER_FEATURED_PLAYLISTS = "EgeKAQQoADgBagoQCRADEAUQChAE"
        const val FILTER_PROFILES = "EgWKAQJYAWoKEAkQChAFEAMQBA%3D%3D"
        const val FILTER_PODCASTS = "EgWKAQJQAWoKEAkQChAFEAMQBA%3D%3D"
    }
}

/**
 * Accepts the links YouTube Music actually shares: query links, browse links
 * (`/browse/VLPL...` and mix ids) and bare playlist ids. The old parser only
 * understood `?list=` and a short prefix allow-list, which rejected browse
 * links and newer id types.
 */
internal fun playlistIdFromLink(raw: String): String? {
    val value = raw.trim()
    if (value.isBlank()) return null

    Regex("[?#&]list=([^&#]+)").find(value)?.let { match ->
        return decodePlaylistId(match.groupValues[1]).takeIf { it.isNotBlank() }
    }
    Regex("/browse/([^/?#]+)").find(value)?.let { match ->
        return decodePlaylistId(match.groupValues[1]).takeIf { it.isNotBlank() }
    }

    val bare = value.substringAfterLast('/').substringBefore('?').substringBefore('#')
    return decodePlaylistId(bare).takeIf(::isYouTubePlaylistId)
}

private fun decodePlaylistId(value: String): String =
    runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value).trim()

private fun isYouTubePlaylistId(id: String): Boolean =
    listOf("PL", "VL", "UU", "FL", "LL", "RD", "OLAK", "MPREb").any(id::startsWith)
