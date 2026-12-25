package com.cadentelite.cadence.social

import android.os.SystemClock
import com.cadentelite.cadence.cloud.CloudClient
import com.cadentelite.cadence.di.AppContainer
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RoomState(
    val code: String? = null,
    val view: RoomView? = null,
    val events: List<RoomEvent> = emptyList(),
    val follow: Boolean = true,
    val notice: String = "",
    val busy: Boolean = false,
)

/**
 * The single active room. Polls every two seconds while joined and lives as long as the app process,
 * so it continues in the background while the playback service keeps the process alive.
 */
class ResonanceSession(private val app: AppContainer) {
    private val api = ResonanceApi(
        base = {
            val url = app.settings.value.cloudUrl.trimEnd('/')
            if (!CloudClient.isAllowedUrl(url)) throw RoomError(0, "Set your server address in Account & Sync, starting with https://")
            url
        },
        token = { app.secrets.get("cloud_token") },
        http = app.http,
    )
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutable = MutableStateFlow(RoomState())
    val state: StateFlow<RoomState> = mutable
    private var poll: Job? = null

    fun create(room: String, displayName: String) = enter { api.create(room, displayName) }
    fun join(code: String, displayName: String) = enter { api.join(code.trim(), displayName) }

    private fun enter(request: () -> String) {
        if (mutable.value.busy) return
        mutable.value = RoomState(busy = true)
        scope.launch {
            try {
                val code = withContext(Dispatchers.IO) { request() }
                mutable.value = RoomState(code = code)
                start(code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutable.value = RoomState(notice = e.message ?: "Could not reach the server")
            }
        }
    }

    fun setFollow(follow: Boolean) { mutable.value = mutable.value.copy(follow = follow, notice = "") }

    /** Sends one room action; failures are shown, never swallowed. */
    fun send(action: ResonanceApi.(String) -> Unit) {
        val code = mutable.value.code ?: return
        scope.launch {
            try {
                withContext(Dispatchers.IO) { api.action(code) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                app.message.value = e.message ?: "Could not reach the server"
            }
        }
    }

    fun leave() {
        val code = mutable.value.code
        poll?.cancel()
        mutable.value = RoomState()
        if (code != null) scope.launch(Dispatchers.IO) { runCatching { api.leave(code) } }
    }

    private fun observe(): LocalPlayback? {
        val now = app.player.state.value
        val track = now.track ?: return null
        return LocalPlayback(track.title, track.artist, app.player.position, now.durationMs, now.isPlaying, SystemClock.elapsedRealtime())
    }

    private fun start(code: String) {
        poll?.cancel()
        app.player.connect()
        poll = scope.launch {
            var before: LocalPlayback? = null
            var lastEvent = 0
            var settleUntil = 0L
            var published = false
            // The room state this device already knows about, so controllers only follow other people's changes.
            var seenAt = 0L
            var adoptNext = false
            while (true) {
                try {
                    val sent = SystemClock.elapsedRealtime()
                    var view = withContext(Dispatchers.IO) { api.state(code, lastEvent) }
                    val roundTrip = SystemClock.elapsedRealtime() - sent
                    lastEvent = view.events.lastOrNull()?.id ?: lastEvent
                    var notice = ""
                    if (adoptNext) {
                        seenAt = view.playbackAt
                        adoptNext = false
                    }

                    val local = observe()
                    val settled = SystemClock.elapsedRealtime() >= settleUntil
                    val changed = local != null && settled && view.canControl &&
                        (Sync.userChanged(before, local, view.isHost) || (view.isHost && !published && view.playback == null))
                    if (changed && local != null) {
                        val playback = RoomPlayback(local.title, local.artist, "", local.durationMs, local.positionMs, local.playing)
                        withContext(Dispatchers.IO) { api.publish(code, playback) }
                        published = true
                        adoptNext = true
                        view = view.copy(playback = playback, playbackAt = view.serverNow)
                    } else if (mutable.value.follow && settled && (!view.canControl || view.playbackAt != seenAt)) {
                        seenAt = view.playbackAt
                        val (changedPlayer, text) = follow(view, roundTrip)
                        notice = text
                        // Give the player time to apply the change so it is not mistaken for the user's.
                        if (changedPlayer) settleUntil = SystemClock.elapsedRealtime() + 2_500
                    }
                    before = if (SystemClock.elapsedRealtime() >= settleUntil) observe() else null

                    mutable.value = mutable.value.copy(view = view, events = (mutable.value.events + view.events).takeLast(100), notice = notice)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: RoomError) {
                    if (e.status in listOf(401, 403, 404)) {
                        mutable.value = RoomState(notice = e.message.orEmpty())
                        return@launch
                    }
                    mutable.value = mutable.value.copy(notice = "${e.message} Retrying…")
                } catch (e: Exception) {
                    mutable.value = mutable.value.copy(notice = "Connection lost. Retrying…")
                }
                delay(2_000)
            }
        }
    }

    /** Brings the local player in line with the room. Returns whether it touched the player, and a notice. */
    private suspend fun follow(view: RoomView, roundTrip: Long): Pair<Boolean, String> {
        val room = view.playback ?: return false to ""
        val now = app.player.state.value
        val current = now.track
        if (current != null && matchTrack(listOf(current), room.title, room.artist) != null) {
            var touched = false
            val expected = Sync.expectedPosition(view, roundTrip)
            if (abs(app.player.position - expected) > Sync.DRIFT_MS && (room.playing || now.isPlaying != room.playing)) {
                app.player.seek(expected)
                touched = true
            }
            if (now.isPlaying != room.playing) {
                app.player.toggle()
                touched = true
            }
            return touched to ""
        }
        if (!room.playing) return false to ""
        val mine = app.libraryRepository.tracks.first() + app.music.favorites.first() + app.music.played.first().map { it.track }
        val match = matchTrack(mine, room.title, room.artist)
            ?: return false to "“${room.title}” is not in your library, so this device cannot play it."
        app.player.play(listOf(match))
        app.player.seek(Sync.expectedPosition(view, roundTrip))
        return true to ""
    }
}
