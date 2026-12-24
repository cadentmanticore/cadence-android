// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/source/MusicSourceRegistry.kt
// PURPOSE: Registers music-source implementations and provides stable lookup without enabling providers or triggering network work.

package com.cadentelite.cadence.data.source

import com.cadentelite.cadence.domain.source.MusicSource

class MusicSourceRegistry(sources: List<MusicSource>) {
    private val registeredSources: Map<String, MusicSource>

    init {
        val duplicateIds = sources
            .groupBy { it.sourceId }
            .filterValues { it.size > 1 }
            .keys

        require(duplicateIds.isEmpty()) {
            "Music source IDs must be unique: ${duplicateIds.joinToString()}"
        }

        registeredSources = sources.associateBy { it.sourceId }
    }

    /** Returns registered sources in their original registration order. */
    val sources: List<MusicSource> = sources.toList()

    fun get(sourceId: String): MusicSource? =
        registeredSources[sourceId]

    fun require(sourceId: String): MusicSource =
        get(sourceId)
            ?: error("Music source is not registered: $sourceId")

    fun contains(sourceId: String): Boolean =
        sourceId in registeredSources
}
