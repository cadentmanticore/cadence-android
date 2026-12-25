// FILE: app/src/main/kotlin/com/cadentelite/cadence/playback/resolver/PlaybackResolution.kt
// PURPOSE: Represents the result of resolving a Cadence track into a playable URI.

package com.cadentelite.cadence.playback.resolver

sealed interface PlaybackResolution {

    data class Resolved(
        val uri: String
    ) : PlaybackResolution

    data class Unavailable(
        val reason: String
    ) : PlaybackResolution
}
