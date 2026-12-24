// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/history/ListeningHistoryScreen.kt
// PURPOSE: Displays recently played tracks, their play counts, accumulated listening time, and playback actions.

package com.cadentelite.cadence.features.history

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.core.designsystem.CadencePageHeader
import com.cadentelite.cadence.core.designsystem.CadenceArtwork
import com.cadentelite.cadence.core.designsystem.GlassCard
import com.cadentelite.cadence.core.designsystem.GlassButton
import com.cadentelite.cadence.navigation.LocalBottomChromeInset
import java.text.DateFormat
import java.util.Date

@Composable
fun ListeningHistoryScreen(
    viewModel: ListeningHistoryViewModel,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onBack: () -> Unit
) {
    val history by viewModel.history.collectAsState()

    val tracks = history.map { it.track }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        CadencePageHeader(
            title = "Listening History",
            subtitle = "Your recent listening",
            onBack = onBack
        )

        if (history.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No listening history yet.",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.padding(4.dp))

                Text(
                    text = "Tracks will appear here after they meet the play-count qualification.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    bottom = LocalBottomChromeInset.current + 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${history.size} tracks",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )

                        GlassButton(
                            text = "Play all",
                            enabled = tracks.isNotEmpty(),
                            onClick = { onPlayQueue(tracks, 0) }
                        )
                    }
                }

                itemsIndexed(
                    items = history,
                    key = { _, item -> item.track.id }
                ) { index, item ->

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
                                uri = item.track.artworkUri,
                                modifier = Modifier.size(58.dp),
                                description = "${item.track.title} artwork",
                                radius = 14
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onPlayQueue(tracks, index) },
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = item.track.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${item.track.artist} · ${item.track.album}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${item.playCount} plays · ${formatListeningTime(item.totalListeningMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                item.lastPlayedAt?.let { timestamp ->
                                    Text(
                                        text = "Last played · ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestamp))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(onClick = { onPlayQueue(tracks, index) }) {
                                Text("Play")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatListeningTime(milliseconds: Long): String {
    val totalSeconds = milliseconds.coerceAtLeast(0L) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L

    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m"
        else -> "${totalSeconds}s"
    }
}
