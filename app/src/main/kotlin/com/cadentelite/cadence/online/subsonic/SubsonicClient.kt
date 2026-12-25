// FILE: app/src/main/kotlin/com/cadentelite/cadence/online/subsonic/SubsonicClient.kt
// PURPOSE: Implements authenticated Subsonic and OpenSubsonic REST requests for search, track lookup, and streaming URLs.

package com.cadentelite.cadence.online.subsonic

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
import java.security.MessageDigest
import java.security.SecureRandom

class SubsonicClient(
    private val httpClient: OkHttpClient,
    private val dispatchers: DispatcherProvider,
    private val credentialsStore: SubsonicCredentialsStore,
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
    ): List<SubsonicSong> {
        val normalizedQuery = query.trim()

        if (normalizedQuery.isEmpty() || limit <= 0) {
            return emptyList()
        }

        val response = executeJson(
            endpoint = "search3",
            parameters = listOf(
                "query" to normalizedQuery,
                "songCount" to limit.coerceIn(1, MAX_RESULTS).toString(),
                "songOffset" to "0",
                "artistCount" to "0",
                "albumCount" to "0"
            )
        )

        return response.searchResult3
            ?.songs
            .orEmpty()
            .take(limit.coerceAtMost(MAX_RESULTS))
    }

    suspend fun getSong(
        externalId: String
    ): SubsonicSong? {
        val normalizedId = externalId.trim()

        if (normalizedId.isEmpty()) {
            return null
        }

        val response = executeJson(
            endpoint = "getSong",
            parameters = listOf(
                "id" to normalizedId
            )
        )

        return response.song
    }

    suspend fun buildStreamUrl(
        externalId: String
    ): String {
        val normalizedId = externalId.trim()

        require(normalizedId.isNotEmpty()) {
            "Subsonic track ID is missing."
        }

        return withContext(dispatchers.io) {
            val credentials = credentialsStore.get()
                ?: throw SubsonicApiException(
                    "Subsonic server credentials are not configured."
                )

            buildAuthenticatedUrl(
                credentials = credentials,
                endpoint = "stream",
                parameters = listOf(
                    "id" to normalizedId
                )
            ).toString()
        }
    }

    private suspend fun executeJson(
        endpoint: String,
        parameters: List<Pair<String, String>>
    ): SubsonicResponse =
        withContext(dispatchers.io) {
            val credentials = credentialsStore.get()
                ?: throw SubsonicApiException(
                    "Subsonic server credentials are not configured."
                )

            val url = buildAuthenticatedUrl(
                credentials = credentials,
                endpoint = endpoint,
                parameters = parameters
            )

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw SubsonicApiException(
                        "Subsonic request failed: HTTP ${response.code}"
                    )
                }

                val body = response.body?.string()
                    ?: throw SubsonicApiException(
                        "Subsonic returned an empty response."
                    )

                val envelope = try {
                    json.decodeFromString<SubsonicEnvelope>(body)
                } catch (exception: Exception) {
                    throw SubsonicApiException(
                        "Unable to parse the Subsonic response: " +
                            (exception.message ?: "Invalid response")
                    )
                }

                val result = envelope.response

                if (!result.status.equals("ok", ignoreCase = true)) {
                    val errorMessage = result.error?.message
                        ?: "The Subsonic server rejected the request."

                    throw SubsonicApiException(
                        "Subsonic API error: $errorMessage"
                    )
                }

                result
            }
        }

    internal fun buildAuthenticatedUrl(
        credentials: SubsonicCredentials,
        endpoint: String,
        parameters: List<Pair<String, String>>
    ): HttpUrl {
        val builder = credentials.serverUrl
            .toHttpUrl()
            .newBuilder()
            .addPathSegments("rest/$endpoint.view")
            .addQueryParameter("v", API_VERSION)
            .addQueryParameter("c", CLIENT_NAME)
            .addQueryParameter("f", "json")

        val apiKey = credentials.apiKey
            ?.takeIf(String::isNotBlank)

        if (apiKey != null) {
            builder.addQueryParameter("apiKey", apiKey)
        } else {
            val username = credentials.username
                .takeIf(String::isNotBlank)
                ?: throw SubsonicApiException(
                    "Subsonic username is missing."
                )

            val password = credentials.password
                ?: throw SubsonicApiException(
                    "Subsonic password is missing."
                )

            val salt = createSalt()
            val token = md5Hex(password + salt)

            builder
                .addQueryParameter("u", username)
                .addQueryParameter("s", salt)
                .addQueryParameter("t", token)
        }

        parameters.forEach { (name, value) ->
            builder.addQueryParameter(name, value)
        }

        return builder.build()
    }

    private fun createSalt(): String {
        val bytes = ByteArray(SALT_BYTE_COUNT)
        SecureRandom().nextBytes(bytes)

        return bytes.joinToString("") {
            "%02x".format(it)
        }
    }

    private fun md5Hex(value: String): String {
        val digest = MessageDigest.getInstance("MD5")
            .digest(value.toByteArray(Charsets.UTF_8))

        return digest.joinToString("") {
            "%02x".format(it)
        }
    }

    @Serializable
    private data class SubsonicEnvelope(
        @SerialName("subsonic-response")
        val response: SubsonicResponse
    )

    @Serializable
    private data class SubsonicResponse(
        val status: String = "failed",
        val error: SubsonicError? = null,
        @SerialName("searchResult3")
        val searchResult3: SubsonicSearchResult? = null,
        val song: SubsonicSong? = null
    )

    @Serializable
    private data class SubsonicError(
        val code: Int? = null,
        val message: String? = null
    )

    @Serializable
    private data class SubsonicSearchResult(
        @SerialName("song")
        val songs: List<SubsonicSong>? = null
    )

    @Serializable
    data class SubsonicSong(
        val id: String,
        val title: String = "",
        val artist: String? = null,
        val album: String? = null,
        val duration: Int? = null,
        val track: Int? = null,
        val coverArt: String? = null
    )

    class SubsonicApiException(
        message: String
    ) : IOException(message)

    private companion object {
        const val API_VERSION = "1.16.1"
        const val CLIENT_NAME = "Cadence"
        const val MAX_RESULTS = 100
        const val SALT_BYTE_COUNT = 16
    }
}
