package com.auramusic.desktop.data

import com.auramusic.innertube.models.Album
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.Artist
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import kotlinx.serialization.Serializable

/**
 * On-disk shapes for everything the desktop app persists.
 *
 * The InnerTube models are plain classes without serializers, so the JSON files
 * keep their own small mirror types and convert at the boundary.
 */

@Serializable
data class StoredArtist(val name: String, val id: String? = null)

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
data class StoredAlbum(
    val id: String,
    val browseId: String,
    val playlistId: String,
    val title: String,
    val artists: List<StoredArtist> = emptyList(),
    val year: Int? = null,
    val thumbnail: String = "",
    val explicit: Boolean = false,
)

@Serializable
data class StoredArtistItem(
    val id: String,
    val title: String,
    val thumbnail: String? = null,
    val channelId: String? = null,
    val isProfile: Boolean = false,
)

@Serializable
data class StoredPlaylist(
    /** Local libraries use "local:<uuid>"; remote ones keep the YouTube playlist id. */
    val id: String,
    val title: String,
    val author: String? = null,
    val songCountText: String? = null,
    val thumbnail: String? = null,
    val songs: List<StoredSong> = emptyList(),
    val createdAt: Long = 0,
) {
    val isLocal: Boolean get() = id.startsWith(LOCAL_PREFIX)

    companion object {
        const val LOCAL_PREFIX = "local:"
    }
}

// ── SongItem ⇄ StoredSong ─────────────────────────────────────────────────────

fun SongItem.toStored(): StoredSong = StoredSong(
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

fun StoredSong.toSongItem(): SongItem = SongItem(
    id = id,
    title = title,
    artists = artists.map { Artist(it.name, it.id) },
    album = albumName?.let { name -> Album(name, albumId ?: id) },
    duration = duration,
    musicVideoType = musicVideoType,
    thumbnail = thumbnail,
    explicit = explicit,
)

fun List<StoredSong>.toSongItems(): List<SongItem> = map { it.toSongItem() }

// ── Albums / artists / playlists ⇄ stored ────────────────────────────────────

fun AlbumItem.toStored(): StoredAlbum = StoredAlbum(
    id = id,
    browseId = browseId,
    playlistId = playlistId,
    title = title,
    artists = artists.orEmpty().map { StoredArtist(it.name, it.id) },
    year = year,
    thumbnail = thumbnail,
    explicit = explicit,
)

fun StoredAlbum.toAlbumItem(): AlbumItem = AlbumItem(
    browseId = browseId,
    playlistId = playlistId,
    id = id,
    title = title,
    artists = artists.map { Artist(it.name, it.id) },
    year = year,
    thumbnail = thumbnail,
    explicit = explicit,
)

fun ArtistItem.toStored(): StoredArtistItem = StoredArtistItem(
    id = id,
    title = title,
    thumbnail = thumbnail,
    channelId = channelId,
    isProfile = isProfile,
)

fun StoredArtistItem.toArtistItem(): ArtistItem = ArtistItem(
    id = id,
    title = title,
    thumbnail = thumbnail,
    channelId = channelId,
    shuffleEndpoint = null,
    radioEndpoint = null,
    isProfile = isProfile,
)

fun PlaylistItem.toStored(songs: List<SongItem> = emptyList()): StoredPlaylist = StoredPlaylist(
    id = id,
    title = title,
    author = author?.name,
    songCountText = songCountText,
    thumbnail = thumbnail,
    songs = songs.map { it.toStored() },
)

fun StoredPlaylist.toPlaylistItem(): PlaylistItem = PlaylistItem(
    id = id,
    title = title,
    author = author?.let { Artist(it, null) },
    songCountText = songCountText,
    thumbnail = thumbnail,
    playEndpoint = null,
    shuffleEndpoint = null,
    radioEndpoint = null,
    isEditable = isLocal,
)
