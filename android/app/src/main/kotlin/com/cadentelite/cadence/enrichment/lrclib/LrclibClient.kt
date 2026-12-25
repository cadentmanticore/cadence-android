// FILE: app/src/main/kotlin/com/cadentelite/cadence/enrichment/lrclib/LrclibClient.kt
// PURPOSE: Retrieves plain and timestamp-synchronized lyrics from LRCLIB using its keyless get and search endpoints.

package com.cadentelite.cadence.enrichment.lrclib

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

@Serializable
data class LrclibResponse(
    val id: Long? = null,
    val trackName: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val duration: Double? = null,
    val instrumental: Boolean? = null,
    val plainLyrics: String? = null,
    val syncedLyrics: String? = null
)

class LrclibClient(
    private val httpClient: OkHttpClient,
    private val dispatchers: DispatcherProvider,
    private val userAgent: String = DEFAULT_USER_AGENT
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun getLyrics(
        title: String,
        artist: String,
        album: String?,
        durationMs: Long?
    ): LrclibResponse? = withContext(dispatchers.io) {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()

        if (cleanTitle.isEmpty() || cleanArtist.isEmpty()) {
            return@withContext null
        }

        val durationSeconds = durationMs
            ?.takeIf { it > 0L }
            ?.let { (it / 1000.0).toInt() }

        val exactResult = requestExact(
            title = cleanTitle,
            artist = cleanArtist,
            album = album?.trim().orEmpty(),
            durationSeconds = durationSeconds
        )

        if (exactResult != null && exactResult.hasLyrics()) {
            return@withContext exactResult
        }

        val searchResults = searchLyrics(
            title = cleanTitle,
            artist = cleanArtist,
            album = album
        )

        selectBestMatch(
            results = searchResults,
            title = cleanTitle,
            artist = cleanArtist,
            album = album,
            durationMs = durationMs
        )
    }

    private suspend fun requestExact(
        title: String,
        artist: String,
        album: String,
        durationSeconds: Int?
    ): LrclibResponse? {
        val builder = BASE_URL.toHttpUrl()
            .newBuilder()
            .addPathSegments("api/get")
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .addQueryParameter("album_name", album)

        durationSeconds?.let {
            builder.addQueryParameter("duration", it.toString())
        }

        val request = Request.Builder()
            .url(builder.build())
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .get()
            .build()

        return httpClient.newCall(request).execute().use { response ->
            if (response.code == 404) return@use null
            if (!response.isSuccessful) {
                throw IOException("LRCLIB get failed: HTTP ${response.code}")
            }
            val body = response.body?.string() ?: return@use null
            runCatching { json.decodeFromString<LrclibResponse>(body) }.getOrNull()
        }
    }

    private suspend fun searchLyrics(
        title: String,
        artist: String,
        album: String?
    ): List<LrclibResponse> {
        val query = listOfNotNull(
            title,
            artist,
            album?.trim()?.takeIf { it.isNotEmpty() }
        ).joinToString(" ")

        val url = BASE_URL.toHttpUrl()
            .newBuilder()
            .addPathSegments("api/search")
            .addQueryParameter("q", query)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .get()
            .build()

        return httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("LRCLIB search failed: HTTP ${response.code}")
            }
            val body = response.body?.string() ?: return@use emptyList()
            runCatching {
                json.decodeFromString<List<LrclibResponse>>(body)
            }.getOrElse { emptyList() }
        }
    }

    private fun selectBestMatch(
        results: List<LrclibResponse>,
        title: String,
        artist: String,
        album: String?,
        durationMs: Long?
    ): LrclibResponse? {
        return results
            .filter { it.hasLyrics() }
            .maxByOrNull { result ->
                var score = 0
                if (result.trackName.equals(title, ignoreCase = true)) score += 40
                if (result.artistName.equals(artist, ignoreCase = true)) score += 40
                if (!album.isNullOrBlank() && result.albumName.equals(album, ignoreCase = true)) score += 10
                if (durationMs != null && result.duration != null) {
                    val difference = kotlin.math.abs(
                        durationMs - (result.duration * 1000.0).toLong()
                    )
                    if (difference <= 3000L) score += 20
                    else if (difference <= 10000L) score += 5
                }
                score
            }
            ?.takeIf { result ->
                result.trackName.equals(title, true) &&
                    result.artistName.equals(artist, true)
            }
    }

    private fun LrclibResponse.hasLyrics(): Boolean =
        !plainLyrics.isNullOrBlank() || !syncedLyrics.isNullOrBlank()

    companion object {
        private const val BASE_URL = "https://lrclib.net"
        private const val DEFAULT_USER_AGENT =
            "Cadence/0.1.0 (Android; LRCLIB lyrics integration)"
    }
}
