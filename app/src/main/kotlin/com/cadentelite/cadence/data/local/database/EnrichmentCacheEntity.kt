// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/local/database/EnrichmentCacheEntity.kt
// PURPOSE: Stores normalized MusicBrainz and Cover Art Archive enrichment responses in Room with expiration support.

package com.cadentelite.cadence.data.local.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "enrichment_cache",
    indices = [
        Index(value = ["provider", "entityType"]),
        Index(value = ["expiresAt"])
    ]
)
data class EnrichmentCacheEntity(
    @PrimaryKey
    val cacheKey: String,
    val provider: String,
    val entityType: String,
    val externalId: String,
    val metadataJson: String,
    val fetchedAt: Long,
    val expiresAt: Long
)
