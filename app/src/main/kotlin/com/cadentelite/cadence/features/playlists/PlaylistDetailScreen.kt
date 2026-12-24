// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/playlists/PlaylistDetailScreen.kt
// PURPOSE: Displays playlist tracks and provides searchable track addition, removal, ordering, and playlist playback.

package com.cadentelite.cadence.features.playlists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.core.designsystem.CadencePageHeader
import com.cadentelite.cadence.core.designsystem.GlassCard
import com.cadentelite.cadence.core.designsystem.CadenceArtwork
import com.cadentelite.cadence.navigation.LocalBottomChromeInset

@Composable
fun PlaylistDetailScreen(
    viewModel: PlaylistDetailViewModel,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredTracks = remember(
        state.availableTracks,
        searchQuery
    ) {
        val query = searchQuery.trim()

        if (query.isEmpty()) {
            state.availableTracks
        } else {
            state.availableTracks.filter { track ->
                track.title.contains(query, ignoreCase = true) ||
                    track.artist.contains(query, ignoreCase = true) ||
                    track.album.contains(query, ignoreCase = true)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {

        CadencePageHeader(
            title = state.playlist?.name ?: "Playlist",
            subtitle = "Your collection",
            onBack = onBack
        )

        if (state.isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Loading playlist...")
            }
            return@Column
        }

        if (state.playlist == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Playlist not found.",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            return@Column
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${state.tracks.size} tracks",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )

            TextButton(
                onClick = {
                    searchQuery = ""
                    showAddDialog = true
                }
            ) {
                Text("Add tracks")
            }

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                enabled = state.tracks.isNotEmpty(),
                onClick = {
                    onPlayQueue(state.tracks, 0)
                }
            ) {
                Text("Play")
            }
        }

        if (state.tracks.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "This playlist is empty.",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    "Add tracks from your library to get started.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(onClick = {
                    showAddDialog = true
                }) {
                    Text("Add tracks")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    bottom = LocalBottomChromeInset.current + 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(
                    items = state.tracks,
                    key = { _, track -> track.id }
                ) { index, track ->

                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 5.dp),
                        contentPadding = 12.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CadenceArtwork(
                                uri = track.artworkUri,
                                modifier = Modifier.size(54.dp),
                                description = "${track.title} artwork",
                                radius = 13
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onPlayQueue(state.tracks, index) }
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Text(
                                    "${track.artist} · ${track.album}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                TextButton(
                                    enabled = index > 0,
                                    onClick = { viewModel.moveTrack(index, index - 1) }
                                ) { Text("Move up") }
                                TextButton(
                                    enabled = index < state.tracks.lastIndex,
                                    onClick = { viewModel.moveTrack(index, index + 1) }
                                ) { Text("Move down") }
                                TextButton(onClick = { viewModel.removeTrack(track.id) }) {
                                    Text("Remove")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
            },
            title = {
                Text("Add tracks")
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = {
                            Text("Search songs, artists, albums")
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    if (filteredTracks.isEmpty()) {
                        Text(
                            "No available tracks found.",
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 360.dp)
                        ) {
                            items(
                                items = filteredTracks,
                                key = { it.id }
                            ) { track ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            track.title,
                                            style = MaterialTheme.typography.bodyMedium
                                        )

                                        Text(
                                            track.artist,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    TextButton(
                                        onClick = {
                                            viewModel.addTrack(track)
                                        }
                                    ) {
                                        Text("Add")
                                    }
                                }

                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                        searchQuery = ""
                    }
                ) {
                    Text("Done")
                }
            }
        )
    }
}
