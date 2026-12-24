// FILE: app/src/main/kotlin/com/cadentelite/cadence/navigation/CadenceNavHost.kt
// PURPOSE: Preserves Cadence's navigation graph, ViewModels and playback callbacks while placing Haze-backed floating glass chrome over full-height screen content.
package com.cadentelite.cadence.navigation

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cadentelite.cadence.core.designsystem.CadenceMotion
import com.cadentelite.cadence.core.designsystem.CadenceAtmosphere
import com.cadentelite.cadence.core.designsystem.CadencePressMotion
import com.cadentelite.cadence.core.designsystem.CadenceRadii
import com.cadentelite.cadence.core.designsystem.CadenceSize
import com.cadentelite.cadence.core.designsystem.CadenceSpacing
import com.cadentelite.cadence.core.designsystem.GlassNavigationSurface
import com.cadentelite.cadence.data.local.datastore.AnimationIntensity
import com.cadentelite.cadence.data.repository.UnifiedSearchRepository
import com.cadentelite.cadence.di.AppContainer
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.features.favorites.FavoritesScreen
import com.cadentelite.cadence.features.favorites.FavoritesViewModel
import com.cadentelite.cadence.features.history.ListeningHistoryScreen
import com.cadentelite.cadence.features.history.ListeningHistoryViewModel
import com.cadentelite.cadence.features.home.HomeScreen
import com.cadentelite.cadence.features.library.LibraryScreen
import com.cadentelite.cadence.features.library.CollectionDetailScreen
import com.cadentelite.cadence.features.nowplaying.MiniPlayer
import com.cadentelite.cadence.features.nowplaying.NowPlayingScreen
import com.cadentelite.cadence.features.nowplaying.PlayerViewModel
import com.cadentelite.cadence.features.playlists.PlaylistDetailScreen
import com.cadentelite.cadence.features.playlists.PlaylistDetailViewModel
import com.cadentelite.cadence.features.playlists.PlaylistsScreen
import com.cadentelite.cadence.features.playlists.PlaylistsViewModel
import com.cadentelite.cadence.features.search.SearchScreen
import com.cadentelite.cadence.features.settings.SettingsScreen
import com.cadentelite.cadence.features.settings.SettingsViewModel
import com.cadentelite.cadence.features.studio.CadenceStudioScreen
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

val LocalBottomChromeInset = compositionLocalOf { 0.dp }

