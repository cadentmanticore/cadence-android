// FILE: app/src/main/kotlin/com/cadentelite/cadence/online/audius/AudiusClient.kt
// PURPOSE: Provides Audius track search, track lookup, and direct stream URL resolution using the public API and shared OkHttp client.

package com.cadentelite.cadence.online.audius

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class AudiusClient(
    private val httpClient: OkHttpClient,
    private val dispatchers: DispatcherProvider,
    private val userAgent: String = "Cadence/0.1.0 (Android music player)"
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun search(
        query: String,
        limit: Int
    ): List<AudiusTrack> {
        val normalizedQuery = query.trim()

        if (normalizedQuery.isEmpty() || limit <= 0) {
            return emptyList()
        }

        return withContext(dispatchers.io) {
            val url = API_BASE.toHttpUrl().newBuilder()
                .addPathSegments("v1/tracks/search")
                .addQueryParameter("query", normalizedQuery)
                .addQueryParameter(
                    "limit",
                    limit.coerceIn(1, MAX_RESULTS).toString()
                )
                .addQueryParameter("app_name", APP_NAME)
                .build()

            val response = executeJson(url)

            json.decodeFromString<AudiusListResponse>(
                response
            ).data.orEmpty()
        }
    }

    suspend fun getTrack(
        externalId: String
    ): AudiusTrack? {
        val trackId = externalId.trim()

        if (trackId.isEmpty()) {
            return null
        }

        return withContext(dispatchers.io) {
            val url = API_BASE.toHttpUrl().newBuilder()
                .addPathSegments("v1/tracks")
                .addPathSegment(trackId)
                .addQueryParameter("app_name", APP_NAME)
                .build()

            val response = executeJson(url)

            json.decodeFromString<AudiusSingleResponse>(
                response
            ).data
        }
    }

    suspend fun resolveStreamUrl(
        externalId: String
    ): String {
        val trackId = externalId.trim()

        if (trackId.isEmpty()) {
            throw AudiusApiException(
                "Audius track ID is missing"
            )
        }

        return withContext(dispatchers.io) {
            var currentUrl = API_BASE.toHttpUrl().newBuilder()
                .addPathSegments("v1/tracks")
                .addPathSegment(trackId)
                .addPathSegment("stream")
                .addQueryParameter("app_name", APP_NAME)
                .build()

            var lastRedirectUrl: String? = null

            val redirectClient = httpClient.newBuilder()
                .followRedirects(false)
                .followSslRedirects(false)
                .build()

            repeat(MAX_REDIRECTS + 1) {
                val request = Request.Builder()
                    .url(currentUrl)
                    .header("User-Agent", userAgent)
                    .header("Accept", "*/*")
                    .get()
                    .build()

                redirectClient.newCall(request).execute().use { response ->

                    when {
                        response.code in REDIRECT_CODES -> {
                            val location = response.header("Location")
                                ?: throw AudiusApiException(
                                    "Audius stream redirect did not contain a Location header"
                                )

                            val nextUrl = currentUrl.resolve(location)
                                ?: throw AudiusApiException(
                                    "Audius returned an invalid stream redirect URL"
                                )

                            if (
                                nextUrl.scheme != "https" &&
                                nextUrl.scheme != "http"
                            ) {
                                throw AudiusApiException(
                                    "Audius returned an unsupported stream URL scheme"
                                )
                            }

                            lastRedirectUrl = nextUrl.toString()
                            currentUrl = nextUrl
                        }

                        response.code == 401 ||
                            response.code == 403 -> {
                            throw authenticationException(response.code)
                        }

                        response.isSuccessful -> {
                            val finalUrl = lastRedirectUrl
                                ?: throw AudiusApiException(
                                    "Audius stream endpoint did not redirect to a media URL"
                                )

                            return@withContext finalUrl
                        }

                        else -> {
                            throw AudiusApiException(
                                "Audius stream request failed: HTTP ${response.code}"
                            )
                        }
                    }
                }
            }

            throw AudiusApiException(
                "Audius exceeded the maximum stream redirect count"
            )
        }
    }

    private fun executeJson(url: HttpUrl): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .get()
            .build()

        return httpClient.newCall(request).execute().use { response ->
            when {
                response.code == 401 || response.code == 403 -> {
                    throw authenticationException(response.code)
                }

                !response.isSuccessful -> {
                    throw AudiusApiException(
                        "Audius API request failed: HTTP ${response.code}"
                    )
                }

                else -> response.body?.string()
                    ?: throw AudiusApiException(
                        "Audius returned an empty response"
                    )
            }
        }
    }

    private fun authenticationException(
        statusCode: Int
    ) = AudiusApiException(
        "Audius API requires authentication or an API key " +
            "(HTTP $statusCode). No API key is configured."
    )

    @Serializable
    data class AudiusListResponse(
        val data: List<AudiusTrack>? = null
    )

    @Serializable
    data class AudiusSingleResponse(
        val data: AudiusTrack? = null
    )

    @Serializable
    data class AudiusTrack(
        val id: String,
        val title: String = "",
        val duration: Double? = null,
        val user: AudiusUser? = null,
        val artwork: AudiusArtwork? = null,
        val album: String? = null
    )

    @Serializable
    data class AudiusUser(
        val name: String? = null
    )

    @Serializable
    data class AudiusArtwork(
        @SerialName("150x150")
        val small: String? = null,

        @SerialName("480x480")
        val medium: String? = null,

        @SerialName("1000x1000")
        val large: String? = null
    )

    class AudiusApiException(
        message: String
    ) : IOException(message)

    private companion object {
        const val API_BASE = "https://api.audius.co/"
        const val APP_NAME = "Cadence"
        const val MAX_RESULTS = 100
        const val MAX_REDIRECTS = 8

        val REDIRECT_CODES = setOf(
            301,
            302,
            303,
            307,
            308
        )
    }
}
