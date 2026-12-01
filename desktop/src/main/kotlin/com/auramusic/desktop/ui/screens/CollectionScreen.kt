package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.navigation.Screen
import com.auramusic.desktop.ui.components.ArtworkImage
import com.auramusic.desktop.ui.components.SongRow
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem

/**
 * Unified detail page for albums, artists, playlists and mood/genre pages.
 *
 * Reads the currently-open collection from [AppState.detailSongs] (loaded by
 * [AppState.openAlbum] / [openArtist] / [openPlaylist]) or, for moods, from the
 * mood sections, and shows a hero header plus the real track list.
 */
@Composable
fun CollectionScreen(appState: AppState, modifier: Modifier = Modifier) {
    val screen = appState.nav.current
    val collection = when (screen) {
        is Screen.AlbumDetail    -> screen.album
        is Screen.ArtistDetail   -> screen.artist
        is Screen.PlaylistDetail -> screen.playlist
        else                     -> null
    }
    val isMood = screen is Screen.MoodDetail

    val detailSongs by appState.detailSongs.collectAsState()
    val detailLoading by appState.detailLoading.collectAsState()
    val detailError by appState.detailError.collectAsState()
    val moodSections by appState.moodSections.collectAsState()
    val moodLoading by appState.moodLoading.collectAsState()
    val moodTitle by appState.moodTitle.collectAsState()

    val songs: List<SongItem> = if (isMood) {
        moodSections.flatMap { it.items }.filterIsInstance<SongItem>().distinctBy { it.id }
    } else {
        detailSongs
    }
    val loading = if (isMood) moodLoading else detailLoading
    val error = if (isMood) null else detailError

    val playerState by appState.player.playerState.collectAsState()
    val likedIds by appState.likedSongIds.collectAsState()
    val albums by appState.savedAlbums.collectAsState()
    val artists by appState.savedArtists.collectAsState()
    val playlists by appState.playlists.collectAsState()

    val title: String = when {
        isMood -> moodTitle
        collection is AlbumItem -> collection.title
        collection is ArtistItem -> collection.title
        collection is PlaylistItem -> collection.title
        else -> ""
    }
    val subtitle: String = when (collection) {
        is AlbumItem    -> collection.artists?.joinToString(", ") { it.name } ?: "Album"
        is ArtistItem   -> "Artist"
        is PlaylistItem -> collection.author?.name ?: "Playlist"
        else            -> ""
    }
    val meta: String = when {
        isMood -> "${songs.size} songs"
        collection is AlbumItem -> collection.year?.toString() ?: ""
        collection is PlaylistItem -> listOfNotNull(
            collection.songCountText,
            collection.author?.name,
        ).joinToString(" • ")
        else -> ""
    }
    val artwork: String? = when (collection) {
        is AlbumItem    -> collection.thumbnail
        is ArtistItem   -> collection.thumbnail
        is PlaylistItem -> collection.thumbnail
        else            -> songs.firstOrNull()?.thumbnail
    }
    val circular = collection is ArtistItem

    val albumSaved = (collection as? AlbumItem)?.let { album -> albums.any { it.id == album.id } } ?: false
    val artistSaved = (collection as? ArtistItem)?.let { artist -> artists.any { it.id == artist.id } } ?: false

    // Local playlist being viewed? Used to show remove actions.
    val localPlaylist = (collection as? PlaylistItem)?.let { item ->
        playlists.firstOrNull { it.id == item.id && it.isLocal }
    }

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
                    if (songs.isNotEmpty()) {
                        IconButton(onClick = { appState.startRadio(songs.first()) }) {
                            Icon(Icons.Filled.Radio, "Start radio")
                        }
                    }
                    when (collection) {
                        is AlbumItem -> FilledTonalIconButton(
                            onClick = { appState.toggleSaveAlbum(collection) },
                        ) {
                            Icon(
                                if (albumSaved) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                if (albumSaved) "Remove album from library" else "Save album",
                            )
                        }
                        is ArtistItem -> FilledTonalIconButton(
                            onClick = { appState.toggleSaveArtist(collection) },
                        ) {
                            Icon(
                                if (artistSaved) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                if (artistSaved) "Unsubscribe" else "Save artist",
                            )
                        }
                        else -> Unit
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
                        onStartRadio = { appState.startRadio(song) },
                        onRemove = if (localPlaylist != null) {
                            { appState.removeFromPlaylist(localPlaylist.id, song.id) }
                        } else null,
                    )
                }
            }
        }
    }
}
