// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/library/CollectionDetailScreen.kt
// PURPOSE: Shared album and artist detail UI backed by the device library tracks.

package com.cadentelite.cadence.features.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.core.designsystem.CadenceArtwork
import com.cadentelite.cadence.core.designsystem.CadencePageHeader
import com.cadentelite.cadence.core.designsystem.CadenceSectionHeading
import com.cadentelite.cadence.core.designsystem.GlassButton
import com.cadentelite.cadence.core.designsystem.GlassCard
import com.cadentelite.cadence.core.designsystem.GlassEmptyState
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.navigation.LocalBottomChromeInset

@Composable
fun CollectionDetailScreen(
    title: String,
    subtitle: String,
    tracks: List<Track>,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(bottom = LocalBottomChromeInset.current)) {
        CadencePageHeader(title = title, subtitle = subtitle, onBack = onBack)
        if (tracks.isEmpty()) {
            GlassEmptyState(
                title = "No tracks available",
                description = "Tracks from this collection will appear here when the library is scanned.",
                modifier = Modifier.fillMaxSize()
            )
            return@Column
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth(), contentPadding = 18.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CadenceArtwork(
                            uri = tracks.firstOrNull()?.artworkUri,
                            modifier = Modifier.size(112.dp),
                            description = "$title artwork",
                            radius = 20
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${tracks.size} tracks", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            GlassButton(
                                text = "Play collection",
                                icon = Icons.Outlined.PlayArrow,
                                onClick = { onPlayQueue(tracks, 0) }
                            )
                        }
                    }
                }
            }
            item { CadenceSectionHeading("Tracks", action = "${tracks.size} songs") }
            itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = 11.dp,
                    onClick = { onPlayQueue(tracks, index) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CadenceArtwork(
                            uri = track.artworkUri,
                            modifier = Modifier.size(52.dp),
                            description = "${track.title} artwork",
                            radius = 12
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(track.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text("${track.artist} · ${track.album}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
