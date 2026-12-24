package com.cadentelite.cadence.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.MainActivity
import com.cadentelite.cadence.core.permissions.AudioPermission
import com.cadentelite.cadence.core.permissions.hasAudioPermission
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.intelligence.SmartMusic
import com.cadentelite.cadence.ui.*

private fun folderOf(track: Track) = track.filePath.substringBeforeLast('/', "").ifEmpty { "Other" }

@Composable
fun LibraryScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val library = rememberLibrary()
    val playlists by app.music.playlists.collectAsState(emptyList())
    val favorites by app.music.favorites.collectAsState(emptyList())
    val downloads by app.downloads.tracks.collectAsState()
    var tab by rememberSaveable { mutableStateOf("Songs") }
    var menu by remember { mutableStateOf(false) }
    var granted by remember { mutableStateOf(hasAudioPermission(context)) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        (context as? MainActivity)?.syncLibrary()
    }
    val albums = remember(library) { library.groupBy { it.album }.toSortedMap(String.CASE_INSENSITIVE_ORDER) }
    val artists = remember(library) { library.groupBy { it.artist }.toSortedMap(String.CASE_INSENSITIVE_ORDER) }

    Page("Library", back = false, actions = { CircleButton(Glyph.More, "Library options", size = 36) { menu = true } }) {
        item { Chips(listOf("Songs", "Albums", "Artists"), tab, { it }) { tab = it } }
        if (!granted) item {
            EmptyState(Glyph.Lock, "Access to audio is off", "Cadence needs permission to list the music on this device.", "Allow") { request.launch(AudioPermission.required) }
        }
        when (tab) {
            "Songs" -> {
                val rows = listOf(
                    Entry(Glyph.Music, "All Songs", "%,d songs".format(library.size), "songs"),
                    Entry(Glyph.Album, "Albums", "${albums.size} albums", "albums"),
                    Entry(Glyph.Artist, "Artists", "${artists.size} artists", "artists"),
                    Entry(Glyph.Playlist, "Playlists", "${playlists.size} playlists", "playlists"),
                    Entry(Glyph.Genre, "Genres", "${library.map { it.genre }.filter { it.isNotEmpty() }.distinct().size} genres", "genres"),
                    Entry(Glyph.Folder, "Folders", "${library.map(::folderOf).distinct().size} folders", "folders"),
                    Entry(Glyph.Heart, "Favorites", "${favorites.size} tracks", "favorites"),
                    Entry(Glyph.History, "History", "What you played", "history"),
                    Entry(Glyph.Download, "Downloads", "${downloads.size} tracks", "downloads"),
                )
                items(rows) { e ->
                    Row2(e.title, e.detail, leading = { IconTile(e.glyph) }, onClick = { nav.collection(e.type, "") }, trailing = { Ic(Glyph.Chevron, null, size = 20) })
                }
            }
            "Albums" -> items(albums.entries.toList(), key = { it.key }) { (name, list) ->
                Row2(name, "${list.first().artist} · ${list.size} tracks", leading = { Artwork(list.first(), Modifier.size(48.dp)) }, onClick = { nav.collection("album", name) })
            }
            else -> items(artists.entries.toList(), key = { it.key }) { (name, list) ->
                Row2(name, "${list.size} tracks", leading = { Artwork(list.first(), Modifier.size(48.dp), LocalUi.current.shape(9f)) }, onClick = { nav.collection("artist", name) })
            }
        }
    }
    if (menu) ChooseDialog(
        "Library",
        listOf(
            "Rescan device" to { (context as? MainActivity)?.syncLibrary(); app.message.value = "Scanning…" },
            "Shuffle all songs" to { app.player.play(library.shuffled()) },
            "Metadata cleanup" to { nav.go("cleanup") },
            "Personal music servers" to { nav.go("sources") },
        ),
    ) { menu = false }
}

private data class Entry(val glyph: Glyph, val title: String, val detail: String, val type: String)

