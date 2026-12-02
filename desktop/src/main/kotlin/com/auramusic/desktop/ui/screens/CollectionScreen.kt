package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.data.StoredPlaylist
import com.auramusic.desktop.domain.MoodTile
import com.auramusic.desktop.navigation.Screen
import com.auramusic.desktop.ui.components.ArtworkImage
import com.auramusic.desktop.ui.components.SongRow
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.Artist
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import com.auramusic.innertube.models.YTItem

/**
 * Unified detail page for albums, artists, playlists and mood/genre pages.
 *
 * The layouts follow the mobile app: an overline + title hero with artwork,
 * metadata chips and the playback/subscribe actions, followed by the mobile
 * shelves (songs, other versions, artist sections, …).
 */
@Composable
fun CollectionScreen(appState: AppState, modifier: Modifier = Modifier) {
    when (val screen = appState.nav.current) {
        is Screen.AlbumDetail -> AlbumDetailScreen(appState, screen.album, modifier)
        is Screen.ArtistDetail -> ArtistDetailScreen(appState, screen.artist, modifier)
        is Screen.PlaylistDetail -> PlaylistDetailScreen(appState, screen.playlist, modifier)
        is Screen.MoodDetail -> MoodDetailScreen(appState, screen.mood, modifier)
        else -> {}
    }
}

// ── Album ─────────────────────────────────────────────────────────────────────

@Composable
private fun AlbumDetailScreen(appState: AppState, album: AlbumItem, modifier: Modifier = Modifier) {
    val page by appState.albumDetail.collectAsState()
    val fallbackSongs by appState.detailSongs.collectAsState()
    val loading by appState.detailLoading.collectAsState()
    val error by appState.detailError.collectAsState()
    val playerState by appState.player.playerState.collectAsState()
    val likedIds by appState.likedSongIds.collectAsState()
    val savedAlbums by appState.savedAlbums.collectAsState()

    val songs = page?.songs ?: fallbackSongs
    val artists = page?.album?.artists ?: album.artists.orEmpty()
    val year = page?.album?.year ?: album.year
    val saved = savedAlbums.any { it.id == album.id || it.browseId == album.browseId }
    val otherVersions = page?.otherVersions.orEmpty()
    val totalSeconds = songs.sumOf { it.duration ?: 0 }

    Column(modifier.fillMaxSize()) {
        DetailTopBar(album.title) { appState.nav.back() }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "hero") {
                CollectionHero(
                    overline = "Album",
                    title = page?.album?.title ?: album.title,
                    artwork = page?.album?.thumbnail ?: album.thumbnail,
                    artists = artists,
                    onOpenArtist = { id, name -> appState.openArtistRef(id, name) },
                    chips = listOfNotNull(
                        year?.toString(),
                        if (songs.isNotEmpty()) "${songs.size} songs" else null,
                        totalSeconds.takeIf { it > 0 }?.let(::formatTotalDuration),
                    ),
                ) {
                    IconAction(
                        icon = if (saved) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        description = if (saved) "Remove album from library" else "Save album",
                        active = saved,
                        onClick = { appState.toggleSaveAlbum(album) },
                    )
                    PlayPill(enabled = songs.isNotEmpty()) { appState.playAll(songs) }
                    ShufflePill(enabled = songs.size > 1) { appState.playAll(songs.shuffled()) }
                    IconAction(Icons.Filled.PlaylistAdd, "Add to queue") {
                        songs.forEach { appState.player.addToQueue(it) }
                    }
                    if (songs.isNotEmpty()) {
                        IconAction(Icons.Filled.Radio, "Start radio") {
                            appState.startRadio(songs.first())
                        }
                    }
                }
            }

            when {
                loading && songs.isEmpty() -> item(key = "loading") { LoadingBox() }
                error != null && songs.isEmpty() -> item(key = "error") { ErrorBox(error ?: "") }
                songs.isEmpty() -> item(key = "empty") { EmptyBox("This album has no playable songs.") }
                else -> {
                    item(key = "songs-header") { SectionHeading("Songs") }
                    itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                        SongRow(
                            song = song,
                            isPlaying = playerState.currentItem?.song?.id == song.id,
                            isLiked = song.id in likedIds,
                            index = index,
                            onPlay = { appState.playAll(songs, startIndex = index) },
                            onLike = { appState.toggleLike(song) },
                            onAddToQueue = { appState.player.addToQueue(song) },
                            onStartRadio = { appState.startRadio(song) },
                        )
                    }
                }
            }

            if (otherVersions.isNotEmpty()) {
                item(key = "other-header") { SectionHeading("Other versions") }
                item(key = "other-row") {
                    CollectionShelf(
                        items = otherVersions.distinctBy { it.id },
                        onOpenItem = { item ->
                            if (item is SongItem) appState.playSong(item)
                            else appState.openItem(item)
                        },
                    )
                }
            }
        }
    }
}

