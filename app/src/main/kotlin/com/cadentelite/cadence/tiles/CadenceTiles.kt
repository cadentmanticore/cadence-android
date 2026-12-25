package com.cadentelite.cadence.tiles

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.cadentelite.cadence.CadenceApp
import com.cadentelite.cadence.R
import com.cadentelite.cadence.command.Actions
import com.cadentelite.cadence.modes.ListeningModes
import com.cadentelite.cadence.playback.NowPlaying
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

enum class TileKind(val label: String, val action: String, val icon: Int, val description: String, val service: Class<out CadenceTile>) {
    NOW_PLAYING("Now Playing", "open_player", R.drawable.ic_stat_cadence, "Shows the track and opens the player.", NowPlayingTile::class.java),
    PLAY_PAUSE("Play / Pause", "play_pause", R.drawable.ic_play, "Starts or pauses playback.", PlayPauseTile::class.java),
    NEXT("Next track", "next", R.drawable.ic_next, "Skips forward.", NextTile::class.java),
    PREVIOUS("Previous track", "previous", R.drawable.ic_previous, "Skips back.", PreviousTile::class.java),
    SHUFFLE("Shuffle", "shuffle", R.drawable.ic_shuffle, "Lit while shuffle is on.", ShuffleTile::class.java),
    REPEAT("Repeat", "repeat", R.drawable.ic_repeat, "Cycles off, one, all.", RepeatTile::class.java),
    FAVORITE("Favorite", "favorite", R.drawable.ic_favorite, "Adds or removes the current track.", FavoriteTile::class.java),
    QUEUE("Queue", "open_queue", R.drawable.ic_stat_cadence, "Opens the queue.", QueueTile::class.java),
    LYRICS("Lyrics", "open_lyrics", R.drawable.ic_stat_cadence, "Opens lyrics.", LyricsTile::class.java),
    SLEEP("Sleep timer", "sleep_30", R.drawable.ic_pause, "Starts a 30 minute timer, or cancels it.", SleepTile::class.java),
    MODE("Listening mode", "mode_cycle", R.drawable.ic_refresh, "Steps through listening modes.", ModeTile::class.java),
    PROFILE("Audio profile", "eq_cycle", R.drawable.ic_equalizer, "Steps through equalizer presets.", ProfileTile::class.java),
    OPEN("Open Cadence", "open_home", R.drawable.ic_stat_cadence, "Opens the app.", OpenTile::class.java),
}

abstract class CadenceTile(private val kind: TileKind) : TileService() {
    private val container get() = (application as CadenceApp).container
    private var scope: CoroutineScope? = null
    private var watching: Job? = null

    override fun onStartListening() {
        container.player.connect()
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main).also { scope = it }
        watching = s.launch { container.player.state.collectLatest(::render) }
    }

    override fun onStopListening() {
        scope?.cancel()
        scope = null
    }

    private suspend fun render(now: NowPlaying) {
        val tile = qsTile ?: return
        var label = kind.label
        var detail: String? = null
        var active = false
        when (kind) {
            TileKind.NOW_PLAYING -> { label = now.track?.title ?: "Nothing playing"; detail = now.track?.artist; active = now.isPlaying }
            TileKind.PLAY_PAUSE -> { label = if (now.isPlaying) "Pause" else "Play"; active = now.isPlaying }
            TileKind.SHUFFLE -> active = now.shuffle
            TileKind.REPEAT -> { detail = listOf("Off", "One", "All")[now.repeat]; active = now.repeat != 0 }
            TileKind.SLEEP -> { active = container.sleepAt.value != null; detail = if (active) "Running" else "30 min" }
            TileKind.MODE -> {
                val s = container.settings.value
                val mode = ListeningModes.all(s).firstOrNull { it.id == s.modeId }
                detail = mode?.name ?: "Off"; active = mode != null
            }
            TileKind.PROFILE -> {
                val p = container.profileFor(container.settings.value, container.output.value)
                detail = if (p.eqEnabled) p.preset else "EQ off"; active = p.eqEnabled
            }
            TileKind.FAVORITE -> Unit
            else -> Unit
        }
        tile.label = if (Build.VERSION.SDK_INT < 29 && detail != null) "$label: $detail" else label
        if (Build.VERSION.SDK_INT >= 29) tile.subtitle = detail
        tile.icon = Icon.createWithResource(this, if (kind == TileKind.PLAY_PAUSE && now.isPlaying) R.drawable.ic_pause else kind.icon)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
        val track = now.track
        if (kind == TileKind.FAVORITE && track != null) {
            container.music.isFavorite(track).collect { favorite ->
                tile.state = if (favorite) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                tile.updateTile()
            }
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        val route = Actions.get(kind.action).route
        if (route != null) {
            val intent = Actions.openIntent(this, route)
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, kind.ordinal, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
            return
        }
        val action = if (kind == TileKind.SLEEP && container.sleepAt.value != null) "sleep_off" else kind.action
        Actions.run(action, this, container)
        scope?.launch {
            kotlinx.coroutines.delay(300)
            watching?.cancel()
            watching = launch { container.player.state.collectLatest(::render) }
        }
    }
}

class NowPlayingTile : CadenceTile(TileKind.NOW_PLAYING)
class PlayPauseTile : CadenceTile(TileKind.PLAY_PAUSE)
class NextTile : CadenceTile(TileKind.NEXT)
class PreviousTile : CadenceTile(TileKind.PREVIOUS)
class ShuffleTile : CadenceTile(TileKind.SHUFFLE)
class RepeatTile : CadenceTile(TileKind.REPEAT)
class FavoriteTile : CadenceTile(TileKind.FAVORITE)
class QueueTile : CadenceTile(TileKind.QUEUE)
class LyricsTile : CadenceTile(TileKind.LYRICS)
class SleepTile : CadenceTile(TileKind.SLEEP)
class ModeTile : CadenceTile(TileKind.MODE)
class ProfileTile : CadenceTile(TileKind.PROFILE)
class OpenTile : CadenceTile(TileKind.OPEN)
