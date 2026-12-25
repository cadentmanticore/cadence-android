// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/source/local/LocalMediaStoreMusicSource.kt
// PURPOSE: Adapts the existing MediaStore index to the provider-independent MusicSource contract without changing current library or playback flows.

package com.cadentelite.cadence.data.source.local

import com.cadentelite.cadence.data.local.media.MediaStoreSource
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.domain.source.MusicSource
import com.cadentelite.cadence.domain.source.MusicSourceCapabilities

class LocalMediaStoreMusicSource(
    private val mediaStoreSource: MediaStoreSource
) : MusicSource {

    override val sourceId: String =
        TrackSourceIds.LOCAL

    override val displayName: String =
        "Device library"

    override val capabilities: MusicSourceCapabilities =
        MusicSourceCapabilities(
            search = true,
            browse = true,
            playback = true,
            playlists = false,
            favorites = false,
            downloads = false
        )

    override suspend fun search(
        query: String,
        limit: Int
    ): List<Track> {
        val normalizedQuery = query.trim()

        if (normalizedQuery.isEmpty() || limit <= 0) {
            return emptyList()
        }

        return mediaStoreSource.queryTracks()
            .asSequence()
            .map { entity ->
                Track(
                    id = entity.id,
                    uri = entity.uri,
                    title = entity.title,
                    artist = entity.artist,
                    album = entity.album,
                    albumId = entity.albumId,
                    durationMs = entity.durationMs,
                    trackNumber = entity.trackNumber,
                    dateAdded = entity.dateAdded,
                    filePath = entity.filePath,
                    artworkUri = entity.artworkUri,
                    source = TrackSourceIds.LOCAL,
                    externalId = entity.id.toString()
                )
            }
            .filter { track ->
                track.title.contains(
                    normalizedQuery,
                    ignoreCase = true
                ) ||
                track.artist.contains(
                    normalizedQuery,
                    ignoreCase = true
                ) ||
                track.album.contains(
                    normalizedQuery,
                    ignoreCase = true
                )
            }
            .take(limit)
            .toList()
    }

    override suspend fun getTrack(
        externalId: String
    ): Track? {
        val localId = externalId.toLongOrNull()
            ?: return null

        return mediaStoreSource.queryTracks()
            .firstOrNull { it.id == localId }
            ?.let { entity ->
                Track(
                    id = entity.id,
                    uri = entity.uri,
                    title = entity.title,
                    artist = entity.artist,
                    album = entity.album,
                    albumId = entity.albumId,
                    durationMs = entity.durationMs,
                    trackNumber = entity.trackNumber,
                    dateAdded = entity.dateAdded,
                    filePath = entity.filePath,
                    artworkUri = entity.artworkUri,
                    source = TrackSourceIds.LOCAL,
                    externalId = entity.id.toString()
                )
            }
    }
}
