package com.auramusic.desktop.data

import com.auramusic.desktop.domain.DiscoverSection
import com.auramusic.desktop.domain.MoodTile
import com.auramusic.innertube.YouTube
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.WatchEndpoint
import com.auramusic.innertube.models.YTItem
import com.auramusic.innertube.models.filterVideoSongs
import com.auramusic.innertube.pages.HistoryPage
import com.auramusic.innertube.pages.MoodAndGenres
import com.auramusic.innertube.PodcastsPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Discovery surfaces from YouTube Music: Explore, Charts, Top 100, moods &
 * genres, new releases, mixes, podcasts and the remote listening history.
 */
class DiscoveryRepository {

    suspend fun explore(hideVideoSongs: Boolean = false): Result<List<DiscoverSection>> = io {
        val page = YouTube.explore().getOrThrow()
        buildList {
            if (page.newReleaseAlbums.isNotEmpty()) {
                add(DiscoverSection("New releases", page.newReleaseAlbums.map { it as YTItem }))
            }
            page.mixes.forEach { section ->
                add(DiscoverSection(section.title, section.items.filterVideoSongs(hideVideoSongs)))
            }
            page.podcasts.forEach { section ->
                add(DiscoverSection(section.title, section.items))
            }
        }.filter { it.items.isNotEmpty() }
    }

    /** Mood + genre chips, flattened and de-duplicated across sections. */
    suspend fun moods(): Result<List<MoodTile>> = io {
        val pages = YouTube.moodAndGenres().getOrThrow()
        pages
            .flatMap(MoodAndGenres::items)
            .distinctBy { it.endpoint.browseId + "|" + it.endpoint.params.orEmpty() }
            .map { MoodTile(it.title, it.endpoint.browseId, it.endpoint.params) }
    }

    suspend fun moodContent(browseId: String, params: String?): Result<List<DiscoverSection>> = io {
        val result = YouTube.browse(browseId, params).getOrThrow()
        result.items
            .map { DiscoverSection(it.title ?: result.title.orEmpty(), it.items) }
            .filter { it.items.isNotEmpty() }
    }

    suspend fun charts(hideVideoSongs: Boolean = false): Result<List<DiscoverSection>> = io {
        val page = YouTube.getChartsPage().getOrThrow()
        page.sections
            .map { DiscoverSection(it.title, it.items.filterVideoSongs(hideVideoSongs)) }
            .filter { it.items.isNotEmpty() }
    }

    suspend fun top100(country: String, hideVideoSongs: Boolean = false): Result<List<YTItem>> = io {
        YouTube.getTop100Charts(country)
            .getOrThrow()
            .items
            .filterVideoSongs(hideVideoSongs)
            .take(100)
    }

    suspend fun newReleases(): Result<List<AlbumItem>> = io {
        YouTube.newReleaseAlbums().getOrThrow()
    }

    suspend fun mixes(hideVideoSongs: Boolean = false): Result<List<DiscoverSection>> = io {
        val page = YouTube.mixes().getOrThrow()
        page.mixes
            .map { DiscoverSection(it.title, it.items.filterVideoSongs(hideVideoSongs)) }
            .filter { it.items.isNotEmpty() }
    }

    suspend fun podcasts(): Result<List<DiscoverSection>> = io {
        val page: PodcastsPage = YouTube.podcasts().getOrThrow()
        page.featured.map { DiscoverSection(it.title, it.items) }
    }

    /** Remote listening history (requires sign-in). */
    suspend fun remoteHistory(): Result<List<DiscoverSection>> = io {
        val page: HistoryPage = YouTube.musicHistory().getOrThrow()
        page.sections.orEmpty().map { DiscoverSection(it.title, it.songs) }
    }

    /** Sections of a "FEmusic_liked_*" library page. */
    suspend fun libraryItems(browseId: String): Result<List<YTItem>> = io {
        YouTube.library(browseId).getOrThrow().items
    }

    /** YouTube's auto-generated radio for [videoId] — the seed track is excluded. */
    suspend fun radio(videoId: String, excludeIds: Set<String> = emptySet()): Result<List<YTItem>> = io {
        YouTube.next(WatchEndpoint(videoId = videoId))
            .getOrThrow()
            .items
            .filter { it.id != videoId && it.id !in excludeIds }
            .distinctBy { it.id }
            .take(25)
    }

    private suspend fun <T> io(block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) { runCatching { block() } }
}
