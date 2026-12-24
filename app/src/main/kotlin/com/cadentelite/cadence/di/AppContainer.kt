// FILE: app/src/main/kotlin/com/cadentelite/cadence/di/AppContainer.kt
// PURPOSE: Wires existing Cadence dependencies and registers opt-in music sources plus Deezer and iTunes preview providers.

package com.cadentelite.cadence.di

import android.content.Context
import com.cadentelite.cadence.core.dispatchers.DefaultDispatcherProvider
import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import com.cadentelite.cadence.data.local.database.AppDatabase
import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.data.local.media.MediaStoreSource
import com.cadentelite.cadence.data.repository.FavoritesRepository
import com.cadentelite.cadence.data.repository.LibraryRepository
import com.cadentelite.cadence.data.repository.ListeningHistoryRepository
import com.cadentelite.cadence.data.repository.PlaylistsRepository
import com.cadentelite.cadence.data.source.MusicSourceRegistry
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.data.source.internetarchive.InternetArchiveClient
import com.cadentelite.cadence.data.source.internetarchive.InternetArchiveMusicSource
import com.cadentelite.cadence.data.source.local.LocalMediaStoreMusicSource
import com.cadentelite.cadence.data.source.radiobrowser.RadioBrowserMusicSource
import com.cadentelite.cadence.enrichment.MetadataEnrichmentRepository
import com.cadentelite.cadence.enrichment.coverartarchive.CoverArtArchiveClient
import com.cadentelite.cadence.enrichment.lrclib.LrclibClient
import com.cadentelite.cadence.enrichment.lrclib.LyricsRepository
import com.cadentelite.cadence.enrichment.musicbrainz.MusicBrainzClient
import com.cadentelite.cadence.online.audius.AudiusClient
import com.cadentelite.cadence.online.audius.AudiusMusicSource
import com.cadentelite.cadence.online.jamendo.JamendoClient
import com.cadentelite.cadence.online.jamendo.JamendoCredentialsStore
import com.cadentelite.cadence.online.jamendo.JamendoMusicSource
import com.cadentelite.cadence.online.preview.DeezerPreviewProvider
import com.cadentelite.cadence.online.preview.ItunesPreviewProvider
import com.cadentelite.cadence.online.preview.PreviewProvider
import com.cadentelite.cadence.online.subsonic.SubsonicClient
import com.cadentelite.cadence.online.subsonic.SubsonicCredentialsStore
import com.cadentelite.cadence.online.subsonic.SubsonicMusicSource
import com.cadentelite.cadence.playback.engine.PlayerConnection
import com.cadentelite.cadence.playback.resolver.AudiusPlaybackResolver
import com.cadentelite.cadence.playback.resolver.CompositePlaybackResolver
import com.cadentelite.cadence.playback.resolver.InternetArchivePlaybackResolver
import com.cadentelite.cadence.playback.resolver.JamendoPlaybackResolver
import com.cadentelite.cadence.playback.resolver.LocalPlaybackResolver
import com.cadentelite.cadence.playback.resolver.PreviewPlaybackResolver
import com.cadentelite.cadence.playback.resolver.RadioBrowserPlaybackResolver
import com.cadentelite.cadence.playback.resolver.SubsonicPlaybackResolver
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val dispatchers: DispatcherProvider = DefaultDispatcherProvider()
    val settingsDataStore: SettingsDataStore = SettingsDataStore(appContext)
    val database: AppDatabase = AppDatabase.create(appContext)

    val mediaStoreSource: MediaStoreSource = MediaStoreSource(appContext, dispatchers)
    val localMusicSource: LocalMediaStoreMusicSource = LocalMediaStoreMusicSource(mediaStoreSource)

    val metadataHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // Phase B Commit 2: Radio Browser.
    val radioBrowserMusicSource: RadioBrowserMusicSource = RadioBrowserMusicSource(
        httpClient = metadataHttpClient,
        dispatchers = dispatchers,
        settingsDataStore = settingsDataStore
    )

    // Phase B Commit 3: Internet Archive.
    val internetArchiveClient: InternetArchiveClient = InternetArchiveClient(
        httpClient = metadataHttpClient,
        dispatchers = dispatchers
    )

    val internetArchiveMusicSource: InternetArchiveMusicSource = InternetArchiveMusicSource(
        internetArchiveClient = internetArchiveClient,
        settingsDataStore = settingsDataStore
    )

    // Phase B Commit 4: Audius.
    val audiusClient: AudiusClient = AudiusClient(
        httpClient = metadataHttpClient,
        dispatchers = dispatchers
    )

    val audiusMusicSource: AudiusMusicSource = AudiusMusicSource(
        audiusClient = audiusClient,
        settingsDataStore = settingsDataStore
    )

    // Phase B Commit 5: Subsonic / OpenSubsonic.
    val subsonicCredentialsStore: SubsonicCredentialsStore = SubsonicCredentialsStore(appContext)

    val subsonicClient: SubsonicClient = SubsonicClient(
        httpClient = metadataHttpClient,
        dispatchers = dispatchers,
        credentialsStore = subsonicCredentialsStore
    )

    val subsonicMusicSource: SubsonicMusicSource = SubsonicMusicSource(
        subsonicClient = subsonicClient,
        settingsDataStore = settingsDataStore
    )

    // Phase B Commit 6: Jamendo.
    val jamendoCredentialsStore: JamendoCredentialsStore = JamendoCredentialsStore(appContext)

    val jamendoClient: JamendoClient = JamendoClient(
        httpClient = metadataHttpClient,
        dispatchers = dispatchers,
        credentialsStore = jamendoCredentialsStore
    )

    val jamendoMusicSource: JamendoMusicSource = JamendoMusicSource(
        jamendoClient = jamendoClient,
        settingsDataStore = settingsDataStore,
        credentialsStore = jamendoCredentialsStore
    )

    // Unified full music-source registry.
    val musicSourceRegistry: MusicSourceRegistry = MusicSourceRegistry(
        listOf(
            localMusicSource,
            radioBrowserMusicSource,
            internetArchiveMusicSource,
            audiusMusicSource,
            subsonicMusicSource,
            jamendoMusicSource
        )
    )

    // Phase B Commit 6: preview-only discovery providers.
    val deezerPreviewProvider: DeezerPreviewProvider = DeezerPreviewProvider(
        httpClient = metadataHttpClient,
        dispatchers = dispatchers,
        settingsDataStore = settingsDataStore
    )

    val itunesPreviewProvider: ItunesPreviewProvider = ItunesPreviewProvider(
        httpClient = metadataHttpClient,
        dispatchers = dispatchers,
        settingsDataStore = settingsDataStore
    )

    val previewProviders: List<PreviewProvider> = listOf(
        deezerPreviewProvider,
        itunesPreviewProvider
    )

    // Existing metadata enrichment.
    val musicBrainzClient: MusicBrainzClient = MusicBrainzClient(httpClient = metadataHttpClient)
    val coverArtArchiveClient: CoverArtArchiveClient = CoverArtArchiveClient(httpClient = metadataHttpClient)

    val metadataEnrichmentRepository: MetadataEnrichmentRepository = MetadataEnrichmentRepository(
        database = database,
        musicBrainzClient = musicBrainzClient,
        coverArtArchiveClient = coverArtArchiveClient
    )

    // Existing LRCLIB lyrics.
    val lrclibClient: LrclibClient = LrclibClient(
        httpClient = metadataHttpClient,
        dispatchers = dispatchers
    )

    val lyricsRepository: LyricsRepository = LyricsRepository(
        dao = database.cadenceDao(),
        lrclibClient = lrclibClient,
        settingsDataStore = settingsDataStore,
        dispatchers = dispatchers
    )

    // Existing repositories.
    val libraryRepository: LibraryRepository = LibraryRepository(
        database = database,
        mediaStoreSource = mediaStoreSource,
        dispatchers = dispatchers
    )

    val favoritesRepository: FavoritesRepository = FavoritesRepository(
        database = database,
        dispatchers = dispatchers
    )

    val playlistsRepository: PlaylistsRepository = PlaylistsRepository(
        database = database,
        dispatchers = dispatchers
    )

    val listeningHistoryRepository: ListeningHistoryRepository = ListeningHistoryRepository(
        database = database,
        dispatchers = dispatchers
    )

    // Phase B Commits 1–6 + Preview: playback resolution.
    val localPlaybackResolver: LocalPlaybackResolver = LocalPlaybackResolver()
    val radioBrowserPlaybackResolver: RadioBrowserPlaybackResolver = RadioBrowserPlaybackResolver()
    val internetArchivePlaybackResolver: InternetArchivePlaybackResolver =
        InternetArchivePlaybackResolver(internetArchiveClient)

    val audiusPlaybackResolver: AudiusPlaybackResolver = AudiusPlaybackResolver(
        audiusClient = audiusClient,
        settingsDataStore = settingsDataStore
    )

    val subsonicPlaybackResolver: SubsonicPlaybackResolver = SubsonicPlaybackResolver(
        subsonicClient = subsonicClient,
        settingsDataStore = settingsDataStore
    )

    val jamendoPlaybackResolver: JamendoPlaybackResolver = JamendoPlaybackResolver(
        jamendoClient = jamendoClient,
        settingsDataStore = settingsDataStore,
        credentialsStore = jamendoCredentialsStore
    )

    val previewPlaybackResolver: PreviewPlaybackResolver = PreviewPlaybackResolver()

    val playbackResolver: CompositePlaybackResolver = CompositePlaybackResolver(
        mapOf(
            localMusicSource.sourceId to localPlaybackResolver,
            radioBrowserMusicSource.sourceId to radioBrowserPlaybackResolver,
            internetArchiveMusicSource.sourceId to internetArchivePlaybackResolver,
            audiusMusicSource.sourceId to audiusPlaybackResolver,
            subsonicMusicSource.sourceId to subsonicPlaybackResolver,
            jamendoMusicSource.sourceId to jamendoPlaybackResolver,
            TrackSourceIds.PREVIEW to previewPlaybackResolver
        )
    )

    val playerConnection: PlayerConnection = PlayerConnection(
        context = appContext,
        dispatchers = dispatchers,
        listeningHistoryRepository = listeningHistoryRepository,
        playbackResolver = playbackResolver
    )
}
