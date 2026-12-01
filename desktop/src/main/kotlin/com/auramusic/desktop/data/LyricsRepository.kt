package com.auramusic.desktop.data

import com.auramusic.kugou.KuGou
import com.auramusic.lrclib.LrcLib
import com.auramusic.music.betterlyrics.BetterLyrics
import com.auramusic.musixmatch.Musixmatch
import com.auramusic.paxsenix.Paxsenix
import com.auramusic.rush.RushLyrics
import com.auramusic.simpmusic.SimpMusicLyrics
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** A single lyric line with the time (ms) it becomes active. */
data class LyricLine(val timeMs: Long, val text: String)

/**
 * Fetches time-synced lyrics using the same provider stack as the mobile app,
 * in the mobile default order: BetterLyrics → RushLyrics → Paxsenix →
 * Musixmatch → SimpMusic → LrcLib → KuGou.
 *
 * Falls back to plain lyrics (spread at a fixed interval) when no provider
 * returns a synced version, and returns null when nothing is found.
 */
object LyricsRepository {
    private const val PER_PROVIDER_TIMEOUT_MS = 9_000L
    private const val TOTAL_TIMEOUT_MS = 25_000L

    @Volatile
    private var paxsenixReady = false

    private fun ensurePaxsenix() {
        if (paxsenixReady) return
        synchronized(this) {
            if (paxsenixReady) return
            runCatching { Paxsenix.init("1.0") }
            paxsenixReady = true
        }
    }

    /**
     * @param videoId the YouTube video id (used by SimpMusic)
     * @param durationSeconds track length in seconds, or0 when unknown
     */
    suspend fun fetch(
        videoId: String,
        title: String,
        artist: String,
        durationSeconds: Int,
        album: String? = null,
    ): List<LyricLine>? {
        if (title.isBlank() && videoId.isBlank()) return null
        ensurePaxsenix()

        val providers: List<suspend () -> Result<String>> = listOf(
            { BetterLyrics.getLyrics(title, artist, durationSeconds, album) },
            { RushLyrics.getLyrics(title, artist, durationSeconds, album) },
            { Paxsenix.getLyrics(title, artist, durationSeconds, album) },
            { Musixmatch.getLyrics(title, artist, durationSeconds, album) },
            { SimpMusicLyrics.getLyrics(videoId, durationSeconds) },
            { LrcLib.getLyrics(title, artist, durationSeconds, album) },
            { KuGou.getLyrics(title, artist, durationSeconds, album) },
        )

        return withTimeoutOrNull(TOTAL_TIMEOUT_MS) {
            for ((index, provider) in providers.withIndex()) {
                val text = withTimeoutOrNull(PER_PROVIDER_TIMEOUT_MS) {
                    runCatching { provider().getOrNull() }.getOrNull()
                }?.takeIf { it.isNotBlank() } ?: continue

                val lines = parse(text)
                if (lines.isNotEmpty()) return@withTimeoutOrNull lines
                // Be gentle between providers that share backends.
                if (index < providers.lastIndex) delay(150)
            }
            null
        }
    }

    private fun parse(text: String): List<LyricLine> {
        val synced = parseLrc(text)
        if (synced.isNotEmpty()) return synced
        // Plain lyrics: distribute evenly so the view still scrolls sensibly.
        return text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { index, line -> LyricLine(index * 4_000L, line) }
    }

    private fun parseLrc(lrc: String): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        val lineRegex = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]\\s*(.*)")
        val wordTagRegex = Regex("<\\d{1,2}:\\d{2}(?:[.:]\\d{1,3})?>")

        for (raw in lrc.lines()) {
            val match = lineRegex.find(raw) ?: continue
            val minutes = match.groupValues[1].toLongOrNull() ?: continue
            val seconds = match.groupValues[2].toLongOrNull() ?: continue
            val fraction = match.groupValues[3]
            val millis = when (fraction.length) {
                0 -> 0L
                1 -> fraction.toLong() * 100
                2 -> fraction.toLong() * 10
                else -> fraction.take(3).toLong()
            }
            val text = match.groupValues[4].replace(wordTagRegex, "").trim()
            out.add(LyricLine(minutes * 60_000 + seconds * 1_000 + millis, text))
        }
        return out.sortedBy { it.timeMs }
    }
}
