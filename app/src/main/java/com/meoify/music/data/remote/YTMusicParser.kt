package com.meoify.music.data.remote

import com.meoify.music.data.model.DetailPage
import com.meoify.music.data.model.DetailSection
import com.meoify.music.data.model.HomeShelf
import com.meoify.music.data.model.MediaCard
import com.meoify.music.data.model.MediaKind
import com.meoify.music.data.model.Track
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Tolerant parsers for YouTube Music's InnerTube responses.
 *
 * The web client wraps almost everything in nested renderers. We keep parsing
 * deliberately defensive: a missing optional field should never break a screen.
 */
object YTMusicParser {

    // ---------------------------------------------------------------- account

    /**
     * Pulls the signed-in account out of an account/account_menu response.
     * YouTube has shipped at least two layouts for this page, so we look for
     * both the per-item renderer (new) and the header renderer (old).
     */
    fun parseAccount(root: JsonObject): com.meoify.music.data.model.AccountInfo? {
        // YouTube has shipped several account menu shapes. Collect any object
        // that owns one of the known identity fields instead of relying on a
        // single renderer name, so a layout change cannot leave us with a
        // generic placeholder in Listen Together.
        val candidates = buildList {
            addAll(root.findAll("accountItem").mapNotNull { it.asObjectOrNull() })
            addAll(root.findAll("activeAccountHeaderRenderer").mapNotNull { it.asObjectOrNull() })
            addAll(findObjectsWithKey(root, "accountName"))
            addAll(findObjectsWithKey(root, "email"))
        }.distinctBy { it.toString() }

        val holder = candidates.firstOrNull { candidate ->
            listOf("accountName", "name", "title", "email", "emailAddress", "channelHandle")
                .any { key -> candidate[key]?.readText() != null }
        } ?: return null

        val name = listOf("accountName", "name", "title")
            .firstNotNullOfOrNull { holder[it]?.readText() }
        val email = listOf("email", "emailAddress")
            .firstNotNullOfOrNull { holder[it]?.readText() }
        val handle = holder["channelHandle"]?.readText()
        val avatar = holder["accountPhoto"]?.asObjectOrNull()?.findThumbnail()
            ?: holder["avatar"]?.asObjectOrNull()?.findThumbnail()
            ?: holder.findThumbnail()

        if (listOf(name, email, handle, avatar).all { it.isNullOrBlank() }) return null
        return com.meoify.music.data.model.AccountInfo(
            name = name,
            email = email,
            handle = handle,
            avatarUrl = avatar,
        )
    }

    // ------------------------------------------------------------------ home

    fun parseHome(root: JsonObject): Pair<List<Track>, List<MediaCard>> {
        // Home has shipped Quick picks both as a carousel and as a plain
        // musicShelfRenderer, depending on account and region, so read both.
        val carousels = buildList {
            addAll(root.findAll("musicCarouselShelfRenderer").mapNotNull { it.asObjectOrNull() })
            addAll(root.findAll("musicShelfRenderer").mapNotNull { it.asObjectOrNull() })
        }
        val quickPicks = mutableListOf<Track>()
        val cards = mutableListOf<MediaCard>()

        carousels.forEach { carousel ->
            val items = carousel["contents"]?.asArrayOrNull() ?: return@forEach
            val tracks = items.mapNotNull { item ->
                val renderer = item.asObjectOrNull()
                    ?.get("musicResponsiveListItemRenderer")
                    ?.asObjectOrNull()
                renderer?.let { parseTrack(it) }
            }
            if (tracks.size > quickPicks.size) {
                quickPicks.clear()
                quickPicks.addAll(tracks)
            }
            items.forEach { item ->
                item.asObjectOrNull()?.get("musicTwoRowItemRenderer")?.asObjectOrNull()?.let { twoRow ->
                    parseCard(twoRow)?.let { card ->
                        if (card.kind != MediaKind.TRACK) cards.add(card)
                    }
                }
            }
        }

        return quickPicks.take(30) to cards.distinctBy { it.id }.take(20)
    }

    /**
     * Every populated home shelf, in the order YouTube Music sent it. Reading
     * the server's own heading keeps every title on screen even when an older
     * hardcoded section happens to be empty.
     */
    fun parseHomeShelves(root: JsonObject): List<HomeShelf> {
        val shelves = mutableListOf<HomeShelf>()

        root.findAll("musicCarouselShelfRenderer").forEach { element ->
            val carousel = element.asObjectOrNull() ?: return@forEach
            val header = carousel["header"]?.asObjectOrNull()
                ?.get("musicCarouselShelfBasicHeaderRenderer")?.asObjectOrNull()
            val title = header?.get("title")?.readText() ?: return@forEach
            val subtitle = header["subtitle"]?.readText()
            addShelf(shelves, title, subtitle, carousel["contents"]?.asArrayOrNull().orEmpty())
        }

        root.findAll("musicShelfRenderer").forEach { element ->
            val shelf = element.asObjectOrNull() ?: return@forEach
            val title = shelf["title"]?.readText() ?: return@forEach
            addShelf(
                shelves,
                title,
                shelf["subtitle"]?.readText(),
                shelf["contents"]?.asArrayOrNull().orEmpty(),
            )
        }

        return shelves.filterNot { it.isEmpty }
            .distinctBy { it.title.trim().lowercase() }
            .take(16)
    }

    private fun addShelf(
        shelves: MutableList<HomeShelf>,
        rawTitle: String,
        rawSubtitle: String?,
        contents: List<JsonElement>,
    ) {
        val title = rawTitle.trim()
        if (title.isBlank()) return
        val tracks = contents.mapNotNull { item ->
            item.asObjectOrNull()?.get("musicResponsiveListItemRenderer")?.asObjectOrNull()
                ?.let { parseTrack(it) }
        }
        val items = contents.mapNotNull { item ->
            item.asObjectOrNull()?.get("musicTwoRowItemRenderer")?.asObjectOrNull()
                ?.let { parseCard(it) }
                ?.takeIf { it.kind != MediaKind.TRACK }
        }
        shelves.add(
            HomeShelf(
                title = title,
                subtitle = rawSubtitle?.trim()?.takeIf { it.isNotBlank() },
                tracks = tracks.distinctBy { it.id }.take(30),
                items = items.distinctBy { it.id }.take(20),
            ),
        )
    }

    fun parseNewReleases(root: JsonObject): List<MediaCard> {
        val cards = mutableListOf<MediaCard>()
        root.findAll("musicTwoRowItemRenderer").forEach { element ->
            val renderer = element.asObjectOrNull() ?: return@forEach
            parseCard(renderer)?.let { if (it.kind == MediaKind.ALBUM) cards.add(it) }
        }
        root.findAll("gridRenderer").forEach { grid ->
            grid.asObjectOrNull()?.get("items")?.asArrayOrNull()?.forEach { item ->
                item.asObjectOrNull()?.get("musicTwoRowItemRenderer")?.asObjectOrNull()?.let { renderer ->
                    parseCard(renderer)?.let { if (it.kind == MediaKind.ALBUM) cards.add(it) }
                }
            }
        }
        return cards.distinctBy { it.id }.take(24)
    }

