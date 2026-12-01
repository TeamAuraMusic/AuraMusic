package com.auramusic.innertube

import com.auramusic.innertube.models.AccountInfo
import com.auramusic.innertube.models.YTItem
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.Artist
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.BrowseEndpoint
import com.auramusic.innertube.models.EpisodeItem
import com.auramusic.innertube.models.GridRenderer
import com.auramusic.innertube.models.MediaInfo
import com.auramusic.innertube.models.MusicResponsiveListItemRenderer
import com.auramusic.innertube.models.MusicTwoRowItemRenderer
import com.auramusic.innertube.models.MusicCarouselShelfRenderer
import com.auramusic.innertube.models.MusicShelfRenderer
import com.auramusic.innertube.models.SectionListRenderer
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.PodcastItem
import com.auramusic.innertube.models.SearchSuggestions
import com.auramusic.innertube.models.Run
import com.auramusic.innertube.models.Runs
import com.auramusic.innertube.models.SongItem
import com.auramusic.innertube.models.WatchEndpoint
import com.auramusic.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import com.auramusic.innertube.models.YouTubeClient
import com.auramusic.innertube.models.YouTubeClient.Companion.ANDROID_VR_NO_AUTH
import com.auramusic.innertube.models.YouTubeClient.Companion.WEB
import com.auramusic.innertube.models.YouTubeClient.Companion.WEB_REMIX
import com.auramusic.innertube.models.YouTubeClient.Companion.MOBILE
import com.auramusic.innertube.models.YouTubeVideoItem
import com.auramusic.innertube.models.YouTubeSearchResultItem
import com.auramusic.innertube.models.response.YouTubeSearchResponse
import com.auramusic.innertube.models.response.WatchCompactVideo
import com.auramusic.innertube.models.response.WatchMetadataResponse
import com.auramusic.innertube.models.response.YoutubeCommentResponse
import com.auramusic.innertube.models.response.relatedContinuation
import com.auramusic.innertube.models.response.relatedVideos
import com.auramusic.innertube.pages.YouTubeChannelPage
import com.auramusic.innertube.pages.YouTubeChannelPostsPage
import com.auramusic.innertube.pages.YouTubePlaylistPage
import com.auramusic.innertube.pages.YouTubeSearchPage
import com.auramusic.innertube.pages.YouTubeSearchResult
import com.auramusic.innertube.models.YouTubeLocale
import kotlin.io.encoding.Base64
import java.util.Locale
import com.auramusic.innertube.models.getContinuation
import com.auramusic.innertube.models.getItems
import com.auramusic.innertube.models.oddElements
import com.auramusic.innertube.models.response.AccountMenuResponse
import com.auramusic.innertube.models.response.BrowseResponse
import com.auramusic.innertube.models.response.CreatePlaylistResponse
import com.auramusic.innertube.models.response.EditPlaylistResponse
import com.auramusic.innertube.models.response.FeedbackResponse
import com.auramusic.innertube.models.response.GetQueueResponse
import com.auramusic.innertube.models.response.GetSearchSuggestionsResponse
import com.auramusic.innertube.models.response.GetTranscriptResponse
import com.auramusic.innertube.models.response.ImageUploadResponse
import com.auramusic.innertube.models.response.NextResponse
import com.auramusic.innertube.models.response.PlayerResponse
import com.auramusic.innertube.models.response.SearchResponse
import com.auramusic.innertube.pages.AlbumPage
import com.auramusic.innertube.pages.ArtistItemsContinuationPage
import com.auramusic.innertube.pages.ArtistItemsPage
import com.auramusic.innertube.pages.ArtistPage
import com.auramusic.innertube.pages.ChartsPage
import com.auramusic.innertube.pages.BrowseResult
import com.auramusic.innertube.pages.ExplorePage
import com.auramusic.innertube.pages.HistoryPage
import com.auramusic.innertube.pages.HomePage
import com.auramusic.innertube.pages.LibraryContinuationPage
import com.auramusic.innertube.pages.LibraryPage
import com.auramusic.innertube.pages.MoodAndGenres
import com.auramusic.innertube.pages.NewReleaseAlbumPage
import com.auramusic.innertube.pages.NextPage
import com.auramusic.innertube.pages.NextResult
import com.auramusic.innertube.pages.PlaylistContinuationPage
import com.auramusic.innertube.pages.PlaylistPage
import com.auramusic.innertube.pages.RelatedPage
import com.auramusic.innertube.pages.YouTubeFeedPage
import com.auramusic.innertube.pages.YouTubeFeedResult
import com.auramusic.innertube.pages.SearchPage
import com.auramusic.innertube.pages.SearchResult
import com.auramusic.innertube.pages.SearchSuggestionPage
import com.auramusic.innertube.pages.SearchSummary
import com.auramusic.innertube.pages.SearchSummaryPage
import com.auramusic.innertube.YouTubeConstants
import io.ktor.client.call.body
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.Proxy
import kotlin.random.Random

/**
 * Parse useful data with [InnerTube] sending requests.
 * Modified from [ViMusic](https://github.com/vfsfitvnm/ViMusic)
 */
object YouTube {
    private val innerTube = InnerTube()

    /** WEB search `sp` filter params (verify against YouTube; %3D is URL-encoded `=`). */
    const val SEARCH_FILTER_VIDEOS = "EgIQAQ%3D%3D"
    const val SEARCH_FILTER_CHANNELS = "EgIQAg%3D%3D"
    const val SEARCH_FILTER_PLAYLISTS = "EgIQAw%3D%3D"
    const val SEARCH_DURATION_UNDER_4_MINUTES = "EgQQARgB"
    const val SEARCH_DURATION_4_TO_20_MINUTES = "EgQQARgC"
    const val SEARCH_DURATION_OVER_20_MINUTES = "EgQQARgD"
    const val SEARCH_TIME_TODAY = "EgIIBA%3D%3D"
    const val SEARCH_TIME_THIS_WEEK = "EgQIAhAB"
    const val SEARCH_TIME_THIS_MONTH = "EgQIAhAC"
    const val SEARCH_TIME_THIS_YEAR = "EgQIAhAD"
    const val SEARCH_SORT_BY_RATING = "CAE%3D"
    const val SEARCH_SORT_BY_DATE = "CAI%3D"
    const val SEARCH_SORT_BY_VIEW_COUNT = "CAM%3D"
    private const val VIDEOS_SP_PARAM = SEARCH_FILTER_VIDEOS

    /**
     * Combines WEB search filters by concatenating the protobuf from each `sp` param and
     * re-encoding as base64, the same way YouTube stacks Duration / Anytime / Sort filters.
     * Returns null when nothing is selected, falling back to the unfiltered search.
     */
    fun combineSearchParams(vararg parts: String?): String? {
        val decoded = parts.filterNotNull().map { part ->
            Base64.Default.decode(part.replace("%3D", "="))
        }
        if (decoded.isEmpty()) return null
        val combined = ByteArray(decoded.sumOf { it.size })
        var offset = 0
        decoded.forEach { bytes ->
            bytes.copyInto(combined, offset)
            offset += bytes.size
        }
        return Base64.Default.encode(combined)
    }

    var locale: YouTubeLocale
        get() = innerTube.locale
        set(value) {
            innerTube.locale = value
        }
    var visitorData: String?
        get() = innerTube.visitorData
        set(value) {
            innerTube.visitorData = value
        }
    var dataSyncId: String?
        get() = innerTube.dataSyncId
        set(value) {
            innerTube.dataSyncId = value
        }
    var cookie: String?
        get() = innerTube.cookie
        set(value) {
            innerTube.cookie = value
        }
    /**
     * Whether anything is signed in at all.
     *
     * Subscribe and like calls need an account: without one they are rejected, and
     * without this the caller can only report a generic failure for what is really "you
     * are not signed in".
     */
    fun isLoggedIn(): Boolean =
        !oauthToken.isNullOrBlank() || cookie.orEmpty().contains("SAPISID")

    var oauthToken: String?
        get() = innerTube.oauthToken
        set(value) {
            innerTube.oauthToken = value
        }
    var proxy: Proxy?
        get() = innerTube.proxy
        set(value) {
            innerTube.proxy = value
        }

    var proxyAuth: String?
        get() = innerTube.proxyAuth
        set(value) {
            innerTube.proxyAuth = value
        }
    var useLoginForBrowse: Boolean
        get() = innerTube.useLoginForBrowse
        set(value) {
            innerTube.useLoginForBrowse = value
        }

    suspend fun searchSuggestions(query: String): Result<SearchSuggestions> = runCatching {
        val response = innerTube.getSearchSuggestions(WEB_REMIX, query).body<GetSearchSuggestionsResponse>()
        SearchSuggestions(
            queries = response.contents?.getOrNull(0)?.searchSuggestionsSectionRenderer?.contents?.mapNotNull { content ->
                content.searchSuggestionRenderer?.suggestion?.runs?.joinToString(separator = "") { it.text }
            }.orEmpty(),
            recommendedItems = response.contents?.getOrNull(1)?.searchSuggestionsSectionRenderer?.contents?.mapNotNull {
                it.musicResponsiveListItemRenderer?.let { renderer ->
                    SearchSuggestionPage.fromMusicResponsiveListItemRenderer(renderer)
                }
            }.orEmpty()
        )
    }

    suspend fun youtubeSearch(query: String, params: String? = null): Result<YouTubeSearchResult> = runCatching {
        val response = innerTube.searchYouTube(WEB, query = query, params = params).body<YouTubeSearchResponse>()
        YouTubeSearchPage.fromYouTubeSearchResponse(response)
    }

    suspend fun youtubeSearchContinuation(continuation: String): Result<YouTubeSearchResult> = runCatching {
        val response = innerTube.searchYouTube(WEB, continuation = continuation).body<YouTubeSearchResponse>()
        YouTubeSearchPage.fromYouTubeSearchResponse(response)
    }

    suspend fun youtubeSearchSuggestions(query: String): Result<List<String>> = runCatching {
        val response = innerTube.getUrl("https://suggestqueries.google.com/complete/search?client=youtube&ds=yt&q=$query")
        val text = response.bodyAsText()
        val json = kotlinx.serialization.json.Json.parseToJsonElement(text)
        val suggestions = json.jsonArray.getOrNull(1)?.jsonArray?.mapNotNull {
            it.jsonPrimitive.contentOrNull
        } ?: emptyList()
        suggestions
    }

    /**
     * Regular YouTube home feed (FEwhat_to_watch) - personalized recommendations.
     * The logged-out WEB client often returns an empty chrome for this browse ID, so
     * [YouTubeFeedResult] falls back to a broad search feed when that happens.
     */
    suspend fun youtubeHomeFeed(continuation: String? = null): Result<YouTubeFeedResult> = runCatching {
        if (continuation == null) {
            val real = youtubeFeed(browseId = "FEwhat_to_watch").getOrNull()
            real?.takeIf { it.items.isNotEmpty() }?.let { return@runCatching it }
        }
        youtubeSearchFeed("recommended videos", continuation = continuation).getOrThrow()
    }

    /** Regular YouTube trending feed. The FEtrending browse ID is dead, so we search. */
    suspend fun youtubeTrending(continuation: String? = null): Result<YouTubeFeedResult> =
        youtubeSearchFeed("trending", continuation = continuation)

    /**
     * Category feed for Music / Gaming etc. The old FE* browse IDs were removed by
     * YouTube in 2024 (they return INVALID_ARGUMENT), so categories search for the
     * query phrase with the Videos sp filter.
     */
    suspend fun youtubeCategoryFeed(query: String, continuation: String? = null): Result<YouTubeFeedResult> =
        youtubeSearchFeed(query, continuation = continuation)

