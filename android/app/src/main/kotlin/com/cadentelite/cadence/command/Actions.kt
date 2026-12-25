package com.cadentelite.cadence.command

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.SystemClock
import com.cadentelite.cadence.MainActivity
import com.cadentelite.cadence.audio.EqPresets
import com.cadentelite.cadence.di.AppContainer
import com.cadentelite.cadence.modes.ListeningModes
import com.cadentelite.cadence.settings.Themes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** [route] is set for actions that only open a screen. */
data class CadenceAction(val id: String, val label: String, val group: String, val route: String? = null)

/**
 * Every user-triggerable action in Cadence. Gestures, Quick Settings tiles and action widgets
 * all dispatch through [run], so each entry listed here does the same real thing everywhere.
 */
object Actions {
    val screens = linkedMapOf(
        "home" to "Home", "search" to "Search", "library" to "Library", "settings" to "Settings",
        "player" to "Now Playing", "queue" to "Queue", "lyrics" to "Lyrics", "equalizer" to "Equalizer",
        "themes" to "Theme gallery", "widgets" to "Widget studio", "gestures" to "Gesture editor", "modes" to "Listening modes",
        "stats" to "Listening stats", "sources" to "Music sources", "ambient" to "Ambient display", "privacy" to "Privacy",
        "backup" to "Backup", "features" to "Feature Explorer", "account" to "Account", "tiles" to "Quick Settings tiles",
        "appearance" to "Appearance", "playback" to "Playback settings",
    )
    private val seekSteps = listOf(5, 10, 15, 30, 60)
    private val speeds = listOf(0.5f, 0.75f, 0.9f, 1f, 1.1f, 1.25f, 1.5f, 1.75f, 2f)
    private val sleeps = listOf(5, 10, 15, 30, 45, 60, 90)

    private fun slug(name: String) = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

