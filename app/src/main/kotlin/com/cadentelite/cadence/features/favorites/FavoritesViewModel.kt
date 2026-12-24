// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/favorites/FavoritesViewModel.kt
// PURPOSE: Exposes favorite tracks as domain models and handles favorite add/remove operations.

package com.cadentelite.cadence.features.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cadentelite.cadence.data.local.database.TrackEntity
import com.cadentelite.cadence.data.repository.FavoritesRepository
import com.cadentelite.cadence.domain.model.Track
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FavoritesViewModel(
    private val repository: FavoritesRepository
) : ViewModel() {

    val favoriteTracks: StateFlow<List<Track>> =
        repository.favoriteTracks
            .map { tracks -> tracks.map { it.toDomain() } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch {
            val isFavorite = favoriteTracks.value.any { it.id == trackId }
            if (isFavorite) {
                repository.removeFavorite(trackId)
            } else {
                repository.addFavorite(
                    trackId = trackId,
                    addedAt = System.currentTimeMillis()
                )
            }
        }
    }

    fun removeFavorite(trackId: Long) {
        viewModelScope.launch {
            repository.removeFavorite(trackId)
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
        private val repository: FavoritesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FavoritesViewModel(repository) as T
        }
    }
}
