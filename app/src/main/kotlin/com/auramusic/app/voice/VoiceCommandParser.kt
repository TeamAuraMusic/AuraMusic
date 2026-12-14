package com.auramusic.app.voice

object VoiceCommandParser {

    private val defaultWakeWords = listOf("hey aura", "hello aura", "ok aura", "hey aura music", "aura")

    data class WakeWordMatch(
        val detected: Boolean,
        val remainingText: String
    )

    fun extractWakeWord(text: String, customWakeWord: String = "aura"): WakeWordMatch {
        val lowerText = text.lowercase().trim()

        // Check default wake phrases first (longer phrases first to avoid partial matches)
        for (wake in defaultWakeWords.filter { it != "aura" }) {
            if (lowerText.startsWith(wake)) {
                return WakeWordMatch(true, lowerText.removePrefix(wake).trim())
            }
        }

        // Check custom wake word only as a full-word prefix (e.g. "aura play" but not "aural")
        val customWake = customWakeWord.lowercase().trim()
        if (customWake.isNotEmpty()) {
            val wakePatterns = listOf("hey $customWake", "hello $customWake", "ok $customWake", customWake)
            for (pattern in wakePatterns) {
                if (lowerText.startsWith(pattern)) {
                    val remaining = lowerText.removePrefix(pattern)
                    // Ensure it's a full word match (followed by space, end, or punctuation)
                    if (remaining.isEmpty() || remaining[0] == ' ' || remaining[0].isWhitespace()) {
                        return WakeWordMatch(true, remaining.trim())
                    }
                }
            }
        }

        return WakeWordMatch(false, lowerText)
    }

    fun containsWakeWord(text: String, customWakeWord: String = "aura"): Boolean {
        val lowerText = text.lowercase().trim()
        val customWake = customWakeWord.lowercase().trim()
        if (customWake.isNotEmpty() && lowerText.contains(customWake)) return true
        return defaultWakeWords.any { lowerText.contains(it) }
    }

    // Number words speech recognition often returns instead of digits.
    private val numberWords = mapOf(
        "zero" to 0, "ten" to 10, "twenty" to 20, "thirty" to 30, "forty" to 40,
        "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
        "hundred" to 100, "full" to 100, "max" to 100, "maximum" to 100, "half" to 50,
    )

    /**
     * A volume said as a level, e.g. "set volume to 40", "volume 40 percent",
     * "turn the volume to fifty", "volume full". Returns null when the phrase is
     * not a level command, so the plain up/down phrases still apply afterwards.
     */
    private fun volumePercent(commandText: String): Int? {
        if (!commandText.contains("volume")) return null
        val digits = Regex("(\\d{1,3})").find(commandText)?.groupValues?.get(1)?.toIntOrNull()
        val percent = digits ?: numberWords.entries
            .firstOrNull { (word, _) -> Regex("\\b$word\\b").containsMatchIn(commandText) }
            ?.value ?: return null
        return percent.coerceIn(0, 100)
    }

