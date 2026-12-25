// FILE: app/src/main/kotlin/com/cadentelite/cadence/online/subsonic/SubsonicMusicSource.kt
// PURPOSE: Exposes a configured Subsonic or OpenSubsonic server through Cadence's MusicSource contract.

package com.cadentelite.cadence.online.subsonic

import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.domain.source.MusicSource
import com.cadentelite.cadence.domain.source.MusicSourceCapabilities
import kotlinx.coroutines.flow.first
import java.nio.ByteBuffer
import java.security.MessageDigest

class SubsonicMusicSource(
    private val subsonicClient: SubsonicClient,
    private val settingsDataStore: SettingsDataStore
) : MusicSource {

    override val sourceId: String =
        TrackSourceIds.SUBSONIC

    override val displayName: String =
        "Subsonic"

    override val capabilities: MusicSourceCapabilities =
        MusicSourceCapabilities(
            search = true,
            browse = true,
            playback = true
        )

    override suspend fun search(
        query: String,
        limit: Int
    ): List<Track> {
        if (!isEnabled()) {
            return emptyList()
        }

        if (query.isBlank() || limit <= 0) {
            return emptyList()
        }

        return subsonicClient.search(
            query = query,
            limit = limit
        ).mapNotNull(::toTrack)
            .distinctBy { it.externalId }
    }

    override suspend fun getTrack(
        externalId: String
    ): Track? {
        if (!isEnabled() || externalId.isBlank()) {
            return null
        }

        return subsonicClient.getSong(externalId)
            ?.let(::toTrack)
    }

    private suspend fun isEnabled(): Boolean =
        settingsDataStore.settings.first()
            .discoverySources.subsonicEnabled

    private fun toTrack(
        song: SubsonicClient.SubsonicSong
    ): Track? {
        val externalId = song.id
            .trim()
            .takeIf(String::isNotEmpty)
            ?: return null

        return Track(
            id = stableId(externalId),
            uri = "",
            title = song.title,
            artist = song.artist
                ?.takeIf(String::isNotBlank)
                ?: "Unknown artist",
            album = song.album.orEmpty(),
            albumId = 0L,
            durationMs = (
                (song.duration ?: 0).toLong() * 1000L
            ).coerceAtLeast(0L),
            trackNumber = (song.track ?: 0).coerceAtLeast(0),
            dateAdded = 0L,
            filePath = "",
            artworkUri = null,
            source = TrackSourceIds.SUBSONIC,
            externalId = externalId
        )
    }

    private fun stableId(value: String): Long {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(
                "${TrackSourceIds.SUBSONIC}:$value"
                    .toByteArray(Charsets.UTF_8)
            )

        return (ByteBuffer.wrap(digest).long and Long.MAX_VALUE)
            .coerceAtLeast(1L)
    }
}
