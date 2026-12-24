package com.cadentelite.cadence.features.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cadentelite.cadence.data.repository.LibraryRepository
import com.cadentelite.cadence.domain.model.Album
import com.cadentelite.cadence.domain.model.Artist
import com.cadentelite.cadence.domain.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val tracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val isScanning: Boolean = false
)

class LibraryViewModel(
    private val repository: LibraryRepository
) : ViewModel() {

    private val isScanning = MutableStateFlow(false)

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.tracks,
        repository.albums,
        repository.artists,
        isScanning
    ) { tracks, albums, artists, scanning ->
        LibraryUiState(
            tracks = tracks,
            albums = albums,
            artists = artists,
            isScanning = scanning
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    fun scanLibrary() {
        if (isScanning.value) return
        viewModelScope.launch {
            isScanning.value = true
            repository.syncLibrary()
            isScanning.value = false
        }
    }

    class Factory(private val repository: LibraryRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(repository) as T
        }
    }
}
