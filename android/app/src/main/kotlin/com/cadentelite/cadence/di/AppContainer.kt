package com.cadentelite.cadence.di

import android.content.Context
import com.cadentelite.cadence.artwork.ArtworkEngine
import com.cadentelite.cadence.core.dispatchers.DefaultDispatcherProvider
import com.cadentelite.cadence.data.local.database.AppDatabase
import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.data.local.media.MediaStoreSource
import com.cadentelite.cadence.data.repository.LibraryRepository
import com.cadentelite.cadence.data.repository.ListeningHistoryRepository
import com.cadentelite.cadence.data.repository.MusicStore
import com.cadentelite.cadence.data.repository.UnifiedSearchRepository
import com.cadentelite.cadence.data.source.MusicSourceRegistry
import com.cadentelite.cadence.data.source.internetarchive.InternetArchiveClient
import com.cadentelite.cadence.data.source.internetarchive.InternetArchiveMusicSource
import com.cadentelite.cadence.data.source.local.LocalMediaStoreMusicSource
import com.cadentelite.cadence.data.source.radiobrowser.RadioBrowserMusicSource
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.downloads.Downloads
import com.cadentelite.cadence.enrichment.lrclib.LrclibClient
import com.cadentelite.cadence.enrichment.lrclib.LyricsRepository
import com.cadentelite.cadence.online.audius.AudiusClient
import com.cadentelite.cadence.online.audius.AudiusMusicSource
import com.cadentelite.cadence.online.jamendo.JamendoClient
import com.cadentelite.cadence.online.jamendo.JamendoCredentialsStore
import com.cadentelite.cadence.online.jamendo.JamendoMusicSource
import com.cadentelite.cadence.online.jellyfin.Jellyfin
import com.cadentelite.cadence.online.preview.DeezerPreviewProvider
import com.cadentelite.cadence.online.preview.ItunesPreviewProvider
import com.cadentelite.cadence.online.subsonic.SubsonicBrowser
import com.cadentelite.cadence.online.subsonic.SubsonicClient
import com.cadentelite.cadence.online.subsonic.SubsonicCredentialsStore
import com.cadentelite.cadence.online.subsonic.SubsonicMusicSource
import com.cadentelite.cadence.online.youtube.YouTubeMusic
import com.cadentelite.cadence.playback.PlayerConnection
import com.cadentelite.cadence.playback.resolver.AudiusPlaybackResolver
import com.cadentelite.cadence.playback.resolver.CompositePlaybackResolver
import com.cadentelite.cadence.playback.resolver.InternetArchivePlaybackResolver
import com.cadentelite.cadence.playback.resolver.JamendoPlaybackResolver
import com.cadentelite.cadence.playback.resolver.LocalPlaybackResolver
import com.cadentelite.cadence.playback.resolver.PlaybackResolution
import com.cadentelite.cadence.playback.resolver.PlaybackResolver
import com.cadentelite.cadence.playback.resolver.PreviewPlaybackResolver
import com.cadentelite.cadence.playback.resolver.RadioBrowserPlaybackResolver
import com.cadentelite.cadence.playback.resolver.SubsonicPlaybackResolver
import com.cadentelite.cadence.security.SecretStore
import com.cadentelite.cadence.settings.Settings
import com.cadentelite.cadence.settings.SettingsStore
import com.cadentelite.cadence.settings.SoundProfile
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.OkHttpClient

