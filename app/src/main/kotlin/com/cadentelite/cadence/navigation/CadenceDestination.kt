// FILE: app/src/main/kotlin/com/cadentelite/cadence/navigation/CadenceDestination.kt
// PURPOSE: Defines the four primary bottom-navigation destinations in the required Home, Search, Library, Settings order while preserving secondary routes.

package com.cadentelite.cadence.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class CadenceDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    Home(
        route = "home",
        label = "Home",
        icon = Icons.Outlined.Home
    ),
    Search(
        route = "search",
        label = "Search",
        icon = Icons.Outlined.Search
    ),
    Library(
        route = "library",
        label = "Library",
        icon = Icons.Outlined.GraphicEq
    ),
    Settings(
        route = "settings",
        label = "Settings",
        icon = Icons.Outlined.Settings
    )
}

object CadenceRoutes {
    const val FAVORITES = "favorites"
    const val PLAYLISTS = "playlists"
    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
    const val HISTORY = "history"
    const val NOW_PLAYING = "now_playing"
    const val THEME_STUDIO = "theme_studio"
    const val EQUALIZER = "equalizer"
    const val SOURCES = "sources"
    const val DOWNLOADS = "downloads"
    const val PRIVACY = "privacy"
    const val WIDGETS = "widgets"
    const val EDITOR = "editor"
    const val ALBUM_DETAIL = "album_detail/{albumId}"
    const val ARTIST_DETAIL = "artist_detail/{artistName}"

    fun albumDetail(albumId: Long): String = "album_detail/$albumId"
    fun artistDetail(artistName: String): String = "artist_detail/${android.net.Uri.encode(artistName)}"

    fun playlistDetail(playlistId: Long): String {
        return "playlist/$playlistId"
    }
}
