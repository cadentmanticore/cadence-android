// FILE: app/src/main/kotlin/com/cadentelite/cadence/online/jamendo/JamendoMusicSource.kt
// PURPOSE: Exposes Jamendo as an opt-in full music source with stable track identities.

package com.cadentelite.cadence.online.jamendo

import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.domain.source.MusicSource
import com.cadentelite.cadence.domain.source.MusicSourceCapabilities
import kotlinx.coroutines.flow.first
import java.nio.ByteBuffer
import java.security.MessageDigest

class JamendoMusicSource(
    private val jamendoClient: JamendoClient,
    private val settingsDataStore: SettingsDataStore,
    private val credentialsStore: JamendoCredentialsStore
) : MusicSource {

    override val sourceId: String =
        TrackSourceIds.JAMENDO

    override val displayName: String =
        "Jamendo"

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
        if (!isAvailable()) {
            return emptyList()
        }

        if (query.isBlank() || limit <= 0) {
            return emptyList()
        }

        return jamendoClient.search(
            query = query,
            limit = limit
        ).mapNotNull(::toTrack)
            .distinctBy { it.externalId }
    }

    override suspend fun getTrack(
        externalId: String
    ): Track? {
        if (!isAvailable() || externalId.isBlank()) {
            return null
        }

        return jamendoClient.getTrack(externalId)
            ?.let(::toTrack)
    }

    private suspend fun isAvailable(): Boolean {
        val enabled = settingsDataStore.settings.first()
            .discoverySources.jamendoEnabled

        return enabled && credentialsStore.isConfigured()
    }

    private fun toTrack(
        jamendoTrack: JamendoClient.JamendoTrack
    ): Track? {
        val externalId = jamendoTrack.id
            .trim()
            .takeIf(String::isNotEmpty)
            ?: return null

        val artworkUri = sequenceOf(
            jamendoTrack.image,
            jamendoTrack.albumImage
        ).firstOrNull { candidate ->
            candidate
                ?.trim()
                ?.let(::isHttpUrl) == true
        }?.trim()

        return Track(
            id = stableId(externalId),
            uri = "",
            title = jamendoTrack.name,
            artist = jamendoTrack.artistName
                .ifBlank { "Unknown artist" },
            album = jamendoTrack.albumName.orEmpty(),
            albumId = 0L,
            durationMs = (
                (jamendoTrack.duration ?: 0).toLong() * 1000L
            ).coerceAtLeast(0L),
            trackNumber = 0,
            dateAdded = 0L,
            filePath = "",
            artworkUri = artworkUri,
            source = TrackSourceIds.JAMENDO,
            externalId = externalId
        )
    }

    private fun stableId(value: String): Long {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(
                "${TrackSourceIds.JAMENDO}:$value"
                    .toByteArray(Charsets.UTF_8)
            )

        return (ByteBuffer.wrap(digest).long and Long.MAX_VALUE)
            .coerceAtLeast(1L)
    }

    private fun isHttpUrl(value: String): Boolean =
        value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("http://", ignoreCase = true)
}
