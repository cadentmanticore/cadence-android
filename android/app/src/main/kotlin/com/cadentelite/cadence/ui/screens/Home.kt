package com.cadentelite.cadence.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.intelligence.SmartMusic
import com.cadentelite.cadence.settings.HomeSection
import com.cadentelite.cadence.ui.*
import java.util.Calendar
import kotlinx.coroutines.delay

/** A track row used by every list. */
fun LazyListScope.tracks(list: List<Track>, key: String, numbered: Boolean = false, onPlay: (Int) -> Unit) {
    itemsIndexed(list, key = { i, t -> "$key:$i:${t.mediaId}" }) { i, track -> TrackRow(track, if (numbered) i + 1 else null) { onPlay(i) } }
}

@Composable
fun TrackRow(track: Track, number: Int? = null, onClick: () -> Unit) {
    val ui = LocalUi.current
    val nav = LocalNav.current
    Row2(
        track.title,
        listOfNotNull(track.artist, if (track.durationMs > 0) time(track.durationMs) else null).joinToString(" · "),
        leading = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (number != null) T("$number", Size.LABEL, Modifier.width(28.dp), color = ui.muted)
                Artwork(track, Modifier.size((44 * ui.s.geometry.rowHeight).dp))
            }
        },
        onClick = onClick,
        onLong = { nav.menu = track },
        card = false,
        trailing = { Box(Modifier.size(36.dp).tap("More options") { nav.menu = track }, contentAlignment = Alignment.Center) { Ic(Glyph.More, "More options", size = 20) } },
    )
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        T(title, Size.HEADING, Modifier.weight(1f), weight = 700)
        if (action != null) T("$action  ›", Size.LABEL, Modifier.tap(action, onClick = onAction).padding(8.dp), weight = 600)
    }
}

@Composable
fun rememberPosition(playing: Boolean, key: Any?): Long {
    val app = LocalApp.current
    val position by produceState(app.player.position, playing, key) {
        while (true) {
            value = app.player.position
            delay(if (playing) 250 else 800)
        }
    }
    return position
}

@Composable
private fun NowPlayingCard() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val now by app.player.state.collectAsState()
    val track = now.track
    val position = rememberPosition(now.isPlaying, track?.mediaId)
    Box(Modifier.fillMaxWidth().glass(Kind.FEATURE, 1.1f).tap("Open player") { if (track != null) nav.go("player") else nav.go("library") }) {
        if (track != null) {
            Artwork(track, Modifier.matchParentSize().graphicsLayer { alpha = 0.55f }, shape = ui.shape(1.1f), pixels = 480)
        }
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth()) {
                Row(Modifier.glass(Kind.FEATURE, 9f).padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ic(Glyph.Library, null, size = 13, tint = OnFeature)
                    Spacer(Modifier.width(6.dp))
                    T(if (now.isPlaying) "Now Playing" else if (track != null) "Paused" else "Cadence", Size.CAPTION, color = OnFeature, weight = 600)
                }
            }
            if (track == null) {
                CadenceMark(Modifier.padding(18.dp).size(72.dp), OnFeature)
                T("Nothing playing yet", Size.HEADING, color = OnFeature)
                T("Pick something from your library", Size.LABEL, color = OnFeatureMuted)
                Spacer(Modifier.height(8.dp))
            } else {
                Artwork(track, Modifier.padding(top = 2.dp, bottom = 8.dp).size(112.dp), shape = ui.shape(), pixels = 320)
                T(track.title, Size.HEADING, color = OnFeature, lines = 1, align = TextAlign.Center)
                T(track.artist, Size.LABEL, color = OnFeatureMuted, lines = 1)
                val duration = now.durationMs.coerceAtLeast(1)
                SeekBar(position.toFloat() / duration, OnFeature, ui.s.player.progress, Modifier.padding(horizontal = 6.dp), track.mediaId.hashCode()) {
                    app.player.seek((it * duration).toLong())
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                    T(time(position), Size.CAPTION, Modifier.weight(1f), color = OnFeatureMuted)
                    T(time(now.durationMs), Size.CAPTION, color = OnFeatureMuted)
                }
                Transport(OnFeature, compact = true)
            }
        }
    }
}

