package com.cadentelite.cadence.data.local.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: Long,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val trackNumber: Int,
    val dateAdded: Long,
    val filePath: String,
    val artworkUri: String?,
    @androidx.room.ColumnInfo(defaultValue = "local") val source: String = "local",
    val externalId: String? = null,
    @androidx.room.ColumnInfo(defaultValue = "") val genre: String = "",
)
