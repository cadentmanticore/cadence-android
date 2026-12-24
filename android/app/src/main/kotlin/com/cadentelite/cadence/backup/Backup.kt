package com.cadentelite.cadence.backup

import com.cadentelite.cadence.di.AppContainer
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.settings.CadenceJson
import com.cadentelite.cadence.settings.Settings
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
data class BackupPlaylist(val name: String, val tracks: List<Track>)

@Serializable
data class BackupFile(
    val format: String = "cadence-backup",
    val version: Int = 1,
    val settings: Settings,
    val favorites: List<Track> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList(),
)

object Backup {
    suspend fun create(app: AppContainer): String {
        val playlists = app.music.playlists.first().map { BackupPlaylist(it.name, app.music.playlistTracks(it.id).first()) }
        return CadenceJson.encodeToString(BackupFile(settings = app.settings.value, favorites = app.music.favorites.first(), playlists = playlists))
    }

    fun parse(text: String): BackupFile {
        val file = CadenceJson.decodeFromString<BackupFile>(text)
        require(file.format == "cadence-backup" && file.version == 1) { "Not a Cadence backup" }
        return file
    }

    suspend fun restore(app: AppContainer, text: String): String {
        val file = parse(text)
        // A backup must not silently weaken security choices made on this device.
        app.settings.update { current -> file.settings.copy(privacy = current.privacy, onboarded = true) }
        val favorites = app.music.favorites.first().map { it.mediaId }.toSet()
        file.favorites.filter { it.mediaId !in favorites }.forEach { app.music.toggleFavorite(it) }
        val existing = app.music.playlists.first().map { it.name }.toSet()
        val fresh = file.playlists.filter { it.name !in existing }
        fresh.forEach { app.music.createPlaylist(it.name, it.tracks) }
        return "Restored settings, ${file.favorites.size} favorites and ${fresh.size} playlists"
    }
}
