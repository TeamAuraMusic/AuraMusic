package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.data.LyricLine
import com.auramusic.desktop.data.LyricsRepository
import com.auramusic.desktop.domain.RepeatMode
import com.auramusic.desktop.ui.components.ArtworkImage
import com.auramusic.desktop.ui.components.formatDuration
import kotlinx.coroutines.launch

/**
 * Full-screen player.
 *
 * Without lyrics it is a centred player card. Opening [Lyrics] keeps the player on
 * the left and puts the synced lyrics panel on the right, so the current line and
 * the controls stay visible at the same time.
 */
@Composable
fun NowPlayingScreen(
    appState: AppState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state       by appState.player.playerState.collectAsState()
    val likedIds    by appState.likedSongIds.collectAsState()
    val playlists   by appState.playlists.collectAsState()
    val radioLoading by appState.radioLoading.collectAsState()
    val sleepRemaining by appState.player.sleepRemainingMs.collectAsState()
    val downloads   by appState.downloads.downloads.collectAsState()
    val downloading by appState.downloads.downloading.collectAsState()
    val song        = state.currentItem?.song
    val isDownloaded = song != null && downloads.any { it.song.id == song.id }

    var showLyrics by remember { mutableStateOf(false) }
    var showSleepMenu by remember { mutableStateOf(false) }
    var showPlaylistMenu by remember { mutableStateOf(false) }
    var lyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var lyricsLoading by remember { mutableStateOf(false) }

    // Fetch synced lyrics when the lyrics view opens or the track changes.
    LaunchedEffect(showLyrics, song?.id) {
        if (!showLyrics || song == null) return@LaunchedEffect
        lyricsLoading = true
        lyrics = LyricsRepository.fetch(
            videoId = song.id,
            title = song.title,
            artist = song.artists.joinToString(", ") { it.name },
            durationSeconds = song.duration ?: 0,
            album = song.album?.name,
        ).orEmpty()
        lyricsLoading = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Opaque base first: the gradient above is partly transparent and the
            // screen below the overlay must not show through it.
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            androidx.compose.ui.graphics.Color.Transparent,
                        )
                    )
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 16.dp),
        ) {
            // ── Top bar ───────────────────────────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.KeyboardArrowDown, "Close", modifier = Modifier.size(28.dp))
                }
                Text(
                    "Now Playing",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (sleepRemaining > 0) {
                    AssistChip(
                        onClick = { showSleepMenu = true },
                        label = { Text(listOfNotNull(sleepLabel(sleepRemaining)).joinToString("")) },
                        leadingIcon = {
                            Icon(Icons.Filled.Bedtime, null, modifier = Modifier.size(16.dp))
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                }
                IconButton(onClick = { showSleepMenu = true }) {
                    Icon(Icons.Filled.Bedtime, "Sleep timer", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { song?.let { appState.startRadio(it) } },
                    enabled = song != null && !radioLoading,
                ) {
                    if (radioLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Radio, "Start radio", modifier = Modifier.size(20.dp))
                    }
                }
                IconButton(
                    onClick = { showPlaylistMenu = true },
                    enabled = song != null && playlists.any { it.isLocal },
                ) {
                    Icon(Icons.Filled.PlaylistAdd, "Add to playlist", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { song?.let { appState.downloadSong(it) } },
                    enabled = song != null && !isDownloaded && song.id !in downloading,
                ) {
                    if (song != null && song.id in downloading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            if (isDownloaded) Icons.Filled.DownloadDone else Icons.Filled.Download,
                            if (isDownloaded) "Downloaded" else "Download",
                            modifier = Modifier.size(20.dp),
                            tint = if (isDownloaded) MaterialTheme.colorScheme.primary
                                   else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = {
                    // The queue panel lives in the main scaffold; collapse the
                    // full-screen overlay so it is visible.
                    onClose()
                    appState.openQueuePanel()
                }) {
                    Icon(
                        Icons.AutoMirrored.Filled.QueueMusic,
                        "Queue",
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(expanded = showSleepMenu, onDismissRequest = { showSleepMenu = false }) {
                    listOf(0, 15, 30, 45, 60, 90).forEach { minutes ->
                        DropdownMenuItem(
                            text = { Text(if (minutes == 0) "Off" else "$minutes minutes") },
                            onClick = {
                                appState.player.setSleepTimer(minutes)
                                showSleepMenu = false
                            },
                        )
                    }
                }
                DropdownMenu(expanded = showPlaylistMenu, onDismissRequest = { showPlaylistMenu = false }) {
                    val current = song
                    if (current == null || playlists.none { it.isLocal }) {
                        DropdownMenuItem(
                            text = { Text("Create a playlist in Library first") },
                            onClick = { showPlaylistMenu = false },
                        )
                    } else {
                        playlists.filter { it.isLocal }.forEach { playlist ->
                            DropdownMenuItem(
                                text = { Text(playlist.title) },
                                onClick = {
                                    appState.addToPlaylist(playlist.id, current)
                                    showPlaylistMenu = false
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                // Prominent, labelled lyrics toggle.
                FilterChip(
                    selected = showLyrics,
                    onClick = { showLyrics = !showLyrics },
                    label = { Text("Lyrics") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Lyrics,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.Top,
            ) {
                // ── Player column ─────────────────────────────────────────────
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ArtworkImage(
                            url = song?.thumbnail,
                            contentDescription = song?.title,
                            modifier = Modifier
                                .size(if (showLyrics) 220.dp else 280.dp)
                                .clip(RoundedCornerShape(18.dp)),
                            cornerRadius = 18,
                        )

                        Spacer(Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song?.title ?: if (state.isLoading) "Loading…" else "Nothing playing",
                                    style = MaterialTheme.typography.headlineSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = song?.artists?.joinToString(", ") { it.name } ?: "",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (song != null) {
                                val liked = song.id in likedIds
                                IconButton(onClick = { appState.toggleLike(song) }) {
                                    Icon(
                                        imageVector = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = if (liked) "Unlike" else "Like",
                                        tint = if (liked) MaterialTheme.colorScheme.primary
                                               else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Seek bar
                        Slider(
                            value = state.progress,
                            onValueChange = { progress -> appState.player.seekTo(progress * state.duration) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                formatDuration(state.position),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                formatDuration(state.duration),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        // Transport controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { appState.player.toggleShuffle() }) {
                                Icon(
                                    Icons.Filled.Shuffle,
                                    "Shuffle",
                                    tint = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary
                                           else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                            }

                            IconButton(onClick = { appState.player.skipPrevious() }, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Filled.SkipPrevious, "Previous", modifier = Modifier.size(30.dp))
                            }

                            FilledIconButton(onClick = { appState.player.togglePause() }, modifier = Modifier.size(60.dp)) {
                                if (state.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(26.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }

                            IconButton(onClick = { appState.player.skipNext() }, modifier = Modifier.size(44.dp)) {
                                Icon(Icons.Filled.SkipNext, "Next", modifier = Modifier.size(30.dp))
                            }

                            IconButton(onClick = { appState.player.cycleRepeat() }) {
                                val (icon, tint) = when (state.repeatMode) {
                                    RepeatMode.OFF -> Icons.Filled.Repeat to MaterialTheme.colorScheme.onSurfaceVariant
                                    RepeatMode.ALL -> Icons.Filled.Repeat to MaterialTheme.colorScheme.primary
                                    RepeatMode.ONE -> Icons.Filled.RepeatOne to MaterialTheme.colorScheme.primary
                                }
                                Icon(icon, "Repeat", tint = tint, modifier = Modifier.size(22.dp))
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Volume
                        Row(
                            modifier = Modifier.fillMaxWidth(0.85f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Filled.VolumeDown,
                                "Volume",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Slider(
                                value = state.volume / 100f,
                                onValueChange = { appState.player.setVolume((it * 100).toInt()) },
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                Icons.Filled.VolumeUp,
                                "Volume up",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // ── Lyrics column ────────────────────────────────────────────
                if (showLyrics) {
                    Surface(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    ) {
                        LyricsPanel(
                            songTitle = song?.title ?: "",
                            songArtists = song?.artists?.joinToString(", ") { it.name } ?: "",
                            lyrics = lyrics,
                            loading = lyricsLoading,
                            positionMs = (state.position * 1000).toLong(),
                        )
                    }
                }
            }

            // Error
            state.error?.let { err ->
                Spacer(Modifier.height(8.dp))
                Text(
                    err,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun sleepLabel(remainingMs: Long): String {
    val totalMinutes = ((remainingMs + 59_999) / 60_000).toInt()
    val minutes = totalMinutes % 60
    val hours = totalMinutes / 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}

@Composable
private fun LyricsPanel(
    songTitle: String,
    songArtists: String,
    lyrics: List<LyricLine>,
    loading: Boolean,
    positionMs: Long,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Lyrics",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = songTitle,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = songArtists,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))

        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 2.dp)
            }
            lyrics.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No lyrics found for this track.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            else -> {
                val listState = rememberLazyListState()
                val activeIndex = lyrics.indexOfLast { it.timeMs <= positionMs }.coerceAtLeast(0)
                val scope = rememberCoroutineScope()

                // Keep the active line a couple of rows below the top edge.
                LaunchedEffect(activeIndex) {
                    if (lyrics.isNotEmpty()) {
                        scope.launch {
                            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    itemsIndexed(lyrics) { index, line ->
                        val isActive = index == activeIndex
                        Text(
                            text = line.text.ifBlank { "♪" },
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            ),
                            color = if (isActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp, horizontal = 8.dp),
                        )
                    }
                }
            }
        }
    }
}
