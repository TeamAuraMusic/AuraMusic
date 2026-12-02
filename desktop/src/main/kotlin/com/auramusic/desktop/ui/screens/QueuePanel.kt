package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.domain.QueueItem
import com.auramusic.desktop.ui.components.ArtworkImage

@Composable
fun QueuePanel(
    appState: AppState,
    modifier: Modifier = Modifier,
) {
    val queue       by appState.player.queue.queue.collectAsState()
    val currentIdx  by appState.player.queue.currentIndex.collectAsState()
    val playerState by appState.player.playerState.collectAsState()
    val listState = rememberLazyListState()

    // Keep the playing track in view: scroll to it whenever it changes (e.g. on
    // "next") so the queue panel follows playback like mobile.
    LaunchedEffect(currentIdx) {
        if (currentIdx >= 0) {
            listState.animateScrollToItem(currentIdx)
        }
    }

    Surface(
        modifier = modifier
            .width(320.dp)
            .fillMaxHeight(),
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Queue",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${queue.size} tracks",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = { appState.player.queue.clear() },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Filled.ClearAll,
                        contentDescription = "Clear queue",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { appState.closeQueuePanel() },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            HorizontalDivider()

            if (queue.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Queue is empty",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                return@Surface
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                itemsIndexed(queue, key = { _, item -> item.queueId }) { idx, item ->
                    QueueItemRow(
                        item = item,
                        isCurrent = idx == currentIdx,
                        onPlay = {
                            appState.player.playQueueItem(item)
                        },
                        onRemove = {
                            appState.player.removeFromQueue(item.queueId)
                        },
                        onMoveUp = {
                            if (idx > 0) appState.player.moveInQueue(idx, idx - 1)
                        },
                        onMoveDown = {
                            if (idx < queue.lastIndex) appState.player.moveInQueue(idx, idx + 1)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueItemRow(
    item: QueueItem,
    isCurrent: Boolean,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val song = item.song
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                else androidx.compose.ui.graphics.Color.Transparent
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ArtworkImage(
            url = song.thumbnail,
            contentDescription = song.title,
            modifier = Modifier.size(36.dp),
            cornerRadius = 4,
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                song.title,
                style = MaterialTheme.typography.bodySmall,
                color = if (isCurrent) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                song.artists.joinToString(", ") { it.name },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Controls
        Column {
            IconButton(onClick = onMoveUp, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Filled.ArrowUpward, "Move up",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onMoveDown, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Filled.ArrowDownward, "Move down",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        IconButton(onClick = onPlay, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Filled.PlayArrow, "Play now",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary)
        }

        IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Filled.Remove, "Remove",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