class AppContainer(context: Context) {
    private val app = context.applicationContext
    val context: Context get() = app
    val dispatchers = DefaultDispatcherProvider()
    val settings = SettingsStore(app)
    val sources = SettingsDataStore(app)
    val database = AppDatabase.create(app)
    val http: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request()
            val reason = com.cadentelite.cadence.cloud.NetworkRules.blocked(settings.value.network, request.url.host, settings.value.cloudUrl)
            if (reason != null) throw java.io.IOException(reason)
            chain.proceed(request)
        }
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
    val secrets = SecretStore(app)
    val artwork = ArtworkEngine(app, http)
    val downloads = Downloads(app)

    val libraryRepository = LibraryRepository(database, MediaStoreSource(app, dispatchers), dispatchers)
    val listeningHistoryRepository = ListeningHistoryRepository(database, dispatchers)
    val music = MusicStore(database)

    private val localSource = LocalMediaStoreMusicSource(MediaStoreSource(app, dispatchers))
    private val radio = RadioBrowserMusicSource(httpClient = http, dispatchers = dispatchers, settingsDataStore = sources)
    private val archiveClient = InternetArchiveClient(httpClient = http, dispatchers = dispatchers)
    private val archive = InternetArchiveMusicSource(archiveClient, sources)
    private val audiusClient = AudiusClient(httpClient = http, dispatchers = dispatchers)
    private val audius = AudiusMusicSource(audiusClient, sources)
    val subsonicCredentials = SubsonicCredentialsStore(app)
    private val subsonicClient = SubsonicClient(http, dispatchers, subsonicCredentials)
    private val subsonic = SubsonicMusicSource(subsonicClient, sources)
    val subsonicBrowser = SubsonicBrowser(subsonicClient, subsonicCredentials, http)
    val jamendoCredentials = JamendoCredentialsStore(app)
    private val jamendoClient = JamendoClient(http, dispatchers, jamendoCredentials)
    private val jamendo = JamendoMusicSource(jamendoClient, sources, jamendoCredentials)
    val jellyfin = Jellyfin(app, http, secrets)
    val youtube = YouTubeMusic(http, secrets)

    private val previews = listOf(
        DeezerPreviewProvider(httpClient = http, dispatchers = dispatchers, settingsDataStore = sources),
        ItunesPreviewProvider(httpClient = http, dispatchers = dispatchers, settingsDataStore = sources),
    )

    /** Add a provider by implementing [com.cadentelite.cadence.domain.source.MusicSource] and listing it here. */
    val registry = MusicSourceRegistry(listOf(localSource, radio, archive, audius, subsonic, jamendo, jellyfin))
    val search = UnifiedSearchRepository(libraryRepository, registry, previews, sources, dispatchers)

    private val composite = CompositePlaybackResolver(
        mapOf(
            localSource.sourceId to LocalPlaybackResolver(),
            radio.sourceId to RadioBrowserPlaybackResolver(),
            archive.sourceId to InternetArchivePlaybackResolver(archiveClient),
            audius.sourceId to AudiusPlaybackResolver(audiusClient, sources),
            subsonic.sourceId to SubsonicPlaybackResolver(subsonicClient, sources),
            jamendo.sourceId to JamendoPlaybackResolver(jamendoClient, sources, jamendoCredentials),
            TrackSourceIds.PREVIEW to PreviewPlaybackResolver(),
        ),
    )

    val resolver = object : PlaybackResolver {
        override suspend fun resolve(track: Track): PlaybackResolution {
            downloads.localUri(track)?.let { return PlaybackResolution.Resolved(it) }
            if (track.source == TrackSourceIds.JELLYFIN) {
                val url = track.externalId?.let(jellyfin::streamUrl)
                return if (url != null) PlaybackResolution.Resolved(url) else PlaybackResolution.Unavailable("Sign in to Jellyfin again")
            }
            return composite.resolve(track)
        }
    }

    val lyrics = LyricsRepository(database.cadenceDao(), LrclibClient(http, dispatchers), sources, dispatchers)
    val player = PlayerConnection(app)

    val resonance by lazy { com.cadentelite.cadence.social.ResonanceSession(this) }

    /** Current audio route, set by the playback service. */
    val output = MutableStateFlow("Speaker")

    /** Sleep timer: null = off, -1 = end of track, otherwise an elapsedRealtime deadline. */
    val sleepAt = MutableStateFlow<Long?>(null)

    /** One-shot user-facing messages. */
    val message = MutableStateFlow<String?>(null)

    fun profileFor(s: Settings, route: String): SoundProfile =
        if (s.audio.perOutput) s.audio.outputProfiles[route] ?: s.audio.profile else s.audio.profile

    fun updateProfile(change: (SoundProfile) -> SoundProfile) = settings.update { s ->
        val next = change(profileFor(s, output.value))
        val audio = if (s.audio.perOutput) {
            s.audio.copy(outputProfiles = s.audio.outputProfiles + (output.value to next))
        } else {
            s.audio.copy(profile = next)
        }
        s.copy(audio = audio)
    }
}
