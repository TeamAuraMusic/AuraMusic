package com.auramusic.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.auramusic.desktop.AppState
import com.auramusic.desktop.data.toSongItem
import com.auramusic.desktop.ui.components.ArtworkImage

/**
 * "AuraMusic Wrapped" — a summary of the local listening history: total plays,
 * top songs, artists and albums, derived the same data mobile uses.
 */
@Composable
fun WrappedScreen(appState: AppState, modifier: Modifier = Modifier) {
    val entries = appState.history.all()
    val totalPlays = entries.sumOf { it.plays }
    val totalSongs = entries.size

    val topSongs = entries.sortedByDescending { it.plays }.take(5)
    val topArtists = entries
        .flatMap { e -> e.song.artists.map { it.name to e.plays } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, plays) -> plays.sum() }
        .entries.sortedByDescending { it.value }
        .take(5)
    val topAlbums = entries
        .filter { it.song.albumName != null }
        .groupBy { it.song.albumName!! }
        .mapValues { (_, list) -> list.sumOf { it.plays } }
        .entries.sortedByDescending { it.value }
        .take(5)

    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { appState.nav.back() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
            }
            Spacer(Modifier.width(8.dp))
            Text("Wrapped", style = MaterialTheme.typography.headlineMedium)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Hero
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.tertiary,
                                )
                            )
                        )
                        .padding(28.dp),
                ) {
                    Column {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Your AuraMusic Wrapped",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                            WrappedStat("$totalPlays", "plays", MaterialTheme.colorScheme.onPrimary)
                            WrappedStat("$totalSongs", "songs", MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "Listen to some music to build your Wrapped.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (topSongs.isNotEmpty()) {
                item { WrappedHeader("Top songs", Icons.Filled.EmojiEvents) }
                itemsIndexed(topSongs) { idx, entry ->
                    val song = entry.song.toSongItem()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${idx + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.width(28.dp),
                        )
                        ArtworkImage(
                            url = song.thumbnail,
                            contentDescription = song.title,
                            modifier = Modifier.size(48.dp),
                            cornerRadius = 8,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                song.title,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                song.artists.joinToString(", ") { it.name },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            "${entry.plays} plays",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (topArtists.isNotEmpty()) {
                item { WrappedHeader("Top artists", null) }
                itemsIndexed(topArtists.toList()) { idx, (name, plays) ->
                    RankedRow(index = idx, title = name, subtitle = "$plays plays")
                }
            }

            if (topAlbums.isNotEmpty()) {
                item { WrappedHeader("Top albums", null) }
                itemsIndexed(topAlbums.toList()) { idx, (name, plays) ->
                    RankedRow(index = idx, title = name, subtitle = "$plays plays")
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun WrappedStat(value: String, label: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
        Text(label, style = MaterialTheme.typography.bodySmall, color = color.copy(alpha = 0.8f))
    }
}

@Composable
private fun WrappedHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun RankedRow(index: Int, title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${index + 1}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(28.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}