package com.auramusic.desktop

import com.auramusic.desktop.data.AccountRepository
import com.auramusic.desktop.data.AccountSession
import com.auramusic.desktop.data.DiscoveryRepository
import com.auramusic.desktop.data.DownloadsRepository
import com.auramusic.desktop.data.LibraryStore
import com.auramusic.desktop.data.PlayHistoryRepository
import com.auramusic.desktop.data.PlayerController
import com.auramusic.desktop.data.QueueRepository
import com.auramusic.desktop.data.QueueStore
import com.auramusic.desktop.data.SettingsStore
import com.auramusic.desktop.data.YouTubeLibrary
import com.auramusic.desktop.data.toPlaylistItem
import com.auramusic.desktop.data.toSongItem
import com.auramusic.desktop.domain.AppSettings
import com.auramusic.desktop.domain.DiscoverSection
import com.auramusic.desktop.domain.DiscoverTab
import com.auramusic.desktop.domain.DiscoverView
import com.auramusic.desktop.domain.MoodTile
import com.auramusic.desktop.domain.SearchFilter
import com.auramusic.desktop.domain.SimilarTo
import com.auramusic.desktop.navigation.NavController
import com.auramusic.desktop.navigation.Screen
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import com.auramusic.innertube.models.YTItem
import com.auramusic.innertube.PodcastsPage
import com.auramusic.innertube.pages.AlbumPage
import com.auramusic.innertube.pages.ArtistPage
import com.auramusic.innertube.pages.HomePage
import com.auramusic.innertube.pages.PlaylistPage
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
 *  - [nav]     – screen routing
 *  - [player]  – playback + queue
 *  - [music]   – InnerTube browsing / search
 *  - [library] – persistent likes, albums, artists and playlists
 *  - [account] – YouTube Music sign-in
 *  - settings, discovery state and cross-cutting UI state.
 */
class AppState {
    val nav = NavController()

    private val settingsStore = SettingsStore()
    private val libraryStore = LibraryStore()
    private val queueStore = QueueStore()
    val history = PlayHistoryRepository()
    val downloads = DownloadsRepository()
    val accountRepository = AccountRepository()

