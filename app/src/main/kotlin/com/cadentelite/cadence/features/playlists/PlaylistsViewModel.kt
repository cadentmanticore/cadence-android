// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/playlists/PlaylistsViewModel.kt
// PURPOSE: Exposes playlists as reactive state and handles playlist creation and deletion.

package com.cadentelite.cadence.features.playlists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cadentelite.cadence.data.local.database.PlaylistEntity
import com.cadentelite.cadence.data.repository.PlaylistsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlaylistsViewModel(
    private val playlistsRepository: PlaylistsRepository
) : ViewModel() {

    val playlists: StateFlow<List<PlaylistEntity>> =
        playlistsRepository.playlists.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun createPlaylist(name: String) {
        val normalizedName = name.trim()
        if (normalizedName.isEmpty()) return

        viewModelScope.launch {
            playlistsRepository.createPlaylist(
                name = normalizedName,
                createdAt = System.currentTimeMillis()
            )
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            playlistsRepository.deletePlaylist(id)
        }
    }

    class Factory(
        private val playlistsRepository: PlaylistsRepository
    ) : ViewModelProvider.Factory {

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(PlaylistsViewModel::class.java))
            return PlaylistsViewModel(playlistsRepository) as T
        }
    }
}
