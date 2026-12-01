package com.auramusic.desktop.data

import com.auramusic.innertube.models.Album
import com.auramusic.innertube.models.Artist
import com.auramusic.innertube.models.SongItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Local listening history for the desktop app.
 *
 * Mobile derives Quick Picks, Keep listening, Forgotten favourites and Speed Dial
 * from its Room database; the desktop has no library database, so this keeps the
 * same information in a small JSON file under the user's home directory.
 */
class PlayHistoryRepository(
    private val file: File = defaultFile(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    @Serializable
    data class Entry(
        val song: StoredSong,
        val plays: Int = 1,
        val lastPlayed: Long = 0,
    )

    @Serializable
    data class StoredSong(
        val id: String,
        val title: String,
        val artists: List<StoredArtist> = emptyList(),
        val albumName: String? = null,
        val albumId: String? = null,
        val duration: Int? = null,
        val musicVideoType: String? = null,
        val thumbnail: String = "",
        val explicit: Boolean = false,
    )

    @Serializable
    data class StoredArtist(val name: String, val id: String? = null)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val entries = LinkedHashMap<String, Entry>()
    private var loaded = false

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        runCatching {
            if (!file.isFile) return
            val stored = json.decodeFromString<List<Entry>>(file.readText())
            stored.forEach { entries[it.song.id] = it }
        }
    }

    /** Record a playback and persist the history. */
    @Synchronized
    fun record(song: SongItem) {
        ensureLoaded()
        val existing = entries[song.id]
        entries[song.id] = Entry(
            song = song.toStored(),
            plays = (existing?.plays ?: 0) + 1,
            lastPlayed = clock(),
        )
        if (entries.size > MAX_ENTRIES) {
            entries.entries
                .sortedBy { it.value.lastPlayed }
                .take(entries.size - MAX_ENTRIES)
                .map { it.key }
                .forEach { entries.remove(it) }
        }
        persist()
    }

    @Synchronized
    fun all(): List<Entry> {
        ensureLoaded()
        return entries.values.toList()
    }

    /** Newest plays first — the "Keep listening" row. */
    @Synchronized
    fun recent(limit: Int): List<SongItem> {
        ensureLoaded()
        return entries.values
            .sortedByDescending { it.lastPlayed }
            .take(limit)
            .map { it.song.toSongItem() }
    }

    /** Most played songs first — the basis for "Quick picks". */
    @Synchronized
    fun mostPlayed(limit: Int): List<SongItem> {
        ensureLoaded()
        return entries.values
            .sortedWith(compareByDescending<Entry> { it.plays }.thenByDescending { it.lastPlayed })
            .take(limit)
            .map { it.song.toSongItem() }
    }

    /** Songs loved earlier but not heard recently — "Forgotten favourites". */
    @Synchronized
    fun forgotten(limit: Int): List<SongItem> {
        ensureLoaded()
        val cutoff = clock() - FORGOTTEN_AFTER_DAYS * DAY_MS
        return entries.values
            .filter { it.plays >= FORGOTTEN_MIN_PLAYS && it.lastPlayed <= cutoff }
            .sortedWith(compareByDescending<Entry> { it.plays }.thenBy { it.lastPlayed })
            .take(limit)
            .map { it.song.toSongItem() }
    }

    @Synchronized
    fun mostRecent(): SongItem? {
        ensureLoaded()
        return entries.values.maxByOrNull { it.lastPlayed }?.song?.toSongItem()
    }

    /** Most played artist channel ids, used as seeds for community playlists. */
    @Synchronized
    fun topArtistIds(limit: Int): List<String> {
        ensureLoaded()
        return entries.values
            .flatMap { entry -> entry.song.artists.map { it.id to entry.plays } }
            .filter { (id, _) -> id != null }
            .groupBy({ it.first!! }, { it.second })
            .mapValues { (_, plays) -> plays.sum() }
            .entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }
    }

    private fun persist() {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(entries.values.toList()))
        }
    }

    private fun SongItem.toStored() = StoredSong(
        id = id,
        title = title,
        artists = artists.map { StoredArtist(it.name, it.id) },
        albumName = album?.name,
        albumId = album?.id,
        duration = duration,
        musicVideoType = musicVideoType,
        thumbnail = thumbnail,
        explicit = explicit,
    )

    private fun StoredSong.toSongItem() = SongItem(
        id = id,
        title = title,
        artists = artists.map { Artist(it.name, it.id) },
        album = albumName?.let { Album(it, albumId ?: return@let null) },
        duration = duration,
        musicVideoType = musicVideoType,
        thumbnail = thumbnail,
        explicit = explicit,
    )

    companion object {
        private const val MAX_ENTRIES = 500
        private const val FORGOTTEN_MIN_PLAYS = 2
        private const val FORGOTTEN_AFTER_DAYS = 14L
        private const val DAY_MS = 24L * 60 * 60 * 1000

        fun defaultFile(): File = File(System.getProperty("user.home"), ".auramusic/play_history.json")
    }
}
