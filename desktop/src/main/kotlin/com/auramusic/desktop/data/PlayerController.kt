package com.auramusic.desktop.data

import com.auramusic.desktop.domain.AppSettings
import com.auramusic.desktop.domain.PlayerState
import com.auramusic.desktop.domain.QueueItem
import com.auramusic.desktop.domain.RepeatMode
import com.auramusic.desktop.mpv.MpvPlayer
import com.auramusic.innertube.NewPipeExtractor
import com.auramusic.innertube.models.SongItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owns the MpvPlayer instance plus the QueueRepository.
 * Exposes a single [playerState] StateFlow that the UI observes.
 */
class PlayerController(
    val queue: QueueRepository = QueueRepository(),
    /** Called whenever a track starts; the app uses it to record listening history. */
    private val onSongPlayed: (SongItem) -> Unit = {},
    /** Fetches the next batch for continuous playback when the queue runs out. */
    private val autoplayProvider: suspend (SongItem) -> List<SongItem> = { emptyList() },
    /** Current settings; read lazily so toggles apply without rebuilding the controller. */
    private val settings: () -> AppSettings = { AppSettings() },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val mpv = MpvPlayer()

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private val _shuffle = MutableStateFlow(false)
    private val _repeat  = MutableStateFlow(RepeatMode.OFF)

    /** Milliseconds left on the sleep timer, or 0 when it is off. */
    private val _sleepRemainingMs = MutableStateFlow(0L)
    val sleepRemainingMs: StateFlow<Long> = _sleepRemainingMs.asStateFlow()

    /** True while a radio batch is being appended after the queue ended. */
    private val _autoplayLoading = MutableStateFlow(false)
    val autoplayLoading: StateFlow<Boolean> = _autoplayLoading.asStateFlow()

    private var resolveJob: Job? = null
    private var sleepJob: Job? = null
    private var autoplayJob: Job? = null
    private val autoplayTicket = AtomicBoolean(false)

    private var sponsorSegments: List<SponsorBlock.Segment> = emptyList()
    private var skippedUntil: Double = 0.0

    init {
        // Merge mpv properties into PlayerState
        scope.launch {
            combine(
                mpv.isPlaying,
                mpv.position,
                mpv.duration,
                mpv.error,
                _shuffle,
            ) { playing, pos, dur, err, shuffle ->
                // Auto-advance when track ends (position >= duration - 0.5s and was playing)
                if (dur > 0.0 && pos >= dur - 0.5 && playing) {
                    launch { handleTrackEnd() }
                }
                _playerState.value.copy(
                    isPlaying = playing,
                    position  = pos,
                    duration  = dur,
                    error     = err,
                    shuffleEnabled = shuffle,
                )
            }.collectLatest { state ->
                _playerState.value = state
            }
        }

        scope.launch {
            _repeat.collect { mode ->
                _playerState.value = _playerState.value.copy(repeatMode = mode)
            }
        }

        // SponsorBlock: skip non-music / sponsor segments as the playhead reaches them.
        scope.launch {
            mpv.position.collect { position ->
                if (!settings().sponsorBlock || sponsorSegments.isEmpty()) return@collect
                val segment = sponsorSegments.firstOrNull { position >= it.start && position < it.end - 0.3 }
                    ?: return@collect
                if (segment.end <= skippedUntil) return@collect
                skippedUntil = segment.end
                mpv.seekTo(segment.end)
            }
        }
    }

    // ── Playback ──────────────────────────────────────────────────────────────

    /**
     * Start playing [song] immediately, replacing whatever is loaded.
     * Resolves the stream URL in the background.
     */
    fun play(song: SongItem) {
        runCatching { onSongPlayed(song) }
        resolveJob?.cancel()
        sponsorSegments = emptyList()
        skippedUntil = 0.0
        if (settings().sponsorBlock) {
            scope.launch {
                sponsorSegments = withContext(Dispatchers.IO) { SponsorBlock.fetch(song.id) }
            }
        }
        _playerState.value = _playerState.value.copy(isLoading = true, error = null)
        resolveJob = scope.launch {
            val url = withContext(Dispatchers.IO) {
                runCatching {
                    NewPipeExtractor.getStreamInfo(song.id)
                        ?.audioStreams
                        ?.maxByOrNull { it.bitrate }
                        ?.content
                }.getOrNull()
            }
            if (url.isNullOrBlank()) {
                _playerState.value = _playerState.value.copy(
                    isLoading = false,
                    error = "Could not resolve stream for \"${song.title}\""
                )
            } else {
                mpv.play(url, song.title)
                applyAudioSettings()
                _playerState.value = _playerState.value.copy(isLoading = false)
            }
        }
    }

    /** Play a specific [QueueItem] from the queue. */
    fun playQueueItem(item: QueueItem) {
        queue.setCurrent(item.queueId)
        _playerState.value = _playerState.value.copy(currentItem = item)
        play(item.song)
    }

    /** Play a list of songs, replacing the queue. */
    fun playAll(songs: List<SongItem>, startIndex: Int = 0) {
        queue.setQueue(songs, startIndex)
        queue.currentItem?.let { playQueueItem(it) }
    }

    fun togglePause() = mpv.togglePause()
    fun stop() { mpv.stop(); _playerState.value = PlayerState() }

    fun seekTo(seconds: Double) {
        mpv.seekTo(seconds)
    }

    fun seekBy(seconds: Int) = mpv.seekBy(seconds)

    fun setVolume(percent: Int) {
        mpv.setVolume(percent)
        _playerState.value = _playerState.value.copy(volume = percent)
    }

    /** Re-apply the equalizer / normalisation / silence-skip chain. */
    fun applyAudioSettings() {
        val current = settings()
        mpv.applyAudioFilters(
            equalizerEnabled = current.equalizerEnabled,
            bands = current.equalizerBands,
            normalize = current.audioNormalize,
            skipSilence = current.skipSilence,
        )
    }

    fun skipNext() {
        val item = when (_repeat.value) {
            RepeatMode.ONE -> queue.currentItem
            else           -> queue.next(shuffle = _shuffle.value)
        } ?: return
        _playerState.value = _playerState.value.copy(currentItem = item)
        play(item.song)
    }

    fun skipPrevious() {
        // If more than 3s in, restart; otherwise go back
        if ((_playerState.value.position) > 3.0) {
            mpv.seekBy(-9999)
            return
        }
        val item = queue.previous() ?: return
        _playerState.value = _playerState.value.copy(currentItem = item)
        play(item.song)
    }

    fun toggleShuffle() {
        _shuffle.value = !_shuffle.value
    }

    fun cycleRepeat() {
        _repeat.value = when (_repeat.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
    }

    // ── Sleep timer ───────────────────────────────────────────────────────────

    /**
     * Pause playback after [minutes]; 0 cancels. The countdown is exposed through
     * [sleepRemainingMs] so the player can show the remaining time.
     */
    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _sleepRemainingMs.value = 0L
            return
        }
        val endAt = System.currentTimeMillis() + minutes * 60_000L
        sleepJob = scope.launch {
            while (true) {
                val remaining = endAt - System.currentTimeMillis()
                if (remaining <= 0) break
                _sleepRemainingMs.value = remaining
                delay(1_000)
            }
            _sleepRemainingMs.value = 0L
            if (_playerState.value.isPlaying) mpv.togglePause()
        }
    }

    val sleepTimerMinutes: Int
        get() = ((_sleepRemainingMs.value + 59_999) / 60_000).toInt()

    // ── Queue helpers ─────────────────────────────────────────────────────────

    fun addToQueue(song: SongItem) = queue.addToQueue(song)
    fun playNext(song: SongItem)   = queue.playNext(song)
    fun removeFromQueue(queueId: String) = queue.remove(queueId)
    fun moveInQueue(from: Int, to: Int)  = queue.move(from, to)

    // ── Internal ──────────────────────────────────────────────────────────────

    private fun handleTrackEnd() {
        when (_repeat.value) {
            RepeatMode.ONE -> queue.currentItem?.let { play(it.song) }
            RepeatMode.ALL -> {
                val next = queue.next(shuffle = _shuffle.value)
                    ?: run { queue.setCurrent(queue.queue.value.firstOrNull()?.queueId ?: return); queue.currentItem }
                next?.let { playQueueItem(it) }
            }
            RepeatMode.OFF -> {
                val next = queue.next(shuffle = _shuffle.value)
                if (next != null) playQueueItem(next) else startAutoplay()
            }
        }
    }

    /**
     * Continuous playback: when the queue runs out, request YouTube's radio for
     * the track that just finished and keep going.
     */
    private fun startAutoplay() {
        val seed = _playerState.value.currentItem?.song ?: return
        if (!settings().autoplayRadio) return
        if (!autoplayTicket.compareAndSet(false, true)) return
        autoplayJob?.cancel()
        autoplayJob = scope.launch {
            _autoplayLoading.value = true
            val known = queue.queue.value.map { it.song.id }.toSet()
            val songs = withContext(Dispatchers.IO) {
                runCatching { autoplayProvider(seed) }.getOrDefault(emptyList())
            }.filter { it.id !in known }
            _autoplayLoading.value = false
            autoplayTicket.set(false)
            if (songs.isEmpty()) return@launch
            queue.addAll(songs)
            queue.next(shuffle = false)?.let { playQueueItem(it) }
        }
    }

    /** Load a radio station for [song]: the seed plus its generated queue. */
    fun startRadio(songs: List<SongItem>, seed: SongItem) {
        val items = (listOf(seed) + songs.filter { it.id != seed.id }).distinctBy { it.id }
        playAll(items, 0)
    }

    fun close() {
        scope.cancel()
        mpv.close()
    }
}
