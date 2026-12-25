package com.cadentelite.cadence

import com.cadentelite.cadence.social.ResonanceApi
import com.cadentelite.cadence.social.RoomError
import com.cadentelite.cadence.social.RoomPlayback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Runs the Android Resonance client against a real Cadence server. Skipped unless
 * CADENCE_TEST_SERVER is set, for example http://127.0.0.1:3100 with a throwaway database.
 */
class LiveServerTest {
    private val server = System.getenv("CADENCE_TEST_SERVER").orEmpty()
    private val http = OkHttpClient()

    private fun token(email: String): String {
        fun post(path: String, json: String) = http.newCall(
            Request.Builder().url("$server/api/v1/$path").header("x-cadence", "1")
                .post(json.toRequestBody("application/json".toMediaType())).build(),
        ).execute().use { it.body!!.string() }
        val login = """{"email":"$email","password":"correct horse battery","client":"android"}"""
        post("auth/register", login)
        return Regex("\"token\":\"([^\"]+)\"").find(post("auth/login", login))!!.groupValues[1]
    }

    /** Sends two seconds of synthetic audio to AudD with its public test token. Set CADENCE_TEST_AUDD=1. */
    @Test fun audDAcceptsTheRequest() {
        assumeTrue("Live AudD check not requested", System.getenv("CADENCE_TEST_AUDD") == "1")
        val rate = 16_000
        val data = rate * 2 * 2
        val wav = java.nio.ByteBuffer.allocate(44 + data).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        wav.put("RIFF".toByteArray()).putInt(36 + data).put("WAVEfmt ".toByteArray()).putInt(16)
        wav.putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(data)
        val random = java.util.Random(1)
        repeat(data / 2) { wav.putShort((random.nextInt(8_000) - 4_000).toShort()) }
        val file = java.io.File.createTempFile("probe", ".wav").apply { writeBytes(wav.array()); deleteOnExit() }
        // Noise matches nothing: success means the upload and reply were understood.
        assertEquals(null, com.cadentelite.cadence.recognition.AudD(http).identify(file, "test"))
    }

    @Test fun twoClientsShareARoom() {
        assumeTrue("No test server configured", server.isNotEmpty())
        val run = System.nanoTime()
        val hostToken = token("kt-host-$run@example.com")
        val guestToken = token("kt-guest-$run@example.com")
        val host = ResonanceApi({ server }, { hostToken }, http)
        val guest = ResonanceApi({ server }, { guestToken }, http)

        val code = host.create("Kotlin room", "Host")
        assertEquals(code, guest.join(code.lowercase(), "Guest"))
        host.publish(code, RoomPlayback("Song", "Artist", durationMs = 120_000, positionMs = 1_000, playing = true))
        guest.say(code, "reaction", "🔥")
        guest.addSong(code, "Another", "Artist")

        val view = guest.state(code, 0)
        assertEquals("Song", view.playback!!.title)
        assertEquals(2, view.members.size)
        assertEquals("Another", view.queue.single().title)
        assertTrue(view.events.any { it.body == "🔥" })
        assertEquals(403, assertThrows(RoomError::class.java) { guest.publish(code, view.playback!!) }.status)

        host.leave(code)
        assertEquals(404, assertThrows(RoomError::class.java) { guest.state(code, 0) }.status)
    }
}
