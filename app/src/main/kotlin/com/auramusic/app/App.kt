/**
 * Auramusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.datastore.preferences.core.edit
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import com.auramusic.music.betterlyrics.BetterLyrics
import coil3.request.CachePolicy
import coil3.request.ErrorResult
import coil3.request.ImageResult
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.intercept.Interceptor
import com.auramusic.innertube.YouTube
import com.auramusic.innertube.models.YouTubeLocale
import com.auramusic.kugou.KuGou
import com.auramusic.lastfm.LastFM
import com.auramusic.app.BuildConfig
import com.auramusic.app.auth.GoogleAccountLogin
import com.auramusic.app.video.VideoPlaybackManager
import com.auramusic.app.constants.*
import com.auramusic.app.db.MusicDatabase
import com.auramusic.app.di.ApplicationScope
import com.auramusic.app.extensions.toEnum
import com.auramusic.app.extensions.toInetSocketAddress
import com.auramusic.app.notifications.NewReleaseNotificationChecker
import com.auramusic.app.notifications.NewReleaseNotificationScheduler
import com.auramusic.app.utils.CrashHandler
 import com.auramusic.app.utils.dataStore
 import com.auramusic.app.utils.get
 import com.auramusic.app.utils.reportException
 import com.auramusic.app.voice.VoiceFeedbackManager
 import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import timber.log.Timber
import java.net.Authenticator
import java.net.PasswordAuthentication
import java.net.Proxy
import java.util.Locale
import javax.inject.Inject
import javax.inject.Provider

@HiltAndroidApp
class App : Application(), SingletonImageLoader.Factory {

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    @Inject
    lateinit var voiceFeedbackManagerProvider: Provider<VoiceFeedbackManager>

    @Inject
    lateinit var databaseProvider: Provider<MusicDatabase>

    override fun onCreate() {
        super.onCreate()

        Timber.plant(Timber.DebugTree())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            Application.getProcessName() == "$packageName:tvpreview"
        ) {
            // Keep the Projectivy preview provider small. Full app startup initializes
            // account sync, voice, download indexing, and lyrics that the video provider
            // does not need; those allocations compete with Media3's audio/video codecs.
            return
        }
        
        // Install crash handler first
        CrashHandler.install(this)

        // Initialize Paxsenix synchronously so lyrics can be fetched immediately
        com.auramusic.paxsenix.Paxsenix.init(BuildConfig.VERSION_NAME)

        // Playback resolves video streams from wherever it is called - the overlay, a
        // resumed watch, autoplay - and each of those has to be able to tell that a
        // video is already on the device. None of them has injected dependencies, so the
        // context they need is set once here.
        com.auramusic.app.utils.AuraPlayerUtils.currentContextForDownloads = this

        // Downloaded videos are only played from disk if the store knows they are
        // there. It is read on whichever screen asked for the file, so anything
        // played before that screen has been visited - which is every download once
        // the app has been restarted - was resolved over the network instead, and a
        // download on a plane is a download that cannot be had.
        applicationScope.launch {
            com.auramusic.app.video.VideoDownloadStore.load(this@App)
        }

        applicationScope.launch {
            imageCacheSizeMb = dataStore.data
                .map { it[MaxImageCacheSizeKey] ?: 512 }
                .first()
        }

        // تهيئة إعدادات التطبيق عند الإقلاع
        applicationScope.launch {
            initializeSettings()
            observeSettingsChanges()
            // System-account tokens lapse after about an hour; re-mint the stored one so a
            // resumed session keeps its Google sign-in without prompting again.
            GoogleAccountLogin.silentRefresh(this@App)
            // Bring the account's Watch Later across so the Saved shelf is not an
            // island - only the music videos in it, matching what this side syncs out.
            VideoPlaybackManager.syncSavedVideosFromAccount(this@App)
        }
        
        // Initialize voice feedback manager (TTS)
        voiceFeedbackManagerProvider.get().initialize()
    }

    private suspend fun initializeSettings() {
        val settings = dataStore.data.first()
        val locale = Locale.getDefault()
        val languageTag = locale.language

        YouTube.locale = YouTubeLocale(
            gl = settings[ContentCountryKey]?.takeIf { it != SYSTEM_DEFAULT }
                ?: locale.country.takeIf { it in CountryCodeToName }
                ?: "US",
            hl = settings[ContentLanguageKey]?.takeIf { it != SYSTEM_DEFAULT }
                ?: locale.language.takeIf { it in LanguageCodeToName }
                ?: languageTag.takeIf { it in LanguageCodeToName }
                ?: "en"
        )

        if (languageTag == "zh-TW") {
            KuGou.useTraditionalChinese = true
        }

        // Initialize LastFM with API keys from BuildConfig (GitHub Secrets)
        LastFM.initialize(
            apiKey = BuildConfig.LASTFM_API_KEY.takeIf { it.isNotEmpty() } ?: "",
            secret = BuildConfig.LASTFM_SECRET.takeIf { it.isNotEmpty() } ?: ""
        )

        // Initialize BetterLyrics with API key from BuildConfig (GitHub Secrets)
        BetterLyrics.apiKey = BuildConfig.BETTERLYRICS_API_KEY.takeIf { it.isNotEmpty() } ?: ""

        if (settings[ProxyEnabledKey] == true) {
            val username = settings[ProxyUsernameKey].orEmpty()
            val password = settings[ProxyPasswordKey].orEmpty()
            val type = settings[ProxyTypeKey].toEnum(defaultValue = Proxy.Type.HTTP)

            if (username.isNotEmpty() || password.isNotEmpty()) {
                if (type == Proxy.Type.HTTP) {
                    YouTube.proxyAuth = Credentials.basic(username, password)
                } else {
                    Authenticator.setDefault(object : Authenticator() {
                        override fun getPasswordAuthentication(): PasswordAuthentication =
                            PasswordAuthentication(username, password.toCharArray())
                    })
                }
            }
            try {
                settings[ProxyUrlKey]?.let {
                    YouTube.proxy = Proxy(type, it.toInetSocketAddress())
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@App, getString(R.string.failed_to_parse_proxy), Toast.LENGTH_SHORT).show()
                }
                reportException(e)
            }
        }

        YouTube.useLoginForBrowse = settings[UseLoginForBrowse] ?: true

        val channel = NotificationChannel(
            "updates",
            getString(R.string.update_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = getString(R.string.update_channel_desc)
            enableVibration(true)
            enableLights(true)
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)

        nm.createNotificationChannel(
            NotificationChannel(
                NewReleaseNotificationChecker.CHANNEL_ID,
                getString(R.string.new_releases_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.new_releases_channel_desc)
            }
        )

        if (settings[NewReleaseNotificationsEnabledKey] ?: true) {
            NewReleaseNotificationScheduler.schedule(this)
            NewReleaseNotificationChecker.check(this, databaseProvider.get())
        } else {
            NewReleaseNotificationScheduler.cancel(this)
        }
    }

    private fun observeSettingsChanges() {
        applicationScope.launch(Dispatchers.IO) {
            dataStore.data
                .map { it[VisitorDataKey] }
                .distinctUntilChanged()
                .collect { visitorData ->
                    YouTube.visitorData = visitorData?.takeIf { it != "null" }
                        ?: YouTube.visitorData().getOrNull()?.also { newVisitorData ->
                            dataStore.edit { settings ->
                                settings[VisitorDataKey] = newVisitorData
                            }
                        }
                }
        }

        applicationScope.launch(Dispatchers.IO) {
            dataStore.data
                .map { it[DataSyncIdKey] }
                .distinctUntilChanged()
                .collect { dataSyncId ->
                    YouTube.dataSyncId = dataSyncId?.let {
                        it.takeIf { it.isNotBlank() && it != "null" && !it.contains("||") }
                            ?: it.takeIf { it.endsWith("||") }?.substringBefore("||")
                            ?: it.substringAfter("||")
                    }?.takeIf { it.isNotBlank() && it != "null" }
                }
        }

        applicationScope.launch(Dispatchers.IO) {
            dataStore.data
                .map { it[InnerTubeCookieKey] }
                .distinctUntilChanged()
                .collect { cookie ->
                    try {
                        YouTube.cookie = cookie
                    } catch (e: Exception) {
                        Timber.e(e, "Could not parse cookie. Clearing existing cookie.")
                        forgetAccount(this@App)
                    }
                }
        }

        applicationScope.launch(Dispatchers.IO) {
            dataStore.data
                .map { it[InnerTubeOAuthTokenKey] }
                .distinctUntilChanged()
                .collect { token ->
                    YouTube.oauthToken = token?.takeIf { it.isNotBlank() }
                }
        }

        applicationScope.launch(Dispatchers.IO) {
            dataStore.data
                .map { it[LastFMSessionKey] }
                .distinctUntilChanged()
                .collect { session ->
                    try {
                        LastFM.sessionKey = session
                    } catch (e: Exception) {
                        Timber.e("Error while loading last.fm session key. %s", e.message)
                    }
                }
        }

        applicationScope.launch(Dispatchers.IO) {
            dataStore.data
                .map { it[NewReleaseNotificationsEnabledKey] ?: true }
                .distinctUntilChanged()
                .collect { enabled ->
                    if (enabled) {
                        NewReleaseNotificationScheduler.schedule(this@App)
        NewReleaseNotificationChecker.check(this@App, databaseProvider.get())
                    } else {
                        NewReleaseNotificationScheduler.cancel(this@App)
                    }
                }
        }
    }

    // Read once at startup on a background thread. newImageLoader() is called by
    // Coil on the main thread, so it must not block waiting for settings.
    @Volatile private var imageCacheSizeMb: Int = 512

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val isTv = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
        val defaultCacheSize = if (isTv) 64 else 512 // Smaller default for TV to prevent storage accumulation
        val cacheSize = imageCacheSizeMb.takeIf { it > 0 } ?: defaultCacheSize
        return ImageLoader.Builder(this).apply {
            crossfade(true)
            allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            // Memory cache for fast image loading (prevents network requests on recomposition)
            memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, if (isTv) 0.15 else 0.25) // Smaller memory cache for TV
                    .build()
            }
            // Retry YouTube video poster thumbnails with a lower-quality variant when the
            // requested size (e.g. maxresdefault.jpg) returns a 404. Not every YouTube video
            // has a maxresdefault image, which left video-song album art blank across the app.
            // hqdefault/sddefault exist for (essentially) every video, so they are safe fallbacks.
            components {
                add(object : Interceptor {
                    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
                        val result = chain.proceed()
                        val data = chain.request.data as? String ?: return result
                        if (result is ErrorResult && data.contains("i.ytimg.com")) {
                            val fallbacks = listOf("hqdefault.jpg", "sddefault.jpg")
                                .map { fb -> data.replace("maxresdefault.jpg", fb) }
                                .filter { it != data }
                            for (fallback in fallbacks) {
                                val fbResult = chain.withRequest(
                                    chain.request.newBuilder().data(fallback).build()
                                ).proceed()
                                if (fbResult !is ErrorResult) return fbResult
                            }
                        }
                        return result
                    }
                })
            }
            if (cacheSize == 0) {
                diskCachePolicy(CachePolicy.DISABLED)
            } else {
                diskCache(
                    DiskCache.Builder()
                        .directory(cacheDir.resolve("coil"))
                        .maxSizeBytes(cacheSize * 1024 * 1024L)
                        .build()
                )
            }
        }.build()
    }

    companion object {
        suspend fun forgetAccount(context: Context) {
            val staleToken = context.dataStore[InnerTubeOAuthTokenKey]
            context.dataStore.edit { settings ->
                settings.remove(InnerTubeCookieKey)
                settings.remove(InnerTubeOAuthTokenKey)
                settings.remove(OAuthAccountKey)
                settings.remove(VisitorDataKey)
                settings.remove(DataSyncIdKey)
                settings.remove(AccountNameKey)
                settings.remove(AccountEmailKey)
                settings.remove(AccountChannelHandleKey)
            }
            staleToken?.let { token ->
                runCatching {
                    android.accounts.AccountManager.get(context)
                        .invalidateAuthToken("com.google", token)
                }
            }
        }
    }
}
