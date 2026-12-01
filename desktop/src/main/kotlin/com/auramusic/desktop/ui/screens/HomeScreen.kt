package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.ui.components.ArtworkImage
import com.auramusic.desktop.ui.components.SongRow
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(appState: AppState, modifier: Modifier = Modifier) {
    val sections  by appState.homeSections.collectAsState()
    val loading   by appState.homeLoading.collectAsState()
    val error     by appState.homeError.collectAsState()
    val playerState by appState.player.playerState.collectAsState()
    val likedIds  by appState.likedSongIds.collectAsState()

    // Load on first composition
    LaunchedEffect(Unit) {
        if (sections.isEmpty()) appState.loadHome()
    }

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val columnState = rememberLazyListState()
    // One horizontal scroll state per section (only card rows use it).
    val rowStates = remember(sections) { mutableStateMapOf<Int, LazyListState>() }

    /** Index of the section currently at the top of the viewport. */
    fun topSectionIndex(): Int {
        val key = columnState.layoutInfo.visibleItemsInfo
            .firstOrNull { (it.key as? String)?.startsWith("section-") == true }
            ?.key as? String
        return key?.removePrefix("section-")?.toIntOrNull() ?: 0
    }

    LaunchedEffect(Unit) {
        // Give the home page keyboard focus so arrow keys scroll it.
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val step = with(density) { 90.dp.toPx() }
                when (event.key) {
                    Key.DirectionDown -> {
                        scope.launch { columnState.animateScrollBy(step) }
                        true
                    }
                    Key.DirectionUp -> {
                        scope.launch { columnState.animateScrollBy(-step) }
                        true
                    }
                    Key.DirectionRight -> {
                        val row = rowStates[topSectionIndex()]
                        if (row != null) {
                            scope.launch { row.animateScrollBy(step * 2f) }
                            true
                        } else false
                    }
                    Key.DirectionLeft -> {
                        val row = rowStates[topSectionIndex()]
                        if (row != null) {
                            scope.launch { row.animateScrollBy(-step * 2f) }
                            true
                        } else false
                    }
                    else -> false
                }
            },
    ) {
        LazyColumn(
            state = columnState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            // Header
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Good listening",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { appState.loadHome() }, enabled = !loading) {
                        Icon(Icons.Filled.Refresh, "Refresh")
                    }
                }
            }

            // Loading / error
            if (loading && sections.isEmpty()) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            error?.let { msg ->
                item(key = "error") {
                    Text(
                        msg,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }

            // One item per section
            itemsIndexed(sections, key = { index, _ -> "section-$index" }) { index, section ->
                Column(modifier = Modifier.padding(bottom = 24.dp)) {
                    // Section header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            section.title,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        section.label?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    // Songs → vertical list; everything else → horizontal card row
                    val songs = section.items.filterIsInstance<SongItem>()
                    if (songs.isNotEmpty()) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            songs.take(6).forEachIndexed { idx, song ->
                                SongRow(
                                    song = song,
                                    isPlaying = playerState.currentItem?.song?.id == song.id,
                                    isLiked = song.id in likedIds,
                                    index = idx,
                                    onPlay = {
                                        appState.playAll(songs, startIndex = idx)
                                    },
                                    onLike = { appState.toggleLike(song) },
                                    onAddToQueue = { appState.player.addToQueue(song) },
                                )
                            }
                        }
                    } else {
                        // Horizontal card row for albums/artists/playlists
                        val rowState = rowStates.getOrPut(index) { LazyListState() }
                        LazyRow(
                            state = rowState,
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(section.items.take(12)) { item ->
                                when (item) {
                                    is AlbumItem    -> AlbumCard(item)    { appState.openAlbum(item) }
                                    is ArtistItem   -> ArtistCard(item)   { appState.openArtist(item) }
                                    is PlaylistItem -> PlaylistCard(item) { appState.openPlaylist(item) }
                                    else -> {}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Card composables ──────────────────────────────────────────────────────────

@Composable
private fun AlbumCard(album: AlbumItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(140.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(onClick = onClick, modifier = Modifier.size(140.dp)) {
            ArtworkImage(
                url = album.thumbnail,
                contentDescription = album.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 8,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(album.title, style = MaterialTheme.typography.bodySmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            album.artists?.joinToString(", ") { it.name } ?: "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ArtistCard(artist: ArtistItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(120.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(onClick = onClick, modifier = Modifier.size(120.dp),
            shape = androidx.compose.foundation.shape.CircleShape) {
            ArtworkImage(
                url = artist.thumbnail,
                contentDescription = artist.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 60,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(artist.title, style = MaterialTheme.typography.bodySmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Artist", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PlaylistCard(playlist: PlaylistItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(140.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(onClick = onClick, modifier = Modifier.size(140.dp)) {
            ArtworkImage(
                url = playlist.thumbnail,
                contentDescription = playlist.title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 8,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(playlist.title, style = MaterialTheme.typography.bodySmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            playlist.author?.name ?: "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
