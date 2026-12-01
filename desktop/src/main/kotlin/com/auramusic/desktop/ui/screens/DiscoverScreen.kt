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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.domain.DiscoverSection
import com.auramusic.desktop.domain.DiscoverTab
import com.auramusic.desktop.domain.DiscoverView
import com.auramusic.desktop.domain.MoodTile
import com.auramusic.desktop.ui.components.ArtworkImage
import com.auramusic.desktop.ui.components.SongRow
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import com.auramusic.innertube.models.YTItem
import kotlinx.coroutines.launch

/**
 * Discover: the mobile app's Explore, Charts, Top 100, Moods & Genres,
 * New Releases, Mixes, Podcasts and History surfaces in one place.
 */
@Composable
fun DiscoverScreen(appState: AppState, modifier: Modifier = Modifier) {
    val tab      by appState.discoverTab.collectAsState()
    val view     by appState.discover.collectAsState()
    val settings by appState.settings.collectAsState()
    val playerState by appState.player.playerState.collectAsState()
    val playingId = playerState.currentItem?.song?.id

    LaunchedEffect(tab) { appState.selectDiscoverTab(tab) }

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val columnState = rememberLazyListState()

    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val step = with(density) { 120.dp.toPx() }
                when (event.key) {
                    Key.DirectionDown -> { scope.launch { columnState.animateScrollBy(step) }; true }
                    Key.DirectionUp   -> { scope.launch { columnState.animateScrollBy(-step) }; true }
                    else -> false
                }
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Discover", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            IconButton(
                onClick = { appState.selectDiscoverTab(tab, force = true) },
                enabled = !view.loading,
            ) {
                Icon(Icons.Filled.Refresh, "Refresh")
            }
        }

        PrimaryScrollableTabRow(selectedTabIndex = DiscoverTab.entries.indexOf(tab)) {
            DiscoverTab.entries.forEach { entry ->
                Tab(
                    selected = entry == tab,
                    onClick = { appState.selectDiscoverTab(entry) },
                    text = { Text(entry.label) },
                )
            }
        }

        when {
            view.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            view.error != null -> Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(view.error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { appState.selectDiscoverTab(tab, force = true) }) {
                    Text("Try again")
                }
                if (tab == DiscoverTab.TOP || tab == DiscoverTab.HISTORY) {
                    val signedIn = appState.isSignedIn
                    if (!signedIn) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Sign in from Settings to unlock this tab.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            else -> LazyColumn(
                state = columnState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                when (tab) {
                    DiscoverTab.MOODS -> item(key = "moods") {
                        MoodGrid(
                            moods = view.moods,
                            onOpen = { appState.openMood(it) },
                        )
                    }

                    DiscoverTab.NEW_RELEASES -> item(key = "new-releases") {
                        AlbumGrid(
                            albums = view.albums,
                            onOpen = { appState.openAlbum(it) },
                        )
                    }

                    DiscoverTab.TOP -> item(key = "top") {
                        CountryChips(
                            selected = settings.chartsCountry,
                            onSelect = { appState.setChartsCountry(it) },
                        )
                        TopChartList(
                            items = view.top,
                            playingId = playingId,
                            likedIds = emptySet(),
                            onPlay = { index ->
                                val song = view.top.getOrNull(index) as? SongItem
                                if (song != null) {
                                    val songs = view.top.filterIsInstance<SongItem>()
                                    val start = songs.indexOfFirst { it.id == song.id }
                                    appState.playAll(songs, start.coerceAtLeast(0))
                                }
                            },
                        )
                    }

                    else -> itemsIndexed(
                        view.sections,
                        key = { index, section -> "${tab.name}-$index-${section.title}" },
                    ) { _, section ->
                        DiscoverSectionRow(
                            section = section,
                            playingId = playingId,
                            onPlaySongs = { songs, index -> appState.playAll(songs, index) },
                            onOpenItem = { appState.openItem(it) },
                        )
                    }
                }
                if (view.isEmpty && !view.loading) {
                    item(key = "empty") {
                        Text(
                            "Nothing here yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                        )
                    }
                }
            }
        }
    }
}

// ── Rows and grids ────────────────────────────────────────────────────────────

