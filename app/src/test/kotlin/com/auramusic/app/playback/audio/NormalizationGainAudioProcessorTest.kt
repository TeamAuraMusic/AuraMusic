package com.auramusic.app.playback.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NormalizationGainAudioProcessorTest {

    @Test
    fun serverGainIsMinusLoudnessClamped() {
        assertNull(NormalizationGainAudioProcessor.serverGainDb(null, -15f, 3f))
        assertEquals(1f, NormalizationGainAudioProcessor.serverGainDb(-1.0, -15f, 3f)!!, 0.0001f)
        assertEquals(-2f, NormalizationGainAudioProcessor.serverGainDb(2.0, -15f, 3f)!!, 0.0001f)
        assertEquals(3f, NormalizationGainAudioProcessor.serverGainDb(-20.0, -15f, 3f)!!, 0.0001f)
        assertEquals(-15f, NormalizationGainAudioProcessor.serverGainDb(20.0, -15f, 3f)!!, 0.0001f)
    }

    @Test
    fun measuredGainBringsLevelToTarget() {
        assertEquals(0f, NormalizationGainAudioProcessor.measuredGainDb(-16f, 0f, -15f, 3f), 0.0001f)
        assertEquals(-6f, NormalizationGainAudioProcessor.measuredGainDb(-10f, 0f, -15f, 3f), 0.0001f)
        assertEquals(3f, NormalizationGainAudioProcessor.measuredGainDb(-30f, 0f, -15f, 3f), 0.0001f)
        assertEquals(-15f, NormalizationGainAudioProcessor.measuredGainDb(10f, 0f, -15f, 3f), 0.0001f)
    }

    @Test
    fun measuredGainNeverBoostsIntoClipping() {
        // A peak at 0.9 leaves about 0.92 dB of headroom.
        val gain = NormalizationGainAudioProcessor.measuredGainDb(-30f, 0.9f, -15f, 3f)
        assertEquals(0.915f, gain, 0.001f)
    }

    @Test
    fun newMeasuredTrackStartsFromPreviousGainNotZero() {
        val processor = NormalizationGainAudioProcessor()
        processor.useMeasuredLoudness("track-b", startGainDb = -6f, minGainDb = -15f, maxGainDb = 3f)
        assertEquals(-6f, processor.targetGainDb, 0.01f)

        // Asking again for the same track keeps that start point.
        processor.useMeasuredLoudness("track-b", startGainDb = 2f, minGainDb = -15f, maxGainDb = 3f)
        assertEquals(-6f, processor.targetGainDb, 0.01f)
    }

    @Test
    fun fixedGainSetsTarget() {
        val processor = NormalizationGainAudioProcessor()
        processor.setGainDb(-3f, "track-c")
        assertEquals(-3f, processor.targetGainDb, 0.01f)
    }
}
