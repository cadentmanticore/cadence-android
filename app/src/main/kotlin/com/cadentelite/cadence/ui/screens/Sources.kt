package com.cadentelite.cadence.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.online.subsonic.ServerAlbum
import com.cadentelite.cadence.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class Provider(val id: String, val name: String, val note: String)

private val providers = listOf(
    Provider("audius", "Audius", "Full tracks from independent artists"),
    Provider("internet_archive", "Internet Archive", "Public-domain and freely licensed audio; downloadable"),
    Provider("radio_browser", "Radio Browser", "Live internet radio stations"),
    Provider("jamendo", "Jamendo", "Creative Commons music; needs your client ID"),
    Provider("subsonic", "Subsonic / Navidrome", "Your own server; downloadable"),
    Provider("deezer", "Deezer previews", "30-second previews only"),
    Provider("itunes", "iTunes previews", "30-second previews only"),
    Provider("lrclib", "LRCLIB lyrics", "Sends title, artist and album to find lyrics"),
)

@Composable
fun SourcesScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val scope = rememberCoroutineScope()
    val settings by app.sources.settings.collectAsState(null)
    var jamendo by remember { mutableStateOf(false) }
    var youtube by remember { mutableStateOf(false) }
    var version by remember { mutableStateOf(0) }
    val enabled = settings?.discoverySources?.let {
        mapOf(
            "audius" to it.audiusEnabled, "internet_archive" to it.internetArchiveEnabled, "radio_browser" to it.radioBrowserEnabled,
            "jamendo" to it.jamendoEnabled, "subsonic" to it.subsonicEnabled, "deezer" to it.deezerEnabled, "itunes" to it.itunesEnabled,
            "lrclib" to it.lrclibEnabled,
        )
    }.orEmpty()

    Page("Sources & Accounts") {
        item { Row2("Local Music", "Always on · files on this device", leading = { IconTile(Glyph.Music) }) }
        item { T("Online sources are off until you turn them on. Each one receives your search words and network address.", Size.CAPTION, color = ui.muted) }
        items(providers, key = { it.id }) { p ->
            Panel {
                SwitchRow(p.name, enabled[p.id] == true, p.note) { on -> scope.launch { app.sources.setSourceEnabled(p.id, on) } }
            }
        }
        item { SectionHeader("Accounts and servers") }
        item {
            val configured = remember(version) { app.jamendoCredentials.isConfigured() }
            Row2("Jamendo client ID", if (configured) "Saved, encrypted" else "Not configured · get one at developer.jamendo.com", leading = { IconTile(Glyph.Lock, 34) }, onClick = { jamendo = true })
        }
        item {
            val configured = remember(version) { app.subsonicCredentials.get()?.serverUrl }
            Row2("Subsonic / Navidrome server", configured ?: "Not connected", leading = { IconTile(Glyph.Cloud, 34) }, onClick = { nav.go("server/subsonic") })
        }
        item {
            val configured = remember(version) { app.jellyfin.server }
            Row2("Jellyfin server", configured ?: "Not connected", leading = { IconTile(Glyph.Cloud, 34) }, onClick = { nav.go("server/jellyfin") })
        }
        item {
            val configured = remember(version) { app.youtube.hasKey }
            Row2(
                "YouTube Music", if (configured) "Data API key saved · plays in the YouTube Music app" else "Search hand-off works now; add a Data API key for in-app results",
                leading = { IconTile(Glyph.Play, 34) }, onClick = { youtube = true },
            )
        }
        item { T("YouTube offers no API for third-party apps to stream YouTube Music, sign in to its library or read its suggestions, so Cadence does not.", Size.CAPTION, color = ui.muted) }
    }
    if (jamendo) FormDialog("Jamendo client ID", listOf(Field("Client ID", secret = true)), "Save", "Leave empty to remove.", onDismiss = { jamendo = false }) { v ->
        if (v[0].isBlank()) app.jamendoCredentials.clear() else {
            app.jamendoCredentials.save(v[0].trim())
            scope.launch { app.sources.setSourceEnabled("jamendo", true) }
        }
        version++
    }
    if (youtube) FormDialog("YouTube Data API key", listOf(Field("API key", secret = true)), "Save", "From Google Cloud Console, YouTube Data API v3. Leave empty to remove.", onDismiss = { youtube = false }) { v ->
        app.youtube.setKey(v[0])
        version++
    }
}