    /**
     * Search-based video feed. Runs a WEB search restricted to the Videos sp filter
     * and maps the video results to a uniform [YouTubeFeedResult].
     */
    suspend fun youtubeSearchFeed(
        query: String,
        continuation: String? = null,
        sortParams: String? = null,
    ): Result<YouTubeFeedResult> = runCatching {
        val result = if (continuation == null) {
            youtubeSearch(
                query,
                params = sortParams?.let { combineSearchParams(VIDEOS_SP_PARAM, it) } ?: VIDEOS_SP_PARAM,
            ).getOrThrow()
        } else {
            youtubeSearchContinuation(continuation).getOrThrow()
        }
        YouTubeFeedResult(
            items = result.items.mapNotNull { (it as? YouTubeSearchResultItem.Video)?.video },
            continuation = result.continuation,
        )
    }

    /** Newest-uploads feed: the Videos filter stacked with a sort-by-date param. */
    suspend fun youtubeNewFeed(query: String, continuation: String? = null): Result<YouTubeFeedResult> =
        youtubeSearchFeed(query, continuation = continuation, sortParams = SEARCH_SORT_BY_DATE)

    private suspend fun youtubeFeed(browseId: String, continuation: String? = null): Result<YouTubeFeedResult> = runCatching {
        val response = innerTube.browseYouTube(WEB, browseId = browseId, continuation = continuation)
        YouTubeFeedPage.fromBrowseResponse(response.bodyAsText())
    }

    suspend fun searchSummary(query: String): Result<SearchSummaryPage> = runCatching {
        val response = innerTube.search(WEB_REMIX, query).body<SearchResponse>()
        val allSummaries = mutableListOf<SearchSummary>()

        response.contents?.tabbedSearchResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents?.forEach { it ->
            when {
                it.musicCardShelfRenderer != null -> {
                    val shelf = it.musicCardShelfRenderer
                    val items = listOfNotNull(SearchSummaryPage.fromMusicCardShelfRenderer(shelf))
                        .plus(
                            shelf.contents
                                ?.mapNotNull { it.musicResponsiveListItemRenderer }
                                ?.mapNotNull(SearchSummaryPage.Companion::fromMusicResponsiveListItemRenderer)
                                .orEmpty(),
                        )
                        .distinctBy { it.id }
                        .ifEmpty { null } ?: return@forEach

                    allSummaries.add(
                        SearchSummary(
                            title = shelf.header?.musicCardShelfHeaderBasicRenderer?.title?.runs?.firstOrNull()?.text
                                ?: YouTubeConstants.DEFAULT_TOP_RESULT,
                            items = items,
                        ),
                    )
                }

                it.musicCarouselShelfRenderer != null -> {
                    val carousel = it.musicCarouselShelfRenderer
                    val items = carousel.contents.mapNotNull { content ->
                        content.musicResponsiveListItemRenderer?.let {
                            SearchSummaryPage.fromMusicResponsiveListItemRenderer(it)
                        } ?: content.musicTwoRowItemRenderer?.let {
                            SearchSummaryPage.fromMusicTwoRowItemRenderer(it)
                        }
                    }
                        .distinctBy { it.id }
                        .ifEmpty { null } ?: return@forEach

                    allSummaries.add(
                        SearchSummary(
                            title = carousel.header?.musicCarouselShelfBasicHeaderRenderer?.title?.runs?.firstOrNull()?.text
                                ?: YouTubeConstants.DEFAULT_OTHER_RESULTS,
                            items = items,
                        ),
                    )
                }

                it.musicShelfRenderer != null -> {
                    val items =
                        it.musicShelfRenderer.contents?.getItems()
                            ?.mapNotNull { SearchSummaryPage.fromMusicResponsiveListItemRenderer(it) }
                            ?.distinctBy { it.id }
                            ?: emptyList()

                    if (items.isEmpty()) return@forEach

                    val apiTitle = it.musicShelfRenderer.title?.runs?.firstOrNull()?.text

                    if (apiTitle != null) {
                        allSummaries.add(SearchSummary(title = apiTitle, items = items))
                    } else {
                        allSummaries.addAll(SearchSummaryPage.groupItemsByType(items))
                    }
                }

                it.musicPlaylistShelfRenderer != null -> {
                    val shelf = it.musicPlaylistShelfRenderer
                    val items = shelf.contents.mapNotNull { content ->
                        content.musicResponsiveListItemRenderer?.let {
                            SearchSummaryPage.fromMusicResponsiveListItemRenderer(it)
                        }
                    }
                        .distinctBy { it.id }
                        .ifEmpty { null } ?: return@forEach

                    allSummaries.add(
                        SearchSummary(
                            title = YouTubeConstants.DEFAULT_OTHER_RESULTS,
                            items = items,
                        ),
                    )
                }

                it.gridRenderer != null -> {
                    val grid = it.gridRenderer
                    val items = grid.items.mapNotNull { content ->
                        content.musicTwoRowItemRenderer?.let {
                            SearchSummaryPage.fromMusicTwoRowItemRenderer(it)
                        }
                    }
                        .distinctBy { it.id }
                        .ifEmpty { null } ?: return@forEach

                    allSummaries.add(
                        SearchSummary(
                            title = grid.header?.gridHeaderRenderer?.title?.runs?.firstOrNull()?.text
                                ?: YouTubeConstants.DEFAULT_OTHER_RESULTS,
                            items = items,
                        ),
                    )
                }

                it.itemSectionRenderer != null -> {
                    val items =
                        it.itemSectionRenderer.contents
                            ?.mapNotNull { it.musicResponsiveListItemRenderer }
                            ?.mapNotNull { SearchSummaryPage.fromMusicResponsiveListItemRenderer(it) }
                            ?.distinctBy { it.id }
                            ?: emptyList()

                    if (items.isNotEmpty()) {
                        allSummaries.addAll(SearchSummaryPage.groupItemsByType(items))
                    }
                }
            }
        }

        val mergedSummaries =
            allSummaries
                .groupBy { it.title }
                .map { (title, sections) ->
                    SearchSummary(
                        title = title,
                        items = sections.flatMap { it.items }.distinctBy { it.id },
                    )
                }
                .sortedBy { summary ->
                    when (summary.title) {
                        YouTubeConstants.DEFAULT_TOP_RESULT -> 0
                        YouTubeConstants.SECTION_SONGS -> 1
                        YouTubeConstants.SECTION_VIDEOS -> 2
                        YouTubeConstants.SECTION_ALBUMS -> 3
                        YouTubeConstants.SECTION_ARTISTS -> 4
                        YouTubeConstants.SECTION_PLAYLISTS -> 5
                        YouTubeConstants.SECTION_PODCASTS -> 6
                        YouTubeConstants.SECTION_EPISODES -> 7
                        YouTubeConstants.SECTION_PROFILES -> 8
                        else -> 9
                    }
                }

        SearchSummaryPage(summaries = mergedSummaries)
    }

    suspend fun search(query: String, filter: SearchFilter): Result<SearchResult> = runCatching {
        val response = innerTube.search(WEB_REMIX, query, filter.value).body<SearchResponse>()
        val shelves = response.contents?.tabbedSearchResultsRenderer?.tabs?.firstOrNull()
            ?.tabRenderer?.content?.sectionListRenderer?.contents
            ?.mapNotNull { it.musicShelfRenderer }
            ?.filter { it.contents?.getItems()?.isNotEmpty() == true }
            .orEmpty()
        SearchResult(
            items = shelves.flatMap { shelf ->
                shelf.contents?.getItems()?.mapNotNull { SearchPage.toYTItem(it) }.orEmpty()
            }.distinctBy { it.id },
            continuation = shelves.lastOrNull()?.continuations?.getContinuation()
        )
    }

    suspend fun searchContinuation(continuation: String): Result<SearchResult> = runCatching {
        val response = innerTube.search(WEB_REMIX, continuation = continuation).body<SearchResponse>()
        val items = response.continuationContents?.musicShelfContinuation?.contents
            ?.mapNotNull {
                SearchPage.toYTItem(it.musicResponsiveListItemRenderer)
            } ?: emptyList()
        SearchResult(
            items = items,
            continuation = if (items.isEmpty()) null else response.continuationContents?.musicShelfContinuation?.continuations?.getContinuation()
        )
    }

    suspend fun album(browseId: String, withSongs: Boolean = true): Result<AlbumPage> = runCatching {
        val response = innerTube.browse(WEB_REMIX, browseId).body<BrowseResponse>()
        if (browseId.contains("FEmusic_library_privately_owned_release_detail")) {
            val playlistId =
                response.header?.musicDetailHeaderRenderer?.menu?.menuRenderer?.topLevelButtons?.firstOrNull()?.buttonRenderer?.navigationEndpoint?.watchPlaylistEndpoint?.playlistId!!
            val albumItem = AlbumItem(
                browseId = browseId,
                playlistId = playlistId,
                title = response.header.musicDetailHeaderRenderer.title.runs?.firstOrNull()?.text!!,
                artists = response.header.musicDetailHeaderRenderer.subtitle.runs?.filter { it.navigationEndpoint != null }?.map {
                    Artist(
                        name = it.text,
                        id = it.navigationEndpoint?.browseEndpoint?.browseId
                    )
                },
                year = response.header.musicDetailHeaderRenderer.subtitle.runs?.lastOrNull()?.text?.toIntOrNull(),
                thumbnail = response.header.musicDetailHeaderRenderer.thumbnail.croppedSquareThumbnailRenderer?.thumbnail?.thumbnails?.lastOrNull()!!.url,
                explicit = false, // TODO: Extract explicit badge for albums from YouTube response
            )
            return@runCatching AlbumPage(
                album = albumItem,
                songs = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents?.firstOrNull()?.musicShelfRenderer?.contents?.getItems()?.mapNotNull {
                    AlbumPage.getSong(it, albumItem)
                }!!.toMutableList(),
                otherVersions = emptyList()
            )
        } else {
            val playlistId =
                response.microformat?.microformatDataRenderer?.urlCanonical?.substringAfterLast('=')!!
            val albumItem = AlbumItem(
                browseId = browseId,
                playlistId = playlistId,
                title = response.contents?.twoColumnBrowseResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents?.firstOrNull()?.musicResponsiveHeaderRenderer?.title?.runs?.firstOrNull()?.text!!,
                artists = response.contents.twoColumnBrowseResultsRenderer.tabs.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents?.firstOrNull()?.musicResponsiveHeaderRenderer?.straplineTextOne?.runs?.oddElements()
                    ?.map {
                        Artist(
                            name = it.text,
                            id = it.navigationEndpoint?.browseEndpoint?.browseId
                        )
                    }!!,
                year = response.contents.twoColumnBrowseResultsRenderer.tabs.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents?.firstOrNull()?.musicResponsiveHeaderRenderer?.subtitle?.runs?.lastOrNull()?.text?.toIntOrNull(),
                thumbnail = response.contents.twoColumnBrowseResultsRenderer.tabs.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents?.firstOrNull()?.musicResponsiveHeaderRenderer?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails?.lastOrNull()?.url!!,
                explicit = false, // TODO: Extract explicit badge for albums from YouTube response
            )
            return@runCatching AlbumPage(
                album = albumItem,
                songs = if (withSongs) albumSongs(
                    playlistId, albumItem
                ).getOrThrow() else emptyList(),
                otherVersions = response.contents.twoColumnBrowseResultsRenderer.secondaryContents?.sectionListRenderer?.contents?.getOrNull(
                    1
                )?.musicCarouselShelfRenderer?.contents
                    ?.mapNotNull { it.musicTwoRowItemRenderer }
                    ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
                    .orEmpty()
            )
        }
    }

