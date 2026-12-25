package com.cadentelite.cadence.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.cadentelite.cadence.aod.AmbientActivity
import com.cadentelite.cadence.aod.AmbientView
import com.cadentelite.cadence.backup.Backup
import com.cadentelite.cadence.core.permissions.hasAudioPermission
import com.cadentelite.cadence.settings.*
import com.cadentelite.cadence.ui.*
import com.cadentelite.cadence.widgets.WidgetConfig
import com.cadentelite.cadence.widgets.WidgetKind
import com.cadentelite.cadence.widgets.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Inflates the very RemoteViews the launcher would show. */
@Composable
fun WidgetPreview(kind: WidgetKind, config: WidgetConfig, id: Int = 0, heightDp: Int = if (kind.layout == com.cadentelite.cadence.R.layout.w_row) 72 else 190) {
    val context = LocalContext.current
    val app = context.applicationContext
    val views by produceState<android.widget.RemoteViews?>(null, kind, config, LocalUi.current.s) {
        value = withContext(Dispatchers.IO) {
            val options = android.os.Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
            }
            runCatching { Widgets.render(app, kind, id, config, options) }.getOrNull()
        }
    }
    AndroidView(
        factory = { FrameLayout(it) },
        update = { frame ->
            frame.removeAllViews()
            views?.let { frame.addView(it.apply(app, frame)) }
        },
        modifier = Modifier.fillMaxWidth().height(heightDp.dp),
    )
}

@Composable
fun WidgetGalleryScreen() {
    val app = LocalApp.current
    val context = LocalContext.current
    val ui = LocalUi.current
    Page("Widgets") {
        item { T("${WidgetKind.entries.size} widgets. Each placed copy keeps its own look: long-press it on the home screen to reconfigure.", Size.LABEL, color = ui.muted) }
        items(WidgetKind.entries, key = { it.name }) { kind ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Row2(kind.title, kind.description, card = false) }
                    Chip("Add", true) {
                        val manager = AppWidgetManager.getInstance(context)
                        if (!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(ComponentName(context, kind.provider), null, null)) {
                            app.message.value = "Your launcher can't pin widgets from apps. Add it from the home screen widget list."
                        }
                    }
                }
                WidgetPreview(kind, WidgetConfig())
            }
        }
    }
}

@Composable
fun NotificationScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val context = LocalContext.current
    val n = ui.s.notification
    fun set(change: (NotificationStyle) -> NotificationStyle) = app.settings.update { it.copy(notification = change(it.notification)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    Page("Notifications") {
        item { Row2("Media notification", "Artwork, title, artist, transport, seek bar and lock-screen controls through Android's media session", leading = { IconTile(Glyph.Bell) }) }
        item {
            Panel {
                SwitchRow("Favorite button", n.favorite) { v -> set { it.copy(favorite = v) } }
                SwitchRow("Shuffle button", n.shuffle) { v -> set { it.copy(shuffle = v) } }
                SwitchRow("Repeat button", n.repeat) { v -> set { it.copy(repeat = v) } }
                SwitchRow("Artwork", n.artwork, "Applies from the next queue") { v -> set { it.copy(artwork = v) } }
                SwitchRow("Album name", n.showAlbum, "Applies from the next queue") { v -> set { it.copy(showAlbum = v) } }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (Build.VERSION.SDK_INT >= 33) Chip("Grant permission", false) { permission.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
                Chip("System channel settings", false) {
                    context.startActivity(Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName))
                }
            }
        }
        item { T("Android and your device maker decide the notification's layout, colors and how many buttons show. Apps cannot override them.", Size.CAPTION, color = ui.muted) }
    }
}

@Composable
fun AmbientScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val context = LocalContext.current
    val a = ui.s.ambient
    fun set(change: (Ambient) -> Ambient) = app.settings.update { it.copy(ambient = change(it.ambient)) }
    Page("Ambient Display") {
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AndroidView({ AmbientView(it, preview = true) }, Modifier.size(200.dp, 330.dp), update = { it.invalidate(); it.contentDescription = a.toString().take(20) })
            }
        }
        item { Chips(AmbientDesign.entries, a.design, ::pretty) { d -> set { it.copy(design = d) } } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Start now", true, glyph = Glyph.Display) { context.startActivity(Intent(context, AmbientActivity::class.java)) }
                Chip("Set as screen saver", false) {
                    runCatching { context.startActivity(Intent(AndroidSettings.ACTION_DREAM_SETTINGS)) }
                        .onFailure { app.message.value = "This device has no screen saver settings" }
                }
            }
        }
        item {
            Panel {
                SwitchRow("Date", a.showDate) { v -> set { it.copy(showDate = v) } }
                SwitchRow("Track title", a.showTrack) { v -> set { it.copy(showTrack = v) } }
                SwitchRow("Artist", a.showArtist) { v -> set { it.copy(showArtist = v) } }
                SwitchRow("Artwork", a.showArtwork) { v -> set { it.copy(showArtwork = v) } }
                SwitchRow("Battery", a.showBattery) { v -> set { it.copy(showBattery = v) } }
                SwitchRow("Progress bar", a.showProgress) { v -> set { it.copy(showProgress = v) } }
                SwitchRow("Monochrome artwork", a.monochrome) { v -> set { it.copy(monochrome = v) } }
                SwitchRow("Burn-in protection", a.burnInShift, "Shifts the picture each minute") { v -> set { it.copy(burnInShift = v) } }
                SwitchRow("Show over lock screen", a.overLockScreen, "For “Start now” only; ignored while app lock is on") { v -> set { it.copy(overLockScreen = v) } }
                SliderRow("Brightness", a.brightness, 0.02f..1f) { v -> set { it.copy(brightness = v) } }
                SliderRow("Ambient glow", a.glow, 0f..1f) { v -> set { it.copy(glow = v) } }
            }
        }
        item { T("Android gives apps no way to replace the phone's own Always-On Display. Cadence provides a system screen saver (while charging or docked) and this manual ambient mode, which keeps the screen on and uses power.", Size.CAPTION, color = ui.muted) }
    }
}

