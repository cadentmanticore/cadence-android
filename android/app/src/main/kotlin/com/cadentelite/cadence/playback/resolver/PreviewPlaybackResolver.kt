// FILE: app/src/main/kotlin/com/cadentelite/cadence/playback/resolver/PreviewPlaybackResolver.kt
// PURPOSE: Resolves preview-only tracks to their supplied HTTP(S) clip URLs without treating them as full provider tracks.

package com.cadentelite.cadence.playback.resolver

import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds

class PreviewPlaybackResolver : PlaybackResolver {

    override suspend fun resolve(
        track: Track
    ): PlaybackResolution {
        if (track.source != TrackSourceIds.PREVIEW) {
            return PlaybackResolution.Unavailable(
                "Preview resolver cannot play source: ${track.source}"
            )
        }

        val previewUrl = track.uri.trim()

        val isHttpUrl =
            previewUrl.startsWith("https://", ignoreCase = true) ||
                previewUrl.startsWith("http://", ignoreCase = true)

        if (!isHttpUrl) {
            return PlaybackResolution.Unavailable(
                "Preview URL is missing or invalid."
            )
        }

        return PlaybackResolution.Resolved(previewUrl)
    }
}
