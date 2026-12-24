// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/nowplaying/MiniPlayer.kt
// PURPOSE: Provides a compact floating Haze-backed liquid-glass MiniPlayer with artwork, track metadata, Now Playing access and previous/play-pause/next controls.
package com.cadentelite.cadence.features.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cadentelite.cadence.core.designsystem.CadenceRadii
import com.cadentelite.cadence.core.designsystem.CadenceSize
import com.cadentelite.cadence.core.designsystem.CadenceSpacing
import com.cadentelite.cadence.core.designsystem.GlassChromeContainer
import com.cadentelite.cadence.core.designsystem.GlassIconButton
import com.cadentelite.cadence.domain.model.PlayerUiState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect

@Composable
fun MiniPlayer(
    state: PlayerUiState,
    hazeState: HazeState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit
) {
    val track = state.currentTrack ?: return
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat())
            .coerceIn(0f, 1f)
    } else {
        0f
    }

    val hazeBackground = MaterialTheme.colorScheme.surface.copy(alpha = 0.12f)
    GlassChromeContainer(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CadenceSpacing.Screen)
            .hazeEffect(hazeState) {
                blurRadius = 22.dp
                noiseFactor = 0f
                backgroundColor = hazeBackground
            },
        shape = RoundedCornerShape(CadenceRadii.Xl),
        contentPadding = CadenceSpacing.Md
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(CadenceSpacing.Xs)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CadenceSpacing.Xxs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(CadenceRadii.Md))
                        .clickable(onClick = onOpenNowPlaying)
                        .padding(vertical = CadenceSpacing.Xxs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(CadenceRadii.Md))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!track.artworkUri.isNullOrBlank()) {
                            AsyncImage(
                                model = track.artworkUri,
                                contentDescription = "${track.title} artwork",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(CadenceSize.IconLg)
                            )
                        }
                    }

                    Spacer(Modifier.width(CadenceSpacing.Sm))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(
                            CadenceSpacing.Xxs
                        )
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(CadenceSpacing.Xxs))

                GlassIconButton(
                    icon = Icons.Outlined.ExpandLess,
                    contentDescription = "Open Now Playing",
                    size = 36.dp,
                    iconSize = CadenceSize.IconMd,
                    onClick = onOpenNowPlaying
                )

                Spacer(Modifier.width(CadenceSpacing.Xs))

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
                        )
                )

                Spacer(Modifier.width(CadenceSpacing.Xs))

                GlassIconButton(
                    icon = Icons.Filled.SkipPrevious,
                    contentDescription = "Previous track",
                    size = 36.dp,
                    iconSize = CadenceSize.IconSm,
                    onClick = onSkipPrevious
                )

                Spacer(Modifier.width(CadenceSpacing.Xxs))

                GlassIconButton(
                    icon = if (state.isPlaying) {
                        Icons.Filled.Pause
                    } else {
                        Icons.Filled.PlayArrow
                    },
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    size = CadenceSize.ControlLg,
                    iconSize = CadenceSize.IconLg,
                    selected = true,
                    onClick = onTogglePlayPause
                )

                Spacer(Modifier.width(CadenceSpacing.Xxs))

                GlassIconButton(
                    icon = Icons.Filled.SkipNext,
                    contentDescription = "Next track",
                    size = 36.dp,
                    iconSize = CadenceSize.IconSm,
                    onClick = onSkipNext
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CadenceSpacing.Xs)
                    .height(2.dp)
                    .clip(RoundedCornerShape(CadenceRadii.Pill)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(
                    alpha = 0.12f
                )
            )
        }
    }
}
