// FILE: app/src/main/kotlin/com/cadentelite/cadence/playback/engine/PlayerConnection.kt
// PURPOSE: Resolves playable track URIs before creating Media3 items while preserving queue management and qualified listening-history tracking.

package com.cadentelite.cadence.playback.engine

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import com.cadentelite.cadence.data.repository.ListeningHistoryRepository
import com.cadentelite.cadence.domain.model.PlayerUiState
import com.cadentelite.cadence.domain.model.QueueUiState
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.playback.resolver.PlaybackResolution
import com.cadentelite.cadence.playback.resolver.PlaybackResolver
import com.cadentelite.cadence.playback.service.CadencePlaybackService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.min

class PlayerConnection(
    context: Context,
    private val dispatchers: DispatcherProvider,
    private val listeningHistoryRepository: ListeningHistoryRepository,
    private val playbackResolver: PlaybackResolver
) {
    private val appContext = context.applicationContext

    private val trackingScope = CoroutineScope(
        SupervisorJob() + dispatchers.io
    )

    private val resolutionScope = CoroutineScope(
        SupervisorJob() + dispatchers.io
    )

    private var resolutionJob: Job? = null

    private val trackingEvents =
        Channel<suspend () -> Unit>(Channel.UNLIMITED)

    private var controller: MediaController? = null

    private var trackCatalog: Map<String, Track> = emptyMap()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state

    private val _queueState = MutableStateFlow(QueueUiState())
    val queueState: StateFlow<QueueUiState> = _queueState

    private data class PlaybackSession(
        val trackId: Long,
        val startedAt: Long,
        var listenedMs: Long = 0L,
        var qualified: Boolean = false,
        var lastPositionMs: Long = 0L,
        var lastSampleElapsedMs: Long = 0L
    )

    private var playbackSession: PlaybackSession? = null

    private val listener = object : Player.Listener {
        override fun onEvents(
            player: Player,
            events: Player.Events
        ) {
            syncState(player)
        }

        override fun onMediaItemTransition(
            mediaItem: MediaItem?,
            reason: Int
        ) {
            controller?.let { player ->
                findCurrentTrack(player)?.let { track ->
                    startNewSession(track, player)
                }
            }
        }
    }

    init {
        trackingScope.launch {
            for (event in trackingEvents) {
                try {
                    event()
                } catch (_: Exception) {
                    // A failed database write must not stop
                    // subsequent listening-history events.
                }
            }
        }

        val token = SessionToken(
            appContext,
            ComponentName(
                appContext,
                CadencePlaybackService::class.java
            )
        )

        val future = MediaController.Builder(
            appContext,
            token
        ).buildAsync()

        future.addListener(
            {
                runCatching {
                    controller = future.get().also {
                        it.addListener(listener)
                    }

                    controller?.let {
                        syncState(it)
                    }
                }
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    private fun trackForMediaItem(
        mediaItem: MediaItem?
    ): Track? {
        val mediaId = mediaItem?.mediaId
            ?.takeIf { it.isNotBlank() }
            ?: return null

        return trackCatalog[mediaId]
    }

    private fun findCurrentTrack(player: Player): Track? {
        return trackForMediaItem(player.currentMediaItem)
    }

    private fun syncQueueState(player: Player) {
        val timelineTracks = buildList {
            for (index in 0 until player.mediaItemCount) {
                val mediaItem = player.getMediaItemAt(index)
                val track = trackForMediaItem(mediaItem)

                if (track != null) {
                    add(track)
                }
            }
        }

        val currentMediaId = player.currentMediaItem?.mediaId

        val currentIndex = if (currentMediaId.isNullOrBlank()) {
            -1
        } else {
            timelineTracks.indexOfFirst {
                it.mediaId == currentMediaId
            }
        }

        _queueState.value = QueueUiState(
            tracks = timelineTracks,
            currentIndex = currentIndex
        )
    }

    private fun syncState(player: Player) {
        syncQueueState(player)

        val track = findCurrentTrack(player)

        if (track == null) {
            playbackSession = null
        } else {
            ensureSession(track, player)
        }

        _state.value = PlayerUiState(
            currentTrack = track,
            isPlaying = player.isPlaying,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration
                .takeIf { it > 0L }
                ?: track?.durationMs
                ?: 0L,
            shuffleEnabled = player.shuffleModeEnabled,
            repeatMode = player.repeatMode
        )
    }

    private fun ensureSession(
        track: Track,
        player: Player
    ) {
        if (playbackSession?.trackId == track.id) {
            return
        }

        startNewSession(track, player)
    }

    private fun startNewSession(
        track: Track,
        player: Player
    ) {
        playbackSession = PlaybackSession(
            trackId = track.id,
            startedAt = System.currentTimeMillis(),
            lastPositionMs = player.currentPosition.coerceAtLeast(0L),
            lastSampleElapsedMs = SystemClock.elapsedRealtime()
        )
    }

    private fun qualificationThreshold(
        durationMs: Long
    ): Long {
        return if (
            durationMs > 0L &&
            durationMs < SHORT_TRACK_LIMIT_MS
        ) {
            (durationMs + 1L) / 2L
        } else {
            MINIMUM_PLAY_TIME_MS
        }
    }

    private fun samplePlayback(
        player: Player,
        track: Track
    ) {
        // Listening-history rows reference local Room tracks through a foreign key.
        // Online source tracks are not stored in that table, so only local playback
        // participates in the existing qualified-play statistics.
        if (track.source != TrackSourceIds.LOCAL) return

        ensureSession(track, player)

        val session = playbackSession ?: return

        val nowElapsed = SystemClock.elapsedRealtime()
        val currentPosition =
            player.currentPosition.coerceAtLeast(0L)

        if (!player.isPlaying) {
            session.lastPositionMs = currentPosition
            session.lastSampleElapsedMs = nowElapsed
            return
        }

        val elapsedMs = (
            nowElapsed - session.lastSampleElapsedMs
        ).coerceAtLeast(0L)

        val positionDelta =
            currentPosition - session.lastPositionMs

        session.lastPositionMs = currentPosition
        session.lastSampleElapsedMs = nowElapsed

        if (elapsedMs <= 0L || positionDelta <= 0L) {
            return
        }

        val listenedDelta = min(
            positionDelta,
            elapsedMs
        )

        if (listenedDelta <= 0L) {
            return
        }

        session.listenedMs += listenedDelta

        if (!session.qualified) {
            val threshold = qualificationThreshold(
                track.durationMs
            )

            if (session.listenedMs >= threshold) {
                session.qualified = true

                val trackId = session.trackId
                val startedAt = session.startedAt
                val qualifiedListeningMs = session.listenedMs

                trackingEvents.trySend {
                    listeningHistoryRepository.recordTrackPlay(
                        trackId = trackId,
                        listeningMs = qualifiedListeningMs,
                        playedAt = startedAt
                    )
                }
            }
        } else {
            val trackId = session.trackId

            trackingEvents.trySend {
                listeningHistoryRepository.addListeningTime(
                    trackId = trackId,
                    listeningMs = listenedDelta
                )
            }
        }
    }

    fun playQueue(
        tracks: List<Track>,
        startIndex: Int
    ) {
        replaceQueue(
            tracks = tracks,
            startIndex = startIndex,
            playWhenReady = true
        )
    }

    fun replaceQueue(
        tracks: List<Track>,
        startIndex: Int = 0,
        playWhenReady: Boolean = true
    ) {
        if (tracks.isEmpty()) {
            resolutionJob?.cancel()
            clearQueue()
            return
        }

        val validIndex = startIndex.coerceIn(
            0,
            tracks.lastIndex
        )

        resolutionJob?.cancel()

        resolutionJob = resolutionScope.launch {
            val resolvedTracks = tracks.mapNotNull { track ->
                try {
                    when (val resolution = playbackResolver.resolve(track)) {
                        is PlaybackResolution.Resolved -> {
                            track to resolution.uri
                        }

                        is PlaybackResolution.Unavailable -> {
                            null
                        }
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: Exception) {
                    null
                }
            }

            withContext(dispatchers.main) {
                val ctrl = controller ?: return@withContext

                if (resolvedTracks.isEmpty()) {
                    clearQueue()
                    return@withContext
                }

                val targetTrack = tracks[validIndex]

                val resolvedStartIndex = resolvedTracks.indexOfFirst {
                    it.first.mediaId == targetTrack.mediaId
                }.let { index ->
                    if (index >= 0) index else 0
                }

                trackCatalog = resolvedTracks.associate { (track, _) ->
                    track.mediaId to track
                }

                val mediaItems = resolvedTracks.map { (track, resolvedUri) ->
                    track.toMediaItem(resolvedUri)
                }

                ctrl.setMediaItems(
                    mediaItems,
                    resolvedStartIndex,
                    0L
                )

                ctrl.prepare()

                if (playWhenReady) {
                    ctrl.play()
                } else {
                    ctrl.pause()
                }

                syncState(ctrl)
            }
        }
    }

    fun removeQueueItem(trackId: Long) {
        val ctrl = controller ?: return

        val mediaId = trackCatalog.values
            .firstOrNull { it.id == trackId }
            ?.mediaId
            ?: trackId.toString()

        val timelineIndex = (0 until ctrl.mediaItemCount)
            .firstOrNull { index ->
                ctrl.getMediaItemAt(index).mediaId == mediaId
            }
            ?: return

        ctrl.removeMediaItem(timelineIndex)
        syncState(ctrl)
    }

    fun reorderQueueItem(
        fromIndex: Int,
        toIndex: Int
    ) {
        val ctrl = controller ?: return

        if (
            fromIndex !in 0 until ctrl.mediaItemCount ||
            toIndex !in 0 until ctrl.mediaItemCount ||
            fromIndex == toIndex
        ) {
            return
        }

        val movingMediaId =
            ctrl.getMediaItemAt(fromIndex).mediaId

        val destinationMediaId =
            ctrl.getMediaItemAt(toIndex).mediaId

        if (
            movingMediaId.isBlank() ||
            destinationMediaId.isBlank()
        ) {
            return
        }

        ctrl.moveMediaItem(fromIndex, toIndex)
        syncState(ctrl)
    }

    fun clearQueue() {
        resolutionJob?.cancel()

        val ctrl = controller ?: return

        ctrl.clearMediaItems()
        trackCatalog = emptyMap()
        playbackSession = null

        syncState(ctrl)
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return

        if (ctrl.isPlaying) {
            ctrl.pause()
        } else {
            ctrl.play()
        }
    }

    fun skipNext() {
        controller?.seekToNextMediaItem()
    }

    fun skipPrevious() {
        val ctrl = controller ?: return

        if (
            ctrl.currentMediaItemIndex == 0 &&
            ctrl.currentPosition > 0L
        ) {
            val track = findCurrentTrack(ctrl) ?: return

            startNewSession(track, ctrl)
            ctrl.seekTo(0L)
        } else {
            ctrl.seekToPreviousMediaItem()
        }
    }

    fun seekToQueueIndex(index: Int) {
        val ctrl = controller ?: return

        if (index !in 0 until ctrl.mediaItemCount) {
            return
        }

        ctrl.seekTo(index, 0L)
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
    }

    fun toggleShuffle() {
        val ctrl = controller ?: return
        ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val ctrl = controller ?: return

        ctrl.repeatMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun refreshPosition() {
        val ctrl = controller ?: return

        val track = findCurrentTrack(ctrl)

        if (track != null) {
            samplePlayback(ctrl, track)
        }

        syncQueueState(ctrl)

        val current = _state.value

        _state.value = current.copy(
            currentTrack = track,
            positionMs = ctrl.currentPosition.coerceAtLeast(0L),
            isPlaying = ctrl.isPlaying,
            durationMs = ctrl.duration
                .takeIf { it > 0L }
                ?: track?.durationMs
                ?: current.durationMs,
            shuffleEnabled = ctrl.shuffleModeEnabled,
            repeatMode = ctrl.repeatMode
        )
    }

    private fun Track.toMediaItem(
        resolvedUri: String
    ): MediaItem {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)

        if (!artworkUri.isNullOrBlank()) {
            metaBuilder.setArtworkUri(
                Uri.parse(artworkUri)
            )
        }

        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setUri(resolvedUri)
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    companion object {
        private const val MINIMUM_PLAY_TIME_MS = 30_000L
        private const val SHORT_TRACK_LIMIT_MS = 60_000L
    }
}
