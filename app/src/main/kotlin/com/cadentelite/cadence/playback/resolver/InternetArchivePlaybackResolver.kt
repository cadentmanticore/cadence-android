// FILE: app/src/main/kotlin/com/cadentelite/cadence/playback/resolver/InternetArchivePlaybackResolver.kt
// PURPOSE: Resolves Internet Archive item identifiers to verified direct audio-file URLs, limited to explicitly public-domain items.

package com.cadentelite.cadence.playback.resolver

import com.cadentelite.cadence.data.source.internetarchive.InternetArchiveClient
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import kotlinx.coroutines.CancellationException

class InternetArchivePlaybackResolver(
    private val internetArchiveClient: InternetArchiveClient
) : PlaybackResolver {

    override suspend fun resolve(track: Track): PlaybackResolution {
        if (track.source != TrackSourceIds.INTERNET_ARCHIVE) {
            return PlaybackResolution.Unavailable(
                "Internet Archive resolver cannot play source: ${track.source}"
            )
        }

        val identifier = track.externalId
            ?.takeIf(String::isNotBlank)
            ?: return PlaybackResolution.Unavailable(
                "Internet Archive item has no identifier"
            )

        return try {
            val playableUrl =
                internetArchiveClient.resolvePlayableAudioUrl(identifier)
                    ?: return PlaybackResolution.Unavailable(
                        "No explicitly public-domain audio file is available for this Internet Archive item"
                    )

            PlaybackResolution.Resolved(playableUrl)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            PlaybackResolution.Unavailable(
                exception.message
                    ?: "Internet Archive playback resolution failed"
            )
        }
    }
}
