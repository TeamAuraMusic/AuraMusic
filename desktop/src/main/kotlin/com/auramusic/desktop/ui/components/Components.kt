package com.auramusic.desktop.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.domain.PlayerState
import com.auramusic.desktop.domain.RepeatMode
import com.auramusic.desktop.navigation.Screen
import com.auramusic.desktop.navigation.SidebarDestinations
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import com.auramusic.innertube.models.YTItem

// ── Artwork placeholder ───────────────────────────────────────────────────────

/**
 * Displays album/song artwork loaded from a URL using Coil 3 AsyncImage.
 * Falls back to a gradient box with a music-note icon when URL is missing or load fails.
 */
@Composable
fun ArtworkImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Int = 8,
) {
    val shape = RoundedCornerShape(cornerRadius.dp)
    if (url.isNullOrBlank()) {
        // No URL: show gradient placeholder with music-note icon
        Box(
            modifier = modifier
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.surfaceVariant,
                        )
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(32.dp),
            )
        }
    } else {
        // Upgrade to a higher-quality URL when possible (maxresdefault for YouTube thumbnails).
        val highQualityUrl = url.replace("hqdefault.jpg", "maxresdefault.jpg")
            .replace("mqdefault.jpg", "maxresdefault.jpg")
            .replace("sddefault.jpg", "maxresdefault.jpg")
            .replace("default.jpg", "maxresdefault.jpg")
        // Use Coil 3 AsyncImage for actual loading
        coil3.compose.AsyncImage(
            model = highQualityUrl,
            contentDescription = contentDescription,
            modifier = modifier.clip(shape),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
    }
}

// ── Song row ──────────────────────────────────────────────────────────────────

