package com.cadentelite.cadence.online.jellyfin

import android.content.Context
import android.provider.Settings.Secure
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.domain.model.fnv64
import com.cadentelite.cadence.domain.source.MusicSource
import com.cadentelite.cadence.domain.source.MusicSourceCapabilities
import com.cadentelite.cadence.security.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/** Jellyfin server: password sign-in yields a token; only the token is stored (encrypted). */
class Jellyfin(context: Context, private val http: OkHttpClient, private val secrets: SecretStore) : MusicSource {
    private val deviceId = Secure.getString(context.contentResolver, Secure.ANDROID_ID) ?: "cadence"

    override val sourceId = TrackSourceIds.JELLYFIN
    override val displayName = "Jellyfin"
    override val capabilities = MusicSourceCapabilities(search = true, browse = true, playback = true, downloads = true)

    val server: String? get() = secrets.get("jf_server")
    private val token: String? get() = secrets.get("jf_token")
    private val userId: String? get() = secrets.get("jf_user")
    val isConfigured: Boolean get() = server != null && token != null

    private fun authHeader(token: String?) =
        "MediaBrowser Client=\"Cadence\", Device=\"Android\", DeviceId=\"$deviceId\", Version=\"2.0.0\"" +
            (token?.let { ", Token=\"$it\"" } ?: "")

    suspend fun signIn(server: String, user: String, password: String) = withContext(Dispatchers.IO) {
        val base = server.trim().trimEnd('/')
        val body = JSONObject().put("Username", user).put("Pw", password).toString()
            .toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url("$base/Users/AuthenticateByName")
            .header("Authorization", authHeader(null)).post(body).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error(if (response.code == 401) "Wrong user name or password" else "Server answered ${response.code}")
            val json = JSONObject(response.body!!.string())
            secrets.put("jf_server", base)
            secrets.put("jf_token", json.getString("AccessToken"))
            secrets.put("jf_user", json.getJSONObject("User").getString("Id"))
        }
    }

    fun signOut() = listOf("jf_server", "jf_token", "jf_user").forEach { secrets.put(it, "") }

    private suspend fun items(parameters: List<Pair<String, String>>): List<Track> = withContext(Dispatchers.IO) {
        val base = server ?: return@withContext emptyList()
        val url = "$base/Users/$userId/Items".toHttpUrl().newBuilder()
            .addQueryParameter("IncludeItemTypes", "Audio")
            .addQueryParameter("Recursive", "true")
            .addQueryParameter("Fields", "Genres,DateCreated")
        parameters.forEach { url.addQueryParameter(it.first, it.second) }
        val request = Request.Builder().url(url.build()).header("Authorization", authHeader(token)).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Jellyfin answered ${response.code}")
            val array = JSONObject(response.body!!.string()).getJSONArray("Items")
            (0 until array.length()).map { toTrack(array.getJSONObject(it)) }
        }
    }

    private fun toTrack(item: JSONObject): Track {
        val id = item.getString("Id")
        return Track(
            id = fnv64("jellyfin:$id"),
            uri = "cadence://jellyfin/$id",
            title = item.optString("Name", "Unknown title"),
            artist = item.optString("AlbumArtist").ifBlank { item.optJSONArray("Artists")?.optString(0).orEmpty() }.ifBlank { "Unknown artist" },
            album = item.optString("Album", "Unknown album"),
            albumId = 0,
            durationMs = item.optLong("RunTimeTicks") / 10_000,
            trackNumber = item.optInt("IndexNumber"),
            dateAdded = 0,
            filePath = "",
            artworkUri = "$server/Items/${item.optString("AlbumId").ifBlank { id }}/Images/Primary?maxHeight=600",
            source = sourceId,
            externalId = id,
            genre = item.optJSONArray("Genres")?.optString(0).orEmpty(),
        )
    }

    override suspend fun search(query: String, limit: Int): List<Track> =
        if (!isConfigured) emptyList() else items(listOf("SearchTerm" to query, "Limit" to limit.toString()))

    suspend fun browse(start: Int, limit: Int = 100): List<Track> =
        items(listOf("SortBy" to "Album,IndexNumber", "StartIndex" to start.toString(), "Limit" to limit.toString()))

    override suspend fun getTrack(externalId: String): Track? = items(listOf("Ids" to externalId)).firstOrNull()

    fun streamUrl(externalId: String): String? {
        val base = server ?: return null
        return "$base/Audio/$externalId/stream?static=true&api_key=${token ?: return null}"
    }
}
