package com.cadentelite.cadence.online.subsonic

import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.domain.model.fnv64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class ServerAlbum(val id: String, val name: String, val artist: String, val songs: Int, val artworkUrl: String?)

/** Connection test and library browsing for Subsonic / Navidrome servers. */
class SubsonicBrowser(
    private val client: SubsonicClient,
    private val credentials: SubsonicCredentialsStore,
    private val http: OkHttpClient,
) {
    private suspend fun call(endpoint: String, parameters: List<Pair<String, String>>): JSONObject = withContext(Dispatchers.IO) {
        val saved = credentials.get() ?: error("No server configured")
        val url = client.buildAuthenticatedUrl(saved, endpoint, parameters)
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) error("Server answered ${response.code}")
            val root = JSONObject(response.body!!.string()).getJSONObject("subsonic-response")
            if (root.optString("status") != "ok") {
                error(root.optJSONObject("error")?.optString("message") ?: "Server rejected the request")
            }
            root
        }
    }

    suspend fun ping(): String {
        val root = call("ping", emptyList())
        return "Connected · ${root.optString("type", "Subsonic")} ${root.optString("serverVersion", root.optString("version"))}"
    }

    private fun cover(id: String): String? {
        val saved = credentials.get() ?: return null
        if (id.isBlank()) return null
        return client.buildAuthenticatedUrl(saved, "getCoverArt", listOf("id" to id, "size" to "600")).toString()
    }

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    suspend fun albums(offset: Int = 0, size: Int = 100): List<ServerAlbum> =
        call("getAlbumList2", listOf("type" to "alphabeticalByName", "size" to "$size", "offset" to "$offset"))
            .optJSONObject("albumList2")?.optJSONArray("album").objects().map {
                ServerAlbum(it.getString("id"), it.optString("name"), it.optString("artist"), it.optInt("songCount"), cover(it.optString("coverArt")))
            }

    suspend fun albumTracks(albumId: String): List<Track> =
        call("getAlbum", listOf("id" to albumId)).getJSONObject("album").optJSONArray("song").objects().map { song ->
            val id = song.getString("id")
            Track(
                id = fnv64("subsonic:$id"), uri = "cadence://subsonic/$id",
                title = song.optString("title"), artist = song.optString("artist", "Unknown artist"),
                album = song.optString("album"), albumId = 0, durationMs = song.optLong("duration") * 1000,
                trackNumber = song.optInt("track"), dateAdded = 0, filePath = "",
                artworkUri = cover(song.optString("coverArt")), source = TrackSourceIds.SUBSONIC, externalId = id,
                genre = song.optString("genre"),
            )
        }
}