    suspend fun albumSongs(playlistId: String, album: AlbumItem? = null): Result<List<SongItem>> = runCatching {
        var response = innerTube.browse(WEB_REMIX, "VL$playlistId").body<BrowseResponse>()
        val songs = response.contents?.twoColumnBrowseResultsRenderer
            ?.secondaryContents?.sectionListRenderer
            ?.contents?.firstOrNull()
            ?.musicPlaylistShelfRenderer?.contents?.getItems()
            ?.mapNotNull {
                AlbumPage.getSong(it, album)
            }!!
            .toMutableList()
        var continuation = response.contents.twoColumnBrowseResultsRenderer.secondaryContents.sectionListRenderer
            .contents.firstOrNull()?.musicPlaylistShelfRenderer?.contents?.getContinuation()
        val seenContinuations = mutableSetOf<String>()
        var requestCount = 0
        val maxRequests = 50 // Prevent excessive API calls
        
        while (continuation != null && requestCount < maxRequests) {
            // Prevent infinite loops by tracking seen continuations
            if (continuation in seenContinuations) {
                break
            }
            seenContinuations.add(continuation)
            requestCount++
            
            response = innerTube.browse(
                client = WEB_REMIX,
                continuation = continuation,
            ).body<BrowseResponse>()
            songs += response.onResponseReceivedActions?.firstOrNull()?.appendContinuationItemsAction?.continuationItems?.getItems()?.mapNotNull {
                AlbumPage.getSong(it, album)
            }.orEmpty()
            continuation = response.continuationContents?.musicPlaylistShelfContinuation?.continuations?.getContinuation()
        }
        songs
    }

    suspend fun artist(browseId: String): Result<ArtistPage> = runCatching {
        val response = innerTube.browse(WEB_REMIX, browseId).body<BrowseResponse>()

        fun mapRuns(runs: List<Run>?): List<Run>? = runs?.map { run ->
            Run(
                text = run.text,
                navigationEndpoint = run.navigationEndpoint
            )
        }

        val descriptionRuns = response.contents?.sectionListRenderer?.contents
            ?.firstOrNull { it.musicDescriptionShelfRenderer != null }
            ?.musicDescriptionShelfRenderer?.description?.runs
            ?.let(::mapRuns)
            ?: response.header?.musicImmersiveHeaderRenderer?.description?.runs?.let(::mapRuns)

        ArtistPage(
            artist = ArtistItem(
                id = browseId,
                title = response.header?.musicImmersiveHeaderRenderer?.title?.runs?.firstOrNull()?.text
                    ?: response.header?.musicVisualHeaderRenderer?.title?.runs?.firstOrNull()?.text
                    ?: response.header?.musicHeaderRenderer?.title?.runs?.firstOrNull()?.text!!,
                thumbnail = response.header?.musicImmersiveHeaderRenderer?.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl()
                    ?: response.header?.musicVisualHeaderRenderer?.foregroundThumbnail?.musicThumbnailRenderer?.getThumbnailUrl()
                    ?: response.header?.musicDetailHeaderRenderer?.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl(),
                channelId = response.header?.musicImmersiveHeaderRenderer?.subscriptionButton?.subscribeButtonRenderer?.channelId,
                playEndpoint = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()
                    ?.tabRenderer?.content?.sectionListRenderer?.contents?.firstOrNull()?.musicShelfRenderer
                    ?.contents?.firstOrNull()?.musicResponsiveListItemRenderer?.overlay?.musicItemThumbnailOverlayRenderer
                    ?.content?.musicPlayButtonRenderer?.playNavigationEndpoint?.watchEndpoint,
                shuffleEndpoint = response.header?.musicImmersiveHeaderRenderer?.playButton?.buttonRenderer?.navigationEndpoint?.watchEndpoint
                    ?: response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer
                        ?.contents?.firstOrNull()?.musicShelfRenderer?.contents?.firstOrNull()?.musicResponsiveListItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint,
                radioEndpoint = response.header?.musicImmersiveHeaderRenderer?.startRadioButton?.buttonRenderer?.navigationEndpoint?.watchEndpoint
            ),
            sections = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()
                ?.tabRenderer?.content?.sectionListRenderer?.contents
                ?.mapNotNull(ArtistPage::fromSectionListRendererContent)!!,
            description = descriptionRuns?.joinToString(separator = "") { it.text },
                subscriberCountText = response.header?.musicImmersiveHeaderRenderer?.subscriptionButton2
                    ?.subscribeButtonRenderer?.subscriberCountWithSubscribeText?.runs?.firstOrNull()?.text
                    ?: response.header?.musicImmersiveHeaderRenderer?.subscriptionButton?.subscribeButtonRenderer
                        ?.longSubscriberCountText?.runs?.firstOrNull()?.text
                    ?: response.header?.musicImmersiveHeaderRenderer?.subscriptionButton?.subscribeButtonRenderer
                        ?.shortSubscriberCountText?.runs?.firstOrNull()?.text,
            monthlyListenerCount = response.header?.musicImmersiveHeaderRenderer?.monthlyListenerCount?.runs?.firstOrNull()?.text,
            descriptionRuns = descriptionRuns
        )
    }

    suspend fun artistItems(endpoint: BrowseEndpoint): Result<ArtistItemsPage> = runCatching {
        val response = innerTube.browse(WEB_REMIX, endpoint.browseId, endpoint.params).body<BrowseResponse>()
        val sectionContent = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()
            ?.tabRenderer?.content?.sectionListRenderer?.contents?.firstOrNull()
        
        val gridRenderer = sectionContent?.gridRenderer
        val musicCarouselShelfRenderer = sectionContent?.musicCarouselShelfRenderer
        val musicPlaylistShelfRenderer = sectionContent?.musicPlaylistShelfRenderer
        val musicShelfRenderer = sectionContent?.musicShelfRenderer
        
        when {
            gridRenderer != null -> {
                ArtistItemsPage(
                    title = gridRenderer.header?.gridHeaderRenderer?.title?.runs?.firstOrNull()?.text.orEmpty(),
                    items = gridRenderer.items.mapNotNull {
                        it.musicTwoRowItemRenderer?.let { renderer ->
                            ArtistItemsPage.fromMusicTwoRowItemRenderer(renderer)
                        }
                    },
                    continuation = gridRenderer.continuations?.getContinuation()
                )
            }
            musicCarouselShelfRenderer != null -> {
                ArtistItemsPage(
                    title = musicCarouselShelfRenderer.header?.musicCarouselShelfBasicHeaderRenderer?.title?.runs?.firstOrNull()?.text.orEmpty(),
                    items = musicCarouselShelfRenderer.contents.mapNotNull { content ->
                        content.musicTwoRowItemRenderer?.let { renderer ->
                            ArtistItemsPage.fromMusicTwoRowItemRenderer(renderer)
                        } ?: content.musicResponsiveListItemRenderer?.let { renderer ->
                            ArtistItemsPage.fromMusicResponsiveListItemRenderer(renderer)
                        }
                    },
                    continuation = null
                )
            }
            musicShelfRenderer != null -> {
                ArtistItemsPage(
                    title = musicShelfRenderer.title?.runs?.firstOrNull()?.text 
                        ?: response.header?.musicHeaderRenderer?.title?.runs?.firstOrNull()?.text 
                        ?: "",
                    items = musicShelfRenderer.contents?.getItems()?.mapNotNull {
                        ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
                    } ?: emptyList(),
                    continuation = musicShelfRenderer.continuations?.getContinuation()
                )
            }
            else -> {
                ArtistItemsPage(
                    title = response.header?.musicHeaderRenderer?.title?.runs?.firstOrNull()?.text ?: "",
                    items = musicPlaylistShelfRenderer?.contents?.getItems()?.mapNotNull {
                        ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
                    } ?: emptyList(),
                    continuation = musicPlaylistShelfRenderer?.contents?.getContinuation()
                )
            }
        }
    }

    suspend fun artistItemsContinuation(continuation: String): Result<ArtistItemsContinuationPage> = runCatching {
        val response = innerTube.browse(WEB_REMIX, continuation = continuation).body<BrowseResponse>()

        when {
            response.continuationContents?.gridContinuation != null -> {
                val gridContinuation = response.continuationContents.gridContinuation
                val items = gridContinuation.items.mapNotNull {
                    it.musicTwoRowItemRenderer?.let { renderer ->
                        ArtistItemsPage.fromMusicTwoRowItemRenderer(renderer)
                    }
                }
                ArtistItemsContinuationPage(
                    items = items,
                    continuation = if (items.isEmpty()) null else gridContinuation.continuations?.getContinuation()
                )
            }

            response.continuationContents?.musicPlaylistShelfContinuation != null -> {
                val musicPlaylistShelfContinuation = response.continuationContents.musicPlaylistShelfContinuation
                val items = musicPlaylistShelfContinuation.contents.getItems().mapNotNull {
                    ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
                }
                ArtistItemsContinuationPage(
                    items = items,
                    continuation = if (items.isEmpty()) null else musicPlaylistShelfContinuation.continuations?.getContinuation()
                )
            }

            else -> {
                val continuationItems = response.onResponseReceivedActions?.firstOrNull()
                    ?.appendContinuationItemsAction?.continuationItems
                val items = continuationItems?.getItems()?.mapNotNull {
                    ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
                } ?: emptyList()
                ArtistItemsContinuationPage(
                    items = items,
                    continuation = if (items.isEmpty()) null else continuationItems?.getContinuation()
                )
            }
        }
    }

    /** Browse id of the account's liked-songs playlist. */
    const val LIKED_SONGS_ID = "LM"

    suspend fun playlist(playlistId: String): Result<PlaylistPage> = runCatching {
        val response = innerTube.browse(
            client = WEB_REMIX,
            // "LM" is the browse id of the liked-songs playlist in its own right; the
            // "VL" prefix belongs to PL... playlist ids. Prefixing it asked for "VLLM",
            // which answers with a valid but empty page - so a signed-in user with a
            // thousand likes saw an empty library and no error to explain it.
            browseId = if (playlistId == LIKED_SONGS_ID) playlistId else "VL$playlistId",
            setLogin = true
        ).body<BrowseResponse>()
        val base = response.contents?.twoColumnBrowseResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents?.firstOrNull()
        val header = base?.musicResponsiveHeaderRenderer ?: base?.musicEditablePlaylistDetailHeaderRenderer?.header?.musicResponsiveHeaderRenderer

        val editable = base?.musicEditablePlaylistDetailHeaderRenderer != null

        // The song shelf is not guaranteed to be the first section. Older code read
        // only contents[0]; when YouTube moves the shelf the parsed song list became
        // empty while the header still rendered, which looked like a 0-song playlist.
        val shelf = response.contents?.twoColumnBrowseResultsRenderer?.secondaryContents?.sectionListRenderer
            ?.contents?.firstNotNullOfOrNull { it.musicPlaylistShelfRenderer }

        // Header fields are optional too: one missing title/thumbnail/button used to
        // throw an NPE here and throw away the songs along with the metadata.
        PlaylistPage(
            playlist = PlaylistItem(
                id = playlistId,
                title = header?.title?.runs?.firstOrNull()?.text ?: playlistId,
                author = header?.straplineTextOne?.runs?.firstOrNull()?.let {
                    Artist(
                        name = it.text,
                        id = it.navigationEndpoint?.browseEndpoint?.browseId
                    )
                },
                songCountText = header?.secondSubtitle?.runs?.firstOrNull()?.text,
                thumbnail = header?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails?.lastOrNull()?.url,
                playEndpoint = null,
                shuffleEndpoint = header?.buttons?.lastOrNull()?.menuRenderer?.items?.firstOrNull()?.menuNavigationItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint,
                radioEndpoint = header?.buttons?.getOrNull(2)?.menuRenderer?.items?.find {
                    it.menuNavigationItemRenderer?.icon?.iconType == "MIX"
                }?.menuNavigationItemRenderer?.navigationEndpoint?.watchPlaylistEndpoint,
                isEditable = editable
            ),
            songs = shelf?.contents?.getItems().orEmpty().mapNotNull {
                PlaylistPage.fromMusicResponsiveListItemRenderer(it)
            },
            songsContinuation = shelf?.contents?.getContinuation(),
            continuation = response.contents?.twoColumnBrowseResultsRenderer?.secondaryContents?.sectionListRenderer
                ?.continuations?.getContinuation()
        )
    }

