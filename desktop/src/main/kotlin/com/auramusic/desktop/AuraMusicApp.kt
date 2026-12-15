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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.navigation.Screen
import com.auramusic.desktop.ui.components.DesktopTopBar
import com.auramusic.desktop.ui.components.LocalLiquidGlass
import com.auramusic.desktop.ui.components.MiniPlayerBar
import com.auramusic.desktop.ui.components.SidebarNav
import com.auramusic.desktop.ui.screens.*
import com.auramusic.desktop.ui.theme.ArtworkColors
import com.auramusic.desktop.ui.theme.AuraMusicTheme

/**
 * Root composable for the AuraMusic Desktop app.
 *
 * Layout: compact icon rail on the left, a top bar with the search field, a large
 * rounded content panel, an optional queue panel and the player bar at the bottom.
 * The full now-playing screen slides up over everything.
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
    val searchQuery     by appState.searchQuery.collectAsState()
    val likedIds        by appState.likedSongIds.collectAsState()
    val account         by appState.account.collectAsState()
    val homeLoading     by appState.homeLoading.collectAsState()
    val searchFocus     = remember { FocusRequester() }

    // Follow the playing cover art: extract its dominant colour and seed the
    // Material scheme with it, like the mobile app's dynamic theme.
    val artworkUrl = playerState.currentItem?.song?.thumbnail
    var dynamicSeed by remember { mutableStateOf<Color?>(null) }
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
        CompositionLocalProvider(LocalDensity provides scaledDensity, LocalLiquidGlass provides settings.liquidGlass) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.background,
                                MaterialTheme.colorScheme.surfaceContainerLowest,
                                MaterialTheme.colorScheme.background,
                            )
                        )
                    )
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown &&
                            event.isCtrlPressed &&
                            event.key == Key.K
                        ) {
                            runCatching { searchFocus.requestFocus() }
                            true
                        } else {
                            false
                        }
                    },
            ) {

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {

                        // 1. Compact icon rail
                        SidebarNav(
                            current    = currentScreen,
                            onNavigate = { appState.nav.navigate(it) },
                        )

                        // 2. Top bar + rounded content panel
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            DesktopTopBar(
                                searchQuery = searchQuery,
                                onSearchQueryChange = { value ->
                                    appState.onSearchQueryChange(value)
                                    if (value.isNotEmpty() && currentScreen !is Screen.Search) {
                                        appState.nav.navigate(Screen.Search)
                                    }
                                },
                                onSearchSubmit = {
                                    if (currentScreen !is Screen.Search) {
                                        appState.nav.navigate(Screen.Search)
                                    }
                                    appState.search()
                                },
                                canGoBack = appState.nav.canGoBack,
                                onBack = { appState.nav.back() },
                                onRefreshHome = {
                                    when (currentScreen) {
                                        is Screen.Library -> appState.refreshRemoteLibrary()
                                        is Screen.Home    -> appState.loadHome()
                                        else -> {
                                            appState.nav.navigate(Screen.Home)
                                            appState.loadHome()
                                        }
                                    }
                                },
                                refreshing = homeLoading,
                                onOpenSettings = { appState.nav.navigate(Screen.Settings) },
                                accountName = account.name.takeIf { account.isSignedIn },
                                searchFocusRequester = searchFocus,
                            )

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, end = 12.dp, bottom = 10.dp),
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                            ) {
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

                    // Player bar (bottom)
                    MiniPlayerBar(
                        state           = playerState,
                        isLiked         = playerState.currentItem?.song?.id in likedIds,
                        onToggleLike    = { playerState.currentItem?.song?.let { appState.toggleLike(it) } },
                        onTogglePause   = { appState.player.togglePause() },
                        onSkipNext      = { appState.player.skipNext() },
                        onSkipPrevious  = { appState.player.skipPrevious() },
                        onSeek          = { p -> appState.player.seekTo(p * playerState.duration) },
                        onOpenNowPlaying = { appState.nav.openNowPlaying() },
                        onToggleQueue   = { appState.toggleQueuePanel() },
                        onShuffle       = { appState.player.toggleShuffle() },
                        onRepeat        = { appState.player.cycleRepeat() },
                    )
                }

                // Full-screen now-playing overlay (slides up)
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
