// FILE: app/src/main/kotlin/com/cadentelite/cadence/enrichment/musicbrainz/MusicBrainzClient.kt
// PURPOSE: Performs rate-conscious MusicBrainz recording searches and converts provider JSON into normalized metadata models.

package com.cadentelite.cadence.enrichment.musicbrainz

import com.cadentelite.cadence.domain.enrichment.EnrichedRecording
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class MusicBrainzClient(
    private val httpClient: OkHttpClient,
    private val userAgent: String = DEFAULT_USER_AGENT
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun searchRecordings(
        title: String,
        artist: String,
        limit: Int = DEFAULT_LIMIT
    ): List<EnrichedRecording> = withContext(Dispatchers.IO) {
        val normalizedTitle = title.trim()
        val normalizedArtist = artist.trim()

        if (normalizedTitle.isEmpty() || normalizedArtist.isEmpty()) {
            return@withContext emptyList()
        }

        val safeLimit = limit.coerceIn(1, MAX_LIMIT)

        val url = BASE_URL.toHttpUrl()
            .newBuilder()
            .addPathSegments("recording")
            .addQueryParameter("query", buildRecordingQuery(normalizedTitle, normalizedArtist))
            .addQueryParameter("fmt", "json")
            .addQueryParameter("limit", safeLimit.toString())
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("MusicBrainz request failed: HTTP ${response.code}")
            }

            val responseBody = response.body?.string()
                ?: throw IOException("MusicBrainz returned an empty response.")

            val root = json.parseToJsonElement(responseBody).jsonObject

            root["recordings"]
                ?.jsonArray
                ?.mapNotNull(::parseRecording)
                ?: emptyList()
        }
    }

    private fun buildRecordingQuery(title: String, artist: String): String =
        "recording:\"${escapeLucene(title)}\" AND artist:\"${escapeLucene(artist)}\""

    private fun escapeLucene(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun parseRecording(element: JsonElement): EnrichedRecording? {
        val recording = element as? JsonObject ?: return null
        val recordingId = recording.string("id") ?: return null
        val title = recording.string("title") ?: return null
        val artist = parseArtistCredit(recording["artist-credit"]) ?: "Unknown artist"

        val releases = recording["releases"]?.let { it as? JsonArray }.orEmpty()
        val firstRelease = releases.firstOrNull() as? JsonObject
        val releaseGroup = firstRelease?.get("release-group") as? JsonObject

        return EnrichedRecording(
            recordingId = recordingId,
            title = title,
            artist = artist,
            album = firstRelease?.string("title"),
            releaseId = firstRelease?.string("id"),
            releaseGroupId = releaseGroup?.string("id"),
            durationMs = recording.long("length"),
            score = recording.int("score")
        )
    }

    private fun parseArtistCredit(element: JsonElement?): String? {
        val entries = element as? JsonArray ?: return null
        return entries.mapNotNull { entry ->
            val artistObject = entry as? JsonObject ?: return@mapNotNull null
            val name = artistObject.string("name")
                ?: (artistObject["artist"] as? JsonObject)?.string("name")
            name?.takeIf { it.isNotBlank() }
        }.joinToString(", ").takeIf { it.isNotBlank() }
    }

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull

    private fun JsonObject.long(key: String): Long? =
        this[key]?.jsonPrimitive?.longOrNull

    private fun JsonObject.int(key: String): Int? =
        this[key]?.jsonPrimitive?.intOrNull

    companion object {
        private const val BASE_URL = "https://musicbrainz.org/ws/2"
        private const val DEFAULT_LIMIT = 5
        private const val MAX_LIMIT = 25
        const val DEFAULT_USER_AGENT = "Cadence/0.1.0 (Android)"
    }
}
