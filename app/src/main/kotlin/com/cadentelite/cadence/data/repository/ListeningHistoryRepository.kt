// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/repository/ListeningHistoryRepository.kt
// PURPOSE: Exposes listening history and track statistics, and records qualified plays and listening time.

package com.cadentelite.cadence.data.repository

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import com.cadentelite.cadence.data.local.database.AppDatabase
import com.cadentelite.cadence.data.local.database.TrackPlayStatsEntity
import com.cadentelite.cadence.data.local.database.TrackWithPlayStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class ListeningHistoryRepository(
    database: AppDatabase,
    private val dispatchers: DispatcherProvider
) {
    private val dao = database.cadenceDao()

    val history: Flow<List<TrackWithPlayStats>> =
        dao.observeListeningHistory()
            .flowOn(dispatchers.io)

    val trackPlayStats: Flow<List<TrackPlayStatsEntity>> =
        dao.observeTrackPlayStats()
            .flowOn(dispatchers.io)

    suspend fun getTrackPlayStats(
        trackId: Long
    ): TrackPlayStatsEntity? = withContext(dispatchers.io) {
        dao.getTrackPlayStats(trackId)
    }

    /**
     * Records one already-qualified play.
     *
     * The playback layer is responsible for deciding whether a track start
     * qualifies before calling this method.
     */
    suspend fun recordTrackPlay(
        trackId: Long,
        listeningMs: Long,
        playedAt: Long
    ) = withContext(dispatchers.io) {
        require(listeningMs >= 0L) {
            "Listening time cannot be negative."
        }

        dao.recordTrackPlay(
            trackId = trackId,
            listeningMs = listeningMs,
            playedAt = playedAt
        )
    }

    suspend fun addListeningTime(
        trackId: Long,
        listeningMs: Long
    ) = withContext(dispatchers.io) {
        require(listeningMs >= 0L) {
            "Listening time cannot be negative."
        }

        dao.addListeningTime(
            trackId = trackId,
            listeningMs = listeningMs
        )
    }

    suspend fun clearTrackPlayStats(trackId: Long) =
        withContext(dispatchers.io) {
            dao.clearTrackPlayStats(trackId)
        }

    suspend fun clearHistory() =
        withContext(dispatchers.io) {
            dao.clearListeningHistory()
        }
}
