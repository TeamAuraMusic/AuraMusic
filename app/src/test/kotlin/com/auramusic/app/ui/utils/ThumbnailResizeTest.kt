package com.auramusic.app.ui.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbnailResizeTest {

    @Test
    fun googleUrlWithOnlyWidth() {
        assertEquals(
            "https://lh3.googleusercontent.com/a/abc=w200-h200",
            "https://lh3.googleusercontent.com/a/abc=w100-h100".resize(width = 200)
        )
    }

    @Test
    fun googleUrlWithOnlyHeight() {
        assertEquals(
            "https://lh3.googleusercontent.com/a/abc=w300-h300",
            "https://lh3.googleusercontent.com/a/abc=w100-h100".resize(height = 300)
        )
    }

    @Test
    fun noSizeLeavesUrlUnchanged() {
        val url = "https://lh3.googleusercontent.com/a/abc=w100-h100"
        assertEquals(url, url.resize())
    }

    @Test
    fun ytimgWithOnlyHeight() {
        // 400 px keeps the better hq file; 481 px upgrades it to maxres.
        val url = "https://i.ytimg.com/vi/x/hqdefault.jpg"
        assertEquals(url, url.resize(height = 400))
        assertEquals(
            "https://i.ytimg.com/vi/x/maxresdefault.jpg",
            url.resize(height = 481)
        )
        assertEquals(
            "https://i.ytimg.com/vi/x/hqdefault.jpg",
            "https://i.ytimg.com/vi/x/mqdefault.jpg".resize(height = 400)
        )
    }

    @Test
    fun ytimgSmallWidthLeavesUrlUnchanged() {
        val url = "https://i.ytimg.com/vi/x/hqdefault.jpg"
        assertEquals(url, url.resize(width = 100))
    }
}
