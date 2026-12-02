package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.domain.SimilarTo
import com.auramusic.desktop.ui.components.ArtworkImage
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import com.auramusic.innertube.pages.HomePage
import kotlinx.coroutines.launch

/**
 * Home screen with the same structure as the mobile app:
 *
 *  Speed dial → Quick picks → From the community → Keep listening →
 *  Forgotten favourites → Similar to <artist> → YouTube feed
 *  (Music videos for you, Moods and genres, …).
 */
@Composable
fun HomeScreen(appState: AppState, modifier: Modifier = Modifier) {
    val sections       by appState.homeSections.collectAsState()
    val loading        by appState.homeLoading.collectAsState()
    val error          by appState.homeError.collectAsState()
    val quickPicks     by appState.quickPicks.collectAsState()
    val keepListening  by appState.keepListening.collectAsState()
    val forgotten      by appState.forgottenFavorites.collectAsState()
    val speedDial      by appState.speedDial.collectAsState()
    val similarTo      by appState.similarTo.collectAsState()
    val community      by appState.communityPlaylists.collectAsState()
    val playerState    by appState.player.playerState.collectAsState()

    LaunchedEffect(Unit) {
        if (sections.isEmpty()) appState.loadHome()
    }

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val columnState = rememberLazyListState()
    val rowStates = remember { mutableStateMapOf<String, LazyListState>() }

    /** State of the horizontally scrollable row nearest the top of the viewport. */
    fun activeRow(): LazyListState? {
        val key = columnState.layoutInfo.visibleItemsInfo
            .firstOrNull { (it.key as? String)?.startsWith("row-") == true }
            ?.key as? String
        return key?.let { rowStates[it] }
    }

    LaunchedEffect(Unit) {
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
                        val row = activeRow() ?: return@onPreviewKeyEvent false
                        scope.launch { row.animateScrollBy(step * 2f) }
                        true
                    }
                    Key.DirectionLeft -> {
                        val row = activeRow() ?: return@onPreviewKeyEvent false
                        scope.launch { row.animateScrollBy(-step * 2f) }
                        true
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
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        greetingText(),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { appState.loadHome() }, enabled = !loading) {
                        Icon(Icons.Filled.Refresh, "Refresh")
                    }
                }
            }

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

            // ── Wrapped entry card ────────────────────────────────────────────
            item(key = "wrapped-card") {
                WrappedEntryCard(onClick = { appState.nav.navigate(com.auramusic.desktop.navigation.Screen.Wrapped) })
            }

            // ── Speed dial ────────────────────────────────────────────────────
            if (speedDial.isNotEmpty()) {
                item(key = "speed-dial") {
                    SectionTitle("Speed dial")
                    SpeedDialGrid(
                        songs = speedDial,
                        playingId = playerState.currentItem?.song?.id,
                        onPlay = { index -> appState.playAll(speedDial, startIndex = index) },
                    )
                }
            }

            // ── Quick picks ───────────────────────────────────────────────────
            if (quickPicks.isNotEmpty()) {
                item(key = "row-quick-picks") {
                    SectionTitle("Quick picks")
                    SongCardRow(
                        songs = quickPicks,
                        state = rowStates.getOrPut("row-quick-picks") { LazyListState() },
                        playingId = playerState.currentItem?.song?.id,
                        onPlay = { index -> appState.playAll(quickPicks, startIndex = index) },
                    )
                }
            }

            // ── From the community ────────────────────────────────────────────
            if (community.isNotEmpty()) {
                item(key = "row-community") {
                    SectionTitle("From the community")
                    LazyRow(
                        state = rowStates.getOrPut("row-community") { LazyListState() },
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(community, key = { it.id }) { playlist ->
                            PlaylistCard(playlist) { appState.openPlaylist(playlist) }
                        }
                    }
                }
            }

            // ── Keep listening ────────────────────────────────────────────────
            if (keepListening.isNotEmpty()) {
                item(key = "row-keep-listening") {
                    SectionTitle("Keep listening")
                    SongCardRow(
                        songs = keepListening,
                        state = rowStates.getOrPut("row-keep-listening") { LazyListState() },
                        playingId = playerState.currentItem?.song?.id,
                        onPlay = { index -> appState.playAll(keepListening, startIndex = index) },
                    )
                }
            }

            // ── Forgotten favourites ──────────────────────────────────────────
            if (forgotten.isNotEmpty()) {
                item(key = "row-forgotten") {
                    SectionTitle("Forgotten favourites")
                    SongCardRow(
                        songs = forgotten,
                        state = rowStates.getOrPut("row-forgotten") { LazyListState() },
                        playingId = playerState.currentItem?.song?.id,
                        onPlay = { index -> appState.playAll(forgotten, startIndex = index) },
                    )
                }
            }

            // ── YouTube feed sections (Music videos for you, Moods and genres…) ─
            similarTo?.let { similar ->
                if (similar.songs.isNotEmpty()) {
                    item(key = "row-similar") {
                        SimilarRow(
                            similar = similar,
                            state = rowStates.getOrPut("row-similar") { LazyListState() },
                            playingId = playerState.currentItem?.song?.id,
                            onPlay = { index -> appState.playAll(similar.songs, startIndex = index) },
                        )
                    }
                }
            }

            itemsIndexed(sections, key = { index, _ -> "section-$index" }) { _, section ->
                FeedSection(
                    section = section,
                    rowState = rowStates.getOrPut(
                        "row-feed-${section.title}-${section.items.firstOrNull()?.id}"
                    ) { LazyListState() },
                    playingId = playerState.currentItem?.song?.id,
                    onPlaySongs = { songs, index -> appState.playAll(songs, startIndex = index) },
                    onOpenItem = { appState.openItem(it) },
                )
            }
        }
    }
}

