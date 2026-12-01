package com.auramusic.desktop.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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

@Composable
fun NowPlayingScreen(
    appState: AppState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state       by appState.player.playerState.collectAsState()
    val likedIds    by appState.likedSongIds.collectAsState()
    val song        = state.currentItem?.song

    var showLyrics by remember { mutableStateOf(false) }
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
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        MaterialTheme.colorScheme.background,
                    )
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.KeyboardArrowDown, "Close", modifier = Modifier.size(28.dp))
                }
                Text(
                    "Now Playing",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Lyrics toggle
                IconButton(onClick = { showLyrics = !showLyrics }) {
                    Icon(
                        Icons.Filled.Lyrics,
                        contentDescription = "Toggle lyrics",
                        tint = if (showLyrics) MaterialTheme.colorScheme.primary
                               else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            if (showLyrics) {
                // Lyrics panel
                LyricsPanel(
                    songTitle = song?.title ?: "",
                    songArtists = song?.artists?.joinToString(", ") { it.name } ?: "",
                    lyrics = lyrics,
                    loading = lyricsLoading,
                    positionMs = (state.position * 1000).toLong(),
                )
            } else {
                // Large artwork
                ArtworkImage(
                    url = song?.thumbnail,
                    contentDescription = song?.title,
                    modifier = Modifier
                        .size(260.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    cornerRadius = 16,
                )

                Spacer(Modifier.height(24.dp))

                // Title + artist + like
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
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                // Seek bar
                Column(modifier = Modifier.fillMaxWidth()) {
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
                }

                Spacer(Modifier.height(16.dp))

                // Transport controls row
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
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    IconButton(onClick = { appState.player.skipPrevious() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.SkipPrevious, "Previous", modifier = Modifier.size(32.dp))
                    }

                    FilledIconButton(onClick = { appState.player.togglePause() }, modifier = Modifier.size(64.dp)) {
                        if (state.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }

                    IconButton(onClick = { appState.player.skipNext() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.SkipNext, "Next", modifier = Modifier.size(32.dp))
                    }

                    IconButton(onClick = { appState.player.cycleRepeat() }) {
                        val (icon, tint) = when (state.repeatMode) {
                            RepeatMode.OFF -> Icons.Filled.Repeat to MaterialTheme.colorScheme.onSurfaceVariant
                            RepeatMode.ALL -> Icons.Filled.Repeat to MaterialTheme.colorScheme.primary
                            RepeatMode.ONE -> Icons.Filled.RepeatOne to MaterialTheme.colorScheme.primary
                        }
                        Icon(icon, "Repeat", tint = tint, modifier = Modifier.size(24.dp))
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Volume slider - separate row, no collision
                Row(
                    modifier = Modifier.fillMaxWidth(0.7f),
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

            // Error
            state.error?.let { err ->
                Spacer(Modifier.height(8.dp))
                Text(err, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center)
            }
        }
    }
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
            .fillMaxWidth()
            .height(380.dp)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = songTitle,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = songArtists,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))

        when {
            loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 2.dp)
            }
            lyrics.isEmpty() -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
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

                // Keep the active line centered as playback advances.
                LaunchedEffect(activeIndex) {
                    if (lyrics.isNotEmpty()) {
                        scope.launch { listState.animateScrollToItem(activeIndex) }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(vertical = 16.dp),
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