package com.auramusic.desktop.data

import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class LibraryData(
    val likedSongs: List<StoredSong> = emptyList(),
    val albums: List<StoredAlbum> = emptyList(),
    val artists: List<StoredArtistItem> = emptyList(),
    val playlists: List<StoredPlaylist> = emptyList(),
)

/**
 * Persistent user library: liked songs, saved albums and artists, and playlists.
 *
 * The mobile app keeps this in Room; on the desktop it is one JSON document.
 * Liked songs keep their full metadata so the Library tab works offline and
 * survives a restart even when the account is signed out.
 */
class LibraryStore(
    private val file: JsonFile<LibraryData> = JsonFile(
        "library.json",
        LibraryData.serializer(),
        ::LibraryData,
    ),
) {
    private var data: LibraryData = file.load()

    private val _likedSongs = MutableStateFlow(data.likedSongs.toSongItems())
    val likedSongs: StateFlow<List<SongItem>> = _likedSongs.asStateFlow()

    private val _likedSongIds = MutableStateFlow(data.likedSongs.map { it.id }.toSet())
    val likedSongIds: StateFlow<Set<String>> = _likedSongIds.asStateFlow()

    private val _albums = MutableStateFlow(data.albums.map { it.toAlbumItem() })
    val albums: StateFlow<List<AlbumItem>> = _albums.asStateFlow()

    private val _artists = MutableStateFlow(data.artists.map { it.toArtistItem() })
    val artists: StateFlow<List<ArtistItem>> = _artists.asStateFlow()

    private val _playlists = MutableStateFlow(data.playlists)
    val playlists: StateFlow<List<StoredPlaylist>> = _playlists.asStateFlow()

    // ── Liked songs ───────────────────────────────────────────────────────────

    fun isLiked(songId: String): Boolean = songId in _likedSongIds.value

    /** Adds or removes [song]; returns true when it is liked afterwards. */
    @Synchronized
    fun toggleLike(song: SongItem): Boolean {
        val liked = data.likedSongs.any { it.id == song.id }
        val stored = song.toStored()
        data = data.copy(
            likedSongs = if (liked) data.likedSongs.filterNot { it.id == song.id }
                         else listOf(stored) + data.likedSongs.filterNot { it.id == song.id },
        )
        publishLikes()
        return !liked
    }

    /**
     * Reconcile a remote liked-songs payload with the local copy so a fresh
     * sign-in fills the Library tab even before the first local like.
     */
    @Synchronized
    fun mergeRemoteLikes(songs: List<SongItem>) {
        if (songs.isEmpty()) return
        val byId = LinkedHashMap<String, StoredSong>()
        data.likedSongs.forEach { byId[it.id] = it }
        songs.forEach { byId[it.id] = it.toStored() }
        data = data.copy(likedSongs = byId.values.toList())
        publishLikes()
    }

    // ── Albums / artists ──────────────────────────────────────────────────────

    fun isAlbumSaved(albumId: String): Boolean = _albums.value.any { it.id == albumId || it.browseId == albumId }

    @Synchronized
    fun toggleAlbum(album: AlbumItem): Boolean {
        val saved = isAlbumSaved(album.id)
        data = data.copy(
            albums = if (saved) data.albums.filterNot { it.id == album.id || it.browseId == album.browseId }
                     else listOf(album.toStored()) + data.albums,
        )
        publish()
        return !saved
    }

    /** Add the account's saved albums to the local cache (union, never dropping locals). */
    @Synchronized
    fun mergeRemoteAlbums(albums: List<AlbumItem>) {
        if (albums.isEmpty()) return
        val byId = LinkedHashMap<String, StoredAlbum>()
        data.albums.forEach { byId[it.id] = it }
        albums.forEach { byId[it.id] = it.toStored() }
        data = data.copy(albums = byId.values.toList())
        publish()
    }

    /** Add the account's subscribed artists to the local cache. */
    @Synchronized
    fun mergeRemoteArtists(artists: List<ArtistItem>) {
        if (artists.isEmpty()) return
        val byId = LinkedHashMap<String, StoredArtistItem>()
        data.artists.forEach { byId[it.id] = it }
        artists.forEach { byId[it.id] = it.toStored() }
        data = data.copy(artists = byId.values.toList())
        publish()
    }

    fun isArtistSaved(artistId: String): Boolean = _artists.value.any { it.id == artistId || it.channelId == artistId }

    @Synchronized
    fun toggleArtist(artist: ArtistItem): Boolean {
        val saved = isArtistSaved(artist.id)
        data = data.copy(
            artists = if (saved) data.artists.filterNot { it.id == artist.id }
                      else listOf(artist.toStored()) + data.artists,
        )
        publish()
        return !saved
    }

    // ── Playlists ─────────────────────────────────────────────────────────────

    /** Playlists the user made on this device (not synced to YouTube). */
    fun localPlaylists(): List<StoredPlaylist> = _playlists.value.filter { it.isLocal }

    fun playlist(id: String): StoredPlaylist? = _playlists.value.firstOrNull { it.id == id }

    @Synchronized
    fun createPlaylist(title: String): StoredPlaylist {
        val playlist = StoredPlaylist(
            id = StoredPlaylist.LOCAL_PREFIX + UUID.randomUUID(),
            title = title.trim().ifBlank { "New playlist" },
            createdAt = System.currentTimeMillis(),
        )
        data = data.copy(playlists = listOf(playlist) + data.playlists)
        publish()
        return playlist
    }

    @Synchronized
    fun renamePlaylist(id: String, title: String) {
        data = data.copy(
            playlists = data.playlists.map {
                if (it.id == id) it.copy(title = title.trim().ifBlank { it.title }) else it
            },
        )
        publish()
    }

    @Synchronized
    fun deletePlaylist(id: String) {
        data = data.copy(playlists = data.playlists.filterNot { it.id == id })
        publish()
    }

    @Synchronized
    fun addToPlaylist(id: String, song: SongItem) {
        data = data.copy(
            playlists = data.playlists.map { playlist ->
                if (playlist.id != id || playlist.songs.any { it.id == song.id }) playlist
                else playlist.copy(songs = playlist.songs + song.toStored())
            },
        )
        publish()
    }

    @Synchronized
    fun removeFromPlaylist(id: String, songId: String) {
        data = data.copy(
            playlists = data.playlists.map { playlist ->
                if (playlist.id != id) playlist
                else playlist.copy(songs = playlist.songs.filterNot { it.id == songId })
            },
        )
        publish()
    }

    /** Replace the remote-playlist cache shown in the Library tab. */
    @Synchronized
    fun setRemotePlaylists(playlists: List<PlaylistItem>) {
        val locals = data.playlists.filter { it.isLocal }
        data = data.copy(playlists = locals + playlists.map { it.toStored() })
        publish()
    }

    @Synchronized
    fun clearRemoteLibrary() {
        data = data.copy(
            albums = emptyList(),
            artists = emptyList(),
            playlists = data.playlists.filter { it.isLocal },
        )
        publish()
    }

    // ── Internal ──────────────────────────────────────────────────────────────

    private fun publishLikes() {
        _likedSongs.value = data.likedSongs.toSongItems()
        _likedSongIds.value = data.likedSongs.map { it.id }.toSet()
        file.save(data)
    }

    private fun publish() {
        _likedSongs.value = data.likedSongs.toSongItems()
        _likedSongIds.value = data.likedSongs.map { it.id }.toSet()
        _albums.value = data.albums.map { it.toAlbumItem() }
        _artists.value = data.artists.map { it.toArtistItem() }
        _playlists.value = data.playlists
        file.save(data)
    }
}