    /**
     * Playlists saved to the signed-in person's YouTube Music library.
     *
     * `FEmusic_liked_playlists` normally answers with a grid of
     * musicTwoRowItemRenderer cards, but some accounts get playlist rows
     * (musicResponsiveListItemRenderer) instead, so both shapes are read.
     * Albums, artists and bare browse shortcuts are dropped.
     */
    fun parseLibraryPlaylists(root: JsonObject): List<MediaCard> =
        parseLibraryItems(
            root = root,
            acceptTwoRow = { card -> card.kind == MediaKind.PLAYLIST || card.kind == MediaKind.MIX },
            acceptRow = { browseId, pageType ->
                when {
                    pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId.startsWith("MPREb") -> null
                    pageType == "MUSIC_PAGE_TYPE_ARTIST" || pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" -> null
                    browseId.startsWith("UC") -> null
                    browseId.startsWith("RD") -> MediaKind.MIX
                    pageType == "MUSIC_PAGE_TYPE_PLAYLIST" ||
                        browseId.startsWith("VL") || browseId.startsWith("PL") -> MediaKind.PLAYLIST
                    else -> null
                }
            },
        )

    fun parseLibraryAlbums(root: JsonObject): List<MediaCard> =
        parseLibraryItems(
            root = root,
            acceptTwoRow = { card -> card.kind == MediaKind.ALBUM },
            acceptRow = { browseId, pageType ->
                if (pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId.startsWith("MPREb")) {
                    MediaKind.ALBUM
                } else {
                    null
                }
            },
        )

    fun parseLibraryArtists(root: JsonObject): List<MediaCard> =
        parseLibraryItems(
            root = root,
            acceptTwoRow = { card -> card.kind == MediaKind.ARTIST },
            acceptRow = { browseId, pageType ->
                if (pageType == "MUSIC_PAGE_TYPE_ARTIST" ||
                    pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" ||
                    browseId.startsWith("UC")
                ) {
                    MediaKind.ARTIST
                } else {
                    null
                }
            },
        )

    private fun parseLibraryItems(
        root: JsonObject,
        acceptTwoRow: (MediaCard) -> Boolean,
        acceptRow: (browseId: String, pageType: String?) -> MediaKind?,
    ): List<MediaCard> {
        val cards = mutableListOf<MediaCard>()

        root.findAll("musicTwoRowItemRenderer").forEach { element ->
            val renderer = element.asObjectOrNull() ?: return@forEach
            parseCard(renderer)?.let { card ->
                if (acceptTwoRow(card)) cards.add(card)
            }
        }

        root.findAll("musicResponsiveListItemRenderer").forEach { element ->
            val renderer = element.asObjectOrNull() ?: return@forEach
            parseLibraryRow(renderer, acceptRow)?.let { cards.add(it) }
        }

        return cards
            .filterNot { it.id.startsWith("FEmusic_") }
            .distinctBy { it.id }
            .take(50)
    }

    private fun parseLibraryRow(
        renderer: JsonObject,
        acceptRow: (browseId: String, pageType: String?) -> MediaKind?,
    ): MediaCard? {
        val columns = renderer["flexColumns"]?.asArrayOrNull()?.mapNotNull { item ->
            item.asObjectOrNull()?.get("musicResponsiveListItemFlexColumnRenderer")?.asObjectOrNull()
        }.orEmpty()
        val title = columns.firstOrNull()?.get("text")?.readText()?.trim().orEmpty()
        if (title.isBlank()) return null

        val endpoint = renderer["navigationEndpoint"]?.asObjectOrNull() ?: return null
        val browseId = endpoint.findAll("browseEndpoint").firstOrNull()?.asObjectOrNull()
            ?.get("browseId")?.readText() ?: return null
        val pageType = endpoint.browsePageType()
        val kind = acceptRow(browseId, pageType) ?: return null

        val rawSubtitle = columns.getOrNull(1)?.get("text")?.readText()?.trim()?.takeIf { it.isNotBlank() }
        val isPlaylistLike = kind == MediaKind.PLAYLIST || kind == MediaKind.MIX
        return MediaCard(
            id = browseId,
            kind = kind,
            title = if (isPlaylistLike) rebrandPlaylistBrand(title) else title,
            subtitle = if (isPlaylistLike) rawSubtitle?.let(::rebrandPlaylistBrand) else rawSubtitle,
            thumbnailUrl = renderer.findThumbnail(),
            round = kind == MediaKind.ARTIST,
        )
    }

    fun parseCharts(root: JsonObject): Pair<List<MediaCard>, List<MediaCard>> {
        val artists = mutableListOf<MediaCard>()
        val playlists = mutableListOf<MediaCard>()

        root.findAll("musicCarouselShelfRenderer").forEach { element ->
            val carousel = element.asObjectOrNull() ?: return@forEach
            val header = carousel["header"]?.asObjectOrNull()
                ?.get("musicCarouselShelfBasicHeaderRenderer")?.asObjectOrNull()
            val title = header?.get("title")?.readText().orEmpty()
            val items = carousel["contents"]?.asArrayOrNull() ?: return@forEach
            when {
                title.contains("artist", ignoreCase = true) -> items.forEach { item ->
                    item.asObjectOrNull()?.get("musicResponsiveListItemRenderer")?.asObjectOrNull()?.let { renderer ->
                        parseArtistCard(renderer)?.let { artists.add(it) }
                    }
                    item.asObjectOrNull()?.get("musicTwoRowItemRenderer")?.asObjectOrNull()?.let { renderer ->
                        parseCard(renderer)?.let { if (it.kind == MediaKind.ARTIST) artists.add(it) }
                    }
                }

                else -> items.forEach { item ->
                    item.asObjectOrNull()?.get("musicTwoRowItemRenderer")?.asObjectOrNull()?.let { renderer ->
                        parseCard(renderer)?.let { card ->
                            if (card.kind == MediaKind.PLAYLIST || card.kind == MediaKind.MIX) {
                                playlists.add(card)
                            }
                        }
                    }
                }
            }
        }

        // Some locales wrap chart artists in a musicShelfRenderer or gridRenderer.
        if (artists.isEmpty()) {
            root.findAll("musicResponsiveListItemRenderer").forEach { element ->
                val renderer = element.asObjectOrNull() ?: return@forEach
                val browseId = renderer.findAll("browseEndpoint").firstOrNull()
                    ?.asObjectOrNull()?.get("browseId")?.readText()
                if (browseId != null && browseId.startsWith("UC")) {
                    parseArtistCard(renderer)?.let { artists.add(it) }
                }
            }
        }

        return artists.distinctBy { it.id }.take(20) to playlists.distinctBy { it.id }.take(10)
    }