@Composable
fun HomeScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val library = rememberLibrary()
    val played by app.music.played.collectAsState(emptyList())
    val favorites by app.music.favorites.collectAsState(emptyList())
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) { in 5..11 -> "Good Morning"; in 12..17 -> "Good Afternoon"; else -> "Good Evening" }
    val day = System.currentTimeMillis() / 86_400_000
    val discover = remember(library, played.size, favorites.size, day) { SmartMusic.recommend(library, played, favorites, day, 8) }
    val recent = remember(played, library) {
        played.map { it.track }.ifEmpty { library.sortedByDescending { it.dateAdded } }.take(12)
    }

    Page("", back = false) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CadenceMark(Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                T("Cadence", Size.HEADING, Modifier.weight(1f), weight = 500)
                CircleButton(Glyph.Search, "Search") { nav.go("search") }
                Spacer(Modifier.width(8.dp))
                CircleButton(Glyph.Person, "Your listening") { nav.go("stats") }
            }
            T(greeting, Size.DISPLAY, Modifier.padding(top = 6.dp))
            T("Let the music flow… ♫", Size.LABEL, color = ui.muted, weight = 600)
        }
        ui.s.home.visible.forEach { section ->
            when (section) {
                HomeSection.NOW_PLAYING -> item(key = "now") { NowPlayingCard() }
                HomeSection.SHORTCUTS -> item(key = "shortcuts") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple(Glyph.Heart, "Favorites", "favorites"), Triple(Glyph.Playlist, "Playlists", "playlists"),
                            Triple(Glyph.History, "History", "history"), Triple(Glyph.Download, "Downloads", "downloads"),
                        ).forEach { (glyph, label, type) ->
                            Column(
                                Modifier.weight(1f).glass(Kind.CHIP, 0.9f).tap(label) { nav.collection(type, "") }.padding(vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Ic(glyph, null)
                                T(label, Size.CAPTION, lines = 1, weight = 600)
                            }
                        }
                    }
                }
                HomeSection.RECENT -> if (recent.isNotEmpty()) item(key = "recent") {
                    SectionHeader(if (played.isEmpty()) "Recently Added" else "Recently Played", "See All") { nav.collection(if (played.isEmpty()) "added" else "history", "") }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(recent) { i, track ->
                            val width = ui.s.geometry.cardWidth
                            Column(Modifier.width(width.dp).tap(track.title, { nav.menu = track }) { app.player.play(recent, i) }) {
                                Artwork(track, Modifier.size(width.dp, (width / ui.s.geometry.cardAspect).dp), pixels = 320)
                                T(track.title, Size.CAPTION, lines = 1, weight = 700)
                                T(track.artist, Size.CAPTION, lines = 1, color = ui.muted)
                            }
                        }
                    }
                }
                HomeSection.PICKED -> if (discover.isNotEmpty()) {
                    item(key = "picked") { SectionHeader("Picked for you", "Play all") { app.player.play(discover) } }
                    tracks(discover.take(5), "discover") { app.player.play(discover, it) }
                }
                HomeSection.FAVORITES -> if (favorites.isNotEmpty()) {
                    item(key = "favorites") { SectionHeader("Favorites", "See All") { nav.collection("favorites", "") } }
                    tracks(favorites.take(5), "home-fav") { app.player.play(favorites, it) }
                }
            }
        }
        if (library.isEmpty()) {
            item {
                EmptyState(Glyph.Music, "No local music found", "Add audio files to this device, grant access, or enable an online source.", "Choose sources") { nav.go("sources") }
            }
        }
        item(key = "edit") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Chip("Customize Home", false, glyph = Glyph.Edit) { nav.go("homeEditor") }
            }
        }
    }
}

@Composable
fun StatsScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val played by app.music.played.collectAsState(emptyList())
    val favorites by app.music.favorites.collectAsState(emptyList())
    val library = rememberLibrary()
    val minutes = played.sumOf { it.listeningMs } / 60_000
    val artists = remember(played) { played.groupBy { it.track.artist }.mapValues { e -> e.value.sumOf { it.playCount } }.entries.sortedByDescending { it.value }.take(5) }
    val forgotten = remember(favorites, played) { SmartMusic.forgottenFavorites(favorites, played, System.currentTimeMillis()) }

    Page("Your Listening") {
        item {
            Panel(padding = 16) {
                T("${minutes / 60} h ${minutes % 60} min", Size.DISPLAY)
                T("${played.sumOf { it.playCount }} plays · ${played.size} different tracks · stored only on this device", Size.LABEL, color = ui.muted)
            }
        }
        item { SectionHeader("Smart playlists") }
        val smart = listOf(
            Triple("Most Played", "most", Glyph.Spark), Triple("Never Played", "unplayed", Glyph.Spark),
            Triple("Forgotten Favorites", "forgotten", Glyph.Heart), Triple("Recently Added", "added", Glyph.Add),
        ) + SmartMusic.Mood.entries.map { Triple("${it.label} mood", "mood-${it.name}", Glyph.Music) }
        items(smart) { (title, type, glyph) ->
            Row2(title, if (type == "forgotten") "${forgotten.size} tracks" else null, leading = { IconTile(glyph, 34) }, onClick = { nav.collection(type, "") })
        }
        item { T("Moods are matched from genre, title and album words. Cadence does not analyse audio.", Size.CAPTION, color = ui.muted) }
        if (artists.isNotEmpty()) {
            item { SectionHeader("Top artists") }
            items(artists) { (name, plays) -> Row2(name, "$plays plays", leading = { IconTile(Glyph.Artist, 34) }, onClick = { nav.collection("artist", name) }) }
        }
        item { Row2("Metadata cleanup", "Find badly tagged files among ${library.size} songs", leading = { IconTile(Glyph.Edit, 34) }, onClick = { nav.go("cleanup") }) }
    }
}

@Composable
fun CleanupScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val library = rememberLibrary()
    val suggestions = remember(library) { library.mapNotNull { t -> SmartMusic.cleanTags(t.title, t.artist)?.let { t to it } } }
    Page("Metadata Cleanup") {
        item { T("Corrections apply inside Cadence only. Your files are never rewritten.", Size.LABEL, color = ui.muted) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (suggestions.isNotEmpty()) Chip("Apply all ${suggestions.size}", true) {
                    app.settings.update { s -> s.copy(tagFixes = s.tagFixes + suggestions.associate { (t, fix) -> t.mediaId to listOf(fix.first, fix.second) }) }
                }
                if (ui.s.tagFixes.isNotEmpty()) Chip("Undo all corrections", false) { app.settings.update { it.copy(tagFixes = emptyMap()) } }
            }
        }
        if (suggestions.isEmpty()) item { EmptyState(Glyph.Check, "Tags look tidy", "No obvious problems were found.") }
        items(suggestions.take(200)) { (track, fix) ->
            Row2("${fix.first} — ${fix.second}", "Was: ${track.title} — ${track.artist}", trailing = {
                Chip("Apply", false) { app.settings.update { it.copy(tagFixes = it.tagFixes + (track.mediaId to listOf(fix.first, fix.second))) } }
            })
        }
    }
}