@Composable
fun SongRow(
    song: SongItem,
    isPlaying: Boolean = false,
    isLiked: Boolean = false,
    index: Int? = null,
    onPlay: () -> Unit,
    onLike: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onStartRadio: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val bgColor by animateColorAsState(
        targetValue = if (hovered) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                      else Color.Transparent,
        animationSpec = tween(150),
        label = "songRowBg",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bgColor, RoundedCornerShape(8.dp))
            .hoverable(interactionSource)
            .clickable(onClick = onPlay)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Track number or equalizer icon
        Box(modifier = Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            if (isPlaying) {
                Icon(
                    Icons.Filled.Equalizer,
                    contentDescription = "Playing",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            } else if (index != null) {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Artwork
        ArtworkImage(
            url = song.thumbnail,
            contentDescription = song.title,
            modifier = Modifier.size(44.dp),
            cornerRadius = 6,
        )

        // Title + artist
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isPlaying) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artists.joinToString(", ") { it.name },
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Duration
        song.duration?.let { secs ->
            Text(
                text = formatDuration(secs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Action buttons — visible on hover
        if (hovered || isLiked) {
            if (onLike != null) {
                IconButton(onClick = onLike, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isLiked) "Unlike" else "Like",
                        tint = if (isLiked) MaterialTheme.colorScheme.primary
                               else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (onAddToQueue != null && hovered) {
                IconButton(onClick = onAddToQueue, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Filled.AddCircleOutline,
                        contentDescription = "Add to queue",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (onStartRadio != null && hovered) {
                IconButton(onClick = onStartRadio, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Filled.Radio,
                        contentDescription = "Start radio",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (onRemove != null && hovered) {
                IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Filled.RemoveCircleOutline,
                        contentDescription = "Remove",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

// ── Generic YTItem row (for mixed search results) ─────────────────────────────

@Composable
fun YTItemRow(
    item: YTItem,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (item) {
        is SongItem -> SongRow(song = item, onPlay = onPlay, modifier = modifier)
        is AlbumItem -> GenericItemRow(
            title = item.title,
            subtitle = item.artists?.joinToString(", ") { it.name } ?: "Album",
            thumbnailUrl = item.thumbnail,
            tag = "Album",
            onClick = onPlay,
            modifier = modifier,
        )
        is ArtistItem -> GenericItemRow(
            title = item.title,
            subtitle = "Artist",
            thumbnailUrl = item.thumbnail,
            tag = "Artist",
            onClick = onPlay,
            modifier = modifier,
            circular = true,
        )
        is PlaylistItem -> GenericItemRow(
            title = item.title,
            subtitle = item.author?.name ?: "Playlist",
            thumbnailUrl = item.thumbnail,
            tag = "Playlist",
            onClick = onPlay,
            modifier = modifier,
        )
        else -> GenericItemRow(
            title = item.title,
            subtitle = "",
            thumbnailUrl = item.thumbnail,
            tag = "",
            onClick = onPlay,
            modifier = modifier,
        )
    }
}

@Composable
private fun GenericItemRow(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ArtworkImage(
            url = thumbnailUrl,
            contentDescription = title,
            modifier = Modifier.size(44.dp),
            cornerRadius = if (circular) 22 else 6,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (tag.isNotEmpty()) {
            SuggestionChip(
                onClick = {},
                label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
            )
        }
    }
}

// ── Mini-player bar ───────────────────────────────────────────────────────────

@Composable
fun MiniPlayerBar(
    state: PlayerState,
    onTogglePause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onToggleQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.hasTrack && !state.isLoading) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        tonalElevation = 8.dp,
        shadowElevation = 8.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Seek bar
            Slider(
                value = state.progress,
                onValueChange = onSeek,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .padding(horizontal = 0.dp),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Artwork + title
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenNowPlaying),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ArtworkImage(
                        url = state.currentItem?.song?.thumbnail,
                        contentDescription = state.currentItem?.song?.title,
                        modifier = Modifier.size(40.dp),
                        cornerRadius = 6,
                    )
                    Column {
                        Text(
                            text = state.currentItem?.song?.title ?: if (state.isLoading) "Loading…" else "",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = state.currentItem?.song?.artists?.joinToString(", ") { it.name } ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Transport controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onSkipPrevious) {
                        Icon(Icons.Filled.SkipPrevious, "Previous", modifier = Modifier.size(24.dp))
                    }
                    FilledIconButton(
                        onClick = onTogglePause,
                        modifier = Modifier.size(40.dp),
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    IconButton(onClick = onSkipNext) {
                        Icon(Icons.Filled.SkipNext, "Next", modifier = Modifier.size(24.dp))
                    }
                }

                // Time + queue button
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${formatDuration(state.position.toInt())} / ${formatDuration(state.duration.toInt())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = onToggleQueue) {
                        Icon(
                            Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = "Queue",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Surface playback failures instead of a silent 0:00.
            state.error?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
                )
            }
        }
    }
}

// ── Sidebar navigation ────────────────────────────────────────────────────────

@Composable
fun SidebarNav(
    current: Screen,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Auto-collapse into an icon rail and expand when the pointer hovers over it.
    val interaction = remember { MutableInteractionSource() }
    val expanded by interaction.collectIsHoveredAsState()
    val sidebarWidth by animateDpAsState(
        targetValue = if (expanded) 228.dp else 64.dp,
        animationSpec = tween(220),
        label = "sidebarWidth",
    )

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(sidebarWidth)
            .hoverable(interaction),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (expanded) 14.dp else 10.dp, vertical = 18.dp),
        ) {
            // ── Brand lockup ──────────────────────────────────────────────
            Row(
                modifier = Modifier.padding(horizontal = if (expanded) 6.dp else 0.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.tertiary,
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource("aura_icon_256.png"),
                        contentDescription = "AuraMusic",
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (expanded) {
                    Spacer(Modifier.width(11.dp))
                    Text(
                        text = "AuraMusic",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.height(26.dp))

            // ── Destinations ─────────────────────────────────────────────
            SidebarDestinations.forEach { screen ->
                SidebarItem(
                    screen     = screen,
                    selected   = current == screen,
                    showLabel  = expanded,
                    onClick    = { onNavigate(screen) },
                )
                Spacer(Modifier.height(2.dp))
            }

            Spacer(Modifier.weight(1f))

            if (expanded) {
                Text(
                    text = "v1.0 · Desktop",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SidebarItem(
    screen: Screen,
    selected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            hovered  -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
            else     -> Color.Transparent
        },
        animationSpec = tween(150),
        label = "sidebarItemBg",
    )
    val contentColor = if (selected) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = screenIcon(screen, selected),
            contentDescription = screen.label,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
        if (showLabel) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = screen.label,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                maxLines = 1,
            )
        }
    }
}

private fun screenIcon(screen: Screen, selected: Boolean): ImageVector = when (screen) {
    is Screen.Home     -> if (selected) Icons.Filled.Home     else Icons.Outlined.Home
    is Screen.Search   -> if (selected) Icons.Filled.Search   else Icons.Outlined.Search
    is Screen.Discover -> if (selected) Icons.Filled.Explore  else Icons.Outlined.Explore
    is Screen.Library  -> if (selected) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic
    is Screen.History  -> if (selected) Icons.Filled.History else Icons.Outlined.History
    is Screen.Stats    -> if (selected) Icons.Filled.BarChart else Icons.Outlined.BarChart
    is Screen.Settings -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    else               -> Icons.Filled.Circle
}

// ── Helpers ───────────────────────────────────────────────────────────────────

fun formatDuration(seconds: Int): String {
    if (seconds <= 0) return "0:00"
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

fun formatDuration(seconds: Double): String = formatDuration(seconds.toInt())
