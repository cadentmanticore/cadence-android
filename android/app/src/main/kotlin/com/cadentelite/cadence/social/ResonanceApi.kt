package com.cadentelite.cadence.social

import com.cadentelite.cadence.domain.model.Track
import java.io.IOException
import java.net.URLEncoder
import kotlin.math.abs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@Serializable
data class RoomPlayback(val title: String = "", val artist: String = "", val album: String = "", val durationMs: Long = 0, val positionMs: Long = 0, val playing: Boolean = false)

@Serializable
data class RoomMember(val id: Int, val name: String, val canControl: Boolean, val you: Boolean, val online: Boolean)

@Serializable
data class RoomSong(val id: Int, val title: String, val artist: String, val addedBy: String)

@Serializable
data class RoomEvent(val id: Int, val name: String, val kind: String, val body: String)

@Serializable
data class RoomView(
    val serverNow: Long,
    val name: String,
    val code: String,
    val isHost: Boolean,
    val canControl: Boolean,
    val playback: RoomPlayback? = null,
    val playbackAt: Long = 0,
    val members: List<RoomMember> = emptyList(),
    val queue: List<RoomSong> = emptyList(),
    val events: List<RoomEvent> = emptyList(),
)

class RoomError(val status: Int, message: String) : IOException(message)

/** Blocking client for the Resonance endpoints of the user's own Cadence server. */
class ResonanceApi(private val base: () -> String, private val token: () -> String?, private val http: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    private fun call(path: String, body: JsonObject? = null): String {
        val bearer = token()?.takeIf { it.isNotEmpty() } ?: throw RoomError(401, "Sign in to your Cadence server first")
        val request = Request.Builder().url("${base().trimEnd('/')}/api/v1/$path")
            .header("x-cadence", "1").header("Authorization", "Bearer $bearer")
        if (body != null) request.post(body.toString().toRequestBody("application/json".toMediaType()))
        http.newCall(request.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val reason = runCatching { json.parseToJsonElement(text).jsonObject["error"]?.jsonPrimitive?.contentOrNull }.getOrNull()
                throw RoomError(response.code, reason ?: "Server error ${response.code}")
            }
            return text
        }
    }

    private fun code(reply: String) = json.parseToJsonElement(reply).jsonObject.getValue("code").jsonPrimitive.content

    fun create(room: String, displayName: String): String =
        code(call("rooms", buildJsonObject { put("name", room); put("displayName", displayName) }))

    fun join(code: String, displayName: String): String =
        code(call("rooms/join", buildJsonObject { put("code", code); put("displayName", displayName) }))

    fun state(code: String, after: Int): RoomView =
        json.decodeFromString(RoomView.serializer(), call("rooms/state?code=${URLEncoder.encode(code, "UTF-8")}&after=$after"))

    fun publish(code: String, p: RoomPlayback) {
        call("rooms/playback", buildJsonObject {
            put("code", code); put("title", p.title); put("artist", p.artist); put("album", p.album)
            put("durationMs", p.durationMs); put("positionMs", p.positionMs); put("playing", p.playing)
        })
    }

    fun say(code: String, kind: String, text: String) {
        call("rooms/say", buildJsonObject { put("code", code); put("kind", kind); put("body", text) })
    }

    fun addSong(code: String, title: String, artist: String) {
        call("rooms/queue", buildJsonObject { put("code", code); put("action", "add"); put("title", title); put("artist", artist) })
    }

    fun removeSong(code: String, id: Int) {
        call("rooms/queue", buildJsonObject { put("code", code); put("action", "remove"); put("id", id) })
    }

    fun manage(code: String, memberId: Int, action: String) {
        call("rooms/member", buildJsonObject { put("code", code); put("memberId", memberId); put("action", action) })
    }

    fun leave(code: String) {
        call("rooms/leave", buildJsonObject { put("code", code) })
    }
}

/** What this device's player was doing at a given moment. */
data class LocalPlayback(val title: String, val artist: String, val positionMs: Long, val durationMs: Long, val playing: Boolean, val atMs: Long)

object Sync {
    const val DRIFT_MS = 1_500L
    private const val JUMP_MS = 3_000L

    /** Where the room's song should be now, compensating for server age and half the request time. */
    fun expectedPosition(view: RoomView, roundTripMs: Long, sinceReceivedMs: Long = 0): Long {
        val p = view.playback ?: return 0
        if (!p.playing) return p.positionMs
        val age = (view.serverNow - view.playbackAt).coerceAtLeast(0) + roundTripMs.coerceAtLeast(0) / 2 + sinceReceivedMs
        val position = p.positionMs + age
        return if (p.durationMs > 0) position.coerceAtMost(p.durationMs) else position
    }

    /** True when the person changed something themselves since [before]: song, play state or a seek. */
    fun userChanged(before: LocalPlayback?, now: LocalPlayback, isHost: Boolean): Boolean {
        if (before == null) return false
        if (before.title != now.title || before.artist != now.artist) return true
        if (before.playing != now.playing) {
            // A co-host whose single copy of a song simply finished must not pause the whole room.
            val ended = !now.playing && now.durationMs > 0 && now.positionMs >= now.durationMs - DRIFT_MS
            return isHost || !ended
        }
        val expected = before.positionMs + if (before.playing) now.atMs - before.atMs else 0
        return abs(now.positionMs - expected) > JUMP_MS
    }
}

private fun plain(text: String) = text.lowercase().filter { it.isLetterOrDigit() }

/** Finds this device's copy of a song by title and artist. Never guesses on the title. */
fun matchTrack(tracks: List<Track>, title: String, artist: String): Track? {
    val wanted = plain(title)
    if (wanted.isEmpty()) return null
    val by = plain(artist)
    return tracks.firstOrNull { track ->
        val other = plain(track.artist)
        plain(track.title) == wanted && (by.isEmpty() || other == by || (other.isNotEmpty() && (other.contains(by) || by.contains(other))))
    }
}
