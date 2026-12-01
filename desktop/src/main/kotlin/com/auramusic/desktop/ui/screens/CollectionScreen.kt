package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.ui.components.ArtworkImage
import com.auramusic.desktop.ui.components.SongRow
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem

/**
 * Unified detail page for albums, artists and playlists.
 *
 * Reads the currently-open collection from [AppState.detailSongs] (loaded by
 * [AppState.openAlbum] / [openArtist] / [openPlaylist]) and shows a hero header
 * plus the real track list.
 */
@Composable
fun CollectionScreen(appState: AppState, modifier: Modifier = Modifier) {
    val screen = appState.nav.current
    val collection = when (screen) {
        is com.auramusic.desktop.navigation.Screen.AlbumDetail    -> screen.album
        is com.auramusic.desktop.navigation.Screen.ArtistDetail   -> screen.artist
        is com.auramusic.desktop.navigation.Screen.PlaylistDetail -> screen.playlist
        else -> return
    }

    val songs by appState.detailSongs.collectAsState()
    val loading by appState.detailLoading.collectAsState()
    val error by appState.detailError.collectAsState()
    val playerState by appState.player.playerState.collectAsState()
    val likedIds by appState.likedSongIds.collectAsState()

    val title: String = when (collection) {
        is AlbumItem    -> collection.title
        is ArtistItem   -> collection.title
        is PlaylistItem -> collection.title
        else            -> "Unknown"
    }
    val subtitle: String = when (collection) {
        is AlbumItem    -> collection.artists?.joinToString(", ") { it.name } ?: "Album"
        is ArtistItem   -> "Artist"
        is PlaylistItem -> collection.author?.name ?: "Playlist"
        else            -> ""
    }
    val meta: String = when (collection) {
        is AlbumItem    -> collection.year?.toString() ?: ""
        is ArtistItem   -> ""
        is PlaylistItem -> listOfNotNull(
            collection.songCountText,
            collection.author?.name,
        ).joinToString(" • ")
        else            -> ""
    }
    val artwork: String? = when (collection) {
        is AlbumItem    -> collection.thumbnail
        is ArtistItem   -> collection.thumbnail
        is PlaylistItem -> collection.thumbnail
        else            -> null
    }
    val circular = collection is ArtistItem

    Column(modifier = modifier.fillMaxSize()) {

        // ── Top bar ───────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { appState.nav.back() }) {
                Icon(Icons.Filled.ArrowBack, "Back")
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        // ── Hero header ───────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(
                modifier = Modifier
                    .size(180.dp)
                    .clip(if (circular) CircleShape else RoundedCornerShape(16.dp)),
            ) {
                ArtworkImage(
                    url = artwork,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = if (circular) 90 else 16,
                )
            }

            Spacer(Modifier.width(20.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { appState.playAll(songs) },
                        enabled = songs.isNotEmpty(),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play")
                    }
                    OutlinedButton(
                        onClick = { songs.forEach { appState.player.addToQueue(it) } },
                        enabled = songs.isNotEmpty(),
                    ) {
                        Text("Add to queue")
                    }
                }
            }
        }

        // ── Body ──────────────────────────────────────────────────────────
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(error ?: "", color = MaterialTheme.colorScheme.error)
            }
            songs.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "No tracks found",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "This collection returned no playable songs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                itemsIndexed(songs, key = { _, s -> s.id }) { idx, song ->
                    SongRow(
                        song = song,
                        isPlaying = playerState.currentItem?.song?.id == song.id,
                        isLiked = song.id in likedIds,
                        index = idx,
                        onPlay = { appState.playAll(songs, startIndex = idx) },
                        onLike = { appState.toggleLike(song) },
                        onAddToQueue = { appState.player.addToQueue(song) },
                    )
                }
            }
        }
    }
}
