package com.cadentelite.cadence.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.cadentelite.cadence.ui.*

private data class Item(val title: String, val detail: String, val glyph: Glyph, val route: String, val keywords: String = "")

private val appearance = listOf(
    Item("Theme Gallery", "25 themes, plus your own", Glyph.Palette, "themes", "dark light color export import"),
    Item("Glass Studio", "Blur, opacity, reflections, depth", Glyph.Glass, "glass", "transparency border highlight surface material"),
    Item("Background Studio", "Artwork, images, gradients", Glyph.Image, "background", "saturation contrast vignette tint wallpaper presets"),
    Item("Player Customization", "Layouts, controls, progress", Glyph.Play, "playerStyle", "vinyl artwork waveform buttons"),
    Item("Animation Studio", "Speed, easing, effects", Glyph.Motion, "animation", "motion reduce transitions"),
    Item("Gesture Studio", "Swipes and presses", Glyph.Gesture, "gestures", "double tap long press"),
    Item("Typography", "Fonts, size, weight", Glyph.Type, "typography", "text line spacing alignment"),
    Item("Layout & Geometry", "Corners, spacing, cards, navigation", Glyph.Shape, "geometry", "density radius"),
    Item("Icons", "Icon sets, tiles and app icon", Glyph.Spark, "icons", "launcher alternate"),
    Item("Lyrics Appearance", "Set from the lyrics screen menu", Glyph.Lyrics, "lyrics", "karaoke"),
)

private val top = listOf(
    Item("Appearance", "Themes, glass, colors, motion", Glyph.Palette, "appearance"),
    Item("Home Screen", "Reorder, hide and save layouts", Glyph.Home, "homeEditor", "customize drag sections layout"),
    Item("Music Recognition", "Identify what is playing around you", Glyph.Radio, "recognize", "identify song audd microphone shazam"),
    Item("Resonance", "Shared listening rooms with friends", Glyph.Share, "resonance", "social collaborate together room chat"),
    Item("Playback & Audio", "EQ, effects, output", Glyph.Equalizer, "playback", "crossfade speed pitch sleep timer replaygain"),
    Item("Sources & Accounts", "Local, online, personal servers", Glyph.Cloud, "sources", "youtube audius jamendo jellyfin subsonic navidrome radio archive deezer itunes provider"),
    Item("Library", "Songs, albums, cleanup", Glyph.Music, "library", "scan folders genres"),
    Item("Downloads", "Offline tracks", Glyph.Download, "collection/downloads/%20", "offline"),
    Item("Listening Modes", "20 built-in modes and your own", Glyph.Spark, "modes", "focus sleep driving offline workout"),
    Item("Gestures", "Pill, artwork and header gestures", Glyph.Gesture, "gestures", "swipe tap hold"),
    Item("Quick Settings Tiles", "13 tiles for the system shade", Glyph.Display, "tiles", "toggle shade"),
    Item("Action Widgets", "One-tap widgets for any action", Glyph.Widgets, "actionWidgets", "button shortcut"),
    Item("Account & Sync", "Optional Cadence server, backup, devices", Glyph.Person, "account", "sign in register cloud"),
    Item("Feature Explorer", "Every feature and its real status", Glyph.Info, "features", "catalogue catalog"),
    Item("Widgets", "25 home screen widgets", Glyph.Widgets, "widgets", "home screen"),
    Item("Notifications", "Lock screen and media controls", Glyph.Bell, "notifications"),
    Item("Ambient Display (AOD)", "Screen saver and ambient designs", Glyph.Display, "ambient", "always on aod clock"),
    Item("Privacy & Security", "Lock, permissions, data", Glyph.Lock, "privacy", "biometric screenshot history"),
    Item("Storage", "Caches and downloads", Glyph.Storage, "storage", "clear delete"),
    Item("Backup & Restore", "Settings, themes, playlists", Glyph.Refresh, "backup", "export import"),
    Item("Advanced", "Diagnostics and reset", Glyph.Settings, "advanced"),
    Item("About", "Version, sources, licences", Glyph.Info, "about"),
)

@Composable
private fun Entry(item: Item) {
    val nav = LocalNav.current
    Row2(item.title, item.detail, leading = { IconTile(item.glyph) }, onClick = { nav.go(item.route) }, trailing = { Ic(Glyph.Chevron, null, size = 20) })
}

@Composable
fun SettingsScreen() {
    val nav = LocalNav.current
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query) {
        if (query.isBlank()) top else (top + appearance).filter { "${it.title} ${it.detail} ${it.keywords}".contains(query.trim(), true) }
    }
    Page("Settings", back = false, actions = {
        CircleButton(Glyph.Search, "Search settings", size = 36) { searching = !searching; query = "" }
    }) {
        if (searching) item { OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { T("Search settings", Size.LABEL) }) }
        if (query.isBlank()) item {
            Row2("Cadence Studio", "Make every surface yours", leading = { IconTile(Glyph.Spark) }, onClick = { nav.go("appearance") }, trailing = { Ic(Glyph.Chevron, null, size = 20) })
        }
        items(results, key = { it.title }) { Entry(it) }
        if (results.isEmpty()) item { EmptyState(Glyph.Search, "No settings match", "Try another word.") }
    }
}

@Composable
fun AppearanceScreen() {
    Page("Appearance") { items(appearance, key = { it.title }) { Entry(it) } }
}
