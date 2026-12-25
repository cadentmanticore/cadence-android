// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/local/database/FavoriteEntity.kt
// PURPOSE: Stores favorited tracks. Deleting a track automatically removes its favorite record.

package com.cadentelite.cadence.data.local.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "favorites",
    foreignKeys = [
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FavoriteEntity(
    @PrimaryKey
    val trackId: Long,
    val addedAt: Long
)
