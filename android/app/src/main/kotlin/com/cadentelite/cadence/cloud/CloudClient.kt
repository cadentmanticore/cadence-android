package com.cadentelite.cadence.cloud

import android.content.Context
import android.os.Build
import com.cadentelite.cadence.BuildConfig
import com.cadentelite.cadence.di.AppContainer
import com.cadentelite.cadence.settings.CadenceJson
import com.cadentelite.cadence.settings.Settings
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class DeviceCommand(val id: String, val type: String, val payload: String)

/** Client for the user's own Cadence server. The session token is kept in the Android Keystore store. */
class CloudClient(private val context: Context, private val app: AppContainer) {
    private val token get() = app.secrets.get("cloud_token")
    val signedIn get() = token != null
    var email: String
        get() = app.secrets.get("cloud_email").orEmpty()
        private set(value) = app.secrets.put("cloud_email", value)

    private val deviceId: String
        get() = app.secrets.get("cloud_device") ?: UUID.randomUUID().toString().also { app.secrets.put("cloud_device", it) }

    private suspend fun call(method: String, path: String, body: JsonObject? = null): JsonObject = withContext(Dispatchers.IO) {
        val base = app.settings.value.cloudUrl.trimEnd('/')
        if (!isAllowedUrl(base)) throw IOException("Enter your server address, starting with https://")
        val request = Request.Builder().url("$base/api/v1/$path").header("x-cadence", "1")
        token?.let { request.header("Authorization", "Bearer $it") }
        val payload = body?.toString()?.toRequestBody("application/json".toMediaType())
        request.method(method, payload ?: if (method == "GET") null else "{}".toRequestBody("application/json".toMediaType()))
        app.http.newCall(request.build()).execute().use { response ->
            val json = runCatching { Json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject }.getOrDefault(JsonObject(emptyMap()))
            if (response.code == 401 && token != null) app.secrets.put("cloud_token", "")
            if (!response.isSuccessful) throw IOException(json["error"]?.jsonPrimitive?.content ?: "Server error ${response.code}")
            json
        }
    }

    suspend fun register(mail: String, password: String) {
        call("POST", "auth/register", buildJsonObject { put("email", mail); put("password", password) })
    }

    suspend fun signIn(mail: String, password: String, code: String) {
        val result = call("POST", "auth/login", buildJsonObject { put("email", mail); put("password", password); put("code", code); put("client", "android") })
        app.secrets.put("cloud_token", result["token"]?.jsonPrimitive?.content ?: throw IOException("No session returned"))
        email = mail
        heartbeat(false)
    }

    suspend fun signOut() {
        runCatching { call("POST", "auth/logout") }
        app.secrets.put("cloud_token", "")
        email = ""
    }

    suspend fun requestReset(mail: String): String =
        call("POST", "auth/forgot", buildJsonObject { put("email", mail) })["message"]?.jsonPrimitive?.content.orEmpty()

    suspend fun deleteAccount(password: String) {
        call("POST", "account/delete", buildJsonObject { put("password", password) })
        app.secrets.put("cloud_token", "")
    }

    /** Registers this device. Model, API level and app version always; the last crash only when asked. */
    suspend fun heartbeat(includeCrash: Boolean) {
        call("POST", "devices/heartbeat", buildJsonObject {
            put("deviceId", deviceId)
            put("model", "${Build.MANUFACTURER} ${Build.MODEL}".take(80))
            put("androidVersion", Build.VERSION.RELEASE)
            put("apiLevel", Build.VERSION.SDK_INT)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("allowCommands", app.settings.value.allowDeviceCommands)
            if (includeCrash) put("diagnostics", CrashLog.read(context).ifEmpty { "No crash recorded" })
        })
    }

    suspend fun backup() {
        call("PUT", "sync/settings", buildJsonObject { put("data", CadenceJson.encodeToString(Settings.serializer(), app.settings.value.copy(recentSearches = emptyList(), recognitions = emptyList()))) })
    }

    /** Server settings replace local ones, but never the server address or command consent. */
    suspend fun restore() {
        val raw = call("GET", "sync/settings")["data"]?.jsonPrimitive?.contentOrNull ?: throw IOException("No backup on the server yet")
        val restored = app.settings.decode(raw) ?: throw IOException("Backup could not be read")
        app.settings.update { restored.copy(cloudUrl = it.cloudUrl, allowDeviceCommands = it.allowDeviceCommands, privacy = it.privacy, recentSearches = it.recentSearches, recognitions = it.recognitions, onboarded = true) }
    }

    suspend fun pendingCommands(): List<DeviceCommand> =
        call("GET", "devices/commands?deviceId=$deviceId")["commands"]?.jsonArray.orEmpty().map {
            val o = it.jsonObject
            DeviceCommand(o.getValue("id").jsonPrimitive.content, o.getValue("type").jsonPrimitive.content, o["payload"]?.jsonPrimitive?.contentOrNull.orEmpty())
        }

    /** Only the listed command types exist. There is no shell or arbitrary execution. */
    suspend fun execute(command: DeviceCommand, approved: Boolean) {
        var result = "Declined by user"
        if (approved) {
            result = runCatching {
                when (command.type) {
                    "show_message" -> { app.message.value = command.payload; "Shown" }
                    "send_diagnostics" -> { heartbeat(true); "Diagnostics sent" }
                    "sync_library" -> { app.libraryRepository.syncLibrary(); "Library rescanned" }
                    "refresh_widgets" -> { com.cadentelite.cadence.widgets.Widgets.refresh(context); "Widgets refreshed" }
                    "backup_settings" -> { backup(); "Settings backed up" }
                    else -> "Unsupported command"
                }
            }.getOrElse { "Failed: ${it.message}" }
        }
        call("POST", "devices/commands/result", buildJsonObject {
            put("id", command.id); put("deviceId", deviceId); put("approved", approved); put("result", result)
        })
    }

    companion object {
        /** HTTPS everywhere; plain HTTP only for a server on the private network. */
        fun isAllowedUrl(url: String): Boolean {
            if (url.startsWith("https://") && url.length > 8) return true
            if (!url.startsWith("http://")) return false
            val host = url.removePrefix("http://").substringBefore('/').substringBefore(':')
            return host == "localhost" || Regex("(10\\.|192\\.168\\.|127\\.|172\\.(1[6-9]|2\\d|3[01])\\.)[0-9.]+").matches(host)
        }
    }
}
