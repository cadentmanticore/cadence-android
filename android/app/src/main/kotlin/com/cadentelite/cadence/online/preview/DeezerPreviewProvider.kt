// FILE: app/src/main/kotlin/com/cadentelite/cadence/online/preview/DeezerPreviewProvider.kt
// PURPOSE: Searches Deezer's keyless catalog and exposes only its short preview clips.

package com.cadentelite.cadence.online.preview

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class DeezerPreviewProvider(
    private val httpClient: OkHttpClient,
    private val dispatchers: DispatcherProvider,
    private val settingsDataStore: SettingsDataStore,
    private val userAgent: String =
        "Cadence/0.1.0 (Android music player)"
) : PreviewProvider {

    override val providerId: String = "deezer"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun search(
        query: String,
        limit: Int
    ): List<PreviewTrack> {
        val normalizedQuery = query.trim()

        if (normalizedQuery.isEmpty() || limit <= 0) {
            return emptyList()
        }

        val enabled = settingsDataStore.settings.first()
            .discoverySources.deezerEnabled

        if (!enabled) {
            return emptyList()
        }

        return withContext(dispatchers.io) {
            val url = API_BASE.toHttpUrl()
                .newBuilder()
                .addQueryParameter("q", normalizedQuery)
                .addQueryParameter(
                    "limit",
                    limit.coerceIn(1, MAX_RESULTS).toString()
                )
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException(
                        "Deezer preview search failed: HTTP ${response.code}"
                    )
                }

                val body = response.body?.string()
                    ?: throw IOException(
                        "Deezer returned an empty response."
                    )

                val decoded = json.decodeFromString<DeezerSearchResponse>(
                    body
                )

                decoded.data
                    .orEmpty()
                    .mapNotNull(::toPreviewTrack)
                    .distinctBy { it.externalId }
                    .take(limit.coerceAtMost(MAX_RESULTS))
            }
        }
    }

    private fun toPreviewTrack(
        item: DeezerTrackDto
    ): PreviewTrack? {
        val previewUrl = item.preview
            ?.trim()
            ?.takeIf(::isHttpUrl)
            ?: return null

        val externalId = item.id
            ?.toString()
            ?.takeIf(String::isNotBlank)
            ?: return null

        return PreviewTrack(
            provider = providerId,
            externalId = externalId,
            title = item.title.orEmpty(),
            artist = item.artist?.name.orEmpty(),
            album = item.album?.title,
            artworkUri = item.album?.coverXl
                ?.takeIf(::isHttpUrl)
                ?: item.album?.cover
                    ?.takeIf(::isHttpUrl),
            previewUrl = previewUrl,
            previewDurationMs = PREVIEW_DURATION_MS
        )
    }

    private fun isHttpUrl(value: String): Boolean =
        value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("http://", ignoreCase = true)

    @Serializable
    private data class DeezerSearchResponse(
        val data: List<DeezerTrackDto>? = null
    )

    @Serializable
    private data class DeezerTrackDto(
        val id: Long? = null,
        val title: String? = null,
        val preview: String? = null,
        val artist: DeezerArtistDto? = null,
        val album: DeezerAlbumDto? = null
    )

    @Serializable
    private data class DeezerArtistDto(
        val name: String? = null
    )

    @Serializable
    private data class DeezerAlbumDto(
        val title: String? = null,
        val cover: String? = null,
        @SerialName("cover_xl")
        val coverXl: String? = null
    )

    private companion object {
        const val API_BASE = "https://api.deezer.com/search"
        const val MAX_RESULTS = 100
        const val PREVIEW_DURATION_MS = 30_000L
    }
}
