// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/nowplaying/LyricsPanel.kt
// PURPOSE: Displays plain LRCLIB lyrics or timestamp-synchronized LRC lines with basic current-line highlighting.

package com.cadentelite.cadence.features.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.enrichment.lrclib.TrackLyrics
import com.cadentelite.cadence.core.designsystem.GlassCard

private data class TimedLyricLine(
    val timestampMs: Long,
    val text: String
)

@Composable
fun LyricsPanel(
    lyrics: TrackLyrics?,
    positionMs: Long,
    isLoading: Boolean,
    error: String?,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 20.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Lyrics",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            when {
                isLoading -> {
                    CircularProgressIndicator()
                    Text(
                        text = "Finding lyrics…",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                lyrics == null -> {
                    Text(
                        text = error ?: "Lyrics aren't available for this track.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                !lyrics.syncedLyrics.isNullOrBlank() -> {
                    SyncedLyrics(lrc = lyrics.syncedLyrics, positionMs = positionMs)
                }

                !lyrics.plainLyrics.isNullOrBlank() -> {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        item {
                            Text(
                                text = lyrics.plainLyrics,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }

                else -> {
                    Text(text = "No lyrics available.", style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (lyrics != null) {
                Text(
                    text = "Source: ${lyrics.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SyncedLyrics(lrc: String, positionMs: Long) {
    val lines = remember(lrc) { parseLrc(lrc) }
    val activeIndex = lines.indexOfLast { it.timestampMs <= positionMs }

    LazyColumn(
        modifier = Modifier.heightIn(max = 440.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        itemsIndexed(lines) { index, line ->
            val active = index == activeIndex
            Text(
                text = line.text,
                style = if (active) MaterialTheme.typography.titleMedium
                        else MaterialTheme.typography.bodyLarge,
                color = if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

private fun parseLrc(lrc: String): List<TimedLyricLine> {
    val timestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

    return lrc
        .lineSequence()
        .flatMap { rawLine ->
            val timestamps = timestampRegex.findAll(rawLine).toList()
            val text = timestampRegex.replace(rawLine, "").trim()

            if (timestamps.isEmpty() || text.isEmpty()) {
                emptySequence()
            } else {
                timestamps.asSequence().map { match ->
                    val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                    val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                    val fractionText = match.groupValues[3]
                    val fractionMs = when (fractionText.length) {
                        1 -> fractionText.toLongOrNull()?.times(100L) ?: 0L
                        2 -> fractionText.toLongOrNull()?.times(10L) ?: 0L
                        3 -> fractionText.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                    TimedLyricLine(
                        timestampMs = minutes * 60_000L + seconds * 1_000L + fractionMs,
                        text = text
                    )
                }
            }
        }
        .sortedBy { it.timestampMs }
        .toList()
}
