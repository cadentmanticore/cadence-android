// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/search/SearchViewModel.kt
// PURPOSE: Provides debounced, progressive unified search state with immediate local results and independently updating online and preview providers.

package com.cadentelite.cadence.features.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cadentelite.cadence.data.repository.UnifiedSearchRepository
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.online.preview.PreviewTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UnifiedSearchState(
    val localTracks: List<Track> = emptyList(),
    val onlineBySource: Map<String, List<Track>> = emptyMap(),
    val previews: List<PreviewTrack> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val repository: UnifiedSearchRepository
) : ViewModel() {

    val query = MutableStateFlow("")

    private val _state = MutableStateFlow(UnifiedSearchState())
    val state: StateFlow<UnifiedSearchState> = _state.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            query
                .debounce(80)
                .distinctUntilChanged()
                .collect { value ->
                    val normalized = value.trim()

                    if (normalized.isEmpty()) {
                        searchJob?.cancel()
                        _state.value = UnifiedSearchState()
                    } else {
                        runSearch(normalized)
                    }
                }
        }
    }

    private fun runSearch(value: String) {
        searchJob?.cancel()

        searchJob = viewModelScope.launch {
            _state.value = UnifiedSearchState(isLoading = true)

            try {
                coroutineScopeSearch(value)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _state.update {
                    it.copy(
                        error = exception.message
                            ?: "Search could not be completed."
                    )
                }
            } finally {
                _state.update {
                    it.copy(isLoading = false)
                }
            }
        }
    }

    private suspend fun coroutineScopeSearch(value: String) {
        kotlinx.coroutines.coroutineScope {
            val localJob = async {
                try {
                    val tracks = repository.searchLocal(
                        query = value,
                        limit = SEARCH_LIMIT
                    )

                    _state.update { it.copy(localTracks = tracks) }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    _state.update {
                        it.copy(
                            error = exception.message
                                ?: "Local search could not be completed."
                        )
                    }
                }
            }

            val onlineJob = async {
                repository.searchOnline(
                    query = value,
                    limit = SEARCH_LIMIT
                ) { sourceId, tracks ->
                    _state.update { current ->
                        val updated = current.onlineBySource.toMutableMap()

                        if (tracks.isEmpty()) {
                            updated.remove(sourceId)
                        } else {
                            updated[sourceId] = tracks
                        }

                        current.copy(onlineBySource = updated)
                    }
                }
            }

            val previewJob = async {
                repository.searchPreviews(
                    query = value,
                    limit = SEARCH_LIMIT
                ) { providerId, tracks ->
                    _state.update { current ->
                        val retained = current.previews.filterNot {
                            it.provider == providerId
                        }

                        current.copy(
                            previews = (retained + tracks)
                                .distinctBy {
                                    "${it.provider}:${it.externalId}"
                                }
                                .take(SEARCH_LIMIT)
                        )
                    }
                }
            }

            awaitAll(localJob, onlineJob, previewJob)
        }
    }

    class Factory(
        private val repository: UnifiedSearchRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(
            modelClass: Class<T>
        ): T {
            return SearchViewModel(repository) as T
        }
    }

    private companion object {
        const val SEARCH_LIMIT = 30
    }
}
