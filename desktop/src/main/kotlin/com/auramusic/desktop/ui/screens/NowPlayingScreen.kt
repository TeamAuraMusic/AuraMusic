package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
 * A centred cover card with the track details, pill actions and pill transport
 * controls. Opening [Lyrics] keeps the player on the left and puts the synced
 * lyrics panel on the right.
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
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            Color.Transparent,
                        )
                    )
                ),
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 16.dp),
        ) {
            // Top-left back button.
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.weight(1f))
                if (sleepRemaining > 0) {
                    AssistChip(
                        onClick = { showSleepMenu = true },
                        label = { Text(sleepLabel(sleepRemaining)) },
                        leadingIcon = {
                            Icon(Icons.Filled.Bedtime, null, modifier = Modifier.size(16.dp))
                        },
                        shape = CircleShape,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.Top,
            ) {
                // ── Player column ─────────────────────────────────────────────
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val artSize = if (showLyrics) 200.dp else 320.dp
                        Box(
                            modifier = Modifier
                                .size(artSize)
                                .shadow(
                                    elevation = 28.dp,
                                    shape = RoundedCornerShape(28.dp),
                                    clip = false,
                                ),
                        ) {
                            ArtworkImage(
                                url = song?.thumbnail,
                                contentDescription = song?.title,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 28,
                            )
                        }

                        Spacer(Modifier.height(24.dp))

                        // Title + artist on the left, pill actions on the right.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song?.title ?: if (state.isLoading) "Loading…" else "Nothing playing",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = song?.artists?.joinToString(", ") { it.name } ?: "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (song != null) {
                                val liked = song.id in likedIds
                                RoundAction(
                                    icon = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    description = if (liked) "Unlike" else "Like",
                                    active = liked,
                                    onClick = { appState.toggleLike(song) },
                                )
                            }
                            RoundAction(
                                icon = if (isDownloaded) Icons.Filled.DownloadDone else Icons.Filled.Download,
                                description = if (isDownloaded) "Downloaded" else "Download",
                                active = isDownloaded,
                                enabled = song != null && !isDownloaded && song.id !in downloading,
                                busy = song != null && song.id in downloading,
                                onClick = { song?.let { appState.downloadSong(it) } },
                            )
                            Box {
                                RoundAction(
                                    icon = Icons.Filled.PlaylistAdd,
                                    description = "Add to playlist",
                                    enabled = song != null && playlists.any { it.isLocal },
                                    onClick = { showPlaylistMenu = true },
                                )
                                DropdownMenu(
                                    expanded = showPlaylistMenu,
                                    onDismissRequest = { showPlaylistMenu = false },
                                ) {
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
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        // Seek bar with times at both ends.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                formatDuration(state.position),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Slider(
                                value = state.progress,
                                onValueChange = { progress -> appState.player.seekTo(progress * state.duration) },
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            )
                            Text(
                                formatDuration(state.duration),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        // Transport: round skip buttons and a big labelled pill.
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            FilledTonalIconButton(
                                onClick = { appState.player.skipPrevious() },
                                modifier = Modifier.size(50.dp),
                            ) {
                                Icon(Icons.Filled.SkipPrevious, "Previous", modifier = Modifier.size(24.dp))
                            }
                            Button(
                                onClick = { appState.player.togglePause() },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 30.dp),
                                modifier = Modifier.height(54.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                if (state.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = if (state.isPlaying) "Pause" else "Play",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                }
                            }
                            FilledTonalIconButton(
                                onClick = { appState.player.skipNext() },
                                modifier = Modifier.size(50.dp),
                            ) {
                                Icon(Icons.Filled.SkipNext, "Next", modifier = Modifier.size(24.dp))
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        // Bottom row: toggle pills on the left, volume on the right.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PillToggle(
                                    icon = Icons.Filled.Shuffle,
                                    description = "Shuffle",
                                    active = state.shuffleEnabled,
                                    onClick = { appState.player.toggleShuffle() },
                                )
                                PillToggle(
                                    icon = if (state.repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                    description = "Repeat",
                                    active = state.repeatMode != RepeatMode.OFF,
                                    onClick = { appState.player.cycleRepeat() },
                                )
                                PillToggle(
                                    icon = Icons.Filled.Radio,
                                    description = "Start radio",
                                    active = false,
                                    enabled = song != null && !radioLoading,
                                    busy = radioLoading,
                                    onClick = { song?.let { appState.startRadio(it) } },
                                )
                                PillToggle(
                                    icon = Icons.Filled.Bedtime,
                                    description = "Sleep timer",
                                    active = sleepRemaining > 0,
                                    onClick = { showSleepMenu = true },
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                                    modifier = Modifier.width(110.dp),
                                )
                                Icon(
                                    Icons.Filled.VolumeUp,
                                    "Volume up",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Labelled lyrics toggle and queue shortcut.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = showLyrics,
                                onClick = { showLyrics = !showLyrics },
                                label = { Text("Lyrics") },
                                shape = CircleShape,
                                leadingIcon = {
                                    Icon(Icons.Filled.Lyrics, null, modifier = Modifier.size(18.dp))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onClose()
                                    appState.openQueuePanel()
                                },
                                label = { Text("Queue") },
                                shape = CircleShape,
                                leadingIcon = {
                                    Icon(
                                        Icons.AutoMirrored.Filled.QueueMusic,
                                        null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                        }
                    }
                }

                // ── Lyrics column ────────────────────────────────────────────
                if (showLyrics) {
                    Surface(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(24.dp),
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

            // Menus shared by the header chip and the bottom pill.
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

@Composable
private fun RoundAction(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(40.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (active) MaterialTheme.colorScheme.primary
                             else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = if (active) MaterialTheme.colorScheme.onPrimary
                           else MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
        } else {
            Icon(icon, description, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PillToggle(
    icon: ImageVector,
    description: String,
    active: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(40.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (active) MaterialTheme.colorScheme.primary
                             else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = if (active) MaterialTheme.colorScheme.onPrimary
                           else MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        if (busy) {
            CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp)
        } else {
            Icon(icon, description, modifier = Modifier.size(20.dp))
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
