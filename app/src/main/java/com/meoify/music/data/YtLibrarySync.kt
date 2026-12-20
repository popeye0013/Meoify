package com.meoify.music.data

import com.meoify.music.data.local.LibraryStore
import com.meoify.music.data.model.MediaCard
import com.meoify.music.data.model.MediaKind
import com.meoify.music.data.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps Meoify's library in step with the signed-in YouTube Music account.
 *
 * While signed in, YouTube Music is the source of truth: playlists are read
 * straight from the account, likes are written through to the account, and the
 * local liked list is kept only as a mirror so the rest of the UI (hearts,
 * Liked Songs, stats) keeps working the same way.
 */
class YtLibrarySync(
    private val repository: MusicRepository,
    private val library: LibraryStore,
) {

    data class State(
        val signedIn: Boolean = false,
        val loading: Boolean = false,
        val playlists: List<MediaCard> = emptyList(),
        val songs: List<Track> = emptyList(),
        val albums: List<MediaCard> = emptyList(),
        val artists: List<MediaCard> = emptyList(),
        val likedCount: Int = 0,
        val playedCount: Int = 0,
        val error: String? = null,
        val ready: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    /** Loads the account library once per session unless already loaded. */
    fun ensureLoaded() {
        scope.launch { sync(force = false) }
    }

    /** Re-reads the account library in the background. */
    fun refresh() {
        scope.launch { sync(force = true) }
    }

    /**
     * Re-reads only the Played count. Listening updates the account history
     * without changing likes or playlists, so the profile card can stay
     * current without a full library sync.
     */
    fun refreshPlayedCount() {
        scope.launch {
            if (!repository.signedIn) return@launch
            val count = repository.playedCount()
            // A failed read returns 0; keep the last known good number instead
            // of blanking the stat on a flaky connection.
            if (count > 0) {
                _state.value = _state.value.copy(playedCount = count)
            }
        }
    }

    /**
     * Counts a listen that YouTube just accepted. The history page can take a
     * moment to list the new item, so the profile card follows immediately
     * instead of waiting for the next full sync.
     */
    fun notePlayed() {
        val current = _state.value
        if (!current.signedIn || !current.ready) return
        _state.value = current.copy(playedCount = current.playedCount + 1)
    }

    /** Drops the account view after signing out. */
    fun reset() {
        _state.value = State(signedIn = false, ready = true)
    }

    private suspend fun sync(force: Boolean) = mutex.withLock {
        if (!repository.signedIn) {
            if (_state.value.signedIn || !_state.value.ready) {
                _state.value = State(signedIn = false, ready = true)
            }
            return@withLock
        }

        val current = _state.value
        if (!force && current.signedIn && current.ready) return@withLock

        _state.value = current.copy(signedIn = true, loading = true, error = null)

        var error: String? = null
        var playlists: List<MediaCard> = current.playlists
        var songs: List<Track> = current.songs
        var albums: List<MediaCard> = current.albums
        var artists: List<MediaCard> = current.artists
        var liked: List<Track>? = null
        var playedCount = current.playedCount
        try {
            coroutineScope {
                // Each part of the account is fetched independently: a failing
                // playlists or likes request must not discard the Played count
                // (and vice versa).
                val likedJob = async { runCatching { repository.likedSongs() } }
                val songsJob = async { runCatching { repository.librarySongs() } }
                val playedJob = async { runCatching { repository.playedCount() } }
                val playlistsJob = async { runCatching { repository.libraryPlaylists() } }
                val albumsJob = async { runCatching { repository.libraryAlbums() } }
                val artistsJob = async { runCatching { repository.libraryArtists() } }

                val playlistsResult = playlistsJob.await()
                playlistsResult.onSuccess { all ->
                    playlists = all.filterNot { it.id == "SE" }
                }
                albumsJob.await().onSuccess { albums = it }
                artistsJob.await().onSuccess { artists = it }
                val likedResult = likedJob.await()
                likedResult.getOrNull()?.let { liked = it }
                val librarySongs = songsJob.await().getOrNull()
                if (librarySongs != null || liked != null) {
                    songs = (librarySongs.orEmpty() + liked.orEmpty()).distinctBy { it.id }
                }
                if (liked != null && playlists.none { it.id.removePrefix("VL") == "LM" }) {
                    val likedTracks = liked.orEmpty()
                    playlists = listOf(
                        MediaCard(
                            id = "LM",
                            title = "Liked Music",
                            subtitle = "${likedTracks.size} songs",
                            thumbnailUrl = likedTracks.firstOrNull()?.thumbnailUrl,
                            kind = MediaKind.PLAYLIST,
                        ),
                    ) + playlists
                }
                val playedResult = playedJob.await()
                playedResult.onSuccess { playedCount = it }

                val failure = listOfNotNull(
                    playlistsResult.exceptionOrNull(),
                    likedResult.exceptionOrNull(),
                    playedResult.exceptionOrNull(),
                ).firstOrNull()
                if (failure != null) {
                    error = failure.message ?: "Couldn't sync your YouTube Music library."
                }
            }
        } catch (t: Throwable) {
            error = t.message ?: "Couldn't sync your YouTube Music library."
        }

        liked?.let {
            library.setLiked(it)
            repository.updatePlaylistTrackCount("LM", it.size)
        }

        _state.value = State(
            signedIn = true,
            loading = false,
            playlists = playlists,
            songs = songs,
            albums = albums,
            artists = artists,
            likedCount = liked?.size ?: current.likedCount,
            playedCount = playedCount,
            error = error,
            ready = true,
        )

        // Resolve exact track counts for YouTube Music playlists in the background
        // so the library list matches the real number of songs inside each playlist.
        val toVerify = playlists.filter { it.id.removePrefix("VL") != "LM" }.take(30)
        if (toVerify.isNotEmpty()) {
            scope.launch {
                toVerify.forEach { card ->
                    runCatching { repository.playlist(card.id) }
                }
            }
        }
    }

    /** Adds or removes [track] from the account's Liked music. */
    suspend fun setLiked(track: Track, liked: Boolean): Boolean {
        if (!repository.signedIn) return false

        // Update the mirror first so the heart responds instantly, then write
        // through to YouTube Music and roll back if the request fails.
        val current = library.current().liked
        val wasLiked = current.any { it.id == track.id }
        val updated = if (liked) {
            if (wasLiked) current else listOf(track) + current
        } else {
            current.filterNot { it.id == track.id }
        }
        library.setLiked(updated)
        if (wasLiked != liked) {
            _state.value = _state.value.copy(
                likedCount = (_state.value.likedCount + if (liked) 1 else -1).coerceAtLeast(0),
            )
        }

        val ok = repository.setSongLiked(track.id, liked)
        if (!ok) {
            library.setLiked(current)
            if (wasLiked != liked) {
                _state.value = _state.value.copy(
                    likedCount = (_state.value.likedCount + if (liked) -1 else 1).coerceAtLeast(0),
                )
            }
        }
        return ok
    }

    suspend fun setPlaylistSaved(page: com.meoify.music.data.model.DetailPage, saved: Boolean): Boolean {
        if (!repository.signedIn) return false
        val bare = page.id.removePrefix("VL")
        val previous = _state.value
        val card = MediaCard(
            id = "VL$bare",
            kind = if (page.kind == com.meoify.music.data.model.MediaKind.MIX) {
                com.meoify.music.data.model.MediaKind.MIX
            } else {
                com.meoify.music.data.model.MediaKind.PLAYLIST
            },
            title = page.title,
            subtitle = page.subtitle,
            thumbnailUrl = page.thumbnailUrl,
        )
        val next = if (saved) {
            if (previous.playlists.any { it.id.removePrefix("VL") == bare }) {
                previous.playlists
            } else {
                listOf(card) + previous.playlists
            }
        } else {
            previous.playlists.filterNot { it.id.removePrefix("VL") == bare }
        }
        _state.value = previous.copy(playlists = next)

        var ok = repository.setPlaylistSaved(page.id, saved)
        if (!ok && saved && page.tracks.isNotEmpty()) {
            val createdId = repository.createPlaylist(page.title, page.tracks.map { it.id })
            if (createdId != null) {
                ok = true
                _state.value = previous.copy(
                    playlists = listOf(card.copy(id = createdId)) + previous.playlists,
                )
            }
        }
        if (!ok) {
            _state.value = previous
        } else {
            repository.invalidatePlaylistCache(page.id)
            scope.launch { sync(force = true) }
        }
        return ok
    }

    suspend fun createPlaylist(
        name: String,
        tracks: List<Track> = emptyList(),
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): String? {
        val id = repository.createPlaylist(name, tracks.map { it.id }, onProgress) ?: return null
        repository.invalidatePlaylistCache(id)
        sync(force = true)
        return id
    }

    suspend fun deletePlaylist(id: String): Boolean {
        val ok = repository.deletePlaylist(id)
        if (ok) {
            _state.value = _state.value.copy(
                playlists = _state.value.playlists.filterNot { it.id == id },
            )
            scope.launch { sync(force = true) }
        }
        return ok
    }

    suspend fun renamePlaylist(id: String, name: String): Boolean {
        val ok = repository.renamePlaylist(id, name)
        if (ok) {
            _state.value = _state.value.copy(
                playlists = _state.value.playlists.map {
                    if (it.id == id) it.copy(title = name.trim()) else it
                },
            )
            scope.launch { sync(force = true) }
        }
        return ok
    }

    /** Saves the full YouTube Music playlist editor: title, description, privacy, comments and cover. */
    suspend fun editPlaylist(
        id: String,
        title: String,
        description: String,
        privacy: String,
        comments: String,
        coverPath: String? = null,
    ): Boolean {
        val ok = repository.editPlaylist(id, title, description, privacy, comments, coverPath)
        if (ok) {
            _state.value = _state.value.copy(
                playlists = _state.value.playlists.map { card ->
                    if (matchesPlaylistId(card.id, id)) {
                        card.copy(
                            title = title.trim(),
                            thumbnailUrl = coverPath ?: card.thumbnailUrl,
                        )
                    } else {
                        card
                    }
                },
            )
            scope.launch { sync(force = true) }
        }
        return ok
    }

    private fun matchesPlaylistId(a: String, b: String): Boolean =
        a.removePrefix("VL") == b.removePrefix("VL")

    suspend fun addToPlaylist(playlistId: String, track: Track): Boolean {
        val ok = repository.addSongToPlaylist(playlistId, track.id)
        if (ok) scope.launch { sync(force = true) }
        return ok
    }
}
