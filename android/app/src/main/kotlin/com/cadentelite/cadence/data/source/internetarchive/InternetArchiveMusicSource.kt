// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/source/internetarchive/InternetArchiveMusicSource.kt
// PURPOSE: Exposes explicitly public-domain Internet Archive audio items through the normalized MusicSource contract, respecting the user's discovery opt-in setting.

package com.cadentelite.cadence.data.source.internetarchive

import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.domain.source.MusicSource
import com.cadentelite.cadence.domain.source.MusicSourceCapabilities
import kotlinx.coroutines.flow.first
import java.nio.ByteBuffer
import java.security.MessageDigest

class InternetArchiveMusicSource(
    private val internetArchiveClient: InternetArchiveClient,
    private val settingsDataStore: SettingsDataStore
) : MusicSource {

    override val sourceId: String = TrackSourceIds.INTERNET_ARCHIVE
    override val displayName: String = "Internet Archive"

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
        if (!isEnabled() || query.isBlank() || limit <= 0) {
            return emptyList()
        }

        return internetArchiveClient.search(query, limit)
            .map(::toTrack)
    }

    override suspend fun getTrack(
        externalId: String
    ): Track? {
        if (!isEnabled() || externalId.isBlank()) {
            return null
        }

        return internetArchiveClient.getItem(externalId)
            ?.let(::toTrack)
    }

    private suspend fun isEnabled(): Boolean =
        settingsDataStore.settings.first()
            .discoverySources.internetArchiveEnabled

    private fun toTrack(item: InternetArchiveItem): Track = Track(
        id = stableId(item.identifier),
        uri = "https://archive.org/details/${item.identifier}",
        title = item.title,
        artist = item.creator,
        album = item.album,
        albumId = 0L,
        durationMs = 0L,
        trackNumber = 0,
        dateAdded = 0L,
        filePath = "",
        artworkUri = "https://archive.org/services/img/${item.identifier}",
        source = TrackSourceIds.INTERNET_ARCHIVE,
        externalId = item.identifier
    )

    private fun stableId(value: String): Long {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(
                "${TrackSourceIds.INTERNET_ARCHIVE}:$value"
                    .toByteArray(Charsets.UTF_8)
            )

        return (ByteBuffer.wrap(digest).long and Long.MAX_VALUE)
            .coerceAtLeast(1L)
    }
}
