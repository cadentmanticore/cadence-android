// FILE: app/src/main/kotlin/com/cadentelite/cadence/enrichment/lrclib/LyricsRepository.kt
// PURPOSE: Applies LRCLIB opt-in settings, retrieves cached lyrics, fetches missing lyrics when enabled, and persists results in Room.

package com.cadentelite.cadence.enrichment.lrclib

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import com.cadentelite.cadence.data.local.database.CadenceDao
import com.cadentelite.cadence.data.local.database.LyricsCacheEntity
import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.domain.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.security.MessageDigest

data class TrackLyrics(
    val trackTitle: String,
    val artistName: String,
    val albumName: String?,
    val durationMs: Long?,
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val source: String
) {
    val hasLyrics: Boolean
        get() = !syncedLyrics.isNullOrBlank() || !plainLyrics.isNullOrBlank()
}

class LyricsRepository(
    private val dao: CadenceDao,
    private val lrclibClient: LrclibClient,
    private val settingsDataStore: SettingsDataStore,
    private val dispatchers: DispatcherProvider
) {
    suspend fun getLyrics(track: Track): TrackLyrics? = withContext(dispatchers.io) {
        val settings = settingsDataStore.settings.first().discoverySources

        val cacheKey = createCacheKey(track)
        val now = System.currentTimeMillis()

        val cached = dao.getLyricsCache(cacheKey)
        if (cached != null) {
            if (cached.expiresAt > now) return@withContext cached.toDomain()
            dao.deleteLyricsCache(cacheKey)
        }

        if (!settings.lrclibEnabled) return@withContext null

        val response = try {
            lrclibClient.getLyrics(
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            null
        } ?: return@withContext null

        val lyrics = TrackLyrics(
            trackTitle = response.trackName ?: track.title,
            artistName = response.artistName ?: track.artist,
            albumName = response.albumName ?: track.album,
            durationMs = response.duration?.let { (it * 1000.0).toLong() }
                ?: track.durationMs,
            syncedLyrics = response.syncedLyrics?.takeIf { it.isNotBlank() },
            plainLyrics = response.plainLyrics?.takeIf { it.isNotBlank() },
            source = SOURCE_LRCLIB
        )

        if (!lyrics.hasLyrics) return@withContext null

        if (settings.lyricsCacheEnabled) {
            val fetchedAt = System.currentTimeMillis()
            val ttlMs = settings.onlineCacheTtlHours
                .coerceIn(1, 8760).toLong() * 60L * 60L * 1000L

            dao.upsertLyricsCache(
                LyricsCacheEntity(
                    cacheKey = cacheKey,
                    trackTitle = lyrics.trackTitle,
                    artistName = lyrics.artistName,
                    albumName = lyrics.albumName,
                    durationMs = lyrics.durationMs,
                    syncedLyrics = lyrics.syncedLyrics,
                    plainLyrics = lyrics.plainLyrics,
                    source = lyrics.source,
                    fetchedAt = fetchedAt,
                    expiresAt = fetchedAt + ttlMs
                )
            )
        }

        lyrics
    }

    suspend fun clearExpiredCache(now: Long = System.currentTimeMillis()) =
        withContext(dispatchers.io) { dao.deleteExpiredLyricsCache(now) }

    suspend fun clearAllCache() = withContext(dispatchers.io) { dao.clearLyricsCache() }

    private fun createCacheKey(track: Track): String {
        val raw = listOf(
            track.title,
            track.artist,
            track.album,
            track.durationMs.toString()
        ).joinToString("\u001f") { it.trim().lowercase() }

        val digest = MessageDigest
            .getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))

        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun LyricsCacheEntity.toDomain() = TrackLyrics(
        trackTitle = trackTitle,
        artistName = artistName,
        albumName = albumName,
        durationMs = durationMs,
        syncedLyrics = syncedLyrics,
        plainLyrics = plainLyrics,
        source = source
    )

    companion object {
        private const val SOURCE_LRCLIB = "lrclib"
    }
}
