package com.auramusic.desktop.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URI

/**
 * SponsorBlock segment skipping for the desktop player.
 *
 * Music videos carry "music_offtopic", "sponsor" and "selfpromo" segments; the
 * categories mirror the ones the mobile app skips by default.
 */
object SponsorBlock {
    data class Segment(val start: Double, val end: Double, val category: String)

    private const val API = "https://sponsor.ajay.app/api/skipSegments"
    private const val CATEGORIES = "[\"sponsor\",\"selfpromo\",\"music_offtopic\"]"

    private val cache = LinkedHashMap<String, List<Segment>>()

    @Synchronized
    fun cached(videoId: String): List<Segment>? = cache[videoId]

    /** Fetch and cache segments for [videoId]; returns an empty list when none exist. */
    @Synchronized
    fun fetch(videoId: String): List<Segment> {
        cache[videoId]?.let { return it }
        val segments = runCatching { request(videoId) }.getOrDefault(emptyList())
        if (cache.size > 200) cache.remove(cache.keys.first())
        cache[videoId] = segments
        return segments
    }

    private fun request(videoId: String): List<Segment> {
        val query = "?videoID=${URLEncoder.encode(videoId, "UTF-8")}" +
            "&categories=${URLEncoder.encode(CATEGORIES, "UTF-8")}"
        val connection = URI(API + query).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 6_000
        connection.readTimeout = 8_000
        connection.setRequestProperty("User-Agent", "AuraMusic-Desktop")
        return try {
            if (connection.responseCode !in 200..299) return emptyList()
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            Json.parseToJsonElement(body).jsonArray.mapNotNull { element ->
                val obj = element.jsonObject
                val segment = obj["segment"]?.jsonArray ?: return@mapNotNull null
                val start = segment.getOrNull(0)?.jsonPrimitive?.content?.toDoubleOrNull()
                    ?: return@mapNotNull null
                val end = segment.getOrNull(1)?.jsonPrimitive?.content?.toDoubleOrNull()
                    ?: return@mapNotNull null
                val category = obj["category"]?.jsonPrimitive?.content ?: "sponsor"
                Segment(start, end, category)
            }.sortedBy { it.start }
        } finally {
            connection.disconnect()
        }
    }
}
