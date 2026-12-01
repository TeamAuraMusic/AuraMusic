package com.auramusic.desktop.domain

import com.auramusic.desktop.ui.theme.AppTheme
import com.auramusic.innertube.models.SongItem
import java.util.UUID

// ── Queue ─────────────────────────────────────────────────────────────────────

/**
 * A single entry in the playback queue.
 * [queueId] is a unique ID so the same song can appear multiple times
 * without key collisions in list rendering.
 */
data class QueueItem(
    val queueId: String = UUID.randomUUID().toString(),
    val song: SongItem,
)

// ── Player state ──────────────────────────────────────────────────────────────

enum class RepeatMode { OFF, ONE, ALL }

data class PlayerState(
    val currentItem: QueueItem?   = null,
    val isPlaying: Boolean        = false,
    val position: Double          = 0.0,  // seconds
    val duration: Double          = 0.0,  // seconds
    val volume: Int               = 100,  // 0–100
    val shuffleEnabled: Boolean   = false,
    val repeatMode: RepeatMode    = RepeatMode.OFF,
    val isLoading: Boolean        = false,
    val error: String?            = null,
) {
    val progress: Float
        get() = if (duration > 0.0) (position / duration).toFloat().coerceIn(0f, 1f) else 0f

    val hasTrack: Boolean get() = currentItem != null
}

// ── Home recommendations ──────────────────────────────────────────────────────

/** "Similar to <artist>" row derived from the most recently played track. */
data class SimilarTo(
    val title: String,
    val songs: List<SongItem>,
)

// ── Search ────────────────────────────────────────────────────────────────────

enum class SearchFilter(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists"),
    VIDEOS("Videos"),
}

// ── Library tabs ──────────────────────────────────────────────────────────────

enum class LibraryTab(val label: String) {
    LIKED_SONGS("Liked Songs"),
    PLAYLISTS("Playlists"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
}

// ── Settings ──────────────────────────────────────────────────────────────────

data class AppSettings(
    val theme: AppTheme         = AppTheme.DARK,
    /** Tint the whole app with the dominant colour of the playing cover art. */
    val dynamicTheme: Boolean   = true,
    val audioNormalize: Boolean = false,
    val skipSilence: Boolean    = false,
    val defaultVolume: Int      = 100,
)
