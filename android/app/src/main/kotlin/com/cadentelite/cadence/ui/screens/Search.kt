package com.cadentelite.cadence.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.domain.model.fnv64
import com.cadentelite.cadence.intelligence.SmartMusic
import com.cadentelite.cadence.online.preview.PreviewTrack
import com.cadentelite.cadence.online.youtube.YouTubeResult
import com.cadentelite.cadence.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

private fun PreviewTrack.toTrack() = Track(
    id = fnv64("$provider:$externalId"), uri = previewUrl, title = title, artist = artist, album = album.orEmpty(), albumId = 0,
    durationMs = previewDurationMs, trackNumber = 0, dateAdded = 0, filePath = "", artworkUri = artworkUri,
    source = TrackSourceIds.PREVIEW, externalId = "$provider-$externalId",
)

private val tabs = listOf("Local", "Online", "Previews", "YouTube Music")

@Composable
fun SearchScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("Local") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var local by remember { mutableStateOf(emptyList<Track>()) }
    val online = remember { mutableStateMapOf<String, List<Track>>() }
    val previews = remember { mutableStateMapOf<String, List<PreviewTrack>>() }
    var youtube by remember { mutableStateOf(emptyList<YouTubeResult>()) }
    val library = rememberLibrary()
    val favorites by app.music.favorites.collectAsState(emptyList())
    val played by app.music.played.collectAsState(emptyList())

    fun remember(text: String) {
        if (ui.s.privacy.keepSearches && text.isNotBlank()) {
            app.settings.update { it.copy(recentSearches = (listOf(text.trim()) + it.recentSearches.filter { r -> !r.equals(text.trim(), true) }).take(12)) }
        }
    }

    LaunchedEffect(query, tab, library) {
        online.clear()
        previews.clear()
        youtube = emptyList()
        error = null
        local = emptyList()
        val text = query.trim()
        if (text.isEmpty()) return@LaunchedEffect
        delay(if (tab == "Local") 120 else 550)
        busy = true
        try {
            when (tab) {
                "Local" -> local = SmartMusic.search(SmartMusic.parse(text), library, favorites.map { it.mediaId }.toSet(), played, System.currentTimeMillis() / 1000).take(200)
                "Online" -> coroutineScope {
                    val jellyfin = async { runCatching { app.jellyfin.search(text, 25) }.getOrDefault(emptyList()) }
                    app.search.searchOnline(text, 25) { source, result -> if (result.isNotEmpty()) online[source] = result }
                    jellyfin.await().let { if (it.isNotEmpty()) online[TrackSourceIds.JELLYFIN] = it }
                }
                "Previews" -> app.search.searchPreviews(text, 25) { provider, result -> if (result.isNotEmpty()) previews[provider] = result }
                else -> if (app.youtube.hasKey) youtube = app.youtube.search(text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Search failed"
        } finally {
            busy = false
        }
    }

    Page("Search", back = false, actions = {
        CircleButton(Glyph.Cloud, "Manage sources", size = 36) { nav.go("sources") }
        Spacer(Modifier.width(8.dp))
        CircleButton(Glyph.Settings, "Settings", size = 36) { nav.go("settings") }
    }) {
        item {
            Row(Modifier.fillMaxWidth().glass(Kind.PANEL, 0.9f).padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Ic(Glyph.Search, null, size = 20)
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    query, { query = it },
                    Modifier.weight(1f).semantics { contentDescription = "Search songs, artists, albums" },
                    singleLine = true,
                    textStyle = TextStyle(color = ui.text, fontSize = 14.sp, fontFamily = ui.family),
                    cursorBrush = SolidColor(ui.text),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { remember(query); focus.clearFocus() }),
                    decorationBox = { field ->
                        if (query.isEmpty()) T("Search songs, artists, albums…", Size.BODY, color = ui.muted, lines = 1)
                        field()
                    },
                )
                if (query.isNotEmpty()) CircleButton(Glyph.Close, "Clear search", size = 26) { query = "" }
            }
        }
        item { Chips(tabs, tab, { it }) { tab = it } }
        if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = ui.accent) }
        error?.let { item { EmptyState(Glyph.Info, "Search failed", it) } }

        if (query.isBlank()) {
            if (ui.s.recentSearches.isNotEmpty()) {
                item {
                    SectionHeader("Recent Searches", "Clear All") { app.settings.update { it.copy(recentSearches = emptyList()) } }
                    Chips(ui.s.recentSearches, "", { it }) { query = it }
                }
            }
            val trending = played.sortedByDescending { it.playCount }.map { it.track }.ifEmpty { library.sortedByDescending { it.dateAdded } }.take(15)
            if (trending.isNotEmpty()) {
                item { SectionHeader(if (played.isEmpty()) "New in your library" else "Your Top Tracks") }
                tracks(trending, "top") { app.player.play(trending, it) }
            }
            item { T("Try “favorite songs under 4 minutes” or “calm music added this month”.", Size.CAPTION, color = ui.muted) }
        } else {
            when (tab) {
                "Local" -> {
                    tracks(local, "local") { remember(query); app.player.play(local, it) }
                    if (!busy && local.isEmpty()) item { EmptyState(Glyph.Search, "No local matches", "Nothing in your library matches “$query”.") }
                }
                "Online" -> {
                    online.forEach { (source, list) ->
                        item(key = "h-$source") { SectionHeader(app.registry.get(source)?.displayName ?: pretty(source)) }
                        tracks(list, source) { remember(query); app.player.play(list, it) }
                    }
                    if (!busy && online.isEmpty()) item {
                        EmptyState(Glyph.Cloud, "No online results", "Enable Audius, Internet Archive, Radio Browser, Jamendo or your server in Sources.", "Sources") { nav.go("sources") }
                    }
                }
                "Previews" -> {
                    item { T("Short 30-second previews from the provider, not full tracks.", Size.CAPTION, color = ui.muted) }
                    previews.forEach { (provider, list) ->
                        val converted = list.map { it.toTrack() }
                        item(key = "h-$provider") { SectionHeader("${pretty(provider)} · previews") }
                        tracks(converted, provider) { remember(query); app.player.play(converted, it) }
                    }
                    if (!busy && previews.isEmpty()) item { EmptyState(Glyph.Cloud, "No previews", "Enable Deezer or iTunes previews in Sources.", "Sources") { nav.go("sources") } }
                }
                else -> {
                    item {
                        Row2(
                            "Search “$query” in YouTube Music", "Opens the YouTube Music app. Playback happens there.",
                            leading = { IconTile(Glyph.Play, 34) }, onClick = { remember(query); app.youtube.openSearch(context, query) },
                        )
                    }
                    items(youtube, key = { it.videoId }) { result ->
                        val art = Track(0, "", result.title, result.channel, "", 0, 0, 0, 0, "", result.thumbnail, TrackSourceIds.YOUTUBE, result.videoId)
                        Row2(result.title, "${result.channel} · opens in YouTube Music", leading = { Artwork(art, Modifier.size(52.dp)) }, onClick = { app.youtube.open(context, result.videoId) }, card = false)
                    }
                    if (!app.youtube.hasKey) item { Row2("Show results here", "Add your own YouTube Data API key in Sources", leading = { IconTile(Glyph.Info, 34) }, onClick = { nav.go("sources") }) }
                }
            }
        }
    }
}
