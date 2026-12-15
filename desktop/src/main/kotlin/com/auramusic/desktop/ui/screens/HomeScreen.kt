package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.domain.SimilarTo
import com.auramusic.desktop.ui.components.ArtworkImage
import com.auramusic.desktop.ui.components.SongRow
import com.auramusic.innertube.models.*
import com.auramusic.innertube.pages.HomePage
import kotlinx.coroutines.launch

/**
 * Desktop home, in the same order as the mobile home:
 * greeting → chips → Wrapped → Hero (Trending now) → Speed dial → Quick picks →
 * From the community → Keep listening → Forgotten favourites → Similar to →
 * YouTube feed sections (all items) → Podcasts → Mixes → Moods and genres.
 * When a chip is selected, only that feed is shown, like mobile.
 */
@Composable
fun HomeScreen(appState: AppState, modifier: Modifier = Modifier) {
    val sections        by appState.homeSections.collectAsState()
    val loading         by appState.homeLoading.collectAsState()
    val loadingMore     by appState.homeLoadingMore.collectAsState()
    val error           by appState.homeError.collectAsState()
    val chips           by appState.homeChips.collectAsState()
    val selectedChip    by appState.selectedHomeChip.collectAsState()
    val quickPicks      by appState.quickPicks.collectAsState()
    val keepListening   by appState.keepListening.collectAsState()
    val forgotten       by appState.forgottenFavorites.collectAsState()
    val speedDial       by appState.speedDial.collectAsState()
    val similarTo       by appState.similarTo.collectAsState()
    val community       by appState.communityPlaylists.collectAsState()
    val moods           by appState.homeMoods.collectAsState()
    val podcasts        by appState.homePodcasts.collectAsState()
    val mixes           by appState.homeMixes.collectAsState()
    val playerState     by appState.player.playerState.collectAsState()

    var gridMode by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        if (sections.isEmpty()) appState.loadHome()
    }

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val columnState = rememberLazyListState()
    val rowStates = remember { mutableStateMapOf<String, LazyListState>() }

    fun activeRow(): LazyListState? {
        val key = columnState.layoutInfo.visibleItemsInfo
            .firstOrNull { (it.key as? String)?.startsWith("row-") == true }
            ?.key as? String
        return key?.let { rowStates[it] }
    }

    LaunchedEffect(columnState, sections.size) {
        snapshotFlow {
            val info = columnState.layoutInfo
            info.visibleItemsInfo.lastOrNull()?.index to info.totalItemsCount
        }.collect { (last, total) ->
            if (last != null && total > 0 && last >= total - 3) appState.loadMoreHome()
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val playingId = playerState.currentItem?.song?.id
    val heroItems = remember(sections) {
        sections.flatMap { it.items }.distinctBy { it.id }.take(6)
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
                    Key.DirectionDown -> { scope.launch { columnState.animateScrollBy(step) }; true }
                    Key.DirectionUp -> { scope.launch { columnState.animateScrollBy(-step) }; true }
                    Key.DirectionRight -> {
                        val row = activeRow() ?: return@onPreviewKeyEvent false
                        scope.launch { row.animateScrollBy(step * 2f) }; true
                    }
                    Key.DirectionLeft -> {
                        val row = activeRow() ?: return@onPreviewKeyEvent false
                        scope.launch { row.animateScrollBy(-step * 2f) }; true
                    }
                    else -> false
                }
            },
    ) {
        LazyColumn(
            state = columnState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Your listening room", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(greetingText(), style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }

            if (chips.isNotEmpty()) {
                item(key = "chips") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            chips.forEach { chip ->
                                val selected = selectedChip?.title == chip.title
                                FilterChip(
                                    selected = selected,
                                    onClick = { appState.selectHomeChip(chip) },
                                    label = { Text(chip.title) },
                                    shape = CircleShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                )
                            }
                        }
                        IconButton(onClick = { gridMode = !gridMode }) {
                            Icon(
                                if (gridMode) Icons.Filled.ViewModule else Icons.Filled.ViewList,
                                contentDescription = if (gridMode) "Grid layout" else "List layout",
                            )
                        }
                    }
                }
            }

            if (loading && sections.isEmpty()) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            error?.let { msg ->
                item(key = "error") {
                    Text(msg, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                }
            }

            if (selectedChip == null) {
                item(key = "wrapped-card") {
                    WrappedEntryCard(onClick = { appState.nav.navigate(com.auramusic.desktop.navigation.Screen.Wrapped) })
                }

                if (heroItems.isNotEmpty()) {
                    item(key = "row-hero") {
                        SectionTitle("Trending now")
                        LazyRow(
                            state = rowStates.getOrPut("row-hero") { LazyListState() },
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(heroItems, key = { "hero-${it.id}-${it.title}" }) { item ->
                                HeroCard(
                                    item = item,
                                    isPlaying = item.id == playingId,
                                    onOpen = { appState.openItem(item) },
                                    onPlay = {
                                        when (item) {
                                            is SongItem -> appState.startRadio(item)
                                            is AlbumItem, is PlaylistItem, is ArtistItem -> appState.openItem(item)
                                            else -> appState.openItem(item)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                if (speedDial.isNotEmpty()) {
                    item(key = "speed-dial") {
                        SectionTitle("Speed dial")
                        SpeedDialGrid(
                            songs = speedDial,
                            playingId = playingId,
                            onPlay = { index -> appState.playAll(speedDial, startIndex = index) },
                        )
                    }
                }

                if (quickPicks.isNotEmpty()) {
                    item(key = "row-quick-picks") {
                        SectionTitle("Quick picks")
                        SongListOrGrid(
                            songs = quickPicks,
                            gridMode = gridMode,
                            state = rowStates.getOrPut("row-quick-picks") { LazyListState() },
                            playingId = playingId,
                            isLiked = { appState.isLiked(it) },
                            onToggleLike = { appState.toggleLike(it) },
                            onPlayAt = { index -> appState.playAll(quickPicks, startIndex = index) },
                            onRadio = { appState.startRadio(it) },
                        )
                    }
                }

                if (community.isNotEmpty()) {
                    item(key = "row-community") {
                        SectionTitle("From the community")
                        LazyRow(
                            state = rowStates.getOrPut("row-community") { LazyListState() },
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(community, key = { it.id }) { playlist ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .padding(8.dp),
                                ) {
                                    PlaylistCard(playlist) { appState.openPlaylist(playlist) }
                                }
                            }
                        }
                    }
                }

                if (keepListening.isNotEmpty()) {
                    item(key = "row-keep-listening") {
                        SectionTitle("Keep listening")
                        SongListOrGrid(
                            songs = keepListening,
                            gridMode = gridMode,
                            state = rowStates.getOrPut("row-keep-listening") { LazyListState() },
                            playingId = playingId,
                            isLiked = { appState.isLiked(it) },
                            onToggleLike = { appState.toggleLike(it) },
                            onPlayAt = { index -> appState.playAll(keepListening, startIndex = index) },
                            onRadio = { appState.startRadio(it) },
                        )
                    }
                }

                if (forgotten.isNotEmpty()) {
                    item(key = "row-forgotten") {
                        SectionTitle("Forgotten favourites")
                        SongListOrGrid(
                            songs = forgotten,
                            gridMode = gridMode,
                            state = rowStates.getOrPut("row-forgotten") { LazyListState() },
                            playingId = playingId,
                            isLiked = { appState.isLiked(it) },
                            onToggleLike = { appState.toggleLike(it) },
                            onPlayAt = { index -> appState.playAll(forgotten, startIndex = index) },
                            onRadio = { appState.startRadio(it) },
                        )
                    }
                }

                similarTo?.let { similar ->
                    if (similar.songs.isNotEmpty()) {
                        item(key = "row-similar") {
                            SimilarRow(
                                similar = similar,
                                state = rowStates.getOrPut("row-similar") { LazyListState() },
                                playingId = playingId,
                                appState = appState,
                                onPlay = { index -> appState.playAll(similar.songs, startIndex = index) },
                            )
                        }
                    }
                }
            }

            itemsIndexed(sections, key = { index, _ -> "section-$index" }) { _, section ->
                FeedSection(
                    section = section,
                    rowState = rowStates.getOrPut("row-feed-${section.title}-${section.items.firstOrNull()?.id}") { LazyListState() },
                    playingId = playingId,
                    gridMode = gridMode,
                    appState = appState,
                    onPlaySongs = { songs, index -> appState.playAll(songs, startIndex = index) },
                    onOpenItem = { appState.openItem(it) },
                )
            }

            if (loadingMore) {
                item(key = "loading-more") {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                }
            }

            if (selectedChip == null) {
                if (podcasts.isNotEmpty()) {
                    item(key = "row-podcasts") {
                        SectionTitle("Podcasts")
                        YTItemRowGrid(
                            items = podcasts,
                            state = rowStates.getOrPut("row-podcasts") { LazyListState() },
                            onOpenItem = { appState.openItem(it) },
                        )
                    }
                }

                if (mixes.isNotEmpty()) {
                    item(key = "row-mixes") {
                        SectionTitle("Mixes")
                        YTItemRowGrid(
                            items = mixes,
                            state = rowStates.getOrPut("row-mixes") { LazyListState() },
                            onOpenItem = { appState.openItem(it) },
                        )
                    }
                }

                if (moods.isNotEmpty()) {
                    item(key = "moods") {
                        SectionTitle("Moods and genres")
                        LazyHorizontalGrid(
                            rows = GridCells.Fixed(4),
                            modifier = Modifier.fillMaxWidth().height(232.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            gridItems(moods, key = { "${it.browseId}-${it.title}" }) { mood ->
                                Surface(
                                    onClick = { appState.openMood(mood) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    Text(
                                        mood.title,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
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
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Your AuraMusic Wrapped", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary)
                Text("See your top songs, artists and albums", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f))
            }
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

@Composable
private fun SimilarRow(
    similar: SimilarTo,
    state: LazyListState,
    playingId: String?,
    appState: AppState,
    onPlay: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(bottom = 8.dp)) {
        Text(
            "Similar to ${similar.title}",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        SongListOrGrid(
            songs = similar.songs,
            gridMode = true,
            state = state,
            playingId = playingId,
            isLiked = { appState.isLiked(it) },
            onToggleLike = { appState.toggleLike(it) },
            onPlayAt = onPlay,
            onRadio = { appState.startRadio(it) },
        )
    }
}

@Composable
private fun FeedSection(
    section: HomePage.Section,
    rowState: LazyListState,
    playingId: String?,
    gridMode: Boolean,
    appState: AppState,
    onPlaySongs: (List<SongItem>, Int) -> Unit,
    onOpenItem: (YTItem) -> Unit,
) {
    Column(modifier = Modifier.padding(bottom = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                section.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            section.label?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }

        val songs = section.items.filterIsInstance<SongItem>()
        val others = section.items.filter { it !is SongItem }
        if (songs.isNotEmpty() && others.isEmpty()) {
            if (gridMode) {
                SongCardRow(songs = songs, state = rowState, playingId = playingId, onPlay = { index -> onPlaySongs(songs, index) })
            } else {
                SongListColumn(songs = songs, playingId = playingId, appState = appState, onPlayAt = { index -> onPlaySongs(songs, index) })
            }
        } else if (section.items.isNotEmpty()) {
            YTItemRowGrid(items = section.items, state = rowState, onOpenItem = onOpenItem, playingId = playingId, onPlaySongs = onPlaySongs)
        }
    }
}

@Composable
private fun SongListOrGrid(
    songs: List<SongItem>,
    gridMode: Boolean,
    state: LazyListState,
    playingId: String?,
    isLiked: (String) -> Boolean,
    onToggleLike: (SongItem) -> Unit,
    onPlayAt: (Int) -> Unit,
    onRadio: (SongItem) -> Unit,
) {
    if (gridMode) {
        SongCardRow(songs = songs, state = state, playingId = playingId, onPlay = onPlayAt)
    } else {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            songs.take(10).forEachIndexed { index, song ->
                RoundedSongRow(
                    song = song,
                    isPlaying = song.id == playingId,
                    isLiked = isLiked(song.id),
                    onPlay = { onPlayAt(index) },
                    onLike = { onToggleLike(song) },
                    onRadio = { onRadio(song) },
                )
            }
        }
    }
}

@Composable
private fun SongListColumn(
    songs: List<SongItem>,
    playingId: String?,
    appState: AppState,
    onPlayAt: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        songs.take(10).forEachIndexed { index, song ->
            RoundedSongRow(
                song = song,
                isPlaying = song.id == playingId,
                isLiked = appState.isLiked(song.id),
                onPlay = { onPlayAt(index) },
                onLike = { appState.toggleLike(song) },
                onRadio = { appState.startRadio(song) },
            )
        }
    }
}

/** One song inside a rounded card, like the Settings cards. */
@Composable
private fun RoundedSongRow(
    song: SongItem,
    isPlaying: Boolean,
    isLiked: Boolean,
    onPlay: () -> Unit,
    onLike: () -> Unit,
    onRadio: () -> Unit,
) {
    SongRow(
        song = song,
        isPlaying = isPlaying,
        isLiked = isLiked,
        onPlay = onPlay,
        onLike = onLike,
        onStartRadio = onRadio,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun YTItemRowGrid(
    items: List<YTItem>,
    state: LazyListState,
    onOpenItem: (YTItem) -> Unit,
    playingId: String? = null,
    onPlaySongs: ((List<SongItem>, Int) -> Unit)? = null,
) {
    val songs = items.filterIsInstance<SongItem>()
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { "${it.id}-${it.title}-${it::class.simpleName}" }) { item ->
            when (item) {
                is SongItem -> SongCard(
                    song = item,
                    isPlaying = item.id == playingId,
                    onClick = {
                        if (onPlaySongs != null) {
                            val index = songs.indexOfFirst { it.id == item.id }
                            onPlaySongs(songs, if (index < 0) 0 else index)
                        }
                    },
                )
                is AlbumItem -> AlbumCard(item) { onOpenItem(item) }
                is ArtistItem -> ArtistCard(item) { onOpenItem(item) }
                is PlaylistItem -> PlaylistCard(item) { onOpenItem(item) }
                else -> {}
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
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
            SongCard(song = song, isPlaying = song.id == playingId, onClick = { onPlay(index) })
        }
    }
}

@Composable
private fun HeroCard(item: YTItem, isPlaying: Boolean, onOpen: () -> Unit, onPlay: () -> Unit) {
    val title = item.title
    val subtitle = when (item) {
        is SongItem -> item.artists.joinToString(", ") { it.name }
        is AlbumItem -> item.artists?.joinToString(", ") { it.name }.orEmpty()
        is ArtistItem -> "Artist"
        is PlaylistItem -> item.author?.name.orEmpty()
        else -> ""
    }
    Surface(
        onClick = onOpen,
        modifier = Modifier.width(320.dp).height(180.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ArtworkImage(url = item.thumbnail, contentDescription = title, modifier = Modifier.fillMaxSize(), cornerRadius = 22)
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.80f))
                )
            )
            if (isPlaying) {
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(32.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Playing", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp).fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Surface(
                onClick = onPlay,
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).size(44.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

@Composable
private fun SongCard(song: SongItem, isPlaying: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(176.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
    ) {
        ArtworkImage(url = song.thumbnail, contentDescription = song.title, modifier = Modifier.fillMaxSize(), cornerRadius = 16)
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))))
        if (isPlaying) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(28.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Playing", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
            }
        }
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text(song.title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = if (isPlaying) MaterialTheme.colorScheme.primary else Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artists.joinToString(", ") { it.name }, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SpeedDialGrid(songs: List<SongItem>, playingId: String?, onPlay: (Int) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
        songs.chunked(SPEED_DIAL_COLUMNS).forEachIndexed { rowIndex, rowSongs ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowSongs.forEachIndexed { column, song ->
                    val index = rowIndex * SPEED_DIAL_COLUMNS + column
                    SpeedDialTile(song = song, isPlaying = song.id == playingId, onClick = { onPlay(index) }, modifier = Modifier.weight(1f))
                }
                repeat(SPEED_DIAL_COLUMNS - rowSongs.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SpeedDialTile(song: SongItem, isPlaying: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.aspectRatio(1f).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        ArtworkImage(url = song.thumbnail, contentDescription = song.title, modifier = Modifier.fillMaxSize(), cornerRadius = 16)
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f))))
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)) {
            Text(song.title, style = MaterialTheme.typography.labelMedium, color = if (isPlaying) MaterialTheme.colorScheme.primary else Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(song.artists.joinToString(", ") { it.name }, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ── Card composables ──────────────────────────────────────────────────────────

@Composable
private fun AlbumCard(album: AlbumItem, onClick: () -> Unit) {
    CoverCard(title = album.title, subtitle = album.artists?.joinToString(", ") { it.name } ?: "", thumbnail = album.thumbnail, circular = false, onClick = onClick)
}

@Composable
private fun ArtistCard(artist: ArtistItem, onClick: () -> Unit) {
    Column(modifier = Modifier.width(140.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        ArtworkImage(url = artist.thumbnail, contentDescription = artist.title, modifier = Modifier.size(124.dp), cornerRadius = 62)
        Spacer(Modifier.height(8.dp))
        Text(artist.title, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Artist", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PlaylistCard(playlist: PlaylistItem, onClick: () -> Unit) {
    CoverCard(title = playlist.title, subtitle = playlist.author?.name ?: "", thumbnail = playlist.thumbnail, circular = false, onClick = onClick)
}

@Composable
private fun CoverCard(title: String, subtitle: String, thumbnail: String?, circular: Boolean, onClick: () -> Unit) {
    Box(modifier = Modifier.size(168.dp).clip(if (circular) CircleShape else RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        ArtworkImage(url = thumbnail, contentDescription = title, modifier = Modifier.fillMaxSize(), cornerRadius = if (circular) 84 else 16)
        if (!circular) {
            Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))))
            Column(modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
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
