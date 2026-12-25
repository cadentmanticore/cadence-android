// FILE: app/src/main/kotlin/com/cadentelite/cadence/playback/resolver/PlaybackResolver.kt
// PURPOSE: Defines the asynchronous contract for resolving tracks into playable media URIs.

package com.cadentelite.cadence.playback.resolver

import com.cadentelite.cadence.domain.model.Track

interface PlaybackResolver {

    suspend fun resolve(track: Track): PlaybackResolution
}
