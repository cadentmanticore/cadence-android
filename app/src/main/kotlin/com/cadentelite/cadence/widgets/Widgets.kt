package com.cadentelite.cadence.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.text.SpannableString
import android.text.style.TypefaceSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.cadentelite.cadence.CadenceApp
import com.cadentelite.cadence.MainActivity
import com.cadentelite.cadence.R
import com.cadentelite.cadence.data.repository.PlayedTrack
import com.cadentelite.cadence.di.AppContainer
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.intelligence.SmartMusic
import com.cadentelite.cadence.lyrics.Lrc
import com.cadentelite.cadence.playback.CadencePlaybackService
import com.cadentelite.cadence.playback.readSavedQueue
import com.cadentelite.cadence.playback.toMediaItem
import com.cadentelite.cadence.settings.CadenceJson
import com.cadentelite.cadence.settings.ThemeSpec
import com.cadentelite.cadence.settings.Themes
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** Live playback facts published by the service (same process as the widget receivers). */
data class Snapshot(
    val track: Track? = null,
    val playing: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val queue: List<Track> = emptyList(),
    val index: Int = 0,
)

@Serializable
data class WidgetConfig(
    val themeId: String = "", // empty = follow the app
    val opacity: Float = 0.94f,
    val corner: Float = 24f,
    val artBackground: Boolean = true,
    val textScale: Float = 1f,
    val font: String = "sans-serif",
    val accent: Long = 0, // 0 = theme
    val showArt: Boolean = true,
    val showControls: Boolean = true,
    val maxRows: Int = 4,
    val playlistId: Long = -1,
    val album: String = "",
    val artist: String = "",
    val info: Set<String> = setOf("date", "track", "battery"),
)

object Widgets {
    @Volatile var snapshot: Snapshot? = null
    @Volatile var discoverySeed = 1L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private fun prefs(context: Context) = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    fun config(context: Context, id: Int): WidgetConfig =
        prefs(context).getString("w$id", null)?.let { runCatching { CadenceJson.decodeFromString<WidgetConfig>(it) }.getOrNull() } ?: WidgetConfig()

    fun save(context: Context, id: Int, config: WidgetConfig) = prefs(context).edit().putString("w$id", CadenceJson.encodeToString(config)).apply()

    fun forget(context: Context, ids: IntArray) = prefs(context).edit().apply { ids.forEach { remove("w$it") } }.apply()

