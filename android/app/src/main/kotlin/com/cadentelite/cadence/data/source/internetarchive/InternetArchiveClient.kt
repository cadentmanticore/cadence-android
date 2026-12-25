// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/source/internetarchive/InternetArchiveClient.kt
// PURPOSE: Provides keyless Internet Archive audio search, item metadata lookup, public-domain validation, and direct audio-file resolution.

package com.cadentelite.cadence.data.source.internetarchive

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class InternetArchiveClient(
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
    ): List<InternetArchiveItem> {
        val normalizedQuery = query.trim()

        if (normalizedQuery.isEmpty() || limit <= 0) {
            return emptyList()
        }

        return withContext(dispatchers.io) {
            val escapedQuery = escapeLucenePhrase(normalizedQuery)

            val searchQuery =
                "mediatype:audio AND " +
                    "(licenseurl:publicdomain OR rights:publicdomain " +
                    "OR rights:\"public domain\") AND \"$escapedQuery\""

            val urlBuilder = SEARCH_URL.toHttpUrl().newBuilder()
                .addQueryParameter("q", searchQuery)
                .addQueryParameter(
                    "rows",
                    limit.coerceIn(1, MAX_RESULTS).toString()
                )
                .addQueryParameter("page", "1")
                .addQueryParameter("output", "json")

            SEARCH_FIELDS.forEach { field ->
                urlBuilder.addQueryParameter("fl[]", field)
            }

            val root = executeJson(urlBuilder.build().toString())

            val docs = root["response"]
                ?.jsonObject
                ?.get("docs")
                ?.jsonArray
                ?: return@withContext emptyList()

            docs.mapNotNull { element ->
                element.jsonObject.toItemOrNull()
            }
                .filter { it.isExplicitlyPublicDomain() }
                .distinctBy { it.identifier }
                .take(limit.coerceAtMost(MAX_RESULTS))
        }
    }

    suspend fun getItem(
        identifier: String
    ): InternetArchiveItem? {
        val normalizedIdentifier = identifier.trim()

        if (normalizedIdentifier.isEmpty()) {
            return null
        }

        return withContext(dispatchers.io) {
            val url = METADATA_BASE.toHttpUrl().newBuilder()
                .addPathSegment(normalizedIdentifier)
                .build()

            val root = executeJson(url.toString())

            val metadata = root["metadata"]?.jsonObject
                ?: return@withContext null

            metadata.toItemOrNull(normalizedIdentifier)
                ?.takeIf { it.isExplicitlyPublicDomain() }
        }
    }

    suspend fun resolvePlayableAudioUrl(
        identifier: String
    ): String? {
        val normalizedIdentifier = identifier.trim()

        if (normalizedIdentifier.isEmpty()) {
            return null
        }

        return withContext(dispatchers.io) {
            val url = METADATA_BASE.toHttpUrl().newBuilder()
                .addPathSegment(normalizedIdentifier)
                .build()

            val root = executeJson(url.toString())

            val metadata = root["metadata"]?.jsonObject
                ?: return@withContext null

            val item = metadata.toItemOrNull(normalizedIdentifier)
                ?: return@withContext null

            if (!item.isExplicitlyPublicDomain()) {
                return@withContext null
            }

            val files = root["files"]?.jsonArray
                ?: return@withContext null

            val chosenFile = files.mapNotNull { element ->
                element.jsonObjectOrNull()?.toAudioFileOrNull()
            }.sortedWith(
                compareBy<InternetArchiveAudioFile> { it.formatRank }
                    .thenBy { if (it.isOriginal) 0 else 1 }
            ).firstOrNull()
                ?: return@withContext null

            DOWNLOAD_BASE.toHttpUrl().newBuilder()
                .addPathSegment(normalizedIdentifier)
                .addPathSegment(chosenFile.name)
                .build()
                .toString()
        }
    }

    private fun executeJson(url: String): JsonObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .get()
            .build()

        return httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException(
                    "Internet Archive request failed: HTTP ${response.code}"
                )
            }

            val body = response.body?.string().orEmpty()
            json.parseToJsonElement(body).jsonObject
        }
    }

    private fun JsonObject.toItemOrNull(
        fallbackIdentifier: String? = null
    ): InternetArchiveItem? {
        val identifier = stringValue("identifier")
            ?.takeIf(String::isNotBlank)
            ?: fallbackIdentifier
            ?: return null

        return InternetArchiveItem(
            identifier = identifier,
            title = stringValue("title")
                ?.ifBlank { identifier }
                ?: identifier,
            creator = stringValue("creator")
                ?.ifBlank { "Internet Archive" }
                ?: "Internet Archive",
            album = stringValue("album")
                ?.ifBlank { "" }
                ?: "",
            description = stringValue("description") ?: "",
            year = stringValue("year") ?: "",
            licenseUrl = stringValue("licenseurl") ?: "",
            rights = stringValue("rights") ?: ""
        )
    }

    private fun JsonObject.stringValue(
        key: String
    ): String? = this[key]?.stringValue()

    private fun JsonElement.stringValue(): String? = when (this) {
        is JsonArray ->
            joinToString(", ") { it.stringValue().orEmpty() }
                .ifBlank { null }

        is JsonObject -> null
        is JsonPrimitive -> contentOrNull
        else -> null
    }

    private fun JsonElement.jsonObjectOrNull(): JsonObject? =
        runCatching { jsonObject }.getOrNull()

    private fun JsonObject.toAudioFileOrNull(): InternetArchiveAudioFile? {
        val name = stringValue("name")
            ?.takeIf(String::isNotBlank)
            ?: return null

        val format = stringValue("format").orEmpty()
        val source = stringValue("source").orEmpty()

        val lowerName = name.lowercase()
        val lowerFormat = format.lowercase()

        val rank = when {
            "vbr mp3" in lowerFormat ||
                lowerName.endsWith(".mp3") -> 0

            "mp3" in lowerFormat -> 1

            "ogg vorbis" in lowerFormat ||
                lowerName.endsWith(".ogg") -> 2

            "flac" in lowerFormat ||
                lowerName.endsWith(".flac") -> 3

            "wave" in lowerFormat ||
                lowerName.endsWith(".wav") ||
                lowerName.endsWith(".wave") -> 4

            "mpeg" in lowerFormat -> 5

            else -> return null
        }

        return InternetArchiveAudioFile(
            name = name,
            formatRank = rank,
            isOriginal = source.equals("original", ignoreCase = true)
        )
    }

    private fun InternetArchiveItem.isExplicitlyPublicDomain(): Boolean {
        val license = licenseUrl.lowercase()
        val rightsText = rights.lowercase()

        return if (license.isNotBlank()) {
            "publicdomain" in license ||
                "public-domain" in license
        } else {
            "public domain" in rightsText
        }
    }

    private fun escapeLucenePhrase(value: String): String =
        value.replace("\\", "\\\\")
            .replace("\"", "\\\"")

    private data class InternetArchiveAudioFile(
        val name: String,
        val formatRank: Int,
        val isOriginal: Boolean
    )

    private companion object {
        const val SEARCH_URL = "https://archive.org/advancedsearch.php"
        const val METADATA_BASE = "https://archive.org/metadata/"
        const val DOWNLOAD_BASE = "https://archive.org/download/"
        const val MAX_RESULTS = 50

        val SEARCH_FIELDS = listOf(
            "identifier",
            "title",
            "creator",
            "album",
            "description",
            "year",
            "licenseurl",
            "rights"
        )
    }
}

data class InternetArchiveItem(
    val identifier: String,
    val title: String,
    val creator: String,
    val album: String,
    val description: String,
    val year: String,
    val licenseUrl: String,
    val rights: String
)
