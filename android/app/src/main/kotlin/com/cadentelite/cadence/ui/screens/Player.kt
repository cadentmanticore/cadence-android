package com.cadentelite.cadence.ui.screens

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeometrySize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.audio.AudioLevels
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.enrichment.lrclib.TrackLyrics
import com.cadentelite.cadence.lyrics.LyricLine
import com.cadentelite.cadence.lyrics.Lrc
import com.cadentelite.cadence.settings.ArtShape
import com.cadentelite.cadence.settings.GestureAction
import com.cadentelite.cadence.settings.LyricsLayout
import com.cadentelite.cadence.settings.PlayerLayout
import com.cadentelite.cadence.ui.*
import java.io.File
import kotlin.math.abs

@Composable
fun Transport(color: Color, compact: Boolean = false) {
    val app = LocalApp.current
    val ui = LocalUi.current
    val now by app.player.state.collectAsState()
    val scale = ui.s.player.buttonScale

    @Composable
    fun button(glyph: Glyph, label: String, size: Int, active: Boolean = true, ring: Boolean = false, onClick: () -> Unit) {
        val box = (size * scale).toInt()
        var m = Modifier.size(box.dp)
        if (ring) m = m.glass(Kind.FEATURE, 9f)
        Box(m.semantics { contentDescription = label }.tap(label, onClick = onClick), contentAlignment = Alignment.Center) {
            Ic(glyph, null, size = (box * if (ring) 0.55f else 0.62f).toInt(), tint = if (ring) OnFeature else color.copy(alpha = if (active) 1f else 0.4f))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        if (ui.s.player.showShuffleRepeat) button(Glyph.Shuffle, if (now.shuffle) "Shuffle on" else "Shuffle off", 38, now.shuffle) { app.player.toggleShuffle() }
        button(Glyph.Previous, "Previous", if (compact) 40 else 46) { app.player.previous() }
        button(if (now.isPlaying) Glyph.Pause else Glyph.Play, if (now.isPlaying) "Pause" else "Play", if (compact) 48 else 66, ring = true) { app.player.toggle() }
        button(Glyph.Next, "Next", if (compact) 40 else 46) { app.player.next() }
        if (ui.s.player.showShuffleRepeat) {
            button(if (now.repeat == 1) Glyph.RepeatOne else Glyph.Repeat, listOf("Repeat off", "Repeat one", "Repeat all")[now.repeat], 38, now.repeat != 0) { app.player.cycleRepeat() }
        }
    }
}

@Composable
private fun Waveform(playing: Boolean) {
    val ui = LocalUi.current
    val levels by AudioLevels.levels.collectAsState()
    val live = playing && ui.s.motion.waveform && ui.animated
    Canvas(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 14.dp)) {
        val step = size.width / levels.size
        levels.forEachIndexed { i, level ->
            val h = (if (live) level * ui.s.motion.intensity else 0.04f).coerceIn(0.04f, 1f) * size.height
            drawRoundRect(OnFeature.copy(alpha = 0.65f), Offset(i * step, (size.height - h) / 2), GeometrySize(step * 0.45f, h), CornerRadius(step))
        }
    }
}

private fun perform(action: GestureAction, app: com.cadentelite.cadence.di.AppContainer, nav: Nav, track: Track, scope: kotlinx.coroutines.CoroutineScope, sleep: () -> Unit) {
    when (action) {
        GestureAction.NONE -> Unit
        GestureAction.PLAY_PAUSE -> app.player.toggle()
        GestureAction.NEXT -> app.player.next()
        GestureAction.PREVIOUS -> app.player.previous()
        GestureAction.FAVORITE -> scope.launchIO { app.music.toggleFavorite(track) }
        GestureAction.QUEUE -> nav.go("queue")
        GestureAction.LYRICS -> nav.go("lyrics")
        GestureAction.EQUALIZER -> nav.go("equalizer")
        GestureAction.SHUFFLE -> app.player.toggleShuffle()
        GestureAction.SEEK_FORWARD -> app.player.seekBy(15_000)
        GestureAction.SEEK_BACK -> app.player.seekBy(-15_000)
        GestureAction.CLOSE -> nav.back()
        GestureAction.SLEEP_TIMER -> sleep()
    }
}

