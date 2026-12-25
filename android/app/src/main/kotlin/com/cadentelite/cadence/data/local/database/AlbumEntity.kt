package com.cadentelite.cadence.data.local.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val artist: String,
    val trackCount: Int,
    val artworkUri: String?
)