@Composable
private fun DiscoverSectionRow(
    section: DiscoverSection,
    playingId: String?,
    onPlaySongs: (List<SongItem>, Int) -> Unit,
    onOpenItem: (YTItem) -> Unit,
) {
    Column(modifier = Modifier.padding(bottom = 12.dp)) {
        Text(
            section.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
        )
        val songs = section.items.filterIsInstance<SongItem>()
        if (songs.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                    DiscoverSongCard(
                        song = song,
                        isPlaying = song.id == playingId,
                        onClick = { onPlaySongs(songs, index) },
                    )
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(section.items, key = { "${it.id}-${it.title}" }) { item ->
                    when (item) {
                        is AlbumItem    -> DiscoverAlbumCard(item)    { onOpenItem(item) }
                        is ArtistItem   -> DiscoverArtistCard(item)   { onOpenItem(item) }
                        is PlaylistItem -> DiscoverPlaylistCard(item) { onOpenItem(item) }
                        else -> {}
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverSongCard(song: SongItem, isPlaying: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(132.dp).clip(MaterialTheme.shapes.medium).clickable(onClick = onClick),
    ) {
        ArtworkImage(
            url = song.thumbnail,
            contentDescription = song.title,
            modifier = Modifier.size(132.dp),
            cornerRadius = 10,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            song.title,
            style = MaterialTheme.typography.bodySmall,
            color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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
private fun DiscoverAlbumCard(album: AlbumItem, onClick: () -> Unit) {
    Column(modifier = Modifier.width(140.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Card(onClick = onClick, modifier = Modifier.size(140.dp)) {
            ArtworkImage(album.thumbnail, album.title, Modifier.fillMaxSize(), cornerRadius = 8)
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

@Composable
private fun DiscoverArtistCard(artist: ArtistItem, onClick: () -> Unit) {
    Column(modifier = Modifier.width(120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Card(onClick = onClick, modifier = Modifier.size(120.dp), shape = CircleShape) {
            ArtworkImage(artist.thumbnail, artist.title, Modifier.fillMaxSize(), cornerRadius = 60)
        }
        Spacer(Modifier.height(6.dp))
        Text(artist.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Artist", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DiscoverPlaylistCard(playlist: PlaylistItem, onClick: () -> Unit) {
    Column(modifier = Modifier.width(140.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Card(onClick = onClick, modifier = Modifier.size(140.dp)) {
            ArtworkImage(playlist.thumbnail, playlist.title, Modifier.fillMaxSize(), cornerRadius = 8)
        }
        Spacer(Modifier.height(6.dp))
        Text(playlist.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            playlist.author?.name ?: "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MoodGrid(moods: List<MoodTile>, onOpen: (MoodTile) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
        moods.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { mood ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable { onOpen(mood) }
                            .padding(12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            mood.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AlbumGrid(albums: List<AlbumItem>, onOpen: (AlbumItem) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
        albums.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { album ->
                    DiscoverAlbumCard(album) { onOpen(album) }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private val CHART_COUNTRIES = listOf(
    "US" to "United States",
    "GB" to "United Kingdom",
    "CA" to "Canada",
    "AU" to "Australia",
    "DE" to "Germany",
    "FR" to "France",
    "ES" to "Spain",
    "IT" to "Italy",
    "BR" to "Brazil",
    "MX" to "Mexico",
    "IN" to "India",
    "NG" to "Nigeria",
    "JP" to "Japan",
    "KR" to "South Korea",
)

@Composable
private fun CountryChips(selected: String, onSelect: (String) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(CHART_COUNTRIES, key = { it.first }) { (code, name) ->
            FilterChip(
                selected = code == selected,
                onClick = { onSelect(code) },
                label = { Text(name) },
            )
        }
    }
}

@Composable
private fun TopChartList(
    items: List<YTItem>,
    playingId: String?,
    likedIds: Set<String>,
    onPlay: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        items.forEachIndexed { index, item ->
            when (item) {
                is SongItem -> SongRow(
                    song = item,
                    isPlaying = item.id == playingId,
                    isLiked = item.id in likedIds,
                    index = index,
                    onPlay = { onPlay(index) },
                )
                is AlbumItem -> Text(
                    "${index + 1}. ${item.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
                is ArtistItem -> Text(
                    "${index + 1}. ${item.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
                is PlaylistItem -> Text(
                    "${index + 1}. ${item.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
                else -> Unit
            }
        }
    }
}