@Composable
fun SleepDialog(onDismiss: () -> Unit) {
    val app = LocalApp.current
    fun set(minutes: Int) {
        app.sleepAt.value = android.os.SystemClock.elapsedRealtime() + minutes * 60_000L
        app.message.value = "Playback will pause in $minutes minutes"
    }
    ChooseDialog(
        "Sleep timer",
        listOf(5, 15, 30, 45, 60, 90).map { m -> "$m minutes" to { set(m) } } +
            listOf("End of current track" to { app.sleepAt.value = -1L }, "Turn off timer" to { app.sleepAt.value = null }),
        onDismiss,
    )
}

@Composable
fun PlayerScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val context = LocalContext.current
    val now by app.player.state.collectAsState()
    val track = now.track
    val style = ui.s.player
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var sleep by remember { mutableStateOf(false) }

    if (track == null) {
        Page("Now Playing") { item { EmptyState(Glyph.Music, "Nothing playing", "Choose a track from your library.", "Open library") { nav.go("library") } } }
        return
    }
    val minimal = style.layout == PlayerLayout.MINIMAL
    val follows = ui.s.scope.player
    val content = if (minimal || !follows) ui.text else OnFeature
    val secondary = if (minimal || !follows) ui.muted else OnFeatureMuted
    val favorite by remember(track.mediaId) { app.music.isFavorite(track) }.collectAsState(false)
    val position = rememberPosition(now.isPlaying, track.mediaId)
    val duration = now.durationMs.coerceAtLeast(1)

    @Composable
    fun art(size: androidx.compose.ui.unit.Dp) {
        val shape = when {
            style.layout == PlayerLayout.VINYL || style.artShape == ArtShape.CIRCLE -> CircleShape
            style.artShape == ArtShape.SQUARE -> RoundedCornerShape(0.dp)
            else -> ui.shape(1.3f)
        }
        val spin = if (style.layout == PlayerLayout.VINYL && now.isPlaying && ui.s.motion.vinylSpin && ui.animated) {
            rememberInfiniteTransition(label = "vinyl").animateFloat(0f, 360f, infiniteRepeatable(tween(ui.millis(9000), easing = LinearEasing), RepeatMode.Restart), label = "angle")
        } else null
        val gestures = ui.s.gestures
        Box(
            Modifier.size(size)
                .pointerInput(gestures, track.mediaId) {
                    detectTapGestures(
                        onDoubleTap = { perform(gestures.doubleTap, app, nav, track, scope) { sleep = true } },
                        onLongPress = { perform(gestures.longPress, app, nav, track, scope) { sleep = true } },
                    )
                }
                .pointerInput(gestures, track.mediaId) {
                    var total = Offset.Zero
                    detectDragGestures(
                        onDragStart = { total = Offset.Zero },
                        onDragEnd = {
                            if (total.getDistance() > 90) {
                                val action = if (abs(total.x) > abs(total.y)) {
                                    if (total.x < 0) gestures.swipeLeft else gestures.swipeRight
                                } else if (total.y < 0) gestures.swipeUp else gestures.swipeDown
                                perform(action, app, nav, track, scope) { sleep = true }
                            }
                        },
                    ) { change, amount -> change.consume(); total += amount }
                }
                .semantics { contentDescription = "Artwork gestures" },
            contentAlignment = Alignment.Center,
        ) {
            if (style.layout == PlayerLayout.VINYL) {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin?.value ?: 0f }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(Color(0xFF08090F))
                        for (i in 1..14) drawCircle(Color.White.copy(0.07f), this.size.minDimension / 2 * (0.55f + i * 0.03f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
                    }
                    Artwork(track, Modifier.size(size * 0.56f), CircleShape, 480)
                    Box(Modifier.size(12.dp).glass(Kind.CHIP, 9f))
                }
            } else {
                Artwork(track, Modifier.fillMaxSize(), shape, 720)
            }
        }
    }

    @Composable
    fun details(align: TextAlign) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = if (align == TextAlign.Center) Alignment.CenterHorizontally else Alignment.Start) {
            T(track.title, Size.TITLE, color = content, lines = 2, align = align)
            T(track.artist, Size.BODY, Modifier.tap("Go to artist") { nav.collection("artist", track.artist) }, color = secondary, lines = 1)
            if (style.showAlbum) T(track.album, Size.LABEL, color = secondary, lines = 1)
            if (style.showSource) T("Source: ${app.registry.get(track.source)?.displayName ?: pretty(track.source)}", Size.CAPTION, color = secondary)
        }
    }

    @Composable
    fun controls() {
        SeekBar(position.toFloat() / duration, content, style.progress, Modifier.padding(horizontal = 8.dp), track.mediaId.hashCode()) { app.player.seek((it * duration).toLong()) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            T(time(position), Size.CAPTION, Modifier.weight(1f), color = secondary)
            T(time(now.durationMs), Size.CAPTION, color = secondary)
        }
        Spacer(Modifier.height(6.dp))
        Transport(content)
        if (style.showWaveform) Waveform(now.isPlaying)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleButton(Glyph.Queue, "Queue", size = 40, feature = !minimal) { nav.go("queue") }
            Spacer(Modifier.weight(1f))
            if (style.showLyricsButton) {
                Row(Modifier.glass(Kind.FEATURE, 9f).tap("Lyrics") { nav.go("lyrics") }.padding(horizontal = 26.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ic(Glyph.Lyrics, null, size = 17, tint = OnFeature)
                    Spacer(Modifier.width(8.dp))
                    T("Lyrics", Size.LABEL, color = OnFeature, weight = 700)
                }
            }
            Spacer(Modifier.weight(1f))
            if (style.showFavorite) {
                CircleButton(if (favorite) Glyph.Heart else Glyph.HeartOutline, if (favorite) "Remove from favorites" else "Add to favorites", size = 40, feature = !minimal) {
                    scope.launchIO { app.music.toggleFavorite(track) }
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val landscape = maxWidth > maxHeight
        val artSize = (if (landscape) maxHeight * 0.7f else minOf(maxWidth * 0.82f, maxHeight * 0.42f)) * style.artSize
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                CircleButton(Glyph.Back, "Back", size = 38, feature = !minimal) { nav.back() }
                Spacer(Modifier.weight(1f))
                CircleButton(Glyph.More, "Player options", size = 38, feature = !minimal) { menu = true }
            }
            when {
                landscape || style.layout == PlayerLayout.SPLIT -> {
                    if (landscape) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            art(artSize)
                            Spacer(Modifier.width(20.dp))
                            Column(Modifier.weight(1f)) { details(TextAlign.Start); controls() }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            art(artSize * 0.55f)
                            Spacer(Modifier.width(14.dp))
                            Box(Modifier.weight(1f)) { details(TextAlign.Start) }
                        }
                        Spacer(Modifier.height(18.dp))
                        controls()
                        Spacer(Modifier.weight(0.4f))
                    }
                }
                style.layout == PlayerLayout.CARD -> {
                    Spacer(Modifier.weight(1f))
                    Column(Modifier.fillMaxWidth().glass(Kind.FEATURE, 1.6f).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        art(artSize * 0.85f)
                        Spacer(Modifier.height(10.dp))
                        details(TextAlign.Center)
                        controls()
                    }
                    Spacer(Modifier.weight(1f))
                }
                else -> {
                    Spacer(Modifier.weight(0.5f))
                    Box(Modifier.align(Alignment.CenterHorizontally)) { art(artSize) }
                    Spacer(Modifier.weight(0.5f))
                    details(TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    controls()
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }

    if (menu) ChooseDialog(
        track.title,
        listOf(
            "Track actions…" to { nav.menu = track },
            "Sleep timer" to { sleep = true },
            "Equalizer & audio" to { nav.go("equalizer") },
            "Audio output" to { nav.go("output") },
            "Customize player" to { nav.go("playerStyle") },
            "Ambient display" to { context.startActivity(android.content.Intent(context, com.cadentelite.cadence.aod.AmbientActivity::class.java)) },
        ),
    ) { menu = false }
    if (sleep) SleepDialog { sleep = false }
}

@Composable
fun QueueScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val now by app.player.state.collectAsState()
    val scope = rememberCoroutineScope()
    var save by remember { mutableStateOf(false) }
    CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides OnFeature) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
            item {
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircleButton(Glyph.Back, "Back", size = 36, feature = true) { nav.back() }
                    Spacer(Modifier.width(10.dp))
                    T("Queue · ${now.queue.size}", Size.TITLE, Modifier.weight(1f))
                    CircleButton(Glyph.Add, "Save queue as playlist", size = 36, feature = true) { save = true }
                    Spacer(Modifier.width(8.dp))
                    CircleButton(Glyph.Delete, "Clear queue", size = 36, feature = true) { app.player.clear() }
                }
            }
            itemsIndexed(now.queue, key = { i, t -> "$i:${t.mediaId}" }) { i, track ->
                val current = i == now.index
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp).then(if (current) Modifier.glass(Kind.FEATURE) else Modifier)
                        .tap(track.title) { app.player.jump(i) }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Artwork(track, Modifier.size(42.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        T(track.title, Size.BODY, color = OnFeature, lines = 1, weight = if (current) 800 else 500)
                        T(track.artist, Size.CAPTION, color = OnFeatureMuted, lines = 1)
                    }
                    CircleButton(Glyph.Up, "Move up", size = 30, feature = true) { app.player.move(i, i - 1) }
                    CircleButton(Glyph.Down, "Move down", size = 30, feature = true) { app.player.move(i, i + 1) }
                    CircleButton(Glyph.Close, "Remove", size = 30, feature = true) { app.player.remove(i) }
                }
            }
        }
    }
    if (save) FormDialog("Save queue", listOf(Field("Playlist name")), "Save", onDismiss = { save = false }) { v ->
        scope.launchIO { app.music.createPlaylist(v[0], now.queue) }
    }
}

