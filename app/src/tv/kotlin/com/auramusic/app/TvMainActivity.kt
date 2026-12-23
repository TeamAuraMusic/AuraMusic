/**
 * Auramusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.app


import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.res.Configuration
import android.os.Bundle
import android.os.IBinder
import android.util.DisplayMetrics

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.lifecycleScope
 import com.auramusic.app.LocalDatabase
 import com.auramusic.app.LocalPlayerConnection
import com.auramusic.app.constants.DarkModeKey
import com.auramusic.app.constants.TvBackgroundPlaybackKey
import com.auramusic.app.constants.DynamicThemeKey
import com.auramusic.app.constants.FontBoldnessKey
import com.auramusic.app.constants.FontScaleKey
import com.auramusic.app.constants.PureBlackKey
import com.auramusic.app.constants.SelectedFontKey
import com.auramusic.app.constants.SelectedThemeColorKey
import com.auramusic.app.constants.ContentCountryKey
import com.auramusic.app.constants.CountryCodeToName
import com.auramusic.app.constants.SYSTEM_DEFAULT
import com.auramusic.app.constants.UiScaleKey
 import com.auramusic.app.db.MusicDatabase
 import com.auramusic.app.listentogether.ListenTogetherManager
import com.auramusic.app.models.toMediaMetadata
 import com.auramusic.app.playback.MusicService
import com.auramusic.app.tv.tvRecommendationMediaId
 import com.auramusic.app.playback.MusicService.MusicBinder
 import com.auramusic.app.playback.PlayerConnection
import com.auramusic.app.video.VideoPlaybackManager
import com.auramusic.app.playback.queues.YouTubeQueue
import com.auramusic.app.tv.TvRecommendationHelper
import com.auramusic.app.tv.TvRecommendationWorkScheduler
 import com.auramusic.app.ui.component.LocalMenuState
 import com.auramusic.app.ui.theme.AuraMusicTheme
import com.auramusic.app.ui.theme.DefaultThemeColor
import com.auramusic.app.ui.screens.settings.DarkMode
import com.auramusic.app.ui.tv.TvApp
import com.auramusic.app.utils.SyncUtils
import com.auramusic.app.utils.dataStore
import com.auramusic.app.utils.rememberEnumPreference
import com.auramusic.app.utils.rememberPreference
import com.auramusic.innertube.YouTube
import com.auramusic.innertube.models.WatchEndpoint
import com.auramusic.innertube.models.YouTubeLocale
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.Locale
import javax.inject.Inject

/**
 * Activity that hosts the Android TV (Compose) shell for AuraMusic.
 *
 * It owns the [PlayerConnection] lifecycle and exposes it as a flow that the
 * Compose UI observes. This avoids the race where fragments/screens were
 * being created with a `null` player connection because the [MusicService]
 * binds asynchronously after `onCreate`.
 */
@AndroidEntryPoint
class TvMainActivity : ComponentActivity() {

    /**
     * Design reference width (in dp) for the TV UI.
     *
     * TV devices report wildly different densities: Google TV hardware
     * (Chromecast with Google TV, Google TV Streamer, Google TV sets) reports
     * xhdpi (320dpi -> 960dp at 1080p) per the Android TV MDPI design
     * reference, while many Android TV boxes under-report density (160-213dpi
     * -> 1443-1920dp at 1080p). The same physical TV therefore yields a very
     * different dp viewport, so the layout (which was tuned on the wider
     * Android-TV dp sizes) comes out cramped and inconsistent on Google TV.
     *
     * We normalise density so every TV renders at the same reference width
     * (1920dp at 1080p), making Google TV and Android TV render identically.
     */
    private companion object {
        const val TV_REFERENCE_WIDTH_DP = 1920
    }

    override fun attachBaseContext(newBase: Context) {
        val configuration = Configuration(newBase.resources.configuration)
        try {
            val widthPx = newBase.resources.displayMetrics.widthPixels
            if (widthPx > 0) {
                val targetDensityDpi =
                    (widthPx * DisplayMetrics.DENSITY_DEFAULT.toFloat() / TV_REFERENCE_WIDTH_DP).toInt()
                        .coerceIn(DisplayMetrics.DENSITY_LOW, 640)
                if (targetDensityDpi != configuration.densityDpi) {
                    configuration.densityDpi = targetDensityDpi
                }
            }
        } catch (e: Exception) {
            Timber.tag("TvMainActivity").w(e, "Failed to normalise TV display density")
        }
        super.attachBaseContext(newBase)
        applyOverrideConfiguration(configuration)
    }

