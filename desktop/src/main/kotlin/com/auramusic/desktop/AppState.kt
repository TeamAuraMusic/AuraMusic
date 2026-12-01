package com.auramusic.desktop

import com.auramusic.desktop.data.MusicRepository
import com.auramusic.desktop.data.PlayHistoryRepository
import com.auramusic.desktop.data.PlayerController
import com.auramusic.desktop.domain.AppSettings
import com.auramusic.desktop.domain.SearchFilter
import com.auramusic.desktop.domain.SimilarTo
import com.auramusic.desktop.navigation.NavController
import com.auramusic.desktop.navigation.Screen
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import com.auramusic.innertube.models.YTItem
import com.auramusic.innertube.pages.HomePage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Root state holder for the AuraMusic Desktop app.
 *
 * Every screen receives this via LocalAppState.  It owns:
 *  - [nav]    – screen routing
 *  - [player] – playback + queue
 *  - [music]  – InnerTube browsing / search
 *  - Settings and cross-cutting UI state.
 */
class AppState {
    val nav     = NavController()
    val history = PlayHistoryRepository()
    val player  = PlayerController(onSongPlayed = { song ->
        history.record(song)
        refreshPersonalized()
        maybeLoadSimilar()
    })
    val music   = MusicRepository()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // ── Settings ──────────────────────────────────────────────────────────────

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun updateSettings(update: (AppSettings) -> AppSettings) {
        _settings.value = update(_settings.value)
    }

    // ── Home ──────────────────────────────────────────────────────────────────

    private val _homeSections  = MutableStateFlow<List<HomePage.Section>>(emptyList())
    val homeSections: StateFlow<List<HomePage.Section>> = _homeSections.asStateFlow()

    private val _homeLoading = MutableStateFlow(false)
    val homeLoading: StateFlow<Boolean> = _homeLoading.asStateFlow()

    private val _homeError = MutableStateFlow<String?>(null)
    val homeError: StateFlow<String?> = _homeError.asStateFlow()

    // ── Personalised home rows (mirrors the mobile home screen) ───────────────

    private val _quickPicks = MutableStateFlow<List<SongItem>>(emptyList())
    val quickPicks: StateFlow<List<SongItem>> = _quickPicks.asStateFlow()

    private val _keepListening = MutableStateFlow<List<SongItem>>(emptyList())
    val keepListening: StateFlow<List<SongItem>> = _keepListening.asStateFlow()

    private val _forgottenFavorites = MutableStateFlow<List<SongItem>>(emptyList())
    val forgottenFavorites: StateFlow<List<SongItem>> = _forgottenFavorites.asStateFlow()

    private val _speedDial = MutableStateFlow<List<SongItem>>(emptyList())
    val speedDial: StateFlow<List<SongItem>> = _speedDial.asStateFlow()

    private val _similarTo = MutableStateFlow<SimilarTo?>(null)
    val similarTo: StateFlow<SimilarTo?> = _similarTo.asStateFlow()

    private val _communityPlaylists = MutableStateFlow<List<PlaylistItem>>(emptyList())
    val communityPlaylists: StateFlow<List<PlaylistItem>> = _communityPlaylists.asStateFlow()

    /** YouTube's own quick picks, used to pad the personalised rows. */
    private var ytQuickPicks: List<SongItem> = emptyList()
    private var similarSeedId: String? = null
    private var similarJob: Job? = null

    fun loadHome() {
        if (_homeLoading.value) return
        _homeLoading.value = true
        _homeError.value = null
        scope.launch {
            music.getHomeSections()
                .onSuccess { _homeSections.value = it }
                .onFailure {
                    _homeError.value = "Could not load home: ${it.message}"
                }
            val feedQuickPicks = _homeSections.value
                .flatMap { it.items }
                .filterIsInstance<SongItem>()
                .distinctBy { it.id }
                .take(20)
            rebuildPersonalized(feedQuickPicks)
            maybeLoadSimilar(force = true)
            loadCommunityPlaylists()
            _homeLoading.value = false
        }
    }

    /** Recomputes the history-based rows without re-fetching the YouTube feed. */
    private fun refreshPersonalized() = rebuildPersonalized()

    private fun rebuildPersonalized(fallback: List<SongItem>? = null) {
        if (!fallback.isNullOrEmpty()) ytQuickPicks = fallback
        val keep = history.recent(12)
        val quick = (history.mostPlayed(20) + ytQuickPicks).distinctBy { it.id }.take(20)
        _keepListening.value = keep
        _quickPicks.value = quick
        _forgottenFavorites.value = history.forgotten(12)
        _speedDial.value = (keep + quick).distinctBy { it.id }.take(12)
    }

    private fun maybeLoadSimilar(force: Boolean = false) {
        val seed = history.mostRecent()
        if (seed == null) {
            _similarTo.value = null
            similarSeedId = null
            return
        }
        if (!force && seed.id == similarSeedId) return
        similarSeedId = seed.id
        similarJob?.cancel()
        similarJob = scope.launch {
            music.getSimilarSongs(seed.id).onSuccess { songs ->
                if (songs.isNotEmpty()) {
                    _similarTo.value = SimilarTo(
                        title = seed.artists.firstOrNull()?.name ?: seed.title,
                        songs = songs,
                    )
                }
            }
        }
    }

    private suspend fun loadCommunityPlaylists() {
        val seeds = history.topArtistIds(3)
        if (seeds.isEmpty()) {
            _communityPlaylists.value = emptyList()
            return
        }
        val found = coroutineScope {
            seeds.map { id ->
                async { music.getCommunityPlaylists(id).getOrDefault(emptyList()) }
            }.awaitAll()
        }
        _communityPlaylists.value = found.flatten().distinctBy { it.id }.take(12)
    }