@Composable
fun PrivacyScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = ui.s.privacy
    var confirm by remember { mutableStateOf(false) }
    fun set(change: (Privacy) -> Privacy) = app.settings.update { it.copy(privacy = change(it.privacy)) }
    val secure = context.getSystemService(android.app.KeyguardManager::class.java).isDeviceSecure
    Page("Privacy & Security") {
        item {
            Panel {
                SwitchRow("App lock", p.appLock, if (secure) "Biometric or screen lock when opening Cadence. Widgets and media controls keep working." else "Set a screen lock on this device first") { v ->
                    if (secure || !v) set { it.copy(appLock = v) }
                }
                SwitchRow("Block screenshots", p.secureScreen, "Also hides Cadence in the recent-apps preview") { v -> set { it.copy(secureScreen = v) } }
                SwitchRow("Allow unencrypted HTTP servers", p.allowHttpServers, "Only for a server on a network you trust") { v -> set { it.copy(allowHttpServers = v) } }
                SwitchRow("Keep listening history", p.keepHistory) { v -> set { it.copy(keepHistory = v) } }
                SwitchRow("Keep search history", p.keepSearches) { v ->
                    app.settings.update { it.copy(privacy = it.privacy.copy(keepSearches = v), recentSearches = if (v) it.recentSearches else emptyList()) }
                }
            }
        }
        item {
            Row2("Permissions", "Audio: ${if (hasAudioPermission(context)) "allowed" else "not allowed"} · manage in Android settings", leading = { IconTile(Glyph.Lock, 34) }, onClick = {
                context.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
            })
        }
        item { Row2("Clear listening history", null, leading = { IconTile(Glyph.History, 34) }, onClick = { scope.launchIO { app.listeningHistoryRepository.clearHistory() }; app.message.value = "History cleared" }) }
        item { Row2("Delete all Cadence data", "History, favorites, playlists, downloads, accounts and settings. Music files are not touched.", leading = { IconTile(Glyph.Delete, 34) }, onClick = { confirm = true }) }
        item { T("Cadence has no analytics, ads or accounts of its own. Server secrets are encrypted with AES-GCM under Android Keystore keys. Music recognition uploads a short clip to AudD only when you tap Listen. Resonance shares titles, timing and chat with the room, never audio. The music library database and settings are protected by Android's app sandbox but are not separately encrypted.", Size.CAPTION, color = ui.muted) }
    }
    if (confirm) ChooseDialog(
        "Delete all data? Cadence will close.",
        listOf("Yes, delete everything" to { context.getSystemService(android.app.ActivityManager::class.java).clearApplicationUserData(); Unit }),
    ) { confirm = false }
}

private fun dirSize(file: java.io.File?): Long = file?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0
private fun megabytes(bytes: Long) = "%.1f MB".format(bytes / 1_048_576.0)

@Composable
fun StorageScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var version by remember { mutableStateOf(0) }
    val sizes by produceState(Triple(0L, 0L, 0L), version) {
        value = withContext(Dispatchers.IO) { Triple(dirSize(context.cacheDir), app.downloads.size(), dirSize(context.getDatabasePath("cadence.db").parentFile)) }
    }
    Page("Storage") {
        item { Row2("Temporary cache", megabytes(sizes.first), leading = { IconTile(Glyph.Storage) }, onClick = {
            scope.launch(Dispatchers.IO) { context.cacheDir.deleteRecursively(); app.artwork.clear(); version++ }
        }, trailing = { T("Clear", Size.LABEL) }) }
        item { Row2("Offline downloads", megabytes(sizes.second), leading = { IconTile(Glyph.Download) }, onClick = { nav.collection("downloads", "") }) }
        item { Row2("Delete all downloads", null, leading = { IconTile(Glyph.Delete) }, onClick = { app.downloads.clear(); version++ }) }
        item { Row2("Database", megabytes(sizes.third), leading = { IconTile(Glyph.Music) }) }
        item { Row2("Lyrics cache", "Online lyrics saved for offline reading", leading = { IconTile(Glyph.Lyrics) }, onClick = {
            scope.launch { app.lyrics.clearAllCache(); app.message.value = "Lyrics cache cleared" }
        }, trailing = { T("Clear", Size.LABEL) }) }
    }
}