    suspend fun playlistContinuation(continuation: String): Result<PlaylistContinuationPage> = runCatching {
        val response = innerTube.browse(
            client = WEB_REMIX,
            continuation = continuation,
            browseId = "",
            setLogin = true
        ).body<BrowseResponse>()

        val mainContents: List<MusicShelfRenderer.Content> = response.continuationContents?.sectionListContinuation?.contents
            ?.mapNotNull { content: SectionListRenderer.Content -> content.musicPlaylistShelfRenderer?.contents }
            ?.flatten()
            ?: emptyList()

        val appendedContents: List<MusicShelfRenderer.Content> = response.onResponseReceivedActions
            ?.firstOrNull()
            ?.appendContinuationItemsAction
            ?.continuationItems
            .orEmpty()

        val allContents = mainContents + appendedContents

        val songs = allContents
            .mapNotNull { content: MusicShelfRenderer.Content -> content.musicResponsiveListItemRenderer }
            .mapNotNull { renderer -> PlaylistPage.fromMusicResponsiveListItemRenderer(renderer) }

        val nextContinuation = if (songs.isEmpty()) null else {
            response.continuationContents
                ?.sectionListContinuation
                ?.continuations
                ?.getContinuation()
                ?: response.continuationContents
                    ?.musicPlaylistShelfContinuation
                    ?.continuations
                    ?.getContinuation()
                ?: response.continuationContents
                    ?.musicShelfContinuation
                    ?.continuations
                    ?.getContinuation()
                ?: response.onResponseReceivedActions
                    ?.firstOrNull()
                    ?.appendContinuationItemsAction
                    ?.continuationItems
                    ?.getContinuation()
        }

        PlaylistContinuationPage(
            songs = songs,
            continuation = nextContinuation
        )
    }

    suspend fun home(continuation: String? = null, params: String? = null): Result<HomePage> = runCatching {
        if (continuation != null) {
            return@runCatching homeContinuation(continuation).getOrThrow()
        }

        val response = innerTube.browse(WEB_REMIX, browseId = "FEmusic_home", params = params).body<BrowseResponse>()
        val continuation = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()
            ?.tabRenderer?.content?.sectionListRenderer?.continuations?.getContinuation()
        val sectionListRender = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()
            ?.tabRenderer?.content?.sectionListRenderer
        val sections = sectionListRender?.contents!!
            .mapNotNull { it.musicCarouselShelfRenderer }
            .mapNotNull {
                HomePage.Section.fromMusicCarouselShelfRenderer(it)
            }.toMutableList()
        val chips = sectionListRender.header?.chipCloudRenderer?.chips?.mapNotNull { HomePage.Chip.fromChipCloudChipRenderer(it) }
        HomePage(chips, sections, continuation)
    }

    private suspend fun homeContinuation(continuation: String): Result<HomePage> = runCatching {
        val response =
            innerTube.browse(WEB_REMIX, continuation = continuation).body<BrowseResponse>()
        val continuation =
            response.continuationContents?.sectionListContinuation?.continuations?.getContinuation()
        HomePage(
            null,
            response.continuationContents?.sectionListContinuation?.contents
            ?.mapNotNull { it.musicCarouselShelfRenderer }
            ?.mapNotNull {
                HomePage.Section.fromMusicCarouselShelfRenderer(it)
            }.orEmpty(), continuation
        )
    }

