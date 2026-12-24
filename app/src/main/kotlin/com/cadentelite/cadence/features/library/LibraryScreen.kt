// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/library/LibraryScreen.kt
// PURPOSE: Preserves the Library screen's repository, permission, scanning and playback behavior while adding bottom scroll clearance for Cadence's floating navigation and MiniPlayer.
package com.cadentelite.cadence.features.library

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cadentelite.cadence.core.designsystem.CadenceRadii
import com.cadentelite.cadence.core.designsystem.CadencePageHeader
import com.cadentelite.cadence.core.designsystem.CadenceSize
import com.cadentelite.cadence.core.designsystem.CadenceSpacing
import com.cadentelite.cadence.core.designsystem.GlassButton
import com.cadentelite.cadence.core.designsystem.GlassCard
import com.cadentelite.cadence.core.designsystem.GlassContainer
import com.cadentelite.cadence.core.designsystem.GlassEmptyState
import com.cadentelite.cadence.core.designsystem.GlassIconButton
import com.cadentelite.cadence.core.permissions.AudioPermission
import com.cadentelite.cadence.data.repository.FavoritesRepository
import com.cadentelite.cadence.data.repository.LibraryRepository
import com.cadentelite.cadence.domain.model.Album
import com.cadentelite.cadence.domain.model.Artist
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.navigation.LocalBottomChromeInset
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    repository: LibraryRepository,
    favoritesRepository: FavoritesRepository,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenAlbum: (Album) -> Unit = {},
    onOpenArtist: (Artist) -> Unit = {}
) {
    val context = LocalContext.current
    val vm: LibraryViewModel = viewModel(
        factory = LibraryViewModel.Factory(repository)
    )
    val state by vm.uiState.collectAsState()
    val favoriteEntries by favoritesRepository.favorites.collectAsState(
        initial = emptyList()
    )
    val favoriteIds = remember(favoriteEntries) {
        favoriteEntries.mapTo(mutableSetOf()) { it.trackId }
    }
    val scope = rememberCoroutineScope()
    val bottomChromeInset = LocalBottomChromeInset.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.scanLibrary()
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            AudioPermission.required
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.scanLibrary()
    }

    val hasPermission = ContextCompat.checkSelfPermission(
        context,
        AudioPermission.required
    ) == PackageManager.PERMISSION_GRANTED

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        CadencePageHeader(
            title = "Library",
            subtitle = "Your music collection",
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassButton(text = "Favorites", onClick = onOpenFavorites)
                    GlassButton(text = "Playlists", onClick = onOpenPlaylists)
                }
            }
        )

        GlassContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CadenceSpacing.Screen),
            shape = RoundedCornerShape(CadenceRadii.Lg),
            contentPadding = CadenceSpacing.Xs
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CadenceSpacing.Xs)
            ) {
                listOf("Songs", "Albums", "Artists").forEachIndexed { index, label ->
                    Box(modifier = Modifier.weight(1f)) {
                        GlassButton(
                            text = label,
                            selected = selectedTab == index,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { selectedTab = index }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(CadenceSpacing.Md))

        if (!hasPermission) {
            GlassEmptyState(
                title = "Your music starts here",
                description = "Allow audio access so Cadence can discover music stored on this device.",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(CadenceSpacing.Screen),
                icon = Icons.Filled.MusicNote,
                action = {
                    GlassButton(
                        text = "Allow audio access",
                        icon = Icons.Filled.PlayArrow,
                        onClick = {
                            permissionLauncher.launch(AudioPermission.required)
                        }
                    )
                }
            )
            return@Column
        }

        when (selectedTab) {
            0 -> TrackList(
                tracks = state.tracks,
                favoriteIds = favoriteIds,
                bottomChromeInset = bottomChromeInset,
                onPlayQueue = onPlayQueue,
                onToggleFavorite = { track ->
                    scope.launch {
                        if (track.id in favoriteIds) {
                            favoritesRepository.removeFavorite(track.id)
                        } else {
                            favoritesRepository.addFavorite(
                                trackId = track.id,
                                addedAt = System.currentTimeMillis()
                            )
                        }
                    }
                }
            )

            1 -> AlbumList(
                albums = state.albums,
                bottomChromeInset = bottomChromeInset,
                onOpenAlbum = onOpenAlbum
            )

            2 -> ArtistList(
                artists = state.artists,
                bottomChromeInset = bottomChromeInset,
                onOpenArtist = onOpenArtist
            )
        }
    }
}

@Composable
private fun TrackList(
    tracks: List<Track>,
    favoriteIds: Set<Long>,
    bottomChromeInset: androidx.compose.ui.unit.Dp,
    onPlayQueue: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit
) {
    if (tracks.isEmpty()) {
        GlassEmptyState(
            title = "No songs found",
            description = "Music stored on this device will appear here after scanning.",
            modifier = Modifier.fillMaxSize(),
            icon = Icons.Filled.MusicNote
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = CadenceSpacing.Screen,
            top = CadenceSpacing.Sm,
            end = CadenceSpacing.Screen,
            bottom = CadenceSpacing.Sm + bottomChromeInset
        ),
        verticalArrangement = Arrangement.spacedBy(CadenceSpacing.Sm)
    ) {
        item(key = "library_song_heading") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = CadenceSpacing.Sm,
                        bottom = CadenceSpacing.Xs
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "All songs",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${tracks.size} tracks",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        itemsIndexed(
            items = tracks,
            key = { _, track -> track.id }
        ) { index, track ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = CadenceSpacing.Sm,
                onClick = { onPlayQueue(tracks, index) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkThumbnail(
                        artworkUri = track.artworkUri,
                        description = "${track.title} artwork"
                    )
                    Spacer(Modifier.width(CadenceSpacing.Md))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(CadenceSpacing.Xxs)
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (track.album.isNotBlank()) {
                            Text(
                                text = track.album,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    GlassIconButton(
                        icon = if (track.id in favoriteIds) {
                            Icons.Filled.Favorite
                        } else {
                            Icons.Filled.FavoriteBorder
                        },
                        contentDescription = if (track.id in favoriteIds) {
                            "Remove from favorites"
                        } else {
                            "Add to favorites"
                        },
                        selected = track.id in favoriteIds,
                        size = CadenceSize.ControlMd,
                        iconSize = CadenceSize.IconSm,
                        onClick = { onToggleFavorite(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumList(
    albums: List<Album>,
    bottomChromeInset: androidx.compose.ui.unit.Dp,
    onOpenAlbum: (Album) -> Unit
) {
    if (albums.isEmpty()) {
        GlassEmptyState(
            title = "No albums found",
            description = "Albums from your local music collection will appear here.",
            modifier = Modifier.fillMaxSize(),
            icon = Icons.Filled.MusicNote
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = CadenceSpacing.Screen,
            top = CadenceSpacing.Sm,
            end = CadenceSpacing.Screen,
            bottom = CadenceSpacing.Sm + bottomChromeInset
        ),
        verticalArrangement = Arrangement.spacedBy(CadenceSpacing.Sm)
    ) {
        item {
            Text(
                text = "Albums",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(vertical = CadenceSpacing.Sm)
            )
        }

        items(albums, key = { it.id }) { album ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = CadenceSpacing.Sm,
                onClick = { onOpenAlbum(album) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkThumbnail(
                        artworkUri = album.artworkUri,
                        description = "${album.name} artwork"
                    )
                    Spacer(Modifier.width(CadenceSpacing.Md))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = album.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = album.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${album.trackCount} tracks",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistList(
    artists: List<Artist>,
    bottomChromeInset: androidx.compose.ui.unit.Dp,
    onOpenArtist: (Artist) -> Unit
) {
    if (artists.isEmpty()) {
        GlassEmptyState(
            title = "No artists found",
            description = "Artists from your local music collection will appear here.",
            modifier = Modifier.fillMaxSize(),
            icon = Icons.Filled.Person
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = CadenceSpacing.Screen,
            top = CadenceSpacing.Sm,
            end = CadenceSpacing.Screen,
            bottom = CadenceSpacing.Sm + bottomChromeInset
        ),
        verticalArrangement = Arrangement.spacedBy(CadenceSpacing.Sm)
    ) {
        item {
            Text(
                text = "Artists",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(vertical = CadenceSpacing.Sm)
            )
        }

        items(artists, key = { it.name }) { artist ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = CadenceSpacing.Md,
                onClick = { onOpenArtist(artist) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(CadenceSize.ArtworkMd)
                            .clip(RoundedCornerShape(CadenceRadii.Lg))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(CadenceSize.IconLg)
                        )
                    }
                    Spacer(Modifier.width(CadenceSpacing.Md))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${artist.trackCount} tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtworkThumbnail(
    artworkUri: String?,
    description: String
) {
    Box(
        modifier = Modifier
            .size(CadenceSize.ArtworkMd)
            .clip(RoundedCornerShape(CadenceRadii.Md))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = artworkUri,
                contentDescription = description,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(CadenceSize.IconLg)
            )
        }
    }
}
