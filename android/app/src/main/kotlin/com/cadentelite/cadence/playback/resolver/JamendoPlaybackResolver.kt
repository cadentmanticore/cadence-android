// FILE: app/src/main/kotlin/com/cadentelite/cadence/playback/resolver/JamendoPlaybackResolver.kt
// PURPOSE: Resolves Jamendo track IDs into their direct audio URLs while enforcing opt-in and credential requirements.

package com.cadentelite.cadence.playback.resolver

import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.online.jamendo.JamendoClient
import com.cadentelite.cadence.online.jamendo.JamendoCredentialsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

class JamendoPlaybackResolver(
    private val jamendoClient: JamendoClient,
    private val settingsDataStore: SettingsDataStore,
    private val credentialsStore: JamendoCredentialsStore
) : PlaybackResolver {

    override suspend fun resolve(
        track: Track
    ): PlaybackResolution {
        if (track.source != TrackSourceIds.JAMENDO) {
            return PlaybackResolution.Unavailable(
                "Jamendo resolver cannot play source: ${track.source}"
            )
        }

        val enabled = settingsDataStore.settings.first()
            .discoverySources.jamendoEnabled

        if (!enabled) {
            return PlaybackResolution.Unavailable(
                "Jamendo source is disabled."
            )
        }

        if (!credentialsStore.isConfigured()) {
            return PlaybackResolution.Unavailable(
                "Jamendo client_id is not configured."
            )
        }

        val externalId = track.externalId
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: return PlaybackResolution.Unavailable(
                "Jamendo track ID is missing."
            )

        return try {
            PlaybackResolution.Resolved(
                jamendoClient.resolveStreamUrl(externalId)
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            PlaybackResolution.Unavailable(
                exception.message
                    ?: "Jamendo playback resolution failed."
            )
        }
    }
}