// ── Artist ────────────────────────────────────────────────────────────────────

@Composable
private fun ArtistDetailScreen(appState: AppState, artist: ArtistItem, modifier: Modifier = Modifier) {
    val page by appState.artistPage.collectAsState()
    val fallbackSongs by appState.detailSongs.collectAsState()
    val loading by appState.detailLoading.collectAsState()
    val error by appState.detailError.collectAsState()
    val playerState by appState.player.playerState.collectAsState()
    val likedIds by appState.likedSongIds.collectAsState()
    val savedArtists by appState.savedArtists.collectAsState()
    val likedSongs by appState.likedSongs.collectAsState()
    val savedAlbums by appState.savedAlbums.collectAsState()

    val hero = page?.artist ?: artist
    val subscribed = savedArtists.any { it.id == artist.id || it.channelId == artist.channelId }
    val description = page?.description.orEmpty()
    val subscriberCount = page?.subscriberCountText
    val monthlyListeners = page?.monthlyListenerCount

    val sections = page?.sections.orEmpty()
    val allOnlineSongs = sections.flatMap { it.items }.filterIsInstance<SongItem>()
    val localSongs = likedSongs.filter { song -> song.artists.any { it.id == artist.id } }
    val localAlbums = savedAlbums.filter { album ->
        album.artists.orEmpty().any { it.id == artist.id }
    }
    val playable = localSongs.ifEmpty { allOnlineSongs }.ifEmpty { fallbackSongs }
    val chips = listOfNotNull(subscriberCount, monthlyListeners)
        .filter { it.isNotBlank() }

    var aboutExpanded by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize()) {
        DetailTopBar(hero.title) { appState.nav.back() }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "hero") {
                CollectionHero(
                    overline = "Artist",
                    title = hero.title,
                    artwork = hero.thumbnail ?: artist.thumbnail,
                    circular = true,
                    chips = chips,
                ) {
                    IconAction(
                        icon = if (subscribed) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        description = if (subscribed) "Unsubscribe" else "Subscribe",
                        active = subscribed,
                        onClick = { appState.toggleSaveArtist(artist) },
                    )
                    ShufflePill(enabled = playable.isNotEmpty()) {
                        appState.playAll(playable.shuffled())
                    }
                    if (playable.isNotEmpty()) {
                        OutlinedPill(Icons.Filled.Radio, "Radio") {
                            appState.startArtistRadio(artist)
                        }
                    }
                }
            }

            if (description.isNotBlank()) {
                item(key = "about") {
                    AboutArtistCard(
                        description = description,
                        expanded = aboutExpanded,
                        onToggle = { aboutExpanded = !aboutExpanded },
                    )
                }
            }

            when {
                loading && page == null -> item(key = "loading") { LoadingBox() }
                page == null && error != null -> item(key = "error") { ErrorBox(error ?: "") }
                page == null -> {
                    // Local-only artist: show the saved songs and albums.
                    if (fallbackSongs.isNotEmpty()) {
                        item(key = "local-songs-header") { SectionHeading("Songs") }
                        itemsIndexed(fallbackSongs, key = { _, s -> s.id }) { index, song ->
                            SongRow(
                                song = song,
                                isPlaying = playerState.currentItem?.song?.id == song.id,
                                isLiked = song.id in likedIds,
                                index = index,
                                onPlay = { appState.playAll(fallbackSongs, startIndex = index) },
                                onLike = { appState.toggleLike(song) },
                                onAddToQueue = { appState.player.addToQueue(song) },
                                onStartRadio = { appState.startRadio(song) },
                            )
                        }
                    }
                    if (localAlbums.isNotEmpty()) {
                        item(key = "local-albums-header") { SectionHeading("Albums") }
                        item(key = "local-albums-row") {
                            CollectionShelf(items = localAlbums, onOpenItem = { item ->
                            if (item is SongItem) appState.playSong(item)
                            else appState.openItem(item)
                        })
                        }
                    }
                    if (fallbackSongs.isEmpty() && localAlbums.isEmpty()) {
                        item(key = "empty") { EmptyBox("This artist has no songs on YouTube Music.") }
                    }
                }
                else -> {
                    sections.forEachIndexed { sectionIndex, section ->
                        if (section.items.isEmpty()) return@forEachIndexed
                        item(key = "section-header-$sectionIndex") {
                            SectionHeading(section.title)
                        }
                        if (section.items.firstOrNull() is SongItem) {
                            itemsIndexed(
                                items = section.items.filterIsInstance<SongItem>().distinctBy { it.id },
                                key = { idx, song -> "section-$sectionIndex-song-$idx-${song.id}" },
                            ) { index, song ->
                                SongRow(
                                    song = song,
                                    isPlaying = playerState.currentItem?.song?.id == song.id,
                                    isLiked = song.id in likedIds,
                                    onPlay = {
                                        appState.playAll(
                                            section.items.filterIsInstance<SongItem>(),
                                            startIndex = index,
                                        )
                                    },
                                    onLike = { appState.toggleLike(song) },
                                    onAddToQueue = { appState.player.addToQueue(song) },
                                    onStartRadio = { appState.startRadio(song) },
                                )
                            }
                        } else {
                            item(key = "section-row-$sectionIndex") {
                                CollectionShelf(
                                    items = section.items.distinctBy { it.id },
                                    onOpenItem = { item ->
                                        if (item is SongItem) appState.playSong(item)
                                        else appState.openItem(item)
                                    },
                                )
                            }
                        }
                    }

                    if (localAlbums.isNotEmpty() && page == null) {
                        // kept for the local fallback branch above
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutArtistCard(description: String, expanded: Boolean, onToggle: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "About the artist",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (description.length > 220) {
                TextButton(onClick = onToggle, contentPadding = PaddingValues(0.dp)) {
                    Text(if (expanded) "Show less" else "Show more")
                }
            }
        }
    }
}

// ── Playlist ──────────────────────────────────────────────────────────────────

@Composable
private fun PlaylistDetailScreen(appState: AppState, playlist: PlaylistItem, modifier: Modifier = Modifier) {
    val page by appState.playlistDetail.collectAsState()
    val fallbackSongs by appState.detailSongs.collectAsState()
    val loading by appState.detailLoading.collectAsState()
    val error by appState.detailError.collectAsState()
    val playerState by appState.player.playerState.collectAsState()
    val likedIds by appState.likedSongIds.collectAsState()
    val localPlaylists by appState.playlists.collectAsState()

    val local = localPlaylists.firstOrNull { it.id == playlist.id }
    val header = page?.playlist
    val songs = page?.songs ?: fallbackSongs
    val title = header?.title ?: local?.title ?: playlist.title
    val thumbnail = header?.thumbnail
        ?: local?.thumbnail
        ?: playlist.thumbnail
        ?: songs.firstOrNull()?.thumbnail
    val author = header?.author ?: playlist.author
    val songCount = local?.songCountText ?: header?.songCountText
    val totalSeconds = songs.sumOf { it.duration ?: 0 }
    val isLocal = local != null || playlist.id.startsWith("local:")

    Column(modifier.fillMaxSize()) {
        DetailTopBar(title) { appState.nav.back() }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "hero") {
                CollectionHero(
                    overline = if (isLocal) "Playlist" else "Playlist",
                    title = title,
                    artwork = thumbnail,
                    artists = listOfNotNull(author),
                    onOpenArtist = { id, name -> appState.openArtistRef(id, name) },
                    chips = listOfNotNull(
                        songCount,
                        if (songs.isNotEmpty()) "${songs.size} songs" else null,
                        totalSeconds.takeIf { it > 0 }?.let(::formatTotalDuration),
                    ),
                ) {
                    PlayPill(enabled = songs.isNotEmpty()) { appState.playAll(songs) }
                    ShufflePill(enabled = songs.size > 1) { appState.playAll(songs.shuffled()) }
                    IconAction(Icons.Filled.PlaylistAdd, "Add to queue") {
                        songs.forEach { appState.player.addToQueue(it) }
                    }
                    if (songs.isNotEmpty()) {
                        IconAction(Icons.Filled.Radio, "Start radio") {
                            appState.startRadio(songs.first())
                        }
                    }
                    if (local != null) {
                        IconAction(Icons.Filled.Delete, "Delete playlist") {
                            appState.deletePlaylist(local.id)
                        }
                    }
                }
            }

            when {
                loading && songs.isEmpty() -> item(key = "loading") { LoadingBox() }
                error != null && songs.isEmpty() -> item(key = "error") { ErrorBox(error ?: "") }
                songs.isEmpty() -> item(key = "empty") { EmptyBox("This playlist has no playable songs.") }
                else -> {
                    item(key = "songs-header") { SectionHeading("Songs") }
                    itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                        SongRow(
                            song = song,
                            isPlaying = playerState.currentItem?.song?.id == song.id,
                            isLiked = song.id in likedIds,
                            index = index,
                            onPlay = { appState.playAll(songs, startIndex = index) },
                            onLike = { appState.toggleLike(song) },
                            onAddToQueue = { appState.player.addToQueue(song) },
                            onStartRadio = { appState.startRadio(song) },
                            onRemove = if (local != null) {
                                { appState.removeFromPlaylist(local.id, song.id) }
                            } else null,
                        )
                    }
                }
            }
        }
    }
}

