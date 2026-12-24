// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/favorites/FavoritesScreen.kt
// PURPOSE: Integrates the shared glass design system into Favorites while preserving favorite observation, removal, queue playback, and back navigation.

package com.cadentelite.cadence.features.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.core.designsystem.CadenceSpacing
import com.cadentelite.cadence.core.designsystem.CadencePageHeader
import com.cadentelite.cadence.core.designsystem.GlassButton
import com.cadentelite.cadence.core.designsystem.GlassCard
import com.cadentelite.cadence.core.designsystem.GlassEmptyState
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.navigation.LocalBottomChromeInset

@Composable
fun FavoritesScreen(
    viewModel: FavoritesViewModel,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onBack: () -> Unit
) {
    val tracks by viewModel.favoriteTracks.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        CadencePageHeader(
            title = "Favorites",
            subtitle = "${tracks.size} saved tracks",
            onBack = onBack
        )

        if (tracks.isEmpty()) {
            GlassEmptyState(
                title = "No favorite songs yet",
                description = "Add songs to your favorites from Library or Search.",
                modifier = Modifier.fillMaxSize()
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
                item(key = "favorites_play_all") {
                    GlassButton(
                        text = "Play all",
                        enabled = tracks.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            onPlayQueue(tracks, 0)
                        }
                    )
                }

                itemsIndexed(
                    items = tracks,
                    key = { _, track -> track.id }
                ) { index, track ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = CadenceSpacing.Md
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = CadenceSpacing.Xs)
                                    .then(
                                        Modifier
                                    ),
                                verticalArrangement = Arrangement.spacedBy(
                                    CadenceSpacing.Xxs
                                )
                            ) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )

                                Text(
                                    text = "${track.artist} · ${track.album}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }

                            Spacer(Modifier.width(CadenceSpacing.Sm))

                            GlassButton(
                                text = "Play",
                                onClick = {
                                    onPlayQueue(tracks, index)
                                }
                            )

                            Spacer(Modifier.width(CadenceSpacing.Xs))

                            TextButton(
                                onClick = {
                                    viewModel.removeFavorite(track.id)
                                }
                            ) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }
        }
    }
}
