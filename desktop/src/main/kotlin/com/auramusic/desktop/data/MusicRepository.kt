package com.auramusic.desktop.data

import com.auramusic.desktop.domain.SearchFilter
import com.auramusic.innertube.YouTube
import com.auramusic.innertube.pages.HomePage
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import com.auramusic.innertube.models.WatchEndpoint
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

    /** Full home page: chips, sections and a continuation token for more sections. */
    suspend fun getHomePage(
        params: String? = null,
        continuation: String? = null,
    ): Result<HomePage> =
        withContext(Dispatchers.IO) {
            runCatching { YouTube.home(continuation = continuation, params = params).getOrThrow() }
        }

    /** Radio-style recommendations for [songId] — the "Similar to" row. */
    suspend fun getSimilarSongs(songId: String): Result<List<SongItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                YouTube.next(WatchEndpoint(videoId = songId))
                    .getOrThrow()
                    .items
                    .filter { it.id != songId }
                    .distinctBy { it.id }
                    .take(20)
            }
        }

    /**
     * Community playlists featuring [artistId], matching the mobile app's
     * "From the community" row: playlists on the artist page that were not made
     * by the artist or by YouTube itself.
     */
    suspend fun getCommunityPlaylists(artistId: String): Result<List<PlaylistItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val page = YouTube.artist(artistId).getOrThrow()
                page.sections
                    .flatMap { it.items }
                    .filterIsInstance<PlaylistItem>()
                    .filter { playlist ->
                        val author = playlist.author?.name
                        author != null &&
                            author !in IGNORED_PLAYLIST_AUTHORS &&
                            !playlist.id.startsWith("RD") &&
                            !playlist.id.startsWith("OLAK")
                    }
                    .distinctBy { it.id }
                    .take(12)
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

    /**
     * Community playlists YouTube recommends after [songId] — the mobile app's
     * "From the community" row is seeded from songs as well as artists.
     */
    suspend fun getCommunityPlaylistsForSong(songId: String): Result<List<PlaylistItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val endpoint = YouTube.next(WatchEndpoint(videoId = songId))
                    .getOrThrow()
                    .relatedEndpoint
                    ?: return@runCatching emptyList()
                YouTube.related(endpoint)
                    .getOrThrow()
                    .playlists
                    .filter { playlist ->
                        val author = playlist.author?.name
                        author != null &&
                            author !in IGNORED_PLAYLIST_AUTHORS &&
                            !playlist.id.startsWith("RD") &&
                            !playlist.id.startsWith("OLAK")
                    }
                    .distinctBy { it.id }
                    .take(12)
            }
        }

    // ── Album ─────────────────────────────────────────────────────────────────

    /** Full album page: header metadata, songs and other versions. */
    suspend fun getAlbumPage(browseId: String): Result<com.auramusic.innertube.pages.AlbumPage> =
        withContext(Dispatchers.IO) {
            runCatching { YouTube.album(browseId).getOrThrow() }
        }

    suspend fun getAlbumSongs(browseId: String): Result<List<SongItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                YouTube.album(browseId)
                    .getOrThrow()
                    .songs
            }
        }

    // ── Artist ────────────────────────────────────────────────────────────────

    /** Full artist page: hero, description, subscriber counts and all shelves. */
    suspend fun getArtistPage(browseId: String): Result<com.auramusic.innertube.pages.ArtistPage> =
        withContext(Dispatchers.IO) {
            runCatching { YouTube.artist(browseId).getOrThrow() }
        }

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

    /** Full playlist page: header metadata and songs. */
    suspend fun getPlaylistPage(playlistId: String): Result<com.auramusic.innertube.pages.PlaylistPage> =
        withContext(Dispatchers.IO) {
            runCatching { YouTube.playlist(playlistId).getOrThrow() }
        }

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

    private val IGNORED_PLAYLIST_AUTHORS = setOf("YouTube Music", "YouTube", "Playlist")

    private fun SearchFilter.toYouTubeFilter() = when (this) {
        SearchFilter.SONGS     -> YouTube.SearchFilter.FILTER_SONG
        SearchFilter.ALBUMS    -> YouTube.SearchFilter.FILTER_ALBUM
        SearchFilter.ARTISTS   -> YouTube.SearchFilter.FILTER_ARTIST
        SearchFilter.PLAYLISTS -> YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST
        SearchFilter.VIDEOS    -> YouTube.SearchFilter.FILTER_VIDEO
    }
}
