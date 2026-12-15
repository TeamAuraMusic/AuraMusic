package com.auramusic.desktop.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

// ── Liquid glass composition local ─────────────────────────────────────────────

val LocalLiquidGlass = compositionLocalOf { false }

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
    val liquidGlass = LocalLiquidGlass.current
    val bgColor by animateColorAsState(
        targetValue = when {
            isPlaying -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            hovered -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(150),
        label = "songRowBg",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor, RoundedCornerShape(16.dp))
            .then(
                if (liquidGlass) {
                    Modifier.background(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.06f),
                                Color.Transparent,
                            )
                        ),
                        RoundedCornerShape(16.dp),
                    )
                } else {
                    Modifier
                }
            )
            .hoverable(interactionSource)
            .clickable(onClick = onPlay)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(16.dp))
            .then(
                if (LocalLiquidGlass.current) {
                    Modifier.background(
                        Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.06f),
                                Color.Transparent,
                            )
                        ),
                        RoundedCornerShape(16.dp),
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
    isLiked: Boolean = false,
    onToggleLike: () -> Unit = {},
    onTogglePause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onToggleQueue: () -> Unit,
    onShuffle: () -> Unit = {},
    onRepeat: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!state.hasTrack && !state.isLoading) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            // Thin full-width seek bar with the times at both ends.
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = formatDuration(state.position),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = state.progress,
                    onValueChange = onSeek,
                    modifier = Modifier.weight(1f).height(18.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                )
                Text(
                    text = formatDuration(state.duration),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Artwork + title + like
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenNowPlaying)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ArtworkImage(
                        url = state.currentItem?.song?.thumbnail,
                        contentDescription = state.currentItem?.song?.title,
                        modifier = Modifier.size(52.dp),
                        cornerRadius = 12,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.currentItem?.song?.title ?: if (state.isLoading) "Loading…" else "",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = state.currentItem?.song?.artists?.joinToString(", ") { it.name } ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (state.hasTrack) {
                    FilledTonalIconButton(
                        onClick = onToggleLike,
                        modifier = Modifier.size(36.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (isLiked) MaterialTheme.colorScheme.primary
                                             else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isLiked) MaterialTheme.colorScheme.onPrimary
                                           else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike" else "Like",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Transport controls: round skip buttons and a labelled pill.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(onClick = onSkipPrevious, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Filled.SkipPrevious, "Previous", modifier = Modifier.size(22.dp))
                    }
                    Button(
                        onClick = onTogglePause,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 22.dp),
                        modifier = Modifier.height(46.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.isPlaying) "Pause" else "Play",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    FilledTonalIconButton(onClick = onSkipNext, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Filled.SkipNext, "Next", modifier = Modifier.size(22.dp))
                    }
                }

                // Right side toggles.
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(
                        onClick = onShuffle,
                        modifier = Modifier.size(36.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (state.shuffleEnabled) MaterialTheme.colorScheme.primary
                                             else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (state.shuffleEnabled) MaterialTheme.colorScheme.onPrimary
                                           else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Icon(Icons.Filled.Shuffle, "Shuffle", modifier = Modifier.size(18.dp))
                    }
                    FilledTonalIconButton(
                        onClick = onRepeat,
                        modifier = Modifier.size(36.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (state.repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary
                                             else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (state.repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.onPrimary
                                           else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Icon(
                            imageVector = if (state.repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            contentDescription = "Repeat",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onToggleQueue,
                        modifier = Modifier.size(36.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = "Queue",
                            modifier = Modifier.size(18.dp),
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

// ── Top bar ───────────────────────────────────────────────────────────────────

@Composable
fun DesktopTopBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onRefreshHome: () -> Unit,
    refreshing: Boolean,
    onOpenSettings: () -> Unit,
    accountName: String?,
    searchFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(66.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (canGoBack) {
                FilledTonalIconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", modifier = Modifier.size(20.dp))
                }
            }
        }

        // Centred pill search field.
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier.widthIn(min = 240.dp, max = 440.dp).fillMaxWidth(0.46f).height(42.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(searchFocusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyUp && event.key == Key.Enter) {
                                onSearchSubmit()
                                true
                            } else {
                                false
                            }
                        },
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search songs, albums, artists…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = "Ctrl K",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(onClick = onRefreshHome, modifier = Modifier.size(38.dp)) {
                if (refreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, "Refresh home", modifier = Modifier.size(20.dp))
                }
            }
            Surface(
                onClick = onOpenSettings,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val initials = accountName
                        ?.trim()
                        ?.firstOrNull()
                        ?.uppercaseChar()
                        ?.toString()
                    if (initials.isNullOrBlank()) {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    } else {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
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
    Surface(
        modifier = modifier.fillMaxHeight().width(88.dp),
        color = Color.Transparent,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Brand mark
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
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
                    modifier = Modifier.size(24.dp),
                )
            }

            Spacer(Modifier.height(22.dp))

            // Compact rail: icon above a small label.
            SidebarDestinations.forEach { screen ->
                SidebarItem(
                    screen   = screen,
                    selected = current == screen,
                    onClick  = { onNavigate(screen) },
                )
                Spacer(Modifier.height(4.dp))
            }

            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun SidebarItem(
    screen: Screen,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pillColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            hovered  -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            else     -> Color.Transparent
        },
        animationSpec = tween(150),
        label = "sidebarItemBg",
    )
    val contentColor = if (selected) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .hoverable(interaction)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(34.dp)
                .clip(CircleShape)
                .background(pillColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = screenIcon(screen, selected),
                contentDescription = screen.label,
                tint = contentColor,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = screen.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.5.sp,
            ),
            color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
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