    fun parseCommand(text: String, wakeWord: String = "aura"): VoiceCommand {
        val lowerText = text.lowercase().trim()
        
        // Check for wake word and extract command after it
        val match = extractWakeWord(lowerText, wakeWord)
        val commandText = if (match.detected) {
            if (match.remainingText.isEmpty()) return VoiceCommand.WakeWordDetected
            match.remainingText
        } else {
            lowerText
        }
        
        // PlaySearch: "play" followed by something
        if (commandText.startsWith("play ")) {
            val query = commandText.removePrefix("play").trim()
            if (query.isNotEmpty()) {
                return VoiceCommand.PlaySearch(query)
            }
        }

        // Search commands (search/find)
        if (commandText.contains("search") || commandText.contains("find")) {
            val query = commandText
                .replace("search for", "")
                .replace("search", "")
                .replace("find", "")
                .trim()
            if (query.isNotEmpty()) {
                return VoiceCommand.Search(query)
            }
        }

        // Seek forward
        val forwardMatch = Regex("skip ([0-9]+) (second|seconds|minute|minutes)|forward ([0-9]+) (second|seconds|minute|minutes)").find(commandText)
        if (forwardMatch != null) {
            val num = forwardMatch.groupValues[1].ifEmpty { forwardMatch.groupValues[3] }.toIntOrNull() ?: 30
            val unit = if (forwardMatch.groupValues[2].contains("minute") || forwardMatch.groupValues[4].contains("minute")) 60 else 1
            return VoiceCommand.SeekForward(num * unit * 1000L)
        }
        
        // Seek backward
        val backwardMatch = Regex("go back|rewind|back ([0-9]+) (second|seconds|minute|minutes)|previous ([0-9]+) (second|seconds|minute|minutes)").find(commandText)
        if (backwardMatch != null) {
            val num = backwardMatch.groupValues[1].ifEmpty { backwardMatch.groupValues[3] }.toIntOrNull() ?: 10
            val unit = if (backwardMatch.groupValues[2].contains("minute") || backwardMatch.groupValues[4].contains("minute")) 60 else 1
            return VoiceCommand.SeekBackward(num * unit * 1000L)
        }

        // Order matters: "toggle play" also contains "play", "stop playing" contains
        // "play", and "unmute" contains "mute". The specific phrases must win, so they
        // are checked before the loose single-word ones below.

        val volumeLevel = volumePercent(commandText)

        // Playback commands
        return when {
            commandText.contains("toggle") && commandText.contains("play") -> {
                VoiceCommand.TogglePlayPause
            }
            commandText.contains("cancel") || commandText.contains("never mind") || commandText.contains("stop listening") -> {
                VoiceCommand.Cancel
            }

            // Pause commands (checked before Play: "stop playing" must pause)
            commandText.contains("pause") || commandText == "stop" || commandText.contains("stop playing") || commandText.contains("stop music") || commandText.contains("stop the music") -> {
                VoiceCommand.Pause
            }

            // Play commands
            commandText.contains("play") || commandText.contains("start") || commandText.contains("resume") -> {
                VoiceCommand.Play
            }
            
            // Restart the current song from the beginning
            commandText.contains("restart song") || commandText.contains("restart this song") || commandText.contains("replay") || commandText.contains("go to the start") || commandText.contains("back to the start") -> {
                VoiceCommand.SeekToStart
            }
            
            // Next commands
            commandText.contains("next") || commandText.contains("skip") || commandText.contains("forward") -> {
                VoiceCommand.Next
            }
            
            // Previous commands  
            commandText.contains("previous") || commandText.contains("back") || commandText.contains("last") -> {
                VoiceCommand.Previous
            }
            
            // Shuffle commands
            commandText.contains("shuffle on") -> {
                VoiceCommand.ShuffleOn
            }
            commandText.contains("shuffle off") -> {
                VoiceCommand.ShuffleOff
            }
            commandText.contains("shuffle") -> {
                VoiceCommand.Shuffle
            }
            
            // Repeat commands
            commandText.contains("repeat one") || commandText.contains("loop one") -> {
                VoiceCommand.RepeatOne
            }
            commandText.contains("repeat all") || commandText.contains("loop all") -> {
                VoiceCommand.RepeatAll
            }
            commandText.contains("repeat off") || commandText.contains("loop off") -> {
                VoiceCommand.RepeatOff
            }
            commandText.contains("repeat") || commandText.contains("loop") -> {
                VoiceCommand.Repeat
            }
            
            // Volume to an exact level: "set volume to 50", "volume 50 percent",
            // "volume to fifty" (number words included). Checked before the loose
            // up/down phrases below.
            volumeLevel != null -> {
                VoiceCommand.SetVolumePercent(volumeLevel)
            }
            commandText.contains("volume up") || commandText.contains("louder") || commandText.contains("increase volume") || commandText.contains("volume higher") -> {
                VoiceCommand.VolumeUp
            }
            commandText.contains("volume down") || commandText.contains("quieter") || commandText.contains("decrease volume") || commandText.contains("volume lower") -> {
                VoiceCommand.VolumeDown
            }
            // Unmute must be checked before Mute: "unmute" contains "mute"
            commandText.contains("unmute") -> {
                VoiceCommand.Unmute
            }
            commandText.contains("mute") || commandText.contains("silent") -> {
                VoiceCommand.Mute
            }
            
            // Speed commands
            commandText.contains("speed up") || commandText.contains("faster") -> {
                VoiceCommand.SpeedUp
            }
            commandText.contains("slow down") || commandText.contains("slower") -> {
                VoiceCommand.SlowDown
            }
            commandText.contains("normal speed") || commandText.contains("reset speed") -> {
                VoiceCommand.ResetSpeed
            }
            
            // Settings commands
            commandText.contains("dark mode on") || commandText.contains("dark theme on") || commandText.contains("enable dark mode") -> {
                VoiceCommand.SetDarkMode(true)
            }
            commandText.contains("dark mode off") || commandText.contains("dark theme off") || commandText.contains("disable dark mode") -> {
                VoiceCommand.SetDarkMode(false)
            }
            commandText.contains("dark mode") || commandText.contains("dark theme") -> {
                VoiceCommand.SetDarkMode(true)
            }
            commandText.contains("light mode on") || commandText.contains("light theme on") || commandText.contains("enable light mode") -> {
                VoiceCommand.SetDarkMode(false)
            }
            commandText.contains("light mode off") || commandText.contains("light theme off") -> {
                VoiceCommand.SetDarkMode(true)
            }
            commandText.contains("light mode") || commandText.contains("light theme") -> {
                VoiceCommand.SetDarkMode(false)
            }
            commandText.contains("toggle theme") || commandText.contains("switch theme") -> {
                VoiceCommand.ToggleTheme
            }
            
            // Lyrics commands
            commandText.contains("show lyrics") || commandText.contains("lyrics on") || commandText.contains("enable lyrics") -> {
                VoiceCommand.ShowLyrics
            }
            commandText.contains("hide lyrics") || commandText.contains("lyrics off") || commandText.contains("disable lyrics") -> {
                VoiceCommand.HideLyrics
            }
            commandText.contains("toggle lyrics") -> {
                VoiceCommand.ToggleLyrics
            }
            
            // Video commands
            commandText.contains("video on") || commandText.contains("show video") || commandText.contains("enable video") -> {
                VoiceCommand.EnableVideo
            }
            commandText.contains("video off") || commandText.contains("hide video") || commandText.contains("disable video") -> {
                VoiceCommand.DisableVideo
            }
            commandText.contains("toggle video") -> {
                VoiceCommand.ToggleVideo
            }
            
            // Like commands
            commandText.contains("like") || commandText.contains("favorite") || commandText.contains("love") -> {
                VoiceCommand.ToggleLike
            }
            
            // Queue commands
            commandText.contains("show queue") || commandText.contains("view queue") || commandText.contains("open queue") -> {
                VoiceCommand.ShowQueue
            }
            commandText.contains("clear queue") -> {
                VoiceCommand.ClearQueue
            }
            commandText.contains("add to queue") || commandText.contains("queue this") -> {
                VoiceCommand.AddToQueue
            }
            
            // Download commands
            commandText.contains("download this song") || commandText.contains("download song") || commandText.contains("download track") -> {
                VoiceCommand.DownloadCurrentSong
            }
            commandText.contains("download playlist") -> {
                VoiceCommand.DownloadCurrentPlaylist
            }
            commandText.contains("download album") -> {
                VoiceCommand.DownloadCurrentAlbum
            }
            
            // Open commands
            commandText.contains("go home") || commandText.contains("open home") -> {
                VoiceCommand.OpenHome
            }
            commandText.contains("go library") || commandText.contains("open library") -> {
                VoiceCommand.OpenLibrary
            }
            commandText.contains("go search") || commandText.contains("open search") -> {
                VoiceCommand.OpenSearch
            }
            commandText.contains("go settings") || commandText.contains("open settings") -> {
                VoiceCommand.OpenSettings
            }
            commandText.contains("open videos") || commandText.contains("go videos") || commandText.contains("show videos") -> {
                VoiceCommand.OpenVideos
            }
            commandText.contains("open downloads") || commandText.contains("go downloads") || commandText.contains("show downloads") || commandText.contains("downloaded videos") || commandText.contains("downloaded songs") -> {
                VoiceCommand.OpenDownloads
            }
            
            // Unknown command
            else -> VoiceCommand.Unknown(text)
        }
    }
}

