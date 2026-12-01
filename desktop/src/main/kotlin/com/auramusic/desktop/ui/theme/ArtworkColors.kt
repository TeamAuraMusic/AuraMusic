package com.auramusic.desktop.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import kotlin.math.max

/**
 * Extracts a vibrant seed colour from the currently playing artwork, mirroring the
 * mobile app's `Bitmap.extractThemeColor()` behaviour. The resulting colour is fed
 * into the Material colour scheme generator so the whole app is tinted by the cover
 * art of the song that is playing.
 */
object ArtworkColors {

    private val cache = LinkedHashMap<String, Color?>()

    /** Returns the seed colour for [url], or null when it cannot be derived. */
    suspend fun extract(url: String?): Color? {
        if (url.isNullOrBlank()) return null
        synchronized(cache) { cache[url]?.let { return it } }
        val color = withContext(Dispatchers.IO) { runCatching { download(url) }.getOrNull() }
        synchronized(cache) {
            cache[url] = color
            // Keep the cache bounded — home feeds can contain hundreds of covers.
            if (cache.size > 96) {
                cache.keys.firstOrNull()?.let { cache.remove(it) }
            }
        }
        return color
    }

    /** Extracts the most common vibrant colour from an image URL (blocking). */
    fun extractBlocking(url: String?): Color? {
        if (url.isNullOrBlank()) return null
        return runCatching { download(url) }.getOrNull()
    }

    private fun download(url: String): Color? {
        val connection = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "AuraMusic-desktop")
        }
        val bytes = try {
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
        return extractFromBytes(bytes)
    }

    fun extractFromBytes(bytes: ByteArray): Color? {
        val image = runCatching { org.jetbrains.skia.Image.makeFromEncoded(bytes) }.getOrNull() ?: return null
        val bitmap = image.toComposeImageBitmap()
        val pixels = bitmap.toPixelMap()
        if (pixels.width <= 0 || pixels.height <= 0) return null

        // Quantise to 5 bits per channel and weight saturated pixels higher.
        val buckets = HashMap<Int, Bucket>()
        val step = max(1, max(pixels.width, pixels.height) / 72)
        var y = 0
        while (y < pixels.height) {
            var x = 0
            while (x < pixels.width) {
                val c = pixels[x, y]
                val (h, s, v) = rgbToHsv(c.red, c.green, c.blue)
                // Ignore near-white, near-black and washed-out pixels: they make
                // poor accent colours and dominate most album covers.
                if (s > 0.12f && v in 0.12f..0.95f) {
                    val key = ((c.red * 31).toInt() shl 10) or
                        ((c.green * 31).toInt() shl 5) or
                        (c.blue * 31).toInt()
                    val bucket = buckets.getOrPut(key) { Bucket() }
                    bucket.add(c.red, c.green, c.blue, 1f + s * 1.5f)
                }
                x += step
            }
            y += step
        }

        val best = buckets.values.maxByOrNull { it.weight } ?: return null
        var (h, s, v) = rgbToHsv(best.r, best.g, best.b)
        // Match the mobile result: boosted saturation, comfortable brightness.
        s = (s * 1.25f).coerceIn(0f, 1f)
        v = (v * 0.95f).coerceIn(0.35f, 0.82f)
        return hsvToColor(h, s, v)
    }

    private class Bucket {
        var r = 0f
        var g = 0f
        var b = 0f
        var weight = 0f
        fun add(r: Float, g: Float, b: Float, w: Float) {
            this.r += r * w
            this.g += g * w
            this.b += b * w
            this.weight += w
        }
    }

    private fun rgbToHsv(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        val h = when {
            delta == 0f -> 0f
            max == r -> 60f * (((g - b) / delta) % 6f)
            max == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        val s = if (max == 0f) 0f else delta / max
        return Triple(if (h < 0f) h + 360f else h, s, max)
    }

    private fun hsvToColor(h: Float, s: Float, v: Float): Color {
        val c = v * s
        val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (r, g, b) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(r + m, g + m, b + m)
    }
}
