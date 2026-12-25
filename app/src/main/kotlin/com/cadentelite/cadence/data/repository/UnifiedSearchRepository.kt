// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/repository/UnifiedSearchRepository.kt
// PURPOSE: Combines fast local FTS search with independently delivered, timeout-protected online music-source and preview-provider results.

package com.cadentelite.cadence.data.repository

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.data.source.MusicSourceRegistry
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.online.preview.PreviewProvider
import com.cadentelite.cadence.online.preview.PreviewTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

data class UnifiedSearchResult(
    val localTracks: List<Track> = emptyList(),
    val onlineBySource: Map<String, List<Track>> = emptyMap(),
    val previews: List<PreviewTrack> = emptyList()
)

class UnifiedSearchRepository(
    private val libraryRepository: LibraryRepository,
    private val musicSourceRegistry: MusicSourceRegistry,
    private val previewProviders: List<PreviewProvider>,
    private val settingsDataStore: SettingsDataStore,
    private val dispatchers: DispatcherProvider
) {
    suspend fun searchLocal(
        query: String,
        limit: Int
    ): List<Track> {
        if (query.isBlank() || limit <= 0) {
            return emptyList()
        }

        return libraryRepository.search(query)
            .take(limit)
    }

    suspend fun searchOnline(
        query: String,
        limit: Int,
        onSourceResult: suspend (String, List<Track>) -> Unit = { _, _ -> }
    ) {
        if (query.isBlank() || limit <= 0) {
            return
        }

        val onlineSources = musicSourceRegistry.sources
            .filter { it.sourceId != TrackSourceIds.LOCAL }
            .filter { it.capabilities.search }

        coroutineScope {
            onlineSources.map { source ->
                async {
                    val tracks = try {
                        withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                            source.search(query, limit)
                                .take(limit)
                        }.orEmpty()
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (_: Exception) {
                        emptyList()
                    }

                    onSourceResult(source.sourceId, tracks)
                }
            }.awaitAll()
        }
    }

    suspend fun searchPreviews(
        query: String,
        limit: Int,
        onProviderResult: suspend (String, List<PreviewTrack>) -> Unit = { _, _ -> }
    ) {
        if (query.isBlank() || limit <= 0) {
            return
        }

        coroutineScope {
            previewProviders.map { provider ->
                async {
                    val previews = try {
                        withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                            provider.search(query, limit)
                                .distinctBy { it.externalId }
                                .take(limit)
                        }.orEmpty()
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (_: Exception) {
                        emptyList()
                    }

                    onProviderResult(provider.providerId, previews)
                }
            }.awaitAll()
        }
    }

    suspend fun search(
        query: String
    ): UnifiedSearchResult {
        if (query.isBlank()) {
            return UnifiedSearchResult()
        }

        return coroutineScope {
            val local = async {
                searchLocal(query, DEFAULT_LIMIT)
            }

            val onlineResults = mutableMapOf<String, List<Track>>()
            val previewResults = mutableListOf<PreviewTrack>()

            val online = async {
                searchOnline(query, DEFAULT_LIMIT) { sourceId, tracks ->
                    if (tracks.isNotEmpty()) {
                        onlineResults[sourceId] = tracks
                    }
                }
            }

            val previews = async {
                searchPreviews(query, DEFAULT_LIMIT) { _, tracks ->
                    previewResults.addAll(tracks)
                }
            }

            UnifiedSearchResult(
                localTracks = local.await(),
                onlineBySource = online.await().let { onlineResults.toMap() },
                previews = previews.await().let {
                    previewResults
                        .distinctBy { "${it.provider}:${it.externalId}" }
                        .take(DEFAULT_LIMIT)
                }
            )
        }
    }

    fun sourceDisplayName(sourceId: String): String =
        musicSourceRegistry.get(sourceId)?.displayName
            ?: sourceId

    private companion object {
        const val DEFAULT_LIMIT = 30
        const val PROVIDER_TIMEOUT_MS = 6_000L
    }
}
