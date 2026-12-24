// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/playlists/PlaylistsScreen.kt
// PURPOSE: Applies Cadence glass components to playlist browsing and creation while retaining existing ViewModel operations, dialog behavior, playlist IDs, and navigation callbacks.

package com.cadentelite.cadence.features.playlists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.core.designsystem.CadenceSpacing
import com.cadentelite.cadence.core.designsystem.CadencePageHeader
import com.cadentelite.cadence.core.designsystem.GlassButton
import com.cadentelite.cadence.core.designsystem.GlassCard
import com.cadentelite.cadence.core.designsystem.GlassEmptyState
import com.cadentelite.cadence.navigation.LocalBottomChromeInset

@Composable
fun PlaylistsScreen(
    viewModel: PlaylistsViewModel,
    onOpenPlaylist: (Long) -> Unit,
    onBack: () -> Unit
) {
    val playlists by viewModel.playlists.collectAsState()

    var showCreateDialog by remember { mutableStateOf(false) }
    var playlistName by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        CadencePageHeader(
            title = "Playlists",
            subtitle = "Your music, organized your way",
            onBack = onBack,
            trailing = {
                GlassButton(
                    text = "New",
                    onClick = { playlistName = ""; showCreateDialog = true }
                )
            }
        )

        if (playlists.isEmpty()) {
            GlassEmptyState(
                title = "No playlists yet",
                description = "Create a playlist to organize your music.",
                modifier = Modifier.fillMaxSize(),
                action = {
                    GlassButton(
                        text = "Create playlist",
                        onClick = {
                            playlistName = ""
                            showCreateDialog = true
                        }
                    )
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = CadenceSpacing.Screen,
                    vertical = CadenceSpacing.Sm + LocalBottomChromeInset.current
                ),
                verticalArrangement = Arrangement.spacedBy(CadenceSpacing.Sm)
            ) {
                items(
                    items = playlists,
                    key = { it.id }
                ) { playlist ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = CadenceSpacing.Md,
                        onClick = {
                            onOpenPlaylist(playlist.id)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(
                                    CadenceSpacing.Xxs
                                )
                            ) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Text(
                                    text = "Open playlist",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.width(CadenceSpacing.Sm))

                            TextButton(
                                onClick = {
                                    viewModel.deletePlaylist(playlist.id)
                                }
                            ) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
            },
            title = {
                Text("New playlist")
            },
            text = {
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = {
                        playlistName = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = {
                        Text("Playlist name")
                    },
                    placeholder = {
                        Text("Enter a name")
                    }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = playlistName.isNotBlank(),
                    onClick = {
                        viewModel.createPlaylist(playlistName)
                        playlistName = ""
                        showCreateDialog = false
                    }
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreateDialog = false
                        playlistName = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
