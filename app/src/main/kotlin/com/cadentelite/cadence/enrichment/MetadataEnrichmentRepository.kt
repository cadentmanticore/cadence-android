// FILE: app/src/main/kotlin/com/cadentelite/cadence/enrichment/MetadataEnrichmentRepository.kt
// PURPOSE: Coordinates explicitly enabled MusicBrainz and Cover Art Archive lookups, persistent caching, request throttling, and normalized enrichment results.

package com.cadentelite.cadence.enrichment

import com.cadentelite.cadence.data.local.database.AppDatabase
import com.cadentelite.cadence.data.local.database.EnrichmentCacheEntity
import com.cadentelite.cadence.domain.enrichment.EnrichedArtwork
import com.cadentelite.cadence.domain.enrichment.EnrichedRecording
import com.cadentelite.cadence.domain.enrichment.MetadataEnrichmentResult
import com.cadentelite.cadence.domain.enrichment.MetadataQuery
import com.cadentelite.cadence.enrichment.coverartarchive.CoverArtArchiveClient
import com.cadentelite.cadence.enrichment.musicbrainz.MusicBrainzClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class MetadataEnrichmentRepository(
    private val database: AppDatabase,
    private val musicBrainzClient: MusicBrainzClient,
    private val coverArtArchiveClient: CoverArtArchiveClient
) {
    private val dao = database.cadenceDao()
    private val json = Json { ignoreUnknownKeys = true }
    private val requestMutex = Mutex()
    private var lastMusicBrainzRequestAt = 0L

    suspend fun enrich(
        query: MetadataQuery,
        musicBrainzEnabled: Boolean = false,
        coverArtArchiveEnabled: Boolean = false,
        cacheEnabled: Boolean = false,
        cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS
    ): MetadataEnrichmentResult {
        val title = query.title.trim()
        val artist = query.artist.trim()

        if (title.isEmpty() || artist.isEmpty() || !musicBrainzEnabled) {
            return MetadataEnrichmentResult(null, null)
        }

        val normalizedQuery = query.copy(
            title = title,
            artist = artist,
            album = query.album?.trim()?.takeIf { it.isNotEmpty() }
        )

        val cacheKey = createCacheKey(normalizedQuery)

        if (cacheEnabled) {
            getCachedResult(cacheKey)?.let { return it }
        }

        val recordings = requestMutex.withLock {
            waitForMusicBrainzInterval()
            try {
                musicBrainzClient.searchRecordings(
                    title = normalizedQuery.title,
                    artist = normalizedQuery.artist
                )
            } finally {
                lastMusicBrainzRequestAt = System.currentTimeMillis()
            }
        }

        val recording = selectBestRecording(recordings, normalizedQuery)

        val artwork = if (recording?.releaseId != null && coverArtArchiveEnabled) {
            getArtwork(
                releaseId = recording.releaseId,
                cacheEnabled = cacheEnabled,
                cacheTtlMs = cacheTtlMs
            )
        } else {
            null
        }

        val result = MetadataEnrichmentResult(recording = recording, artwork = artwork)

        if (cacheEnabled) {
            saveCachedResult(cacheKey = cacheKey, result = result, ttlMs = cacheTtlMs)
        }

        return result
    }

    private suspend fun waitForMusicBrainzInterval() {
        val elapsed = System.currentTimeMillis() - lastMusicBrainzRequestAt
        val remaining = MIN_MUSICBRAINZ_INTERVAL_MS - elapsed
        if (remaining > 0L) delay(remaining)
    }

    private suspend fun getArtwork(
        releaseId: String,
        cacheEnabled: Boolean,
        cacheTtlMs: Long
    ): EnrichedArtwork? {
        val cacheKey = "coverartarchive:release:$releaseId"

        if (cacheEnabled) {
            val cached = dao.getEnrichmentCache(cacheKey)
            if (cached != null && cached.expiresAt > System.currentTimeMillis()) {
                return runCatching {
                    json.decodeFromString<EnrichedArtwork>(cached.metadataJson)
                }.getOrNull()
            }
        }

        val artwork = coverArtArchiveClient.getFrontCover(releaseId) ?: return null

        if (cacheEnabled) {
            val now = System.currentTimeMillis()
            dao.putEnrichmentCache(
                EnrichmentCacheEntity(
                    cacheKey = cacheKey,
                    provider = PROVIDER_COVER_ART_ARCHIVE,
                    entityType = "release",
                    externalId = releaseId,
                    metadataJson = json.encodeToString(artwork),
                    fetchedAt = now,
                    expiresAt = now + cacheTtlMs
                )
            )
        }

        return artwork
    }

    private suspend fun getCachedResult(cacheKey: String): MetadataEnrichmentResult? {
        val cached = dao.getEnrichmentCache(cacheKey) ?: return null
        if (cached.expiresAt <= System.currentTimeMillis()) {
            dao.deleteEnrichmentCache(cacheKey)
            return null
        }
        return runCatching {
            json.decodeFromString<MetadataEnrichmentResult>(cached.metadataJson)
        }.getOrNull()
    }

    private suspend fun saveCachedResult(
        cacheKey: String,
        result: MetadataEnrichmentResult,
        ttlMs: Long
    ) {
        val now = System.currentTimeMillis()
        dao.putEnrichmentCache(
            EnrichmentCacheEntity(
                cacheKey = cacheKey,
                provider = PROVIDER_MUSICBRAINZ,
                entityType = "recording",
                externalId = result.recording?.recordingId ?: cacheKey,
                metadataJson = json.encodeToString(result),
                fetchedAt = now,
                expiresAt = now + ttlMs
            )
        )
    }

    private fun createCacheKey(query: MetadataQuery): String {
        val normalized = listOf(query.title, query.artist, query.album.orEmpty())
            .joinToString("|") { it.lowercase().trim() }
        return "musicbrainz:${normalized.hashCode()}"
    }

    private fun selectBestRecording(
        recordings: List<EnrichedRecording>,
        query: MetadataQuery
    ): EnrichedRecording? {
        return recordings.maxByOrNull { recording ->
            var score = recording.score ?: 0
            if (recording.title.equals(query.title, true)) score += 20
            if (recording.artist.equals(query.artist, true)) score += 20
            if (query.album != null && recording.album.equals(query.album, true)) score += 15
            if (query.durationMs != null && recording.durationMs != null) {
                val difference = kotlin.math.abs(query.durationMs - recording.durationMs)
                if (difference <= 3000L) score += 15
            }
            score
        }
    }

    suspend fun clearExpiredCache() {
        dao.deleteExpiredEnrichmentCache(System.currentTimeMillis())
    }

    suspend fun clearAllCache() {
        dao.clearEnrichmentCache()
    }

    companion object {
        private const val PROVIDER_MUSICBRAINZ = "musicbrainz"
        private const val PROVIDER_COVER_ART_ARCHIVE = "coverartarchive"
        private const val MIN_MUSICBRAINZ_INTERVAL_MS = 1100L
        private const val DEFAULT_CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L
    }
}