    /**
     * Parses mood & genre navigation tiles (`musicNavigationButtonRenderer`)
     * returned by `FEmusic_moods_and_genres`.
     */
    fun parseBrowseMoodCategories(root: JsonObject): List<MediaCard> {
        val categories = mutableListOf<MediaCard>()
        root.findAll("musicNavigationButtonRenderer").forEach { element ->
            val renderer = element.asObjectOrNull() ?: return@forEach
            val title = renderer["buttonText"]?.readText()?.trim().orEmpty()
            if (title.isBlank()) return@forEach
            val endpoint = renderer["clickCommand"]?.asObjectOrNull()
                ?.get("browseEndpoint")?.asObjectOrNull()
                ?: renderer.findAll("browseEndpoint").firstOrNull()?.asObjectOrNull()
                ?: return@forEach
            val browseId = endpoint["browseId"]?.readText()?.takeIf { it.isNotBlank() } ?: return@forEach
            val params = endpoint["params"]?.readText()?.takeIf { it.isNotBlank() }
            categories.add(
                MediaCard(
                    id = browseId,
                    kind = MediaKind.BROWSE,
                    title = title,
                    browseParams = params,
                ),
            )
        }
        return categories.distinctBy { "${it.id}:${it.browseParams.orEmpty()}:${it.title}" }
    }

    // ---------------------------------------------------------------- search

    fun parseSearch(root: JsonObject, filter: SearchFilter): SearchPageResult {
        val tracks = mutableListOf<Track>()
        val albums = mutableListOf<MediaCard>()
        val artists = mutableListOf<MediaCard>()
        val playlists = mutableListOf<MediaCard>()

        fun addCard(card: MediaCard) {
            when (card.kind) {
                MediaKind.ALBUM -> albums.add(card)
                MediaKind.ARTIST -> artists.add(card)
                MediaKind.PLAYLIST, MediaKind.MIX -> playlists.add(card)
                else -> Unit
            }
        }

        if (filter == SearchFilter.ALL) {
            root.findAll("musicCardShelfRenderer").forEach { element ->
                val cardShelf = element.asObjectOrNull() ?: return@forEach
                val onTap = cardShelf["onTap"]?.asObjectOrNull()
                val title = cardShelf["title"]?.readText()?.trim().orEmpty()
                val subtitle = cardShelf["subtitle"]?.readText()?.trim()?.takeIf { it.isNotBlank() }
                val thumb = cardShelf.findThumbnail()
                if (title.isNotBlank() && onTap != null) {
                    val browseId = onTap.findAll("browseEndpoint").firstOrNull()?.asObjectOrNull()
                        ?.get("browseId")?.readText()
                    val pageType = onTap.browsePageType()
                    val watchId = onTap.findAll("watchEndpoint").firstOrNull()?.asObjectOrNull()
                        ?.get("videoId")?.readText()
                    if (browseId != null) {
                        val kind = when {
                            pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId.startsWith("MPREb") -> MediaKind.ALBUM
                            pageType == "MUSIC_PAGE_TYPE_ARTIST" || pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" ||
                                browseId.startsWith("UC") -> MediaKind.ARTIST
                            browseId.startsWith("RD") -> MediaKind.MIX
                            else -> MediaKind.PLAYLIST
                        }
                        addCard(
                            MediaCard(
                                id = browseId,
                                kind = kind,
                                title = title,
                                subtitle = subtitle,
                                thumbnailUrl = thumb,
                                round = kind == MediaKind.ARTIST,
                            ),
                        )
                    } else if (watchId != null) {
                        val artistName = subtitle?.split("•")
                            ?.map { it.trim() }
                            ?.firstOrNull { it.isNotBlank() && it.lowercase() !in SUBTITLE_LABELS }
                            .orEmpty()
                        tracks.add(
                            Track(
                                id = watchId,
                                title = title,
                                artist = artistName,
                                thumbnailUrl = thumb,
                            ),
                        )
                    }
                }
                cardShelf["contents"]?.asArrayOrNull()?.forEach { item ->
                    val obj = item.asObjectOrNull() ?: return@forEach
                    obj["musicResponsiveListItemRenderer"]?.asObjectOrNull()?.let { renderer ->
                        val card = parseResponsiveListItemCard(renderer)
                        if (card != null) {
                            addCard(card)
                        } else {
                            parseTrack(renderer)?.let { tracks.add(it) }
                        }
                    }
                }
            }
        }

        // Search responses with a filter usually contain one musicShelfRenderer;
        // unfiltered responses contain multiple shelves across all media kinds.
        root.findAll("musicShelfRenderer").forEach { element ->
            val shelf = element.asObjectOrNull() ?: return@forEach
            val items = shelf["contents"]?.asArrayOrNull() ?: return@forEach
            items.forEach { item ->
                val obj = item.asObjectOrNull() ?: return@forEach
                obj["musicResponsiveListItemRenderer"]?.asObjectOrNull()?.let { renderer ->
                    when (filter) {
                        SearchFilter.ALL -> {
                            val card = parseResponsiveListItemCard(renderer)
                            if (card != null) {
                                addCard(card)
                            } else {
                                parseTrack(renderer)?.let { tracks.add(it) }
                            }
                        }
                        SearchFilter.SONGS ->
                            parseTrack(renderer)?.let { tracks.add(it) }
                        SearchFilter.ARTISTS, SearchFilter.PROFILES ->
                            parseArtistCard(renderer)?.let { artists.add(it) }
                        SearchFilter.ALBUMS ->
                            parseResponsiveListItemCard(renderer)?.let { albums.add(it) }
                        SearchFilter.PLAYLISTS,
                        SearchFilter.COMMUNITY_PLAYLISTS,
                        SearchFilter.FEATURED_PLAYLISTS,
                        SearchFilter.PODCASTS ->
                            parseResponsiveListItemCard(renderer)?.let { playlists.add(it) }
                    }
                }
                obj["musicTwoRowItemRenderer"]?.asObjectOrNull()?.let { renderer ->
                    parseCard(renderer)?.let(::addCard)
                }
            }
        }

        // Some queries only return an itemSectionRenderer list.
        if (tracks.isEmpty() && filter == SearchFilter.SONGS) {
            root.findAll("itemSectionRenderer").forEach { element ->
                val section = element.asObjectOrNull() ?: return@forEach
                val title = section["header"]?.asObjectOrNull()?.get("itemSectionHeaderRenderer")
                    ?.asObjectOrNull()?.get("title")?.readText()
                    ?: section["header"]?.asObjectOrNull()?.get("sectionHeaderRenderer")
                        ?.asObjectOrNull()?.get("title")?.readText()
                    ?: ""
                if (!title.contains("song", ignoreCase = true) && title.isNotBlank()) return@forEach
                section["contents"]?.asArrayOrNull()?.forEach { item ->
                    item.asObjectOrNull()?.get("musicResponsiveListItemRenderer")?.asObjectOrNull()?.let { renderer ->
                        parseTrack(renderer)?.let { tracks.add(it) }
                    }
                }
            }
        }

        return SearchPageResult(
            tracks = tracks.distinctBy { it.id },
            albums = albums.distinctBy { it.id },
            artists = artists.distinctBy { it.id },
            playlists = playlists.distinctBy { it.id },
        )
    }

