package com.auramusic.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {

    @Test
    fun togglePlayWinsOverPlay() {
        assertEquals(VoiceCommand.TogglePlayPause, VoiceCommandParser.parseCommand("toggle play"))
        assertEquals(VoiceCommand.TogglePlayPause, VoiceCommandParser.parseCommand("aura toggle play"))
    }

    @Test
    fun stopPlayingPausesNotPlays() {
        assertEquals(VoiceCommand.Pause, VoiceCommandParser.parseCommand("stop playing"))
        assertEquals(VoiceCommand.Pause, VoiceCommandParser.parseCommand("pause"))
        assertEquals(VoiceCommand.Pause, VoiceCommandParser.parseCommand("stop"))
        assertEquals(VoiceCommand.Pause, VoiceCommandParser.parseCommand("stop the music"))
    }

    @Test
    fun playAndPlaySearch() {
        assertEquals(VoiceCommand.Play, VoiceCommandParser.parseCommand("play"))
        assertEquals(VoiceCommand.PlaySearch("some chill music"), VoiceCommandParser.parseCommand("play some chill music"))
        assertEquals(VoiceCommand.PlaySearch("music"), VoiceCommandParser.parseCommand("hey aura play music"))
    }

    @Test
    fun cancelPhrases() {
        assertEquals(VoiceCommand.Cancel, VoiceCommandParser.parseCommand("cancel"))
        assertEquals(VoiceCommand.Cancel, VoiceCommandParser.parseCommand("never mind"))
        assertEquals(VoiceCommand.Cancel, VoiceCommandParser.parseCommand("stop listening"))
    }

    @Test
    fun unmuteWinsOverMute() {
        assertEquals(VoiceCommand.Unmute, VoiceCommandParser.parseCommand("unmute"))
        assertEquals(VoiceCommand.Unmute, VoiceCommandParser.parseCommand("unmute the music"))
        assertEquals(VoiceCommand.Mute, VoiceCommandParser.parseCommand("mute"))
    }

    @Test
    fun volumeToExactPercent() {
        assertEquals(VoiceCommand.SetVolumePercent(50), VoiceCommandParser.parseCommand("set volume to 50"))
        assertEquals(VoiceCommand.SetVolumePercent(50), VoiceCommandParser.parseCommand("volume to fifty"))
        assertEquals(VoiceCommand.SetVolumePercent(100), VoiceCommandParser.parseCommand("volume full"))
        assertEquals(VoiceCommand.SetVolumePercent(100), VoiceCommandParser.parseCommand("volume 250"))
        assertEquals(VoiceCommand.SetVolumePercent(0), VoiceCommandParser.parseCommand("volume zero"))
    }

    @Test
    fun volumeUpDownWithoutLevel() {
        assertEquals(VoiceCommand.VolumeUp, VoiceCommandParser.parseCommand("volume up"))
        assertEquals(VoiceCommand.VolumeUp, VoiceCommandParser.parseCommand("turn the volume up"))
        assertEquals(VoiceCommand.VolumeDown, VoiceCommandParser.parseCommand("volume down"))
        assertEquals(VoiceCommand.VolumeDown, VoiceCommandParser.parseCommand("quieter"))
    }

    @Test
    fun seeks() {
        assertEquals(VoiceCommand.SeekForward(30_000L), VoiceCommandParser.parseCommand("skip 30 seconds"))
        assertEquals(VoiceCommand.SeekForward(120_000L), VoiceCommandParser.parseCommand("forward 2 minutes"))
        assertEquals(VoiceCommand.SeekBackward(30_000L), VoiceCommandParser.parseCommand("back 30 seconds"))
        assertEquals(VoiceCommand.SeekBackward(10_000L), VoiceCommandParser.parseCommand("rewind"))
    }

    @Test
    fun nextAndPrevious() {
        assertEquals(VoiceCommand.Next, VoiceCommandParser.parseCommand("next song"))
        assertEquals(VoiceCommand.Previous, VoiceCommandParser.parseCommand("previous track"))
    }

    @Test
    fun navigation() {
        assertEquals(VoiceCommand.OpenVideos, VoiceCommandParser.parseCommand("open videos"))
        assertEquals(VoiceCommand.OpenDownloads, VoiceCommandParser.parseCommand("show downloads"))
        assertEquals(VoiceCommand.OpenDownloads, VoiceCommandParser.parseCommand("open downloads"))
    }

    @Test
    fun searchCommand() {
        assertEquals(VoiceCommand.Search("cats"), VoiceCommandParser.parseCommand("search for cats"))
    }

    @Test
    fun wakeWordOnly() {
        assertEquals(VoiceCommand.WakeWordDetected, VoiceCommandParser.parseCommand("aura"))
        assertEquals(VoiceCommand.WakeWordDetected, VoiceCommandParser.parseCommand("hey aura"))
    }

    @Test
    fun partialWakeWordDoesNotMatch() {
        val command = VoiceCommandParser.parseCommand("aural thoughts")
        assertTrue(command is VoiceCommand.Unknown)
    }
}