/** User lyrics (imported or hand-timed) live in app storage and always win over online results. */
private fun overrideFile(context: Context, track: Track) =
    File(File(context.filesDir, "lyrics").apply { mkdirs() }, "%016x.lrc".format(com.cadentelite.cadence.domain.model.fnv64(track.mediaId)))

@Composable
fun LyricsScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val context = LocalContext.current
    val now by app.player.state.collectAsState()
    val track = now.track
    val style = ui.s.lyrics
    var version by remember { mutableStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var editor by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf<Track?>(null) }
    var syncing by rememberSaveable { mutableStateOf<Int?>(null) }
    val stamps = remember { mutableListOf<LyricLine>() }
    val sources by app.sources.settings.collectAsState(null)
    val scope = rememberCoroutineScope()

    val state by produceState<Pair<Boolean, TrackLyrics?>>(false to null, track?.mediaId, version, search, sources?.discoverySources?.lrclibEnabled) {
        value = false to null
        val t = track ?: return@produceState
        val saved = overrideFile(context, t).takeIf { it.isFile }?.readText()
        val result = if (saved != null) {
            val timed = Lrc.parse(saved).isNotEmpty()
            TrackLyrics(t.title, t.artist, t.album, t.durationMs, saved.takeIf { timed }, saved.takeIf { !timed }, "your file")
        } else {
            runCatching { app.lyrics.getLyrics(search ?: t) }.getOrNull()
        }
        value = true to result
    }
    val lyrics = state.second
    val lines = remember(lyrics) { lyrics?.syncedLyrics?.let(Lrc::parse).orEmpty() }
    val offset = track?.let { ui.s.lyricsOffsets[it.mediaId] } ?: 0L
    val position = rememberPosition(now.isPlaying, track?.mediaId) + offset
    val active = Lrc.activeIndex(lines, position)
    val listState = rememberLazyListState()

    LaunchedEffect(active, style.autoScroll) {
        if (style.autoScroll && active >= 0 && syncing == null) {
            if (ui.animated) listState.animateScrollToItem((active - 2).coerceAtLeast(0)) else listState.scrollToItem((active - 2).coerceAtLeast(0))
        }
    }

    val import = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && track != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().take(200_000).toByteArray().decodeToString() }
                overrideFile(context, track).writeText(text)
                version++
            }.onFailure { app.message.value = "Couldn't read that file" }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (style.blackBackground || !ui.s.scope.lyrics) Canvas(Modifier.fillMaxSize()) { drawRect(Color.Black) }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp)) {
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CircleButton(Glyph.Back, "Back", size = 36, feature = true) { nav.back() }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    T(track?.title ?: "Lyrics", Size.HEADING, color = OnFeature, lines = 1)
                    T(track?.artist.orEmpty(), Size.CAPTION, color = OnFeatureMuted, lines = 1)
                }
                CircleButton(Glyph.More, "Lyrics options", size = 36, feature = true) { menu = true }
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(), state = listState,
                horizontalAlignment = if (style.layout == LyricsLayout.LEFT) Alignment.Start else Alignment.CenterHorizontally,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 40.dp),
            ) {
                val align = if (style.layout == LyricsLayout.LEFT) TextAlign.Start else TextAlign.Center
                fun line(text: String, color: Color, scale: Float, modifier: Modifier = Modifier): @Composable () -> Unit = {
                    androidx.compose.material3.Text(
                        text, modifier.fillMaxWidth().padding(vertical = 8.dp), color = color, textAlign = align, fontFamily = ui.family,
                        fontSize = androidx.compose.ui.unit.TextUnit(style.size * scale, androidx.compose.ui.unit.TextUnitType.Sp),
                        lineHeight = androidx.compose.ui.unit.TextUnit(style.size * scale * 1.3f * ui.s.typo.lineSpacing, androidx.compose.ui.unit.TextUnitType.Sp),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    )
                }
                when {
                    track == null -> item { line("Play something to see lyrics", OnFeatureMuted, 0.8f)() }
                    !state.first -> item { line("Looking for lyrics…", OnFeatureMuted, 0.8f)() }
                    lines.isNotEmpty() -> itemsIndexed(lines) { i, l ->
                        val distance = abs(i - active)
                        val alpha = when {
                            i == active -> 1f
                            style.layout == LyricsLayout.SPOTLIGHT -> if (distance == 1) 0.25f else 0.08f
                            else -> 0.4f
                        }
                        val tap = Modifier.tap("Seek to line") { app.player.seek((l.timeMs - offset).coerceAtLeast(0)) }
                        if (style.layout == LyricsLayout.KARAOKE && i == active) {
                            // Line-level sweep between this timestamp and the next; sources give no word timing.
                            val end = lines.getOrNull(i + 1)?.timeMs ?: (l.timeMs + 4000)
                            val fraction = ((position - l.timeMs).toFloat() / (end - l.timeMs).coerceAtLeast(1)).coerceIn(0f, 1f)
                            Box(tap) {
                                line(l.text.ifBlank { "♪" }, OnFeature.copy(0.35f), 1.15f)()
                                line(
                                    l.text.ifBlank { "♪" }, OnFeature, 1.15f,
                                    Modifier.graphicsLayer { clip = true; shape = WidthShape(fraction) },
                                )()
                            }
                        } else {
                            line(l.text.ifBlank { "♪" }, OnFeature.copy(alpha), if (i == active) 1.12f else 0.92f, tap)()
                        }
                    }
                    lyrics?.plainLyrics != null -> {
                        item { T("Unsynchronized lyrics", Size.CAPTION, color = OnFeatureMuted) }
                        itemsIndexed(lyrics.plainLyrics.lines()) { _, l -> line(l, OnFeature.copy(0.9f), 0.85f)() }
                    }
                    else -> item {
                        EmptyState(
                            Glyph.Lyrics, "No lyrics found",
                            if (sources?.discoverySources?.lrclibEnabled == true) "LRCLIB has nothing for this track. You can import an .lrc file or paste text."
                            else "Online lyrics are off. Enable LRCLIB to search, or import an .lrc file.",
                            if (sources?.discoverySources?.lrclibEnabled == true) null else "Enable LRCLIB",
                        ) { scope.launchIO { app.sources.setSourceEnabled("lrclib", true) } }
                    }
                }
            }
            val step = syncing
            val plain = (lyrics?.plainLyrics ?: lines.joinToString("\n") { it.text }).lines().filter { it.isNotBlank() }
            if (step != null && track != null && plain.isNotEmpty()) {
                Panel(kind = Kind.FEATURE) {
                    T("Tap when this line starts (${step + 1}/${plain.size})", Size.CAPTION, color = OnFeatureMuted)
                    T(plain.getOrElse(step) { "" }, Size.HEADING, color = OnFeature)
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("Stamp line", true) {
                            stamps.add(LyricLine(app.player.position, plain[step]))
                            if (step + 1 >= plain.size) {
                                overrideFile(context, track).writeText(Lrc.format(stamps))
                                app.settings.update { it.copy(lyricsOffsets = it.lyricsOffsets - track.mediaId) }
                                syncing = null
                                version++
                            } else {
                                syncing = step + 1
                            }
                        }
                        Chip("Cancel", false) { syncing = null }
                    }
                }
            } else if (lines.isNotEmpty() && track != null) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    fun nudge(by: Long) = app.settings.update { it.copy(lyricsOffsets = it.lyricsOffsets + (track.mediaId to offset + by)) }
                    Chip("− 0.25 s", false) { nudge(-250) }
                    T("  Offset ${"%+.2f".format(offset / 1000f)} s  ", Size.LABEL, color = OnFeature)
                    Chip("+ 0.25 s", false) { nudge(250) }
                }
            }
        }
    }

    if (menu) ChooseDialog(
        "Lyrics",
        LyricsLayout.entries.map { l -> "${pretty(l)} layout${if (l == style.layout) "  ✓" else ""}" to { app.settings.update { it.copy(lyrics = it.lyrics.copy(layout = l)) } } } +
            listOf(
                "Larger text" to { app.settings.update { it.copy(lyrics = it.lyrics.copy(size = (it.lyrics.size + 2).coerceAtMost(40f))) } },
                "Smaller text" to { app.settings.update { it.copy(lyrics = it.lyrics.copy(size = (it.lyrics.size - 2).coerceAtLeast(14f))) } },
                "Toggle black background" to { app.settings.update { it.copy(lyrics = it.lyrics.copy(blackBackground = !it.lyrics.blackBackground)) } },
                "Toggle auto-scroll" to { app.settings.update { it.copy(lyrics = it.lyrics.copy(autoScroll = !it.lyrics.autoScroll)) } },
                "Search with different title or artist" to { editor = true },
                "Import .lrc or text file" to { import.launch(arrayOf("*/*")) },
                "Sync lines manually" to { stamps.clear(); syncing = 0; app.player.seek(0) },
                "Remove my saved lyrics" to { track?.let { overrideFile(context, it).delete() }; version++ },
            ),
    ) { menu = false }
    if (editor && track != null) FormDialog("Search lyrics", listOf(Field("Title", track.title), Field("Artist", track.artist)), "Search", onDismiss = { editor = false }) { v ->
        search = track.copy(title = v[0], artist = v[1], album = "", durationMs = 0)
    }
}

private class WidthShape(private val fraction: Float) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: GeometrySize, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
        androidx.compose.ui.graphics.Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, size.width * fraction, size.height))
}
