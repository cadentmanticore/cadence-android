package com.cadentelite.cadence.playback

import android.content.ComponentName
import android.content.Context
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.cadentelite.cadence.domain.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NowPlaying(
    val track: Track? = null,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: Int = 0,
    val queue: List<Track> = emptyList(),
    val index: Int = -1,
)

/** UI-side handle to the playback session. Commands issued before connection are replayed once ready. */
@OptIn(UnstableApi::class)
class PlayerConnection(context: Context) {
    private val app = context.applicationContext
    private var controller: MediaController? = null
    private var pending = mutableListOf<(MediaController) -> Unit>()
    private var connecting = false
    private val mutable = MutableStateFlow(NowPlaying())
    val state: StateFlow<NowPlaying> = mutable

    fun connect() {
        if (controller != null || connecting) return
        connecting = true
        val token = SessionToken(app, ComponentName(app, CadencePlaybackService::class.java))
        val future = MediaController.Builder(app, token)
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    this@PlayerConnection.controller = null
                }
            })
            .buildAsync()
        future.addListener(
            {
                connecting = false
                runCatching { future.get() }.onSuccess { c ->
                    controller = c
                    c.addListener(object : Player.Listener {
                        override fun onEvents(player: Player, events: Player.Events) = sync(player)
                    })
                    sync(c)
                    pending.forEach { it(c) }
                    pending.clear()
                }
            },
            ContextCompat.getMainExecutor(app),
        )
    }

    private fun sync(player: Player) {
        val queue = (0 until player.mediaItemCount).mapNotNull { player.getMediaItemAt(it).toTrack() }
        val track = player.currentMediaItem?.toTrack()
        mutable.value = NowPlaying(
            track = track,
            isPlaying = player.isPlaying,
            durationMs = player.duration.takeIf { it > 0 } ?: track?.durationMs ?: 0,
            shuffle = player.shuffleModeEnabled,
            repeat = player.repeatMode,
            queue = queue,
            index = player.currentMediaItemIndex,
        )
    }

    private fun run(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else {
            pending.add(block)
            connect()
        }
    }

    val position: Long get() = controller?.currentPosition?.coerceAtLeast(0) ?: 0

    fun play(tracks: List<Track>, index: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        // Very large libraries are windowed to keep the session transaction within Binder limits.
        val from = (index - 100).coerceAtLeast(0)
        val window = tracks.subList(from, (from + 400).coerceAtMost(tracks.size))
        val items = window.map { it.toMediaItem() }
        run {
            it.shuffleModeEnabled = shuffle
            it.setMediaItems(items, (index - from).coerceIn(0, items.lastIndex), 0)
            it.prepare()
            it.play()
        }
    }

    fun toggle() = run {
        if (it.isPlaying) it.pause() else {
            if (it.playbackState == Player.STATE_IDLE) it.prepare()
            if (it.playbackState == Player.STATE_ENDED) it.seekTo(0)
            it.play()
        }
    }

    fun pause() = run { it.pause() }
    fun next() = run { it.seekToNext() }
    fun previous() = run { it.seekToPrevious() }
    fun seek(ms: Long) = run { it.seekTo(ms) }
    fun seekBy(ms: Long) = run { it.seekTo((it.currentPosition + ms).coerceAtLeast(0)) }
    fun toggleShuffle() = run { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = run { it.repeatMode = (it.repeatMode + 1) % 3 }
    fun jump(index: Int) = run { it.seekTo(index, 0); it.play() }
    fun remove(index: Int) = run { it.removeMediaItem(index) }
    fun move(from: Int, to: Int) = run { if (to in 0 until it.mediaItemCount) it.moveMediaItem(from, to) }
    fun clear() = run { it.clearMediaItems() }

    fun playNext(track: Track) = run {
        it.addMediaItem(if (it.mediaItemCount == 0) 0 else it.currentMediaItemIndex + 1, track.toMediaItem())
        if (it.mediaItemCount == 1) { it.prepare(); it.play() }
    }

    fun enqueue(track: Track) = run {
        it.addMediaItem(track.toMediaItem())
        if (it.mediaItemCount == 1) { it.prepare(); it.play() }
    }
}
