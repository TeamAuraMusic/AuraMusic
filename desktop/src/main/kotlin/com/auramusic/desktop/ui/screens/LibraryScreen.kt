package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.data.DownloadEntry
import com.auramusic.desktop.data.StoredPlaylist
import com.auramusic.desktop.data.toSongItem
import com.auramusic.desktop.domain.LibraryTab
import com.auramusic.desktop.ui.components.ArtworkImage
import com.auramusic.desktop.ui.components.SongRow
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem

/**
 * Library backed by local JSON storage (and the account when signed in):
 * liked songs, playlists, saved albums and saved artists all survive a restart.
 */
@Composable
fun LibraryScreen(appState: AppState, modifier: Modifier = Modifier) {
    val likedSongs  by appState.likedSongs.collectAsState()
    val likedIds    by appState.likedSongIds.collectAsState()
    val albums      by appState.savedAlbums.collectAsState()
    val artists     by appState.savedArtists.collectAsState()
    val playlists   by appState.playlists.collectAsState()
    val playerState by appState.player.playerState.collectAsState()
    val account     by appState.account.collectAsState()
    val loading     by appState.libraryLoading.collectAsState()
    val downloads   by appState.downloads.downloads.collectAsState()
    val downloading by appState.downloads.downloading.collectAsState()

    var selectedTab by remember { mutableStateOf(LibraryTab.LIKED_SONGS) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<StoredPlaylist?>(null) }

    val localPlaylists = playlists.filter { it.isLocal }
    val remotePlaylists = playlists.filterNot { it.isLocal }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Library", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), modifier = Modifier.weight(1f))
            if (account.isSignedIn) {
                Text(
                    account.name.ifBlank { "Signed in" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = { appState.refreshRemoteLibrary() }) {
                        Icon(Icons.Filled.Refresh, "Refresh from account")
                    }
                }
            }
            if (selectedTab == LibraryTab.PLAYLISTS) {
                FilledTonalButton(onClick = { showCreateDialog = true }, shape = CircleShape) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New playlist")
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LibraryTab.entries) { tab ->
                val count = when (tab) {
                    LibraryTab.LIKED_SONGS -> likedSongs.size
                    LibraryTab.PLAYLISTS   -> playlists.size
                    LibraryTab.ALBUMS      -> albums.size
                    LibraryTab.ARTISTS     -> artists.size
                    LibraryTab.DOWNLOADS   -> downloads.size
                }
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text("${tab.label} (${count})") },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when (selectedTab) {
            LibraryTab.LIKED_SONGS -> LikedSongsTab(
                songs = likedSongs,
                likedIds = likedIds,
                playingId = playerState.currentItem?.song?.id,
                onPlayAll = { index -> appState.playAll(likedSongs, index) },
                onLike = { appState.toggleLike(it) },
                onQueue = { appState.player.addToQueue(it) },
                onRadio = { appState.startRadio(it) },
            )

            LibraryTab.PLAYLISTS -> PlaylistsTab(
                local = localPlaylists,
                remote = remotePlaylists,
                signedIn = account.isSignedIn,
                onOpenLocal = { appState.openLibraryPlaylist(it) },
                onOpenRemote = { appState.openPlaylist(it) },
                onRename = { renaming = it },
                onDelete = { appState.deletePlaylist(it.id) },
                onCreate = { showCreateDialog = true },
            )

            LibraryTab.ALBUMS -> AlbumGridTab(
                albums = albums,
                onOpen = { appState.openAlbum(it) },
            )

            LibraryTab.ARTISTS -> ArtistGridTab(
                artists = artists,
                onOpen = { appState.openArtist(it) },
            )

            LibraryTab.DOWNLOADS -> DownloadsTab(
                entries = downloads,
                downloading = downloading,
                likedIds = likedIds,
                playingId = playerState.currentItem?.song?.id,
                onPlayAll = { index ->
                    appState.playAll(downloads.map { it.song.toSongItem() }, index)
                },
                onDelete = { appState.deleteDownload(it) },
            )
        }
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = "New playlist",
            initial = "",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                appState.createPlaylist(name)
                showCreateDialog = false
            },
        )
    }

    renaming?.let { playlist ->
        PlaylistNameDialog(
            title = "Rename playlist",
            initial = playlist.title,
            onDismiss = { renaming = null },
            onConfirm = { name ->
                appState.renamePlaylist(playlist.id, name)
                renaming = null
            },
        )
    }
}

// ── Liked songs ───────────────────────────────────────────────────────────────

@Composable
private fun LikedSongsTab(
    songs: List<SongItem>,
    likedIds: Set<String>,
    playingId: String?,
    onPlayAll: (Int) -> Unit,
    onLike: (SongItem) -> Unit,
    onQueue: (SongItem) -> Unit,
    onRadio: (SongItem) -> Unit,
) {
    if (songs.isEmpty()) {
        EmptyLibrary(
            title = "No liked songs yet",
            subtitle = "Tap the heart on any song — likes are saved and sync to your account when signed in.",
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
    ) {
        itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
            SongRow(
                song = song,
                isPlaying = song.id == playingId,
                isLiked = song.id in likedIds,
                index = index,
                onPlay = { onPlayAll(index) },
                onLike = { onLike(song) },
                onAddToQueue = { onQueue(song) },
                onStartRadio = { onRadio(song) },
            )
        }
    }
}

