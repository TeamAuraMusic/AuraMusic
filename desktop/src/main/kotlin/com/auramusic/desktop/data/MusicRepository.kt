package com.auramusic.desktop.data

import com.auramusic.desktop.domain.SearchFilter
import com.auramusic.innertube.YouTube
import com.auramusic.innertube.pages.HomePage
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import com.auramusic.innertube.models.YTItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Wraps the InnerTube YouTube client for all music browsing and search.
 * All methods are suspend functions that run on IO.
 */
class MusicRepository {

    // ── Search ────────────────────────────────────────────────────────────────

    suspend fun search(query: String, filter: SearchFilter): Result<List<YTItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val ytFilter = filter.toYouTubeFilter()
                YouTube.search(query, ytFilter)
                    .getOrThrow()
                    .items
                    .take(50)
            }
        }

    suspend fun searchSuggestions(query: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                YouTube.searchSuggestions(query)
                    .getOrThrow()
                    .queries
            }
        }

    // ── Home / Featured ───────────────────────────────────────────────────────

    /**
     * Returns the YTM home feed as a list of sections.
     * Falls back to empty on error so the UI always shows something.
     */
    suspend fun getHomeSections(): Result<List<HomePage.Section>> =
        withContext(Dispatchers.IO) {
            runCatching {
                YouTube.home()
                    .getOrThrow()
                    .sections
            }
        }

    /** Quick picks — first batch of songs from the home feed. */
    suspend fun getQuickPicks(): Result<List<SongItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                YouTube.home()
                    .getOrThrow()
                    .sections
                    .flatMap { it.items }
                    .filterIsInstance<SongItem>()
                    .take(20)
            }
        }

    // ── Album ─────────────────────────────────────────────────────────────────

    suspend fun getAlbumSongs(browseId: String): Result<List<SongItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                YouTube.album(browseId)
                    .getOrThrow()
                    .songs
            }
        }

    // ── Artist ────────────────────────────────────────────────────────────────

    suspend fun getArtistSongs(browseId: String): Result<List<YTItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                YouTube.artist(browseId)
                    .getOrThrow()
                    .sections
                    .flatMap { it.items }
                    .take(50)
            }
        }

    // ── Playlist ──────────────────────────────────────────────────────────────

    suspend fun getPlaylistSongs(playlistId: String): Result<List<SongItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                YouTube.playlist(playlistId)
                    .getOrThrow()
                    .songs
            }
        }

    // ── New releases ──────────────────────────────────────────────────────────

    suspend fun getNewReleases(): Result<List<AlbumItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                YouTube.newReleaseAlbums().getOrThrow()
            }
        }

    // ── Helper ────────────────────────────────────────────────────────────────

    private fun SearchFilter.toYouTubeFilter() = when (this) {
        SearchFilter.SONGS     -> YouTube.SearchFilter.FILTER_SONG
        SearchFilter.ALBUMS    -> YouTube.SearchFilter.FILTER_ALBUM
        SearchFilter.ARTISTS   -> YouTube.SearchFilter.FILTER_ARTIST
        SearchFilter.PLAYLISTS -> YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST
        SearchFilter.VIDEOS    -> YouTube.SearchFilter.FILTER_VIDEO
    }
}
