package com.cadentelite.cadence.features.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.cadentelite.cadence.core.designsystem.CadenceArtwork
import com.cadentelite.cadence.core.designsystem.CadenceMetaLabel
import com.cadentelite.cadence.core.designsystem.CadenceSpacing
import com.cadentelite.cadence.core.designsystem.GlassCard
import com.cadentelite.cadence.core.designsystem.GlassIconButton
import com.cadentelite.cadence.domain.model.Track

@Composable
fun NowPlayingScreen(viewModel: PlayerViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val queueState by viewModel.queueState.collectAsState()
    val lyricsState by viewModel.lyricsState.collectAsState()
    val track = state.currentTrack
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showLyricsPanel by remember { mutableStateOf(false) }
    var artworkSwipe by remember { mutableFloatStateOf(0f) }

    Box(Modifier.fillMaxSize()) {
        if (!track?.artworkUri.isNullOrBlank()) {
            val backdropBlur = if (Build.VERSION.SDK_INT >= 31) Modifier.blur(42.dp) else Modifier
            AsyncImage(
                model = track?.artworkUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().then(backdropBlur).graphicsLayer { alpha = 0.26f }
            )
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.20f), Color.Transparent, Color.Black.copy(alpha = 0.34f)))))
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(icon = Icons.Outlined.ArrowBack, contentDescription = "Back", onClick = onBack)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CadenceMetaLabel("Cadence player")
                Text("Now Playing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            GlassIconButton(icon = Icons.Outlined.QueueMusic, contentDescription = "Open queue", onClick = { showQueueSheet = true })
        }

        if (track == null) {
            Spacer(Modifier.weight(1f))
            Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(54.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Text("Nothing playing", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Choose a track from your library or search.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(0.88f).aspectRatio(1f)
                        .clip(RoundedCornerShape(30.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF111319), Color(0xFF3B414D), Color(0xFF08090C))))
                        .pointerInput(track.mediaId) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, amount ->
                                    artworkSwipe += amount
                                },
                                onDragEnd = {
                                    if (artworkSwipe < -80f) viewModel.skipNext()
                                    if (artworkSwipe > 80f) viewModel.skipPrevious()
                                    artworkSwipe = 0f
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (!track.artworkUri.isNullOrBlank()) {
                        AsyncImage(
                            model = track.artworkUri,
                            contentDescription = "${track.title} album artwork",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CadenceArtwork(uri = null, modifier = Modifier.fillMaxSize(), radius = 30)
                    }
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.22f)))))
                }

                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(track.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        GlassIconButton(icon = Icons.Outlined.MoreHoriz, contentDescription = "More track options", size = 44.dp, onClick = { showQueueSheet = true })
                    }
                    Text(
                        "${track.album.ifBlank { "Unknown album" }}  ·  ${track.source.replace('_', ' ').uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val maxValue = state.durationMs.coerceAtLeast(1L).toFloat()
                val currentValue = if (dragging) dragValue else state.positionMs.toFloat()
                Column(Modifier.fillMaxWidth()) {
                    Slider(
                        value = currentValue.coerceIn(0f, maxValue),
                        onValueChange = { dragging = true; dragValue = it },
                        onValueChangeFinished = { dragging = false; viewModel.seekTo(dragValue.toLong()) },
                        valueRange = 0f..maxValue
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatTime(currentValue.toLong()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatTime(state.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = viewModel::toggleShuffle) {
                        Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle", tint = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = viewModel::skipPrevious) { Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(32.dp)) }
                    Box(
                        Modifier.size(70.dp).clip(RoundedCornerShape(26.dp))
                            .background(MaterialTheme.colorScheme.onSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(onClick = viewModel::togglePlayPause, modifier = Modifier.size(66.dp)) {
                            Icon(if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = if (state.isPlaying) "Pause" else "Play", tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(38.dp))
                        }
                    }
                    IconButton(onClick = viewModel::skipNext) { Icon(Icons.Filled.SkipNext, contentDescription = "Next", modifier = Modifier.size(32.dp)) }
                    IconButton(onClick = viewModel::cycleRepeatMode) {
                        Icon(Icons.Filled.Repeat, contentDescription = "Repeat", tint = if (state.repeatMode != 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassCard(Modifier.weight(1f), contentPadding = 12.dp, onClick = { showLyricsPanel = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Lyrics", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 7.dp))
                        }
                    }
                    GlassCard(Modifier.weight(1f), contentPadding = 12.dp, onClick = { showQueueSheet = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Outlined.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Queue", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 7.dp))
                        }
                    }
                }
            }
        }
    }
    }

    if (showLyricsPanel && track != null) {
        Dialog(onDismissRequest = { showLyricsPanel = false }) {
            LyricsPanel(
                lyrics = lyricsState.lyrics.takeIf { lyricsState.trackMediaId == track.mediaId },
                positionMs = state.positionMs,
                isLoading = lyricsState.isLoading && lyricsState.trackMediaId == track.mediaId,
                error = lyricsState.error.takeIf { lyricsState.trackMediaId == track.mediaId },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
    if (showQueueSheet) {
        QueueSheet(
            state = queueState,
            onSelectIndex = viewModel::seekToQueueIndex,
            onRemove = viewModel::removeQueueItem,
            onMove = viewModel::reorderQueueItem,
            onClear = viewModel::clearQueue,
            onDismiss = { showQueueSheet = false }
        )
    }
}

private fun formatTime(ms: Long): String {
    val seconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
