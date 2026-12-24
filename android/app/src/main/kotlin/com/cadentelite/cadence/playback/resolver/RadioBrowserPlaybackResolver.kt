// FILE: app/src/main/kotlin/com/cadentelite/cadence/playback/resolver/RadioBrowserPlaybackResolver.kt
// PURPOSE: Returns the directory-provided resolved stream URL for Radio Browser stations.

package com.cadentelite.cadence.playback.resolver

import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds

class RadioBrowserPlaybackResolver : PlaybackResolver {

    override suspend fun resolve(
        track: Track
    ): PlaybackResolution {
        if (track.source != TrackSourceIds.RADIO_BROWSER) {
            return PlaybackResolution.Unavailable(
                "Radio Browser resolver cannot play source: ${track.source}"
            )
        }

        val streamUri = track.uri.trim()

        return if (
            streamUri.startsWith("https://") ||
            streamUri.startsWith("http://")
        ) {
            PlaybackResolution.Resolved(streamUri)
        } else {
            PlaybackResolution.Unavailable(
                "Radio station has no valid resolved stream URL"
            )
        }
    }
}
