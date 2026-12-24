package com.cadentelite.cadence.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.cadentelite.cadence.CadenceApp
import com.cadentelite.cadence.MainActivity
import com.cadentelite.cadence.R
import com.cadentelite.cadence.artwork.GeneratedArt
import com.cadentelite.cadence.audio.CadenceAudioProcessor
import com.cadentelite.cadence.audio.DspConfig
import com.cadentelite.cadence.audio.parseReplayGain
import com.cadentelite.cadence.di.AppContainer
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.persistentId
import com.cadentelite.cadence.playback.resolver.PlaybackResolution
import com.cadentelite.cadence.settings.CadenceJson
import com.cadentelite.cadence.settings.ReplayGainMode
import com.cadentelite.cadence.settings.Settings
import com.cadentelite.cadence.lyrics.LyricLine
import com.cadentelite.cadence.lyrics.Lrc
import com.cadentelite.cadence.widgets.Snapshot
import com.cadentelite.cadence.widgets.WidgetKind
import com.cadentelite.cadence.widgets.Widgets
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
data class SavedQueue(val tracks: List<Track> = emptyList(), val index: Int = 0, val positionMs: Long = 0, val shuffle: Boolean = false, val repeat: Int = 0)

fun savedQueueFile(context: Context) = File(context.filesDir, "queue.json")

fun readSavedQueue(context: Context): SavedQueue =
    runCatching { CadenceJson.decodeFromString<SavedQueue>(savedQueueFile(context).readText()) }.getOrDefault(SavedQueue())

