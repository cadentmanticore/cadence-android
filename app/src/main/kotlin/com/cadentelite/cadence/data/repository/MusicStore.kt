package com.cadentelite.cadence.data.repository

import com.cadentelite.cadence.data.local.database.AppDatabase
import com.cadentelite.cadence.data.local.database.FavoriteEntity
import com.cadentelite.cadence.data.local.database.PlaylistEntity
import com.cadentelite.cadence.data.local.database.PlaylistTrackEntity
import com.cadentelite.cadence.data.local.database.TrackEntity
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.persistentId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class PlayedTrack(val track: Track, val playCount: Int, val listeningMs: Long, val lastPlayedAt: Long)

fun TrackEntity.toTrack() = Track(
    id = id, uri = uri, title = title, artist = artist, album = album, albumId = albumId,
    durationMs = durationMs, trackNumber = trackNumber, dateAdded = dateAdded, filePath = filePath,
    artworkUri = artworkUri, source = source, externalId = externalId, genre = genre,
)

fun Track.toEntity() = TrackEntity(
    id = persistentId, uri = uri, title = title, artist = artist, album = album, albumId = albumId,
    durationMs = durationMs, trackNumber = trackNumber, dateAdded = dateAdded, filePath = filePath,
    artworkUri = artworkUri, source = source, externalId = externalId, genre = genre,
)

/** Favorites, playlists and history for tracks from any provider. */
class MusicStore(database: AppDatabase) {
    private val dao = database.cadenceDao()

    val favorites: Flow<List<Track>> = dao.observeFavoriteTracks().map { list -> list.map { it.toTrack() } }
    val playlists: Flow<List<PlaylistEntity>> = dao.observePlaylists()
    val played: Flow<List<PlayedTrack>> = dao.observePlayed().map { rows ->
        rows.map { PlayedTrack(it.track.toTrack(), it.playCount, it.totalListeningMs, it.lastPlayedAt ?: 0L) }
    }

    fun isFavorite(track: Track): Flow<Boolean> = dao.observeIsFavorite(track.persistentId)

    suspend fun toggleFavorite(track: Track) {
        if (isFavorite(track).first()) {
            dao.removeFavorite(track.persistentId)
        } else {
            dao.insertTrackIfAbsent(track.toEntity())
            dao.addFavorite(FavoriteEntity(track.persistentId, System.currentTimeMillis()))
        }
    }

    suspend fun ensure(track: Track) { dao.insertTrackIfAbsent(track.toEntity()) }

    fun playlistTracks(id: Long): Flow<List<Track>> =
        dao.observePlaylistTracks(id).map { list -> list.map { it.toTrack() } }

    suspend fun createPlaylist(name: String, tracks: List<Track> = emptyList()): Long {
        val now = System.currentTimeMillis()
        val id = dao.insertPlaylist(PlaylistEntity(name = name.trim().ifEmpty { "Playlist" }, createdAt = now, updatedAt = now))
        tracks.forEach { addToPlaylist(id, it) }
        return id
    }

    suspend fun addToPlaylist(playlistId: Long, track: Track) {
        dao.insertTrackIfAbsent(track.toEntity())
        dao.addTrackToPlaylist(
            PlaylistTrackEntity(playlistId, track.persistentId, dao.maxPlaylistPosition(playlistId) + 1, System.currentTimeMillis()),
        )
    }

    suspend fun removeFromPlaylist(playlistId: Long, track: Track) = dao.removeTrackFromPlaylist(playlistId, track.persistentId)
    suspend fun renamePlaylist(id: Long, name: String) = dao.updatePlaylist(id, name, System.currentTimeMillis())
    suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)
    suspend fun clearFavorites() = dao.clearFavorites()
}