    fun parseSuggestions(root: JsonObject): List<String> {
        val out = mutableListOf<String>()
        root.findAll("searchSuggestionRenderer").forEach { element ->
            val renderer = element.asObjectOrNull() ?: return@forEach
            val suggestion = renderer["suggestion"]?.readText()
                ?: renderer.findAll("searchEndpoint").firstOrNull()?.asObjectOrNull()
                    ?.get("query")?.readText()
            if (!suggestion.isNullOrBlank()) out.add(suggestion)
        }
        return out.distinct().take(8)
    }

    // ---------------------------------------------------------------- detail

    fun parseAlbum(root: JsonObject, albumId: String): DetailPage {
        val header = root.findAll("musicResponsiveHeaderRenderer").firstOrNull()?.asObjectOrNull()
        val title = header?.get("title")?.readText().orEmpty().ifBlank { "Unknown album" }
        val subtitle = header?.get("subtitle")?.readText().orEmpty()
        val secondSubtitle = header?.get("secondSubtitle")?.readText().orEmpty()
        val thumbnail = header?.findThumbnail()
        val description = header?.get("description")?.readText()

        val tracks = mutableListOf<Track>()
        root.findAll("musicShelfRenderer").forEach { element ->
            val shelf = element.asObjectOrNull() ?: return@forEach
            shelf["contents"]?.asArrayOrNull()?.forEach { item ->
                item.asObjectOrNull()?.get("musicResponsiveListItemRenderer")?.asObjectOrNull()?.let { renderer ->
                    parseTrack(renderer)?.let { tracks.add(it) }
                }
            }
        }

        val cleaned = tracks.distinctBy { it.id }.map { track ->
            track.copy(
                album = track.album ?: title,
                albumId = track.albumId ?: albumId,
                thumbnailUrl = track.thumbnailUrl ?: thumbnail,
                artist = track.artist.ifBlank { subtitle },
            )
        }

        return DetailPage(
            id = albumId,
            kind = MediaKind.ALBUM,
            title = title,
            subtitle = listOf(subtitle, secondSubtitle).filter { it.isNotBlank() }.joinToString(" • "),
            thumbnailUrl = thumbnail,
            description = description,
            tracks = cleaned,
        )
    }