@Composable
fun ServerScreen(kind: String) {
    val app = LocalApp.current
    val ui = LocalUi.current
    val scope = rememberCoroutineScope()
    val jellyfin = kind == "jellyfin"
    var version by remember { mutableStateOf(0) }
    var form by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var album by remember { mutableStateOf<ServerAlbum?>(null) }
    val albums = remember { mutableStateListOf<ServerAlbum>() }
    val tracks = remember { mutableStateListOf<Track>() }
    var more by remember { mutableStateOf(false) }
    val server = remember(version) { if (jellyfin) app.jellyfin.server else app.subsonicCredentials.get()?.serverUrl }

    fun work(block: suspend () -> Unit) = scope.launch {
        busy = true
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            status = "Error: ${e.message ?: "could not reach the server"}"
        } finally {
            busy = false
        }
    }

    fun loadMore() = work {
        if (jellyfin) {
            val next = app.jellyfin.browse(tracks.size)
            tracks.addAll(next)
            more = next.size == 100
            status = "Connected · ${tracks.size} tracks loaded"
        } else {
            val next = app.subsonicBrowser.albums(albums.size)
            albums.addAll(next)
            more = next.size == 100
        }
    }

    LaunchedEffect(server) {
        albums.clear()
        tracks.clear()
        album = null
        if (server != null) {
            work {
                if (!jellyfin) status = app.subsonicBrowser.ping()
                loadMore()
            }
        }
    }

    Page(if (jellyfin) "Jellyfin" else "Subsonic / Navidrome") {
        item {
            Row2(server ?: "No server connected", status.ifEmpty { if (server == null) "Add your server to browse it" else "Checking…" }, leading = { IconTile(Glyph.Cloud) })
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(if (server == null) "Connect" else "Switch server", true) { form = true }
                if (server != null) {
                    Chip("Test", false) {
                        work { status = if (jellyfin) "Connected · ${app.jellyfin.browse(0, 1).size} track check passed" else app.subsonicBrowser.ping() }
                    }
                    Chip("Disconnect", false) {
                        if (jellyfin) app.jellyfin.signOut() else app.subsonicCredentials.clear()
                        status = ""
                        version++
                    }
                }
            }
        }
        if (busy) item { LinearProgressIndicator(color = ui.accent) }
        if (tracks.isNotEmpty()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Play", true, glyph = Glyph.Play) { app.player.play(tracks.toList()) }
                    Chip("Download all shown", false, glyph = Glyph.Download) {
                        tracks.forEach(app.downloads::enqueue)
                        app.message.value = "${tracks.size} downloads queued"
                    }
                }
            }
            if (album != null) item { Chip("‹ All albums", false) { album = null; tracks.clear() } }
            tracks(tracks.toList(), "server") { app.player.play(tracks.toList(), it) }
        }
        if (album == null) {
            items(albums, key = { it.id }) { a ->
                val art = Track(0, "", a.name, a.artist, a.name, 0, 0, 0, 0, "", a.artworkUrl, "subsonic", a.id)
                Row2("${a.name}", "${a.artist} · ${a.songs} songs", leading = { Artwork(art, Modifier.size(48.dp)) }, onClick = {
                    work {
                        val list = app.subsonicBrowser.albumTracks(a.id)
                        tracks.clear()
                        tracks.addAll(list)
                        album = a
                    }
                })
            }
        }
        if (more && album == null && !busy) item { Chip("Load more", false) { loadMore() } }
        item { T("Streams play directly from your server. Passwords and tokens are encrypted with the Android Keystore.", Size.CAPTION, color = ui.muted) }
    }

    if (form) {
        val fields = listOf(Field("Server URL (https://…)", server ?: ""), Field("User name"), Field("Password", secret = true))
        FormDialog("Connect to ${if (jellyfin) "Jellyfin" else "Subsonic"}", fields, "Connect", onDismiss = { form = false }) { v ->
            val url = v[0].trim()
            if (url.startsWith("http://", true) && !app.settings.value.privacy.allowHttpServers) {
                status = "Error: this address is not encrypted. Use https, or allow HTTP servers under Privacy & Security."
                return@FormDialog
            }
            work {
                if (jellyfin) {
                    app.jellyfin.signIn(url, v[1], v[2])
                } else {
                    app.subsonicCredentials.save(url, v[1], v[2])
                    app.subsonicBrowser.ping()
                    app.sources.setSourceEnabled("subsonic", true)
                }
                version++
            }
        }
    }
}