    // ── Search ────────────────────────────────────────────────────────────────

    private val _searchQuery   = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchFilter  = MutableStateFlow(SearchFilter.SONGS)
    val searchFilter: StateFlow<SearchFilter> = _searchFilter.asStateFlow()

    private val _searchResults = MutableStateFlow<List<YTItem>>(emptyList())
    val searchResults: StateFlow<List<YTItem>> = _searchResults.asStateFlow()

    private val _searchLoading = MutableStateFlow(false)
    val searchLoading: StateFlow<Boolean> = _searchLoading.asStateFlow()

    private val _searchError   = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError.asStateFlow()

    private val _suggestions   = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    fun onSearchQueryChange(value: String) {
        _searchQuery.value = value
        if (value.length >= 2) loadSuggestions(value)
        else _suggestions.value = emptyList()
    }

    fun setSearchFilter(filter: SearchFilter) {
        _searchFilter.value = filter
        val q = _searchQuery.value.trim()
        if (q.isNotEmpty()) search(q)
    }

    fun search(query: String = _searchQuery.value.trim()) {
        if (query.isEmpty()) return
        _searchQuery.value = query
        _searchLoading.value = true
        _searchError.value = null
        _suggestions.value = emptyList()
        scope.launch {
            music.search(query, _searchFilter.value)
                .onSuccess { _searchResults.value = it }
                .onFailure { _searchError.value = "Search failed: ${it.message}" }
            _searchLoading.value = false
        }
    }

    private fun loadSuggestions(query: String) {
        scope.launch {
            music.searchSuggestions(query)
                .onSuccess { _suggestions.value = it }
                .onFailure { /* non-critical */ }
        }
    }

    // ── Library (session-only; no Room on desktop yet) ────────────────────────

    private val _likedSongIds = MutableStateFlow<Set<String>>(emptySet())
    val likedSongIds: StateFlow<Set<String>> = _likedSongIds.asStateFlow()

    fun toggleLike(song: SongItem) {
        val set = _likedSongIds.value
        _likedSongIds.value = if (song.id in set) set - song.id else set + song.id
    }

    fun isLiked(songId: String): Boolean = songId in _likedSongIds.value

    // ── Queue panel visibility ────────────────────────────────────────────────

    private val _queuePanelOpen = MutableStateFlow(false)
    val queuePanelOpen: StateFlow<Boolean> = _queuePanelOpen.asStateFlow()

    fun toggleQueuePanel() { _queuePanelOpen.value = !_queuePanelOpen.value }
    fun closeQueuePanel()  { _queuePanelOpen.value = false }

    // ── Detail pages ──────────────────────────────────────────────────────────

    private val _detailSongs   = MutableStateFlow<List<SongItem>>(emptyList())
    val detailSongs: StateFlow<List<SongItem>> = _detailSongs.asStateFlow()

    private val _detailLoading = MutableStateFlow(false)
    val detailLoading: StateFlow<Boolean> = _detailLoading.asStateFlow()

    private val _detailError   = MutableStateFlow<String?>(null)
    val detailError: StateFlow<String?> = _detailError.asStateFlow()

    fun openAlbum(album: AlbumItem) {
        _detailSongs.value = emptyList()
        _detailLoading.value = true
        _detailError.value = null
        nav.navigate(Screen.AlbumDetail(album))
        scope.launch {
            music.getAlbumSongs(album.browseId)
                .onSuccess { _detailSongs.value = it }
                .onFailure { _detailError.value = "Could not load album: ${it.message}" }
            _detailLoading.value = false
        }
    }

    fun openPlaylist(playlist: PlaylistItem) {
        _detailSongs.value = emptyList()
        _detailLoading.value = true
        _detailError.value = null
        nav.navigate(Screen.PlaylistDetail(playlist))
        scope.launch {
            music.getPlaylistSongs(playlist.id)
                .onSuccess { _detailSongs.value = it }
                .onFailure { _detailError.value = "Could not load playlist: ${it.message}" }
            _detailLoading.value = false
        }
    }

    fun openArtist(artist: ArtistItem) {
        _detailSongs.value = emptyList()
        _detailLoading.value = true
        _detailError.value = null
        nav.navigate(Screen.ArtistDetail(artist))
        scope.launch {
            music.getArtistSongs(artist.id)
                .onSuccess { items ->
                    _detailSongs.value = items.filterIsInstance<SongItem>()
                }
                .onFailure { _detailError.value = "Could not load artist: ${it.message}" }
            _detailLoading.value = false
        }
    }

    /** Open whatever collection a mixed row (search/carousel) represents. */
    fun openItem(item: YTItem) {
        when (item) {
            is AlbumItem    -> openAlbum(item)
            is ArtistItem   -> openArtist(item)
            is PlaylistItem -> openPlaylist(item)
            else            -> Unit
        }
    }

    // ── Convenience ───────────────────────────────────────────────────────────

    /** Add to queue then start playing if nothing is currently loaded. */
    fun playSong(song: SongItem) {
        val q = player.queue
        q.addToQueue(song)
        val item = q.queue.value.lastOrNull() ?: return
        // If nothing is playing yet, start this track immediately
        if (!player.playerState.value.hasTrack) {
            q.setCurrent(item.queueId)
            player.playQueueItem(item)
        }
    }

    /** Replace queue entirely and start from startIndex. */
    fun playAll(songs: List<SongItem>, startIndex: Int = 0) {
        player.playAll(songs, startIndex)
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    fun close() {
        player.close()
        scope.cancel()
    }
}