@Composable
fun BackupScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            scope.launch {
                app.message.value = runCatching { val text = Backup.create(app); withContext(Dispatchers.IO) { app.writeText(it, text) } }
                    .fold({ "Backup saved" }, { e -> "Backup failed: ${e.message}" })
            }
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                app.message.value = runCatching {
                    val text = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(it)!!.use { s -> s.readBytes().decodeToString() } }
                    Backup.restore(app, text)
                }.getOrElse { e -> "Restore failed: ${e.message}" }
            }
        }
    }
    Page("Backup & Restore") {
        item { Row2("Back up", "Settings, custom themes, playlists and favorites", leading = { IconTile(Glyph.Share) }, onClick = { export.launch("cadence-backup.json") }) }
        item { Row2("Restore", "Merges playlists and favorites; replaces settings", leading = { IconTile(Glyph.Refresh) }, onClick = { restore.launch(arrayOf("*/*")) }) }
        item { T("Passwords, tokens and API keys are never included. Backup files are plain JSON, not encrypted.", Size.CAPTION, color = ui.muted) }
    }
}

@Composable
fun AdvancedScreen() {
    val app = LocalApp.current
    val context = LocalContext.current
    Page("Advanced") {
        item {
            val nav = LocalNav.current
            Row2("Audio diagnostics", "Outputs and engine details", leading = { IconTile(Glyph.Output) }, onClick = { nav.go("output") })
        }
        item {
            val scope = rememberCoroutineScope()
            var result by remember { mutableStateOf("Renders and inflates all ${WidgetKind.entries.size} widgets") }
            Row2("Widget self-test", result, leading = { IconTile(Glyph.Check) }, onClick = {
                result = "Testing…"
                scope.launch {
                    val failed = mutableListOf<String>()
                    for (kind in WidgetKind.entries) {
                        runCatching {
                            val views = withContext(Dispatchers.IO) { Widgets.render(context.applicationContext, kind, 0, WidgetConfig(), null) }
                            views.apply(context.applicationContext, FrameLayout(context))
                        }.onFailure {
                            android.util.Log.e("CadenceWidgets", "${kind.name} failed", it)
                            failed += kind.title
                        }
                    }
                    result = "${WidgetKind.entries.size - failed.size}/${WidgetKind.entries.size} passed" +
                        if (failed.isEmpty()) "" else " · failed: ${failed.joinToString()}"
                    android.util.Log.i("CadenceWidgets", "self-test $result")
                }
            })
        }
        item { Row2("Refresh all widgets", null, leading = { IconTile(Glyph.Widgets) }, onClick = { Widgets.refresh(context); app.message.value = "Widgets refreshing" }) }
        item { Row2("Show introduction again", null, leading = { IconTile(Glyph.Info) }, onClick = { app.settings.update { it.copy(onboarded = false) } }) }
        item { Row2("Reset all customization", "Keeps your custom themes and library", leading = { IconTile(Glyph.Delete) }, onClick = { app.settings.reset(); app.message.value = "Settings reset" }) }
    }
}

@Composable
fun AboutScreen() {
    val context = LocalContext.current
    val ui = LocalUi.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    Page("About") {
        item {
            Panel(kind = Kind.FEATURE, padding = 22) {
                CadenceMark(Modifier.size(72.dp), OnFeature)
                T("Cadence $version", Size.TITLE, color = OnFeature)
                T("Build. Play. Customize. Repeat.", Size.LABEL, color = OnFeatureMuted)
            }
        }
        item { Row2("Built with", "Kotlin, Jetpack Compose, Media3, Room, DataStore, WorkManager, OkHttp, Haze") }
        item { Row2("Data providers", "LRCLIB, MusicBrainz, Cover Art Archive, Audius, Internet Archive, Radio Browser, Jamendo, Deezer, iTunes, YouTube Data API, AudD (music recognition)") }
        item { Row2("Source code", "github.com/cadentmanticore/cadence-android", onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/cadentmanticore/cadence-android"))) }) }
        item { T("Trademarks belong to their owners. Cadence is not affiliated with any provider.", Size.CAPTION, color = ui.muted) }
    }
}