// ── Mood / genre ─────────────────────────────────────────────────────────────

@Composable
private fun MoodDetailScreen(appState: AppState, mood: MoodTile, modifier: Modifier = Modifier) {
    val moodTitle by appState.moodTitle.collectAsState()
    val moodSections by appState.moodSections.collectAsState()
    val moodLoading by appState.moodLoading.collectAsState()
    val playerState by appState.player.playerState.collectAsState()
    val likedIds by appState.likedSongIds.collectAsState()

    val songs = moodSections.flatMap { it.items }.filterIsInstance<SongItem>().distinctBy { it.id }
    val title = moodTitle.ifBlank { mood.title }

    Column(modifier.fillMaxSize()) {
        DetailTopBar(title) { appState.nav.back() }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "hero") {
                CollectionHero(
                    overline = "Mood",
                    title = title,
                    artwork = songs.firstOrNull()?.thumbnail,
                    chips = listOfNotNull(
                        if (songs.isNotEmpty()) "${songs.size} songs" else null,
                    ),
                ) {
                    PlayPill(enabled = songs.isNotEmpty()) { appState.playAll(songs) }
                    ShufflePill(enabled = songs.size > 1) { appState.playAll(songs.shuffled()) }
                }
            }

            when {
                moodLoading && songs.isEmpty() -> item(key = "loading") { LoadingBox() }
                songs.isEmpty() -> item(key = "empty") {
                    EmptyBox("No tracks found for this mood.")
                }
                else -> {
                    item(key = "songs-header") { SectionHeading("Songs") }
                    itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                        SongRow(
                            song = song,
                            isPlaying = playerState.currentItem?.song?.id == song.id,
                            isLiked = song.id in likedIds,
                            index = index,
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
}

// ── Shared pieces ─────────────────────────────────────────────────────────────

@Composable
private fun DetailTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Filled.ArrowBack, "Back")
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CollectionHero(
    overline: String,
    title: String,
    artwork: String?,
    circular: Boolean = false,
    chips: List<String> = emptyList(),
    artists: List<Artist> = emptyList(),
    onOpenArtist: ((String, String) -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .clip(if (circular) CircleShape else RoundedCornerShape(20.dp)),
        ) {
            ArtworkImage(
                url = artwork,
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = if (circular) 110 else 20,
            )
        }

        Spacer(Modifier.width(24.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = overline.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 2.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (artists.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                ArtistLinks(artists, onOpenArtist)
            }
            if (chips.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chips.forEach { MetaChip(it) }
                }
            }
            Spacer(Modifier.height(22.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}

@Composable
private fun ArtistLinks(artists: List<Artist>, onOpenArtist: ((String, String) -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        artists.forEachIndexed { index, artist ->
            val canOpen = artist.id != null && onOpenArtist != null
            val modifier = if (canOpen) {
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onOpenArtist?.invoke(artist.id!!, artist.name) }
                    .padding(horizontal = 2.dp)
                    .pointerHoverIcon(PointerIcon.Hand)
            } else {
                Modifier.padding(horizontal = 2.dp)
            }
            Text(
                text = artist.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (canOpen) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = modifier,
            )
            if (index != artists.lastIndex) {
                Text(
                    ", ",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MetaChip(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun PlayPill(enabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(50)) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text("Play")
    }
}

@Composable
private fun ShufflePill(enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, enabled = enabled, shape = RoundedCornerShape(50)) {
        Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Shuffle")
    }
}

@Composable
private fun OutlinedPill(icon: ImageVector, label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, shape = RoundedCornerShape(50)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun IconAction(
    icon: ImageVector,
    description: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(onClick = onClick) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (active) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun CollectionShelf(items: List<YTItem>, onOpenItem: (YTItem) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { "${it::class.simpleName}-${it.id}" }) { item ->
            val title = item.title
            val subtitle = when (item) {
                is AlbumItem -> item.artists?.joinToString(", ") { it.name }
                is ArtistItem -> "Artist"
                is PlaylistItem -> item.author?.name
                is SongItem -> item.artists.joinToString(", ") { it.name }
                else -> null
            }
            CollectionCard(
                title = title,
                subtitle = subtitle,
                artwork = item.thumbnail,
                circular = item is ArtistItem,
                onClick = { onOpenItem(item) },
            )
        }
    }
}

@Composable
private fun CollectionCard(
    title: String,
    subtitle: String?,
    artwork: String?,
    circular: Boolean = false,
    width: Dp = 150.dp,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(width)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(bottom = 4.dp),
    ) {
        ArtworkImage(
            url = artwork,
            contentDescription = title,
            modifier = Modifier
                .size(width)
                .clip(if (circular) CircleShape else RoundedCornerShape(10.dp)),
            cornerRadius = if (circular) (width.value / 2).toInt() else 10,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LoadingBox() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorBox(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(message, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun EmptyBox(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            message,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun AppState.openArtistRef(id: String, name: String) {
    openArtist(
        com.auramusic.innertube.models.ArtistItem(
            id = id,
            title = name,
            thumbnail = null,
            channelId = null,
            shuffleEndpoint = null,
            radioEndpoint = null,
        )
    )
}

private fun formatTotalDuration(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return when {
        hours > 0 && minutes > 0 -> "$hours hr $minutes min"
        hours > 0 -> "$hours hr"
        else -> "$minutes min"
    }
}