@UnstableApi
class CadencePlaybackService : MediaLibraryService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var container: AppContainer
    private lateinit var player: ExoPlayer
    private lateinit var tree: LibraryTree
    private var session: MediaLibrarySession? = null
    private val processor = CadenceAudioProcessor()

    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var replayGainDb = 0f

    private var fadeJob: Job? = null
    private var fadeTail: ExoPlayer? = null

    private var listeningId: String? = null
    private var listenedMs = 0L
    private var recorded = false
    private var startedAt = 0L
    private var errorsInARow = 0

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = updateOutput()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = updateOutput()
    }

    override fun onCreate() {
        super.onCreate()
        container = (application as CadenceApp).container
        tree = LibraryTree(container)
        player = buildPlayer(processor, container.settings.value)
        player.addListener(listener)

        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).putExtra("open", "player"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaLibrarySession.Builder(this, player, callback)
            .setSessionActivity(open)
            .setBitmapLoader(CacheBitmapLoader(artworkLoader))
            .build()

        val provider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId("cadence_playback")
            .setChannelName(R.string.playback_channel)
            .build()
        provider.setSmallIcon(R.drawable.ic_stat_cadence)
        setMediaNotificationProvider(provider)

        getSystemService(AudioManager::class.java).registerAudioDeviceCallback(deviceCallback, null)
        restoreQueue()
        scope.launch { combine(container.settings.flow, container.output) { s, o -> s to o }.collect { applySettings(it.first, it.second) } }
        scope.launch { tick() }
        updateOutput()
    }

    private fun buildPlayer(dsp: CadenceAudioProcessor, settings: Settings): ExoPlayer {
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
                DefaultAudioSink.Builder(context).setAudioProcessors(arrayOf(dsp)).build()
        }
        val data = ResolvingDataSource.Factory(DefaultDataSource.Factory(this)) { spec ->
            if (spec.uri.scheme != "cadence") return@Factory spec
            val track = TrackRegistry.get(spec.uri.lastPathSegment.orEmpty()) ?: throw IOException("Unknown track")
            // Runs on ExoPlayer's loader thread, where blocking is expected.
            when (val result = runBlocking { container.resolver.resolve(track) }) {
                is PlaybackResolution.Resolved -> spec.withUri(Uri.parse(result.uri))
                is PlaybackResolution.Unavailable -> throw IOException(result.reason)
            }
        }
        return ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(data))
            .setAudioAttributes(musicAttributes, settings.audio.handleFocus)
            .setHandleAudioBecomingNoisy(settings.audio.pauseOnUnplug)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
    }

    private val musicAttributes = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()

    private fun dspConfig(settings: Settings, output: String): DspConfig {
        val p = container.profileFor(settings, output)
        return DspConfig(
            bands = if (p.eqEnabled) p.bands else emptyList(),
            parametric = if (p.eqEnabled) p.parametric else emptyList(),
            bassDb = if (p.bassBoost) p.bassDb else 0f,
            gainDb = (if (p.eqEnabled) p.preampDb else 0f) + replayGainDb,
            balance = settings.audio.balance,
            mono = settings.audio.mono,
        )
    }

    private fun applySettings(settings: Settings, output: String) {
        processor.apply(dspConfig(settings, output))
        val audio = settings.audio
        val profile = container.profileFor(settings, output)
        player.playbackParameters = PlaybackParameters(audio.speed, audio.pitch)
        player.skipSilenceEnabled = audio.skipSilence
        player.setAudioAttributes(musicAttributes, audio.handleFocus)
        player.setHandleAudioBecomingNoisy(audio.pauseOnUnplug)
        applyEffects(profile.virtualizer, profile.virtualizerStrength, profile.loudness, profile.loudnessDb)
        updateButtons()
    }

    /** Platform effects; some devices do not provide them, which the Audio screen reports. */
    private fun applyEffects(wantVirtualizer: Boolean, strength: Int, wantLoudness: Boolean, loudnessDb: Float) {
        val id = player.audioSessionId
        if (id == C.AUDIO_SESSION_ID_UNSET) return
        runCatching {
            if (wantVirtualizer) {
                val effect = virtualizer ?: Virtualizer(0, id).also { virtualizer = it }
                if (effect.strengthSupported) effect.setStrength(strength.toShort())
                effect.enabled = true
            } else {
                virtualizer?.enabled = false
            }
        }
        runCatching {
            if (wantLoudness) {
                val effect = loudness ?: LoudnessEnhancer(id).also { loudness = it }
                effect.setTargetGain((loudnessDb * 100).toInt())
                effect.enabled = true
            } else {
                loudness?.enabled = false
            }
        }
    }

    private fun releaseEffects() {
        runCatching { virtualizer?.release() }
        runCatching { loudness?.release() }
        virtualizer = null
        loudness = null
    }

    private fun updateOutput() {
        val devices = getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val types = devices.map { it.type }.toSet()
        container.output.value = when {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP in types -> "Bluetooth"
            AudioDeviceInfo.TYPE_USB_DEVICE in types || AudioDeviceInfo.TYPE_USB_HEADSET in types -> "USB"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES in types || AudioDeviceInfo.TYPE_WIRED_HEADSET in types -> "Wired"
            else -> "Speaker"
        }
    }

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            replayGainDb = 0f
            processor.apply(dspConfig(container.settings.value, container.output.value))
            listeningId = null
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && container.sleepAt.value == -1L) {
                player.pause()
                container.sleepAt.value = null
            }
            saveQueue()
            updateButtons()
            publish()
        }

        override fun onTracksChanged(tracks: Tracks) {
            val mode = container.settings.value.audio.replayGain
            replayGainDb = if (mode == ReplayGainMode.OFF) 0f else readReplayGain(tracks, mode)
            processor.apply(dspConfig(container.settings.value, container.output.value))
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                if (!player.playWhenReady) stopFade()
                saveQueue()
            }
            publish()
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            releaseEffects()
            applySettings(container.settings.value, container.output.value)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) errorsInARow = 0
        }

        override fun onPlayerError(error: PlaybackException) {
            container.message.value = "Couldn't play this track: ${error.cause?.message ?: error.errorCodeName}"
            if (player.hasNextMediaItem() && ++errorsInARow <= 3) {
                player.seekToNextMediaItem()
                player.prepare()
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = updateButtons()
        override fun onRepeatModeChanged(repeatMode: Int) = updateButtons()
    }

    private fun readReplayGain(tracks: Tracks, mode: ReplayGainMode): Float {
        val values = HashMap<String, Float>()
        for (group in tracks.groups) {
            for (i in 0 until group.length) {
                val metadata = group.getTrackFormat(i).metadata ?: continue
                for (j in 0 until metadata.length()) {
                    val (key, value) = when (val entry = metadata.get(j)) {
                        is TextInformationFrame -> (entry.description ?: "") to entry.values.firstOrNull().orEmpty()
                        is VorbisComment -> entry.key to entry.value
                        else -> continue
                    }
                    parseReplayGain(value)?.let { values[key.uppercase()] = it }
                }
            }
        }
        val track = values["REPLAYGAIN_TRACK_GAIN"]
        val album = values["REPLAYGAIN_ALBUM_GAIN"]
        return (if (mode == ReplayGainMode.ALBUM) album ?: track else track ?: album) ?: 0f
    }

    private suspend fun tick() {
        var saveCounter = 0
        var last = SystemClock.elapsedRealtime()
        while (scope.isActive) {
            delay(if (player.isPlaying) 500 else 1000)
            val now = SystemClock.elapsedRealtime()
            val elapsed = (now - last).coerceAtMost(1500)
            last = now
            val sleep = container.sleepAt.value
            if (sleep != null && sleep > 0 && now >= sleep) {
                stopFade()
                player.pause()
                container.sleepAt.value = null
            }
            if (!player.isPlaying) continue
            recordListening(elapsed)
            updateLyricsWidget()
            maybeCrossfade()
            if (++saveCounter % 20 == 0) saveQueue()
        }
    }

    private fun recordListening(elapsed: Long) {
        if (!container.settings.value.privacy.keepHistory) return
        val item = player.currentMediaItem ?: return
        val track = item.toTrack() ?: return
        if (listeningId != item.mediaId) {
            listeningId = item.mediaId
            listenedMs = 0
            recorded = false
            startedAt = System.currentTimeMillis()
        }
        listenedMs += elapsed
        val duration = player.duration.takeIf { it > 0 } ?: track.durationMs
        val threshold = if (duration in 1 until 60_000) duration / 2 else 30_000L
        if (!recorded && listenedMs >= threshold) {
            recorded = true
            val total = listenedMs
            val at = startedAt
            scope.launch(Dispatchers.IO) {
                container.music.ensure(track)
                container.listeningHistoryRepository.recordTrackPlay(track.persistentId, total, at)
                // The player may only be touched from the main thread.
                withContext(Dispatchers.Main) { publish() }
            }
        } else if (recorded) {
            scope.launch(Dispatchers.IO) { container.listeningHistoryRepository.addListeningTime(track.persistentId, elapsed) }
        }
    }

    /** True overlap: a short-lived second player carries the old tail while the main one fades the next track in. */
    private fun maybeCrossfade() {
        val audio = container.settings.value.audio
        if (!audio.crossfade || fadeJob?.isActive == true) return
        val fade = audio.crossfadeSeconds * 1000L
        val duration = player.duration
        if (duration <= fade * 2 || !player.hasNextMediaItem() || player.repeatMode == Player.REPEAT_MODE_ONE) return
        val remaining = duration - player.currentPosition
        if (remaining > fade || remaining < 1000 || container.sleepAt.value == -1L) return
        val current = player.currentMediaItem ?: return
        val dsp = CadenceAudioProcessor(publishLevels = false).apply { apply(dspConfig(container.settings.value, container.output.value)) }
        val tail = buildPlayer(dsp, container.settings.value).apply {
            setAudioAttributes(musicAttributes, false)
            setMediaItem(current, player.currentPosition)
            playbackParameters = player.playbackParameters
            volume = 0f
            prepare()
            play()
        }
        fadeTail = tail
        fadeJob = scope.launch {
            var waited = 0
            while (tail.playbackState != Player.STATE_READY && waited < 800) {
                delay(20)
                waited += 20
            }
            if (tail.playbackState != Player.STATE_READY) {
                stopFade()
                return@launch
            }
            tail.seekTo(player.currentPosition)
            tail.volume = 1f
            player.volume = 0f
            player.seekToNextMediaItem()
            val length = (fade - waited).coerceAtLeast(500)
            val steps = (length / 50).toInt()
            for (step in 1..steps) {
                val t = step / steps.toFloat()
                player.volume = kotlin.math.sin(t * Math.PI / 2).toFloat()
                tail.volume = kotlin.math.cos(t * Math.PI / 2).toFloat()
                delay(50)
            }
            stopFade()
        }
    }

    private fun stopFade() {
        fadeTail?.release()
        fadeTail = null
        player.volume = 1f
        fadeJob?.cancel()
        fadeJob = null
    }

    private fun saveQueue() {
        if (player.mediaItemCount == 0) return
        val tracks = (0 until player.mediaItemCount).mapNotNull { player.getMediaItemAt(it).toTrack() }
        val saved = SavedQueue(tracks, player.currentMediaItemIndex, player.currentPosition, player.shuffleModeEnabled, player.repeatMode)
        scope.launch(Dispatchers.IO) {
            runCatching { savedQueueFile(this@CadencePlaybackService).writeText(CadenceJson.encodeToString(saved)) }
        }
    }

    private fun restoreQueue() {
        val saved = readSavedQueue(this)
        if (saved.tracks.isEmpty()) return
        player.setMediaItems(saved.tracks.map(::item), saved.index.coerceIn(0, saved.tracks.lastIndex), saved.positionMs)
        player.shuffleModeEnabled = saved.shuffle
        player.repeatMode = saved.repeat
        player.prepare()
    }

    private fun item(track: Track): MediaItem {
        val style = container.settings.value.notification
        return track.toMediaItem(container.downloads.localUri(track), style.artwork, style.showAlbum)
    }

    private val artworkLoader = object : BitmapLoader {
        override fun supportsMimeType(mimeType: String) = mimeType.startsWith("image/")

        override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = future {
            container.artwork.decodeBytes(data, 512) ?: GeneratedArt.create(0, 512)
        }

        override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> = future {
            if (uri.scheme == "cadence-art") {
                container.artwork.load(TrackRegistry.get(uri.lastPathSegment.orEmpty()), 512)
            } else {
                container.artwork.loadUri(uri.toString(), 512) ?: GeneratedArt.create(uri.hashCode(), 512)
            }
        }
    }

    private fun <T> future(block: suspend () -> T): ListenableFuture<T> {
        val result = SettableFuture.create<T>()
        scope.launch {
            try {
                result.set(block())
            } catch (e: Exception) {
                result.setException(e)
            }
        }
        return result
    }

    private var lyricLines: Pair<String, List<LyricLine>>? = null
    private var lyricIndex = -2

    private fun snapshot(): Snapshot {
        val queue = (0 until player.mediaItemCount).mapNotNull { player.getMediaItemAt(it).toTrack() }
        return Snapshot(
            player.currentMediaItem?.toTrack(), player.isPlaying, player.currentPosition,
            player.duration.takeIf { it > 0 } ?: 0, player.shuffleModeEnabled, queue, player.currentMediaItemIndex,
        )
    }

    /** Pushes the current state to every placed widget. */
    private fun publish() {
        Widgets.snapshot = snapshot()
        Widgets.refresh(this)
    }

    /** The lyrics widget is the only one that changes during a song, so update it per line. */
    private suspend fun updateLyricsWidget() {
        if (Widgets.ids(this, WidgetKind.LYRICS).isEmpty()) return
        val track = player.currentMediaItem?.toTrack() ?: return
        if (lyricLines?.first != track.mediaId) {
            val text = runCatching { container.lyrics.getLyrics(track)?.syncedLyrics }.getOrNull()
            lyricLines = track.mediaId to text?.let(Lrc::parse).orEmpty()
            lyricIndex = -2
        }
        val offset = container.settings.value.lyricsOffsets[track.mediaId] ?: 0
        val index = Lrc.activeIndex(lyricLines?.second.orEmpty(), player.currentPosition + offset)
        if (index != lyricIndex) {
            lyricIndex = index
            Widgets.snapshot = snapshot()
            Widgets.refresh(this, WidgetKind.LYRICS)
        }
    }

    private fun updateButtons() {
        val current = session ?: return
        val style = container.settings.value.notification
        fun button(action: String, label: String, icon: Int) = CommandButton.Builder()
            .setDisplayName(label).setIconResId(icon).setSessionCommand(SessionCommand(action, Bundle.EMPTY)).build()
        val item = player.currentMediaItem?.toTrack()
        scope.launch {
            val favorite = item != null && container.music.isFavorite(item).first()
            val buttons = buildList {
                if (style.favorite) add(button(ACTION_FAVORITE, "Favorite", if (favorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border))
                if (style.shuffle) add(button(ACTION_SHUFFLE, "Shuffle", if (player.shuffleModeEnabled) R.drawable.ic_shuffle_on else R.drawable.ic_shuffle))
                if (style.repeat) add(button(ACTION_REPEAT, "Repeat", R.drawable.ic_repeat))
            }
            current.setCustomLayout(ImmutableList.copyOf(buttons))
        }
    }

    private val callback = object : MediaLibrarySession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
            listOf(ACTION_FAVORITE, ACTION_SHUFFLE, ACTION_REPEAT).forEach { commands.add(SessionCommand(it, Bundle.EMPTY)) }
            scope.launch { updateButtons() }
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session).setAvailableSessionCommands(commands.build()).build()
        }

        override fun onCustomCommand(
            session: MediaSession, controller: MediaSession.ControllerInfo, customCommand: SessionCommand, args: Bundle,
        ): ListenableFuture<SessionResult> = future {
            when (customCommand.customAction) {
                ACTION_FAVORITE -> player.currentMediaItem?.toTrack()?.let { container.music.toggleFavorite(it) }
                ACTION_SHUFFLE -> player.shuffleModeEnabled = !player.shuffleModeEnabled
                ACTION_REPEAT -> player.repeatMode = (player.repeatMode + 1) % 3
            }
            updateButtons()
            publish()
            SessionResult(SessionResult.RESULT_SUCCESS)
        }

        override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?) =
            future { LibraryResult.ofItem(tree.root, params) }

        override fun onGetChildren(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, page: Int, pageSize: Int, params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = future { paged(tree.children(parentId), page, pageSize, params) }

        override fun onGetItem(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String) = future {
            val track = TrackRegistry.get(mediaId)
            LibraryResult.ofItem(track?.let(::item) ?: tree.folder(mediaId, mediaId.substringAfter(':')), null)
        }

        override fun onSearch(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, params: LibraryParams?) = future {
            session.notifySearchResultChanged(browser, query, tree.search(query).size, params)
            LibraryResult.ofVoid()
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, page: Int, pageSize: Int, params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = future { paged(tree.search(query).map(::item), page, pageSize, params) }

        override fun onSetMediaItems(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>, startIndex: Int, startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = future {
            stopFade()
            val single = mediaItems.singleOrNull()
            val spoken = single?.requestMetadata?.searchQuery
            val expanded = if (single != null && single.mediaMetadata.extras == null) tree.expand(single.mediaId) else null
            when {
                spoken != null -> MediaSession.MediaItemsWithStartPosition(tree.search(spoken).map(::item), 0, 0)
                expanded != null -> MediaSession.MediaItemsWithStartPosition(expanded.first.map(::item), expanded.second, startPositionMs)
                else -> MediaSession.MediaItemsWithStartPosition(mediaItems.mapNotNull { it.toTrack()?.let(::item) }, startIndex, startPositionMs)
            }
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = future { mediaItems.mapNotNull { it.toTrack()?.let(::item) }.toMutableList() }

        override fun onPlaybackResumption(mediaSession: MediaSession, controller: MediaSession.ControllerInfo) = future {
            val saved = readSavedQueue(this@CadencePlaybackService)
            check(saved.tracks.isNotEmpty())
            MediaSession.MediaItemsWithStartPosition(saved.tracks.map(::item), saved.index, saved.positionMs)
        }
    }

    private fun paged(all: List<MediaItem>, page: Int, pageSize: Int, params: MediaLibraryService.LibraryParams?): LibraryResult<ImmutableList<MediaItem>> {
        val from = (page.toLong() * pageSize).coerceAtMost(all.size.toLong()).toInt()
        val to = (from.toLong() + pageSize).coerceAtMost(all.size.toLong()).toInt()
        return LibraryResult.ofItemList(ImmutableList.copyOf(all.subList(from, to)), params)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        getSystemService(AudioManager::class.java).unregisterAudioDeviceCallback(deviceCallback)
        stopFade()
        releaseEffects()
        session?.release()
        session = null
        player.release()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_FAVORITE = "cadence.favorite"
        const val ACTION_SHUFFLE = "cadence.shuffle"
        const val ACTION_REPEAT = "cadence.repeat"
    }
}
