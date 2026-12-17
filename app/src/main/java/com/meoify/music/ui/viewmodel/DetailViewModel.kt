package com.meoify.music.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.meoify.music.data.MusicRepository
import com.meoify.music.data.model.DetailPage
import com.meoify.music.data.model.MediaKind
import com.meoify.music.data.model.UiState
import com.meoify.music.download.DownloadManager
import com.meoify.music.ui.navigation.Destination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DetailViewModel(
    private val repository: MusicRepository,
    private val destination: Destination,
    private val downloadManager: DownloadManager? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<DetailPage>>(UiState.Loading)
    val state: StateFlow<UiState<DetailPage>> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.value = UiState.Loading
        viewModelScope.launch {
            runCatching { fetch() }
                .onSuccess { _state.value = UiState.Success(it) }
                .onFailure { _state.value = UiState.Error(it.message ?: "Couldn't load this page.") }
        }
    }

    /** Refreshes the page in the background without flashing the loading state. */
    fun refresh() {
        viewModelScope.launch {
            runCatching { fetch() }
                .onSuccess { _state.value = UiState.Success(it) }
        }
    }

    fun removeTrackLocally(trackId: String) {
        val current = (_state.value as? UiState.Success)?.value ?: return
        _state.value = UiState.Success(
            current.copy(tracks = current.tracks.filterNot { it.id == trackId }),
        )
    }

    private suspend fun fetch(): DetailPage = when (destination) {
        is Destination.Album -> repository.album(destination.id)
        is Destination.Playlist -> fetchPlaylistWithOfflineFallback(destination.id)
        is Destination.Artist -> repository.artist(destination.id)
        is Destination.Browse -> repository.browsePage(
            browseId = destination.browseId,
            params = destination.params,
            title = destination.title,
            subtitle = destination.subtitle,
        )
        is Destination.Liked -> DetailPage(
            id = "liked",
            kind = MediaKind.PLAYLIST,
            title = "Liked Songs",
            subtitle = "",
            tracks = emptyList(),
        )
        is Destination.LocalPlaylist -> DetailPage(
            id = destination.id,
            kind = MediaKind.PLAYLIST,
            title = "Playlist",
            tracks = emptyList(),
        )
        // Downloads and DownloadQueue are rendered directly by DetailScreen.
        else -> error("Unsupported detail destination: ${destination.key}")
    }

    private suspend fun fetchPlaylistWithOfflineFallback(playlistId: String): DetailPage {
        val online = runCatching { repository.playlist(playlistId) }.getOrNull()
        if (online != null) return online

        repository.loadOfflinePlaylist(playlistId)?.let { return it }

        val dm = downloadManager
        if (dm != null) {
            val bare = playlistId.removePrefix("VL")
            val tracked = dm.trackedPlaylists.value.firstOrNull {
                it.id == playlistId || it.id.removePrefix("VL") == bare
            }
            if (tracked != null) {
                val downloadsById = dm.downloads.value.associateBy { it.track.id }
                val tracks = tracked.trackIds.mapNotNull { downloadsById[it]?.track }
                if (tracks.isNotEmpty()) {
                    return DetailPage(
                        id = playlistId,
                        kind = MediaKind.PLAYLIST,
                        title = tracked.name.ifBlank { "Downloaded playlist" },
                        subtitle = "${tracks.size} downloaded ${if (tracks.size == 1) "song" else "songs"}",
                        thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl,
                        tracks = tracks,
                    )
                }
            }
        }
        return repository.playlist(playlistId)
    }
}

class DetailViewModelFactory(
    private val repository: MusicRepository,
    private val destination: Destination,
    private val downloadManager: DownloadManager? = null,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        DetailViewModel(repository, destination, downloadManager) as T
}
