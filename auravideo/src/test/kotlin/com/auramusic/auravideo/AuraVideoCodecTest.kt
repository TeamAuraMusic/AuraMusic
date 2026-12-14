package com.auramusic.auravideo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuraVideoCodecTest {

    @Test
    fun codecFamiliesFromMimeType() {
        assertEquals(0, AuraVideo.codecFamilyOfMime("video/mp4; codecs=\"avc1.640028\""))
        assertEquals(0, AuraVideo.codecFamilyOfMime("video/mp4; codecs=\"avc3.640028\""))
        assertEquals(1, AuraVideo.codecFamilyOfMime("video/mp4; codecs=\"hev1.1.6\""))
        assertEquals(1, AuraVideo.codecFamilyOfMime("video/mp4; codecs=\"hvc1.1.6\""))
        assertEquals(2, AuraVideo.codecFamilyOfMime("video/webm; codecs=\"vp09.00.10.08\""))
        assertEquals(2, AuraVideo.codecFamilyOfMime("video/webm; codecs=\"vp9\""))
        assertEquals(3, AuraVideo.codecFamilyOfMime("video/mp4; codecs=\"av01.0.05M.08\""))
        assertEquals(-1, AuraVideo.codecFamilyOfMime("video/mp4"))
        assertEquals(-1, AuraVideo.codecFamilyOfMime("audio/mp4; codecs=\"mp4a.40.2\""))
        assertEquals(-1, AuraVideo.codecFamilyOfMime(null))
    }

    @Test
    fun codecMatchesHonoursChoiceAndAuto() {
        assertTrue(AuraVideo.codecMatches("video/mp4; codecs=\"avc1\"", AuraVideo.VideoCodec.CODEC_H264))
        assertFalse(AuraVideo.codecMatches("video/webm; codecs=\"vp09\"", AuraVideo.VideoCodec.CODEC_H264))
        assertTrue(AuraVideo.codecMatches("video/webm; codecs=\"vp09\"", AuraVideo.VideoCodec.CODEC_VP9))
        assertTrue(AuraVideo.codecMatches("video/mp4; codecs=\"av01\"", AuraVideo.VideoCodec.CODEC_AV1))
        assertTrue(AuraVideo.codecMatches(null, AuraVideo.VideoCodec.CODEC_AUTO))
        assertTrue(AuraVideo.codecMatches("video/mp4", AuraVideo.VideoCodec.CODEC_AUTO))
    }

    @Test
    fun explicitCodecOutranksOthers() {
        val avc = "video/mp4; codecs=\"avc1.640028\""
        val vp9 = "video/webm; codecs=\"vp09.00.10.08\""
        val av1 = "video/mp4; codecs=\"av01.0.05M.08\""
        assertEquals(0, AuraVideo.codecRankOfMime(avc, AuraVideo.VideoCodec.CODEC_H264))
        assertEquals(1, AuraVideo.codecRankOfMime(vp9, AuraVideo.VideoCodec.CODEC_H264))
        assertEquals(0, AuraVideo.codecRankOfMime(vp9, AuraVideo.VideoCodec.CODEC_VP9))
        assertEquals(1, AuraVideo.codecRankOfMime(av1, AuraVideo.VideoCodec.CODEC_VP9))
        assertEquals(2, AuraVideo.codecRankOfMime("video/mp4", AuraVideo.VideoCodec.CODEC_H264))
        assertEquals(2, AuraVideo.codecRankOfMime(null, AuraVideo.VideoCodec.CODEC_AUTO))
    }

    @Test
    fun autoRanksH264First() {
        assertEquals(0, AuraVideo.codecRankOfMime("video/mp4; codecs=\"avc1\"", AuraVideo.VideoCodec.CODEC_AUTO))
    }

    @Test
    fun qualityHeights() {
        assertEquals(0, AuraVideo.VideoQuality.QUALITY_AUTO.height)
        assertEquals(720, AuraVideo.VideoQuality.QUALITY_720P.height)
        assertEquals(2160, AuraVideo.VideoQuality.QUALITY_2160P.height)
        assertTrue(AuraVideo.VideoQuality.QUALITY_AUTO.isAuto)
        assertFalse(AuraVideo.VideoQuality.QUALITY_720P.isAuto)
    }
}
