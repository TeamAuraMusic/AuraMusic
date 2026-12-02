package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.data.toSongItem
import com.auramusic.desktop.ui.components.SongRow
import com.auramusic.innertube.models.SongItem

/**
 * Listening history screen backed by the local PlayHistoryRepository.
 */
@Composable
fun HistoryScreen(appState: AppState, modifier: Modifier = Modifier) {
    val entries = appState.history.all()
    val songs: List<SongItem> = entries.map { it.song.toSongItem() }
    val playerState by appState.player.playerState.collectAsState()
    val likedIds by appState.likedSongIds.collectAsState()

    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                "History",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${entries.size} tracks",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Filled.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                        modifier = Modifier.size(48.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "No listening history yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Songs you play will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                itemsIndexed(entries, key = { _, entry -> entry.song.id }) { index, entry ->
                    val song: SongItem = entry.song.toSongItem()
                    SongRow(
                        song = song,
                        isPlaying = playerState.currentItem?.song?.id == song.id,
                        isLiked = song.id in likedIds,
                        index = null,
                        onPlay = { appState.playAll(songs, startIndex = index) },
                        onLike = { appState.toggleLike(song) },
                        onAddToQueue = { appState.player.addToQueue(song) },
                        onStartRadio = { appState.startRadio(song) },
                    )
                }
            }
        }
    }
}