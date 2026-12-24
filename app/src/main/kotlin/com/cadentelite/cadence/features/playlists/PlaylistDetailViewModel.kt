// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/playlists/PlaylistDetailViewModel.kt
// PURPOSE: Provides reactive playlist details, track selection, track addition/removal, and playlist ordering operations.

package com.cadentelite.cadence.features.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cadentelite.cadence.data.local.database.PlaylistEntity
import com.cadentelite.cadence.data.local.database.TrackEntity
import com.cadentelite.cadence.data.repository.LibraryRepository
import com.cadentelite.cadence.data.repository.PlaylistsRepository
import com.cadentelite.cadence.domain.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlaylistDetailUiState(
    val playlist: PlaylistEntity? = null,
    val tracks: List<Track> = emptyList(),
    val availableTracks: List<Track> = emptyList(),
    val isLoading: Boolean = true
)

class PlaylistDetailViewModel(
    private val playlistId: Long,
    private val playlistsRepository: PlaylistsRepository,
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    private val playlist = MutableStateFlow<PlaylistEntity?>(null)
    private val playlistLoaded = MutableStateFlow(false)

    val uiState: StateFlow<PlaylistDetailUiState> =
        combine(
            playlist,
            playlistLoaded,
            playlistsRepository.observePlaylistTracks(playlistId),
            libraryRepository.tracks
        ) { playlistEntity, loaded, trackEntities, libraryTracks ->

            val tracks = trackEntities.map { it.toDomain() }
            val playlistTrackIds = tracks.mapTo(mutableSetOf()) { it.id }

            PlaylistDetailUiState(
                playlist = playlistEntity,
                tracks = tracks,
                availableTracks = libraryTracks.filterNot {
                    it.id in playlistTrackIds
                },
                isLoading = !loaded
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PlaylistDetailUiState()
        )

    init {
        viewModelScope.launch {
            playlist.value =
                playlistsRepository.getPlaylistById(playlistId)

            playlistLoaded.value = true
        }
    }

    fun addTrack(track: Track) {
        viewModelScope.launch {
            val currentTracks = uiState.value.tracks

            if (currentTracks.any { it.id == track.id }) {
                return@launch
            }

            playlistsRepository.addTrack(
                playlistId = playlistId,
                trackId = track.id,
                position = currentTracks.size,
                addedAt = System.currentTimeMillis()
            )
        }
    }

    fun removeTrack(trackId: Long) {
        viewModelScope.launch {
            playlistsRepository.removeTrack(
                playlistId = playlistId,
                trackId = trackId
            )

            normalizePositions(
                uiState.value.tracks.filterNot { it.id == trackId }
            )
        }
    }

    fun moveTrack(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            val tracks = uiState.value.tracks.toMutableList()

            if (
                fromIndex !in tracks.indices ||
                toIndex !in tracks.indices ||
                fromIndex == toIndex
            ) {
                return@launch
            }

            val movedTrack = tracks.removeAt(fromIndex)
            tracks.add(toIndex, movedTrack)

            normalizePositions(tracks)
        }
    }

    private suspend fun normalizePositions(tracks: List<Track>) {
        tracks.forEachIndexed { index, track ->
            playlistsRepository.updateTrackPosition(
                playlistId = playlistId,
                trackId = track.id,
                position = index
            )
        }
    }

    private fun TrackEntity.toDomain() = Track(
        id = id,
        uri = uri,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        trackNumber = trackNumber,
        dateAdded = dateAdded,
        filePath = filePath,
        artworkUri = artworkUri
    )

    class Factory(
        private val playlistId: Long,
        private val playlistsRepository: PlaylistsRepository,
        private val libraryRepository: LibraryRepository
    ) : ViewModelProvider.Factory {

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(
            modelClass: Class<T>
        ): T {
            require(
                modelClass.isAssignableFrom(
                    PlaylistDetailViewModel::class.java
                )
            )

            return PlaylistDetailViewModel(
                playlistId = playlistId,
                playlistsRepository = playlistsRepository,
                libraryRepository = libraryRepository
            ) as T
        }
    }
}