    fun ids(context: Context, kind: WidgetKind): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, kind.provider))

    /** Coalesces bursts of player events into one update of every placed widget. */
    @Synchronized
    fun refresh(context: Context, only: WidgetKind? = null) {
        val app = context.applicationContext
        if (only == null) job?.cancel()
        val next = scope.launch {
            delay(200)
            val manager = AppWidgetManager.getInstance(app)
            for (kind in only?.let { listOf(it) } ?: WidgetKind.entries) {
                for (id in ids(app, kind)) {
                    runCatching { manager.updateAppWidget(id, render(app, kind, id, config(app, id), manager.getAppWidgetOptions(id))) }
                }
            }
        }
        if (only == null) job = next
    }

    private fun current(context: Context): Snapshot = snapshot ?: readSavedQueue(context).let {
        Snapshot(it.tracks.getOrNull(it.index), false, it.positionMs, it.tracks.getOrNull(it.index)?.durationMs ?: 0, it.shuffle, it.tracks, it.index)
    }

    /** The tracks behind a list-type widget; also used when a row is tapped. */
    suspend fun list(container: AppContainer, context: Context, kind: WidgetKind, config: WidgetConfig): List<Track> {
        suspend fun library() = container.libraryRepository.tracks.first()
        suspend fun played(): List<PlayedTrack> = container.music.played.first()
        return when (kind) {
            WidgetKind.FAVORITES -> container.music.favorites.first()
            WidgetKind.RECENT, WidgetKind.HISTORY -> played().map { it.track }.take(50)
            WidgetKind.ADDED -> library().sortedByDescending { it.dateAdded }.take(50)
            WidgetKind.PLAYLIST -> {
                val id = config.playlistId.takeIf { it >= 0 } ?: container.music.playlists.first().firstOrNull()?.id
                id?.let { container.music.playlistTracks(it).first() }.orEmpty()
            }
            WidgetKind.ALBUM -> library().let { all ->
                val name = config.album.ifEmpty { all.maxByOrNull { it.dateAdded }?.album.orEmpty() }
                all.filter { it.album == name }.sortedBy { it.trackNumber }
            }
            WidgetKind.ARTIST -> library().let { all ->
                val name = config.artist.ifEmpty {
                    played().groupBy { it.track.artist }.maxByOrNull { (_, v) -> v.sumOf { it.playCount } }?.key
                        ?: all.groupBy { it.artist }.maxByOrNull { it.value.size }?.key.orEmpty()
                }
                all.filter { it.artist == name }
            }
            WidgetKind.DOWNLOADS -> container.downloads.tracks.value
            WidgetKind.QUEUE -> current(context).let { it.queue.drop(it.index + 1) }
            WidgetKind.DISCOVERY -> SmartMusic.recommend(library(), played(), container.music.favorites.first(), discoverySeed, 20)
            else -> emptyList()
        }
    }

    suspend fun render(context: Context, kind: WidgetKind, id: Int, config: WidgetConfig, options: Bundle?): RemoteViews {
        val container = (context.applicationContext as CadenceApp).container
        val settings = container.settings.value
        val themeId = config.themeId.ifEmpty { settings.widgetThemeId.ifEmpty { settings.themeId } }
        val night = context.resources.configuration.uiMode and 0x30 == 0x20
        val theme = Themes.resolve(settings, night, themeId)
        val density = context.resources.displayMetrics.density
        val width = (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0).let { if (it <= 0) 250 else it }
        val height = (options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0).let { if (it <= 0) 110 else it }
        val views = RemoteViews(context.packageName, kind.layout)
        val snap = current(context)
        val track = snap.track

        val overArt = config.artBackground && kind in setOf(WidgetKind.LARGE_ART, WidgetKind.GLASS, WidgetKind.CLOCK, WidgetKind.LYRICS)
        val dark = theme.dark || overArt
        val textColor = if (dark) 0xFFF6F7FD.toInt() else theme.text.toInt()
        val muted = if (dark) 0xFFC3C6DA.toInt() else theme.muted.toInt()
        val accent = if (config.accent != 0L) config.accent.toInt() else textColor

        val scale = minOf(1f, 520f / (width * density))
        views.setImageViewBitmap(
            R.id.w_bg,
            background(
                (width * density * scale).toInt().coerceAtLeast(80), (height * density * scale).toInt().coerceAtLeast(40),
                theme, config, density * scale, if (overArt) container.artwork.load(track, 240) else null,
            ),
        )

        fun styled(value: CharSequence) = SpannableString(value).apply { setSpan(TypefaceSpan(config.font), 0, length, 0) }
        fun text(view: Int, value: CharSequence?, size: Float, color: Int = textColor) {
            if (value == null) return
            views.setViewVisibility(view, View.VISIBLE)
            views.setTextViewText(view, styled(value))
            views.setTextColor(view, color)
            views.setTextViewTextSize(view, TypedValue.COMPLEX_UNIT_SP, size * config.textScale)
        }
        suspend fun art(view: Int, t: Track?, size: Int = 120) {
            views.setViewVisibility(view, View.VISIBLE)
            views.setImageViewBitmap(view, rounded(container.artwork.load(t, size), size, config.corner / 3 * size / 48))
        }
        fun broadcast(action: String, extra: String = ""): PendingIntent {
            val intent = Intent(context, WidgetActionReceiver::class.java)
                .setData(Uri.parse("cadence-widget://$id/${kind.name}/$action/$extra"))
            return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        fun open(route: String): PendingIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).setData(Uri.parse("cadence-open://$route")).putExtra("open", route)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun button(slot: Int, icon: Int, action: String, extra: String = "", tint: Int = accent) {
            if (!config.showControls) return
            val view = intArrayOf(R.id.w_btn1, R.id.w_btn2, R.id.w_btn3, R.id.w_btn4, R.id.w_btn5)[slot]
            views.setViewVisibility(R.id.w_buttons, View.VISIBLE)
            views.setViewVisibility(view, View.VISIBLE)
            views.setImageViewResource(view, icon)
            views.setInt(view, "setColorFilter", tint)
            views.setOnClickPendingIntent(view, broadcast(action, extra))
        }
        val playIcon = if (snap.playing) R.drawable.ic_pause else R.drawable.ic_play
        fun transport() {
            button(0, R.drawable.ic_previous, "previous")
            button(1, playIcon, "toggle")
            button(2, R.drawable.ic_next, "next")
        }
        suspend fun nowPlaying(showArt: Boolean = true) {
            if (showArt && config.showArt) art(R.id.w_hero, track)
            text(R.id.w_title, track?.title ?: "Nothing playing", 14f)
            text(R.id.w_subtitle, track?.artist ?: "Tap to open Cadence", 12f, muted)
        }
        suspend fun rows(title: String, items: List<Track>, empty: String, detail: (Int, Track) -> String = { _, t -> "${t.title} · ${t.artist}" }) {
            text(R.id.w_header, title, 12f, muted)
            val room = ((height - 40) / 32).coerceIn(1, minOf(6, config.maxRows))
            if (items.isEmpty()) text(R.id.w_subtitle, empty, 12f, muted)
            val containers = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5, R.id.w_row6)
            val arts = intArrayOf(R.id.w_row1_art, R.id.w_row2_art, R.id.w_row3_art, R.id.w_row4_art, R.id.w_row5_art, R.id.w_row6_art)
            val texts = intArrayOf(R.id.w_row1_text, R.id.w_row2_text, R.id.w_row3_text, R.id.w_row4_text, R.id.w_row5_text, R.id.w_row6_text)
            items.take(room).forEachIndexed { i, t ->
                views.setViewVisibility(containers[i], View.VISIBLE)
                if (config.showArt) art(arts[i], t, 64) else views.setViewVisibility(arts[i], View.GONE)
                text(texts[i], detail(i, t), 13f)
                views.setOnClickPendingIntent(containers[i], broadcast("play", i.toString()))
            }
        }

        views.setOnClickPendingIntent(R.id.w_root, open("home"))
        val items = list(container, context, kind, config)
        when (kind) {
            WidgetKind.COMPACT -> { nowPlaying(); button(0, playIcon, "toggle"); views.setOnClickPendingIntent(R.id.w_root, open("player")) }
            WidgetKind.STANDARD -> { nowPlaying(); transport(); views.setOnClickPendingIntent(R.id.w_root, open("player")) }
            WidgetKind.MINIMAL -> { nowPlaying(showArt = false); button(0, playIcon, "toggle") }
            WidgetKind.LARGE_ART -> {
                if (config.showArt) art(R.id.w_hero, track, 360)
                nowPlaying(showArt = false)
                transport()
                views.setOnClickPendingIntent(R.id.w_root, open("player"))
            }
            WidgetKind.GLASS -> {
                nowPlaying(showArt = false)
                views.setViewVisibility(R.id.w_progress, View.VISIBLE)
                views.setProgressBar(R.id.w_progress, 1000, if (snap.durationMs > 0) (snap.positionMs * 1000 / snap.durationMs).toInt() else 0, false)
                button(0, R.drawable.ic_favorite_border, "favorite")
                button(1, R.drawable.ic_previous, "previous")
                button(2, playIcon, "toggle")
                button(3, R.drawable.ic_next, "next")
                button(4, R.drawable.ic_shuffle, "shuffle", tint = if (snap.shuffle) accent else muted)
            }
            WidgetKind.LYRICS -> {
                val lyrics = track?.let { runCatching { withTimeoutOrNull(5000) { container.lyrics.getLyrics(it) } }.getOrNull() }
                val lines = lyrics?.syncedLyrics?.let(Lrc::parse).orEmpty()
                val active = Lrc.activeIndex(lines, snap.positionMs + (settings.lyricsOffsets[track?.mediaId] ?: 0))
                text(R.id.w_header, track?.let { "${it.title} · ${it.artist}" } ?: "Lyrics", 11f, muted)
                text(R.id.w_title, lines.getOrNull(active)?.text?.ifBlank { "♪" }
                    ?: lyrics?.plainLyrics?.lineSequence()?.firstOrNull() ?: if (track == null) "Nothing playing" else "No lyrics found", 18f)
                text(R.id.w_subtitle, lines.getOrNull(active + 1)?.text, 14f, muted)
                views.setOnClickPendingIntent(R.id.w_root, open("lyrics"))
            }
            WidgetKind.FAVORITES -> rows("♥  Favorites", items, "Tap the heart on a track to add it")
            WidgetKind.RECENT -> {
                text(R.id.w_header, "Recently Played", 12f, muted)
                if (items.isEmpty()) text(R.id.w_subtitle, "Nothing played yet", 12f, muted) else {
                    views.setViewVisibility(R.id.w_tiles, View.VISIBLE)
                    intArrayOf(R.id.w_tile1, R.id.w_tile2, R.id.w_tile3, R.id.w_tile4).forEachIndexed { i, view ->
                        items.getOrNull(i)?.let { art(view, it, 140); views.setOnClickPendingIntent(view, broadcast("play", "$i")) }
                    }
                }
            }
            WidgetKind.ADDED -> rows("Recently Added", items, "No local music yet")
            WidgetKind.PLAYLIST -> {
                val playlists = container.music.playlists.first()
                val name = playlists.firstOrNull { it.id == config.playlistId }?.name ?: playlists.firstOrNull()?.name
                rows(name ?: "Playlist", items, "Create a playlist in Cadence")
            }
            WidgetKind.ALBUM -> {
                if (config.showArt && height > 150) art(R.id.w_hero, items.firstOrNull(), 240)
                rows(items.firstOrNull()?.album ?: "Album", items, "No albums yet") { i, t -> "${i + 1}. ${t.title}" }
            }
            WidgetKind.ARTIST -> {
                text(R.id.w_header, "Artist", 11f, muted)
                if (config.showArt) art(R.id.w_hero, items.firstOrNull(), 200)
                text(R.id.w_title, items.firstOrNull()?.artist ?: "No artists yet", 15f)
                text(R.id.w_subtitle, "${items.size} tracks", 12f, muted)
                button(0, R.drawable.ic_play, "play", "0")
                button(1, R.drawable.ic_shuffle, "playShuffled")
            }
            WidgetKind.DOWNLOADS -> rows("Downloads · ${items.size}", items, "No offline tracks")
            WidgetKind.QUEUE -> rows("Up Next · ${items.size}", items, "Queue is empty")
            WidgetKind.HISTORY -> {
                val history = container.music.played.first()
                val time = DateFormat.getTimeInstance(DateFormat.SHORT)
                rows("History", items, "Nothing played yet") { i, t -> "${time.format(Date(history.getOrNull(i)?.lastPlayedAt ?: 0))}  ${t.title}" }
            }
            WidgetKind.DISCOVERY -> {
                rows("Discover", items, "Add music to get suggestions")
                button(0, R.drawable.ic_refresh, "discover")
            }
            WidgetKind.SEARCH -> {
                text(R.id.w_title, "Search songs, artists, albums…", 14f, muted)
                button(0, R.drawable.ic_search, "noop")
                views.setOnClickPendingIntent(R.id.w_btn1, open("search"))
                views.setOnClickPendingIntent(R.id.w_root, open("search"))
            }
            WidgetKind.EQUALIZER -> {
                val profile = container.profileFor(settings, container.output.value)
                text(R.id.w_title, "Equalizer ${if (profile.eqEnabled) "on" else "off"}", 14f)
                text(R.id.w_subtitle, profile.preset, 12f, muted)
                button(0, R.drawable.ic_equalizer, "eqToggle", tint = if (profile.eqEnabled) accent else muted)
                button(1, R.drawable.ic_next, "eqCycle")
                views.setOnClickPendingIntent(R.id.w_root, open("equalizer"))
            }
            WidgetKind.TIMER -> {
                val at = container.sleepAt.value
                text(R.id.w_title, "Sleep timer", 14f)
                text(R.id.w_subtitle, when { at == null -> "15 · 30 · 60 min"; at < 0 -> "End of track"; else -> "Running · tap ■ to cancel" }, 12f, muted)
                button(0, R.drawable.ic_play, "sleep", "15")
                button(1, R.drawable.ic_next, "sleep", "30")
                button(2, if (at == null) R.drawable.ic_repeat else R.drawable.ic_pause, "sleep", if (at == null) "60" else "0")
            }
            WidgetKind.STATS -> {
                val history = container.music.played.first()
                val minutes = history.sumOf { it.listeningMs } / 60_000
                val top = history.groupBy { it.track.artist }.maxByOrNull { (_, v) -> v.sumOf { it.playCount } }?.key
                text(R.id.w_header, "Listening", 12f, muted)
                text(R.id.w_title, "${minutes / 60} h ${minutes % 60} min", 26f)
                text(R.id.w_subtitle, "${history.sumOf { it.playCount }} plays · top: ${top ?: "—"}", 12f, muted)
                views.setOnClickPendingIntent(R.id.w_root, open("stats"))
            }
            WidgetKind.SHORTCUTS -> {
                val playlists = container.music.playlists.first().take(minOf(4, config.maxRows))
                text(R.id.w_header, "Playlists", 12f, muted)
                if (playlists.isEmpty()) text(R.id.w_subtitle, "Create a playlist in Cadence", 12f, muted)
                val rowIds = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4)
                val arts = intArrayOf(R.id.w_row1_art, R.id.w_row2_art, R.id.w_row3_art, R.id.w_row4_art)
                val texts = intArrayOf(R.id.w_row1_text, R.id.w_row2_text, R.id.w_row3_text, R.id.w_row4_text)
                playlists.forEachIndexed { i, p ->
                    views.setViewVisibility(rowIds[i], View.VISIBLE)
                    art(arts[i], container.music.playlistTracks(p.id).first().firstOrNull(), 64)
                    text(texts[i], p.name, 13f)
                    views.setOnClickPendingIntent(rowIds[i], broadcast("playlist", p.id.toString()))
                }
            }
            WidgetKind.CLOCK -> {
                views.setViewVisibility(R.id.w_clock, View.VISIBLE)
                views.setTextColor(R.id.w_clock, textColor)
                views.setTextViewTextSize(R.id.w_clock, TypedValue.COMPLEX_UNIT_SP, 42f * config.textScale)
                // RemoteViews cannot call setGravity on Android 8.1, so centre with a span instead.
                val date = SpannableString(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date()))
                date.setSpan(android.text.style.AlignmentSpan.Standard(android.text.Layout.Alignment.ALIGN_CENTER), 0, date.length, 0)
                text(R.id.w_subtitle, date, 12f, muted)
            }
            WidgetKind.COLLECTION -> {
                val library = container.libraryRepository.tracks.first()
                text(R.id.w_header, "Your collection", 12f, muted)
                text(R.id.w_title, "${library.size} songs", 24f)
                text(R.id.w_subtitle, "${library.map { it.album }.distinct().size} albums · ${library.map { it.artist }.distinct().size} artists", 12f, muted)
                button(0, R.drawable.ic_shuffle, "shuffleAll")
                views.setOnClickPendingIntent(R.id.w_root, open("library"))
            }
            WidgetKind.CONTROLS -> {
                button(0, R.drawable.ic_shuffle, "shuffle", tint = if (snap.shuffle) accent else muted)
                button(1, R.drawable.ic_previous, "previous")
                button(2, playIcon, "toggle")
                button(3, R.drawable.ic_next, "next")
                button(4, R.drawable.ic_repeat, "repeat")
            }
            WidgetKind.INFO -> {
                val battery = context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                val lines = buildList {
                    if ("date" in config.info) add(DateFormat.getDateInstance(DateFormat.FULL).format(Date()))
                    if ("track" in config.info) add("♫ ${track?.title ?: "Nothing playing"}")
                    if ("next" in config.info) add("Next: ${snap.queue.getOrNull(snap.index + 1)?.title ?: "—"}")
                    if ("battery" in config.info) add("Battery $battery%")
                    if ("count" in config.info) add("${container.libraryRepository.tracks.first().size} songs")
                }
                text(R.id.w_header, "Feel the music flow…", 12f, muted)
                text(R.id.w_title, lines.getOrNull(0), 14f)
                text(R.id.w_subtitle, lines.drop(1).joinToString("\n").ifEmpty { null }, 12f, muted)
                views.setInt(R.id.w_subtitle, "setMaxLines", 4)
            }
        }
        return views
    }

    private fun rounded(source: Bitmap, size: Int, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val scaled = Bitmap.createScaledBitmap(source, size, size, true)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = android.graphics.BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        Canvas(out).drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, paint)
        return out
    }

    /** The glass card: theme gradient or blurred artwork, a reflection sweep and a lit inner border. */
    private suspend fun background(w: Int, h: Int, theme: ThemeSpec, config: WidgetConfig, density: Float, art: Bitmap?): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val rect = RectF(1f, 1f, w - 1f, h - 1f)
        val radius = config.corner * density
        val alpha = (config.opacity * 255).toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), intArrayOf(theme.bg1.toInt(), theme.bg2.toInt(), theme.bg3.toInt()), null, Shader.TileMode.CLAMP)
        paint.alpha = alpha
        canvas.drawRoundRect(rect, radius, radius, paint)
        if (art != null) {
            val side = maxOf(w, h)
            val blurred = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(art, 24, 24, true), side, side, true)
            val cropped = Bitmap.createBitmap(blurred, (side - w) / 2, (side - h) / 2, w, h)
            paint.shader = android.graphics.BitmapShader(cropped, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.shader = null
            paint.color = 0x88000000.toInt()
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
        paint.shader = LinearGradient(0f, 0f, w * 0.7f, h.toFloat(), intArrayOf(0x55FFFFFF, 0x00FFFFFF, 0x22FFFFFF), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        paint.alpha = (255 * theme.reflection).toInt()
        canvas.drawRoundRect(rect, radius, radius, paint)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * density
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), intArrayOf(0xEEFFFFFF.toInt(), 0x22FFFFFF, 0x88FFFFFF.toInt()), null, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, radius, radius, border)
        return out
    }
}

