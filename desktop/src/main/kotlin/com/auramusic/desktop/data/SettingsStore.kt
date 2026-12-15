package com.auramusic.desktop.data

import com.auramusic.desktop.domain.AppSettings
import com.auramusic.desktop.ui.theme.AppTheme
import kotlinx.serialization.Serializable

@Serializable
data class StoredSettings(
    val theme: String = AppTheme.DARK.name,
    val dynamicTheme: Boolean = true,
    val audioNormalize: Boolean = false,
    val skipSilence: Boolean = false,
    val defaultVolume: Int = 100,
    val autoplayRadio: Boolean = true,
    val sponsorBlock: Boolean = true,
    val hideVideoSongs: Boolean = false,
    val chartsCountry: String = "US",
    val equalizerEnabled: Boolean = false,
    val liquidGlass: Boolean = false,
    val equalizerBands: List<Float> = List(EQUALIZER_BAND_COUNT) { 0f },
) {
    fun toSettings() = AppSettings(
        theme = runCatching { AppTheme.valueOf(theme) }.getOrDefault(AppTheme.DARK),
        dynamicTheme = dynamicTheme,
        audioNormalize = audioNormalize,
        skipSilence = skipSilence,
        defaultVolume = defaultVolume,
        autoplayRadio = autoplayRadio,
        sponsorBlock = sponsorBlock,
        hideVideoSongs = hideVideoSongs,
        chartsCountry = chartsCountry,
        equalizerEnabled = equalizerEnabled,
        equalizerBands = equalizerBands.normalizedBands(),
    )

    companion object {
        fun fromSettings(settings: AppSettings) = StoredSettings(
            theme = settings.theme.name,
            dynamicTheme = settings.dynamicTheme,
            audioNormalize = settings.audioNormalize,
            skipSilence = settings.skipSilence,
            defaultVolume = settings.defaultVolume,
            autoplayRadio = settings.autoplayRadio,
            sponsorBlock = settings.sponsorBlock,
            hideVideoSongs = settings.hideVideoSongs,
            chartsCountry = settings.chartsCountry,
            equalizerEnabled = settings.equalizerEnabled,
            equalizerBands = settings.equalizerBands.normalizedBands(),
        )
    }
}

/** 10-band graphic equalizer, matching the mobile app's frequency layout. */
const val EQUALIZER_BAND_COUNT = 10

val EQUALIZER_FREQUENCIES = listOf(31, 62, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000)

fun List<Float>.normalizedBands(): List<Float> =
    List(EQUALIZER_BAND_COUNT) { index -> getOrNull(index)?.coerceIn(-12f, 12f) ?: 0f }

/** Persists [AppSettings] so theme, volume, EQ and playback options survive a restart. */
class SettingsStore(
    private val file: JsonFile<StoredSettings> = JsonFile(
        "settings.json",
        StoredSettings.serializer(),
        ::StoredSettings,
    ),
) {
    fun load(): AppSettings = file.load().toSettings()

    fun save(settings: AppSettings) = file.save(StoredSettings.fromSettings(settings))
}