// ── Playlists ─────────────────────────────────────────────────────────────────

@Composable
private fun PlaylistsTab(
    local: List<StoredPlaylist>,
    remote: List<StoredPlaylist>,
    signedIn: Boolean,
    onOpenLocal: (StoredPlaylist) -> Unit,
    onOpenRemote: (PlaylistItem) -> Unit,
    onRename: (StoredPlaylist) -> Unit,
    onDelete: (StoredPlaylist) -> Unit,
    onCreate: () -> Unit,
) {
    if (local.isEmpty() && remote.isEmpty()) {
        EmptyLibrary(
            title = "No playlists",
            subtitle = if (signedIn) {
                "Create a playlist here, or sync playlists from your YouTube Music account."
            } else {
                "Create your own playlist, or sign in to see the playlists in your account."
            },
            action = "Create playlist" to onCreate,
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (local.isNotEmpty()) {
            item(key = "local-header") { LibrarySectionHeader("Your playlists") }
            items(local, key = { it.id }) { playlist ->
                PlaylistRow(
                    title = playlist.title,
                    subtitle = "${playlist.songs.size} songs",
                    thumbnail = playlist.thumbnail,
                    onClick = { onOpenLocal(playlist) },
                    onRename = { onRename(playlist) },
                    onDelete = { onDelete(playlist) },
                )
            }
        }
        if (remote.isNotEmpty()) {
            item(key = "remote-header") { LibrarySectionHeader("From your account") }
            items(remote, key = { it.id }) { playlist ->
                PlaylistRow(
                    title = playlist.title,
                    subtitle = listOfNotNull(playlist.author, playlist.songCountText).joinToString(" • "),
                    thumbnail = playlist.thumbnail,
                    onClick = {
                        onOpenRemote(
                            PlaylistItem(
                                id = playlist.id,
                                title = playlist.title,
                                author = playlist.author?.let { com.auramusic.innertube.models.Artist(it, null) },
                                songCountText = playlist.songCountText,
                                thumbnail = playlist.thumbnail,
                                playEndpoint = null,
                                shuffleEndpoint = null,
                                radioEndpoint = null,
                            ),
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun PlaylistRow(
    title: String,
    subtitle: String,
    thumbnail: String?,
    onClick: () -> Unit,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ArtworkImage(thumbnail, title, Modifier.size(48.dp), cornerRadius = 6)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        onRename?.let {
            IconButton(onClick = it, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Edit, "Rename", modifier = Modifier.size(18.dp))
            }
        }
        onDelete?.let {
            IconButton(onClick = it, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Filled.Delete, "Delete", modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ── Albums / artists ─────────────────────────────────────────────────────────

@Composable
private fun AlbumGridTab(albums: List<AlbumItem>, onOpen: (AlbumItem) -> Unit) {
    if (albums.isEmpty()) {
        EmptyLibrary(
            title = "No saved albums",
            subtitle = "Save an album from its page and it will show up here.",
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
    ) {
        items(albums.chunked(6), key = { row -> row.first().id }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { album ->
                    Column(
                        modifier = Modifier.width(140.dp).clickable { onOpen(album) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Card(onClick = { onOpen(album) }, modifier = Modifier.size(140.dp), shape = RoundedCornerShape(16.dp)) {
                            ArtworkImage(album.thumbnail, album.title, Modifier.fillMaxSize(), cornerRadius = 16)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(album.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            album.artists?.joinToString(", ") { it.name } ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ArtistGridTab(artists: List<ArtistItem>, onOpen: (ArtistItem) -> Unit) {
    if (artists.isEmpty()) {
        EmptyLibrary(
            title = "No saved artists",
            subtitle = "Save an artist from their page and they will show up here.",
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
    ) {
        items(artists.chunked(6), key = { row -> row.first().id }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { artist ->
                    Column(
                        modifier = Modifier.width(120.dp).clickable { onOpen(artist) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Card(onClick = { onOpen(artist) }, modifier = Modifier.size(120.dp), shape = CircleShape) {
                            ArtworkImage(artist.thumbnail, artist.title, Modifier.fillMaxSize(), cornerRadius = 60)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(artist.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ── Shared bits ───────────────────────────────────────────────────────────────

@Composable
private fun LibrarySectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
    )
}

@Composable
private fun EmptyLibrary(
    title: String,
    subtitle: String,
    action: Pair<String, () -> Unit>? = null,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Icon(
                Icons.Filled.LibraryMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            action?.let { (label, onClick) ->
                Spacer(Modifier.height(12.dp))
                Button(onClick = onClick) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(label)
                }
            }
        }
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun DownloadsTab(
    entries: List<DownloadEntry>,
    downloading: Set<String>,
    likedIds: Set<String>,
    playingId: String?,
    onPlayAll: (Int) -> Unit,
    onDelete: (String) -> Unit,
) {
    if (entries.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Filled.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                    modifier = Modifier.size(48.dp),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "No downloads yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Download a song to play it offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        itemsIndexed(entries, key = { _, e -> e.song.id }) { index, entry ->
            val song = entry.song.toSongItem()
            SongRow(
                song = song,
                isPlaying = song.id == playingId,
                isLiked = song.id in likedIds,
                index = null,
                onPlay = { onPlayAll(index) },
                onRemove = { onDelete(song.id) },
            )
        }
    }
}
