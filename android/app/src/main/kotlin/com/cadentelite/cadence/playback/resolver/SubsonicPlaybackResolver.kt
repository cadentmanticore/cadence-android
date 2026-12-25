// FILE: app/src/main/kotlin/com/cadentelite/cadence/playback/resolver/SubsonicPlaybackResolver.kt
// PURPOSE: Resolves Subsonic track IDs into authenticated streaming URLs while respecting the existing opt-in setting.

package com.cadentelite.cadence.playback.resolver

import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.online.subsonic.SubsonicClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

class SubsonicPlaybackResolver(
    private val subsonicClient: SubsonicClient,
    private val settingsDataStore: SettingsDataStore
) : PlaybackResolver {

    override suspend fun resolve(
        track: Track
    ): PlaybackResolution {
        if (track.source != TrackSourceIds.SUBSONIC) {
            return PlaybackResolution.Unavailable(
                "Subsonic resolver cannot play source: ${track.source}"
            )
        }

        val enabled = settingsDataStore.settings.first()
            .discoverySources.subsonicEnabled

        if (!enabled) {
            return PlaybackResolution.Unavailable(
                "Subsonic source is disabled"
            )
        }

        val externalId = track.externalId
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: return PlaybackResolution.Unavailable(
                "Subsonic track ID is missing"
            )

        return try {
            PlaybackResolution.Resolved(
                subsonicClient.buildStreamUrl(externalId)
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            PlaybackResolution.Unavailable(
                exception.message
                    ?: "Subsonic playback resolution failed"
            )
        }
    }
}
