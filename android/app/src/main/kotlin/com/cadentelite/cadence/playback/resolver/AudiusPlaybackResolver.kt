// FILE: app/src/main/kotlin/com/cadentelite/cadence/playback/resolver/AudiusPlaybackResolver.kt
// PURPOSE: Resolves Audius track identifiers into direct streaming URLs while enforcing the existing opt-in source setting.

package com.cadentelite.cadence.playback.resolver

import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.online.audius.AudiusClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

class AudiusPlaybackResolver(
    private val audiusClient: AudiusClient,
    private val settingsDataStore: SettingsDataStore
) : PlaybackResolver {

    override suspend fun resolve(
        track: Track
    ): PlaybackResolution {
        if (track.source != TrackSourceIds.AUDIUS) {
            return PlaybackResolution.Unavailable(
                "Audius resolver cannot play source: ${track.source}"
            )
        }

        val enabled = settingsDataStore.settings.first()
            .discoverySources.audiusEnabled

        if (!enabled) {
            return PlaybackResolution.Unavailable(
                "Audius source is disabled"
            )
        }

        val externalId = track.externalId
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: return PlaybackResolution.Unavailable(
                "Audius track ID is missing"
            )

        return try {
            val streamUrl = audiusClient.resolveStreamUrl(externalId)

            PlaybackResolution.Resolved(streamUrl)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            PlaybackResolution.Unavailable(
                exception.message
                    ?: "Audius playback resolution failed"
            )
        }
    }
}
