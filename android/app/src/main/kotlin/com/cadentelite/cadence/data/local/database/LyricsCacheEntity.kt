// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/local/database/LyricsCacheEntity.kt
// PURPOSE: Stores LRCLIB plain and synchronized lyrics locally with source metadata and expiration timestamps.

package com.cadentelite.cadence.data.local.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "lyrics_cache",
    indices = [
        Index(value = ["expiresAt"])
    ]
)
data class LyricsCacheEntity(
    @PrimaryKey
    val cacheKey: String,
    val trackTitle: String,
    val artistName: String,
    val albumName: String?,
    val durationMs: Long?,
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val source: String,
    val fetchedAt: Long,
    val expiresAt: Long
)
