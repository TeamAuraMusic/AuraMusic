package com.auramusic.desktop.data

import com.auramusic.innertube.YouTube
import com.auramusic.innertube.models.AlbumItem
import com.auramusic.innertube.models.ArtistItem
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Account library calls against YouTube Music.
 *
 * Sign-in is cookie based, so these all go through the same InnerTube client the
 * rest of the desktop app uses. Every call is a no-op failure when signed out.
 */
object YouTubeLibrary {

    suspend fun likedSongs(): Result<List<SongItem>> = io {
        YouTube.library("FEmusic_liked_videos")
            .getOrThrow()
            .items
            .filterIsInstance<SongItem>()
    }

    suspend fun playlists(): Result<List<PlaylistItem>> = io {
        YouTube.library("FEmusic_liked_playlists")
            .getOrThrow()
            .items
            .filterIsInstance<PlaylistItem>()
    }

    suspend fun albums(): Result<List<AlbumItem>> = io {
        YouTube.library("FEmusic_liked_albums")
            .getOrThrow()
            .items
            .filterIsInstance<AlbumItem>()
    }

    suspend fun artists(): Result<List<ArtistItem>> = io {
        YouTube.library("FEmusic_library_corpus_artists")
            .getOrThrow()
            .items
            .filterIsInstance<ArtistItem>()
    }

    suspend fun setLiked(videoId: String, liked: Boolean): Result<Unit> =
        YouTube.likeVideo(videoId, liked).map { }

    suspend fun setAlbumSaved(playlistId: String, saved: Boolean): Result<Unit> =
        YouTube.likePlaylist(playlistId, saved).map { }

    suspend fun setArtistSaved(channelId: String, saved: Boolean): Result<Unit> =
        YouTube.subscribeChannel(channelId, saved).map { }

    suspend fun addToPlaylist(playlistId: String, videoId: String): Result<Unit> =
        YouTube.addToPlaylist(playlistId, videoId).map { }

    suspend fun removeFromPlaylist(playlistId: String, videoId: String, setVideoId: String): Result<Unit> =
        YouTube.removeFromPlaylist(playlistId, videoId, setVideoId).map { }

    suspend fun createPlaylist(title: String): Result<String> = io {
        YouTube.createPlaylist(title)
    }

    private suspend fun <T> io(block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) { runCatching { block() } }
}
