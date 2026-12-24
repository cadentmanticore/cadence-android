// FILE: app/src/main/kotlin/com/cadentelite/cadence/playback/resolver/CompositePlaybackResolver.kt
// PURPOSE: Dispatches playback resolution to the resolver registered for each track source.

package com.cadentelite.cadence.playback.resolver

import com.cadentelite.cadence.domain.model.Track

class CompositePlaybackResolver(
    private val resolvers: Map<String, PlaybackResolver>
) : PlaybackResolver {

    override suspend fun resolve(track: Track): PlaybackResolution =
        resolvers[track.source]?.resolve(track)
            ?: PlaybackResolution.Unavailable(
                "No playback resolver is registered for source: ${track.source}"
            )
}
