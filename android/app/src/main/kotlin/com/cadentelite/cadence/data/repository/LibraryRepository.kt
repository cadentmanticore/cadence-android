package com.cadentelite.cadence.data.repository

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import com.cadentelite.cadence.data.local.database.AlbumEntity
import com.cadentelite.cadence.data.local.database.AppDatabase
import com.cadentelite.cadence.data.local.database.ArtistEntity
import com.cadentelite.cadence.data.local.database.TrackEntity
import com.cadentelite.cadence.data.local.media.MediaStoreSource
import com.cadentelite.cadence.domain.model.Album
import com.cadentelite.cadence.domain.model.Artist
import com.cadentelite.cadence.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LibraryRepository(
    private val database: AppDatabase,
    private val mediaStoreSource: MediaStoreSource,
    private val dispatchers: DispatcherProvider
) {
    private val dao = database.cadenceDao()

    val tracks: Flow<List<Track>> = dao.observeTracks()
        .map { list -> list.map { it.toDomain() } }
        .flowOn(dispatchers.io)

    val albums: Flow<List<Album>> = dao.observeAlbums()
        .map { list ->
            list.map {
                Album(
                    id = it.id,
                    name = it.name,
                    artist = it.artist,
                    trackCount = it.trackCount,
                    artworkUri = it.artworkUri
                )
            }
        }
        .flowOn(dispatchers.io)

    val artists: Flow<List<Artist>> = dao.observeArtists()
        .map { list ->
            list.map { Artist(name = it.name, trackCount = it.trackCount) }
        }
        .flowOn(dispatchers.io)

    suspend fun syncLibrary(): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            val scanned = mediaStoreSource.queryTracks()
            val existing = dao.getTrackFingerprints().associate { it.id to it.dateAdded }
            val scannedIds = scanned.map { it.id }.toSet()

            val removedIds = existing.keys.filter { it !in scannedIds }
            val changed = scanned.filter { track ->
                existing[track.id]?.let { oldDate -> oldDate != track.dateAdded } ?: true
            }

            if (removedIds.isNotEmpty()) {
                dao.deleteTracksByIds(removedIds)
            }

            if (changed.isNotEmpty() || removedIds.isNotEmpty()) {
                val albums = scanned.groupBy { it.albumId }
                    .map { (albumId, tracks) ->
                        val first = tracks.first()
                        AlbumEntity(
                            id = albumId,
                            name = first.album,
                            artist = first.artist,
                            trackCount = tracks.size,
                            artworkUri = first.artworkUri
                        )
                    }
                val artists = scanned.groupBy { it.artist }
                    .map { (artist, tracks) ->
                        ArtistEntity(name = artist, trackCount = tracks.size)
                    }

                dao.replaceLibrary(
                    tracks = scanned,
                    albums = albums,
                    artists = artists
                )
            }
        }
    }

    suspend fun search(query: String): List<Track> = withContext(dispatchers.io) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val ftsQuery = trimmed.split(Regex("\\s+"))
            .joinToString(" ") { "\"$it\"*" }
        dao.searchTracks(ftsQuery).map { it.toDomain() }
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
        artworkUri = artworkUri,
        source = source,
        externalId = externalId,
        genre = genre
    )
}