@Composable
fun CadenceNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val playerViewModel: PlayerViewModel = viewModel(
        factory = PlayerViewModel.Factory(
            connection = container.playerConnection,
            lyricsRepository = container.lyricsRepository
        )
    )
    val playerState by playerViewModel.state.collectAsState()

    val onPlayQueue: (List<Track>, Int) -> Unit = { tracks, index ->
        playerViewModel.playQueue(tracks, index)
    }

    val showChrome = currentRoute != CadenceRoutes.NOW_PLAYING
    val hasMiniPlayer = showChrome && playerState.currentTrack != null

    val hazeState = rememberHazeState()
    val navigationBarsBottom = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()

    val bottomChromeInset = if (showChrome) {
        navigationBarsBottom +
            CadenceSize.NavigationHeight +
            18.dp +
            CadenceSpacing.Sm +
            if (hasMiniPlayer) {
                CadenceSize.MiniPlayerHeight + 24.dp
            } else {
                0.dp
            }
    } else {
        0.dp
    }

    CompositionLocalProvider(
        LocalBottomChromeInset provides bottomChromeInset
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CadenceAtmosphere(modifier = Modifier.fillMaxSize())
            NavHost(
                navController = navController,
                startDestination = CadenceDestination.Home.route,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .hazeSource(hazeState)
            ) {
                composable(CadenceDestination.Home.route) {
                    val libraryTracks by container.libraryRepository.tracks.collectAsState(initial = emptyList())
                    HomeScreen(
                        onOpenFavorites = { navController.navigate(CadenceRoutes.FAVORITES) },
                        onOpenPlaylists = { navController.navigate(CadenceRoutes.PLAYLISTS) },
                        onOpenHistory = { navController.navigate(CadenceRoutes.HISTORY) },
                        currentTrack = playerState.currentTrack,
                        isPlaying = playerState.isPlaying,
                        recentTracks = libraryTracks.sortedByDescending { it.dateAdded },
                        onPlayQueue = onPlayQueue,
                        onOpenNowPlaying = { navController.navigate(CadenceRoutes.NOW_PLAYING) },
                        onOpenSearch = { navController.navigate(CadenceDestination.Search.route) },
                        onOpenLibrary = { navController.navigate(CadenceDestination.Library.route) }
                    )
                }

                composable(CadenceDestination.Library.route) {
                    LibraryScreen(
                        repository = container.libraryRepository,
                        favoritesRepository = container.favoritesRepository,
                        onPlayQueue = onPlayQueue,
                        onOpenFavorites = {
                            navController.navigate(CadenceRoutes.FAVORITES)
                        },
                        onOpenPlaylists = {
                            navController.navigate(CadenceRoutes.PLAYLISTS)
                        },
                        onOpenAlbum = { album ->
                            navController.navigate(CadenceRoutes.albumDetail(album.id))
                        },
                        onOpenArtist = { artist ->
                            navController.navigate(CadenceRoutes.artistDetail(artist.name))
                        }
                    )
                }

                composable(CadenceDestination.Search.route) {
                    val unifiedSearchRepository = UnifiedSearchRepository(
                        libraryRepository = container.libraryRepository,
                        musicSourceRegistry = container.musicSourceRegistry,
                        previewProviders = container.previewProviders,
                        settingsDataStore = container.settingsDataStore,
                        dispatchers = container.dispatchers
                    )
                    SearchScreen(
                        repository = unifiedSearchRepository,
                        favoritesRepository = container.favoritesRepository,
                        onPlayQueue = onPlayQueue
                    )
                }

                composable(CadenceDestination.Settings.route) {
                    val settingsViewModel: SettingsViewModel = viewModel(
                        factory = SettingsViewModel.Factory(
                            settingsDataStore = container.settingsDataStore,
                            subsonicCredentialsStore =
                                container.subsonicCredentialsStore,
                            jamendoCredentialsStore =
                                container.jamendoCredentialsStore
                        )
                    )
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        onOpenTool = { route -> navController.navigate(route) }
                    )
                }

                composable(CadenceRoutes.FAVORITES) {
                    val favoritesViewModel: FavoritesViewModel = viewModel(
                        factory = FavoritesViewModel.Factory(
                            container.favoritesRepository
                        )
                    )
                    FavoritesScreen(
                        viewModel = favoritesViewModel,
                        onPlayQueue = onPlayQueue,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(CadenceRoutes.PLAYLISTS) {
                    val playlistsViewModel: PlaylistsViewModel = viewModel(
                        factory = PlaylistsViewModel.Factory(
                            container.playlistsRepository
                        )
                    )
                    PlaylistsScreen(
                        viewModel = playlistsViewModel,
                        onOpenPlaylist = { playlistId ->
                            navController.navigate(
                                CadenceRoutes.playlistDetail(playlistId)
                            )
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = CadenceRoutes.PLAYLIST_DETAIL,
                    arguments = listOf(
                        navArgument("playlistId") {
                            type = NavType.LongType
                        }
                    )
                ) { entry ->
                    val playlistId =
                        entry.arguments?.getLong("playlistId") ?: 0L
                    val detailViewModel: PlaylistDetailViewModel = viewModel(
                        key = "playlist_detail_$playlistId",
                        factory = PlaylistDetailViewModel.Factory(
                            playlistId = playlistId,
                            playlistsRepository = container.playlistsRepository,
                            libraryRepository = container.libraryRepository
                        )
                    )
                    PlaylistDetailScreen(
                        viewModel = detailViewModel,
                        onPlayQueue = onPlayQueue,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(CadenceRoutes.HISTORY) {
                    val historyViewModel: ListeningHistoryViewModel = viewModel(
                        factory = ListeningHistoryViewModel.Factory(
                            container.listeningHistoryRepository
                        )
                    )
                    ListeningHistoryScreen(
                        viewModel = historyViewModel,
                        onPlayQueue = onPlayQueue,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(CadenceRoutes.NOW_PLAYING) {
                    NowPlayingScreen(
                        viewModel = playerViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = CadenceRoutes.ALBUM_DETAIL,
                    arguments = listOf(navArgument("albumId") { type = NavType.LongType })
                ) { entry ->
                    val albumId = entry.arguments?.getLong("albumId") ?: -1L
                    val allTracks by container.libraryRepository.tracks.collectAsState(initial = emptyList())
                    val albums by container.libraryRepository.albums.collectAsState(initial = emptyList())
                    val album = albums.firstOrNull { it.id == albumId }
                    val albumTracks = allTracks.filter { it.albumId == albumId }
                    CollectionDetailScreen(
                        title = album?.name ?: "Album",
                        subtitle = album?.artist ?: "Local collection",
                        tracks = albumTracks,
                        onPlayQueue = onPlayQueue,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = CadenceRoutes.ARTIST_DETAIL,
                    arguments = listOf(navArgument("artistName") { type = NavType.StringType })
                ) { entry ->
                    val artistName = entry.arguments?.getString("artistName").orEmpty()
                    val allTracks by container.libraryRepository.tracks.collectAsState(initial = emptyList())
                    val artistTracks = allTracks.filter { it.artist.equals(artistName, ignoreCase = true) }
                    CollectionDetailScreen(
                        title = artistName.ifBlank { "Artist" },
                        subtitle = "Artist collection",
                        tracks = artistTracks,
                        onPlayQueue = onPlayQueue,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(CadenceRoutes.THEME_STUDIO) {
                    CadenceStudioScreen(page = CadenceRoutes.THEME_STUDIO, onBack = { navController.popBackStack() })
                }
                composable(CadenceRoutes.EQUALIZER) {
                    CadenceStudioScreen(page = CadenceRoutes.EQUALIZER, onBack = { navController.popBackStack() })
                }
                composable(CadenceRoutes.SOURCES) {
                    CadenceStudioScreen(page = CadenceRoutes.SOURCES, onBack = { navController.popBackStack() })
                }
                composable(CadenceRoutes.DOWNLOADS) {
                    CadenceStudioScreen(page = CadenceRoutes.DOWNLOADS, onBack = { navController.popBackStack() })
                }
                composable(CadenceRoutes.PRIVACY) {
                    CadenceStudioScreen(page = CadenceRoutes.PRIVACY, onBack = { navController.popBackStack() })
                }
                composable(CadenceRoutes.WIDGETS) {
                    CadenceStudioScreen(page = CadenceRoutes.WIDGETS, onBack = { navController.popBackStack() })
                }
                composable(CadenceRoutes.EDITOR) {
                    CadenceStudioScreen(page = CadenceRoutes.EDITOR, onBack = { navController.popBackStack() })
                }
            }

            if (showChrome) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            horizontal = CadenceSpacing.Xs,
                            vertical = CadenceSpacing.Xs
                        ),
                    verticalArrangement = Arrangement.spacedBy(CadenceSpacing.Sm)
                ) {
                    if (hasMiniPlayer) {
                        MiniPlayer(
                            state = playerState,
                            hazeState = hazeState,
                            onOpenNowPlaying = {
                                navController.navigate(CadenceRoutes.NOW_PLAYING)
                            },
                            onTogglePlayPause = {
                                playerViewModel.togglePlayPause()
                            },
                            onSkipPrevious = {
                                playerViewModel.skipPrevious()
                            },
                            onSkipNext = {
                                playerViewModel.skipNext()
                            }
                        )
                    }

                    LiquidBottomNavigation(
                        currentRoute = currentRoute,
                        hazeState = hazeState,
                        onDestinationSelected = { destination ->
                            navController.navigate(destination.route) {
                                popUpTo(
                                    navController.graph.findStartDestination().id
                                ) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidBottomNavigation(
    currentRoute: String?,
    hazeState: HazeState,
    onDestinationSelected: (CadenceDestination) -> Unit
) {
    val destinations = CadenceDestination.entries
    val selectedIndex = destinations.indexOfFirst {
        it.route == currentRoute
    }.let { index ->
        if (index < 0) 0 else index
    }

    val hazeBackground = MaterialTheme.colorScheme.surface.copy(alpha = 0.12f)
    GlassNavigationSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CadenceSpacing.Sm)
            .hazeEffect(hazeState) {
                blurRadius = 18.dp
                noiseFactor = 0f
                backgroundColor = hazeBackground
            },
        shape = RoundedCornerShape(CadenceRadii.Pill),
        contentPadding = 5.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(CadenceSize.NavigationHeight)
        ) {
            val tabWidth = maxWidth / destinations.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 420f
                ),
                label = "cadence_navigation_indicator_offset"
            )

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .padding(horizontal = 3.dp, vertical = 2.dp)
                    .size(
                        width = tabWidth - 6.dp,
                        height = CadenceSize.NavigationHeight - 4.dp
                    )
                    .clip(RoundedCornerShape(CadenceRadii.Lg))
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.56f),
                                Color(0xFFF4F5F8).copy(alpha = 0.38f),
                                Color(0xFFE4E7EE).copy(alpha = 0.30f)
                            )
                        )
                    )
                    .border(
                        width = 0.8.dp,
                        color = Color.White.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(CadenceRadii.Lg)
                    )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEachIndexed { index, destination ->
                    LiquidNavigationTab(
                        destination = destination,
                        selected = index == selectedIndex,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onDestinationSelected(destination)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidNavigationTab(
    destination: CadenceDestination,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) {
            CadencePressMotion.PressedScale
        } else {
            CadencePressMotion.DefaultScale
        },
        animationSpec = CadenceMotion.tweenSpec(
            intensity = AnimationIntensity.NORMAL,
            durationMillis = CadenceMotion.Fast
        ),
        label = "cadence_navigation_tab_scale"
    )

    Column(
        modifier = modifier
            .height(CadenceSize.NavigationHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(CadenceRadii.Lg))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(
                horizontal = 2.dp,
                vertical = CadenceSpacing.Xs
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = destination.icon,
            contentDescription = destination.label,
            modifier = Modifier.size(CadenceSize.IconMd),
            tint = if (selected) {
                Color(0xFF17181B)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
            }
        )
        Text(
            text = destination.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) {
                Color(0xFF17181B)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1
        )
    }
}
