// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/repository/FavoritesRepository.kt
// PURPOSE: Provides reactive favorite tracks and operations for adding, removing, and checking favorites.

package com.cadentelite.cadence.data.repository

import com.cadentelite.cadence.core.dispatchers.DispatcherProvider
import com.cadentelite.cadence.data.local.database.AppDatabase
import com.cadentelite.cadence.data.local.database.FavoriteEntity
import com.cadentelite.cadence.data.local.database.TrackEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class FavoritesRepository(
    database: AppDatabase,
    private val dispatchers: DispatcherProvider
) {
    private val dao = database.cadenceDao()

    val favorites: Flow<List<FavoriteEntity>> =
        dao.observeFavorites()
            .flowOn(dispatchers.io)

    val favoriteTracks: Flow<List<TrackEntity>> =
        dao.observeFavoriteTracks()
            .flowOn(dispatchers.io)

    fun isFavorite(trackId: Long): Flow<Boolean> =
        dao.observeIsFavorite(trackId)
            .flowOn(dispatchers.io)

    suspend fun addFavorite(
        trackId: Long,
        addedAt: Long
    ) = withContext(dispatchers.io) {
        dao.addFavorite(
            FavoriteEntity(
                trackId = trackId,
                addedAt = addedAt
            )
        )
    }

    suspend fun removeFavorite(trackId: Long) =
        withContext(dispatchers.io) {
            dao.removeFavorite(trackId)
        }

    suspend fun clearFavorites() =
        withContext(dispatchers.io) {
            dao.clearFavorites()
        }
}