    fun parsePlaylist(root: JsonObject, playlistId: String): DetailPage {
        // An owned playlist is wrapped in an editable header that also carries
        // its privacy (and, when YouTube exposes it, its comment policy).
        val editableHeader = root.findAll("musicEditablePlaylistDetailHeaderRenderer")
            .firstOrNull()?.asObjectOrNull()
        val editHeader = editableHeader?.get("editHeader")?.asObjectOrNull()
            ?.get("musicPlaylistEditHeaderRenderer")?.asObjectOrNull()
        val header = editableHeader?.get("header")?.asObjectOrNull()
            ?.get("musicResponsiveHeaderRenderer")?.asObjectOrNull()
            ?: root.findAll("musicResponsiveHeaderRenderer").firstOrNull()?.asObjectOrNull()
            ?: root.findAll("musicDetailHeaderRenderer").firstOrNull()?.asObjectOrNull()
        val title = header?.get("title")?.readText().orEmpty().ifBlank { "Playlist" }
        val subtitle = header?.get("subtitle")?.readText().orEmpty()
        val secondSubtitle = header?.get("secondSubtitle")?.readText().orEmpty()
        val straplineCreator = header?.get("straplineTextOne")?.readText()?.trim()?.takeIf { it.isNotBlank() }
            ?: header?.get("facepile")?.asObjectOrNull()
                ?.get("avatarStackViewModel")?.asObjectOrNull()
                ?.get("text")?.asObjectOrNull()
                ?.get("content")?.readText()?.trim()?.takeIf { it.isNotBlank() }
        val thumbnail = header?.findThumbnail()
        val description = header?.get("description")?.asObjectOrNull()
            ?.get("musicDescriptionShelfRenderer")?.asObjectOrNull()
            ?.get("description")?.readText()
            ?: root.findAll("musicDescriptionShelfRenderer").firstOrNull()?.asObjectOrNull()
                ?.get("description")?.readText()

        // Playlist layouts differ between public playlists, podcast shows, the
        // signed-in library and Liked Music. Collect both responsive rows and
        // podcast episode rows (musicMultiRowListItemRenderer).
        val tracks = parseTracks(root, fallbackArtist = title.takeIf { it.isNotBlank() && it != "Playlist" })
        val rawMetaParts = listOf(subtitle, secondSubtitle)
            .flatMap { it.split("•", "·") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val views = rawMetaParts.firstOrNull { part ->
            part.contains("view", ignoreCase = true)
        }

        val dropdownPrivacy = editHeader?.get("privacyDropdown")
            ?.findAll("dropdownItemRenderer")
            ?.firstOrNull { elem ->
                elem.asObjectOrNull()?.get("isSelected")?.jsonPrimitive?.contentOrNull == "true"
            }
            ?.asObjectOrNull()
            ?.get("label")
            ?.readText()
            ?.trim()
            ?.uppercase()
            ?.takeIf { it in setOf("PUBLIC", "UNLISTED", "PRIVATE") }

        val subtitlePrivacy = rawMetaParts.firstOrNull { part ->
            part.equals("PUBLIC", ignoreCase = true) ||
                part.equals("UNLISTED", ignoreCase = true) ||
                part.equals("PRIVATE", ignoreCase = true)
        }?.uppercase()

        val resolvedPrivacy = editHeader?.get("privacy")?.readText()?.trim()?.uppercase()
            ?.takeIf { it in setOf("PUBLIC", "UNLISTED", "PRIVATE") }
            ?: dropdownPrivacy
            ?: subtitlePrivacy

        val mergedSubtitleParts = buildList {
            if (!straplineCreator.isNullOrBlank()) {
                val cleaned = straplineCreator.removePrefix("by ").removePrefix("By ").trim()
                if (cleaned.isNotBlank() && !subtitle.contains(cleaned, ignoreCase = true)) {
                    add(cleaned)
                }
            }
            if (subtitle.isNotBlank()) add(subtitle)
            if (secondSubtitle.isNotBlank()) add(secondSubtitle)
        }
        return DetailPage(
            id = playlistId,
            kind = MediaKind.PLAYLIST,
            title = rebrandPlaylistBrand(title),
            subtitle = mergedSubtitleParts.joinToString(" • ").let(::rebrandPlaylistBrand),
            thumbnailUrl = thumbnail,
            description = description?.takeUnless(::isLikedMusicBoilerplate)?.let(::rebrandPlaylistBrand),
            tracks = tracks.map { it.copy(thumbnailUrl = it.thumbnailUrl ?: thumbnail) },
            owned = editableHeader != null,
            privacy = resolvedPrivacy,
            comments = editHeader?.playlistCommentPolicy(),
            views = views,
        )
    }

    /** The Liked Music page carries a settings hint that Meoify replaces. */
    private fun isLikedMusicBoilerplate(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("only the music you like in youtube music") ||
            (lower.contains("liked music from youtube") && lower.contains("settings"))
    }

    /**
     * YouTube Music returns the playlist comment setting as a plain field when
     * it is available. Older responses omit it entirely, in which case the
     * editor keeps the current value and only sends it on change.
     */
    private fun JsonObject.playlistCommentPolicy(): String? {
        val direct = listOf(
            "commentsPolicy",
            "commentPolicy",
            "commentsSetting",
            "commentSetting",
        ).firstNotNullOfOrNull { key -> get(key)?.readText() }
        val raw = direct ?: findAll("musicPlaylistCommentsEditRenderer")
            .firstOrNull()?.asObjectOrNull()
            ?.let { renderer ->
                listOf("commentsPolicy", "commentPolicy", "policy", "value")
                    .firstNotNullOfOrNull { key -> renderer[key]?.readText() }
            }
        return when (raw?.uppercase()) {
            "ON", "COMMENTS_ON", "ALLOWED", "ALLOW" -> "ON"
            "PAUSED", "COMMENTS_PAUSED", "PAUSE" -> "PAUSED"
            "OFF", "COMMENTS_OFF", "DISABLED", "DENY" -> "OFF"
            else -> null
        }
    }

    /** Every playable row in a page, including YouTube Music podcast episodes. */
    fun parseTracks(root: JsonObject, fallbackArtist: String? = null): List<Track> {
        val tracks = mutableListOf<Track>()
        root.findAll("musicResponsiveListItemRenderer").forEach { element ->
            element.asObjectOrNull()?.let { renderer ->
                parseTrack(renderer)?.let { tracks.add(it) }
            }
        }
        root.findAll("musicMultiRowListItemRenderer").forEach { element ->
            element.asObjectOrNull()?.let { renderer ->
                parsePodcastEpisode(renderer, fallbackArtist)?.let { tracks.add(it) }
            }
        }
        return tracks.distinctBy { it.setVideoId ?: it.id }
    }

    /** Parses a YouTube Music podcast episode row (`musicMultiRowListItemRenderer`). */
    private fun parsePodcastEpisode(renderer: JsonObject, fallbackArtist: String? = null): Track? {
        val title = renderer["title"]?.readText()?.trim().orEmpty()
        if (title.isBlank()) return null

        val watchEndpoint = renderer["onTap"]?.asObjectOrNull()
            ?.findAll("watchEndpoint")?.firstOrNull()?.asObjectOrNull()
            ?: renderer.findAll("watchEndpoint").firstOrNull()?.asObjectOrNull()
        val videoId = watchEndpoint?.get("videoId")?.readText()?.takeIf { it.isNotBlank() }
            ?: return null

        val subtitleText = renderer["subtitle"]?.readText()?.trim().orEmpty()
        val subtitleParts = subtitleText.split("•", "·").map { it.trim() }.filter { it.isNotBlank() }
        val durationPart = subtitleParts.firstOrNull { DURATION_REGEX.matches(it) }
            ?: renderer["playbackProgress"]?.asObjectOrNull()
                ?.get("musicPlaybackProgressRenderer")?.asObjectOrNull()
                ?.get("durationText")?.readText()?.trim()
        val durationMs = durationPart?.let { raw ->
            parseTimestamp(raw).takeIf { it > 0L } ?: parseSpokenDuration(raw)
        } ?: 0L

        val description = renderer["description"]?.readText()?.trim()?.takeIf { it.isNotBlank() }
        val showName = renderer["secondTitle"]?.readText()?.trim()?.takeIf { it.isNotBlank() }
            ?: subtitleParts.firstOrNull { part ->
                !DURATION_REGEX.matches(part) && !METADATA_REGEX.containsMatchIn(part) &&
                    !part.contains("ago", ignoreCase = true)
            }
            ?: fallbackArtist.orEmpty()

        val setVideoId = watchEndpoint["playlistSetVideoId"]?.readText()

        return Track(
            id = videoId,
            title = title,
            artist = showName.ifBlank { description?.take(48).orEmpty() },
            durationMs = durationMs,
            thumbnailUrl = renderer.findThumbnail(),
            setVideoId = setVideoId,
        )
    }

    private fun parseSpokenDuration(value: String): Long {
        val hours = Regex("""(\d+)\s*(?:hr|hrs|hour|hours)""", RegexOption.IGNORE_CASE)
            .find(value)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val mins = Regex("""(\d+)\s*(?:min|mins|minute|minutes)""", RegexOption.IGNORE_CASE)
            .find(value)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val secs = Regex("""(\d+)\s*(?:sec|secs|second|seconds)""", RegexOption.IGNORE_CASE)
            .find(value)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        return (hours * 3600 + mins * 60 + secs) * 1000L
    }

    /**
     * The radio queue that YouTube Music builds for a seed song.
     *
     * A `next` request with the seed's `RDAMVM` playlist returns a
     * playlistPanelRenderer whose rows are the same genre, mood and era as the
     * seed. They use a different renderer from normal song rows, so they need
     * their own small parser.
     */
    fun parseRadioQueue(root: JsonObject): List<Track> {
        val panel = root.findAll("playlistPanelRenderer").firstOrNull()
            ?.asObjectOrNull() ?: return emptyList()
        val items = panel["contents"]?.asArrayOrNull().orEmpty()
        return items.mapNotNull { item ->
            item.asObjectOrNull()
                ?.get("playlistPanelVideoRenderer")
                ?.asObjectOrNull()
                ?.let(::parseQueueTrack)
        }.distinctBy { it.id }
    }

    private fun parseQueueTrack(renderer: JsonObject): Track? {
        val title = renderer["title"]?.readText()?.trim().orEmpty()
        if (title.isBlank()) return null
        val videoId = renderer["videoId"]?.readText()
            ?: renderer["navigationEndpoint"]?.asObjectOrNull()
                ?.findAll("watchEndpoint")
                ?.firstOrNull()?.asObjectOrNull()
                ?.get("videoId")?.readText()
        if (videoId.isNullOrBlank()) return null

        val shortRuns = renderer["shortBylineText"]?.asObjectOrNull()
            ?.get("runs")?.asArrayOrNull().orEmpty()
        val longRuns = renderer["longBylineText"]?.asObjectOrNull()
            ?.get("runs")?.asArrayOrNull().orEmpty()

        fun runText(run: JsonObject): String =
            run["text"]?.readText()?.trim().orEmpty()

        fun runIsArtist(run: JsonObject): Boolean {
            val type = run["navigationEndpoint"]?.asObjectOrNull()?.browsePageType()
            return type == "MUSIC_PAGE_TYPE_ARTIST" || type == "MUSIC_PAGE_TYPE_USER_CHANNEL"
        }

        // The short byline is just the artist. The long byline repeats it and
        // adds view/like counts, which are useful in a queue row too.
        val artist = shortRuns.mapNotNull { it.asObjectOrNull() }
            .map(::runText)
            .firstOrNull { it.isNotBlank() && it != "•" && !METADATA_REGEX.containsMatchIn(it) }
            ?: longRuns.mapNotNull { it.asObjectOrNull() }
                .firstOrNull(::runIsArtist)
                ?.let(::runText)
                .orEmpty()

        val artistId = longRuns.mapNotNull { it.asObjectOrNull() }
            .firstOrNull(::runIsArtist)
            ?.findBrowseId()

        val plays = longRuns.mapNotNull { it.asObjectOrNull() }
            .map(::runText)
            .firstOrNull { METADATA_REGEX.containsMatchIn(it) }

        val durationMs = renderer["lengthText"]?.readText()?.let(::parseTimestamp) ?: 0L

        return Track(
            id = videoId,
            title = title,
            artist = artist,
            artistId = artistId,
            durationMs = durationMs,
            thumbnailUrl = renderer.findThumbnail(),
            plays = plays,
            explicit = renderer.toString().contains("MUSIC_BADGE_STYLE_EXPLICIT"),
        )
    }

    /**
     * Video ids on a History page, in page order.
     *
     * History rows are normal song rows, but the page also carries headings and
     * menu rows, and one malformed row must not zero the whole count. This only
     * needs the id, so it is deliberately more forgiving than [parseTrack].
     */
    fun historyVideoIds(root: JsonObject): List<String> {
        val ids = LinkedHashSet<String>()
        // Read the id wherever the current row layout puts it. History has used
        // several renderers over time, and one odd row must not zero the count.
        root.findAll("playlistItemData").forEach { element ->
            element.asObjectOrNull()?.get("videoId")?.readText()
                ?.takeIf { it.isNotBlank() }?.let(ids::add)
        }
        root.findAll("watchEndpoint").forEach { element ->
            element.asObjectOrNull()?.get("videoId")?.readText()
                ?.takeIf { it.isNotBlank() }?.let(ids::add)
        }
        return ids.toList()
    }

    /** Continuation token for the next batch of rows, if the page has one. */
    fun nextContinuation(root: JsonObject): String? {
        // Prioritize playlist-specific containers so a "Related playlists" shelf
        // continuation below the track list never hijacks playlist pagination.
        val prioritizedScopes = buildList {
            root.findAll("musicPlaylistShelfRenderer").forEach { add(it) }
            root.findAll("musicPlaylistShelfContinuation").forEach { add(it) }
            root.findAll("appendContinuationItemsAction").forEach { add(it) }
            add(root)
        }
        for (scope in prioritizedScopes) {
            scope.findAll("continuationItemRenderer").forEach { element ->
                val token = element.asObjectOrNull()
                    ?.findAll("continuationCommand")
                    ?.firstOrNull()
                    ?.asObjectOrNull()
                    ?.get("token")
                    ?.readText()
                if (!token.isNullOrBlank()) return token
            }
            scope.findAll("nextContinuationData").forEach { element ->
                val token = element.asObjectOrNull()?.get("continuation")?.readText()
                if (!token.isNullOrBlank()) return token
            }
        }
        return root.findAll("continuationCommand")
            .mapNotNull { it.asObjectOrNull()?.get("token")?.readText() }
            .firstOrNull { it.isNotBlank() }
    }

    fun parseArtist(root: JsonObject, artistId: String): DetailPage {
        val header = root.findAll("musicImmersiveHeaderRenderer").firstOrNull()?.asObjectOrNull()
            ?: root.findAll("musicVisualHeaderRenderer").firstOrNull()?.asObjectOrNull()
        val title = header?.get("title")?.readText().orEmpty().ifBlank { "Artist" }
        val thumbnail = header?.findThumbnail()
        val subscribers = header?.findAll("subscriberCountText")?.firstOrNull()?.readText()
        val description = header?.get("description")?.readText()
        val subtitle = if (!subscribers.isNullOrBlank()) "$subscribers subscribers" else null

        val tracks = mutableListOf<Track>()
        root.findAll("musicShelfRenderer").forEach { element ->
            val shelf = element.asObjectOrNull() ?: return@forEach
            val shelfTitle = shelf["title"]?.readText().orEmpty()
            if (shelfTitle.isNotBlank() && !shelfTitle.contains("song", ignoreCase = true)) return@forEach
            shelf["contents"]?.asArrayOrNull()?.forEach { item ->
                item.asObjectOrNull()?.get("musicResponsiveListItemRenderer")?.asObjectOrNull()?.let { renderer ->
                    parseTrack(renderer)?.let { tracks.add(it) }
                }
            }
        }

        val sections = mutableListOf<DetailSection>()
        root.findAll("musicCarouselShelfRenderer").forEach { element ->
            val carousel = element.asObjectOrNull() ?: return@forEach
            val headerRenderer = carousel["header"]?.asObjectOrNull()
                ?.get("musicCarouselShelfBasicHeaderRenderer")?.asObjectOrNull()
            val sectionTitle = headerRenderer?.get("title")?.readText().orEmpty()
            if (sectionTitle.isBlank()) return@forEach
            val cards = mutableListOf<MediaCard>()
            carousel["contents"]?.asArrayOrNull()?.forEach { item ->
                val obj = item.asObjectOrNull() ?: return@forEach
                obj["musicTwoRowItemRenderer"]?.asObjectOrNull()?.let { parseCard(it) }?.let { card ->
                    if (card.kind == MediaKind.ALBUM || card.kind == MediaKind.PLAYLIST ||
                        card.kind == MediaKind.MIX || card.kind == MediaKind.ARTIST
                    ) {
                        cards.add(card)
                    }
                }
            }
            if (cards.isNotEmpty()) {
                sections.add(DetailSection(title = sectionTitle, items = cards.distinctBy { it.id }))
            }
        }

        return DetailPage(
            id = artistId,
            kind = MediaKind.ARTIST,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnail,
            description = description,
            tracks = tracks.distinctBy { it.id },
            sections = sections.take(6),
            roundArt = true,
        )
    }

    fun parseLyrics(root: JsonObject): String? {
        val shelf = root.findAll("musicDescriptionShelfRenderer").firstOrNull()?.asObjectOrNull()
            ?: return null
        val text = shelf["description"]?.readText()?.trim()
        return text?.takeIf { it.isNotBlank() }
    }

    // --------------------------------------------------------------- tracks

    fun parseTrack(renderer: JsonObject): Track? {
        val columns = renderer["flexColumns"]?.asArrayOrNull()?.mapNotNull { item ->
            item.asObjectOrNull()?.get("musicResponsiveListItemFlexColumnRenderer")?.asObjectOrNull()
        }.orEmpty()
        if (columns.isEmpty()) return null

        val title = columns.firstOrNull()?.get("text")?.readText()?.trim().orEmpty()
        if (title.isBlank()) return null

        val subtitleRuns = columns.getOrNull(1)?.get("text")?.asObjectOrNull()
            ?.get("runs")?.asArrayOrNull().orEmpty()

        fun runText(run: JsonObject): String =
            run["text"]?.readText()?.trim().orEmpty()

        // Search rows put a type label first ("Song", "Video"), then the
        // artist and album. The label is not an artist, and the actual artist
        // run lives under navigationEndpoint, not on the run itself.
        fun runPageType(run: JsonObject): String? =
            run["navigationEndpoint"]?.asObjectOrNull()?.browsePageType()

        val artistRuns = subtitleRuns.mapNotNull { run ->
            val obj = run.asObjectOrNull() ?: return@mapNotNull null
            val type = runPageType(obj)
            obj.takeIf {
                type == "MUSIC_PAGE_TYPE_ARTIST" || type == "MUSIC_PAGE_TYPE_USER_CHANNEL"
            }
        }
        val albumRun = subtitleRuns.firstOrNull { run ->
            val obj = run.asObjectOrNull() ?: return@firstOrNull false
            runPageType(obj) == "MUSIC_PAGE_TYPE_ALBUM"
        }?.asObjectOrNull()

        val subtitleTexts = subtitleRuns.mapNotNull { run ->
            val obj = run.asObjectOrNull() ?: return@mapNotNull null
            runText(obj).takeIf { it.isNotBlank() && it != "•" }
        }
        val subtitleParts = subtitleTexts.filterNot {
            DURATION_REGEX.matches(it) ||
                METADATA_REGEX.containsMatchIn(it) ||
                it.lowercase() in SUBTITLE_LABELS
        }

        val artistNames = artistRuns.mapNotNull { run ->
            runText(run).takeIf { it.isNotBlank() }
        }
        val artist = artistNames.joinToString(", ").ifBlank {
            subtitleParts.firstOrNull()?.takeIf { it.isNotBlank() }.orEmpty()
        }
        val album = albumRun?.let(::runText)?.takeIf { it.isNotBlank() }
            ?: subtitleParts.firstOrNull { part ->
                part != artist && artistNames.none { it == part }
            }

        // Some layouts put the duration in the flex column instead of the
        // fixed one, so check both before giving up on it.
        var durationText = subtitleTexts.lastOrNull { DURATION_REGEX.matches(it) }
        if (durationText == null) {
            renderer["fixedColumns"]?.asArrayOrNull()?.forEach { column ->
                val text = column.asObjectOrNull()
                    ?.get("musicResponsiveListItemFixedColumnRenderer")
                    ?.asObjectOrNull()?.get("text")?.readText()
                if (text != null && DURATION_REGEX.matches(text)) durationText = text
            }
        }
        val durationMs = durationText?.let(::parseTimestamp) ?: 0L

        val playlistItemData = renderer["playlistItemData"]?.asObjectOrNull()
        val videoId = playlistItemData?.get("videoId")?.readText()
            ?: renderer.findAll("watchEndpoint").firstOrNull()?.asObjectOrNull()?.get("videoId")?.readText()
        if (videoId.isNullOrBlank()) return null
        // YouTube Music identifies a playlist entry by playlistSetVideoId. It is
        // required to remove a song, so keep it on the parsed row.
        val setVideoId = playlistItemData?.get("playlistSetVideoId")?.readText()
            ?.takeIf { it.isNotBlank() }

        val plays = columns.getOrNull(2)?.get("text")?.readText()
            ?.takeIf { it.contains("play", true) || it.contains("view", true) }
            ?: subtitleTexts.firstOrNull { METADATA_REGEX.containsMatchIn(it) }

        return Track(
            id = videoId,
            title = title,
            artist = artist,
            artistId = artistRuns.firstOrNull()?.findBrowseId(),
            album = album,
            albumId = albumRun?.findBrowseId(),
            durationMs = durationMs,
            setVideoId = setVideoId,
            thumbnailUrl = renderer.findThumbnail(),
            plays = plays,
            explicit = renderer.toString().contains("MUSIC_BADGE_STYLE_EXPLICIT"),
        )
    }

    private fun parseResponsiveListItemCard(renderer: JsonObject): MediaCard? {
        val columns = renderer["flexColumns"]?.asArrayOrNull()?.mapNotNull { item ->
            item.asObjectOrNull()?.get("musicResponsiveListItemFlexColumnRenderer")?.asObjectOrNull()
        }.orEmpty()
        val navEndpoint = renderer["navigationEndpoint"]?.asObjectOrNull()
            ?: columns.firstOrNull()?.get("text")?.asObjectOrNull()
                ?.get("runs")?.asArrayOrNull()?.firstOrNull()?.asObjectOrNull()
                ?.get("navigationEndpoint")?.asObjectOrNull()
            ?: return null
        val browseId = navEndpoint.findAll("browseEndpoint").firstOrNull()?.asObjectOrNull()
            ?.get("browseId")?.readText() ?: return null
        val pageType = navEndpoint.browsePageType()
        val title = columns.firstOrNull()?.get("text")?.readText()?.trim().orEmpty()
        if (title.isBlank()) return null
        val subtitle = columns.getOrNull(1)?.get("text")?.readText()?.trim()?.takeIf { it.isNotBlank() }
        val kind = when {
            pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId.startsWith("MPREb") -> MediaKind.ALBUM
            pageType == "MUSIC_PAGE_TYPE_ARTIST" || pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" ||
                browseId.startsWith("UC") -> MediaKind.ARTIST
            browseId.startsWith("RD") -> MediaKind.MIX
            else -> MediaKind.PLAYLIST
        }
        val isPlaylistLike = kind == MediaKind.PLAYLIST || kind == MediaKind.MIX
        return MediaCard(
            id = browseId,
            kind = kind,
            title = if (isPlaylistLike) rebrandPlaylistBrand(title) else title,
            subtitle = if (isPlaylistLike) subtitle?.let(::rebrandPlaylistBrand) else subtitle,
            thumbnailUrl = renderer.findThumbnail(),
            round = kind == MediaKind.ARTIST,
        )
    }

    private fun parseArtistCard(renderer: JsonObject): MediaCard? {
        val columns = renderer["flexColumns"]?.asArrayOrNull()?.mapNotNull { item ->
            item.asObjectOrNull()?.get("musicResponsiveListItemFlexColumnRenderer")?.asObjectOrNull()
        }.orEmpty()
        val title = columns.firstOrNull()?.get("text")?.readText()?.trim().orEmpty()
        if (title.isBlank()) return null
        val subtitle = columns.getOrNull(1)?.get("text")?.readText()?.trim()
        val browseId = renderer.findAll("browseEndpoint").firstOrNull()?.asObjectOrNull()?.get("browseId")?.readText()
            ?: return null
        return MediaCard(
            id = browseId,
            kind = MediaKind.ARTIST,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = renderer.findThumbnail(),
            round = true,
        )
    }

    private fun parseCard(renderer: JsonObject): MediaCard? {
        val title = renderer["title"]?.readText()?.trim().orEmpty().ifBlank { return null }
        val subtitle = renderer["subtitle"]?.readText()?.trim()?.takeIf { it.isNotBlank() }
        val watchId = renderer["navigationEndpoint"]?.asObjectOrNull()
            ?.findAll("watchEndpoint")?.firstOrNull()?.asObjectOrNull()?.get("videoId")?.readText()
        val browseId = renderer["navigationEndpoint"]?.asObjectOrNull()
            ?.findAll("browseEndpoint")?.firstOrNull()?.asObjectOrNull()?.get("browseId")?.readText()
        val pageType = renderer["navigationEndpoint"]?.asObjectOrNull()?.browsePageType()
        val id = browseId ?: watchId ?: return null
        val kind = when {
            pageType == "MUSIC_PAGE_TYPE_ALBUM" || browseId?.startsWith("MPREb") == true -> MediaKind.ALBUM
            pageType == "MUSIC_PAGE_TYPE_ARTIST" || pageType == "MUSIC_PAGE_TYPE_USER_CHANNEL" ||
                browseId?.startsWith("UC") == true -> MediaKind.ARTIST
            browseId?.startsWith("VL") == true || browseId?.startsWith("PL") == true -> MediaKind.PLAYLIST
            browseId?.startsWith("RD") == true -> MediaKind.MIX
            watchId != null -> MediaKind.TRACK
            else -> MediaKind.PLAYLIST
        }
        val isPlaylistLike = kind == MediaKind.PLAYLIST || kind == MediaKind.MIX
        return MediaCard(
            id = id,
            kind = kind,
            title = if (isPlaylistLike) rebrandPlaylistBrand(title) else title,
            subtitle = if (isPlaylistLike) subtitle?.let(::rebrandPlaylistBrand) else subtitle,
            thumbnailUrl = renderer.findThumbnail(),
            round = kind == MediaKind.ARTIST,
        )
    }

    // ---------------------------------------------------------------- utils

    private val YT_MUSIC_BRAND_REGEX = Regex("""\bYouTube Music\b""", RegexOption.IGNORE_CASE)

    private fun rebrandPlaylistBrand(text: String): String =
        YT_MUSIC_BRAND_REGEX.replace(text, "Meoify")

    private val DURATION_REGEX = Regex("""^\d{1,2}:\d{2}(:\d{2})?$""")
    private val METADATA_REGEX = Regex("""\b(plays?|views?|audience|subscribers?)\b""", RegexOption.IGNORE_CASE)

    /** Media-type labels that YouTube Music puts before the artist name. */
    private val SUBTITLE_LABELS = setOf(
        "song", "songs", "video", "videos", "single", "ep", "album", "playlist",
        "artist", "mix", "podcast", "episode", "show", "audiobook", "music video",
    )

    fun parseTimestamp(value: String): Long {
        val parts = value.split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            2 -> (parts[0] * 60 + parts[1]) * 1000
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000
            else -> 0L
        }
    }

