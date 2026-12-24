package com.cadentelite.cadence.widgets

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.CadenceApp
import com.cadentelite.cadence.settings.Themes
import com.cadentelite.cadence.ui.*
import com.cadentelite.cadence.ui.screens.WidgetPreview

/** Per-instance widget appearance and content. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)
        val kind = WidgetKind.entries.firstOrNull { it.provider.name == info?.provider?.className }
        if (kind == null) {
            finish()
            return
        }
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        val container = (application as CadenceApp).container
        setContent {
            val settings by container.settings.flow.collectAsState()
            val theme = Themes.resolve(settings, isSystemInDarkTheme())
            var config by remember { mutableStateOf(Widgets.config(this, id)) }
            val playlists by container.music.playlists.collectAsState(emptyList())
            val library by container.libraryRepository.tracks.collectAsState(emptyList())
            var picking by remember { mutableStateOf<String?>(null) }
            CadenceTheme(settings, theme) {
                CompositionLocalProvider(LocalApp provides container) {
                    Box(Modifier.fillMaxSize()) {
                        Backdrop(null)
                        LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                            item { T(kind.title, Size.TITLE) }
                            item { WidgetPreview(kind, config, id) }
                            item {
                                Panel {
                                    T("Theme", Size.BODY)
                                    Chips(listOf("") + Themes.all(settings).map { it.id }, config.themeId, { tid -> Themes.all(settings).firstOrNull { it.id == tid }?.name ?: "Follow app" }) { config = config.copy(themeId = it) }
                                    SliderRow("Opacity", config.opacity, 0f..1f) { config = config.copy(opacity = it) }
                                    SliderRow("Corner radius", config.corner, 0f..40f, { "${it.toInt()} dp" }) { config = config.copy(corner = it) }
                                    SliderRow("Text size", config.textScale, 0.8f..1.3f) { config = config.copy(textScale = it) }
                                    T("Font", Size.BODY)
                                    Chips(listOf("sans-serif", "sans-serif-light", "sans-serif-condensed", "serif", "monospace"), config.font, { it.replace("sans-serif-", "").replace("sans-serif", "sans") }) { config = config.copy(font = it) }
                                    ColorControl("Accent", config.accent) { config = config.copy(accent = it) }
                                    SliderRow("Information density (rows)", config.maxRows.toFloat(), 1f..6f, { "${it.toInt()}" }) { config = config.copy(maxRows = it.toInt()) }
                                    SwitchRow("Artwork background", config.artBackground, "Player, lyrics and clock widgets") { config = config.copy(artBackground = it) }
                                    SwitchRow("Artwork thumbnails", config.showArt) { config = config.copy(showArt = it) }
                                    SwitchRow("Playback controls", config.showControls) { config = config.copy(showControls = it) }
                                    when (kind) {
                                        WidgetKind.PLAYLIST -> Chip(playlists.firstOrNull { it.id == config.playlistId }?.name ?: "Choose playlist", false) { picking = "playlist" }
                                        WidgetKind.ALBUM -> Chip(config.album.ifEmpty { "Latest album · choose" }, false) { picking = "album" }
                                        WidgetKind.ARTIST -> Chip(config.artist.ifEmpty { "Top artist · choose" }, false) { picking = "artist" }
                                        WidgetKind.INFO -> listOf("date", "track", "next", "battery", "count").forEach { key ->
                                            SwitchRow("Show $key", key in config.info) { on -> config = config.copy(info = if (on) config.info + key else config.info - key) }
                                        }
                                        else -> Unit
                                    }
                                }
                            }
                            item {
                                Chip("Done", true) {
                                    Widgets.save(this@WidgetConfigActivity, id, config)
                                    Widgets.refresh(this@WidgetConfigActivity, kind)
                                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                                    finish()
                                }
                            }
                        }
                    }
                    picking?.let { what ->
                        val options: List<Pair<String, () -> Unit>> = when (what) {
                            "playlist" -> playlists.map { p -> p.name to { config = config.copy(playlistId = p.id) } }
                            "album" -> library.map { it.album }.distinct().sorted().map { a -> a to { config = config.copy(album = a) } }
                            else -> library.map { it.artist }.distinct().sorted().map { a -> a to { config = config.copy(artist = a) } }
                        }
                        ChooseDialog("Choose $what", options) { picking = null }
                    }
                }
            }
        }
    }
}
