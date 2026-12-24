// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/nowplaying/PlayerViewModel.kt
// PURPOSE: Exposes playback, queue, and independent lyrics state; loads lyrics only when the current track changes.

package com.cadentelite.cadence.features.nowplaying

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cadentelite.cadence.domain.model.PlayerUiState
import com.cadentelite.cadence.domain.model.QueueUiState
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.enrichment.lrclib.LyricsRepository
import com.cadentelite.cadence.enrichment.lrclib.TrackLyrics
import com.cadentelite.cadence.playback.engine.PlayerConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LyricsUiState(
    val trackMediaId: String? = null,
    val lyrics: TrackLyrics? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

class PlayerViewModel(
    private val connection: PlayerConnection,
    private val lyricsRepository: LyricsRepository
) : ViewModel() {

    val state: StateFlow<PlayerUiState> = connection.state
    val queueState: StateFlow<QueueUiState> = connection.queueState

    private val _lyricsState = MutableStateFlow(LyricsUiState())
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                refreshPosition()
                delay(500)
            }
        }
        observeCurrentTrackForLyrics()
    }

    private fun observeCurrentTrackForLyrics() {
        viewModelScope.launch {
            connection.state
                .map { it.currentTrack }
                .distinctUntilChanged { old, new -> old?.mediaId == new?.mediaId }
                .collect { track ->
                    if (track == null) _lyricsState.value = LyricsUiState()
                    else loadLyrics(track)
                }
        }
    }

    private suspend fun loadLyrics(track: Track) {
        val mediaId = track.mediaId
        _lyricsState.value = LyricsUiState(trackMediaId = mediaId, isLoading = true)

        try {
            val lyrics = lyricsRepository.getLyrics(track)
            if (connection.state.value.currentTrack?.mediaId != mediaId) return
            _lyricsState.value = LyricsUiState(
                trackMediaId = mediaId, lyrics = lyrics, isLoading = false
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            _lyricsState.value = LyricsUiState(
                trackMediaId = mediaId, isLoading = false,
                error = "Lyrics could not be loaded."
            )
        }
    }

    fun playQueue(tracks: List<Track>, index: Int) { connection.playQueue(tracks, index) }

    fun replaceQueue(tracks: List<Track>, startIndex: Int = 0, playWhenReady: Boolean = true) {
        connection.replaceQueue(tracks, startIndex, playWhenReady)
    }

    fun removeQueueItem(trackId: Long) { connection.removeQueueItem(trackId) }
    fun reorderQueueItem(fromIndex: Int, toIndex: Int) { connection.reorderQueueItem(fromIndex, toIndex) }
    fun clearQueue() { connection.clearQueue() }
    fun seekToQueueIndex(index: Int) { connection.seekToQueueIndex(index) }
    fun togglePlayPause() { connection.togglePlayPause() }
    fun skipNext() { connection.skipNext() }
    fun skipPrevious() { connection.skipPrevious() }
    fun seekTo(ms: Long) { connection.seekTo(ms) }
    fun toggleShuffle() { connection.toggleShuffle() }
    fun cycleRepeatMode() { connection.cycleRepeatMode() }
    fun refreshPosition() { connection.refreshPosition() }

    class Factory(
        private val connection: PlayerConnection,
        private val lyricsRepository: LyricsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(PlayerViewModel::class.java))
            return PlayerViewModel(connection = connection, lyricsRepository = lyricsRepository) as T
        }
    }
}
