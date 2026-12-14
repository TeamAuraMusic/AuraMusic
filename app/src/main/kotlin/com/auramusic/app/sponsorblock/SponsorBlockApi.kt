/**
 * Auramusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.app.sponsorblock

import android.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import timber.log.Timber

@Serializable
data class SponsorBlockSegment(
    val segment: List<Double>,
    val category: String,
    val actionType: String,
    val UUID: String = "",
    val videoDuration: Double = 0.0,
) {
    val startMs: Long get() = (segment[0] * 1000).toLong()
    val endMs: Long get() = (segment[1] * 1000).toLong()

    companion object {
        const val CATEGORY_SPONSOR = "sponsor"
        const val CATEGORY_INTRO = "intro"
        const val CATEGORY_OUTRO = "outro"
        const val CATEGORY_SELF_PROMO = "selfpromo"
        const val CATEGORY_INTERACTION = "interaction"
        const val CATEGORY_MUSIC_OFFTOPIC = "music_offtopic"
        const val CATEGORY_PREVIEW = "preview"
        const val CATEGORY_FILLER = "filler"
    }
}

data class SeekBarSegment(
    val startProgress: Float,
    val endProgress: Float,
    val color: Int,
    val category: String,
) {
    companion object {
        /** Fraction of the bar reached at [positionMs], clamped to the bar ends. Zero until the duration is known. */
        fun progressOf(positionMs: Long, durationMs: Long): Float =
            if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    }
}

object SponsorBlockColors {
    val SPONSOR = Color.parseColor("#00D400")       // green
    val INTRO = Color.parseColor("#00FFFF")         // cyan
    val OUTRO = Color.parseColor("#0202ED")         // blue
    val SELF_PROMO = Color.parseColor("#FFFF00")    // yellow
    val INTERACTION = Color.parseColor("#CC00FF")   // magenta
    val MUSIC_OFFTOPIC = Color.parseColor("#FF6600") // orange
    val PREVIEW = Color.parseColor("#3399FF")       // light blue
    val FILLER = Color.parseColor("#7B2FBE")        // violet

    fun colorForCategory(category: String): Int = when (category) {
        SponsorBlockSegment.CATEGORY_SPONSOR -> SPONSOR
        SponsorBlockSegment.CATEGORY_INTRO -> INTRO
        SponsorBlockSegment.CATEGORY_OUTRO -> OUTRO
        SponsorBlockSegment.CATEGORY_SELF_PROMO -> SELF_PROMO
        SponsorBlockSegment.CATEGORY_INTERACTION -> INTERACTION
        SponsorBlockSegment.CATEGORY_MUSIC_OFFTOPIC -> MUSIC_OFFTOPIC
        SponsorBlockSegment.CATEGORY_PREVIEW -> PREVIEW
        SponsorBlockSegment.CATEGORY_FILLER -> FILLER
        else -> SPONSOR
    }
}

object SponsorBlockApi {
    private const val BASE_URL = "https://sponsor.ajay.app/api"
    private val json = Json { ignoreUnknownKeys = true }
    private val client = HttpClient(OkHttp) {
        install(HttpTimeout) {
            requestTimeoutMillis = 15_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 15_000
        }
    }

    val defaultSkippableCategories = setOf(
        "sponsor",
        "selfpromo",
        "interaction",
        "intro",
        "outro",
        "preview",
        "music_offtopic",
        "filler",
    )

    suspend fun getSegments(
        videoId: String,
        categories: Set<String> = defaultSkippableCategories,
    ): List<SponsorBlockSegment> = withContext(Dispatchers.IO) {
        try {
            val response = client.get("$BASE_URL/skipSegments") {
                parameter("videoID", videoId)
                categories.forEach { category ->
                    parameter("category", category)
                }
                parameter("actionType", "skip")
            }
            val body = response.bodyAsText()
            when (response.status.value) {
                200 -> {
                    val raw = json.decodeFromString<List<SponsorBlockSegment>>(body)
                    raw.filter { it.endMs > it.startMs }
                }
                404 -> emptyList()
                else -> {
                    Timber.w(
                        "SponsorBlock failed with HTTP ${response.status.value} for videoId=$videoId, categories=$categories: $body"
                    )
                    emptyList()
                }
            }
        } catch (e: Exception) {
            Timber.w(e, "SponsorBlock lookup failed for videoId=$videoId, categories=$categories")
            emptyList()
        }
    }

    fun toSeekBarSegments(
        segments: List<SponsorBlockSegment>,
        durationMs: Long,
    ): List<SeekBarSegment> {
        if (durationMs <= 0) return emptyList()
        return segments.map { seg ->
            SeekBarSegment(
                startProgress = SeekBarSegment.progressOf(seg.startMs, durationMs),
                endProgress = SeekBarSegment.progressOf(seg.endMs, durationMs),
                color = SponsorBlockColors.colorForCategory(seg.category),
                category = seg.category,
            )
        }
    }
}