    @Inject
    lateinit var database: MusicDatabase

    @Inject
    lateinit var listenTogetherManager: ListenTogetherManager

    @Inject
    lateinit var syncUtils: SyncUtils

    private val playerConnectionFlow = MutableStateFlow<PlayerConnection?>(null)
    private var serviceBound = false
    private var handledMediaId: String? = null
    // Mirrors TvBackgroundPlaybackKey so onStop can decide synchronously
    // whether leaving the screen should pause the player.
    private var backgroundPlaybackEnabled = true

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? MusicBinder
            if (binder == null) {
                Timber.tag("TvMainActivity").e("Music service returned an invalid binder")
                rebindMusicService()
                return
            }
            try {
                disposePlayerConnection()
                val connection = PlayerConnection(
                    this@TvMainActivity,
                    binder,
                    database,
                    lifecycleScope,
                )
                listenTogetherManager.setPlayerConnection(connection)
                // The video side shares this player instead of owning one.
                VideoPlaybackManager.attachSharedPlayer(connection)
                playerConnectionFlow.value = connection
                handleProgramIntent(this@TvMainActivity.intent, connection)
                Timber.tag("TvMainActivity").d("PlayerConnection created successfully")
            } catch (e: Exception) {
                Timber.tag("TvMainActivity").e(e, "Failed to create PlayerConnection")
                rebindMusicService()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Timber.tag("TvMainActivity").w("Music service disconnected")
            disposePlayerConnection()
        }

        override fun onBindingDied(name: ComponentName?) {
            Timber.tag("TvMainActivity").w("Music service binding died; reconnecting")
            disposePlayerConnection()
            rebindMusicService()
        }

        override fun onNullBinding(name: ComponentName?) {
            Timber.tag("TvMainActivity").e("Music service returned a null binding; reconnecting")
            disposePlayerConnection()
            rebindMusicService()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        TvRecommendationWorkScheduler.ensureScheduled(applicationContext)
        TvRecommendationHelper.scheduleUpdate(applicationContext)
        
        // Initialize sync on TV launch
        lifecycleScope.launch {
            syncUtils.tryAutoSync()
        }

        lifecycleScope.launch {
            dataStore.data
                .map { it[TvBackgroundPlaybackKey] ?: true }
                .distinctUntilChanged()
                .collect { backgroundPlaybackEnabled = it }
        }
        
          setContent {
              val playerConnection by playerConnectionFlow.collectAsState()

              // Theme preferences
              val darkMode by rememberEnumPreference(DarkModeKey, com.auramusic.app.ui.screens.settings.DarkMode.AUTO)
              val isSystemInDarkTheme = isSystemInDarkTheme()
              val useDarkTheme = when (darkMode) {
                  com.auramusic.app.ui.screens.settings.DarkMode.AUTO -> isSystemInDarkTheme
                  com.auramusic.app.ui.screens.settings.DarkMode.ON -> true
                  com.auramusic.app.ui.screens.settings.DarkMode.OFF -> false
              }

              val pureBlack by rememberPreference(PureBlackKey, defaultValue = false)
              val dynamicTheme by rememberPreference(DynamicThemeKey, defaultValue = true)
              val selectedThemeColorInt by rememberPreference(SelectedThemeColorKey, defaultValue = DefaultThemeColor.toArgb())
              val selectedThemeColor = Color(selectedThemeColorInt)
              val dynamicThemeSupported = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
              val themeColor = if (dynamicTheme && dynamicThemeSupported) DefaultThemeColor else selectedThemeColor
              val selectedFont by rememberPreference(SelectedFontKey, defaultValue = "DEFAULT")
              val fontScale by rememberPreference(FontScaleKey, defaultValue = 1.15f)
              val fontBoldness by rememberPreference(FontBoldnessKey, defaultValue = 0f)
              // The television's own display size is not ours to change, and plenty of
              // sets leave it at the smallest step with nothing to raise it. This is the
              // app's own scaling, so the UI can be made the size it needs to be without
              // leaving the app or waiting on the device.
              val uiScale by rememberPreference(UiScaleKey, defaultValue = 1f)

              // Sync content country with YouTube so region-locked content is filtered correctly.
              val contentCountry by rememberPreference(ContentCountryKey, SYSTEM_DEFAULT)
              YouTube.locale = YouTubeLocale(
                  gl = contentCountry.takeIf { it != SYSTEM_DEFAULT }
                      ?: Locale.getDefault().country.takeIf { it in CountryCodeToName }
                      ?: "US",
                  hl = "en",
              )

              AuraMusicTheme(
                  darkTheme = useDarkTheme,
                  pureBlack = pureBlack,
                  themeColor = themeColor,
                  selectedFont = selectedFont,
                  // Text follows both: the reading scale and the UI scale are two
                  // dials on the same problem, and either alone leaves part of it
                  // unaddressed - larger text on a layout sized for small text clips.
                  fontScale = fontScale * uiScale,
                  fontBoldness = fontBoldness,
              ) {
                  // Everything measured in dp - spacing, icons, touch targets - grows
                  // with the UI scale alone. The font scale is left exactly as the
                  // system has it, because text has already been scaled through the
                  // typography above and scaling it again here would square the two.
                  val baseDensity = LocalDensity.current
                  val scaledDensity = remember(baseDensity, uiScale) {
                      Density(
                          density = baseDensity.density * uiScale,
                          fontScale = baseDensity.fontScale,
                      )
                  }
                  CompositionLocalProvider(
                      LocalDensity provides scaledDensity,
                      LocalDatabase provides database,
                      LocalPlayerConnection provides playerConnection
                  ) {
                      TvApp(
                          playerConnection = playerConnection,
                      )
                  }
              }
          }
    }

