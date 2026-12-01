package com.auramusic.desktop.data

import com.auramusic.desktop.domain.QueueItem
import com.auramusic.innertube.models.SongItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory playback queue.
 *
 * All mutations are synchronous (called from the PlayerController on the
 * player coroutine scope). The StateFlows are observed by the UI.
 */
class QueueRepository(
    /** Called after every mutation so the queue can be persisted across restarts. */
    private val onChange: (items: List<SongItem>, currentIndex: Int) -> Unit = { _, _ -> },
) {

    private val _queue = MutableStateFlow<List<QueueItem>>(emptyList())
    val queue: StateFlow<List<QueueItem>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    val currentItem: QueueItem?
        get() = _queue.value.getOrNull(_currentIndex.value)

    // ── Mutations ─────────────────────────────────────────────────────────────

    /** Replace the entire queue and start from [startIndex]. */
    fun setQueue(items: List<SongItem>, startIndex: Int = 0) {
        _queue.value = items.map { QueueItem(song = it) }
        _currentIndex.value = startIndex.coerceIn(-1, items.lastIndex)
        notifyChanged()
    }

    /** Restore a queue saved by a previous session. */
    fun restore(items: List<SongItem>, currentIndex: Int) {
        if (items.isEmpty()) return
        _queue.value = items.map { QueueItem(song = it) }
        _currentIndex.value = currentIndex.coerceIn(-1, items.lastIndex)
    }

    /** Append a single song to the end of the queue. */
    fun addToQueue(song: SongItem) {
        _queue.value = _queue.value + QueueItem(song = song)
        notifyChanged()
    }

    /** Append several songs at once (radio / continuous playback). */
    fun addAll(songs: List<SongItem>) {
        if (songs.isEmpty()) return
        _queue.value = _queue.value + songs.map { QueueItem(song = it) }
        notifyChanged()
    }

    /** Insert a song immediately after the current track ("play next"). */
    fun playNext(song: SongItem) {
        val idx = _currentIndex.value
        val newItem = QueueItem(song = song)
        val list = _queue.value.toMutableList()
        val insertAt = (idx + 1).coerceAtLeast(0)
        list.add(insertAt.coerceAtMost(list.size), newItem)
        _queue.value = list
        notifyChanged()
    }

    /** Remove a queue entry by its [QueueItem.queueId]. */
    fun remove(queueId: String) {
        val idx = _currentIndex.value
        val list = _queue.value.toMutableList()
        val removedIdx = list.indexOfFirst { it.queueId == queueId }
        if (removedIdx < 0) return
        list.removeAt(removedIdx)
        _queue.value = list
        // Adjust current index if the removed item was before it
        if (removedIdx < idx) _currentIndex.value = idx - 1
        else if (removedIdx == idx) _currentIndex.value = idx.coerceAtMost(list.lastIndex)
        notifyChanged()
    }

    /** Reorder: move item from [from] to [to] (by visual list position). */
    fun move(from: Int, to: Int) {
        val list = _queue.value.toMutableList()
        if (from < 0 || to < 0 || from >= list.size || to >= list.size) return
        val item = list.removeAt(from)
        list.add(to, item)
        _queue.value = list
        // Keep the current index pointing to the same QueueItem
        val idx = _currentIndex.value
        _currentIndex.value = when (idx) {
            from -> to
            in (minOf(from, to)..maxOf(from, to)) -> if (from < to) idx - 1 else idx + 1
            else -> idx
        }
        notifyChanged()
    }

    /** Clear the entire queue. */
    fun clear() {
        _queue.value = emptyList()
        _currentIndex.value = -1
        notifyChanged()
    }

    // ── Navigation ────────────────────────────────────────────────────────────

    fun hasNext(shuffle: Boolean): Boolean {
        val list = _queue.value
        return list.isNotEmpty() && _currentIndex.value < list.lastIndex
    }

    fun hasPrevious(): Boolean = _currentIndex.value > 0

    /**
     * Advance to the next track. Returns the new [QueueItem] or null if at end.
     * When [shuffle] is true a random index is chosen.
     */
    fun next(shuffle: Boolean): QueueItem? {
        val list = _queue.value
        if (list.isEmpty()) return null
        val newIdx = if (shuffle) {
            (list.indices - _currentIndex.value).randomOrNull() ?: return null
        } else {
            val n = _currentIndex.value + 1
            if (n > list.lastIndex) return null
            n
        }
        _currentIndex.value = newIdx
        return list[newIdx]
    }

    fun previous(): QueueItem? {
        val list = _queue.value
        if (list.isEmpty()) return null
        val newIdx = (_currentIndex.value - 1).coerceAtLeast(0)
        _currentIndex.value = newIdx
        return list[newIdx]
    }

    fun setCurrent(queueId: String) {
        val idx = _queue.value.indexOfFirst { it.queueId == queueId }
        if (idx >= 0) {
            _currentIndex.value = idx
            notifyChanged()
        }
    }

    private fun notifyChanged() {
        runCatching { onChange(_queue.value.map { it.song }, _currentIndex.value) }
    }
}