    private val _settings = MutableStateFlow(settingsStore.load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val discoveryRepo = DiscoveryRepository()

    val player = PlayerController(
        queue = QueueRepository(onChange = { songs, index -> queueStore.save(songs, index) }),
        onSongPlayed = { song ->
            history.record(song)
            refreshPersonalized()
            maybeLoadSimilar()
        },
        autoplayProvider = { seed -> discoveryRepo.radio(seed.id).getOrDefault(emptyList()).filterIsInstance<SongItem>() },
        localPathProvider = { id -> downloads.localPath(id) },
        settings = { _settings.value },
    )

    val music = com.auramusic.desktop.data.MusicRepository()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _account = MutableStateFlow(AccountSession())
    val account: StateFlow<AccountSession> = _account.asStateFlow()

    private val _accountBusy = MutableStateFlow(false)
    val accountBusy: StateFlow<Boolean> = _accountBusy.asStateFlow()

    private val _accountError = MutableStateFlow<String?>(null)
    val accountError: StateFlow<String?> = _accountError.asStateFlow()

    val isSignedIn: Boolean get() = accountRepository.isSignedIn

    private val _libraryLoading = MutableStateFlow(false)
    val libraryLoading: StateFlow<Boolean> = _libraryLoading.asStateFlow()

    private var _remoteLikesLoaded = false

    init {
        accountRepository.restore()
        // Restore the queue from the previous session without starting playback.
        val (songs, index) = queueStore.load()
        if (songs.isNotEmpty()) player.restoreQueue(songs, index)
        player.setVolume(_settings.value.defaultVolume)
        player.applyAudioSettings()
        if (accountRepository.isSignedIn) {
            _account.value = accountRepository.current
            refreshRemoteLibrary()
        }
    }

    // ── Settings ──────────────────────────────────────────────────────────────

    fun updateSettings(update: (AppSettings) -> AppSettings) {
        val next = update(_settings.value)
        _settings.value = next
        settingsStore.save(next)
        player.applyAudioSettings()
    }

    // ── Account ───────────────────────────────────────────────────────────────

    fun signIn(cookie: String) {
        if (_accountBusy.value) return
        _accountBusy.value = true
        _accountError.value = null
        scope.launch {
            accountRepository.signIn(cookie)
                .onSuccess { session ->
                    _account.value = session
                    refreshRemoteLibrary()
                    loadHome()
                }
                .onFailure { _accountError.value = it.message ?: "Sign-in failed" }
            _accountBusy.value = false
        }
    }

    fun signOut() {
        accountRepository.signOut()
        libraryStore.clearRemoteLibrary()
        _account.value = AccountSession()
        _remoteLikesLoaded = false
        loadHome()
    }

    /** Pull liked songs, saved albums/artists and playlists from the account. */
    fun refreshRemoteLibrary() {
        if (!accountRepository.isSignedIn) return
        scope.launch {
            _libraryLoading.value = true
            val likes = YouTubeLibrary.likedSongs()
            likes.onSuccess { libraryStore.mergeRemoteLikes(it) }
            if (!_remoteLikesLoaded) _remoteLikesLoaded = likes.isSuccess

            val playlists = YouTubeLibrary.playlists()
            playlists.onSuccess { libraryStore.setRemotePlaylists(it) }

            YouTubeLibrary.albums().onSuccess { albums ->
                libraryStore.mergeRemoteAlbums(albums)
            }
            YouTubeLibrary.artists().onSuccess { artists ->
                libraryStore.mergeRemoteArtists(artists)
            }
            _libraryLoading.value = false
        }
    }

    // ── Home ──────────────────────────────────────────────────────────────────

    private val _homeSections  = MutableStateFlow<List<HomePage.Section>>(emptyList())
    val homeSections: StateFlow<List<HomePage.Section>> = _homeSections.asStateFlow()

    private val _homeLoading = MutableStateFlow(false)
    val homeLoading: StateFlow<Boolean> = _homeLoading.asStateFlow()

    private val _homeError = MutableStateFlow<String?>(null)
    val homeError: StateFlow<String?> = _homeError.asStateFlow()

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

    private val _homeChips = MutableStateFlow<List<HomePage.Chip>>(emptyList())
    val homeChips: StateFlow<List<HomePage.Chip>> = _homeChips.asStateFlow()

    private val _selectedHomeChip = MutableStateFlow<HomePage.Chip?>(null)
    val selectedHomeChip: StateFlow<HomePage.Chip?> = _selectedHomeChip.asStateFlow()

    private val _homeLoadingMore = MutableStateFlow(false)
    val homeLoadingMore: StateFlow<Boolean> = _homeLoadingMore.asStateFlow()

    private var homeContinuation: String? = null
    private var previousHomeSections: List<HomePage.Section>? = null

    /** Moods and genres shown at the bottom of the home feed, like mobile. */
    private val _homeMoods = MutableStateFlow<List<MoodTile>>(emptyList())
    val homeMoods: StateFlow<List<MoodTile>> = _homeMoods.asStateFlow()

    private val _homePodcasts = MutableStateFlow<List<YTItem>>(emptyList())
    val homePodcasts: StateFlow<List<YTItem>> = _homePodcasts.asStateFlow()

    private val _homeMixes = MutableStateFlow<List<YTItem>>(emptyList())
    val homeMixes: StateFlow<List<YTItem>> = _homeMixes.asStateFlow()

    /** YouTube's own quick picks, used to pad the personalised rows. */
    private var ytQuickPicks: List<SongItem> = emptyList()

    /** Related songs for the latest seed, reused by Quick picks like mobile. */
    private var relatedSongs: List<SongItem> = emptyList()
    private var similarSeedId: String? = null
    private var similarJob: Job? = null

    fun loadHome() {
        if (_homeLoading.value) return
        _homeLoading.value = true
        _homeError.value = null
        scope.launch {
            val hideVideos = _settings.value.hideVideoSongs
            music.getHomePage()
                .onSuccess { page ->
                    _homeChips.value = page.chips.orEmpty()
                    _selectedHomeChip.value = null
                    previousHomeSections = null
                    _homeSections.value = page.filterVideoSongs(hideVideos).sections
                    homeContinuation = page.continuation
                }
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

            // Extra home rows from Explore: podcasts, mixes and moods, like mobile.
            val moods = async { discoveryRepo.moods().getOrDefault(emptyList()) }
            val podcasts = async { discoveryRepo.podcasts().getOrDefault(emptyList()) }
            val mixes = async { discoveryRepo.mixes(hideVideos).getOrDefault(emptyList()) }
            _homeMoods.value = moods.await()
            _homePodcasts.value = podcasts.await()
                .flatMap { it.items }
                .distinctBy { it.id }
                .take(10)
            _homeMixes.value = mixes.await()
                .flatMap { it.items }
                .distinctBy { it.id }
                .take(10)

            loadCommunityPlaylists()
            _homeLoading.value = false
        }
    }

    /** Append the next page of the YouTube home feed. */
    fun loadMoreHome() {
        val continuation = homeContinuation ?: return
        if (_homeLoadingMore.value) return
        _homeLoadingMore.value = true
        scope.launch {
            val hideVideos = _settings.value.hideVideoSongs
            music.getHomePage(continuation = continuation)
                .onSuccess { page ->
                    val existingTitles = _homeSections.value.map { it.title }.toSet()
                    val newSections = page.filterVideoSongs(hideVideos)
                        .sections
                        .filter { it.title !in existingTitles }
                    _homeSections.value = _homeSections.value + newSections
                    homeContinuation = page.continuation
                }
            _homeLoadingMore.value = false
        }
    }

    /** Select a home chip (mood filter). Tapping the same chip returns to the default feed. */
    fun selectHomeChip(chip: HomePage.Chip) {
        val current = _selectedHomeChip.value
        if (current != null && current.title == chip.title) {
            previousHomeSections?.let { _homeSections.value = it }
            previousHomeSections = null
            _selectedHomeChip.value = null
            return
        }
        if (current == null) previousHomeSections = _homeSections.value
        scope.launch {
            val hideVideos = _settings.value.hideVideoSongs
            music.getHomePage(params = chip.endpoint?.params)
                .onSuccess { page ->
                    _homeSections.value = page.filterVideoSongs(hideVideos).sections
                    homeContinuation = page.continuation
                    _selectedHomeChip.value = chip
                }
        }
    }

    fun resetHomeFilters() {
        val current = _selectedHomeChip.value ?: return
        if (current.title.isNotEmpty()) selectHomeChip(current)
    }

    /** Recomputes the history-based rows without re-fetching the YouTube feed. */
    private fun refreshPersonalized() = rebuildPersonalized()

    /** Clear local listening history (Privacy setting). */
    fun clearListeningHistory() {
        history.clear()
        rebuildPersonalized()
        _similarTo.value = null
    }

    // ── Downloads ─────────────────────────────────────────────────────────────

    /** Download [song] for offline playback. */
    fun downloadSong(song: SongItem) {
        scope.launch { downloads.download(song) }
    }

    fun deleteDownload(songId: String) = downloads.delete(songId)

    private fun rebuildPersonalized(fallback: List<SongItem>? = null) {
        if (!fallback.isNullOrEmpty()) ytQuickPicks = fallback

        // Keep listening — mobile's heavy rotation: the most-played songs, minus
        // the very top ones.  A freshly played track therefore can't push the
        // whole row around (mobile fetches this with `offset = 5`).
        _keepListening.value = history
            .mostPlayed(limit = 15, skip = 5)
            .shuffled()
            .take(12)

        _forgottenFavorites.value = history.forgotten(12)
        rebuildQuickPicks()
    }

    /**
     * Quick picks and speed dial, matching the mobile app:
     *  – Quick picks mixes one representative song per album, forgotten
     *    favourites, YouTube's related songs and (for a fresh library) the home
     *    feed, so it never collapses onto whatever track is playing.
     *  – Speed dial interleaves Keep listening and Quick picks; the desktop has
     *    no pinned items yet, but both rows still contribute.
     */
    private fun rebuildQuickPicks() {
        val quick = (
            history.mostPlayedByAlbum(20) +
                history.forgotten(8) +
                relatedSongs +
                ytQuickPicks
        )
            .distinctBy { it.id }
            .shuffled()
            .take(20)
        _quickPicks.value = quick

        val mixed = LinkedHashMap<String, SongItem>()
        val rows = listOf(_keepListening.value, quick)
        for (i in 0 until (rows.maxOfOrNull { it.size } ?: 0)) {
            rows.forEach { row -> row.getOrNull(i)?.let { mixed.putIfAbsent(it.id, it) } }
        }
        _speedDial.value = mixed.values.take(18)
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
                    relatedSongs = songs
                    _similarTo.value = SimilarTo(
                        title = seed.artists.firstOrNull()?.name ?: seed.title,
                        songs = songs,
                    )
                    rebuildQuickPicks()
                }
            }
        }
    }

    private suspend fun loadCommunityPlaylists() {
        // Mobile seeds this row from the most-played artists *and* songs.
        val artistSeeds = history.topArtistIds(3)
        val songSeeds = history.mostPlayed(2)
        if (artistSeeds.isEmpty() && songSeeds.isEmpty()) {
            _communityPlaylists.value = emptyList()
            return
        }
        val found = coroutineScope {
            artistSeeds.map { id ->
                async { music.getCommunityPlaylists(id).getOrDefault(emptyList()) }
            } + songSeeds.map { song ->
                async { music.getCommunityPlaylistsForSong(song.id).getOrDefault(emptyList()) }
            }
        }.awaitAll()
        _communityPlaylists.value = found.flatten().distinctBy { it.id }.take(12)
    }

    // ── Discovery ─────────────────────────────────────────────────────────────

    private val _discoverTab = MutableStateFlow(DiscoverTab.EXPLORE)
    val discoverTab: StateFlow<DiscoverTab> = _discoverTab.asStateFlow()

    private val _discover = MutableStateFlow(DiscoverView())
    val discover: StateFlow<DiscoverView> = _discover.asStateFlow()

    private val discoverCache = mutableMapOf<DiscoverTab, DiscoverView>()

    private val _moodSections = MutableStateFlow<List<DiscoverSection>>(emptyList())
    val moodSections: StateFlow<List<DiscoverSection>> = _moodSections.asStateFlow()

    private val _moodLoading = MutableStateFlow(false)
    val moodLoading: StateFlow<Boolean> = _moodLoading.asStateFlow()

    private val _moodTitle = MutableStateFlow("")
    val moodTitle: StateFlow<String> = _moodTitle.asStateFlow()

    fun selectDiscoverTab(tab: DiscoverTab, force: Boolean = false) {
        _discoverTab.value = tab
        if (!force) {
            discoverCache[tab]?.let {
                _discover.value = it
                return
            }
        }
        loadDiscover(tab)
    }

    fun loadDiscover(tab: DiscoverTab = _discoverTab.value) {
        val active = _discover.value
        if (active.loading && active.tab == tab) return
        _discover.value = DiscoverView(tab = tab, loading = true)
        scope.launch {
            val hideVideos = _settings.value.hideVideoSongs
            val view = when (tab) {
                DiscoverTab.EXPLORE -> discoveryRepo.explore(hideVideos).fold(
                    onSuccess = { DiscoverView(tab, sections = it) },
                    onFailure = { DiscoverView(tab, error = it.message ?: "Could not load Explore") },
                )
                DiscoverTab.CHARTS -> discoveryRepo.charts(hideVideos).fold(
                    onSuccess = { DiscoverView(tab, sections = it) },
                    onFailure = { DiscoverView(tab, error = it.message ?: "Could not load charts") },
                )
                DiscoverTab.TOP -> discoveryRepo.top100(_settings.value.chartsCountry, hideVideos).fold(
                    onSuccess = { DiscoverView(tab, top = it) },
                    onFailure = { DiscoverView(tab, error = it.message ?: "Could not load Top 100") },
                )
                DiscoverTab.MOODS -> discoveryRepo.moods().fold(
                    onSuccess = { DiscoverView(tab, moods = it) },
                    onFailure = { DiscoverView(tab, error = it.message ?: "Could not load moods") },
                )
                DiscoverTab.NEW_RELEASES -> discoveryRepo.newReleases().fold(
                    onSuccess = { DiscoverView(tab, albums = it) },
                    onFailure = { DiscoverView(tab, error = it.message ?: "Could not load new releases") },
                )
                DiscoverTab.MIXES -> discoveryRepo.mixes(hideVideos).fold(
                    onSuccess = { DiscoverView(tab, sections = it) },
                    onFailure = { DiscoverView(tab, error = it.message ?: "Could not load mixes") },
                )
                DiscoverTab.PODCASTS -> discoveryRepo.podcasts().fold(
                    onSuccess = { DiscoverView(tab, sections = it) },
                    onFailure = { DiscoverView(tab, error = it.message ?: "Could not load podcasts") },
                )
                DiscoverTab.HISTORY -> if (!accountRepository.isSignedIn) {
                    DiscoverView(tab, error = "Sign in to see your YouTube Music history")
                } else {
                    discoveryRepo.remoteHistory().fold(
                        onSuccess = { DiscoverView(tab, sections = it) },
                        onFailure = { DiscoverView(tab, error = it.message ?: "Could not load history") },
                    )
                }
            }
            discoverCache[tab] = view
            if (_discoverTab.value == tab) _discover.value = view
        }
    }

    fun openMood(mood: MoodTile) {
        _moodTitle.value = mood.title
        _moodSections.value = emptyList()
        _moodLoading.value = true
        nav.navigate(Screen.MoodDetail(mood))
        scope.launch {
            discoveryRepo.moodContent(mood.browseId, mood.params)
                .onSuccess { _moodSections.value = it }
                .onFailure { _moodSections.value = emptyList() }
            _moodLoading.value = false
        }
    }

    fun setChartsCountry(country: String) {
        updateSettings { it.copy(chartsCountry = country) }
        if (_discoverTab.value == DiscoverTab.TOP) loadDiscover(DiscoverTab.TOP)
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

    // ── Library ───────────────────────────────────────────────────────────────

    val likedSongs: StateFlow<List<SongItem>> get() = libraryStore.likedSongs
    val likedSongIds: StateFlow<Set<String>> get() = libraryStore.likedSongIds
    val savedAlbums: StateFlow<List<AlbumItem>> get() = libraryStore.albums
    val savedArtists: StateFlow<List<ArtistItem>> get() = libraryStore.artists
    val playlists: StateFlow<List<com.auramusic.desktop.data.StoredPlaylist>> get() = libraryStore.playlists

    fun isLiked(songId: String): Boolean = libraryStore.isLiked(songId)

    fun toggleLike(song: SongItem) {
        val nowLiked = libraryStore.toggleLike(song)
        if (accountRepository.isSignedIn) {
            scope.launch {
                runCatching { YouTubeLibrary.setLiked(song.id, nowLiked) }
            }
        }
    }

    fun toggleSaveAlbum(album: AlbumItem): Boolean {
        val saved = libraryStore.toggleAlbum(album)
        if (accountRepository.isSignedIn) {
            scope.launch { runCatching { YouTubeLibrary.setAlbumSaved(album.playlistId, saved) } }
        }
        return saved
    }

    fun toggleSaveArtist(artist: ArtistItem): Boolean {
        val saved = libraryStore.toggleArtist(artist)
        if (accountRepository.isSignedIn) {
            scope.launch { runCatching { YouTubeLibrary.setArtistSaved(artist.channelId ?: artist.id, saved) } }
        }
        return saved
    }

    // ── Local playlists ───────────────────────────────────────────────────────

    fun createPlaylist(title: String) {
        libraryStore.createPlaylist(title)
    }

    fun renamePlaylist(id: String, title: String) = libraryStore.renamePlaylist(id, title)

    fun deletePlaylist(id: String) {
        libraryStore.deletePlaylist(id)
        if (nav.current is Screen.PlaylistDetail && (nav.current as Screen.PlaylistDetail).playlist.id == id) {
            nav.back()
        }
    }

    fun addToPlaylist(playlistId: String, song: SongItem) {
        libraryStore.addToPlaylist(playlistId, song)
        val playlist = libraryStore.playlist(playlistId) ?: return
        if (!playlist.isLocal && accountRepository.isSignedIn) {
            scope.launch { runCatching { YouTubeLibrary.addToPlaylist(playlistId, song.id) } }
        }
    }

    fun removeFromPlaylist(playlistId: String, songId: String) {
        libraryStore.removeFromPlaylist(playlistId, songId)
    }

    /** Open a playlist from the library, loading local tracks straight from disk. */
    fun openLibraryPlaylist(playlist: com.auramusic.desktop.data.StoredPlaylist) {
        val local = libraryStore.playlist(playlist.id) ?: playlist
        _detailSongs.value = local.songs.map { it.toSongItem() }
        _detailLoading.value = false
        _detailError.value = null
        nav.navigate(Screen.PlaylistDetail(local.toPlaylistItem()))
    }

    // ── Queue panel visibility ────────────────────────────────────────────────

    private val _queuePanelOpen = MutableStateFlow(false)
    val queuePanelOpen: StateFlow<Boolean> = _queuePanelOpen.asStateFlow()

    fun toggleQueuePanel() { _queuePanelOpen.value = !_queuePanelOpen.value }
    fun openQueuePanel()   { _queuePanelOpen.value = true }
    fun closeQueuePanel()  { _queuePanelOpen.value = false }

    // ── Detail pages ──────────────────────────────────────────────────────────

    private val _detailSongs = MutableStateFlow<List<SongItem>>(emptyList())
    val detailSongs: StateFlow<List<SongItem>> = _detailSongs.asStateFlow()

    private val _detailLoading = MutableStateFlow(false)
    val detailLoading: StateFlow<Boolean> = _detailLoading.asStateFlow()

    private val _detailError = MutableStateFlow<String?>(null)
    val detailError: StateFlow<String?> = _detailError.asStateFlow()

    private val _albumDetail = MutableStateFlow<AlbumPage?>(null)
    val albumDetail: StateFlow<AlbumPage?> = _albumDetail.asStateFlow()

    private val _artistPage = MutableStateFlow<ArtistPage?>(null)
    val artistPage: StateFlow<ArtistPage?> = _artistPage.asStateFlow()

    private val _playlistDetail = MutableStateFlow<PlaylistPage?>(null)
    val playlistDetail: StateFlow<PlaylistPage?> = _playlistDetail.asStateFlow()

    /** Liked songs by [artistId] — the mobile artist page's local song shelf. */
    fun librarySongsByArtist(artistId: String): List<SongItem> =
        libraryStore.likedSongs.value.filter { song -> song.artists.any { it.id == artistId } }

    /** Saved albums by [artistId] — the mobile artist page's local album shelf. */
    fun libraryAlbumsByArtist(artistId: String): List<AlbumItem> =
        libraryStore.albums.value.filter { album ->
            album.artists.orEmpty().any { it.id == artistId }
        }

    fun openAlbum(album: AlbumItem) {
        _detailSongs.value = emptyList()
        _albumDetail.value = null
        _detailLoading.value = true
        _detailError.value = null
        nav.navigate(Screen.AlbumDetail(album))
        scope.launch {
            music.getAlbumPage(album.browseId)
                .onSuccess { page ->
                    _albumDetail.value = page
                    _detailSongs.value = page.songs
                }
                .onFailure { error ->
                    _detailError.value = "Could not load album: ${error.message}"
                    music.getAlbumSongs(album.browseId)
                        .onSuccess { _detailSongs.value = it }
                }
            _detailLoading.value = false
        }
    }

    fun openPlaylist(playlist: PlaylistItem) {
        _detailSongs.value = emptyList()
        _playlistDetail.value = null
        _detailLoading.value = true
        _detailError.value = null
        nav.navigate(Screen.PlaylistDetail(playlist))
        scope.launch {
            music.getPlaylistPage(playlist.id)
                .onSuccess { page ->
                    _playlistDetail.value = page
                    _detailSongs.value = page.songs
                }
                .onFailure { error ->
                    _detailError.value = "Could not load playlist: ${error.message}"
                    music.getPlaylistSongs(playlist.id)
                        .onSuccess { _detailSongs.value = it }
                }
            _detailLoading.value = false
        }
    }

    fun openArtist(artist: ArtistItem) {
        _detailSongs.value = emptyList()
        _artistPage.value = null
        _detailLoading.value = true
        _detailError.value = null
        nav.navigate(Screen.ArtistDetail(artist))
        scope.launch {
            music.getArtistPage(artist.id)
                .onSuccess { page ->
                    _artistPage.value = page
                    _detailSongs.value = page.sections
                        .flatMap { it.items }
                        .filterIsInstance<SongItem>()
                }
                .onFailure { error ->
                    _detailError.value = "Could not load artist: ${error.message}"
                    music.getArtistSongs(artist.id)
                        .onSuccess { items ->
                            _detailSongs.value = items.filterIsInstance<SongItem>()
                        }
                }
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

    // ── Radio ─────────────────────────────────────────────────────────────────

    private val _radioLoading = MutableStateFlow(false)
    val radioLoading: StateFlow<Boolean> = _radioLoading.asStateFlow()

    /** Start a YouTube radio station seeded by [song]. */
    fun startRadio(song: SongItem) {
        if (_radioLoading.value) return
        _radioLoading.value = true
        scope.launch {
            val items = discoveryRepo.radio(song.id)
                .getOrDefault(emptyList())
                .filterIsInstance<SongItem>()
            _radioLoading.value = false
            if (items.isEmpty()) {
                playAll(listOf(song))
            } else {
                player.startRadio(items, song)
            }
        }
    }

    /** Artist radio from the artist's own page endpoint. */
    fun startArtistRadio(artist: ArtistItem) {
        scope.launch {
            val songs = music.getArtistSongs(artist.id)
                .getOrDefault(emptyList())
                .filterIsInstance<SongItem>()
            if (songs.isEmpty()) return@launch
            startRadio(songs.first())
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
