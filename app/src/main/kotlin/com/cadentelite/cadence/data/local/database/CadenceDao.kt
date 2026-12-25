// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/local/database/CadenceDao.kt
// PURPOSE: Preserves all existing library, favorites, playlist, listening-history, enrichment-cache (Commit 2), and lyrics-cache (Commit 3) operations.

package com.cadentelite.cadence.data.local.database

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CadenceDao {

    @Query("SELECT * FROM tracks WHERE source = 'local' ORDER BY title COLLATE NOCASE ASC")
    fun observeTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM albums ORDER BY name COLLATE NOCASE ASC")
    fun observeAlbums(): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM artists ORDER BY name COLLATE NOCASE ASC")
    fun observeArtists(): Flow<List<ArtistEntity>>

    @Query("SELECT id FROM tracks WHERE source = 'local'")
    suspend fun getAllTrackIds(): List<Long>

    @Query("SELECT id, dateAdded FROM tracks WHERE source = 'local'")
    suspend fun getTrackFingerprints(): List<TrackFingerprint>

    @Upsert
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlbums(albums: List<AlbumEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtists(artists: List<ArtistEntity>)

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteTracksByIds(ids: List<Long>)

    @Query("DELETE FROM albums")
    suspend fun clearAlbums()

    @Query("DELETE FROM artists")
    suspend fun clearArtists()

    @Query("""
        SELECT tracks.* FROM tracks
        INNER JOIN tracks_fts ON tracks.id = tracks_fts.rowid
        WHERE tracks_fts MATCH :query AND tracks.source = 'local'
        ORDER BY tracks.title COLLATE NOCASE ASC
        LIMIT 200
    """)
    suspend fun searchTracks(query: String): List<TrackEntity>

    @Transaction
    suspend fun replaceLibrary(
        tracks: List<TrackEntity>,
        albums: List<AlbumEntity>,
        artists: List<ArtistEntity>
    ) {
        upsertTracks(tracks)
        clearAlbums()
        upsertAlbums(albums)
        clearArtists()
        upsertArtists(artists)
    }

    /** Persists an online track so it can be favorited, queued in playlists and counted. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTrackIfAbsent(track: TrackEntity): Long

    @Query("SELECT tracks.*, s.playCount AS playCount, s.totalListeningMs AS totalListeningMs, s.lastPlayedAt AS lastPlayedAt FROM tracks INNER JOIN track_play_stats s ON s.trackId = tracks.id ORDER BY s.lastPlayedAt DESC")
    fun observePlayed(): Flow<List<PlayedRow>>

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun maxPlaylistPosition(playlistId: Long): Int

    // Favorites
    @Query("""
        SELECT tracks.* FROM tracks
        INNER JOIN favorites ON favorites.trackId = tracks.id
        ORDER BY favorites.addedAt DESC
    """)
    fun observeFavoriteTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE trackId = :trackId)")
    fun observeIsFavorite(trackId: Long): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE trackId = :trackId")
    suspend fun removeFavorite(trackId: Long)

    @Query("DELETE FROM favorites")
    suspend fun clearFavorites()

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylistById(playlistId: Long): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun updatePlaylist(playlistId: Long, name: String, updatedAt: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("""
        SELECT tracks.* FROM tracks
        INNER JOIN playlist_tracks ON playlist_tracks.trackId = tracks.id
        WHERE playlist_tracks.playlistId = :playlistId
        ORDER BY playlist_tracks.position ASC
    """)
    fun observePlaylistTracks(playlistId: Long): Flow<List<TrackEntity>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    fun observePlaylistEntries(playlistId: Long): Flow<List<PlaylistTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addTrackToPlaylist(entry: PlaylistTrackEntity): Long

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun updatePlaylistTrackPosition(playlistId: Long, trackId: Long, position: Int)

    // Listening history
    @Query("""
        SELECT tracks.*,
            track_play_stats.trackId AS stats_trackId,
            track_play_stats.playCount AS stats_playCount,
            track_play_stats.totalListeningMs AS stats_totalListeningMs,
            track_play_stats.lastPlayedAt AS stats_lastPlayedAt
        FROM tracks
        INNER JOIN track_play_stats ON track_play_stats.trackId = tracks.id
        ORDER BY track_play_stats.lastPlayedAt DESC
    """)
    fun observeListeningHistory(): Flow<List<TrackWithPlayStats>>

    @Query("SELECT * FROM track_play_stats ORDER BY lastPlayedAt DESC")
    fun observeTrackPlayStats(): Flow<List<TrackPlayStatsEntity>>

    @Query("SELECT * FROM track_play_stats WHERE trackId = :trackId LIMIT 1")
    suspend fun getTrackPlayStats(trackId: Long): TrackPlayStatsEntity?

    // Android 8.1-10 ship SQLite older than 3.24, so there is no "ON CONFLICT DO UPDATE".
    @Query("INSERT OR IGNORE INTO track_play_stats (trackId, playCount, totalListeningMs, lastPlayedAt) VALUES (:trackId, 0, 0, NULL)")
    suspend fun createPlayStats(trackId: Long)

    @Query("UPDATE track_play_stats SET playCount = playCount + 1, totalListeningMs = totalListeningMs + :listeningMs, lastPlayedAt = :playedAt WHERE trackId = :trackId")
    suspend fun incrementPlayStats(trackId: Long, listeningMs: Long, playedAt: Long)

    @Transaction
    suspend fun recordTrackPlay(trackId: Long, listeningMs: Long, playedAt: Long) {
        createPlayStats(trackId)
        incrementPlayStats(trackId, listeningMs, playedAt)
    }

    @Query("UPDATE track_play_stats SET totalListeningMs = totalListeningMs + :listeningMs WHERE trackId = :trackId")
    suspend fun addListeningTime(trackId: Long, listeningMs: Long)

    @Query("DELETE FROM track_play_stats WHERE trackId = :trackId")
    suspend fun clearTrackPlayStats(trackId: Long)

    @Query("DELETE FROM track_play_stats")
    suspend fun clearListeningHistory()

    // Metadata enrichment cache — Commit 2
    @Query("SELECT * FROM enrichment_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getEnrichmentCache(cacheKey: String): EnrichmentCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putEnrichmentCache(entry: EnrichmentCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEnrichmentCache(entry: EnrichmentCacheEntity)

    @Query("DELETE FROM enrichment_cache WHERE cacheKey = :cacheKey")
    suspend fun deleteEnrichmentCache(cacheKey: String)

    @Query("DELETE FROM enrichment_cache WHERE expiresAt <= :now")
    suspend fun deleteExpiredEnrichmentCache(now: Long): Int

    @Query("DELETE FROM enrichment_cache")
    suspend fun clearEnrichmentCache()

    @Query("SELECT COUNT(*) FROM enrichment_cache WHERE provider = :provider")
    suspend fun getEnrichmentCacheCount(provider: String): Int

    // Lyrics cache — Commit 3
    @Query("SELECT * FROM lyrics_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getLyricsCache(cacheKey: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyricsCache(entry: LyricsCacheEntity)

    @Query("DELETE FROM lyrics_cache WHERE cacheKey = :cacheKey")
    suspend fun deleteLyricsCache(cacheKey: String)

    @Query("DELETE FROM lyrics_cache WHERE expiresAt <= :now")
    suspend fun deleteExpiredLyricsCache(now: Long): Int

    @Query("DELETE FROM lyrics_cache")
    suspend fun clearLyricsCache()
}

data class TrackFingerprint(val id: Long, val dateAdded: Long)

data class TrackWithPlayStats(
    @Embedded val track: TrackEntity,
    @Embedded(prefix = "stats_") val stats: TrackPlayStatsEntity
)

data class PlayedRow(
    @Embedded val track: TrackEntity,
    val playCount: Int,
    val totalListeningMs: Long,
    val lastPlayedAt: Long?,
)
