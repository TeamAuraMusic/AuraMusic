package com.auramusic.desktop.data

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

/**
 * Owns the MpvPlayer instance plus the QueueRepository.
 * Exposes a single [playerState] StateFlow that the UI observes.
 */
class PlayerController(
    val queue: QueueRepository = QueueRepository(),
    /** Called whenever a track starts; the app uses it to record listening history. */
    private val onSongPlayed: (SongItem) -> Unit = {},
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val mpv = MpvPlayer()

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private val _shuffle = MutableStateFlow(false)
    private val _repeat  = MutableStateFlow(RepeatMode.OFF)

    private var resolveJob: Job? = null

    // Track the last end-of-file position to auto-advance
    private var lastReportedDuration = 0.0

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
                lastReportedDuration = dur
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
    }

    // ── Playback ──────────────────────────────────────────────────────────────

    /**
     * Start playing [song] immediately, replacing whatever is loaded.
     * Resolves the stream URL in the background.
     */
    fun play(song: SongItem) {
        runCatching { onSongPlayed(song) }
        resolveJob?.cancel()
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
                next?.let { playQueueItem(it) }
            }
        }
    }

    fun close() {
        scope.cancel()
        mpv.close()
    }
}
