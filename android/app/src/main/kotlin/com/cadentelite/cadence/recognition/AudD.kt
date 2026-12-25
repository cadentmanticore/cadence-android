package com.cadentelite.cadence.recognition

import com.cadentelite.cadence.settings.Recognized
import java.io.File
import java.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody

/** Music recognition through AudD (https://docs.audd.io). The user supplies their own API token. */
class AudD(private val http: OkHttpClient, private val endpoint: String = "https://api.audd.io/") {

    /** Blocking. Returns null when AudD has no match; throws [IOException] with a readable reason on failure. */
    fun identify(audio: File, token: String, now: Long = System.currentTimeMillis()): Recognized? {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("api_token", token)
            .addFormDataPart("file", audio.name, audio.asRequestBody("audio/mp4".toMediaType()))
            .build()
        http.newCall(Request.Builder().url(endpoint).post(body).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Recognition service returned ${response.code}")
            return parse(response.body?.string().orEmpty(), now)
        }
    }

    companion object {
        fun parse(raw: String, now: Long): Recognized? {
            val json = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull()
                ?: throw IOException("Recognition service sent an unreadable reply")
            if (json["status"]?.jsonPrimitive?.contentOrNull != "success") {
                val error = json["error"] as? JsonObject
                val code = error?.get("error_code")?.jsonPrimitive?.intOrNull
                throw IOException(
                    when (code) {
                        900, 901, 903 -> "AudD rejected the API token. Check it and try again."
                        902 -> "Your AudD request quota is used up."
                        300 -> "The clip was too short or too quiet to fingerprint."
                        else -> error?.get("error_message")?.jsonPrimitive?.contentOrNull?.take(160) ?: "Recognition failed"
                    },
                )
            }
            val result = json["result"] as? JsonObject ?: return null
            fun field(name: String) = result[name]?.jsonPrimitive?.contentOrNull.orEmpty().take(200)
            val title = field("title")
            if (title.isEmpty()) return null
            return Recognized(title, field("artist"), field("album"), field("song_link"), now)
        }
    }
}