    private fun JsonObject.browsePageType(): String? {
        val endpoint = this["browseEndpoint"]?.asObjectOrNull() ?: return null
        return endpoint["browseEndpointContextSupportedConfigs"]?.asObjectOrNull()
            ?.get("browseEndpointContextMusicConfig")?.asObjectOrNull()
            ?.get("pageType")?.readText()
    }

    fun JsonObject.findBrowseId(): String? =
        findAll("browseEndpoint").firstOrNull()?.asObjectOrNull()
            ?.get("browseId")?.readText()

    fun JsonObject.findThumbnail(): String? {
        val urls = findAll("thumbnails").mapNotNull { element ->
            element.asArrayOrNull()?.mapNotNull { thumb ->
                thumb.asObjectOrNull()?.let { candidate ->
                    val url = candidate["url"]?.readText() ?: return@mapNotNull null
                    val width = candidate["width"]?.readText()?.toIntOrNull() ?: 0
                    url to width
                }
            }
        }.flatten()
        val best = urls.maxByOrNull { it.second }?.first ?: return null
        return upgradeThumbnail(best)
    }

    private fun upgradeThumbnail(url: String): String {
        if (url.contains("ytimg.com/vi/")) return url
        return url
            .replace(Regex("=w\\d+-h\\d+"), "=w900-h900")
            .replace(Regex("=s\\d+"), "=s900")
    }

