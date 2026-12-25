// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/local/database/AppDatabase.kt
// PURPOSE: Preserves all existing Room entities and migrations 1-to-2, 2-to-3, and 3-to-4 (enrichment cache + lyrics cache).

package com.cadentelite.cadence.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackEntity::class,
        AlbumEntity::class,
        ArtistEntity::class,
        TrackFtsEntity::class,
        FavoriteEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        TrackPlayStatsEntity::class,
        EnrichmentCacheEntity::class,
        LyricsCacheEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cadenceDao(): CadenceDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `favorites` (
                        `trackId` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`),
                        FOREIGN KEY(`trackId`) REFERENCES `tracks`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `playlists` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `playlist_tracks` (
                        `playlistId` INTEGER NOT NULL,
                        `trackId` INTEGER NOT NULL,
                        `position` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`, `trackId`),
                        FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`trackId`) REFERENCES `tracks`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS `index_playlist_tracks_trackId`
                    ON `playlist_tracks` (`trackId`)
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `track_play_stats` (
                        `trackId` INTEGER NOT NULL,
                        `playCount` INTEGER NOT NULL,
                        `totalListeningMs` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER,
                        PRIMARY KEY(`trackId`),
                        FOREIGN KEY(`trackId`) REFERENCES `tracks`(`id`)
                            ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS `index_track_play_stats_lastPlayedAt`
                    ON `track_play_stats` (`lastPlayedAt`)
                """.trimIndent())
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `enrichment_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `provider` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `externalId` TEXT NOT NULL,
                        `metadataJson` TEXT NOT NULL,
                        `fetchedAt` INTEGER NOT NULL,
                        `expiresAt` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS `index_enrichment_cache_provider_entityType`
                    ON `enrichment_cache` (`provider`, `entityType`)
                """.trimIndent())
                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS `index_enrichment_cache_expiresAt`
                    ON `enrichment_cache` (`expiresAt`)
                """.trimIndent())
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `lyrics_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `trackTitle` TEXT NOT NULL,
                        `artistName` TEXT NOT NULL,
                        `albumName` TEXT,
                        `durationMs` INTEGER,
                        `syncedLyrics` TEXT,
                        `plainLyrics` TEXT,
                        `source` TEXT NOT NULL,
                        `fetchedAt` INTEGER NOT NULL,
                        `expiresAt` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE INDEX IF NOT EXISTS `index_lyrics_cache_expiresAt`
                    ON `lyrics_cache` (`expiresAt`)
                """.trimIndent())
            }
        }

        /** Lets favorites, playlists and history hold online tracks, and adds genres. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tracks` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'local'")
                db.execSQL("ALTER TABLE `tracks` ADD COLUMN `externalId` TEXT")
                db.execSQL("ALTER TABLE `tracks` ADD COLUMN `genre` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                "cadence.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
    }
}
