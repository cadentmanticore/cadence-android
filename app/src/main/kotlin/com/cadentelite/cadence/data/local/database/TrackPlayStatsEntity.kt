// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/local/database/TrackPlayStatsEntity.kt
// PURPOSE: Stores per-track play counts, accumulated listening time, and most recent play timestamp.

package com.cadentelite.cadence.data.local.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "track_play_stats",
    foreignKeys = [
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["lastPlayedAt"])
    ]
)
data class TrackPlayStatsEntity(
    @PrimaryKey
    val trackId: Long,
    val playCount: Int,
    val totalListeningMs: Long,
    val lastPlayedAt: Long?
)