    override fun onStart() {
        super.onStart()
        bindMusicService()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handledMediaId = null
        playerConnectionFlow.value?.let { handleProgramIntent(intent, it) }
    }

    private fun handleProgramIntent(intent: Intent, connection: PlayerConnection) {
        val mediaId = tvRecommendationMediaId(intent) ?: return
        if (handledMediaId == mediaId) return
        handledMediaId = mediaId

        lifecycleScope.launch(Dispatchers.IO) {
            YouTube.queue(listOf(mediaId), null)
                .onSuccess { items ->
                    val item = items.firstOrNull() ?: return@onSuccess
                    withContext(Dispatchers.Main) {
                        connection.playQueue(
                            YouTubeQueue(
                                WatchEndpoint(videoId = item.id),
                                item.toMediaMetadata(),
                            ),
                        )
                    }
                }
                .onFailure { Timber.tag("TvMainActivity").w(it, "Failed to open TV recommendation $mediaId") }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!backgroundPlaybackEnabled && !isChangingConfigurations) {
            // Background playback is off: leaving the TV app silences the
            // player instead of letting the service keep playing behind other apps.
            playerConnectionFlow.value?.player?.pause()
        }
    }

    private fun disposePlayerConnection() {
        listenTogetherManager.setPlayerConnection(null)
        playerConnectionFlow.value?.dispose()
        playerConnectionFlow.value = null
    }

    private fun bindMusicService() {
        if (!serviceBound && !isFinishing && !isDestroyed) {
            serviceBound = bindService(
                Intent(this, MusicService::class.java),
                serviceConnection,
                BIND_AUTO_CREATE,
            )
        }
    }

    private fun rebindMusicService() {
        if (serviceBound) {
            runCatching { unbindService(serviceConnection) }
            serviceBound = false
        }
        lifecycleScope.launch {
            delay(250)
            bindMusicService()
        }
    }

    override fun onDestroy() {
        if (serviceBound) {
            try {
                unbindService(serviceConnection)
            } catch (e: IllegalArgumentException) {
                Timber.tag("TvMainActivity").w(e, "Service was not bound")
            }
            serviceBound = false
        }
        disposePlayerConnection()
        super.onDestroy()
    }
}