    suspend fun explore(): Result<ExplorePage> = runCatching {
        val response = innerTube.browse(WEB_REMIX, browseId = "FEmusic_explore").body<BrowseResponse>()
        val sections = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents
        val knownBrowseIds = setOf("FEmusic_new_releases_albums", "FEmusic_moods_and_genres")

        // Extract remaining carousel sections as generic sections (podcasts, mixes, etc.)
        val otherSections = sections?.filter { content ->
            val browseId = content.musicCarouselShelfRenderer?.header?.musicCarouselShelfBasicHeaderRenderer?.moreContentButton?.buttonRenderer?.navigationEndpoint?.browseEndpoint?.browseId
            content.musicCarouselShelfRenderer != null && browseId !in knownBrowseIds
        }?.mapNotNull { content ->
            content.musicCarouselShelfRenderer?.let { renderer ->
                val title = renderer.header?.musicCarouselShelfBasicHeaderRenderer?.title?.runs?.firstOrNull()?.text ?: return@let null
                val items = renderer.contents.mapNotNull { item ->
                    item.musicTwoRowItemRenderer?.let { RelatedPage.Companion.fromMusicTwoRowItemRenderer(it) }
                }
                if (items.isEmpty()) null else title to items
            }
        }.orEmpty()

        ExplorePage(
            newReleaseAlbums = sections?.find {
                it.musicCarouselShelfRenderer?.header?.musicCarouselShelfBasicHeaderRenderer?.moreContentButton?.buttonRenderer?.navigationEndpoint?.browseEndpoint?.browseId == "FEmusic_new_releases_albums"
            }?.musicCarouselShelfRenderer?.contents
                ?.mapNotNull { it.musicTwoRowItemRenderer }
                ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer).orEmpty(),
            moodAndGenres = sections?.find {
                it.musicCarouselShelfRenderer?.header?.musicCarouselShelfBasicHeaderRenderer?.moreContentButton?.buttonRenderer?.navigationEndpoint?.browseEndpoint?.browseId == "FEmusic_moods_and_genres"
            }?.musicCarouselShelfRenderer?.contents
                ?.mapNotNull { it.musicNavigationButtonRenderer }
                ?.mapNotNull(MoodAndGenres.Companion::fromMusicNavigationButtonRenderer)
                .orEmpty(),
            podcasts = otherSections.filter { it.first.contains("podcast", ignoreCase = true) }
                .map { PodcastsPage.PodcastSection(it.first, it.second) },
            mixes = otherSections.filter { it.first.contains("mix", ignoreCase = true) || it.first.contains("playlist", ignoreCase = true) }
                .map { MixesPage.MixSection(it.first, it.second) },
        )
    }

    suspend fun newReleaseAlbums(): Result<List<AlbumItem>> = runCatching {
        val response = innerTube.browse(WEB_REMIX, browseId = "FEmusic_new_releases_albums").body<BrowseResponse>()
        response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents?.firstOrNull()?.gridRenderer?.items
            ?.mapNotNull { it.musicTwoRowItemRenderer }
            ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
            .orEmpty()
    }

    suspend fun moodAndGenres(): Result<List<MoodAndGenres>> = runCatching {
        val response = innerTube.browse(WEB_REMIX, browseId = "FEmusic_moods_and_genres").body<BrowseResponse>()
        response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents!!
            .mapNotNull(MoodAndGenres.Companion::fromSectionListRendererContent)
    }

    suspend fun podcasts(): Result<PodcastsPage> = runCatching {
        val response = innerTube.browse(WEB_REMIX, browseId = "FEmusic_podcasts").body<BrowseResponse>()
        PodcastsPage(
            featured = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents?.mapNotNull { content ->
                content.musicCarouselShelfRenderer?.let { renderer ->
                    val title = renderer.header?.musicCarouselShelfBasicHeaderRenderer?.title?.runs?.firstOrNull()?.text ?: return@let null
                    val items = renderer.contents.mapNotNull { item ->
                        item.musicTwoRowItemRenderer?.let { RelatedPage.Companion.fromMusicTwoRowItemRenderer(it) }
                    }.filterNotNull()
                    if (items.isEmpty()) null else PodcastsPage.PodcastSection(title, items)
                }
            }?.filterNotNull()?.orEmpty() ?: emptyList()
        )
    }

    suspend fun mixes(): Result<MixesPage> = runCatching {
        val response = innerTube.browse(WEB_REMIX, browseId = "FEmusic_mixes").body<BrowseResponse>()
        MixesPage(
            mixes = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents?.mapNotNull { content ->
                content.musicCarouselShelfRenderer?.let { renderer ->
                    renderer.header?.musicCarouselShelfBasicHeaderRenderer?.title?.runs?.firstOrNull()?.text?.let { title ->
                        val items = renderer.contents.mapNotNull { item ->
                            item.musicTwoRowItemRenderer?.let { RelatedPage.Companion.fromMusicTwoRowItemRenderer(it) }
                        }.filterNotNull()
                        if (items.isEmpty()) null else MixesPage.MixSection(title, items)
                    }
                }
            }?.filterNotNull()?.orEmpty() ?: emptyList()
        )
    }

    suspend fun browse(browseId: String, params: String?): Result<BrowseResult> = runCatching {
        val response = innerTube.browse(WEB_REMIX, browseId = browseId, params = params).body<BrowseResponse>()
        BrowseResult(
            title = response.header?.musicHeaderRenderer?.title?.runs?.firstOrNull()?.text,
            items = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()?.tabRenderer?.content?.sectionListRenderer?.contents?.mapNotNull { content ->
                when {
                    content.gridRenderer != null -> {
                        BrowseResult.Item(
                            title = content.gridRenderer.header?.gridHeaderRenderer?.title?.runs?.firstOrNull()?.text,
                            items = content.gridRenderer.items
                                .mapNotNull(GridRenderer.Item::musicTwoRowItemRenderer)
                                .mapNotNull(RelatedPage.Companion::fromMusicTwoRowItemRenderer)
                        )
                    }

                    content.musicCarouselShelfRenderer != null -> {
                        BrowseResult.Item(
                            title = content.musicCarouselShelfRenderer.header?.musicCarouselShelfBasicHeaderRenderer?.title?.runs?.firstOrNull()?.text,
                            items = content.musicCarouselShelfRenderer.contents
                                .mapNotNull(MusicCarouselShelfRenderer.Content::musicTwoRowItemRenderer)
                                .mapNotNull(RelatedPage.Companion::fromMusicTwoRowItemRenderer)
                        )
                    }

                    // Mood / genre pages list their tracks in a shelf of
                    // responsive list items rather than a grid of two-row items.
                    content.musicShelfRenderer != null -> {
                        BrowseResult.Item(
                            title = content.musicShelfRenderer.title?.runs?.firstOrNull()?.text,
                            items = content.musicShelfRenderer.contents
                                .orEmpty()
                                .mapNotNull(MusicShelfRenderer.Content::musicResponsiveListItemRenderer)
                                .mapNotNull(RelatedPage.Companion::fromMusicResponsiveListItemRenderer)
                        )
                    }

                    else -> null
                }
            }.orEmpty()
        )
    }

    suspend fun library(browseId: String, tabIndex: Int = 0) = runCatching {
        val response = innerTube.browse(
            client = WEB_REMIX,
            browseId = browseId,
            setLogin = true
        ).body<BrowseResponse>()

        val tabs = response.contents?.singleColumnBrowseResultsRenderer?.tabs

        val contents = if (tabs != null && tabs.size >= tabIndex) {
            tabs[tabIndex].tabRenderer.content?.sectionListRenderer?.contents?.firstOrNull()
        }
        else {
            null
        }

        when {
            contents?.gridRenderer != null -> {
                LibraryPage(
                    items = contents.gridRenderer.items
                        .mapNotNull (GridRenderer.Item::musicTwoRowItemRenderer)
                        .mapNotNull { LibraryPage.fromMusicTwoRowItemRenderer(it) },
                    continuation = contents.gridRenderer.continuations?.getContinuation()
                )
            }

            else -> { // contents?.musicShelfRenderer != null
                LibraryPage(
                    items = contents?.musicShelfRenderer?.contents!!
                        .mapNotNull (MusicShelfRenderer.Content::musicResponsiveListItemRenderer)
                        .mapNotNull { LibraryPage.fromMusicResponsiveListItemRenderer(it) },
                    continuation = contents.musicShelfRenderer.continuations?.getContinuation()
                )
            }
        }
    }

    suspend fun libraryContinuation(continuation: String) = runCatching {
        val response = innerTube.browse(
            client = WEB_REMIX,
            continuation = continuation,
            setLogin = true
        ).body<BrowseResponse>()

        val contents = response.continuationContents

        when {
            contents?.gridContinuation != null -> {
                LibraryContinuationPage(
                    items = contents.gridContinuation.items
                        .mapNotNull (GridRenderer.Item::musicTwoRowItemRenderer)
                        .mapNotNull { LibraryPage.fromMusicTwoRowItemRenderer(it) },
                    continuation = contents.gridContinuation.continuations?.getContinuation()
                )
            }

            else -> { // contents?.musicShelfContinuation != null
                LibraryContinuationPage(
                    items = contents?.musicShelfContinuation?.contents!!
                        .mapNotNull (MusicShelfRenderer.Content::musicResponsiveListItemRenderer)
                        .mapNotNull { LibraryPage.fromMusicResponsiveListItemRenderer(it) },
                    continuation = contents.musicShelfContinuation.continuations?.getContinuation()
                )
            }
        }
    }

    suspend fun libraryRecentActivity(): Result<LibraryPage> = runCatching {
        val continuation = LibraryFilter.FILTER_RECENT_ACTIVITY.value

        val response = innerTube.browse(
            client = WEB_REMIX,
            continuation = continuation,
            setLogin = true
        ).body<BrowseResponse>()

        val gridItems = response.continuationContents?.sectionListContinuation?.contents?.firstOrNull()
            ?.gridRenderer?.items
        
        if (gridItems == null) {
            return@runCatching LibraryPage(
                items = emptyList(),
                continuation = null
            )
        }
        
        val items = gridItems.mapNotNull {
            it.musicTwoRowItemRenderer?.let { renderer ->
                LibraryPage.fromMusicTwoRowItemRenderer(renderer)
            }
        }.toMutableList()

        /*
         * We need to fetch the artist page when accessing the library because it allows to have
         * a proper playEndpoint, which is needed to correctly report the playing indicator in
         * the home page.
         *
         * Despite this, we need to use the old thumbnail because it's the proper format for a
         * square picture, which is what we need.
         */
        items.forEachIndexed { index, item ->
            if (item is ArtistItem) {
                artist(item.id).getOrNull()?.artist?.let { fetchedArtist ->
                    items[index] = fetchedArtist.copy(thumbnail = item.thumbnail)
                }
            }
        }

        LibraryPage(
            items = items,
            continuation = null
        )
    }

    suspend fun getChartsPage(continuation: String? = null): Result<ChartsPage> = runCatching {
        val response = innerTube.browse(
            client = WEB_REMIX,
            browseId = "FEmusic_charts",
            params = "ggMGCgQIgAQ%3D",
            continuation = continuation
        ).body<BrowseResponse>()

        val sections = mutableListOf<ChartsPage.ChartSection>()

        response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()
            ?.tabRenderer?.content?.sectionListRenderer?.contents?.forEach { content ->

                content.musicCarouselShelfRenderer?.let { renderer ->
                    val title = renderer.header?.musicCarouselShelfBasicHeaderRenderer?.title?.runs?.firstOrNull()?.text
                        ?: return@forEach

                    val items = renderer.contents.mapNotNull { item ->
                        when {
                            item.musicResponsiveListItemRenderer != null ->
                                RelatedPage.fromMusicResponsiveListItemRenderer(item.musicResponsiveListItemRenderer)
                            item.musicTwoRowItemRenderer != null ->
                                RelatedPage.fromMusicTwoRowItemRenderer(item.musicTwoRowItemRenderer)
                            else -> null
                        }
                    }.filterNotNull()

                    if (items.isNotEmpty()) {
                        sections.add(ChartsPage.ChartSection(title, items, ChartsPage.ChartType.GENRE))
                    }
                }
            }

        ChartsPage(sections, response.continuationContents?.sectionListContinuation?.continuations?.getContinuation())
    }

    suspend fun getTop100Charts(countryCode: String = "US"): Result<Top100ChartsPage> = runCatching {
        val response = innerTube.browse(
            client = WEB_REMIX,
            browseId = "FEmusic_charts",
            params = "ggMGCgQIbRibJGAkQChAKEAcQBDA%3D",
            continuation = null
        ).body<BrowseResponse>()

        val topItems = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()
            ?.tabRenderer?.content?.sectionListRenderer?.contents?.firstOrNull()
            ?.musicCarouselShelfRenderer?.contents?.mapNotNull { item ->
                when {
                    item.musicResponsiveListItemRenderer != null ->
                        RelatedPage.fromMusicResponsiveListItemRenderer(item.musicResponsiveListItemRenderer)
                    item.musicTwoRowItemRenderer != null ->
                        RelatedPage.fromMusicTwoRowItemRenderer(item.musicTwoRowItemRenderer)
                    else -> null
                }
            }?.filterNotNull()?.take(100)?.orEmpty() ?: emptyList()

        Top100ChartsPage(countryCode, topItems)
    }

    suspend fun musicHistory() = runCatching {
        val response = innerTube.browse(
            client = WEB_REMIX,
            browseId = "FEmusic_history",
            setLogin = true
        ).body<BrowseResponse>()

        HistoryPage(
            sections = response.contents?.singleColumnBrowseResultsRenderer?.tabs?.firstOrNull()
                ?.tabRenderer?.content?.sectionListRenderer?.contents
                ?.mapNotNull {
                    it.musicShelfRenderer?.let { musicShelfRenderer ->
                        HistoryPage.fromMusicShelfRenderer(musicShelfRenderer)
                    }
                }
        )
    }

    suspend fun likeVideo(videoId: String, like: Boolean) = runCatching {
        if (like)
            innerTube.likeVideo(WEB_REMIX, videoId)
        else
            innerTube.unlikeVideo(WEB_REMIX, videoId)
    }

    suspend fun likePlaylist(playlistId: String, like: Boolean) = runCatching {
        if (like)
            innerTube.likePlaylist(WEB_REMIX, playlistId)
        else
            innerTube.unlikePlaylist(WEB_REMIX, playlistId)
    }

    suspend fun subscribeChannel(channelId: String, subscribe: Boolean) = runCatching {
        if (subscribe)
            innerTube.subscribeChannel(WEB_REMIX, channelId)
        else
            innerTube.unsubscribeChannel(WEB_REMIX, channelId)
    }

    suspend fun getChannelId(browseId: String): String {
        artist(browseId).onSuccess {
            return it.artist.channelId ?: ""
        }
        return ""
    }

    suspend fun addToPlaylist(playlistId: String, videoId: String) = runCatching {
        innerTube.addToPlaylist(WEB_REMIX, playlistId, videoId)
    }

    suspend fun addPlaylistToPlaylist(playlistId: String, addPlaylistId: String) = runCatching {
        innerTube.addPlaylistToPlaylist(WEB_REMIX, playlistId, addPlaylistId)
    }

    suspend fun removeFromPlaylist(playlistId: String, videoId: String, setVideoId: String) = runCatching {
        innerTube.removeFromPlaylist(WEB_REMIX, playlistId, videoId, setVideoId)
    }

    suspend fun moveSongPlaylist(playlistId: String, setVideoId: String, successorSetVideoId: String?) = runCatching {
        innerTube.moveSongPlaylist(WEB_REMIX, playlistId, setVideoId, successorSetVideoId)
    }

    fun createPlaylist(title: String) = runBlocking {
        innerTube.createPlaylist(WEB_REMIX, title).body<CreatePlaylistResponse>().playlistId
    }

    suspend fun renamePlaylist(playlistId: String, name: String) = runCatching {
        innerTube.renamePlaylist(WEB_REMIX, playlistId, name)
    }

    suspend fun uploadCustomThumbnailLink(playlistId: String, image: ByteArray) = runCatching {
        val uploadUrl = innerTube.getUploadCustomThumbnailLink(WEB_REMIX, image.size).headers["x-guploader-uploadid"]
        val blobReq = innerTube.uploadCustomThumbnail(
            WEB_REMIX,
            uploadUrl!!,
            image
        )
        val blobId = Json.decodeFromString<ImageUploadResponse>(blobReq.bodyAsText()).encryptedBlobId
        innerTube.setThumbnailPlaylist(WEB_REMIX, playlistId, blobId).body<EditPlaylistResponse>().newHeader?.musicEditablePlaylistDetailHeaderRenderer?.header?.musicResponsiveHeaderRenderer?.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl()
    }

    suspend fun removeThumbnailPlaylist(playlistId: String) = runCatching {
        innerTube.removeThumbnailPlaylist(WEB_REMIX, playlistId).body<EditPlaylistResponse>().newHeader?.musicEditablePlaylistDetailHeaderRenderer?.header?.musicResponsiveHeaderRenderer?.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl()
    }

    suspend fun deletePlaylist(playlistId: String) = runCatching {
        innerTube.deletePlaylist(WEB_REMIX, playlistId)
    }

    suspend fun player(
        videoId: String,
        playlistId: String? = null,
        client: YouTubeClient,
        signatureTimestamp: Int? = null,
        poToken: String? = null,
        setLogin: Boolean = true,
    ): Result<PlayerResponse> = runCatching {
        try {
            innerTube.player(client, videoId, playlistId, signatureTimestamp, poToken, setLogin).body<PlayerResponse>()
        } catch (e: Exception) {
            if (client.loginRequired || client.loginSupported) {
                timber.log.Timber.w("player: WEB client failed with LOGIN_REQUIRED, falling back to ANDROID")
                innerTube.player(MOBILE, videoId, playlistId, signatureTimestamp, poToken, setLogin).body<PlayerResponse>()
            } else {
                throw e
            }
        }
    }

    suspend fun registerPlayback(playlistId: String? = null, playbackTracking: String) = runCatching {
        val cpn = (1..16).map {
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"[Random.Default.nextInt(
                0,
                64
            )]
        }.joinToString("")

        innerTube.registerPlayback(
            url = playbackTracking,
            playlistId = playlistId,
            cpn = cpn
        )
    }

    /**
     * Watch-page metadata for a regular YouTube video via the WEB /next endpoint:
     * related videos, channel info, description, view count and comments token.
     * The WEB_REMIX /next response used by [next] only carries YT Music queue data.
     */
    /**
     * Chapters for a video, read from the watch page. Empty for the many videos that do
     * not have them, which is not a failure.
     */
    suspend fun videoChapters(videoId: String): Result<List<VideoChapters.Chapter>> = runCatching {
        val body = innerTube.nextYouTube(WEB, videoId, null, null, null, null).bodyAsText()
        VideoChapters.parseChapters(Json.parseToJsonElement(body))
    }

    /**
     * Storyboard specification for scrub previews.
     *
     * Read from a client that still returns it: the web player's response no longer
     * carries the specification, so asking it produces a "no previews available" on
     * every video.
     */
    suspend fun videoStoryboardSpec(videoId: String): Result<String?> = runCatching {
        val body = innerTube.player(
            client = ANDROID_VR_NO_AUTH,
            videoId = videoId,
            playlistId = null,
            signatureTimestamp = null,
        ).bodyAsText()
        VideoChapters.parseStoryboardSpec(Json.parseToJsonElement(body))
    }

    suspend fun watchMetadata(videoId: String): Result<WatchMetadataResponse> =
        runCatching {
            // nextYouTube posts to www.youtube.com — the WEB client's X-Origin must
            // match the host or YouTube returns 400 "Origin doesn't match Host".
            innerTube.nextYouTube(WEB, videoId, null, null, null, null, null)
                .body<WatchMetadataResponse>()
        }

    /**
     * Next page of related videos for a regular YouTube video.
     * Returns empty list when the continuation token is invalid/expired.
     */
    suspend fun watchMetadataRelatedContinuation(
        videoId: String,
        continuation: String,
    ): Result<Pair<List<WatchCompactVideo>, String?>> = runCatching {
        val response = innerTube.nextYouTube(WEB, videoId, null, null, null, null, continuation)
            .body<WatchMetadataResponse>()
        Pair(response.relatedVideos(), response.relatedContinuation())
    }

    /**
     * Comment threads for a regular YouTube video. The first call needs the comments
     * continuation token from [WatchMetadataResponse.commentsContinuation]; subsequent
     * calls pass the token returned by the previous page.
     */
    suspend fun videoComments(
        videoId: String,
        continuation: String? = null,
    ): Result<YoutubeCommentResponse> =
        runCatching {
            innerTube.nextYouTube(WEB, videoId, null, null, null, null, continuation)
                .body<YoutubeCommentResponse>()
        }

    /**
     * Every channel a video credits, read from the WEB /next owner block's embedded
     * channel-picker dialog. The byline only links the first channel; collaborative
     * uploads pack the remaining ones into that dialog payload, which is what the
     * multi-channel avatar stack and chooser need.
     */
    suspend fun videoCollaborators(videoId: String): Result<List<Artist>> = runCatching {
        val raw = innerTube.nextYouTube(WEB, videoId, null, null, null, null, null).bodyAsText()
        val root = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }.parseToJsonElement(raw)
        root.findVideoOwnerCollaborators()
    }

    /**
     * A regular YouTube channel's header + first page of a tab (Videos/Shorts/Live).
     */
    suspend fun youtubeChannel(
        channelId: String,
        params: String? = YouTubeChannelPage.VIDEOS_PARAMS,
    ): Result<YouTubeChannelPage> = runCatching {
        val response = innerTube.browseYouTube(WEB, browseId = channelId, params = params)
        YouTubeChannelPage.fromJson(channelId, Json.parseToJsonElement(response.bodyAsText()))
    }

    /**
     * Next page of videos for a channel tab. Returns the same page shape; an expired
     * token yields an empty video list.
     */
    suspend fun youtubeChannelContinuation(
        channelId: String,
        continuation: String,
        params: String? = null,
    ): Result<YouTubeChannelPage> = runCatching {
        val response = innerTube.browseYouTube(WEB, browseId = channelId, continuation = continuation)
        YouTubeChannelPage.fromJson(channelId, Json.parseToJsonElement(response.bodyAsText()))
    }

    /**
     * A channel's community posts; request a new page by passing the continuation
     * returned by the previous page.
     */
    suspend fun youtubeChannelPosts(
        channelId: String,
        continuation: String? = null,
    ): Result<YouTubeChannelPostsPage> = runCatching {
        val response = if (continuation == null) {
            innerTube.browseYouTube(
                WEB,
                browseId = channelId,
                params = YouTubeChannelPostsPage.POSTS_PARAMS,
            )
        } else {
            innerTube.browseYouTube(WEB, browseId = null, continuation = continuation)
        }
        YouTubeChannelPostsPage.fromJson(Json.parseToJsonElement(response.bodyAsText()))
    }

    /**
     * Asks YouTube whether [videoId] is part of the music catalogue.
     *
     * The player response carries `videoDetails.musicVideoType`, which YouTube only
     * populates for tracks it recognises as music (official music video, audio track
     * video, user upload of a song). A null result means YouTube reported no music
     * type, i.e. an ordinary YouTube video - vlog, gaming, interview, podcast.
     *
     * This is the authoritative signal the whole music-only filtering rests on, so
     * prefer it over guessing from titles or channel names.
     */
    suspend fun musicVideoType(videoId: String): Result<String?> =
        player(videoId, client = WEB_REMIX).map { it.videoDetails?.musicVideoType }

    /**
     * First [limit] videos of a public YouTube playlist. Enough to decide whether a
     * playlist is music without pulling its whole (potentially very long) listing.
     */
    suspend fun youtubePlaylist(
        playlistId: String,
        limit: Int = 10,
    ): Result<YouTubePlaylistPage> = runCatching {
        val response = innerTube.browseYouTube(WEB, browseId = "VL$playlistId")
        YouTubePlaylistPage.fromJson(playlistId, Json.parseToJsonElement(response.bodyAsText()), limit)
    }

    suspend fun next(endpoint: WatchEndpoint, continuation: String? = null): Result<NextResult> = runCatching {
        val response = innerTube.next(
            WEB_REMIX,
            endpoint.videoId,
            endpoint.playlistId,
            endpoint.playlistSetVideoId,
            endpoint.index,
            endpoint.params,
            continuation).body<NextResponse>()
        val playlistPanelRenderer = response.continuationContents?.playlistPanelContinuation
            ?: response.contents.singleColumnMusicWatchNextResultsRenderer?.tabbedRenderer
                ?.watchNextTabbedResultsRenderer?.tabs?.get(0)?.tabRenderer?.content?.musicQueueRenderer
                ?.content?.playlistPanelRenderer!!
        val title = response.contents.singleColumnMusicWatchNextResultsRenderer?.tabbedRenderer
            ?.watchNextTabbedResultsRenderer?.tabs?.get(0)?.tabRenderer?.content?.musicQueueRenderer
            ?.header?.musicQueueHeaderRenderer?.subtitle?.runs?.firstOrNull()?.text
        val items = playlistPanelRenderer.contents.mapNotNull { content ->
            content.playlistPanelVideoRenderer
                ?.let(NextPage::fromPlaylistPanelVideoRenderer)
                ?.let { it to content.playlistPanelVideoRenderer.selected }
        }
        val songs = items.map { it.first }
        val currentIndex = items.indexOfFirst { it.second }.takeIf { it != -1 }

        // YouTube inserts/reorders watch-next tabs (a Comments tab appeared at index 2 in
        // 2026), so lyrics/related must be found by browseId prefix, never by position.
        val watchNextTabs =
            response.contents.singleColumnMusicWatchNextResultsRenderer
                ?.tabbedRenderer
                ?.watchNextTabbedResultsRenderer
                ?.tabs
        val lyricsBrowseEndpoint =
            watchNextTabs?.firstNotNullOfOrNull { tab ->
                tab.tabRenderer.endpoint
                    ?.browseEndpoint
                    ?.takeIf { it.browseId.startsWith("MPLYt") }
            }
        val relatedBrowseEndpoint =
            watchNextTabs?.firstNotNullOfOrNull { tab ->
                tab.tabRenderer.endpoint
                    ?.browseEndpoint
                    ?.takeIf { it.browseId.startsWith("MPTRt") }
            }

        // load automix items
        playlistPanelRenderer.contents.lastOrNull()?.automixPreviewVideoRenderer?.content?.automixPlaylistVideoRenderer?.navigationEndpoint?.watchPlaylistEndpoint?.let { watchPlaylistEndpoint ->
            return@runCatching next(watchPlaylistEndpoint).getOrThrow().let { result ->
                result.copy(
                    title = title,
                    // The automix playlist is a full radio: it repeats the seed song and
                    // usually several songs already present in the watch-next queue. Keep the
                    // first occurrence so the queue doesn't show the same track repeatedly.
                    items = (songs + result.items).distinctBy { it.id },
                    lyricsEndpoint = lyricsBrowseEndpoint,
                    relatedEndpoint = relatedBrowseEndpoint,
                    currentIndex = currentIndex,
                    endpoint = watchPlaylistEndpoint
                )
            }
        }
        NextResult(
            title = title,
            items = songs,
            currentIndex = currentIndex,
            lyricsEndpoint = lyricsBrowseEndpoint,
            relatedEndpoint = relatedBrowseEndpoint,
            continuation = playlistPanelRenderer.continuations?.getContinuation(),
            endpoint = endpoint
        )
    }

    suspend fun lyrics(endpoint: BrowseEndpoint): Result<String?> = runCatching {
        val response = innerTube.browse(WEB_REMIX, endpoint.browseId, endpoint.params).body<BrowseResponse>()
        response.contents?.sectionListRenderer?.contents
            ?.firstOrNull { it.musicDescriptionShelfRenderer != null }
            ?.musicDescriptionShelfRenderer?.description?.runs
            ?.joinToString(separator = "") { it.text }
    }

    suspend fun related(endpoint: BrowseEndpoint): Result<RelatedPage> = runCatching {
        val response = innerTube.browse(WEB_REMIX, endpoint.browseId).body<BrowseResponse>()
        val songs = mutableListOf<SongItem>()
        val albums = mutableListOf<AlbumItem>()
        val artists = mutableListOf<ArtistItem>()
        val playlists = mutableListOf<PlaylistItem>()
        response.contents?.sectionListRenderer?.contents?.forEach { sectionContent ->
            sectionContent.musicCarouselShelfRenderer?.contents?.forEach { content ->
                when (val item = content.musicResponsiveListItemRenderer?.let(RelatedPage.Companion::fromMusicResponsiveListItemRenderer)
                    ?: content.musicTwoRowItemRenderer?.let(RelatedPage.Companion::fromMusicTwoRowItemRenderer)) {
                    is SongItem -> if (content.musicResponsiveListItemRenderer?.overlay
                            ?.musicItemThumbnailOverlayRenderer?.content
                            ?.musicPlayButtonRenderer?.playNavigationEndpoint
                            ?.watchEndpoint?.watchEndpointMusicSupportedConfigs
                            ?.watchEndpointMusicConfig?.musicVideoType == MUSIC_VIDEO_TYPE_ATV
                    ) songs.add(item)

                    is AlbumItem -> albums.add(item)
                    is ArtistItem -> artists.add(item)
                    is PlaylistItem -> playlists.add(item)
                    is PodcastItem -> {}
                    is EpisodeItem -> {}
                    null -> {}
                }
            }
        }
        RelatedPage(songs, albums, artists, playlists)
    }

    suspend fun queue(videoIds: List<String>? = null, playlistId: String? = null): Result<List<SongItem>> = runCatching {
        if (videoIds != null) {
            assert(videoIds.size <= MAX_GET_QUEUE_SIZE) // Max video limit
        }
        innerTube.getQueue(WEB_REMIX, videoIds, playlistId).body<GetQueueResponse>().queueDatas
            .mapNotNull {
                it.content.playlistPanelVideoRenderer?.let { renderer ->
                    NextPage.fromPlaylistPanelVideoRenderer(renderer)
                }
            }
    }

    suspend fun transcript(videoId: String): Result<String> = runCatching {
        val response = innerTube.getTranscript(WEB, videoId).body<GetTranscriptResponse>()
        response.actions?.firstOrNull()?.updateEngagementPanelAction?.content?.transcriptRenderer?.body?.transcriptBodyRenderer?.cueGroups?.joinToString(separator = "\n") { group ->
            val time = group.transcriptCueGroupRenderer.cues[0].transcriptCueRenderer.startOffsetMs
            val text = group.transcriptCueGroupRenderer.cues[0].transcriptCueRenderer.cue.simpleText
                .trim('♪')
                .trim(' ')
            "[%02d:%02d.%03d]$text".format(time / 60000, (time / 1000) % 60, time % 1000)
        }!!
    }

    /**
     * Get caption tracks from the player response (like SmartTube does).
     * Returns a list of available caption tracks with their URLs.
     * Tries WEB client first, then falls back to ANDROID/MOBILE for YouTube Music content.
     * Also returns video duration in milliseconds for proper subtitle timing.
     */
    suspend fun getCaptionTracksWithDuration(videoId: String): Result<Pair<List<PlayerResponse.Captions.PlayerCaptionsTracklistRenderer.CaptionTrack>, Long?>> = runCatching {
        // Try WEB client first
        timber.log.Timber.d("getCaptionTracksWithDuration: Trying WEB client for videoId=$videoId")
        val webResponse = innerTube.player(WEB, videoId, null, null).body<PlayerResponse>()
        val webTracks = webResponse.captions?.playerCaptionsTracklistRenderer?.captionTracks
        val webDuration = webResponse.videoDetails?.lengthSeconds?.toLongOrNull()?.times(1000)
        timber.log.Timber.d("getCaptionTracksWithDuration: WEB client - tracks=${webTracks?.size ?: 0}, duration=${webDuration}ms")
        
        if (!webTracks.isNullOrEmpty()) {
            return@runCatching webTracks to webDuration
        }

        // Fallback to ANDROID/MOBILE client which may have more captions available
        timber.log.Timber.d("getCaptionTracksWithDuration: Trying MOBILE client for videoId=$videoId")
        val mobileResponse = innerTube.player(MOBILE, videoId, null, null).body<PlayerResponse>()
        val mobileTracks = mobileResponse.captions?.playerCaptionsTracklistRenderer?.captionTracks
        val mobileDuration = mobileResponse.videoDetails?.lengthSeconds?.toLongOrNull()?.times(1000)
        timber.log.Timber.d("getCaptionTracksWithDuration: MOBILE client - tracks=${mobileTracks?.size ?: 0}, duration=${mobileDuration}ms")
        
        if (!mobileTracks.isNullOrEmpty()) {
            return@runCatching mobileTracks to mobileDuration
        }
        
        // Last fallback to WEB_REMIX
        timber.log.Timber.d("getCaptionTracksWithDuration: Trying WEB_REMIX client for videoId=$videoId")
        val remixResponse = innerTube.player(WEB_REMIX, videoId, null, null).body<PlayerResponse>()
        val remixTracks = remixResponse.captions?.playerCaptionsTracklistRenderer?.captionTracks
        val remixDuration = remixResponse.videoDetails?.lengthSeconds?.toLongOrNull()?.times(1000)
        timber.log.Timber.d("getCaptionTracksWithDuration: WEB_REMIX client - tracks=${remixTracks?.size ?: 0}, duration=${remixDuration}ms")
        
        (remixTracks ?: emptyList()) to (remixDuration ?: mobileDuration ?: webDuration)
    }
    
    /**
     * Get caption tracks from the player response (legacy function, returns only tracks).
     * @deprecated Use getCaptionTracksWithDuration instead for video duration support.
     */
    suspend fun getCaptionTracks(videoId: String): Result<List<PlayerResponse.Captions.PlayerCaptionsTracklistRenderer.CaptionTrack>> = runCatching {
        // Try WEB client first
        val webResponse = innerTube.player(WEB, videoId, null, null).body<PlayerResponse>()
        val webTracks = webResponse.captions?.playerCaptionsTracklistRenderer?.captionTracks
        if (!webTracks.isNullOrEmpty()) return@runCatching webTracks

        // Fallback to WEB_REMIX for YouTube Music content
        val remixResponse = innerTube.player(WEB_REMIX, videoId, null, null).body<PlayerResponse>()
        remixResponse.captions?.playerCaptionsTracklistRenderer?.captionTracks ?: emptyList()
    }
    
    /**
     * Get caption tracks using ANDROID client as primary (more reliable for captions).
     */
    suspend fun getCaptionTracksAndroid(videoId: String): Result<List<PlayerResponse.Captions.PlayerCaptionsTracklistRenderer.CaptionTrack>> = runCatching {
        // Try ANDROID/MOBILE client first - typically has more captions
        val mobileResponse = innerTube.player(MOBILE, videoId, null, null).body<PlayerResponse>()
        val mobileTracks = mobileResponse.captions?.playerCaptionsTracklistRenderer?.captionTracks
        if (!mobileTracks.isNullOrEmpty()) return@runCatching mobileTracks
        
        // Fallback to WEB
        val webResponse = innerTube.player(WEB, videoId, null, null).body<PlayerResponse>()
        webResponse.captions?.playerCaptionsTracklistRenderer?.captionTracks ?: emptyList()
    }

    /**
     * Fetch subtitle content from a caption track URL in JSON3 format.
     * Returns timed text as "[MM:SS.mmm]text" lines (same format as transcript).
     */
    suspend fun fetchSubtitleFromCaptionTrack(captionTrackUrl: String): Result<String> = runCatching {
        // Ensure URL has proper format and domain
        val fullUrl = if (captionTrackUrl.startsWith("http")) {
            captionTrackUrl
        } else {
            "https://youtube.com$captionTrackUrl"
        }
        
        // Ensure fmt=json3 is always present
        val url = if ("fmt=json3" in fullUrl) {
            fullUrl
        } else if ("fmt=" in fullUrl) {
            fullUrl.replace("fmt=[^&]*".toRegex(), "fmt=json3")
        } else {
            "$fullUrl&fmt=json3"
        }
        
        // Use Timber for logging (innertube module has Timber available)
        timber.log.Timber.d("fetchSubtitleFromCaptionTrack: URL = $url")
        
        // Use method with proper YouTube headers to avoid being redirected to error page
        val response = innerTube.getUrlWithYouTubeHeaders(url)
        val responseText = response.bodyAsText()
        
        timber.log.Timber.d("fetchSubtitleFromCaptionTrack: Status = ${response.status}, Response length = ${responseText.length}")
        
        // Check if response is an error page (starts with < which indicates HTML)
        if (responseText.trim().startsWith("<")) {
            timber.log.Timber.e("fetchSubtitleFromCaptionTrack: Received HTML error page instead of JSON3. Response preview: ${responseText.take(500)}")
            error("Invalid subtitle response (HTML error page). Status: ${response.status}")
        }
        
        val json = Json.parseToJsonElement(responseText).jsonObject
        val events = json["events"]?.jsonArray ?: error("No events in subtitle response")
        buildString {
            for (event in events) {
                val obj = event.jsonObject
                val startMs = obj["tStartMs"]?.jsonPrimitive?.longOrNull ?: continue
                val segs = obj["segs"]?.jsonArray ?: continue
                val text = segs.joinToString("") {
                    it.jsonObject["utf8"]?.jsonPrimitive?.contentOrNull ?: ""
                }.trim().replace("\n", " ")
                if (text.isNotEmpty()) {
                    appendLine("[%02d:%02d.%03d]$text".format(startMs / 60000, (startMs / 1000) % 60, startMs % 1000))
                }
            }
        }.trim()
    }

    fun convertTimedTextToVtt(timedText: String): String {
        val lines = timedText.lines().filter { it.isNotBlank() }
        val cues = mutableListOf<String>()
        for (i in lines.indices) {
            val line = lines[i]
            val match = Regex("""\[(\d{2}):(\d{2})\.(\d{3})\](.*)""").find(line) ?: continue
            val min = match.groupValues[1].toInt()
            val sec = match.groupValues[2].toInt()
            val ms = match.groupValues[3].toInt()
            val text = match.groupValues[4].trim()
            val startMs = min * 60000 + sec * 1000 + ms
            val endMs = if (i + 1 < lines.size) {
                val nextLine = lines[i + 1]
                val nextMatch = Regex("""\[(\d{2}):(\d{2})\.(\d{3})\].*""").find(nextLine)
                if (nextMatch != null) {
                    val nextMin = nextMatch.groupValues[1].toInt()
                    val nextSec = nextMatch.groupValues[2].toInt()
                    val nextMs = nextMatch.groupValues[3].toInt()
                    nextMin * 60000 + nextSec * 1000 + nextMs
                } else {
                    startMs + 5000 // default 5s
                }
            } else {
                startMs + 5000
            }
            val startTime = formatTime(startMs)
            val endTime = formatTime(endMs)
            cues.add("$startTime --> $endTime\n$text")
        }
        return "WEBVTT\n\n" + cues.joinToString("\n\n")
    }
    
    /**
     * Convert timed text to VTT format with optional video duration.
     * Uses video duration for the last cue's end time instead of default 5s.
     */
    fun convertTimedTextToVttWithDuration(timedText: String, videoDurationMs: Long?): String {
        val lines = timedText.lines().filter { it.isNotBlank() }
        val cues = mutableListOf<String>()
        for (i in lines.indices) {
            val line = lines[i]
            val match = Regex("""\[(\d{2}):(\d{2})\.(\d{3})\](.*)""").find(line) ?: continue
            val min = match.groupValues[1].toInt()
            val sec = match.groupValues[2].toInt()
            val ms = match.groupValues[3].toInt()
            val text = match.groupValues[4].trim()
            val startMs = min * 60000 + sec * 1000 + ms
            val endMs = if (i + 1 < lines.size) {
                val nextLine = lines[i + 1]
                val nextMatch = Regex("""\[(\d{2}):(\d{2})\.(\d{3})\].*""").find(nextLine)
                if (nextMatch != null) {
                    val nextMin = nextMatch.groupValues[1].toInt()
                    val nextSec = nextMatch.groupValues[2].toInt()
                    val nextMs = nextMatch.groupValues[3].toInt()
                    nextMin * 60000 + nextSec * 1000 + nextMs
                } else {
                    startMs + 5000
                }
            } else {
                // Use video duration for last cue if available, otherwise default 5s
                (videoDurationMs?.toInt() ?: startMs + 5000).coerceAtLeast(startMs + 1000)
            }
            val startTime = formatTime(startMs)
            val endTime = formatTime(endMs)
            cues.add("$startTime --> $endTime\n$text")
        }
        return "WEBVTT\n\n" + cues.joinToString("\n\n")
    }

    private fun formatTime(ms: Int): String {
        val h = ms / 3600000
        val m = (ms % 3600000) / 60000
        val s = (ms % 60000) / 1000
        val mmm = ms % 1000
        return String.format("%02d:%02d:%02d.%03d", h, m, s, mmm)
    }

    fun filterCaptionTracksByLanguage(
        tracks: List<PlayerResponse.Captions.PlayerCaptionsTracklistRenderer.CaptionTrack>,
        desiredLanguages: Set<String>
    ): List<PlayerResponse.Captions.PlayerCaptionsTracklistRenderer.CaptionTrack> {
        if (desiredLanguages.isEmpty()) {
            return tracks
        }
        val filtered = tracks.filter { it.languageCode in desiredLanguages }
        if (filtered.isEmpty()) {
            timber.log.Timber.w("filterCaptionTracksByLanguage: No tracks found for languages $desiredLanguages, returning all tracks")
            return tracks
        }
        val prioritized = filtered.sortedByDescending { track ->
            when (track.kind) {
                null -> 2
                "asr" -> 0
                else -> 1
            }
        }
        return prioritized
    }

    suspend fun visitorData(): Result<String> = runCatching {
        Json.parseToJsonElement(innerTube.getSwJsData().bodyAsText().substring(5))
            .jsonArray[0]
            .jsonArray[2]
            .jsonArray.first {
                (it as? JsonPrimitive)?.contentOrNull?.let { candidate ->
                    VISITOR_DATA_REGEX.containsMatchIn(candidate)
                } ?: false
            }
            .jsonPrimitive.content
    }

    suspend fun accountInfo(): Result<AccountInfo> = runCatching {
        innerTube.accountMenu(WEB_REMIX).body<AccountMenuResponse>()
            .actions[0].openPopupAction.popup.multiPageMenuRenderer
            .header?.activeAccountHeaderRenderer
            ?.toAccountInfo()!!
    }

    suspend fun feedback(tokens: List<String>): Result<Boolean> = runCatching {
        innerTube.feedback(WEB_REMIX, tokens).body<FeedbackResponse>().feedbackResponses.all { it.isProcessed }
    }

    /**
     * Add a song to library by fetching fresh feedback tokens from the next endpoint
     * This is more reliable than using cached tokens which might be stale
     */
    suspend fun addSongToLibrary(videoId: String): Result<Boolean> = runCatching {
        // Get fresh song data with menu tokens using next endpoint
        val nextResult = next(WatchEndpoint(videoId = videoId)).getOrThrow()
        val song = nextResult.items.find { it.id == videoId }
            ?: throw Exception("Song not found in next response")
        
        val addToken = song.libraryAddToken
            ?: throw Exception("Add to library token not available")
        
        feedback(listOf(addToken)).getOrThrow()
    }

    /**
     * Remove a song from library by fetching fresh feedback tokens from the next endpoint
     */
    suspend fun removeSongFromLibrary(videoId: String): Result<Boolean> = runCatching {
        // Get fresh song data with menu tokens using next endpoint
        val nextResult = next(WatchEndpoint(videoId = videoId)).getOrThrow()
        val song = nextResult.items.find { it.id == videoId }
            ?: throw Exception("Song not found in next response")
        
        val removeToken = song.libraryRemoveToken
            ?: throw Exception("Remove from library token not available")
        
        feedback(listOf(removeToken)).getOrThrow()
    }

    /**
     * Toggle song library status - adds if not in library, removes if in library
     * Uses fresh tokens fetched from the API for reliability
     */
    suspend fun toggleSongLibrary(videoId: String, addToLibrary: Boolean): Result<Boolean> = runCatching {
        if (addToLibrary) {
            addSongToLibrary(videoId).getOrThrow()
        } else {
            removeSongFromLibrary(videoId).getOrThrow()
        }
    }

    suspend fun getMediaInfo(videoId: String): Result<MediaInfo> = runCatching {
        return innerTube.getMediaInfo(videoId)
    }

    @JvmInline
    value class SearchFilter(val value: String) {
        companion object {
            val FILTER_SONG = SearchFilter("EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D")
            val FILTER_VIDEO = SearchFilter("EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D")
            val FILTER_ALBUM = SearchFilter("EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D")
            val FILTER_ARTIST = SearchFilter("EgWKAQIgAWoKEAkQChAFEAMQBA%3D%3D")
            val FILTER_FEATURED_PLAYLIST = SearchFilter("EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D")
            val FILTER_COMMUNITY_PLAYLIST = SearchFilter("EgeKAQQoAEABagoQAxAEEAoQCRAF")
            val FILTER_PODCAST = SearchFilter("EgWKAQIoAWoKEAkQChAFEAMQBA%3D%3D")
            }
    }

    @JvmInline
    value class LibraryFilter(val value: String) {
        companion object {
            val FILTER_RECENT_ACTIVITY = LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpYnJhcnlfbGFuZGluZxoQZ2dNR0tnUUlCaEFCb0FZQg%3D%3D")
            val FILTER_RECENTLY_PLAYED = LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpYnJhcnlfbGFuZGluZxoQZ2dNR0tnUUlCUkFCb0FZQg%3D%3D")
            val FILTER_PLAYLISTS_ALPHABETICAL = LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpa2VkX3BsYXlsaXN0cxoQZ2dNR0tnUUlBUkFBb0FZQg%3D%3D")
            val FILTER_PLAYLISTS_RECENTLY_SAVED = LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpa2VkX3BsYXlsaXN0cxoQZ2dNR0tnUUlBQkFCb0FZQg%3D%3D")
        }
    }

    const val MAX_GET_QUEUE_SIZE = 1000

    private val VISITOR_DATA_REGEX = Regex("^Cg[t|s]")

    fun getNewPipeStreamUrls(videoId: String): List<Pair<Int, String>> {
        return emptyList()
    }

    suspend fun newPipePlayer(
        videoId: String,
        tempRes: PlayerResponse,
    ): PlayerResponse? {
        return null
    }
}