    val all: List<CadenceAction> by lazy {
        buildList {
            fun add(id: String, label: String, group: String) = add(CadenceAction(id, label, group))
            add("none", "Do nothing", "General")
            add("play_pause", "Play or pause", "Playback")
            add("next", "Next track", "Playback")
            add("previous", "Previous track", "Playback")
            add("restart", "Restart track", "Playback")
            add("shuffle", "Toggle shuffle", "Playback")
            add("repeat", "Cycle repeat", "Playback")
            add("favorite", "Favorite current track", "Playback")
            add("play_favorites", "Play favorites", "Playback")
            add("shuffle_favorites", "Shuffle favorites", "Playback")
            add("play_recent", "Play recently played", "Playback")
            add("shuffle_library", "Shuffle whole library", "Playback")
            add("play_added", "Play newest additions", "Playback")
            add("clear_queue", "Clear queue", "Playback")
            add("share", "Share current track", "Playback")
            seekSteps.forEach { add("seek_back_$it", "Back $it seconds", "Seek") }
            seekSteps.forEach { add("seek_fwd_$it", "Forward $it seconds", "Seek") }
            add("volume_up", "Volume up", "Volume")
            add("volume_down", "Volume down", "Volume")
            add("volume_mute", "Mute or unmute", "Volume")
            speeds.forEach { add("speed_${(it * 100).toInt()}", "Speed ${it}x", "Speed") }
            sleeps.forEach { add("sleep_$it", "Sleep in $it minutes", "Sleep timer") }
            add("sleep_track", "Sleep after this track", "Sleep timer")
            add("sleep_off", "Cancel sleep timer", "Sleep timer")
            add("eq_toggle", "Toggle equalizer", "Audio")
            add("eq_cycle", "Next EQ preset", "Audio")
            EqPresets.builtIn.keys.forEach { add("eq_${slug(it)}", "EQ: $it", "Audio") }
            add("bass_toggle", "Toggle bass boost", "Audio")
            add("virtualizer_toggle", "Toggle virtualizer", "Audio")
            add("loudness_toggle", "Toggle loudness", "Audio")
            add("mono_toggle", "Toggle mono", "Audio")
            add("crossfade_toggle", "Toggle crossfade", "Audio")
            add("silence_toggle", "Toggle skip silence", "Audio")
            add("theme_next", "Next theme", "Theme")
            add("theme_previous", "Previous theme", "Theme")
            add("theme_random", "Surprise theme", "Theme")
            add("theme_pure_black", "Pure Black theme", "Theme")
            add("theme_pure_white", "Pure White theme", "Theme")
            add("theme_system", "Follow system theme", "Theme")
            ListeningModes.builtIn.forEach { add("mode_${it.id}", "${it.name} mode", "Listening mode") }
            add("mode_cycle", "Next listening mode", "Listening mode")
            add("mode_off", "Turn listening mode off", "Listening mode")
            add("back", "Go back", "Navigation")
            screens.forEach { (route, name) -> add(CadenceAction("open_$route", "Open $name", "Navigation", route)) }
        }
    }
    private val byId by lazy { all.associateBy { it.id } }
    fun get(id: String): CadenceAction = byId[id] ?: byId.getValue("none")

    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main) }

    fun openIntent(context: Context, route: String): Intent = Intent(context, MainActivity::class.java)
        .setData(android.net.Uri.parse("cadence-open://$route")).putExtra("open", route)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    /** Must be called on the main thread. [navigate] is null outside the app UI. */
    fun run(
        id: String,
        context: Context,
        app: AppContainer,
        navigate: ((String) -> Unit)? = null,
        back: (() -> Unit)? = null,
    ) {
        val action = get(id)
        val player = app.player
        val go: (String) -> Unit = navigate ?: { context.startActivity(openIntent(context, it)) }
        action.route?.let { go(it); return }
        fun settings(change: (com.cadentelite.cadence.settings.Settings) -> com.cadentelite.cadence.settings.Settings) = app.settings.update(change)
        fun profile(change: (com.cadentelite.cadence.settings.SoundProfile) -> com.cadentelite.cadence.settings.SoundProfile) = app.updateProfile(change)
        fun sleepIn(minutes: Int) {
            app.sleepAt.value = SystemClock.elapsedRealtime() + minutes * 60_000L
            app.message.value = "Playback will pause in $minutes minutes"
        }
        fun volume(direction: Int) = context.getSystemService(AudioManager::class.java)
            .adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        fun playList(shuffle: Boolean, load: suspend () -> List<com.cadentelite.cadence.domain.model.Track>) {
            scope.launch {
                val tracks = load()
                if (tracks.isEmpty()) app.message.value = "Nothing to play yet"
                else player.play(tracks, if (shuffle) tracks.indices.random() else 0, shuffle)
            }
        }
        fun theme(pick: (List<String>, Int) -> String) = settings { s ->
            val ids = Themes.all(s).map { it.id }
            Themes.apply(s, pick(ids, ids.indexOf(s.themeId).coerceAtLeast(0)), true)
        }
        fun mode(id: String) {
            settings { ListeningModes.activate(it, id) }
            val spec = ListeningModes.all(app.settings.value).firstOrNull { it.id == id } ?: return
            spec.sleepMinutes?.let(::sleepIn)
            if (spec.playback == "shuffle" && !player.state.value.shuffle && player.state.value.track != null) player.toggleShuffle()
            app.message.value = "${spec.name} mode on"
            spec.openRoute?.let { route -> navigate?.invoke(route) }
        }
        when {
            id.startsWith("seek_back_") -> player.seekBy(-id.substringAfterLast('_').toLong() * 1000)
            id.startsWith("seek_fwd_") -> player.seekBy(id.substringAfterLast('_').toLong() * 1000)
            id.startsWith("speed_") -> settings { it.copy(audio = it.audio.copy(speed = id.substringAfter('_').toInt() / 100f)) }
            id == "sleep_track" -> app.sleepAt.value = -1L
            id == "sleep_off" -> app.sleepAt.value = null
            id.startsWith("sleep_") -> sleepIn(id.substringAfter('_').toInt())
            id == "mode_off" -> settings(ListeningModes::clear)
            id == "mode_cycle" -> {
                val modes = ListeningModes.all(app.settings.value)
                mode(modes[(modes.indexOfFirst { it.id == app.settings.value.modeId } + 1) % modes.size].id)
            }
            id.startsWith("mode_") -> mode(id.substringAfter('_'))
            id == "theme_next" -> theme { ids, i -> ids[(i + 1) % ids.size] }
            id == "theme_previous" -> theme { ids, i -> ids[(i - 1 + ids.size) % ids.size] }
            id == "theme_random" -> theme { ids, _ -> ids.random() }
            id.startsWith("theme_") -> settings { Themes.apply(it, id.removePrefix("theme_"), true) }
            id == "eq_toggle" -> profile { it.copy(eqEnabled = !it.eqEnabled) }
            id == "eq_cycle" -> profile {
                val names = EqPresets.builtIn.keys.toList()
                val next = names[(names.indexOf(it.preset) + 1) % names.size]
                it.copy(eqEnabled = true, preset = next, bands = EqPresets.builtIn.getValue(next))
            }
            id.startsWith("eq_") -> EqPresets.builtIn.entries.firstOrNull { slug(it.key) == id.removePrefix("eq_") }?.let { (name, bands) ->
                profile { it.copy(eqEnabled = true, preset = name, bands = bands) }
            }
            else -> when (id) {
                "play_pause" -> player.toggle()
                "next" -> player.next()
                "previous" -> player.previous()
                "restart" -> player.seek(0)
                "shuffle" -> player.toggleShuffle()
                "repeat" -> player.cycleRepeat()
                "favorite" -> player.state.value.track?.let { track -> scope.launch(Dispatchers.IO) { app.music.toggleFavorite(track) } }
                "play_favorites" -> playList(false) { app.music.favorites.first() }
                "shuffle_favorites" -> playList(true) { app.music.favorites.first() }
                "play_recent" -> playList(false) { app.music.played.first().map { it.track } }
                "shuffle_library" -> playList(true) { app.libraryRepository.tracks.first() }
                "play_added" -> playList(false) { app.libraryRepository.tracks.first().sortedByDescending { it.dateAdded }.take(100) }
                "clear_queue" -> player.clear()
                "share" -> player.state.value.track?.let {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${it.title} — ${it.artist}")
                    context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                "volume_up" -> volume(AudioManager.ADJUST_RAISE)
                "volume_down" -> volume(AudioManager.ADJUST_LOWER)
                "volume_mute" -> volume(AudioManager.ADJUST_TOGGLE_MUTE)
                "bass_toggle" -> profile { it.copy(bassBoost = !it.bassBoost) }
                "virtualizer_toggle" -> profile { it.copy(virtualizer = !it.virtualizer) }
                "loudness_toggle" -> profile { it.copy(loudness = !it.loudness) }
                "mono_toggle" -> settings { it.copy(audio = it.audio.copy(mono = !it.audio.mono)) }
                "crossfade_toggle" -> settings { it.copy(audio = it.audio.copy(crossfade = !it.audio.crossfade)) }
                "silence_toggle" -> settings { it.copy(audio = it.audio.copy(skipSilence = !it.audio.skipSilence)) }
                "back" -> back?.invoke()
            }
        }
    }
}
