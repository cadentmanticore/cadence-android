// FILE: app/src/main/kotlin/com/cadentelite/cadence/online/preview/PreviewProvider.kt
// PURPOSE: Defines a provider-independent model and contract for short music discovery previews.

package com.cadentelite.cadence.online.preview

data class PreviewTrack(
    val provider: String,
    val externalId: String,
    val title: String,
    val artist: String,
    val album: String?,
    val artworkUri: String?,
    val previewUrl: String,
    val previewDurationMs: Long
)

interface PreviewProvider {
    val providerId: String

    suspend fun search(
        query: String,
        limit: Int
    ): List<PreviewTrack>
}