data class PodcastsPage(
    val featured: List<PodcastSection>
) {
    data class PodcastSection(
        val title: String,
        val items: List<YTItem>
    )
}

data class MixesPage(
    val mixes: List<MixSection>
) {
    data class MixSection(
        val title: String,
        val items: List<YTItem>
    )
}

data class Top100ChartsPage(
    val countryCode: String,
    val items: List<YTItem>
)

// ---------------------------------------------------------------------------
// Owner dialog rows: every channel a video credits (collaboration uploads)
// ---------------------------------------------------------------------------

/** Depth-first search for the owner renderer's embedded channel-picker dialog rows. */
private fun JsonElement.findVideoOwnerCollaborators(): List<Artist> = when (this) {
    is JsonObject -> {
        val owner = this["videoOwnerRenderer"] as? JsonObject
        val collaborators = owner?.extractCollaboratorDialogRows().orEmpty()
        if (collaborators.size > 1) {
            collaborators
        } else {
            values.firstNotNullOfOrNull { child ->
                child.findVideoOwnerCollaborators().takeIf { it.size > 1 }
            }.orEmpty()
        }
    }
    is JsonArray -> firstNotNullOfOrNull { child ->
        child.findVideoOwnerCollaborators().takeIf { it.size > 1 }
    }.orEmpty()
    else -> emptyList()
}

