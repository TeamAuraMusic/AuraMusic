package com.auramusic.desktop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.navigation.Screen
import com.auramusic.desktop.ui.components.MiniPlayerBar
import com.auramusic.desktop.ui.components.SidebarNav
import com.auramusic.desktop.ui.screens.*
import com.auramusic.desktop.ui.theme.ArtworkColors
import com.auramusic.desktop.ui.theme.AuraMusicTheme

/**
 * Root composable for the AuraMusic Desktop app.
 *
 * Layout (left → right):
 *  ┌─────────────┬────────────────────────────────┬──────────────┐
 *  │  Sidebar    │        Content area            │  Queue panel │
 *  │  nav rail   │  (Home / Search / Library /    │  (optional   │
 *  │             │   Settings)                    │   slide-in)  │
 *  ├─────────────┴────────────────────────────────┴──────────────┤
 *  │                     Mini-player bar                         │
 *  └──────────────────────────────────────────────────────────────┘
 *
 * The full now-playing screen slides up over everything when the user
 * taps the artwork/title in the mini-player or presses the now-playing
 * nav item.
 */
@Composable
fun AuraMusicApp() {
    val appState = remember { AppState() }

    DisposableEffect(Unit) {
        onDispose { appState.close() }
    }

    val settings        by appState.settings.collectAsState()
    val currentScreen   = appState.nav.current
    val nowPlayingOpen  = appState.nav.isNowPlayingExpanded
    val queueOpen       by appState.queuePanelOpen.collectAsState()
    val playerState     by appState.player.playerState.collectAsState()

    // Follow the playing cover art: extract its dominant colour and seed the
    // Material scheme with it, like the mobile app's dynamic theme.
    val artworkUrl = playerState.currentItem?.song?.thumbnail
    var dynamicSeed by remember { mutableStateOf<androidx.compose.ui.graphics.Color?>(null) }
    LaunchedEffect(settings.dynamicTheme, artworkUrl) {
        if (!settings.dynamicTheme) {
            dynamicSeed = null
            return@LaunchedEffect
        }
        if (artworkUrl.isNullOrBlank()) {
            dynamicSeed = null
            return@LaunchedEffect
        }
        ArtworkColors.extract(artworkUrl)?.let { dynamicSeed = it }
    }

    AuraMusicTheme(theme = settings.theme, dynamicSeed = dynamicSeed) {
        // Allow the whole UI to zoom so it fits small laptop screens.
        val baseDensity = LocalDensity.current
        val scale = settings.uiScale.coerceIn(0.7f, 1.3f)
        val scaledDensity = remember(baseDensity, scale) {
            Density(density = baseDensity.density * scale, fontScale = baseDensity.fontScale)
        }
        androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides scaledDensity) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {

                // ── Main three-pane scaffold ──────────────────────────────────
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {

                        // 1. Sidebar navigation rail
                        SidebarNav(
                            current    = currentScreen,
                            onNavigate = { appState.nav.navigate(it) },
                        )

                        // 2. Content area
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            AnimatedContent(
                                targetState = currentScreen,
                                transitionSpec = {
                                    fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                                },
                                label = "screenTransition",
                                modifier = Modifier.fillMaxSize(),
                            ) { screen ->
                                when (screen) {
                                    is Screen.Home            -> HomeScreen(
                                        appState = appState,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    is Screen.Search          -> SearchScreen(
                                        appState = appState,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    is Screen.Discover        -> DiscoverScreen(
                                        appState = appState,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    is Screen.Library         -> LibraryScreen(
                                        appState = appState,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    is Screen.History         -> HistoryScreen(
                                        appState = appState,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    is Screen.Stats           -> StatsScreen(
                                        appState = appState,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    is Screen.Wrapped         -> WrappedScreen(
                                        appState = appState,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    is Screen.Settings        -> SettingsScreen(
                                        appState = appState,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    is Screen.AlbumDetail,
                                    is Screen.ArtistDetail,
                                    is Screen.PlaylistDetail,
                                    is Screen.MoodDetail     -> CollectionScreen(
                                        appState = appState,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    else -> HomeScreen(
                                        appState = appState,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }

                        // 3. Queue panel (slide in from right)
                        AnimatedVisibility(
                            visible = queueOpen,
                            enter   = slideInHorizontally(tween(250)) { it },
                            exit    = slideOutHorizontally(tween(200)) { it },
                        ) {
                            QueuePanel(appState = appState)
                        }
                    }

                    // ── Mini-player bar (bottom) ───────────────────────────────
                    MiniPlayerBar(
                        state           = playerState,
                        onTogglePause   = { appState.player.togglePause() },
                        onSkipNext      = { appState.player.skipNext() },
                        onSkipPrevious  = { appState.player.skipPrevious() },
                        onSeek          = { p -> appState.player.seekTo(p * playerState.duration) },
                        onOpenNowPlaying = { appState.nav.openNowPlaying() },
                        onToggleQueue   = { appState.toggleQueuePanel() },
                    )
                }

                // ── Full-screen now-playing overlay (slides up) ───────────────
                AnimatedVisibility(
                    visible = nowPlayingOpen,
                    enter   = slideInVertically(tween(300)) { it },
                    exit    = slideOutVertically(tween(250)) { it },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    NowPlayingScreen(
                        appState = appState,
                        onClose  = { appState.nav.closeNowPlaying() },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        }
    }
}
