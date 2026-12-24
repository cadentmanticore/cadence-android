package com.cadentelite.cadence.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.settings.CadenceJson
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.encodeToString

/** Tracks currently known to the player, so stream URLs can be resolved lazily. */
object TrackRegistry {
    private val tracks = ConcurrentHashMap<String, Track>()
    fun put(track: Track) { tracks[track.mediaId] = track }
    fun get(mediaId: String): Track? = tracks[mediaId]
}

private const val EXTRA_TRACK = "cadence.track"

fun artworkUriFor(track: Track): Uri =
    track.artworkUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)
        ?: Uri.parse("cadence-art://track/${Uri.encode(track.mediaId)}")

/** Builds a playable item. Signed URLs and tokens never enter the item: they are resolved at load time. */
fun Track.toMediaItem(localUri: String? = null, withArtwork: Boolean = true, withAlbum: Boolean = true): MediaItem {
    TrackRegistry.put(this)
    val direct = source == TrackSourceIds.RADIO_BROWSER || source == TrackSourceIds.PREVIEW
    val playUri = localUri ?: when {
        source == TrackSourceIds.LOCAL -> uri
        direct && uri.startsWith("http") -> uri
        else -> "cadence://play/${Uri.encode(mediaId)}"
    }
    val extras = Bundle().apply { putString(EXTRA_TRACK, CadenceJson.encodeToString(this@toMediaItem)) }
    return MediaItem.Builder()
        .setMediaId(mediaId)
        .setUri(playUri)
        .apply { if (playUri.contains(".m3u8")) setMimeType(MimeTypes.APPLICATION_M3U8) }
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(if (withAlbum) album else null)
                .setArtworkUri(if (withArtwork) artworkUriFor(this) else null)
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setExtras(extras)
                .build(),
        )
        .build()
}

fun MediaItem.toTrack(): Track? =
    TrackRegistry.get(mediaId)
        ?: mediaMetadata.extras?.getString(EXTRA_TRACK)?.let {
            runCatching { CadenceJson.decodeFromString<Track>(it) }.getOrNull()?.also(TrackRegistry::put)
        }
