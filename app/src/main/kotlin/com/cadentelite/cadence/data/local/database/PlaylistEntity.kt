// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/local/database/PlaylistEntity.kt
// PURPOSE: Stores user-created playlists and their creation/update timestamps.

package com.cadentelite.cadence.data.local.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long
)
