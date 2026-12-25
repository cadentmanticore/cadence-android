package com.cadentelite.cadence.ui

import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import com.cadentelite.cadence.gestures.GestureTarget
import com.cadentelite.cadence.gestures.cadenceGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cadentelite.cadence.MainActivity
import com.cadentelite.cadence.core.permissions.AudioPermission
import com.cadentelite.cadence.di.AppContainer
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.settings.NavStyle
import com.cadentelite.cadence.settings.Settings
import com.cadentelite.cadence.settings.ThemeSpec
import com.cadentelite.cadence.ui.screens.*
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class Nav(private val controller: NavHostController) {
    var menu by mutableStateOf<Track?>(null)

    fun go(route: String) {
        val tabs = listOf("home", "search", "library", "settings")
        controller.navigate(route) {
            launchSingleTop = true
            if (route in tabs) {
                popUpTo("home") { saveState = true }
                restoreState = true
            }
        }
    }

    fun back() { controller.popBackStack() }
    fun collection(type: String, key: String) = go("collection/$type/${Uri.encode(key.ifEmpty { " " })}")
}

val LocalNav = staticCompositionLocalOf<Nav> { error("No Nav") }

/** The local library with the user's metadata corrections applied. */
@Composable
fun rememberLibrary(): List<Track> {
    val app = LocalApp.current
    val fixes = LocalUi.current.s.tagFixes
    val flow = remember(fixes) {
        app.libraryRepository.tracks.map { list ->
            if (fixes.isEmpty()) list else list.map { t -> fixes[t.mediaId]?.let { t.copy(title = it[0], artist = it[1]) } ?: t }
        }
    }
    val tracks by flow.collectAsState(emptyList())
    return tracks
}

@Composable
fun CadenceRoot(container: AppContainer, settings: Settings, theme: ThemeSpec, locked: Boolean, unlock: () -> Unit, route: MutableState<String?>) {
    CadenceTheme(settings, theme) {
        val controller = rememberNavController()
        val nav = remember(controller) { Nav(controller) }
        CompositionLocalProvider(LocalApp provides container, LocalNav provides nav) {
            val context = LocalContext.current
            val message by container.message.collectAsState()
            LaunchedEffect(message) {
                message?.let {
                    Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                    container.message.value = null
                }
            }
            when {
                locked -> LockScreen(unlock)
                !settings.onboarded -> Onboarding()
                else -> Shell(controller, route)
            }
        }
    }
}

@Composable
private fun Shell(controller: NavHostController, route: MutableState<String?>) {
    val ui = LocalUi.current
    val app = LocalApp.current
    val nav = LocalNav.current
    val now by app.player.state.collectAsState()
    val entry by controller.currentBackStackEntryAsState()
    val current = entry?.destination?.route ?: "home"
    val haze = remember { HazeState() }

    LaunchedEffect(route.value) {
        // The activity is exported, so ignore routes that do not exist.
        route.value?.let { runCatching { nav.go(it) } }
        route.value = null
    }

    val immersive = current in listOf("player", "queue", "lyrics")
    val transitions = ui.s.motion.screenTransitions && ui.animated
    val duration = ui.millis(260)

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            Backdrop(
                now.track,
                // Queue and lyrics always use light-on-dark; only the player has a theme-colored variant.
                // The empty Player is an ordinary themed page, so it must keep the themed backdrop.
                immersive = immersive && (current != "player" || (now.track != null && ui.s.player.layout != com.cadentelite.cadence.settings.PlayerLayout.MINIMAL && ui.s.scope.player)),
            )
            NavHost(
                controller, startDestination = "home",
                enterTransition = { if (!transitions) EnterTransition.None else fadeIn(androidx.compose.animation.core.tween(duration)) + slideInVertically(androidx.compose.animation.core.tween(duration)) { (it * 0.04f * ui.s.motion.intensity).toInt() } },
                exitTransition = { if (!transitions) ExitTransition.None else fadeOut(androidx.compose.animation.core.tween(duration / 2)) },
                popEnterTransition = { if (!transitions) EnterTransition.None else fadeIn(androidx.compose.animation.core.tween(duration)) },
                popExitTransition = { if (!transitions) ExitTransition.None else fadeOut(androidx.compose.animation.core.tween(duration / 2)) + slideOutVertically(androidx.compose.animation.core.tween(duration)) { (it * 0.06f).toInt() } },
            ) {
                composable("home") { HomeScreen() }
                composable("homeEditor") { HomeEditorScreen() }
                composable("recognize") { RecognizeScreen() }
                composable("resonance") { ResonanceScreen() }
                composable("search") { SearchScreen() }
                composable("library") { LibraryScreen() }
                composable("settings") { SettingsScreen() }
                composable("player") { PlayerScreen() }
                composable("queue") { QueueScreen() }
                composable("lyrics") { LyricsScreen() }
                composable("equalizer") { EqualizerScreen() }
                composable("collection/{type}/{key}") {
                    CollectionScreen(it.arguments?.getString("type").orEmpty(), it.arguments?.getString("key").orEmpty())
                }
                composable("stats") { StatsScreen() }
                composable("cleanup") { CleanupScreen() }
                composable("themes") { ThemeGalleryScreen() }
                composable("themeEditor/{id}") { ThemeEditorScreen(it.arguments?.getString("id").orEmpty()) }
                composable("glass") { GlassStudioScreen() }
                composable("background") { BackgroundStudioScreen() }
                composable("animation") { AnimationStudioScreen() }
                composable("gestures") { GestureStudioScreen() }
                composable("modes") { ModesScreen() }
                composable("tiles") { TilesScreen() }
                composable("features") { FeatureExplorerScreen() }
                composable("gestureCatalog") { GestureCatalogScreen() }
                composable("actionWidgets") { ActionWidgetsScreen() }
                composable("account") { AccountScreen() }
                composable("typography") { TypographyScreen() }
                composable("geometry") { GeometryScreen() }
                composable("icons") { IconScreen() }
                composable("playerStyle") { PlayerStudioScreen() }
                composable("appearance") { AppearanceScreen() }
                composable("playback") { PlaybackScreen() }
                composable("output") { OutputScreen() }
                composable("sources") { SourcesScreen() }
                composable("server/{kind}") { ServerScreen(it.arguments?.getString("kind").orEmpty()) }
                composable("widgets") { WidgetGalleryScreen() }
                composable("notifications") { NotificationScreen() }
                composable("ambient") { AmbientScreen() }
                composable("privacy") { PrivacyScreen() }
                composable("storage") { StorageScreen() }
                composable("backup") { BackupScreen() }
                composable("about") { AboutScreen() }
                composable("advanced") { AdvancedScreen() }
            }
        }
        if (!immersive) {
            // Scrim so list text never competes with the floating bars or system buttons.
            val floor = androidx.compose.ui.graphics.Color(ui.theme.bg2)
            Column(
                Modifier.align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(0f to floor.copy(alpha = 0f), 0.45f to floor.copy(alpha = 0.92f), 1f to floor))
                    .navigationBarsPadding(),
            ) {
                if (now.track != null && current != "home") MiniPlayer(haze)
                BottomNav(current, haze)
            }
        }
        nav.menu?.let { TrackMenu(it) { nav.menu = null } }
    }
}

