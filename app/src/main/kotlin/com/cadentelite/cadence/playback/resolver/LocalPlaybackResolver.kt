// FILE: app/src/main/kotlin/com/cadentelite/cadence/playback/resolver/LocalPlaybackResolver.kt
// PURPOSE: Resolves local-library tracks directly without changing their existing playback URI.

package com.cadentelite.cadence.playback.resolver

import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds

class LocalPlaybackResolver : PlaybackResolver {

    override suspend fun resolve(track: Track): PlaybackResolution {
        return if (track.source == TrackSourceIds.LOCAL) {
            PlaybackResolution.Resolved(track.uri)
        } else {
            PlaybackResolution.Unavailable(
                reason = "No playback resolver is registered for source: ${track.source}"
            )
        }
    }
}