private val sortNames = listOf("Default", "Title", "Artist", "Newest", "Duration")

@Composable
fun CollectionScreen(type: String, rawKey: String) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val scope = rememberCoroutineScope()
    val key = rawKey.trim().let { if (it.isEmpty()) "" else rawKey }
    when (type) {
        "albums", "artists", "genres", "folders" -> Groups(type)
        "playlists" -> Playlists()
        else -> {
            val library = rememberLibrary()
            val favorites by app.music.favorites.collectAsState(emptyList())
            val played by app.music.played.collectAsState(emptyList())
            val downloads by app.downloads.tracks.collectAsState()
            val playlists by app.music.playlists.collectAsState(emptyList())
            val playlistId = if (type == "playlist") key.toLongOrNull() else null
            val playlistFlow = remember(playlistId) { playlistId?.let { app.music.playlistTracks(it) } ?: kotlinx.coroutines.flow.flowOf(emptyList()) }
            val playlist by playlistFlow.collectAsState(emptyList())
            var sort by rememberSaveable { mutableStateOf("Default") }
            var rename by remember { mutableStateOf(false) }
            var editing by rememberSaveable { mutableStateOf(false) }

            val base = when (type) {
                "songs" -> library
                "album" -> library.filter { it.album == key }.sortedBy { it.trackNumber }
                "artist" -> library.filter { it.artist == key }
                "genre" -> library.filter { it.genre == key }
                "folder" -> library.filter { folderOf(it) == key }
                "favorites" -> favorites
                "history" -> played.map { it.track }
                "downloads" -> downloads
                "playlist" -> playlist
                "added" -> library.sortedByDescending { it.dateAdded }.take(100)
                "most" -> played.sortedByDescending { it.playCount }.map { it.track }.take(100)
                "unplayed" -> played.map { it.track.mediaId }.toSet().let { seen -> library.filter { it.mediaId !in seen } }
                "forgotten" -> SmartMusic.forgottenFavorites(favorites, played, System.currentTimeMillis())
                else -> runCatching { SmartMusic.Mood.valueOf(type.removePrefix("mood-")) }.getOrNull()
                    ?.let { mood -> library.filter { SmartMusic.matches(it, mood) } }.orEmpty()
            }
            val list = when (sort) {
                "Title" -> base.sortedBy { it.title.lowercase() }
                "Artist" -> base.sortedBy { it.artist.lowercase() }
                "Newest" -> base.sortedByDescending { it.dateAdded }
                "Duration" -> base.sortedBy { it.durationMs }
                else -> base
            }
            val title = when (type) {
                "songs" -> "All Songs"
                "album", "artist", "genre" -> key
                "folder" -> key.substringAfterLast('/')
                "playlist" -> playlists.firstOrNull { it.id == playlistId }?.name ?: "Playlist"
                "added" -> "Recently Added"
                "most" -> "Most Played"
                "unplayed" -> "Never Played"
                "forgotten" -> "Forgotten Favorites"
                else -> pretty(type.removePrefix("mood-"))
            }
            val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri: Uri? ->
                uri?.let {
                    val text = "#EXTM3U\n" + list.joinToString("\n") { t -> "#EXTINF:${t.durationMs / 1000},${t.artist} - ${t.title}\n${t.filePath.ifEmpty { t.uri }}" }
                    app.message.value = runCatching { app.writeText(it, text) }.fold({ "Playlist exported" }, { "Export failed" })
                }
            }

            Page(title) {
                if (list.isNotEmpty()) {
                    if (type == "album" || type == "artist" || type == "playlist") item {
                        Artwork(list.first(), Modifier.size(180.dp), ui.shape(), 480)
                        T("${list.size} tracks · ${list.sumOf { it.durationMs } / 60_000} min", Size.LABEL, color = ui.muted)
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Play", true, glyph = Glyph.Play) { app.player.play(list) }
                            Chip("Shuffle", false, glyph = Glyph.Shuffle) { app.player.play(list, (list.indices).random(), shuffle = true) }
                            if (playlistId != null) Chip(if (editing) "Done" else "Edit", editing, glyph = Glyph.Edit) { editing = !editing }
                        }
                    }
                    item { Chips(sortNames, sort, { it }) { sort = it } }
                }
                if (playlistId != null) item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("Rename", false) { rename = true }
                        Chip("Export M3U", false) { export.launch("$title.m3u") }
                        Chip("Delete", false, glyph = Glyph.Delete) { scope.launchIO { app.music.deletePlaylist(playlistId) }; nav.back() }
                    }
                }
                if (list.isEmpty()) item { EmptyState(Glyph.Music, "Nothing here yet", "Tracks will appear as you add, play or favorite them.") }
                if (editing && playlistId != null) {
                    items(list, key = { "edit-${it.mediaId}" }) { track ->
                        Row2(track.title, track.artist, trailing = {
                            CircleButton(Glyph.Close, "Remove from playlist", size = 34) { scope.launchIO { app.music.removeFromPlaylist(playlistId, track) } }
                        })
                    }
                } else {
                    tracks(list, type, numbered = type == "album") { app.player.play(list, it) }
                }
            }
            if (rename && playlistId != null) FormDialog("Rename playlist", listOf(Field("Name", title)), "Save", onDismiss = { rename = false }) { v ->
                scope.launchIO { app.music.renamePlaylist(playlistId, v[0]) }
            }
        }
    }
}

