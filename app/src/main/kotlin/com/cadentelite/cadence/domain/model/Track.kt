// FILE: app/src/main/kotlin/com/cadentelite/cadence/domain/model/Track.kt
// PURPOSE: Represents a playable Cadence track while preserving compatibility with existing local Track mappers.

package com.cadentelite.cadence.domain.model

/** Stable identifiers used by the unified music-source model. */
object TrackSourceIds {
    const val LOCAL = "local"
    const val RADIO_BROWSER = "radio_browser"
    const val INTERNET_ARCHIVE = "internet_archive"
    const val AUDIUS = "audius"
    const val SUBSONIC = "subsonic"
    const val JAMENDO = "jamendo"
    const val PREVIEW = "preview"
    const val JELLYFIN = "jellyfin"
    const val YOUTUBE = "youtube"
}

@kotlinx.serialization.Serializable
data class Track(
    val id: Long,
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
    /** Provider identity. Existing constructors continue to represent local tracks. */
    val source: String = TrackSourceIds.LOCAL,
    /** Provider-owned identifier, when the track originates outside the local library. */
    val externalId: String? = null,
    val genre: String = "",
) {
    /**
     * Stable Media3 identity for this track.
     *
     * Local tracks deliberately retain the existing id.toString() identity.
     * Future online tracks must use a source-prefixed identity to prevent
     * collisions between providers that expose the same external ID.
     * PlayerConnection continues using id.toString() for local playback today.
     */
    val mediaId: String
        get() = if (source == TrackSourceIds.LOCAL) {
            id.toString()
        } else {
            "$source:${externalId ?: id}"
        }
}

/** Database key. Online tracks get a stable negative id so they never collide with MediaStore ids. */
val Track.persistentId: Long
    get() = if (source == TrackSourceIds.LOCAL) id else -(fnv64(mediaId) and Long.MAX_VALUE) - 1

fun fnv64(text: String): Long {
    var hash = -3750763034362895579L
    for (c in text) {
        hash = (hash xor c.code.toLong()) * 1099511628211L
    }
    return hash
}
