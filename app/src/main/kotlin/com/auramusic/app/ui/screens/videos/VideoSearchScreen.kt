/**
 * Auramusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.app.ui.screens.videos

import android.content.Context
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.auramusic.app.LocalPlayerAwareWindowInsets
import com.auramusic.app.R
import com.auramusic.app.constants.VideoRecentSearchesKey
import com.auramusic.app.ui.component.ChannelAvatarStack
import com.auramusic.app.ui.component.LocalMenuState
import com.auramusic.app.ui.component.MarqueeTitle
import com.auramusic.app.ui.component.ChannelPickerDialog
import com.auramusic.app.ui.component.rememberVideoChannels
import com.auramusic.app.ui.menu.YouTubeVideoMenu
import com.auramusic.app.constants.VideoSearchGridViewKey
import com.auramusic.app.utils.compactViewCount
import com.auramusic.app.utils.dataStore
import com.auramusic.app.utils.get
import com.auramusic.app.utils.rememberPreference
import com.auramusic.app.video.MusicSearchFilter
import com.auramusic.app.video.VideoPlaybackManager
import com.auramusic.innertube.YouTube
import com.auramusic.innertube.models.YouTubeSearchResultItem
import com.auramusic.innertube.models.YouTubeVideoItem
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLDecoder

private enum class SearchFilter(val labelRes: Int, val iconRes: Int, val spParams: String?) {
    All(R.string.all_results, R.drawable.manage_search, null),
    Videos(R.string.video_section, R.drawable.slow_motion_video, YouTube.SEARCH_FILTER_VIDEOS),
    Channels(R.string.channels, R.drawable.ic_person, YouTube.SEARCH_FILTER_CHANNELS),
    Playlists(R.string.playlists, R.drawable.playlist_play, YouTube.SEARCH_FILTER_PLAYLISTS),
}

private enum class SearchDuration(val labelRes: Int, val spParams: String?) {
    AnyDuration(R.string.search_filter_any_duration, null),
    Under4Minutes(R.string.search_duration_under_4_minutes, YouTube.SEARCH_DURATION_UNDER_4_MINUTES),
    Between4And20Minutes(R.string.search_duration_4_to_20_minutes, YouTube.SEARCH_DURATION_4_TO_20_MINUTES),
    Over20Minutes(R.string.search_duration_over_20_minutes, YouTube.SEARCH_DURATION_OVER_20_MINUTES),
}

private enum class SearchTimeFrame(val labelRes: Int, val spParams: String?) {
    AnyTime(R.string.search_filter_any_time, null),
    Today(R.string.today, YouTube.SEARCH_TIME_TODAY),
    ThisWeek(R.string.this_week, YouTube.SEARCH_TIME_THIS_WEEK),
    ThisMonth(R.string.search_time_this_month, YouTube.SEARCH_TIME_THIS_MONTH),
    ThisYear(R.string.search_time_this_year, YouTube.SEARCH_TIME_THIS_YEAR),
}

private enum class SearchSortBy(val labelRes: Int, val spParams: String?) {
    Relevance(R.string.search_sort_relevance, null),
    Rating(R.string.search_sort_rating, YouTube.SEARCH_SORT_BY_RATING),
    UploadDate(R.string.search_sort_upload_date, YouTube.SEARCH_SORT_BY_DATE),
    ViewCount(R.string.search_sort_view_count, YouTube.SEARCH_SORT_BY_VIEW_COUNT),
}

private const val RECENT_SEARCHES_SEPARATOR = "\u001F"
private const val MAX_RECENT_SEARCHES = 10

private fun readRecentSearches(context: Context): List<String> =
    context.dataStore[VideoRecentSearchesKey]
        ?.split(RECENT_SEARCHES_SEPARATOR)
        ?.filter { it.isNotBlank() }
        ?.take(MAX_RECENT_SEARCHES)
        .orEmpty()

private suspend fun writeRecentSearches(context: Context, searches: List<String>) {
    context.dataStore.edit { settings ->
        settings[VideoRecentSearchesKey] = searches.take(MAX_RECENT_SEARCHES).joinToString(RECENT_SEARCHES_SEPARATOR)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoSearchScreen(
    navController: NavController,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val lazyGridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()

    val initialQuery = remember {
        val encoded = navController.currentBackStackEntry?.arguments?.getString("query") ?: ""
        URLDecoder.decode(encoded, "UTF-8")
    }

    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var allResults by remember { mutableStateOf<List<YouTubeSearchResultItem>>(emptyList()) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var continuation by remember { mutableStateOf<String?>(null) }
    // Only start in the loading state when there is actually a query to run. With no query
    // the shimmer branch would otherwise be taken forever, so recents and suggestions - which
    // are the whole point of the empty search screen - could never be reached.
    var isLoading by remember { mutableStateOf(initialQuery.isNotEmpty()) }
    // Read once here rather than inside each row: reading uiState.value during composition
    // is not a snapshot read, so the "now playing" highlight would only update on the next
    // unrelated recomposition - i.e. when the list happened to scroll.
    val nowPlayingVideoId by remember {
        VideoPlaybackManager.uiState
            .map { it.session?.videoId }
            .distinctUntilChanged()
    }.collectAsState(initial = VideoPlaybackManager.uiState.value.session?.videoId)
    val isCurrentVideoPlaying: (String?) -> Boolean = { it != null && it == nowPlayingVideoId }
    var isLoadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var hasSearched by remember { mutableStateOf(initialQuery.isNotEmpty()) }
    var activeFilter by remember { mutableStateOf(SearchFilter.All) }
    var activeDuration by remember { mutableStateOf(SearchDuration.AnyDuration) }
    var activeTimeFrame by remember { mutableStateOf(SearchTimeFrame.AnyTime) }
    var activeSort by remember { mutableStateOf(SearchSortBy.Relevance) }
    var gridView by rememberPreference(VideoSearchGridViewKey, true)
    var recentSearches by remember { mutableStateOf(readRecentSearches(context)) }

    suspend fun performSearch(searchQuery: String) {
        if (searchQuery.isEmpty()) return
        // A new search or a filter change starts from the top of the list, not from
        // wherever the last result list was left.
        if (lazyGridState.firstVisibleItemIndex > 0 || lazyGridState.firstVisibleItemScrollOffset > 0) {
            lazyGridState.scrollToItem(0)
        }
        isLoading = true
        isLoadingMore = false
        error = null
        suggestions = emptyList()
        val params = YouTube.combineSearchParams(
            activeFilter.spParams,
            activeDuration.spParams,
            activeTimeFrame.spParams,
            activeSort.spParams,
        )
        withContext(Dispatchers.IO) {
            YouTube.youtubeSearch(searchQuery, params = params).fold(
                onSuccess = { result ->
                    allResults = MusicSearchFilter.filter(result.items)
                    continuation = result.continuation
                },
                onFailure = {
                    error = context.getString(R.string.search_failed)
                }
            )
        }
        isLoading = false
    }

    suspend fun loadSuggestions(prefix: String) {
        withContext(Dispatchers.IO) {
            YouTube.youtubeSearchSuggestions(prefix).fold(
                onSuccess = { suggestions = it },
                onFailure = { /* keep current suggestions */ }
            )
        }
    }

     suspend fun performLoadMore() {
        if (isLoadingMore) return
        val cont = continuation ?: return
        isLoadingMore = true
        withContext(Dispatchers.IO) {
            YouTube.youtubeSearchContinuation(cont).fold(
                onSuccess = { result ->
                    // Continuation pages repeat items. Dedupe on the same keys the grid
                    // uses: duplicates throw in LazyVerticalGrid, and a page made up
                    // entirely of repeats would otherwise loop forever.
                    val seen = allResults.mapTo(HashSet(), YouTubeSearchResultItem::key)
                    val fresh = MusicSearchFilter.filter(result.items)
                        .filter { seen.add(it.key()) }
                    allResults = allResults + fresh
                    continuation = if (fresh.isEmpty()) null else result.continuation
                },
                onFailure = { /* keep what we have */ }
            )
        }
        isLoadingMore = false
    }

    fun saveRecentSearch(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return
        val updated = (listOf(trimmed) + recentSearches.filter { it != trimmed }).take(MAX_RECENT_SEARCHES)
        recentSearches = updated
        coroutineScope.launch { writeRecentSearches(context, updated) }
    }

    fun removeRecentSearch(rawQuery: String) {
        val updated = recentSearches.filter { it != rawQuery }
        recentSearches = updated
        coroutineScope.launch { writeRecentSearches(context, updated) }
    }

    fun clearRecentSearches() {
        recentSearches = emptyList()
        coroutineScope.launch { writeRecentSearches(context, emptyList()) }
    }

    fun onSearchCommitted(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return
        query = trimmed
        hasSearched = true
        focusManager.clearFocus()
        saveRecentSearch(trimmed)
        coroutineScope.launch { performSearch(trimmed) }
    }

    LaunchedEffect(Unit) {
        if (initialQuery.isNotEmpty()) {
            performSearch(initialQuery)
        } else {
            focusRequester.requestFocus()
            loadSuggestions("")
        }
    }

    LaunchedEffect(query) {
        if (query.isNotEmpty() && query != initialQuery && !hasSearched) {
            delay(250)
            loadSuggestions(query)
            delay(750)
            if (!hasSearched && query.isNotBlank()) {
                hasSearched = true
                coroutineScope.launch { performSearch(query) }
            }
        } else if (query.isEmpty() && !hasSearched) {
            loadSuggestions("")
        }
    }

    LaunchedEffect(lazyGridState, activeFilter, hasSearched) {
        snapshotFlow {
            val last = lazyGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= lazyGridState.layoutInfo.totalItemsCount - 3
        }.collect { nearEnd ->
            if (nearEnd && hasSearched) performLoadMore()
        }
    }

    val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    SearchField(
                        query = query,
                        onQueryChange = {
                            query = it
                            if (hasSearched) {
                                hasSearched = false
                                allResults = emptyList()
                                continuation = null
                                error = null
                                activeFilter = SearchFilter.All
                                activeDuration = SearchDuration.AnyDuration
                                activeTimeFrame = SearchTimeFrame.AnyTime
                                activeSort = SearchSortBy.Relevance
                            }
                        },
                        onClear = {
                            query = ""
                            hasSearched = false
                            allResults = emptyList()
                            continuation = null
                            error = null
                            activeFilter = SearchFilter.All
                            activeDuration = SearchDuration.AnyDuration
                            activeTimeFrame = SearchTimeFrame.AnyTime
                            activeSort = SearchSortBy.Relevance
                            focusRequester.requestFocus()
                        },
                        onSubmit = {
                            query = query.trim()
                            hasSearched = true
                            onSearchCommitted(query)
                        },
                        focusRequester = focusRequester,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = stringResource(R.string.dismiss),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    if (hasSearched) {
                        IconButton(onClick = { gridView = !gridView }) {
                            Icon(
                                painter = painterResource(if (gridView) R.drawable.list else R.drawable.grid_view),
                                contentDescription = stringResource(
                                    if (gridView) R.string.videos_list_view else R.string.videos_grid_view
                                ),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .padding(bottom = bottomInset)
                .fillMaxSize()
        ) {
            if (hasSearched) {
                SearchFilterBar(
                    activeFilter = activeFilter,
                    activeDuration = activeDuration,
                    activeTimeFrame = activeTimeFrame,
                    activeSort = activeSort,
                    enabled = query.isNotEmpty(),
                    onSelect = { selected ->
                        if (selected == activeFilter &&
                            activeDuration == SearchDuration.AnyDuration &&
                            activeTimeFrame == SearchTimeFrame.AnyTime &&
                            activeSort == SearchSortBy.Relevance
                        ) return@SearchFilterBar
                        activeFilter = selected
                        if (hasSearched && query.isNotBlank()) {
                            coroutineScope.launch { performSearch(query) }
                        }
                    },
                    onDurationSelect = { selected ->
                        if (selected == activeDuration) return@SearchFilterBar
                        activeDuration = selected
                        if (hasSearched && query.isNotBlank()) {
                            coroutineScope.launch { performSearch(query) }
                        }
                    },
                    onTimeFrameSelect = { selected ->
                        if (selected == activeTimeFrame) return@SearchFilterBar
                        activeTimeFrame = selected
                        if (hasSearched && query.isNotBlank()) {
                            coroutineScope.launch { performSearch(query) }
                        }
                    },
                    onSortSelect = { selected ->
                        if (selected == activeSort) return@SearchFilterBar
                        activeSort = selected
                        if (hasSearched && query.isNotBlank()) {
                            coroutineScope.launch { performSearch(query) }
                        }
                    },
                    onReset = {
                        activeFilter = SearchFilter.All
                        activeDuration = SearchDuration.AnyDuration
                        activeTimeFrame = SearchTimeFrame.AnyTime
                        activeSort = SearchSortBy.Relevance
                        if (hasSearched && query.isNotBlank()) {
                            coroutineScope.launch { performSearch(query) }
                        }
                    },
                )
            }

            val showSuggestions = !hasSearched && suggestions.isNotEmpty()
            val showRecent = !hasSearched && query.isEmpty() && recentSearches.isNotEmpty()
            val searchStage = when {
                isLoading -> "loading"
                !hasSearched && showRecent -> "recent"
                !hasSearched && showSuggestions -> "suggestions"
                !hasSearched && error != null -> "pre_error"
                hasSearched && allResults.isEmpty() && error != null -> "results_error"
                hasSearched && allResults.isEmpty() -> "empty"
                else -> "results"
            }
            // A short fade between suggestions, skeleton and results, so a search does
            // not snap from one full-screen layout to another.
            Crossfade(targetState = searchStage, label = "videoSearchStage") { stage ->
                when (stage) {
                    "loading" -> SearchSkeleton()

                    "recent" -> {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            item(key = "recent_title") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.recent_searches),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = stringResource(R.string.clear),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable {
                                            clearRecentSearches()
                                        }
                                    )
                                }
                            }
                            items(items = recentSearches, key = { it }) { recent ->
                                RecentSearchRow(
                                    query = recent,
                                    onClick = {
                                        query = recent
                                        hasSearched = true
                                        onSearchCommitted(recent)
                                    },
                                    onDelete = { removeRecentSearch(recent) }
                                )
                            }
                        }
                    }

                    "suggestions" -> {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            item(key = "suggest_title") {
                                Text(
                                    text = stringResource(R.string.search_suggestions),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                )
                            }
                            items(items = suggestions, key = { it }) { suggestion ->
                                SuggestionRow(
                                    suggestion = suggestion,
                                    onClick = {
                                        query = suggestion
                                        hasSearched = true
                                        onSearchCommitted(suggestion)
                                    }
                                )
                            }
                        }
                    }

                    "pre_error" -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = error.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }

                    "results_error" -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = error.orEmpty(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }

                    "empty" -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.search_off),
                                    contentDescription = null,
                                    modifier = Modifier.size(56.dp),
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = stringResource(R.string.no_results),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.search_empty_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                )
                                // Recent searches as one-tap chips: the fastest way out of
                                // a search that found nothing.
                                if (recentSearches.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(18.dp))
                                    Text(
                                        text = stringResource(R.string.search_try_recent),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    ) {
                                        recentSearches.take(8).forEach { recent ->
                                            Surface(
                                                onClick = {
                                                    query = recent
                                                    hasSearched = true
                                                    onSearchCommitted(recent)
                                                },
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier.height(34.dp),
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 14.dp),
                                                ) {
                                                    Text(
                                                        text = recent,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "results" -> {
                        val visibleResults = filterResults(allResults, activeFilter)
                        val grouped = remember(visibleResults, activeFilter) {
                            groupResults(visibleResults, activeFilter)
                        }
                        // YouTube-style grid: videos render as cards like the Videos feed,
                        // everything else (hero, channels, playlists) spans the full width.
                        val configuration = LocalConfiguration.current
                        val gridColumns = when {
                            configuration.screenWidthDp >= 550 -> 3
                            else -> 2
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns),
                            state = lazyGridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            grouped.forEachIndexed { sectionIndex, section ->
                                val isHero = section.titleRes == R.string.search_section_top_result
                                if (!isHero) {
                                    item(
                                        key = "section_${sectionIndex}_${section.titleRes}",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        SearchSectionHeader(titleRes = section.titleRes)
                                    }
                                }
                                section.items.forEachIndexed { index, result ->
                                    val isGridVideo = result is YouTubeSearchResultItem.Video && !isHero && gridView
                                    val isListVideo = result is YouTubeSearchResultItem.Video && !isHero && !gridView
                                    item(
                                        key = "s${sectionIndex}:" + result.key() + (if (isHero) "_${index}" else ""),
                                        span = {
                                            if (isGridVideo) GridItemSpan(1)
                                            else if (isListVideo) GridItemSpan(maxLineSpan)
                                            else GridItemSpan(maxLineSpan)
                                        },
                                    ) {
                                        SearchResultRow(
                                            result = result,
                                            isHero = isHero,
                                            isNowPlaying = isCurrentVideoPlaying(
                                                (result as? YouTubeSearchResultItem.Video)?.video?.videoId
                                            ),
                                            gridView = gridView,
                                            onVideoClick = { video ->
                                                VideoPlaybackManager.playWithDetails(
                                                    context = context,
                                                    videoId = video.videoId,
                                                    title = video.title,
                                                    channelName = video.channelName,
                                                    channelId = video.channelId,
                                                    description = video.description,
                                                    viewCountText = video.viewCountText,
                                                    publishedTimeText = video.publishedTimeText,
                                                    thumbnails = video.thumbnails,
                                                    channels = video.channels,
                                                )
                                            },
                                             onChannelClick = { channelId ->
                                                 navController.navigate("youtube_channel/$channelId?ts=${System.currentTimeMillis()}")
                                             },
                                            onPlaylistClick = { playlistId ->
                                                navController.navigate("youtube_browse/$playlistId")
                                            }
                                        )
                                    }
                                }
                            }

                            if (isLoadingMore) {
                                item(
                                    key = "loading_more",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    focusRequester: FocusRequester,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
        placeholder = {
            Text(
                text = stringResource(R.string.search_youtube),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            )
        },
        textStyle = MaterialTheme.typography.bodyMedium,
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.search),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = stringResource(R.string.dismiss),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() })
    )
}

@Composable
private fun SearchFilterBar(
    activeFilter: SearchFilter,
    activeDuration: SearchDuration,
    activeTimeFrame: SearchTimeFrame,
    activeSort: SearchSortBy,
    enabled: Boolean,
    onSelect: (SearchFilter) -> Unit,
    onDurationSelect: (SearchDuration) -> Unit,
    onTimeFrameSelect: (SearchTimeFrame) -> Unit,
    onSortSelect: (SearchSortBy) -> Unit,
    onReset: () -> Unit,
) {
    val activeCount = listOf(
        activeFilter != SearchFilter.All,
        activeDuration != SearchDuration.AnyDuration,
        activeTimeFrame != SearchTimeFrame.AnyTime,
        activeSort != SearchSortBy.Relevance,
    ).count { it }
    val clearFiltersLabel = stringResource(R.string.search_clear_filters)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // One tap clears every filter. Shown only when at least one is on, with
        // the count so the row says why the results look narrowed.
        if (activeCount > 0) {
            Surface(
                onClick = onReset,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .height(34.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = clearFiltersLabel
                    },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(start = 12.dp, end = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.search_active_filters, activeCount),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
        FilterDropdown(
            label = stringResource(activeFilter.labelRes),
            selected = activeFilter != SearchFilter.All,
            enabled = enabled,
        ) {
            SearchFilter.entries.forEach { filter ->
                DropdownMenuItem(
                    text = { Text(stringResource(filter.labelRes)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(filter.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = {
                        if (filter == activeFilter) {
                            Icon(
                                painter = painterResource(R.drawable.radio_button_checked),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    onClick = {
                        onSelect(filter)
                        it.dismiss()
                    },
                )
            }
        }
        FilterDropdown(
            label = stringResource(activeTimeFrame.labelRes),
            selected = activeTimeFrame != SearchTimeFrame.AnyTime,
            enabled = enabled,
        ) {
            SearchTimeFrame.entries.forEach { time ->
                val label = stringResource(time.labelRes)
                DropdownMenuItem(
                    text = { Text(label) },
                    trailingIcon = {
                        if (time == activeTimeFrame) {
                            Icon(
                                painter = painterResource(R.drawable.radio_button_checked),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    onClick = {
                        onTimeFrameSelect(time)
                        it.dismiss()
                    },
                )
            }
        }
        FilterDropdown(
            label = stringResource(activeDuration.labelRes),
            selected = activeDuration != SearchDuration.AnyDuration,
            enabled = enabled,
        ) {
            SearchDuration.entries.forEach { duration ->
                DropdownMenuItem(
                    text = { Text(stringResource(duration.labelRes)) },
                    trailingIcon = {
                        if (duration == activeDuration) {
                            Icon(
                                painter = painterResource(R.drawable.radio_button_checked),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    onClick = {
                        onDurationSelect(duration)
                        it.dismiss()
                    },
                )
            }
        }
        FilterDropdown(
            label = stringResource(activeSort.labelRes),
            selected = activeSort != SearchSortBy.Relevance,
            enabled = enabled,
        ) {
            SearchSortBy.entries.forEach { sort ->
                DropdownMenuItem(
                    text = { Text(stringResource(sort.labelRes)) },
                    trailingIcon = {
                        if (sort == activeSort) {
                            Icon(
                                painter = painterResource(R.drawable.radio_button_checked),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    onClick = {
                        onSortSelect(sort)
                        it.dismiss()
                    },
                )
            }
        }
    }
}

@Composable
private fun FilterDropdown(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    content: @Composable (DropdownMenuState) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        onClick = { if (enabled) expanded = true },
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.height(34.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface
                )
                Icon(
                    painter = painterResource(R.drawable.expand_more),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false },
        modifier = Modifier.widthIn(min = 160.dp)
    ) {
        content(object : DropdownMenuState {
            override fun dismiss() {
                expanded = false
            }
        })
    }
}

private interface DropdownMenuState {
    fun dismiss()
}

private fun filterResults(
    items: List<YouTubeSearchResultItem>,
    filter: SearchFilter,
): List<YouTubeSearchResultItem> = when (filter) {
    SearchFilter.All -> items
    SearchFilter.Videos -> items.filter { it is YouTubeSearchResultItem.Video }
    SearchFilter.Channels -> items.filter { it is YouTubeSearchResultItem.Channel }
    SearchFilter.Playlists -> items.filter { it is YouTubeSearchResultItem.Playlist }
}

private data class SearchSection(
    val titleRes: Int,
    val items: List<YouTubeSearchResultItem>,
)

/**
 * Groups the flat result stream into YouTube-style sections. In "All" the first video
 * becomes the Top result; the rest are grouped by type so the list scans like YouTube's.
 * Filtered views collapse into a single titled section.
 */
private fun groupResults(
    items: List<YouTubeSearchResultItem>,
    filter: SearchFilter,
): List<SearchSection> {
    if (items.isEmpty()) return emptyList()
    return when (filter) {
        SearchFilter.All -> {
            val firstVideo = items.indexOfFirst { it is YouTubeSearchResultItem.Video }
            if (firstVideo < 0) {
                return listOf(SearchSection(R.string.search_section_results, items))
            }
            val top = items[firstVideo]
            val rest = items.filterIndexed { i, _ -> i != firstVideo }
            val sections = mutableListOf<SearchSection>(
                SearchSection(R.string.search_section_top_result, listOf(top)),
            )
            val videos = rest.filterIsInstance<YouTubeSearchResultItem.Video>()
            val channels = rest.filterIsInstance<YouTubeSearchResultItem.Channel>()
            val playlists = rest.filterIsInstance<YouTubeSearchResultItem.Playlist>()
            if (videos.isNotEmpty()) sections += SearchSection(R.string.search_section_videos, videos)
            if (channels.isNotEmpty()) sections += SearchSection(R.string.search_section_channels, channels)
            if (playlists.isNotEmpty()) sections += SearchSection(R.string.search_section_playlists, playlists)
            sections
        }
        SearchFilter.Videos -> listOf(SearchSection(R.string.search_section_videos, items))
        SearchFilter.Channels -> listOf(SearchSection(R.string.search_section_channels, items))
        SearchFilter.Playlists -> listOf(SearchSection(R.string.search_section_playlists, items))
    }
}

@Composable
private fun SearchSectionHeader(titleRes: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 4.dp, height = 16.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun YouTubeSearchResultItem.key(): String =
    when (this) {
        is YouTubeSearchResultItem.Video -> "video:${video.videoId}"
        is YouTubeSearchResultItem.Channel -> "channel:$channelId"
        is YouTubeSearchResultItem.Playlist -> "playlist:$playlistId"
    }

@Composable
private fun SearchSkeleton() {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(6) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(150.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .shimmer()
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .shimmer()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .shimmer()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .shimmer()
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    suggestion: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.search),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = suggestion,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(
            painter = painterResource(R.drawable.navigate_next),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
        )
    }
}

@Composable
private fun RecentSearchRow(
    query: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.history),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = query,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onDelete) {
            Icon(
                painter = painterResource(R.drawable.delete),
                contentDescription = stringResource(R.string.delete),
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            )
        }
    }
}


@Composable
private fun SearchResultRow(
    result: YouTubeSearchResultItem,
    isHero: Boolean,
    isNowPlaying: Boolean,
    gridView: Boolean,
    onVideoClick: (YouTubeVideoItem) -> Unit,
    onChannelClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
) {
    when (result) {
        is YouTubeSearchResultItem.Video -> if (isHero) SearchHeroVideoCard(
            video = result.video,
            isNowPlaying = isNowPlaying,
            onClick = { onVideoClick(result.video) },
            onChannelClick = onChannelClick
        ) else if (gridView) FeedVideoGridCard(
            video = result.video,
            isNowPlaying = isNowPlaying,
            onClick = { onVideoClick(result.video) },
            onChannelClick = onChannelClick
        ) else FeedVideoListRow(
            video = result.video,
            isNowPlaying = isNowPlaying,
            onClick = { onVideoClick(result.video) },
            onChannelClick = onChannelClick
        )
        is YouTubeSearchResultItem.Channel -> SearchChannelRow(
            channel = result,
            onClick = { onChannelClick(result.channelId) }
        )
        is YouTubeSearchResultItem.Playlist -> SearchPlaylistRow(
            playlist = result,
            onClick = { onPlaylistClick(result.playlistId) }
        )
    }
}

@Composable
private fun SearchHeroVideoCard(
    video: YouTubeVideoItem,
    isNowPlaying: Boolean,
    onClick: () -> Unit,
    onChannelClick: (String) -> Unit,
) {
    var showChannelPicker by remember { mutableStateOf(false) }
    val channels = rememberVideoChannels(video.videoId, video.channels, video.channelName)
    val menuState = LocalMenuState.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            val thumbnailUrl = video.thumbnails.maxByOrNull { it.width ?: 0 }?.url
            if (thumbnailUrl != null) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = video.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .height(56.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                        )
                    )
            )
            if (isNowPlaying) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NowPlayingBars(color = MaterialTheme.colorScheme.onPrimary)
                    Text(
                        text = stringResource(R.string.now_playing),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (video.isLive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFE53935))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.live),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (video.durationText != null) {
                val durationText = video.durationText
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = durationText.orEmpty(),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            // The top result had no menu of its own. Every smaller card has one, so
            // this was the one place a video could not be saved or queued without
            // opening it first.
            Surface(
                onClick = {
                    menuState.show {
                        YouTubeVideoMenu(
                            video = video,
                            channels = channels,
                            onChannelClick = onChannelClick,
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.42f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.more_vert),
                        contentDescription = stringResource(R.string.more_options),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        MarqueeTitle(
            text = video.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        // Views • published at only — the channel name lives in the row below
        // next to its avatar, so it isn't shown twice on the same card.
        Text(
            text = listOfNotNull(
                video.viewCountText?.let { compactViewCount(it) },
                video.publishedTimeText
            ).joinToString(" • "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (video.channelName.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val channelClick: () -> Unit = {
                    if (channels.size > 1) showChannelPicker = true
                    else video.channelId?.let(onChannelClick)
                }
                ChannelAvatarStack(
                    channels = channels,
                    primaryThumbnailUrl = video.channelThumbnailUrl,
                    size = 28.dp,
                    onClick = channelClick,
                )
                Text(
                    text = video.channelName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = channelClick)
                )
            }
        }
    }
    if (showChannelPicker) {
        ChannelPickerDialog(
            channels = channels,
            onDismiss = { showChannelPicker = false },
            onSelect = { channel ->
                showChannelPicker = false
                channel.id?.let(onChannelClick)
            },
            primaryThumbnailUrl = video.channelThumbnailUrl,
        )
    }
}

@Composable
private fun SearchAvatar(
    channelName: String,
    url: String?,
    modifierSize: Int,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .size(modifierSize.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = channelName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun SearchChannelRow(
    channel: YouTubeSearchResultItem.Channel,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val avatar = channel.thumbnails.maxByOrNull { (it.width ?: 0) * (it.height ?: 0) }?.url
            SearchAvatar(channel.title, avatar, 52)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = listOfNotNull(
                        channel.subscriberCountText,
                        channel.videoCountText
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!channel.description.isNullOrBlank()) {
                    val description = channel.description
                    Text(
                        text = description.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.navigate_next),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchPlaylistRow(
    playlist: YouTubeSearchResultItem.Playlist,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(modifier = Modifier.size(96.dp)) {
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .align(Alignment.BottomStart)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            )
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
            val thumb = playlist.thumbnails.maxByOrNull { (it.width ?: 0) * (it.height ?: 0) }?.url
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(12.dp))
                    .shadow(4.dp, RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                if (thumb != null) {
                    AsyncImage(
                        model = thumb,
                        contentDescription = playlist.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.play),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Color.White
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = listOfNotNull(
                    playlist.channelName,
                    playlist.itemCountText
                ).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}