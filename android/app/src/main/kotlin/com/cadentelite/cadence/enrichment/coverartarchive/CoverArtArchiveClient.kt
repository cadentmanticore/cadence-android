// FILE: app/src/main/kotlin/com/cadentelite/cadence/enrichment/coverartarchive/CoverArtArchiveClient.kt
// PURPOSE: Resolves MusicBrainz release identifiers to Cover Art Archive front-cover artwork without downloading artwork into memory.

package com.cadentelite.cadence.enrichment.coverartarchive

import com.cadentelite.cadence.domain.enrichment.EnrichedArtwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.UUID

class CoverArtArchiveClient(
    private val httpClient: OkHttpClient
) {
    suspend fun getFrontCover(releaseId: String): EnrichedArtwork? = withContext(Dispatchers.IO) {
        val normalizedId = releaseId.trim()
        if (!isValidUuid(normalizedId)) return@withContext null

        val url = BASE_URL.toHttpUrl()
            .newBuilder()
            .addPathSegments("release")
            .addPathSegment(normalizedId)
            .addPathSegment("front-500")
            .build()

        val request = Request.Builder()
            .url(url)
            .header("Accept", "image/*")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 404) return@withContext null
                throw IOException("Cover Art Archive request failed: HTTP ${response.code}")
            }

            val imageUrl = response.request.url.toString()

            EnrichedArtwork(
                releaseId = normalizedId,
                imageUrl = imageUrl,
                thumbnailUrl = imageUrl
            )
        }
    }

    private fun isValidUuid(value: String): Boolean =
        runCatching { UUID.fromString(value) }.isSuccess

    companion object {
        private const val BASE_URL = "https://coverartarchive.org"
    }
}
