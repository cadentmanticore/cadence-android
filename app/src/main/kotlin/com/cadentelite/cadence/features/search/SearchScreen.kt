package com.cadentelite.cadence.features.search

import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.cadentelite.cadence.core.designsystem.CadenceArtwork
import com.cadentelite.cadence.core.designsystem.CadenceMetaLabel
import com.cadentelite.cadence.core.designsystem.CadencePageHeader
import com.cadentelite.cadence.core.designsystem.CadenceSectionHeading
import com.cadentelite.cadence.core.designsystem.GlassCard
import com.cadentelite.cadence.core.designsystem.GlassIconButton
import com.cadentelite.cadence.data.repository.FavoritesRepository
import com.cadentelite.cadence.data.repository.UnifiedSearchRepository
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.online.preview.PreviewTrack
import com.cadentelite.cadence.navigation.LocalBottomChromeInset
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.security.MessageDigest

@Composable
fun SearchScreen(
    repository: UnifiedSearchRepository,
    favoritesRepository: FavoritesRepository,
    onPlayQueue: (List<Track>, Int) -> Unit
) {
    val vm: SearchViewModel = viewModel(factory = SearchViewModel.Factory(repository))
    val query by vm.query.collectAsState()
    val state by vm.state.collectAsState()
    val favoriteEntries by favoritesRepository.favorites.collectAsState(initial = emptyList())
    val favoriteIds = remember(favoriteEntries) { favoriteEntries.mapTo(mutableSetOf()) { it.trackId } }
    val scope = rememberCoroutineScope()
    var selectedFilter by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize()) {
        CadencePageHeader("Search", "Songs, artists, albums and more")
        GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 8.dp) {
            OutlinedTextField(
                value = query,
                onValueChange = { vm.query.value = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                leadingIcon = { androidx.compose.material3.Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text("Search songs, artists, albums…") },
                trailingIcon = { if (query.isNotBlank()) TextButton(onClick = { vm.query.value = "" }) { Text("Clear") } }
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Local", "Online", "Previews").forEachIndexed { index, label ->
                GlassCard(modifier = Modifier.weight(1f), contentPadding = 10.dp, onClick = { selectedFilter = index }) {
                    Text(label, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = if (selectedFilter == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium, fontWeight = if (selectedFilter == index) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
        if (state.isLoading) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text("Searching connected sources…", Modifier.padding(start = 9.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        state.error?.let { Text(it, Modifier.padding(horizontal = 22.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

        if (query.isBlank()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassCard(Modifier.fillMaxWidth(), contentPadding = 20.dp) {
                    CadenceMetaLabel("Discover")
                    Text("Find the sound you came for.", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("Search your device and enabled online catalogs in one place. Results are grouped by source.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                GlassCard(Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Search history", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Recent queries will appear here after search-history support is connected.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 18.dp, end = 18.dp, top = 8.dp,
                    bottom = LocalBottomChromeInset.current + 18.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedFilter == 0 || selectedFilter == 1) {
                    if (state.localTracks.isNotEmpty()) {
                        item { CadenceSectionHeading("On this device", "${state.localTracks.size} tracks") }
                        itemsIndexed(state.localTracks, key = { _, track -> "local:${track.id}" }) { index, track ->
                            SearchTrackRow(track, track.id in favoriteIds, source = "LOCAL", onClick = { onPlayQueue(state.localTracks, index) }, onFavorite = {
                                scope.launch { if (track.id in favoriteIds) favoritesRepository.removeFavorite(track.id) else favoritesRepository.addFavorite(track.id, System.currentTimeMillis()) }
                            })
                        }
                    }
                }
                if (selectedFilter == 0 || selectedFilter == 2) {
                    state.onlineBySource.forEach { (sourceId, tracks) ->
                        item(key = "source:$sourceId") { CadenceSectionHeading(repository.sourceDisplayName(sourceId), "${tracks.size} results") }
                        itemsIndexed(tracks, key = { _, track -> "online:$sourceId:${track.externalId ?: track.id}" }) { index, track ->
                            SearchTrackRow(track, false, source = repository.sourceDisplayName(sourceId).uppercase(), onClick = { onPlayQueue(tracks, index) }, onFavorite = null)
                        }
                    }
                }
                if (selectedFilter == 0 || selectedFilter == 3) {
                    if (state.previews.isNotEmpty()) item { CadenceSectionHeading("Preview clips", "${state.previews.size} previews") }
                    items(state.previews, key = { "preview:${it.provider}:${it.externalId}" }) { preview ->
                        SearchPreviewRow(preview, onClick = { onPlayQueue(listOf(preview.toPreviewTrack()), 0) })
                    }
                }
                if (!state.isLoading && state.localTracks.isEmpty() && state.onlineBySource.isEmpty() && state.previews.isEmpty() && state.error == null) {
                    item {
                        GlassCard(Modifier.fillMaxWidth(), contentPadding = 22.dp) {
                            Text("No matches found", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Try a different title, artist or album.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTrackRow(track: Track, favorite: Boolean, source: String, onClick: () -> Unit, onFavorite: (() -> Unit)?) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = 10.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CadenceArtwork(track.artworkUri, Modifier.size(54.dp), "${track.title} artwork", 12)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(track.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onFavorite != null) GlassIconButton(icon = if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, contentDescription = "Toggle favorite", selected = favorite, size = 38.dp, onClick = onFavorite)
        }
    }
}

@Composable
private fun SearchPreviewRow(preview: PreviewTrack, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = 10.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CadenceArtwork(preview.artworkUri, Modifier.size(54.dp), "Preview artwork", 12)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(preview.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(preview.artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${preview.provider.uppercase()} · PREVIEW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun PreviewTrack.toPreviewTrack(): Track {
    val identity = "${provider}:${externalId}"
    val hash = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray())
    val id = ByteBuffer.wrap(hash.copyOfRange(0, 8)).long and Long.MAX_VALUE
    return Track(id = id, uri = previewUrl, title = title, artist = artist, album = album.orEmpty(), albumId = 0L,
        durationMs = previewDurationMs, trackNumber = 0, dateAdded = 0L, filePath = "", artworkUri = artworkUri,
        source = TrackSourceIds.PREVIEW, externalId = externalId)
}