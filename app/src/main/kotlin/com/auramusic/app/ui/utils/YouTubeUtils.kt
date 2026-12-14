/**
 * Auramusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.app.ui.utils

fun String.resize(
    width: Int? = null,
    height: Int? = null,
): String {
    if (width == null && height == null) return this

    val isGoogleCdn = this.contains("googleusercontent.com") || this.contains("ggpht.com")
    val isYtimg = this.contains("i.ytimg.com")

    if (isGoogleCdn) {
        val w = width ?: height ?: return this
        val h = height ?: width ?: return this

        // Replace existing wNNN-hNNN segments anywhere in the URL/path
        if (this.contains(Regex("w\\d+-h\\d+"))) {
            return this.replace(Regex("w\\d+-h\\d+"), "w$w-h$h")
        }

        // Trim any existing size parameters (=w..., =s..., =h...) so we can rebuild them
        val baseUrl = this.split("=w", "=s", "=h", limit = 2)[0]

        // Use =w-h-p-l90-rj for explicit dimensions / banners (smart cropping, high quality JPEG),
        // otherwise use =s for square-ish images.
        return if ((this.contains("=w") && this.contains("-h")) || (width != null && height != null)) {
            "$baseUrl=w$w-h$h-p-l90-rj"
        } else {
            "$baseUrl=s$w-p-l90-rj"
        }
    }

    if (isYtimg) {
        val target = width ?: height ?: return this
        // Pick the best file name the URL already has before replacing. Replacing in
        // order turned "hqdefault" into "hqhqdefault" on the way to maxres.
        return when {
            target > 480 -> when {
                this.contains("maxresdefault.jpg") -> this
                this.contains("hqdefault.jpg") -> this.replace("hqdefault.jpg", "maxresdefault.jpg")
                this.contains("sddefault.jpg") -> this.replace("sddefault.jpg", "maxresdefault.jpg")
                this.contains("mqdefault.jpg") -> this.replace("mqdefault.jpg", "maxresdefault.jpg")
                this.contains("default.jpg") -> this.replace("default.jpg", "maxresdefault.jpg")
                else -> this
            }
            target > 320 -> when {
                this.contains("maxresdefault.jpg") -> this
                this.contains("hqdefault.jpg") -> this
                this.contains("mqdefault.jpg") -> this.replace("mqdefault.jpg", "hqdefault.jpg")
                this.contains("sddefault.jpg") -> this
                this.contains("default.jpg") -> this.replace("default.jpg", "hqdefault.jpg")
                else -> this
            }
            else -> this
        }
    }

    return this
}

/**
 * Returns a high quality version of the thumbnail URL.
 * Useful for large album art in player and album detail screens.
 */
fun String?.toHighQualityThumbnail(): String? {
    if (this == null) return null
    return this.resize(1200, 1200)
}
