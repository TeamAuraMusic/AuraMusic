package com.auramusic.desktop.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Every top-level destination plus the full-screen now-playing overlay. */
sealed class Screen {
    object Home       : Screen()
    object Search     : Screen()
    object Library    : Screen()
    object NowPlaying : Screen()
    object Settings   : Screen()

    /** Route name used for display/debugging. */
    val label: String get() = when (this) {
        is Home       -> "Home"
        is Search     -> "Search"
        is Library    -> "Library"
        is NowPlaying -> "Now Playing"
        is Settings   -> "Settings"
    }
}

/**
 * Minimal navigation controller for Compose Desktop.
 *
 * Desktop uses a persistent three-pane layout (sidebar + content + player panel),
 * so we don't need a full back-stack router. The sidebar destinations are tracked
 * as [current], and [isNowPlayingExpanded] controls the full-screen now-playing
 * overlay that slides up from the mini-player.
 */
class NavController {
    var current by mutableStateOf<Screen>(Screen.Home)
        private set

    var isNowPlayingExpanded by mutableStateOf(false)
        private set

    /** Navigate to a sidebar destination. */
    fun navigate(screen: Screen) {
        if (screen is Screen.NowPlaying) {
            isNowPlayingExpanded = true
            return
        }
        isNowPlayingExpanded = false
        current = screen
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
    Screen.Library,
    Screen.Settings,
)