/** Reads the rows of the channel-picker dialog YouTube hangs off the owner renderer. */
private fun JsonObject.extractCollaboratorDialogRows(): List<Artist> {
    val listItems = jsonPath(
        "navigationEndpoint",
        "showDialogCommand",
        "panelLoadingStrategy",
        "inlineContent",
        "dialogViewModel",
        "customContent",
        "listViewModel",
        "listItems",
    ) as? JsonArray ?: return emptyList()
    return listItems
        .mapNotNull { item ->
            ((item as? JsonObject)?.get("listItemViewModel") as? JsonObject)?.toChannelArtist()
        }
        .filter { it.name.isNotBlank() }
        .distinctBy { it.id ?: it.name.lowercase(Locale.US) }
        .take(5)
}

/**
 * Maps one dialog row to a credited channel. Rows carry the channel id, avatar and a
 * title or accessibility label for the name; rows without a real UC id or art are
 * subscription noise ("Subscribe", "All", ...) and get dropped.
 */
private fun JsonObject.toChannelArtist(): Artist? {
    val channelId = collectChannelBrowseIds().firstOrNull().orEmpty()
    val avatarUrl = collectAvatarImageUrls().firstOrNull().orEmpty()
    val title = (jsonPath("title", "content") as? JsonPrimitive)?.contentOrNull
    val label =
        ((jsonPath("rendererContext", "accessibilityContext", "label") as? JsonPrimitive)
            ?.contentOrNull)
            ?: findDirectOrNestedString("label")
    val parsedName =
        title
            ?: label
                ?.substringBefore(". Go to channel")
                ?.substringBefore(" Go to channel")
                ?.substringBefore(" - ")
                ?.substringBefore(" • ")
                ?.substringBefore(" subscribers")
                ?.substringBefore(" subscriber")
                ?.substringBefore(", ")
                ?.takeIf { it.isNotBlank() }
    val content =
        findDirectOrNestedString("content")
            ?.takeIf { !it.contains("@") && !it.contains("subscriber", ignoreCase = true) }
    val name = parsedName ?: content ?: return null
    if (name.isSubscriptionOptionLabel()) return null
    if (!channelId.startsWith("UC") || avatarUrl.isBlank()) return null
    return Artist(
        name = name.cleanYouTubeDecoratedText(),
        id = channelId,
        avatarUrl = avatarUrl,
    )
}

