// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/source/radiobrowser/RadioBrowserMusicSource.kt
// PURPOSE: Searches the keyless Radio Browser station directory and normalizes stations into Cadence tracks, respecting the user's discovery opt-in setting.

package com.cadentelite.cadence.data.source.radiobrowser

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.domain.source.MusicSource
import com.cadentelite.cadence.domain.source.MusicSourceCapabilities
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
import java.nio.ByteBuffer
import java.security.MessageDigest

class RadioBrowserMusicSource(
    private val httpClient: OkHttpClient,
    private val dispatchers: DispatcherProvider,
    private val settingsDataStore: SettingsDataStore,
    private val userAgent: String = "Cadence/0.1.0 (Android music player)"
) : MusicSource {

    override val sourceId: String = TrackSourceIds.RADIO_BROWSER
    override val displayName: String = "Radio Browser"

    override val capabilities: MusicSourceCapabilities =
        MusicSourceCapabilities(
            search = true,
            browse = true,
            playback = true
        )

    private val json = Json {
        ignoreUnknownKeys = true
    }

    override suspend fun search(
        query: String,
        limit: Int
    ): List<Track> {
        if (!isEnabled()) {
            return emptyList()
        }

        val normalizedQuery = query.trim()

        if (normalizedQuery.isEmpty() || limit <= 0) {
            return emptyList()
        }

        return withContext(dispatchers.io) {
            val url = API_BASE.toHttpUrl().newBuilder()
                .addPathSegments("json/stations/search")
                .addQueryParameter("name", normalizedQuery)
                .addQueryParameter(
                    "limit",
                    limit.coerceIn(1, MAX_RESULTS).toString()
                )
                .addQueryParameter("hidebroken", "true")
                .addQueryParameter("order", "clickcount")
                .addQueryParameter("reverse", "true")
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
                        "Radio Browser request failed: HTTP ${response.code}"
                    )
                }

                val body = response.body?.string().orEmpty()

                json.decodeFromString<List<RadioBrowserStationDto>>(body)
                    .mapNotNull(::toTrack)
                    .distinctBy { it.externalId }
                    .take(limit.coerceAtMost(MAX_RESULTS))
            }
        }
    }

    override suspend fun getTrack(
        externalId: String
    ): Track? {
        if (!isEnabled()) {
            return null
        }

        val stationUuid = externalId.trim()

        if (stationUuid.isEmpty()) {
            return null
        }

        return withContext(dispatchers.io) {
            val url = API_BASE.toHttpUrl().newBuilder()
                .addPathSegments("json/stations/byuuid")
                .addPathSegment(stationUuid)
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
                        "Radio Browser lookup failed: HTTP ${response.code}"
                    )
                }

                val body = response.body?.string().orEmpty()

                json.decodeFromString<List<RadioBrowserStationDto>>(body)
                    .firstNotNullOfOrNull(::toTrack)
            }
        }
    }

    private suspend fun isEnabled(): Boolean =
        settingsDataStore.settings.first()
            .discoverySources.radioBrowserEnabled

    private fun toTrack(
        station: RadioBrowserStationDto
    ): Track? {
        val uuid = station.stationUuid
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: return null

        val streamUrl = (station.urlResolved ?: station.url)
            ?.trim()
            ?.takeIf {
                it.startsWith("https://") ||
                    it.startsWith("http://")
            }
            ?: return null

        val stationName = station.name
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: "Unnamed radio station"

        return Track(
            id = stableId(uuid),
            uri = streamUrl,
            title = stationName,
            artist = station.country
                ?.trim()
                ?.takeIf(String::isNotEmpty)
                ?: "Internet Radio",
            album = station.tags
                ?.trim()
                ?.takeIf(String::isNotEmpty)
                ?: "Live Radio",
            albumId = 0L,
            durationMs = 0L,
            trackNumber = 0,
            dateAdded = 0L,
            filePath = "",
            artworkUri = station.favicon?.trim()?.takeIf {
                it.startsWith("https://") ||
                    it.startsWith("http://")
            },
            source = TrackSourceIds.RADIO_BROWSER,
            externalId = uuid
        )
    }

    private fun stableId(value: String): Long {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(
                "${TrackSourceIds.RADIO_BROWSER}:$value"
                    .toByteArray(Charsets.UTF_8)
            )

        return (ByteBuffer.wrap(digest).long and Long.MAX_VALUE)
            .coerceAtLeast(1L)
    }

    @Serializable
    private data class RadioBrowserStationDto(
        @SerialName("stationuuid")
        val stationUuid: String? = null,
        val name: String? = null,
        @SerialName("url_resolved")
        val urlResolved: String? = null,
        val url: String? = null,
        val favicon: String? = null,
        val country: String? = null,
        val tags: String? = null
    )

    private companion object {
        const val API_BASE = "https://de1.api.radio-browser.info/"
        const val MAX_RESULTS = 100
    }
}
