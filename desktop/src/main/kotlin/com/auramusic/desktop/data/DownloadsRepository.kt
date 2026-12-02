package com.auramusic.desktop.data

import com.auramusic.innertube.NewPipeExtractor
import com.auramusic.innertube.models.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.net.HttpURLConnection
import java.net.URI

@Serializable
data class DownloadEntry(
    val song: StoredSong,
    /** Absolute path of the downloaded audio file. */
    val path: String,
    val downloadedAt: Long = 0,
)

@Serializable
data class DownloadsData(
    val entries: List<DownloadEntry> = emptyList(),
)

/**
 * Downloads songs to `~/.auramusic/downloads` and remembers what is available
 * offline. The audio stream is resolved the same way playback does, then saved
 * to disk so the player can load the local file instead of streaming.
 */
class DownloadsRepository(
    private val file: JsonFile<DownloadsData> =
        JsonFile("downloads.json", DownloadsData.serializer(), ::DownloadsData),
    val downloadDir: File = File(DesktopStorage.directory, "downloads"),
) {
    private val _downloads = MutableStateFlow(file.load().entries)
    val downloads: StateFlow<List<DownloadEntry>> = _downloads.asStateFlow()

    private val _downloading = MutableStateFlow<Set<String>>(emptySet())
    val downloading: StateFlow<Set<String>> = _downloading.asStateFlow()

    fun isDownloaded(songId: String): Boolean =
        _downloads.value.any { it.song.id == songId && File(it.path).isFile }

    /** Local file path for a downloaded song, or null if it is not on disk. */
    fun localPath(songId: String): String? =
        _downloads.value.firstOrNull { it.song.id == songId && File(it.path).isFile }?.path

    /**
     * Download [song] to disk. Returns success once the file is fully written.
     * Safe to call repeatedly; an existing download is reused.
     */
    suspend fun download(song: SongItem, onProgress: (Float) -> Unit = {}): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (isDownloaded(song.id)) return@withContext Result.success(Unit)
            _downloading.value = _downloading.value + song.id
            try {
                val stream = NewPipeExtractor.getStreamInfo(song.id)
                    ?.audioStreams
                    ?.maxByOrNull { it.bitrate }
                    ?: return@withContext Result.failure(Exception("No audio stream found"))
                val url = stream.content
                val ext = stream.format?.suffix?.ifBlank { "m4a" } ?: "m4a"
                downloadDir.mkdirs()
                val target = File(downloadDir, "${song.id}.$ext")
                val tmp = File(downloadDir, "${song.id}.part")

                val connection = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    requestMethod = "GET"
                }
                connection.connect()
                val total = connection.contentLengthLong
                connection.inputStream.use { input ->
                    tmp.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var read: Int
                        var written = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            written += read
                            if (total > 0) onProgress(written.toFloat() / total)
                        }
                    }
                }
                connection.disconnect()
                if (tmp.length() <= 0L) {
                    tmp.delete()
                    return@withContext Result.failure(Exception("Downloaded file is empty"))
                }
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                val entry = DownloadEntry(
                    song = song.toStored(),
                    path = target.absolutePath,
                    downloadedAt = System.currentTimeMillis(),
                )
                val next = _downloads.value.filterNot { it.song.id == song.id } + entry
                _downloads.value = next
                persist(next)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                _downloading.value = _downloading.value - song.id
            }
        }

    /** Remove a downloaded song and its file from disk. */
    fun delete(songId: String) {
        val entry = _downloads.value.firstOrNull { it.song.id == songId } ?: return
        runCatching { File(entry.path).delete() }
        val next = _downloads.value.filterNot { it.song.id == songId }
        _downloads.value = next
        persist(next)
    }

    /** Total bytes used by downloaded audio. */
    fun totalBytes(): Long = _downloads.value.sumOf { runCatching { File(it.path).length() }.getOrDefault(0L) }

    private fun persist(entries: List<DownloadEntry>) {
        file.save(DownloadsData(entries))
    }
}