fun com.cadentelite.cadence.di.AppContainer.writeText(uri: Uri, text: String) {
    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
}

@Composable
private fun Groups(type: String) {
    val nav = LocalNav.current
    val library = rememberLibrary()
    val groups = remember(library, type) {
        library.groupBy {
            when (type) {
                "albums" -> it.album
                "artists" -> it.artist
                "genres" -> it.genre
                else -> folderOf(it)
            }
        }.filterKeys { it.isNotEmpty() }.toSortedMap(String.CASE_INSENSITIVE_ORDER).entries.toList()
    }
    Page(pretty(type)) {
        if (groups.isEmpty()) item { EmptyState(Glyph.Folder, "Nothing to show", "No ${type} were found in your library.") }
        items(groups, key = { it.key }) { (name, list) ->
            Row2(
                if (type == "folders") name.substringAfterLast('/') else name,
                if (type == "folders") "${list.size} tracks · $name" else "${list.size} tracks",
                leading = { Artwork(list.first(), Modifier.size(48.dp)) },
                onClick = { nav.collection(type.dropLast(1), name) },
            )
        }
    }
}

@Composable
private fun Playlists() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val playlists by app.music.playlists.collectAsState(emptyList())
    var create by remember { mutableStateOf(false) }
    Page("Playlists", actions = { CircleButton(Glyph.Add, "New playlist", size = 36) { create = true } }) {
        if (playlists.isEmpty()) item { EmptyState(Glyph.Playlist, "No playlists", "Create one, or use “Add to playlist” on any track.", "New playlist") { create = true } }
        items(playlists, key = { it.id }) { p ->
            val flow = remember(p.id) { app.music.playlistTracks(p.id) }
            val list by flow.collectAsState(emptyList())
            Row2(p.name, "${list.size} tracks", leading = { Artwork(list.firstOrNull(), Modifier.size(48.dp)) }, onClick = { nav.collection("playlist", p.id.toString()) })
        }
        item { Row2("Smart playlists", "Most played, moods, forgotten favorites", leading = { IconTile(Glyph.Spark) }, onClick = { nav.go("stats") }) }
    }
    if (create) FormDialog("New playlist", listOf(Field("Name")), "Create", onDismiss = { create = false }) { v -> scope.launchIO { app.music.createPlaylist(v[0]) } }
}
