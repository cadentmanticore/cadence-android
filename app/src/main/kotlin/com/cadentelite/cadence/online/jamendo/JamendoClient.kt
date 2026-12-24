// FILE: app/src/main/kotlin/com/cadentelite/cadence/online/jamendo/JamendoClient.kt
// PURPOSE: Provides Jamendo API v3.0 search, track lookup, and direct audio stream URL resolution.

package com.cadentelite.cadence.online.jamendo

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class JamendoClient(
    private val httpClient: OkHttpClient,
    private val dispatchers: DispatcherProvider,
    private val credentialsStore: JamendoCredentialsStore,
    private val userAgent: String =
        "Cadence/0.1.0 (Android music player)"
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun search(
        query: String,
        limit: Int
    ): List<JamendoTrack> {
        val normalizedQuery = query.trim()

        if (normalizedQuery.isEmpty() || limit <= 0) {
            return emptyList()
        }

        val response = executeTracksRequest(
            parameters = listOf(
                "search" to normalizedQuery,
                "limit" to limit.coerceIn(1, MAX_RESULTS).toString()
            )
        )

        return response.results
            .orEmpty()
            .take(limit.coerceAtMost(MAX_RESULTS))
    }

    suspend fun getTrack(
        externalId: String
    ): JamendoTrack? {
        val normalizedId = externalId.trim()

        if (normalizedId.isEmpty()) {
            return null
        }

        return executeTracksRequest(
            parameters = listOf(
                "id" to normalizedId,
                "limit" to "1"
            )
        ).results?.firstOrNull()
    }

    suspend fun resolveStreamUrl(
        externalId: String
    ): String {
        val track = getTrack(externalId)
            ?: throw JamendoApiException(
                "Jamendo track was not found."
            )

        return track.audio
            ?.trim()
            ?.takeIf(::isHttpUrl)
            ?: throw JamendoApiException(
                "Jamendo did not provide a playable audio URL."
            )
    }

    private suspend fun executeTracksRequest(
        parameters: List<Pair<String, String>>
    ): JamendoResponse =
        withContext(dispatchers.io) {
            val clientId = credentialsStore.get()
                ?: throw JamendoApiException(
                    "Jamendo client_id is not configured."
                )

            val url = API_BASE.toHttpUrl()
                .newBuilder()
                .addPathSegments("tracks/")
                .addQueryParameter("client_id", clientId)
                .addQueryParameter("format", "json")
                .addQueryParameter("include", "musicinfo+licenses")
                .apply {
                    parameters.forEach { (name, value) ->
                        addQueryParameter(name, value)
                    }
                }
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw JamendoApiException(
                        "Jamendo request failed: HTTP ${response.code}"
                    )
                }

                val body = response.body?.string()
                    ?: throw JamendoApiException(
                        "Jamendo returned an empty response."
                    )

                val decoded = try {
                    json.decodeFromString<JamendoResponse>(body)
                } catch (exception: Exception) {
                    throw JamendoApiException(
                        "Unable to parse Jamendo response: " +
                            (exception.message ?: "Invalid response")
                    )
                }

                if (
                    !decoded.headers.status.equals(
                        "success",
                        ignoreCase = true
                    )
                ) {
                    throw JamendoApiException(
                        decoded.headers.errorMessage
                            ?: "Jamendo API request was unsuccessful."
                    )
                }

                decoded
            }
        }

    private fun isHttpUrl(value: String): Boolean =
        value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("http://", ignoreCase = true)

    @Serializable
    data class JamendoResponse(
        val headers: JamendoHeaders = JamendoHeaders(),
        val results: List<JamendoTrack>? = null
    )

    @Serializable
    data class JamendoHeaders(
        val status: String = "unknown",
        @SerialName("error_message")
        val errorMessage: String? = null
    )

    @Serializable
    data class JamendoTrack(
        val id: String,
        val name: String = "",
        @SerialName("artist_name")
        val artistName: String = "",
        @SerialName("album_name")
        val albumName: String? = null,
        val duration: Int? = null,
        val image: String? = null,
        @SerialName("album_image")
        val albumImage: String? = null,
        val audio: String? = null,
        val audiodownload: String? = null
    )

    class JamendoApiException(
        message: String
    ) : IOException(message)

    private companion object {
        const val API_BASE = "https://api.jamendo.com/v3.0/"
        const val MAX_RESULTS = 100
    }
}
