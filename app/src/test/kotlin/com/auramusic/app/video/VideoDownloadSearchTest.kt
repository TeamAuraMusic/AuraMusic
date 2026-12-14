package com.auramusic.app.video

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoDownloadSearchTest {

    @Test
    fun emptyTextMatchesEverything() {
        assertTrue(VideoDownloadStore.matchesDownloadSearch("My Song", "Channel", ""))
        assertTrue(VideoDownloadStore.matchesDownloadSearch("", "", "   "))
    }

    @Test
    fun matchesTitleIgnoringCaseAndSpaces() {
        assertTrue(VideoDownloadStore.matchesDownloadSearch("My Song", "Channel", "my"))
        assertTrue(VideoDownloadStore.matchesDownloadSearch("My Song", "Channel", "  SONG  "))
    }

    @Test
    fun matchesChannelName() {
        assertTrue(VideoDownloadStore.matchesDownloadSearch("My Song", "My Channel", "channel"))
    }

    @Test
    fun noMatchWhenTextAbsent() {
        assertFalse(VideoDownloadStore.matchesDownloadSearch("My Song", "Channel", "other"))
        assertFalse(VideoDownloadStore.matchesDownloadSearch("", "", "x"))
    }
}
