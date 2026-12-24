// FILE: app/src/main/kotlin/com/cadentelite/cadence/online/audius/AudiusMusicSource.kt
// PURPOSE: Integrates Audius into Cadence's provider-independent MusicSource system with opt-in discovery and stable track identities.

package com.cadentelite.cadence.online.audius

import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.domain.source.MusicSource
import com.cadentelite.cadence.domain.source.MusicSourceCapabilities
import kotlinx.coroutines.flow.first
import java.nio.ByteBuffer
import java.security.MessageDigest

class AudiusMusicSource(
    private val audiusClient: AudiusClient,
    private val settingsDataStore: SettingsDataStore
) : MusicSource {

    override val sourceId: String =
        TrackSourceIds.AUDIUS

    override val displayName: String =
        "Audius"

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

        return audiusClient.search(
            query = query,
            limit = limit
        ).mapNotNull(::toTrack)
    }

    override suspend fun getTrack(
        externalId: String
    ): Track? {
        if (!isEnabled()) {
            return null
        }

        if (externalId.isBlank()) {
            return null
        }

        return audiusClient.getTrack(externalId)
            ?.let(::toTrack)
    }

    private suspend fun isEnabled(): Boolean =
        settingsDataStore.settings.first()
            .discoverySources.audiusEnabled

    private fun toTrack(
        audiusTrack: AudiusClient.AudiusTrack
    ): Track? {
        val externalId = audiusTrack.id
            .trim()
            .takeIf(String::isNotEmpty)
            ?: return null

        val artwork = audiusTrack.artwork

        val artworkUrl = (
            artwork?.large
                ?: artwork?.medium
                ?: artwork?.small
            )?.trim()?.takeIf {
                it.startsWith("https://") ||
                    it.startsWith("http://")
            }

        return Track(
            id = stableId(externalId),
            uri = "",
            title = audiusTrack.title,
            artist = audiusTrack.user?.name
                ?.takeIf(String::isNotBlank)
                ?: "Audius Artist",
            album = audiusTrack.album.orEmpty(),
            albumId = 0L,
            durationMs = (
                (audiusTrack.duration ?: 0.0) * 1000.0
            ).toLong().coerceAtLeast(0L),
            trackNumber = 0,
            dateAdded = 0L,
            filePath = "",
            artworkUri = artworkUrl,
            source = TrackSourceIds.AUDIUS,
            externalId = externalId
        )
    }

    private fun stableId(value: String): Long {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(
                "${TrackSourceIds.AUDIUS}:$value"
                    .toByteArray(Charsets.UTF_8)
            )

        return (ByteBuffer.wrap(digest).long and Long.MAX_VALUE)
            .coerceAtLeast(1L)
    }
}