@Composable
private fun Modifier.frosted(haze: HazeState): Modifier {
    val ui = LocalUi.current
    if (Build.VERSION.SDK_INT < 31 || ui.s.glass.blur <= 0.02f) return this
    return hazeEffect(
        haze,
        HazeStyle(backgroundColor = ui.surface.copy(alpha = 1f), tint = HazeTint(ui.surface.copy(alpha = 0.25f)), blurRadius = (ui.s.glass.blur * 36).dp, noiseFactor = 0.03f),
    )
}

@Composable
private fun BottomNav(current: String, haze: HazeState) {
    val ui = LocalUi.current
    val nav = LocalNav.current
    val style = ui.s.geometry.nav
    val items = listOf("home" to Glyph.Home, "search" to Glyph.Search, "library" to Glyph.Library, "settings" to Glyph.Settings)
    val outer = if (style == NavStyle.DOCKED) Modifier else Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
    Row(
        outer.fillMaxWidth().clip(ui.shape(if (style == NavStyle.DOCKED) 0f else 1.5f)).frosted(haze)
            .glass(Kind.BAR, if (style == NavStyle.DOCKED) 0f else 1.5f).padding(6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        items.forEach { (route, glyph) ->
            val selected = current == route
            var m: Modifier = Modifier.weight(1f)
            if (selected) m = m.glass(Kind.CHIP, 1.2f)
            Column(
                m.semantics { contentDescription = pretty(route) }.tap(pretty(route)) { nav.go(route) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Ic(glyph, null, tint = if (selected) ui.text else ui.muted)
                if (style != NavStyle.MINIMAL) T(pretty(route), Size.CAPTION, color = if (selected) ui.text else ui.muted, weight = if (selected) 700 else 500)
            }
        }
    }
}

@Composable
private fun MiniPlayer(haze: HazeState) {
    val ui = LocalUi.current
    val app = LocalApp.current
    val nav = LocalNav.current
    val now by app.player.state.collectAsState()
    val track = now.track ?: return
    Row(
        Modifier.padding(horizontal = 14.dp).fillMaxWidth().clip(ui.shape()).frosted(haze).glass(Kind.BAR)
            .cadenceGestures(GestureTarget.PILL).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(track, Modifier.size(42.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            T(track.title, Size.BODY, lines = 1, weight = 600)
            T(track.artist, Size.CAPTION, color = ui.muted, lines = 1)
        }
        CircleButton(if (now.isPlaying) Glyph.Pause else Glyph.Play, if (now.isPlaying) "Pause" else "Play") { app.player.toggle() }
        Spacer(Modifier.width(6.dp))
        CircleButton(Glyph.Next, "Next") { app.player.next() }
    }
}

/** Context actions for any track, from any provider. */
@Composable
fun TrackMenu(track: Track, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val favorite by app.music.isFavorite(track).collectAsState(false)
    val playlists by app.music.playlists.collectAsState(emptyList())
    var choosing by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }

    when {
        creating -> FormDialog("New playlist", listOf(Field("Name")), "Create", onDismiss = onDismiss) { values ->
            scope.launchIO { app.music.createPlaylist(values[0], listOf(track)) }
        }
        choosing -> androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismiss,
            title = { T("Add to playlist", Size.HEADING) },
            text = {
                Column {
                    T("＋ New playlist", Size.BODY, Modifier.fillMaxWidth().tap { choosing = false; creating = true }.padding(vertical = 11.dp))
                    playlists.forEach { p ->
                        T(p.name, Size.BODY, Modifier.fillMaxWidth().tap { scope.launchIO { app.music.addToPlaylist(p.id, track) }; onDismiss() }.padding(vertical = 11.dp))
                    }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onDismiss) { T("Close", Size.LABEL) } },
        )
        else -> {
            val options = buildList<Pair<String, () -> Unit>> {
                add("Play next" to { app.player.playNext(track); onDismiss() })
                add("Add to queue" to { app.player.enqueue(track); onDismiss() })
                add((if (favorite) "Remove from favorites" else "Add to favorites") to { scope.launchIO { app.music.toggleFavorite(track) }; onDismiss() })
                add("Add to playlist…" to { if (playlists.isEmpty()) creating = true else choosing = true })
                add("Go to album" to { nav.collection("album", track.album); onDismiss() })
                add("Go to artist" to { nav.collection("artist", track.artist); onDismiss() })
                if (app.downloads.localUri(track) != null) {
                    add("Remove download" to { app.downloads.remove(track); onDismiss() })
                } else if (app.downloads.allowed(track)) {
                    add("Download for offline" to { app.downloads.enqueue(track); app.message.value = "Download queued"; onDismiss() })
                }
                add("Share details" to {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, "${track.title} — ${track.artist}")
                    context.startActivity(android.content.Intent.createChooser(send, "Share"))
                    onDismiss()
                })
            }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = onDismiss,
                title = { T(track.title, Size.HEADING, lines = 2) },
                text = {
                    Column {
                        options.forEach { (label, action) -> T(label, Size.BODY, Modifier.fillMaxWidth().tap(label) { action() }.padding(vertical = 11.dp)) }
                    }
                },
                confirmButton = { androidx.compose.material3.TextButton(onDismiss) { T("Close", Size.LABEL) } },
            )
        }
    }
}

