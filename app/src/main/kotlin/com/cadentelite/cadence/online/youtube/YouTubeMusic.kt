package com.cadentelite.cadence.online.youtube

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.cadentelite.cadence.security.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class YouTubeResult(val videoId: String, val title: String, val channel: String, val thumbnail: String?)

/**
 * The permitted integration: official YouTube Data API v3 search with the user's own key,
 * with playback handed to the YouTube Music app. Cadence never extracts or downloads streams.
 */
class YouTubeMusic(private val http: OkHttpClient, private val secrets: SecretStore) {
    val hasKey: Boolean get() = secrets.get("yt_key") != null

    fun setKey(key: String) = secrets.put("yt_key", key.trim())

    suspend fun search(query: String): List<YouTubeResult> = withContext(Dispatchers.IO) {
        val key = secrets.get("yt_key") ?: error("Add a YouTube Data API key in Sources first")
        val url = "https://www.googleapis.com/youtube/v3/search".toHttpUrl().newBuilder()
            .addQueryParameter("part", "snippet")
            .addQueryParameter("type", "video")
            .addQueryParameter("videoCategoryId", "10")
            .addQueryParameter("maxResults", "20")
            .addQueryParameter("q", query)
            .build()
        val request = Request.Builder().url(url).header("X-Goog-Api-Key", key).build()
        http.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val reason = runCatching { JSONObject(body).getJSONObject("error").getString("message") }.getOrNull()
                error(reason ?: "YouTube answered ${response.code}")
            }
            val items = JSONObject(body).getJSONArray("items")
            (0 until items.length()).mapNotNull { i ->
                val item = items.getJSONObject(i)
                val id = item.getJSONObject("id").optString("videoId").ifBlank { return@mapNotNull null }
                val snippet = item.getJSONObject("snippet")
                YouTubeResult(
                    id,
                    snippet.getString("title").replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\""),
                    snippet.optString("channelTitle"),
                    snippet.optJSONObject("thumbnails")?.optJSONObject("medium")?.optString("url"),
                )
            }
        }
    }

    fun open(context: Context, videoId: String) = launch(context, "https://music.youtube.com/watch?v=${Uri.encode(videoId)}")

    fun openSearch(context: Context, query: String) = launch(context, "https://music.youtube.com/search?q=${Uri.encode(query)}")

    private fun launch(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val app = Intent(intent).setPackage("com.google.android.apps.youtube.music")
        runCatching { context.startActivity(app) }.onFailure { runCatching { context.startActivity(intent) } }
    }
}
