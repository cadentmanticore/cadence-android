// FILE: app/src/main/kotlin/com/cadentelite/cadence/domain/enrichment/MetadataEnrichmentProvider.kt
// PURPOSE: Defines serializable provider-independent metadata enrichment models and contracts for external music metadata services.

package com.cadentelite.cadence.domain.enrichment

import kotlinx.serialization.Serializable

@Serializable
data class MetadataQuery(
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Long? = null
)

@Serializable
data class EnrichedRecording(
    val recordingId: String,
    val title: String,
    val artist: String,
    val album: String?,
    val releaseId: String?,
    val releaseGroupId: String?,
    val durationMs: Long?,
    val score: Int?
)

@Serializable
data class EnrichedArtwork(
    val releaseId: String,
    val imageUrl: String,
    val thumbnailUrl: String?,
    val provider: String = "coverartarchive"
)

@Serializable
data class MetadataEnrichmentResult(
    val recording: EnrichedRecording?,
    val artwork: EnrichedArtwork?
)

interface MetadataEnrichmentProvider {
    val providerId: String
    suspend fun enrich(query: MetadataQuery): MetadataEnrichmentResult
}
