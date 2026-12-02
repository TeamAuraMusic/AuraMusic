package com.auramusic.desktop.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.auramusic.desktop.domain.MoodTile
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem

/** Every top-level destination plus the full-screen now-playing overlay. */
sealed class Screen {
    object Home       : Screen()
    object Search     : Screen()
    object Discover   : Screen()
    object Library    : Screen()
    object History    : Screen()
    object Stats      : Screen()
    object Wrapped    : Screen()
    object NowPlaying : Screen()
    object Settings   : Screen()

    /** Collection detail pages opened from Home / Search / Library / Discover. */
    data class AlbumDetail(val album: AlbumItem)       : Screen()
    data class ArtistDetail(val artist: ArtistItem)    : Screen()
    data class PlaylistDetail(val playlist: PlaylistItem) : Screen()
    data class MoodDetail(val mood: MoodTile)          : Screen()

    /** Route name used for display/debugging. */
    val label: String get() = when (this) {
        is Home           -> "Home"
        is Search         -> "Search"
        is Discover       -> "Discover"
        is Library        -> "Library"
        is History        -> "History"
        is Stats          -> "Stats"
        is Wrapped        -> "Wrapped"
        is NowPlaying     -> "Now Playing"
        is Settings       -> "Settings"
        is AlbumDetail    -> album.title
        is ArtistDetail   -> artist.title
        is PlaylistDetail -> playlist.title
        is MoodDetail     -> mood.title
    }
}

/**
 * Minimal navigation controller for Compose Desktop.
 *
 * Desktop uses a persistent three-pane layout (sidebar + content + player panel),
 * so we only keep a lightweight back stack for detail pages. [isNowPlayingExpanded]
 * controls the full-screen now-playing overlay that slides up from the mini-player.
 */
class NavController {
    var current by mutableStateOf<Screen>(Screen.Home)
        private set

    var isNowPlayingExpanded by mutableStateOf(false)
        private set

    private val history = mutableStateListOf<Screen>()

    val canGoBack: Boolean get() = history.isNotEmpty()

    /** Navigate to a destination, remembering where we came from. */
    fun navigate(screen: Screen) {
        if (screen is Screen.NowPlaying) {
            isNowPlayingExpanded = true
            return
        }
        if (screen == current) return
        history.add(current)
        current = screen
        isNowPlayingExpanded = false
    }

    /** Go back one step; falls back to Home. */
    fun back() {
        isNowPlayingExpanded = false
        current = history.removeLastOrNull() ?: Screen.Home
    }

    /** Open the full now-playing screen. */
    fun openNowPlaying() {
        isNowPlayingExpanded = true
    }

    /** Collapse the now-playing screen back to mini-player. */
    fun closeNowPlaying() {
        isNowPlayingExpanded = false
    }
}

/** All sidebar nav items (not NowPlaying — that's opened from the mini-player). */
val SidebarDestinations = listOf(
    Screen.Home,
    Screen.Search,
    Screen.Discover,
    Screen.Library,
    Screen.History,
    Screen.Stats,
    Screen.Settings,
)

/** True for the persistent sidebar destinations, false for detail pages. */
fun Screen.isSidebarDestination(): Boolean = this is Screen.Home ||
    this is Screen.Search ||
    this is Screen.Discover ||
    this is Screen.Library ||
    this is Screen.History ||
    this is Screen.Stats ||
    this is Screen.Wrapped ||
    this is Screen.Settings