sealed class VoiceCommand {
    // Playback
    data object Play : VoiceCommand()
    data object Pause : VoiceCommand()
    data object TogglePlayPause : VoiceCommand()
    data object Cancel : VoiceCommand()
    data object SeekToStart : VoiceCommand()
    data object Next : VoiceCommand()
    data object Previous : VoiceCommand()
    data object Shuffle : VoiceCommand()
    data object ShuffleOn : VoiceCommand()
    data object ShuffleOff : VoiceCommand()
    data object Repeat : VoiceCommand()
    data object RepeatOne : VoiceCommand()
    data object RepeatAll : VoiceCommand()
    data object RepeatOff : VoiceCommand()
    
    // Seek
    data class SeekForward(val milliseconds: Long) : VoiceCommand()
    data class SeekBackward(val milliseconds: Long) : VoiceCommand()
    
    // Volume
    data object VolumeUp : VoiceCommand()
    data object VolumeDown : VoiceCommand()
    data class SetVolumePercent(val percent: Int) : VoiceCommand()
    data object Mute : VoiceCommand()
    data object Unmute : VoiceCommand()
    
    // Speed
    data object SpeedUp : VoiceCommand()
    data object SlowDown : VoiceCommand()
    data object ResetSpeed : VoiceCommand()
    
    // Search
    data class Search(val query: String) : VoiceCommand()
    data class PlaySearch(val query: String) : VoiceCommand()
    
    // Settings
    data class SetDarkMode(val enabled: Boolean) : VoiceCommand()
    data object ToggleTheme : VoiceCommand()
    
    // Download commands
    data object DownloadCurrentSong : VoiceCommand()
    data object DownloadCurrentPlaylist : VoiceCommand()
    data object DownloadCurrentAlbum : VoiceCommand()
    
    // Lyrics
    data object ShowLyrics : VoiceCommand()
    data object HideLyrics : VoiceCommand()
    data object ToggleLyrics : VoiceCommand()
    
    // Video
    data object EnableVideo : VoiceCommand()
    data object DisableVideo : VoiceCommand()
    data object ToggleVideo : VoiceCommand()
    
    // Media
    data object ToggleLike : VoiceCommand()
    data object ShowQueue : VoiceCommand()
    data object ClearQueue : VoiceCommand()
    data object AddToQueue : VoiceCommand()
    
    // Navigation
    data object OpenHome : VoiceCommand()
    data object OpenLibrary : VoiceCommand()
    data object OpenSearch : VoiceCommand()
    data object OpenSettings : VoiceCommand()
    data object OpenVideos : VoiceCommand()
    data object OpenDownloads : VoiceCommand()
    
    // Wake word
    data object WakeWordDetected : VoiceCommand()
    
    // Unknown
    data class Unknown(val text: String) : VoiceCommand()
}