/** Database work that must survive the dialog that started it. */
private val background = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

fun kotlinx.coroutines.CoroutineScope.launchIO(block: suspend () -> Unit) {
    background.launch { block() }
}

/** Standard scrolling screen with a title bar. */
@Composable
fun Page(title: String, back: Boolean = true, actions: @Composable () -> Unit = {}, content: LazyListScope.() -> Unit) {
    val ui = LocalUi.current
    val nav = LocalNav.current
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = ui.space(16), end = ui.space(16), top = 8.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(ui.space(8)),
    ) {
        if (title.isNotEmpty()) item(key = "title") {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (back) {
                    CircleButton(Glyph.Back, "Back", size = 36) { nav.back() }
                    Spacer(Modifier.width(10.dp))
                }
                T(title, Size.TITLE, Modifier.weight(1f), lines = 1, align = if (ui.s.typo.centerHeadings) TextAlign.Center else null)
                actions()
            }
        }
        content()
    }
}

@Composable
private fun LockScreen(unlock: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Backdrop(null)
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            CadenceMark(Modifier.size(96.dp))
            T("Cadence is locked", Size.HEADING)
            Spacer(Modifier.height(16.dp))
            Chip("Unlock", true, glyph = Glyph.Lock, onClick = unlock)
        }
    }
}

@Composable
private fun Onboarding() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val context = LocalContext.current
    fun finish() = app.settings.update { it.copy(onboarded = true) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        (context as? MainActivity)?.syncLibrary()
        finish()
    }
    Box(Modifier.fillMaxSize()) {
        Backdrop(null)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(132.dp).glass(Kind.FEATURE, 1.8f), contentAlignment = Alignment.Center) { CadenceMark(Modifier.size(84.dp), OnFeature) }
            Spacer(Modifier.height(18.dp))
            T("CADENCE", Size.DISPLAY, weight = 400)
            T("Feel the Music Flow…", Size.HEADING, color = ui.muted)
            Spacer(Modifier.weight(1f))
            Panel {
                Row2("Your music", "Allow access to play audio files on this device", leading = { IconTile(Glyph.Music) }, card = false)
                Row2("Playback controls", "Notifications show controls on the lock screen", leading = { IconTile(Glyph.Bell) }, card = false)
                Row2("Private by default", "Online providers stay off until you enable them", leading = { IconTile(Glyph.Lock) }, card = false)
            }
            Spacer(Modifier.height(16.dp))
            Chip("Allow access and start", true) {
                val wanted = mutableListOf(AudioPermission.required)
                if (Build.VERSION.SDK_INT >= 33) wanted += android.Manifest.permission.POST_NOTIFICATIONS
                permissions.launch(wanted.toTypedArray())
            }
            Spacer(Modifier.height(8.dp))
            Chip("Skip for now", false) { finish() }
        }
    }
}