// ── Rows ──────────────────────────────────────────────────────────────────────

@Composable
private fun WrappedEntryCard(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.tertiary,
                    )
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Your AuraMusic Wrapped",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Text(
                    "See your top songs, artists and albums",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                )
            }
            Icon(
                androidx.compose.material.icons.Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
    )
}

@Composable
private fun SimilarRow(
    similar: SimilarTo,
    state: LazyListState,
    playingId: String?,
    onPlay: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(bottom = 8.dp)) {
        Text(
            "Similar to ${similar.title}",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        SongCardRow(
            songs = similar.songs,
            state = state,
            playingId = playingId,
            onPlay = onPlay,
        )
    }
}

@Composable
private fun FeedSection(
    section: HomePage.Section,
    rowState: LazyListState,
    playingId: String?,
    onPlaySongs: (List<SongItem>, Int) -> Unit,
    onOpenItem: (com.auramusic.innertube.models.YTItem) -> Unit,
) {
    Column(modifier = Modifier.padding(bottom = 8.dp)) {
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            section.label?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        val songs = section.items.filterIsInstance<SongItem>()
        if (songs.isNotEmpty()) {
            SongCardRow(
                songs = songs,
                state = rowState,
                playingId = playingId,
                onPlay = { index -> onPlaySongs(songs, index) },
            )
        } else {
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(section.items, key = { "${it.id}-${it.title}" }) { item ->
                    when (item) {
                        is AlbumItem    -> AlbumCard(item)    { onOpenItem(item) }
                        is ArtistItem   -> ArtistCard(item)   { onOpenItem(item) }
                        is PlaylistItem -> PlaylistCard(item) { onOpenItem(item) }
                        else -> {}
                    }
                }
            }
        }
    }
}

@Composable
private fun SongCardRow(
    songs: List<SongItem>,
    state: LazyListState,
    playingId: String?,
    onPlay: (Int) -> Unit,
) {
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
            SongCard(
                song = song,
                isPlaying = song.id == playingId,
                onClick = { onPlay(index) },
            )
        }
    }
}

@Composable
private fun SongCard(song: SongItem, isPlaying: Boolean, onClick: () -> Unit) {
                Column(
        modifier = Modifier
            .width(140.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(bottom = 4.dp),
    ) {
        Box {
            ArtworkImage(
                url = song.thumbnail,
                contentDescription = song.title,
                modifier = Modifier.size(140.dp),
                cornerRadius = 10,
            )
            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Playing",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            song.title,
            style = MaterialTheme.typography.bodySmall,
            color = if (isPlaying) MaterialTheme.colorScheme.primary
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
}

@Composable
private fun SpeedDialGrid(
    songs: List<SongItem>,
    playingId: String?,
    onPlay: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
        songs.chunked(SPEED_DIAL_COLUMNS).forEachIndexed { rowIndex, rowSongs ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowSongs.forEachIndexed { column, song ->
                    val index = rowIndex * SPEED_DIAL_COLUMNS + column
                    SpeedDialTile(
                        song = song,
                        isPlaying = song.id == playingId,
                        onClick = { onPlay(index) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Keep the last row left-aligned with the same tile width.
                repeat(SPEED_DIAL_COLUMNS - rowSongs.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SpeedDialTile(
    song: SongItem,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
    ) {
        ArtworkImage(
            url = song.thumbnail,
            contentDescription = song.title,
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 10,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.72f),
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp),
        ) {
            Text(
                song.title,
                style = MaterialTheme.typography.labelMedium,
                color = if (isPlaying) MaterialTheme.colorScheme.primary else Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                song.artists.joinToString(", ") { it.name },
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
        modifier = Modifier.width(140.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(onClick = onClick, modifier = Modifier.size(140.dp),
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

private const val SPEED_DIAL_COLUMNS = 6

private fun greetingText(): String {
    val hour = java.time.LocalTime.now().hour
    return when {
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }
}