    private fun findObjectsWithKey(element: JsonElement?, key: String): Sequence<JsonObject> = sequence {
        when (element) {
            is JsonObject -> {
                if (element[key] != null) yield(element)
                element.values.forEach { value -> yieldAll(findObjectsWithKey(value, key)) }
            }

            is JsonArray -> element.forEach { value -> yieldAll(findObjectsWithKey(value, key)) }
            else -> Unit
        }
    }

    private fun findKey(element: JsonElement?, key: String): Sequence<JsonElement> = sequence {
        when (element) {
            is JsonObject -> {
                element[key]?.let { yield(it) }
                element.values.forEach { value -> yieldAll(findKey(value, key)) }
            }

            is JsonArray -> element.forEach { value -> yieldAll(findKey(value, key)) }
            else -> Unit
        }
    }

    fun JsonElement.findAll(key: String): Sequence<JsonElement> = findKey(this, key)

    fun JsonElement.readText(): String? = when (this) {
        is JsonPrimitive -> contentOrNull?.takeIf { it.isNotBlank() }
        is JsonObject -> {
            val runs = this["runs"]?.asArrayOrNull()
                ?.mapNotNull { run -> run.asObjectOrNull()?.get("text")?.readText() }?.joinToString("")
            runs?.takeIf { it.isNotBlank() }
                ?: this["simpleText"]?.readText()
                ?: this["text"]?.readText()
        }

        else -> null
    }

    fun JsonElement.asObjectOrNull(): JsonObject? = this as? JsonObject

    fun JsonElement.asArrayOrNull(): JsonArray? = this as? JsonArray

    enum class SearchFilter {
        ALL,
        SONGS,
        ALBUMS,
        ARTISTS,
        PLAYLISTS,
        COMMUNITY_PLAYLISTS,
        FEATURED_PLAYLISTS,
        PROFILES,
        PODCASTS,
    }

    data class SearchPageResult(
        val tracks: List<Track>,
        val albums: List<MediaCard>,
        val artists: List<MediaCard>,
        val playlists: List<MediaCard>,
    )
}
