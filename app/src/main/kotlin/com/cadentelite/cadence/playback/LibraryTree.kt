package com.cadentelite.cadence.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.cadentelite.cadence.di.AppContainer
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.intelligence.SmartMusic
import kotlinx.coroutines.flow.first

/** The browsable hierarchy shown by Android Auto and other media browsers. */
class LibraryTree(private val container: AppContainer) {
    private var lastListing: List<Track> = emptyList()

    fun folder(id: String, title: String, type: Int = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false).setMediaType(type).build(),
            )
            .build()

    val root = folder(ROOT, "Cadence")

    private suspend fun library() = container.libraryRepository.tracks.first()

    suspend fun children(parent: String): List<MediaItem> {
        fun leaves(tracks: List<Track>): List<MediaItem> {
            lastListing = tracks
            return tracks.map { it.toMediaItem(container.downloads.localUri(it)) }
        }
        return when {
            parent == ROOT -> listOf(
                folder("recent", "Recently Played"), folder("favorites", "Favorites"),
                folder("playlists", "Playlists", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
                folder("more", "Library"),
            )
            parent == "more" -> listOf(
                folder("albums", "Albums", MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS),
                folder("artists", "Artists", MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS),
                folder("songs", "Songs"), folder("downloads", "Downloads"),
            )
            parent == "recent" -> leaves(container.music.played.first().map { it.track }.take(50))
            parent == "favorites" -> leaves(container.music.favorites.first())
            parent == "songs" -> leaves(library())
            parent == "downloads" -> leaves(container.downloads.tracks.value)
            parent == "playlists" -> container.music.playlists.first().map { folder("playlist:${it.id}", it.name, MediaMetadata.MEDIA_TYPE_PLAYLIST) }
            parent == "albums" -> library().map { it.album }.distinct().sorted().map { folder("album:$it", it, MediaMetadata.MEDIA_TYPE_ALBUM) }
            parent == "artists" -> library().map { it.artist }.distinct().sorted().map { folder("artist:$it", it, MediaMetadata.MEDIA_TYPE_ARTIST) }
            parent.startsWith("playlist:") -> parent.substringAfter(':').toLongOrNull()?.let { leaves(container.music.playlistTracks(it).first()) }.orEmpty()
            parent.startsWith("album:") -> leaves(library().filter { it.album == parent.substringAfter(':') }.sortedBy { it.trackNumber })
            parent.startsWith("artist:") -> leaves(library().filter { it.artist == parent.substringAfter(':') })
            else -> emptyList()
        }
    }

    suspend fun search(query: String): List<Track> = SmartMusic.search(
        SmartMusic.parse(query),
        library(),
        container.music.favorites.first().map { it.mediaId }.toSet(),
        container.music.played.first(),
        System.currentTimeMillis() / 1000,
    ).take(100).also { lastListing = it }

    /** When a browser plays one leaf, queue its siblings so next/previous work. */
    fun expand(mediaId: String): Pair<List<Track>, Int>? {
        val index = lastListing.indexOfFirst { it.mediaId == mediaId }
        return if (index >= 0) lastListing to index else null
    }

    companion object { const val ROOT = "root" }
}
