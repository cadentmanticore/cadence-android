// FILE: app/src/main/kotlin/com/cadentelite/cadence/online/preview/ItunesPreviewProvider.kt
// PURPOSE: Searches Apple's iTunes Search API and exposes only its short preview clips.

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

class ItunesPreviewProvider(
    private val httpClient: OkHttpClient,
    private val dispatchers: DispatcherProvider,
    private val settingsDataStore: SettingsDataStore,
    private val userAgent: String =
        "Cadence/0.1.0 (Android music player)"
) : PreviewProvider {

    override val providerId: String = "itunes"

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
            .discoverySources.itunesEnabled

        if (!enabled) {
            return emptyList()
        }

        return withContext(dispatchers.io) {
            val url = API_BASE.toHttpUrl()
                .newBuilder()
                .addQueryParameter("media", "music")
                .addQueryParameter("entity", "song")
                .addQueryParameter("term", normalizedQuery)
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
                        "iTunes preview search failed: HTTP ${response.code}"
                    )
                }

                val body = response.body?.string()
                    ?: throw IOException(
                        "iTunes returned an empty response."
                    )

                val decoded = json.decodeFromString<ItunesSearchResponse>(
                    body
                )

                decoded.results
                    .orEmpty()
                    .mapNotNull(::toPreviewTrack)
                    .distinctBy { it.externalId }
                    .take(limit.coerceAtMost(MAX_RESULTS))
            }
        }
    }

    private fun toPreviewTrack(
        item: ItunesTrackDto
    ): PreviewTrack? {
        val previewUrl = item.previewUrl
            ?.trim()
            ?.takeIf(::isHttpUrl)
            ?: return null

        val externalId = item.trackId
            ?.toString()
            ?.takeIf(String::isNotBlank)
            ?: return null

        return PreviewTrack(
            provider = providerId,
            externalId = externalId,
            title = item.trackName.orEmpty(),
            artist = item.artistName.orEmpty(),
            album = item.collectionName,
            artworkUri = item.artworkUrl100
                ?.takeIf(::isHttpUrl),
            previewUrl = previewUrl,
            previewDurationMs = PREVIEW_DURATION_MS
        )
    }

    private fun isHttpUrl(value: String): Boolean =
        value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("http://", ignoreCase = true)

    @Serializable
    private data class ItunesSearchResponse(
        @SerialName("resultCount")
        val resultCount: Int = 0,
        val results: List<ItunesTrackDto>? = null
    )

    @Serializable
    private data class ItunesTrackDto(
        @SerialName("trackId")
        val trackId: Long? = null,
        @SerialName("trackName")
        val trackName: String? = null,
        @SerialName("artistName")
        val artistName: String? = null,
        @SerialName("collectionName")
        val collectionName: String? = null,
        @SerialName("artworkUrl100")
        val artworkUrl100: String? = null,
        @SerialName("previewUrl")
        val previewUrl: String? = null
    )

    private companion object {
        const val API_BASE = "https://itunes.apple.com/search"
        const val MAX_RESULTS = 100
        const val PREVIEW_DURATION_MS = 30_000L
    }
}