private fun JsonObject.jsonPath(vararg keys: String): JsonElement? =
    keys.fold(this as JsonElement?) { current, key -> (current as? JsonObject)?.get(key) }

private fun JsonElement.collectChannelBrowseIds(): List<String> {
    val ids = mutableListOf<String>()
    fun collect(element: JsonElement) {
        when (element) {
            is JsonArray -> element.forEach(::collect)
            is JsonObject -> {
                val browseId = (element["browseId"] as? JsonPrimitive)?.contentOrNull
                if (!browseId.isNullOrBlank() && browseId.startsWith("UC")) ids += browseId
                val channelId = (element["channelId"] as? JsonPrimitive)?.contentOrNull
                if (!channelId.isNullOrBlank() && channelId.startsWith("UC")) ids += channelId
                element.values.forEach(::collect)
            }
            else -> Unit
        }
    }
    collect(this)
    return ids.distinct()
}

private fun JsonElement.collectAvatarImageUrls(): List<String> {
    val urls = mutableListOf<String>()
    fun collect(element: JsonElement) {
        when (element) {
            is JsonArray -> element.forEach(::collect)
            is JsonObject -> {
                val url = (element["url"] as? JsonPrimitive)?.contentOrNull
                if (!url.isNullOrBlank() && url.contains("yt3.ggpht.com")) urls += url
                element.values.forEach(::collect)
            }
            else -> Unit
        }
    }
    collect(this)
    return urls.distinct()
}

private fun JsonElement.findDirectOrNestedString(key: String): String? = when (this) {
    is JsonObject -> (this[key] as? JsonPrimitive)?.contentOrNull
        ?: values.firstNotNullOfOrNull { it.findDirectOrNestedString(key) }
    is JsonArray -> firstNotNullOfOrNull { it.findDirectOrNestedString(key) }
    else -> null
}

private fun String.cleanYouTubeDecoratedText(): String =
    replace("\u200E", "")
        .replace("\u2068", "")
        .replace("\u2069", "")
        .trim()

private fun String.isSubscriptionOptionLabel(): Boolean =
    trim().lowercase(Locale.US) in setOf(
        "personalized",
        "all",
        "none",
        "unsubscribe",
        "subscribed",
        "subscribe",
    )
