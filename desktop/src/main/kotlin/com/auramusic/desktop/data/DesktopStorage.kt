package com.auramusic.desktop.data

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * JSON persistence shared by the desktop repositories.
 *
 * Everything the desktop app remembers lives in `~/.auramusic`, the same folder
 * that already holds `play_history.json`. Writes go to a temp file first so a
 * crash mid-write can never truncate the user's library.
 */
object DesktopStorage {
    val directory: File = File(System.getProperty("user.home"), ".auramusic")

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }
}

/** A single typed JSON document in the app data directory. */
class JsonFile<T>(
    private val name: String,
    private val serializer: KSerializer<T>,
    private val fallback: () -> T,
) {
    val file: File get() = File(DesktopStorage.directory, name)

    @Synchronized
    fun load(): T {
        val target = file
        if (!target.isFile) return fallback()
        return runCatching {
            DesktopStorage.json.decodeFromString(serializer, target.readText())
        }.getOrElse { fallback() }
    }

    @Synchronized
    fun save(value: T) {
        runCatching {
            val target = file
            target.parentFile?.mkdirs()
            val temp = File(target.parentFile, "$name.tmp")
            temp.writeText(DesktopStorage.json.encodeToString(serializer, value))
            if (!temp.renameTo(target)) {
                target.writeText(temp.readText())
                temp.delete()
            }
        }
    }
}
