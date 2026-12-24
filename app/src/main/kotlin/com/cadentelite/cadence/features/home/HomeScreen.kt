package com.cadentelite.cadence.features.home

import java.time.LocalTime
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadentelite.cadence.core.designsystem.CadenceArtwork
import com.cadentelite.cadence.core.designsystem.CadenceMark
import com.cadentelite.cadence.core.designsystem.CadenceMetaLabel
import com.cadentelite.cadence.core.designsystem.CadenceSectionHeading
import com.cadentelite.cadence.core.designsystem.CadenceSpacing
import com.cadentelite.cadence.core.designsystem.GlassCard
import com.cadentelite.cadence.core.designsystem.GlassIconButton
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.navigation.LocalBottomChromeInset

@Composable
fun HomeScreen(
    onOpenFavorites: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenHistory: () -> Unit,
    currentTrack: Track? = null,
    isPlaying: Boolean = false,
    recentTracks: List<Track> = emptyList(),
    onPlayQueue: (List<Track>, Int) -> Unit = { _, _ -> },
    onOpenNowPlaying: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenLibrary: () -> Unit = {}
) {
    val bottomInset = LocalBottomChromeInset.current
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomInset + 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CadenceMark(size = 46.dp)
                Spacer(Modifier.width(11.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("Cadence", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
                    Text("FEEL THE MUSIC", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.3.sp)
                }
                GlassIconButton(icon = Icons.Outlined.Search, contentDescription = "Search music", onClick = onOpenSearch)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(greeting, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Let the music flow.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                shape = RoundedCornerShape(26.dp), contentPadding = 0.dp, onClick = onOpenNowPlaying
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Color(0xFF0B0C10), Color(0xFF20232B), Color(0xFF08090C))))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CadenceMetaLabel("Now playing", Modifier.weight(1f))
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = Color.White.copy(alpha = 0.8f))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CadenceArtwork(
                                uri = currentTrack?.artworkUri,
                                modifier = Modifier.size(112.dp),
                                description = "Current track artwork",
                                radius = 20
                            )
                            Spacer(Modifier.width(15.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    currentTrack?.title ?: "Your sound, uninterrupted.",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    currentTrack?.artist ?: "A quieter way to explore music",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.70f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    if (currentTrack == null) "OPEN YOUR PLAYER" else if (isPlaying) "NOW PLAYING  ·  TAP TO OPEN" else "PAUSED  ·  TAP TO OPEN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.62f),
                                    letterSpacing = 1.0.sp
                                )
                            }
                        }
                        Box(
                            Modifier.fillMaxWidth().height(1.dp)
                                .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.52f), Color.Transparent)))
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("A room for every rhythm", modifier = Modifier.weight(1f), color = Color.White.copy(alpha = 0.74f), style = MaterialTheme.typography.labelMedium)
                            Text("OPEN PLAYER", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        item {
            CadenceSectionHeading("Your shortcuts")
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Shortcut("Favorites", Icons.Outlined.FavoriteBorder, onOpenFavorites, Modifier.weight(1f))
                Shortcut("Playlists", Icons.Outlined.PlaylistPlay, onOpenPlaylists, Modifier.weight(1f))
                Shortcut("History", Icons.Outlined.History, onOpenHistory, Modifier.weight(1f))
                Shortcut("Library", Icons.Outlined.LibraryMusic, onOpenLibrary, Modifier.weight(1f))
            }
        }
        item {
            CadenceSectionHeading("Recently added", action = "Library", onAction = onOpenLibrary)
        }
        if (recentTracks.isEmpty()) {
            item {
                GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                    Text("Your library is ready when you are.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Scan your device music from Library to see albums and songs here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    itemsIndexed(recentTracks.take(12), key = { _, track -> track.mediaId }) { index, track ->
                        Column(
                            modifier = Modifier.width(132.dp).clip(RoundedCornerShape(18.dp)).clickable { onPlayQueue(recentTracks, index) },
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            CadenceArtwork(uri = track.artworkUri, modifier = Modifier.fillMaxWidth().height(132.dp), description = "${track.title} artwork", radius = 18)
                            Text(track.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        item {
            CadenceSectionHeading("Make it yours")
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 16.dp, onClick = onOpenSearch) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Find your next repeat.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Search your device and connected catalogs.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    GlassIconButton(icon = Icons.Outlined.Search, contentDescription = "Search", onClick = onOpenSearch)
                }
            }
        }
    }
}

@Composable
private fun Shortcut(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier, contentPadding = 9.dp, onClick = onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}
