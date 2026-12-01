package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.domain.SearchFilter
import com.auramusic.desktop.ui.components.SongRow
import com.auramusic.desktop.ui.components.YTItemRow
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem

@Composable
fun SearchScreen(appState: AppState, modifier: Modifier = Modifier) {
    val query      by appState.searchQuery.collectAsState()
    val filter     by appState.searchFilter.collectAsState()
    val results    by appState.searchResults.collectAsState()
    val loading    by appState.searchLoading.collectAsState()
    val error      by appState.searchError.collectAsState()
    val suggestions by appState.suggestions.collectAsState()
    val playerState by appState.player.playerState.collectAsState()
    val likedIds   by appState.likedSongIds.collectAsState()

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(20.dp))

        // Search bar
        OutlinedTextField(
            value = query,
            onValueChange = appState::onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyUp && event.key == Key.Enter) {
                        appState.search()
                        true
                    } else false
                },
            placeholder = { Text("Search songs, albums, artists…") },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = {
                        appState.onSearchQueryChange("")
                    }) {
                        Icon(Icons.Filled.Clear, "Clear")
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.large,
        )

        Spacer(Modifier.height(12.dp))

        // Filter chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SearchFilter.entries) { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { appState.setSearchFilter(f) },
                    label = { Text(f.label) },
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Loading indicator
        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Error
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        // Suggestions (shown when query is typed but not yet searched)
        if (suggestions.isNotEmpty() && results.isEmpty() && !loading) {
            LazyColumn {
                items(suggestions) { suggestion ->
                    ListItem(
                        headlineContent = { Text(suggestion) },
                        leadingContent = {
                            Icon(Icons.Filled.Search, null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { mod ->
                                mod.then(
                                    Modifier.padding(vertical = 2.dp)
                                )
                            },
                    )
                }
            }
            return@Column
        }

        // Results
        if (results.isEmpty() && !loading && query.isNotEmpty() && error == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No results for \"$query\"",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            if (results.isNotEmpty()) {
                item {
                    Text(
                        "${results.size} result${if (results.size != 1) "s" else ""}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }

            itemsIndexed(results) { idx, item ->
                if (item is SongItem) {
                    SongRow(
                        song = item,
                        isPlaying = playerState.currentItem?.song?.id == item.id,
                        isLiked = item.id in likedIds,
                        index = idx,
                        onPlay = {
                            val songs = results.filterIsInstance<SongItem>()
                            val songIdx = songs.indexOf(item)
                            appState.playAll(songs, startIndex = songIdx.coerceAtLeast(0))
                        },
                        onLike = { appState.toggleLike(item) },
                        onAddToQueue = { appState.player.addToQueue(item) },
                    )
                } else {
                    YTItemRow(
                        item = item,
                        onPlay = {
                        when (item) {
                            is AlbumItem    -> appState.openAlbum(item)
                            is ArtistItem   -> appState.openArtist(item)
                            is PlaylistItem -> appState.openPlaylist(item)
                            is SongItem     -> appState.playSong(item)
                            else            -> Unit
                        }
                    },
                    )
                }
                if (idx < results.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}
