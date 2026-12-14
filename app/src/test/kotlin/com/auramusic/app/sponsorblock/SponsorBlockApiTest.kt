package com.auramusic.app.sponsorblock

import org.junit.Assert.assertEquals
import org.junit.Test

class SponsorBlockApiTest {

    @Test
    fun segmentTimesComeFromSeconds() {
        val segment = SponsorBlockSegment(
            segment = listOf(1.5, 3.25),
            category = SponsorBlockSegment.CATEGORY_SPONSOR,
            actionType = "skip",
        )
        assertEquals(1500L, segment.startMs)
        assertEquals(3250L, segment.endMs)
    }

    @Test
    fun progressOfMapsPositionToFraction() {
        assertEquals(0f, SeekBarSegment.progressOf(0L, 100_000L), 0.0001f)
        assertEquals(0.5f, SeekBarSegment.progressOf(50_000L, 100_000L), 0.0001f)
        assertEquals(1f, SeekBarSegment.progressOf(100_000L, 100_000L), 0.0001f)
    }

    @Test
    fun progressOfClampsToBarEnds() {
        assertEquals(1f, SeekBarSegment.progressOf(150_000L, 100_000L), 0.0001f)
        assertEquals(0f, SeekBarSegment.progressOf(-100L, 100_000L), 0.0001f)
    }

    @Test
    fun progressOfIsZeroBeforeDurationKnown() {
        assertEquals(0f, SeekBarSegment.progressOf(5_000L, 0L), 0.0001f)
        assertEquals(0f, SeekBarSegment.progressOf(5_000L, -1L), 0.0001f)
    }
}