abstract class CadenceWidget(private val kind: WidgetKind) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context, kind)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = Widgets.refresh(context, kind)
    override fun onDeleted(context: Context, ids: IntArray) = Widgets.forget(context, ids)
}

/** Executes widget taps through a short-lived media controller. */
@OptIn(UnstableApi::class)
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val data = intent.data ?: return
        val id = data.host?.toIntOrNull() ?: return
        val path = data.pathSegments
        val kind = runCatching { WidgetKind.valueOf(path[0]) }.getOrNull() ?: return
        val action = path.getOrNull(1) ?: return
        val extra = path.getOrNull(2).orEmpty()
        val app = context.applicationContext
        val container = (app as CadenceApp).container

        when (action) {
            "discover" -> { Widgets.discoverySeed = System.nanoTime(); Widgets.refresh(app, kind); return }
            "eqToggle" -> { container.updateProfile { it.copy(eqEnabled = !it.eqEnabled) }; Widgets.refresh(app, kind) }
            "eqCycle" -> {
                val names = com.cadentelite.cadence.audio.EqPresets.builtIn.keys.toList()
                container.updateProfile {
                    val next = names[(names.indexOf(it.preset) + 1) % names.size]
                    it.copy(eqEnabled = true, preset = next, bands = com.cadentelite.cadence.audio.EqPresets.builtIn.getValue(next))
                }
                Widgets.refresh(app, kind)
            }
        }
        if (action.startsWith("eq") || action == "noop") return

        val pending = goAsync()
        val future = MediaController.Builder(app, SessionToken(app, ComponentName(app, CadencePlaybackService::class.java))).buildAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val controller = withTimeoutOrNull(5000) {
                    while (!future.isDone) delay(20)
                    future.get()
                } ?: return@launch
                fun play(tracks: List<Track>, index: Int, shuffle: Boolean = false) {
                    if (tracks.isEmpty()) return
                    controller.shuffleModeEnabled = shuffle
                    controller.setMediaItems(tracks.take(500).map { it.toMediaItem() }, index.coerceIn(0, minOf(tracks.size, 500) - 1), 0)
                    controller.prepare()
                    controller.play()
                }
                when (action) {
                    "toggle" -> if (controller.isPlaying) controller.pause() else { controller.prepare(); controller.play() }
                    "next" -> controller.seekToNext()
                    "previous" -> controller.seekToPrevious()
                    "shuffle" -> controller.shuffleModeEnabled = !controller.shuffleModeEnabled
                    "repeat" -> controller.repeatMode = (controller.repeatMode + 1) % 3
                    "favorite" -> Widgets.snapshot?.track?.let { container.music.toggleFavorite(it) }
                    "play" -> {
                        if (kind == WidgetKind.QUEUE) {
                            val target = controller.currentMediaItemIndex + 1 + (extra.toIntOrNull() ?: 0)
                            if (target < controller.mediaItemCount) { controller.seekTo(target, 0); controller.play() }
                        } else {
                            play(Widgets.list(container, app, kind, Widgets.config(app, id)), extra.toIntOrNull() ?: 0)
                        }
                    }
                    "playShuffled" -> play(Widgets.list(container, app, kind, Widgets.config(app, id)), 0, true)
                    "shuffleAll" -> play(container.libraryRepository.tracks.first().shuffled(), 0)
                    "playlist" -> extra.toLongOrNull()?.let { play(container.music.playlistTracks(it).first(), 0) }
                    "sleep" -> {
                        val minutes = extra.toLongOrNull() ?: 0
                        container.sleepAt.value = if (minutes == 0L) null else android.os.SystemClock.elapsedRealtime() + minutes * 60_000
                    }
                }
                delay(400)
                Widgets.refresh(app)
            } finally {
                MediaController.releaseFuture(future)
                pending.finish()
            }
        }
    }
}
