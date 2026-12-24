// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/repository/PlaylistsRepository.kt
// PURPOSE: Provides playlist creation, editing, deletion, track management, and reactive playlist data.

package com.cadentelite.cadence.data.repository

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import com.cadentelite.cadence.data.local.database.AppDatabase
import com.cadentelite.cadence.data.local.database.PlaylistEntity
import com.cadentelite.cadence.data.local.database.PlaylistTrackEntity
import com.cadentelite.cadence.data.local.database.TrackEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class PlaylistsRepository(
    database: AppDatabase,
    private val dispatchers: DispatcherProvider
) {
    private val dao = database.cadenceDao()

    val playlists: Flow<List<PlaylistEntity>> =
        dao.observePlaylists()
            .flowOn(dispatchers.io)

    suspend fun getPlaylistById(
        playlistId: Long
    ): PlaylistEntity? = withContext(dispatchers.io) {
        dao.getPlaylistById(playlistId)
    }

    suspend fun createPlaylist(
        name: String,
        createdAt: Long
    ): Long = withContext(dispatchers.io) {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty()) {
            "Playlist name cannot be empty."
        }

        dao.insertPlaylist(
            PlaylistEntity(
                name = normalizedName,
                createdAt = createdAt,
                updatedAt = createdAt
            )
        )
    }

    suspend fun updatePlaylist(
        playlistId: Long,
        name: String,
        updatedAt: Long
    ) = withContext(dispatchers.io) {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty()) {
            "Playlist name cannot be empty."
        }

        dao.updatePlaylist(
            playlistId = playlistId,
            name = normalizedName,
            updatedAt = updatedAt
        )
    }

    suspend fun deletePlaylist(playlistId: Long) =
        withContext(dispatchers.io) {
            dao.deletePlaylist(playlistId)
        }

    fun observePlaylistTracks(
        playlistId: Long
    ): Flow<List<TrackEntity>> =
        dao.observePlaylistTracks(playlistId)
            .flowOn(dispatchers.io)

    fun observePlaylistEntries(
        playlistId: Long
    ): Flow<List<PlaylistTrackEntity>> =
        dao.observePlaylistEntries(playlistId)
            .flowOn(dispatchers.io)

    suspend fun addTrack(
        playlistId: Long,
        trackId: Long,
        position: Int,
        addedAt: Long
    ): Long = withContext(dispatchers.io) {
        dao.addTrackToPlaylist(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = trackId,
                position = position,
                addedAt = addedAt
            )
        )
    }

    suspend fun removeTrack(
        playlistId: Long,
        trackId: Long
    ) = withContext(dispatchers.io) {
        dao.removeTrackFromPlaylist(
            playlistId = playlistId,
            trackId = trackId
        )
    }

    suspend fun updateTrackPosition(
        playlistId: Long,
        trackId: Long,
        position: Int
    ) = withContext(dispatchers.io) {
        dao.updatePlaylistTrackPosition(
            playlistId = playlistId,
            trackId = trackId,
            position = position
        )
    }
}
