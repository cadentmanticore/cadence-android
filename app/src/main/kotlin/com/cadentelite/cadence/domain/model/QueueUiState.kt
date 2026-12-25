// FILE: app/src/main/kotlin/com/cadentelite/cadence/domain/model/QueueUiState.kt
// PURPOSE: Exposes the ordered Media3 queue and the current item's index for queue consumers.

package com.cadentelite.cadence.domain.model

data class QueueUiState(
    val tracks: List<Track> = emptyList(),
    val currentIndex: Int = -1
)
