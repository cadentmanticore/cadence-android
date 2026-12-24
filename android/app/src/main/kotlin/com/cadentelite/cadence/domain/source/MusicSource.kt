// FILE: app/src/main/kotlin/com/cadentelite/cadence/domain/source/MusicSource.kt
// PURPOSE: Defines provider-independent music source identity, capabilities, and catalog operations.

package com.cadentelite.cadence.domain.source

import com.cadentelite.cadence.domain.model.Track

/** Capabilities are explicit because providers do not all support the same operations. */
data class MusicSourceCapabilities(
    val search: Boolean = false,
    val browse: Boolean = false,
    val playback: Boolean = false,
    val playlists: Boolean = false,
    val favorites: Boolean = false,
    val downloads: Boolean = false
)

/**
 * Provider-independent contract for a source of music.
 *
 * Implementations must return normalized domain tracks. Provider-specific
 * authentication, network clients, and playback resolution stay behind the
 * implementation boundary and must not become dependencies of the domain.
 */
interface MusicSource {
    /** Stable, lowercase identifier such as "local" or "audius". */
    val sourceId: String

    /** Human-readable provider name for settings and diagnostics. */
    val displayName: String

    /** Operations supported by this source. */
    val capabilities: MusicSourceCapabilities

    /** Search this source's catalog. Empty queries should return an empty list. */
    suspend fun search(
        query: String,
        limit: Int = DEFAULT_SEARCH_LIMIT
    ): List<Track>

    /** Resolve a provider-owned external ID to a normalized track, if available. */
    suspend fun getTrack(externalId: String): Track?

    companion object {
        const val DEFAULT_SEARCH_LIMIT = 50
    }
}
