package com.auramusic.desktop.domain

import com.auramusic.desktop.ui.theme.AppTheme
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.SongItem
import com.auramusic.innertube.models.YTItem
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
    DOWNLOADS("Downloads"),
}

// ── Settings ──────────────────────────────────────────────────────────────────

data class AppSettings(
    val theme: AppTheme         = AppTheme.DARK,
    /** Tint the whole app with the dominant colour of the playing cover art. */
    val dynamicTheme: Boolean   = true,
    val audioNormalize: Boolean = false,
    val skipSilence: Boolean    = false,
    val defaultVolume: Int      = 100,
    /** Keep playing after the queue ends by appending YouTube's radio for the last track. */
    val autoplayRadio: Boolean  = true,
    /** Skip sponsor / self-promo / non-music segments via the SponsorBlock API. */
    val sponsorBlock: Boolean   = true,
    /** Exclude music videos (non "song" YouTube uploads) from feeds. */
    val hideVideoSongs: Boolean = false,
    /** Country code for the Top 100 chart tab. */
    val chartsCountry: String   = "US",
    val equalizerEnabled: Boolean = false,
    val liquidGlass: Boolean = false,
    val equalizerBands: List<Float> = List(10) { 0f },
    /** Global UI zoom, 0.8–1.2. Smaller values fit more on small laptop screens. */
    val uiScale: Float = 1f,
)

// ── Discovery ─────────────────────────────────────────────────────────────────

/** One titled row of discovery content (chart section, mix section, …). */
data class DiscoverSection(
    val title: String,
    val items: List<YTItem>,
)

/** Mood / genre shortcut that opens a browse page. */
data class MoodTile(
    val title: String,
    val browseId: String,
    val params: String?,
)

/** Tabs of the Discover screen. */
enum class DiscoverTab(val label: String) {
    EXPLORE("Explore"),
    CHARTS("Charts"),
    TOP("Top 100"),
    MOODS("Moods & Genres"),
    NEW_RELEASES("New Releases"),
    MIXES("Mixes"),
    PODCASTS("Podcasts"),
    HISTORY("History"),
}

/** Loaded content for one Discover tab. */
data class DiscoverView(
    val tab: DiscoverTab = DiscoverTab.EXPLORE,
    val sections: List<DiscoverSection> = emptyList(),
    val top: List<YTItem> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val moods: List<MoodTile> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
) {
    val isEmpty: Boolean
        get() = sections.isEmpty() && top.isEmpty() && albums.isEmpty() && moods.isEmpty()
}
