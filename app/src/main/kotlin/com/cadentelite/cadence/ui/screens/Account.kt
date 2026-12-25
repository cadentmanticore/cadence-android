package com.cadentelite.cadence.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.cloud.CloudClient
import com.cadentelite.cadence.cloud.DeviceCommand
import com.cadentelite.cadence.ui.*
import kotlinx.coroutines.launch

@Composable
fun AccountScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cloud = remember { CloudClient(context.applicationContext, app) }
    var dialog by remember { mutableStateOf("") }
    var version by remember { mutableIntStateOf(0) }
    var commands by remember { mutableStateOf(emptyList<DeviceCommand>()) }
    val signedIn = remember(version) { cloud.signedIn }

    fun task(done: String, block: suspend () -> Unit) {
        scope.launch {
            app.message.value = runCatching { block() }.fold({ done }, { it.message ?: "Request failed" })
            version++
        }
    }

    Page("Account & Sync") {
        item { T("An account is optional. Local playback never needs one.", Size.LABEL, color = ui.muted) }
        item { Row2("Server address", ui.s.cloudUrl.ifEmpty { "Not set" }, onClick = { dialog = "url" }) }
        if (!signedIn) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Sign in", true) { dialog = "login" }
                    Chip("Create account", false) { dialog = "register" }
                    Chip("Forgot password", false) { dialog = "forgot" }
                }
            }
        } else {
            item { Row2("Signed in", cloud.email) }
            item { Row2("Back up settings", "Themes, gestures and modes", onClick = { task("Backed up") { cloud.backup() } }) }
            item { Row2("Restore settings", "Replaces the settings on this phone", onClick = { dialog = "restore" }) }
            item {
                SwitchRow("Allow device management", ui.s.allowDeviceCommands, "Lets the server owner request fixed actions. You approve each one.") { on ->
                    app.settings.update { it.copy(allowDeviceCommands = on) }
                    task("Saved") { cloud.heartbeat(false) }
                }
            }
            item { Row2("Send diagnostics", "Device model, versions and the last crash report", onClick = { task("Diagnostics sent") { cloud.heartbeat(true) } }) }
            if (ui.s.allowDeviceCommands) item {
                Row2("Check for requests", "${commands.size} pending", onClick = { task("Checked") { commands = cloud.pendingCommands() } })
            }
            items(commands, key = { it.id }) { c ->
                Row2("Request: ${pretty(c.type)}", c.payload.ifEmpty { "Tap to approve, long-press to decline" },
                    onClick = { task("Done") { cloud.execute(c, true); commands = commands - c } },
                    onLong = { task("Declined") { cloud.execute(c, false); commands = commands - c } })
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Sign out", false) { task("Signed out") { cloud.signOut() } }
                    Chip("Delete account", false) { dialog = "delete" }
                }
            }
        }
    }
    val close = { dialog = "" }
    when (dialog) {
        "url" -> FormDialog("Server address", listOf(Field("https://…", ui.s.cloudUrl)), "Save", onDismiss = close) { v ->
            val url = v[0].trim().trimEnd('/')
            if (CloudClient.isAllowedUrl(url)) app.settings.update { it.copy(cloudUrl = url) } else app.message.value = "Use https:// (http only on your local network)"
        }
        "login" -> FormDialog("Sign in", listOf(Field("Email"), Field("Password", secret = true), Field("Authenticator code (if enabled)")), "Sign in", onDismiss = close) { v ->
            task("Signed in") { cloud.signIn(v[0].trim(), v[1], v[2].trim()) }
        }
        "register" -> FormDialog("Create account", listOf(Field("Email"), Field("Password (12+ characters)", secret = true)), "Create", onDismiss = close) { v ->
            task("Account created. Sign in to continue.") { cloud.register(v[0].trim(), v[1]) }
        }
        "forgot" -> FormDialog("Reset password", listOf(Field("Email")), "Send", onDismiss = close) { v ->
            scope.launch { app.message.value = runCatching { cloud.requestReset(v[0].trim()) }.getOrElse { it.message ?: "Request failed" } }
        }
        "restore" -> ChooseDialog("Replace settings on this phone?", listOf("Restore from server" to { task("Restored") { cloud.restore() } }), close)
        "delete" -> FormDialog("Delete account", listOf(Field("Password", secret = true)), "Delete forever", onDismiss = close) { v ->
            task("Account deleted") { cloud.deleteAccount(v[0]) }
        }
    }
}
