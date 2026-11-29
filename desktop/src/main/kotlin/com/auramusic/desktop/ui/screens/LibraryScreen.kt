package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.domain.LibraryTab
import com.auramusic.desktop.ui.components.SongRow
import com.auramusic.innertube.models.SongItem

@Composable
fun LibraryScreen(appState: AppState, modifier: Modifier = Modifier) {
    val likedIds    by appState.likedSongIds.collectAsState()
    val playerState by appState.player.playerState.collectAsState()
    val queue       by appState.player.queue.queue.collectAsState()

    var selectedTab by remember { mutableStateOf(LibraryTab.LIKED_SONGS) }

    // Build liked songs list from search/home results that have been liked.
    // In a full implementation this would come from a local Room database.
    // For now we pull liked songs out of the queue to show something real.
    val likedSongs = remember(queue, likedIds) {
        queue.filter { it.song.id in likedIds }.map { it.song }.distinctBy { it.id }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Library", style = MaterialTheme.typography.headlineMedium)
        }

        // Tab row
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab.ordinal,
            modifier = Modifier.fillMaxWidth(),
        ) {
            LibraryTab.entries.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick  = { selectedTab = tab },
                    text     = { Text(tab.label) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when (selectedTab) {
            LibraryTab.LIKED_SONGS -> LikedSongsTab(
                songs = likedSongs,
                currentId = playerState.currentItem?.song?.id,
                likedIds = likedIds,
                onPlay = { idx -> appState.playAll(likedSongs, startIndex = idx) },
                onLike = { song -> appState.toggleLike(song) },
                onAddToQueue = { song -> appState.player.addToQueue(song) },
            )
            LibraryTab.PLAYLISTS  -> PlaceholderTab("Playlists", "Sign in to sync your YouTube Music playlists")
            LibraryTab.ALBUMS     -> PlaceholderTab("Albums",    "Your saved albums will appear here")
            LibraryTab.ARTISTS    -> PlaceholderTab("Artists",   "Artists you follow will appear here")
        }
    }
}

@Composable
private fun LikedSongsTab(
    songs: List<SongItem>,
    currentId: String?,
    likedIds: Set<String>,
    onPlay: (Int) -> Unit,
    onLike: (SongItem) -> Unit,
    onAddToQueue: (SongItem) -> Unit,
) {
    if (songs.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text("No liked songs yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text("Heart a song to save it here",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Play all button
        Row(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = { onPlay(0) }) {
                Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Play all")
            }
            Text(
                "${songs.size} song${if (songs.size != 1) "s" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            itemsIndexed(songs, key = { _, s -> s.id }) { idx, song ->
                SongRow(
                    song = song,
                    isPlaying = song.id == currentId,
                    isLiked = song.id in likedIds,
                    index = idx,
                    onPlay = { onPlay(idx) },
                    onLike = { onLike(song) },
                    onAddToQueue = { onAddToQueue(song) },
                )
            }
        }
    }
}

@Composable
private fun PlaceholderTab(title: String, message: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title,   style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(message, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
