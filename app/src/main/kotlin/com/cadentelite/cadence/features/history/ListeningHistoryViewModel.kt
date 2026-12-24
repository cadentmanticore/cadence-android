// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/history/ListeningHistoryViewModel.kt
// PURPOSE: Exposes reactive listening history with track metadata, play counts, total listening time, and last-played timestamps.

package com.cadentelite.cadence.features.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cadentelite.cadence.data.local.database.TrackEntity
import com.cadentelite.cadence.data.repository.ListeningHistoryRepository
import com.cadentelite.cadence.domain.model.Track
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ListeningHistoryItem(
    val track: Track,
    val playCount: Int,
    val totalListeningMs: Long,
    val lastPlayedAt: Long?
)

class ListeningHistoryViewModel(
    repository: ListeningHistoryRepository
) : ViewModel() {

    val history: StateFlow<List<ListeningHistoryItem>> =
        repository.history
            .map { entries ->
                entries.map { entry ->
                    ListeningHistoryItem(
                        track = entry.track.toDomain(),
                        playCount = entry.stats.playCount,
                        totalListeningMs = entry.stats.totalListeningMs,
                        lastPlayedAt = entry.stats.lastPlayedAt
                    )
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    class Factory(
        private val repository: ListeningHistoryRepository
    ) : ViewModelProvider.Factory {

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(
            modelClass: Class<T>
        ): T {
            require(
                modelClass.isAssignableFrom(
                    ListeningHistoryViewModel::class.java
                )
            )

            return ListeningHistoryViewModel(repository) as T
        }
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
