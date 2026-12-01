package com.auramusic.desktop.data

import com.auramusic.innertube.models.SongItem
import kotlinx.serialization.Serializable

@Serializable
data class StoredQueue(
    val songs: List<StoredSong> = emptyList(),
    val currentIndex: Int = -1,
)

/** Persists the playback queue so the app resumes where it left off. */
class QueueStore(
    private val file: JsonFile<StoredQueue> = JsonFile("queue.json", StoredQueue.serializer(), ::StoredQueue),
) {
    fun load(): Pair<List<SongItem>, Int> {
        val stored = file.load()
        return stored.songs.toSongItems() to stored.currentIndex
    }

    fun save(songs: List<SongItem>, currentIndex: Int) {
        file.save(StoredQueue(songs = songs.map { it.toStored() }, currentIndex = currentIndex))
    }
}
