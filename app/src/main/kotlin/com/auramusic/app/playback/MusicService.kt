/**
 * Auramusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:Suppress("DEPRECATION")

package com.auramusic.app.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.app.ForegroundServiceStartNotAllowedException
import android.database.SQLException
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.net.ConnectivityManager
import android.os.Binder
import android.os.Build
import android.os.Looper
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Player.EVENT_POSITION_DISCONTINUITY
import androidx.media3.common.Player.EVENT_TIMELINE_CHANGED
import androidx.media3.common.Player.REPEAT_MODE_ALL
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.REPEAT_MODE_ONE
import androidx.media3.common.Player.STATE_IDLE
import androidx.media3.common.Timeline
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaController
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.MoreExecutors
import com.auramusic.innertube.YouTube
import com.auramusic.innertube.models.SongItem
import com.auramusic.innertube.models.WatchEndpoint
import com.auramusic.lastfm.LastFM
import com.auramusic.app.MainActivity
import com.auramusic.app.R
import com.auramusic.app.constants.AudioNormalizationKey
import com.auramusic.app.constants.AudioOffload
import com.auramusic.app.constants.AudiobookIdsKey
import com.auramusic.app.constants.AudiobookPositionsKey
import com.auramusic.app.constants.AudioQualityKey
import com.auramusic.app.constants.AudioQuality
import com.auramusic.app.utils.YTPlayerUtils
import com.auramusic.app.sponsorblock.SponsorBlockManager
import kotlinx.coroutines.flow.firstOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import com.auramusic.app.constants.AutoDownloadOnLikeKey
import com.auramusic.app.constants.AutoLoadMoreKey
import com.auramusic.app.constants.AutoSkipNextOnErrorKey
import com.auramusic.app.constants.DisableLoadMoreWhenRepeatAllKey
import com.auramusic.app.constants.DiscordUseDetailsKey
import com.auramusic.app.constants.EnableDiscordRPCKey
import com.auramusic.app.constants.VideoQuality
import com.auramusic.app.constants.VideoCodec
import com.auramusic.app.constants.VideoCodecKey
import com.auramusic.app.constants.VideoQualityKey
import com.auramusic.app.constants.AutomixEnabledKey
import com.auramusic.app.constants.AutomixBlendPercentKey
import com.auramusic.app.discord.DiscordActivity
import com.auramusic.app.discord.DiscordActivityBuilder
import com.auramusic.app.discord.DiscordDefaults
import com.auramusic.app.discord.DiscordRpcManager
import com.auramusic.app.discord.PresenceStatus
import com.auramusic.app.constants.EnableLastFMScrobblingKey
import com.auramusic.app.constants.HideExplicitKey
import com.auramusic.app.constants.HideVideoSongsKey
import com.auramusic.app.constants.HistoryDuration
import com.auramusic.app.constants.LastFMUseNowPlaying
import com.auramusic.app.constants.LastPlayedMediaKindKey
import com.auramusic.app.constants.LateNightModeKey
import com.auramusic.app.constants.MediaSessionConstants.CommandToggleLike
import com.auramusic.app.constants.MediaSessionConstants.CommandToggleRepeatMode
import com.auramusic.app.constants.MediaSessionConstants.CommandToggleShuffle
import com.auramusic.app.constants.MediaSessionConstants.CommandToggleStartRadio
import com.auramusic.app.constants.PauseListenHistoryKey
import com.auramusic.app.constants.PauseOnMute
import com.auramusic.app.constants.PersistentQueueKey
import com.auramusic.app.constants.PersistentShuffleAcrossQueuesKey
import com.auramusic.app.constants.PlayerVolumeKey
import com.auramusic.app.constants.RememberShuffleAndRepeatKey
import com.auramusic.app.constants.RepeatModeKey
import com.auramusic.app.constants.ScrobbleDelayPercentKey
import com.auramusic.app.constants.ScrobbleDelaySecondsKey
import com.auramusic.app.constants.ScrobbleMinSongDurationKey
import com.auramusic.app.constants.ShowLyricsKey
import com.auramusic.app.constants.ShuffleModeKey
import com.auramusic.app.constants.ShufflePlaylistFirstKey
import com.auramusic.app.constants.SimilarContent
import com.auramusic.app.constants.SponsorBlockEnabledKey
import com.auramusic.app.constants.SponsorBlockSkipFillerKey
import com.auramusic.app.constants.SponsorBlockSkipInteractionKey
import com.auramusic.app.constants.SponsorBlockSkipIntroKey
import com.auramusic.app.constants.SponsorBlockSkipMusicOffTopicKey
import com.auramusic.app.constants.SponsorBlockSkipOutroKey
import com.auramusic.app.constants.SponsorBlockSkipPreviewKey
import com.auramusic.app.constants.SponsorBlockSkipSelfPromoKey
import com.auramusic.app.constants.SponsorBlockSkipSponsorKey
import com.auramusic.app.constants.SkipSilenceInstantKey
import com.auramusic.app.constants.SkipSilenceKey
import com.auramusic.app.db.MusicDatabase
import com.auramusic.app.db.entities.ArtistEntity
import com.auramusic.app.db.entities.Event
import com.auramusic.app.db.entities.FormatEntity
import com.auramusic.app.db.entities.LyricsEntity
import com.auramusic.app.db.entities.RelatedSongMap
import com.auramusic.app.db.entities.Song
import com.auramusic.app.di.DownloadCache
import com.auramusic.app.di.PlayerCache
import com.auramusic.app.eq.EqualizerService
import com.auramusic.app.eq.audio.VocalSuppressionAudioProcessor
import com.auramusic.app.eq.audio.CustomEqualizerAudioProcessor
import com.auramusic.app.eq.data.EQProfileRepository
import com.auramusic.app.extensions.SilentHandler
import com.auramusic.app.extensions.collect
import com.auramusic.app.extensions.collectLatest
import com.auramusic.app.extensions.currentMetadata
import com.auramusic.app.extensions.findNextMediaItemById
import com.auramusic.app.extensions.mediaItems
import com.auramusic.app.extensions.metadata
import com.auramusic.app.extensions.setOffloadEnabled
import com.auramusic.app.extensions.toEnum
import com.auramusic.app.extensions.toMediaItem
import com.auramusic.app.extensions.toPersistQueue
import com.auramusic.app.extensions.toQueue
import com.auramusic.app.lyrics.LyricsHelper
import com.auramusic.app.models.MediaMetadata
import com.auramusic.app.models.PersistPlayerState
import com.auramusic.app.models.PersistQueue
import com.auramusic.app.models.toMediaMetadata
import com.auramusic.app.playback.audio.SilenceDetectorAudioProcessor
import com.auramusic.app.playback.audio.DynamicRangeCompressionAudioProcessor
import com.auramusic.app.playback.audio.NormalizationGainAudioProcessor
import com.auramusic.app.playback.queues.EmptyQueue
import com.auramusic.app.playback.queues.Queue
import com.auramusic.app.playback.queues.YouTubeQueue
import com.auramusic.app.playback.queues.filterExplicit
import com.auramusic.app.playback.queues.filterVideoSongs
import com.auramusic.app.subtitles.SubtitleInfo
import com.auramusic.app.video.VideoPlaybackManager
import com.auramusic.app.utils.CoilBitmapLoader
import com.auramusic.app.utils.AuraPlayerUtils
import com.auramusic.app.utils.NetworkConnectivityObserver
import com.auramusic.app.utils.AUDIOBOOK_MIN_DURATION_SECONDS
import com.auramusic.app.utils.AUDIOBOOK_RESUME_THRESHOLD_MS
import com.auramusic.app.utils.ScrobbleManager
import com.auramusic.app.utils.SyncUtils
import com.auramusic.app.utils.dataStore
import com.auramusic.app.utils.decodeAudiobookIds
import com.auramusic.app.utils.decodeAudiobookPositions
import com.auramusic.app.utils.encodeAudiobookPositions
import com.auramusic.app.utils.get
import com.auramusic.app.utils.getOrDefault
import com.auramusic.app.utils.reportException
import com.auramusic.app.widget.AuraMusicWidgetManager
import com.auramusic.app.widget.MusicWidgetReceiver
import com.auramusic.app.widget.CompactSquareWidgetReceiver
import com.auramusic.app.widget.CompactWideWidgetReceiver
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import timber.log.Timber
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.util.concurrent.atomic.AtomicLong
import java.time.LocalDateTime
import javax.inject.Inject
import com.auramusic.innertube.PoTokenProvider
import kotlin.coroutines.coroutineContext
import kotlin.time.Duration.Companion.seconds

private const val INSTANT_SILENCE_SKIP_STEP_MS = 15_000L
private const val INSTANT_SILENCE_SKIP_SETTLE_MS = 350L

private data class SponsorBlockPreferences(
    val enabled: Boolean,
    val skipSponsor: Boolean,
    val skipSelfPromo: Boolean,
    val skipInteraction: Boolean,
    val skipIntro: Boolean,
    val skipOutro: Boolean,
    val skipPreview: Boolean,
    val skipMusicOffTopic: Boolean,
    val skipFiller: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@androidx.annotation.OptIn(UnstableApi::class)
@AndroidEntryPoint
class MusicService :
    MediaLibraryService(),
    Player.Listener,
    PlaybackStatsListener.Callback {
    @Inject
    lateinit var database: MusicDatabase

    @Inject
    lateinit var lyricsHelper: LyricsHelper

    @Inject
    lateinit var syncUtils: SyncUtils

    @Inject
    lateinit var downloadUtil: DownloadUtil

    @Inject
    lateinit var mediaLibrarySessionCallback: MediaLibrarySessionCallback

    @Inject
    lateinit var equalizerService: EqualizerService

    @Inject
    lateinit var eqProfileRepository: EQProfileRepository

    @Inject
    lateinit var widgetManager: AuraMusicWidgetManager

    @Inject
    lateinit var poTokenProvider: PoTokenProvider

    private lateinit var audioManager: AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var lastAudioFocusState = AudioManager.AUDIOFOCUS_NONE
    private var wasPlayingBeforeAudioFocusLoss = false
    private var hasAudioFocus = false
    private var reentrantFocusGain = false
    private var wasPlayingBeforeVolumeMute = false
    private var isPausedByVolumeMute = false
    private var dynamicRangeCompressionProcessor: DynamicRangeCompressionAudioProcessor? = null

    private lateinit var foregroundNotification: Notification

    @Volatile
    private var latestMediaNotification: Notification? = null

    /**
     * The last media notification we actually rendered. [latestMediaNotification] is
     * cleared when the video player takes the shade over, so without this a rebuild
     * that media3 declines to repost would fall back to the control-less bootstrap
     * card and leave the user with a placeholder they cannot operate.
     */
    private var previousMediaNotification: Notification? = null

    /**
     * True while the in-app video player owns the notification shade. While set,
     * the music service suppresses every media3 notification update, otherwise
     * the connected controller (bound by the activity) keeps re-posting the music
     * notification — often with stale/previous song metadata — and stomps over the
     * video's notification.
     */
    @Volatile
    private var videoTakeoverActive = false

    @Volatile
    private var projectivyPreviewFocused = false

    @Volatile
    private var projectivyPreviewTitle: String? = null

    private var automixEnabled = false
    private var automixBlendPercent = 90f
    
    private var automixTriggerJob: Job? = null
    /**
     * The blend trigger, held as a player message rather than a timer.
     *
     * A coroutine delay counts wall-clock time: pause the song for half a minute and
     * it keeps running, so the blend fires in the middle of the next song and the
     * track appears to skip itself. A message positioned on the player's own clock
     * only arrives when playback actually reaches it, and follows seeks and pauses.
     */
    private var automixTriggerMessage: PlayerMessage? = null

    /** Builds and prepares the secondary player ahead of the blend. */
    private var automixWarmupJob: Job? = null

    /** Abandons a blend whose incoming track never reached READY. */
    private var automixDeadlineJob: Job? = null
    
    private val secondaryPlayerListener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            Timber.tag(TAG).e(error, "Secondary player error")
            secondaryPlayer?.let { failedPlayer ->
                failedPlayer.stop()
                failedPlayer.clearMediaItems()
                playerSilenceProcessors.remove(failedPlayer)
                failedPlayer.release()
            }
            secondaryPlayer = null
        }
    }

    private var scope = CoroutineScope(Dispatchers.Main) + Job()
    
    private val binder = MusicBinder()

    inner class MusicBinder : Binder() {
        val service: MusicService
            get() = this@MusicService
    }

    private lateinit var connectivityManager: ConnectivityManager
    lateinit var connectivityObserver: NetworkConnectivityObserver
    val waitingForNetworkConnection = MutableStateFlow(false)
    private val isNetworkConnected = MutableStateFlow(false)

    private lateinit var audioQuality: com.auramusic.app.constants.AudioQuality

    private var currentQueue: Queue = EmptyQueue
    private var currentQueueGeneration = 0L
    var queueTitle: String? = null

    /** One writer at a time: two threads in the same file would interleave and corrupt it. */
    private val persistMutex = Mutex()

    /** Orders saves so a slower, older one cannot overwrite a newer result. */
    private val persistGeneration = AtomicLong()

    /** Only ever touched while [persistMutex] is held. */
    private var persistWrittenGeneration = 0L

    /**
     * Mirrors [PersistentQueueKey].
     *
     * Reading a DataStore preference is a `runBlocking` call, and this check sits inside
     * ExoPlayer listener callbacks, so asking the store directly stalled the main thread on every
     * playback state change. The value is loaded once at startup and kept current by a collector.
     */
    @Volatile
    private var queuePersistenceEnabled = true

    val currentMediaMetadata = MutableStateFlow<com.auramusic.app.models.MediaMetadata?>(null)
    private val currentSong =
        currentMediaMetadata
            .flatMapLatest { mediaMetadata ->
                database.song(mediaMetadata?.id)
            }.stateIn(scope, SharingStarted.Lazily, null)
    private val currentFormat =
        currentMediaMetadata.flatMapLatest { mediaMetadata ->
            database.format(mediaMetadata?.id)
        }

    private fun MediaMetadata.toDiscordSong() =
        Song(
            song = toSongEntity(),
            artists = artists.map { artist ->
                ArtistEntity(
                    id = artist.id ?: "discord:${artist.name}",
                    name = artist.name,
                )
            },
            album = null,
        )

    /**
     * The playing video shaped like a track. Widgets, Discord and the scrobbler all speak
     * [MediaMetadata]/[Song], so the video path reuses those shapes instead of teaching
     * every integration about video sessions.
     */
    private fun guestVideoMetadata(): MediaMetadata? {
        val session = VideoPlaybackManager.uiState.value.session ?: return null
        val durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
        return MediaMetadata(
            id = session.videoId,
            title = session.title,
            artists = listOf(
                MediaMetadata.Artist(
                    id = session.channelId,
                    name = session.channelName.ifBlank { session.channelId ?: "YouTube" },
                ),
            ),
            duration = (durationMs / 1000).toInt(),
            // The video's own picture. The channel avatar was used here, which is a
            // round profile shot rather than the thing being watched - the same
            // mistake that put avatars in Continue Watching and the Library shelves.
            thumbnailUrl = session.videoThumbnail ?: session.channelThumbnail,
            liked = VideoPlaybackManager.uiState.value.isLiked,
        )
    }

    /**
     * Pushes the current video into the integrations the music path owns: widget, Discord
     * presence and the scrobbler. [VideoPlaybackManager] calls this once a session is
     * established ([sessionChanged] also restarts the scrobble timer) and again after
     * enrichment refines the title/artwork - refreshes pass false so they never reset a
     * running scrobble timer, which would deliver a duplicate scrobble.
     */
    fun syncVideoIntegrations(sessionChanged: Boolean = false) {
        updateWidgetUI(player.isPlaying)
        syncDiscordState()
        // Only once the video actually owns the player: before that (session set, stream
        // still loading) music may still be audible, and killing its scrobble window for
        // a video that then fails to load would lose the scrobble entirely.
        if (sessionChanged && guestVideoActive.value) {
            scrobbleManager?.onSongStop()
            if (player.isPlaying) {
                guestVideoMetadata()?.let { metadata ->
                    scrobbleManager?.onSongStart(metadata, duration = player.duration)
                }
            }
        }
    }

    private fun syncDiscordState() {
        if (!discordRpcEnabled) return
        scope.launch {
            val song: Song?
            val activityType: Int
            if (guestVideoActive.value) {
                song = guestVideoMetadata()?.toDiscordSong()
                activityType = DiscordActivity.TYPE_WATCHING
            } else {
                val metadata = currentMediaMetadata.value
                song = currentSong.value
                    ?.takeIf { it.song.id == metadata?.id }
                    ?: metadata?.toDiscordSong()
                activityType = DiscordActivity.TYPE_LISTENING
            }
            if (song == null) {
                if (DiscordRpcManager.isReady()) DiscordRpcManager.clear()
                return@launch
            }
            if (!DiscordRpcManager.isReady()) {
                val token = DiscordRpcManager.getAccessToken()
                if (token != null) {
                    if (!DiscordRpcManager.isInitialized()) DiscordRpcManager.init(this@MusicService)
                    DiscordRpcManager.reconnectWithToken(token)
                }
                return@launch
            }
            updateDiscordRPC(song, player.isPlaying, activityType)
        }
    }

    private fun updateDiscordRPC(
        song: Song,
        isPlaying: Boolean,
        activityType: Int = DiscordActivity.TYPE_LISTENING,
    ) {
        if (!DiscordRpcManager.isReady() || !discordRpcEnabled) return
        val useDetails = dataStore.get(DiscordUseDetailsKey, false)
        val position = player.currentPosition
        val speed = player.playbackParameters.speed.takeIf { it > 0f } ?: 1f
        val now = System.currentTimeMillis()
        val startTimestamp = now - (position / speed).toLong()
        val durationMs = song.song.duration.takeIf { it > 0 }?.times(1000L)
        val endTimestamp = durationMs?.let { d ->
            val remaining = d - position
            if (remaining > 0) now + (remaining / speed).toLong() else null
        }
        val artistName = song.artists.joinToString { it.name }.ifEmpty { DiscordDefaults.UNKNOWN_ARTIST }
        val activity = DiscordActivityBuilder.build(
            song = song,
            artistName = artistName,
            albumName = song.album?.title,
            artistThumbnail = song.artists.firstOrNull()?.thumbnailUrl,
            songTitle = song.song.title,
            startTimestamp = startTimestamp,
            endTimestamp = endTimestamp,
            advancedMode = false,
            activityType = activityType,
        )
        DiscordRpcManager.setActivity(
            activity = activity,
            songId = song.song.id,
            isPlaying = isPlaying,
            status = PresenceStatus.Online,
            statusDisplayType = if (useDetails) 2 else 1,
        )
    }

    lateinit var playerVolume: MutableStateFlow<Float>
    val isMuted = MutableStateFlow(false)

    fun toggleMute() {
        isMuted.value = !isMuted.value
    }

    fun setMuted(muted: Boolean) {
        isMuted.value = muted
    }


    lateinit var sleepTimer: SleepTimer
    lateinit var sponsorBlockManager: SponsorBlockManager

    @Inject
    @PlayerCache
    lateinit var playerCache: SimpleCache

    @Inject
    @DownloadCache
    lateinit var downloadCache: SimpleCache

    lateinit var player: ExoPlayer
        private set
    private var secondaryPlayer: ExoPlayer? = null
    private var outgoingPlayer: ExoPlayer? = null
    private var isAutomixing = false
    private var automixJob: Job? = null

    private lateinit var mediaSession: MediaLibrarySession
    
    // Tracks if player has been properly initilized
    private val playerInitialized = MutableStateFlow(false)
    val isPlayerReady: kotlinx.coroutines.flow.StateFlow<Boolean> = playerInitialized.asStateFlow()

    // Expose active player flow for UI/Connection updates
    private val _playerFlow = MutableStateFlow<ExoPlayer?>(null)
    val playerFlow = _playerFlow.asStateFlow()

    private val playerSilenceProcessors = HashMap<Player, SilenceDetectorAudioProcessor>()

    /**
     * One normalization gain stage per ExoPlayer (primary and automix/crossfade players each
     * have their own, so the outgoing track keeps its gain while the incoming one gets its own).
     * Weak keys: released players drop out without having to touch every release site.
     */
    private val normalizationProcessors: MutableMap<Player, NormalizationGainAudioProcessor> =
        java.util.Collections.synchronizedMap(java.util.WeakHashMap())

    /** mediaId -> YouTube loudness (dB), filled when a stream is resolved. Avoids a DB round-trip at track changes. */
    private val loudnessCache = java.util.concurrent.ConcurrentHashMap<String, Double>()


    private val instantSilenceSkipEnabled = MutableStateFlow(false)

    private var isAudioEffectSessionOpened = false
    private var audioEffectSessionId = C.AUDIO_SESSION_ID_UNSET

    @Volatile private var discordRpcEnabled = false
    private var lastPlaybackSpeed = 1.0f
    private var discordUpdateJob: kotlinx.coroutines.Job? = null

    private var scrobbleManager: ScrobbleManager? = null

    val automixItems = MutableStateFlow<List<MediaItem>>(emptyList())

    // Tracks the original queue size to distinguish original items from auto-added ones
    private var originalQueueSize: Int = 0

    private var consecutivePlaybackErr = 0
    private var retryJob: Job? = null
    private var retryCount = 0
    private var silenceSkipJob: Job? = null
    
    // URL cache for stream URLs - class-level so it can be invalidated on errors
    /** Cached stream URL + expiry + the headers required when fetching it. */
    private data class StreamUrlEntry(
        val url: String,
        val expiresAtMs: Long,
        val headers: Map<String, String> = emptyMap(),
    )

    private val songUrlCache = HashMap<String, StreamUrlEntry>()
    
    // Enhanced error tracking for strict retry management
    private var currentMediaIdRetryCount = mutableMapOf<String, Int>()
    private val MAX_RETRY_PER_SONG = 3
    private val RETRY_DELAY_MS = 1000L
    
    // Track failed songs to prevent infinite retry loops
    private val recentlyFailedSongs = mutableSetOf<String>()
    private var failedSongsClearJob: Job? = null
    
    // Google Cast support
    var castConnectionHandler: CastConnectionHandler? = null
        private set

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    if (!player.isPlaying && DiscordRpcManager.isReady()) {
                        DiscordRpcManager.disconnect()
                    }
                    showLockScreenPlayerIfEnabled()
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (player.isPlaying) {
                        syncDiscordState()
                    }
                    // Again on wake: a phone with a lock delay is not locked yet when the
                    // screen goes off, and the system may have dropped the earlier launch.
                    showLockScreenPlayerIfEnabled()
                }
            }
        }
    }

    /**
     * Puts AuraMusic's own lock screen player over the lock screen. Called as the screen goes off
     * and again as it comes on, so it is in place whenever the phone is locked with music on.
     * Starting an activity from the background needs the "Display over other apps" permission;
     * without it the system lock screen stays as it is.
     */
    @Volatile private var lockScreenPlayerEnabled = false

    private fun showLockScreenPlayerIfEnabled() {
        if (isTvDevice || isVideoMode || !lockScreenPlayerEnabled) return
        // playWhenReady rather than isPlaying: between songs, or while buffering, isPlaying is
        // briefly false even though music is on.
        if (player.currentMediaItem == null || !player.playWhenReady) return
        if (!android.provider.Settings.canDrawOverlays(this)) return
        val keyguard = getSystemService(android.app.KeyguardManager::class.java)
        val screenOff = getSystemService(android.os.PowerManager::class.java)?.isInteractive == false
        // Screen off: launch now so it is there on wake, even before a lock delay has expired.
        // Screen on: only when actually locked, never over an unlocked phone.
        if (!screenOff && keyguard?.isKeyguardLocked != true) return
        runCatching {
            startActivity(com.auramusic.app.lockscreen.LockScreenPlayerActivity.intent(this))
        }.onFailure { Timber.tag(TAG).w(it, "Could not show the lock screen player") }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true

        setListener(
            object : MediaSessionService.Listener {
                override fun onForegroundServiceStartNotAllowedException() {
                    Timber.tag(TAG).w("onForegroundServiceStartNotAllowedException: re-promoting to foreground")
                    promoteToForegroundWithLatestNotification()
                }
            },
        )

        // Player rediness reset to false
        playerInitialized.value = false
        
        // 3. Connect the processor to the service
        // handled in createExoPlayer

        val isTv = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)

        try {
            val nm = getSystemService(NotificationManager::class.java)
            // Default channel for phone (low importance, minimally intrusive)
            nm?.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.music_player),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
            // TV-specific channel: higher importance so the notification shows
            // prominently on the Android TV launcher as a Now Playing indicator
            if (isTv) {
                nm?.createNotificationChannel(
                    NotificationChannel(
                        TV_CHANNEL_ID,
                        "Now Playing",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Shows currently playing music on the TV launcher"
                        setShowBadge(false)
                    }
                )
            }
            val pendingIntentClass = if (isTv) {
                try { Class.forName("com.auramusic.app.TvMainActivity") } catch (_: Exception) { null }
            } else null
            val pending = PendingIntent.getActivity(
                this,
                0,
                Intent(this, pendingIntentClass ?: MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notificationChannelId = if (isTv) TV_CHANNEL_ID else CHANNEL_ID
            val notification: Notification = NotificationCompat.Builder(this, notificationChannelId)
                .setContentTitle(getString(R.string.music_player))
                .setContentText("")
                .setSmallIcon(R.drawable.ic_notification_icon)
                .setContentIntent(pending)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .build()
            foregroundNotification = notification
            latestMediaNotification = notification
            startForegroundSafely(notification)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to create foreground notification")
            reportException(e)
        }

        val defaultMediaNotificationProvider =
            DefaultMediaNotificationProvider(
                this,
                { NOTIFICATION_ID },
                if (isTv) TV_CHANNEL_ID else CHANNEL_ID,
                R.string.music_player
            )
                .apply {
                    setSmallIcon(R.drawable.ic_notification_icon)
                }

        setMediaNotificationProvider(
            object : MediaNotification.Provider {
                override fun createNotification(
                    mediaSession: MediaSession,
                    mediaButtonPreferences: ImmutableList<CommandButton>,
                    actionFactory: MediaNotification.ActionFactory,
                    onNotificationChangedCallback: MediaNotification.Provider.Callback,
                ): MediaNotification {
                    val trackingCallback =
                        MediaNotification.Provider.Callback { notification ->
                            latestMediaNotification = notification.notification
                            previousMediaNotification = notification.notification
                            onNotificationChangedCallback.onNotificationChanged(notification)
                        }

                    return defaultMediaNotificationProvider
                        .createNotification(
                            mediaSession,
                            mediaButtonPreferences,
                            actionFactory,
                            trackingCallback,
                        ).also { mediaNotification ->
                            latestMediaNotification = mediaNotification.notification
                            previousMediaNotification = mediaNotification.notification
                        }
                }

                override fun handleCustomCommand(
                    session: MediaSession,
                    action: String,
                    extras: Bundle,
                ): Boolean = defaultMediaNotificationProvider.handleCustomCommand(session, action, extras)

                override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo {
                    val info = defaultMediaNotificationProvider.notificationChannelInfo
                    // On TV, the media notification must surface prominently in the
                    // notification shade / home control panel. The default provider
                    // returns IMPORTANCE_LOW which can keep it hidden on Google TV,
                    // so bump it to DEFAULT for TV.
                    return if (isTv) {
                        MediaNotification.Provider.NotificationChannelInfo(
                            TV_CHANNEL_ID,
                            getString(R.string.music_player),
                        )
                    } else {
                        info
                    }
                }
            },
        )

        player = createExoPlayer()
        player.addListener(this@MusicService)

        // Add video error listener for automatic fallback
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                // Don't auto-fallback - let user see error and manually toggle
                // Log all errors for debugging
                Timber.w("Video error listener: errorCode=${error.errorCode}, message=${error.message}")
                android.util.Log.w("MusicService", ">>> Video error listener: ${error.errorCode}")
            }
        })
        sleepTimer = SleepTimer(scope, player)
        player.addListener(sleepTimer)
        player.addAnalyticsListener(PlaybackStatsListener(false, this@MusicService))

        // SponsorBlock
        sponsorBlockManager = SponsorBlockManager(this@MusicService, scope)
        scope.launch { sponsorBlockManager.loadPreferences() }

        // SponsorBlock periodic skip check
        scope.launch {
            while (true) {
                // Same behaviour as always: when inside a segment, seek to its end.
                // The only difference is we don't seek while a video-mode switch or
                // an automix crossfade is mid-flight: seeking there races the media-item
                // replacement/swap and can crash or stall the next song on TV. The next
                // 250ms tick re-checks, so the segment is still skipped right after the
                // switch completes.
                if (sponsorBlockManager.enabled.value && player.isPlaying &&
                    !_isVideoSwitching.value && !isAutomixing && secondaryPlayer == null
                ) {
                    val skipTo = sponsorBlockManager.findSkipTarget(player.currentPosition)
                    if (skipTo != null && skipTo > player.currentPosition) {
                        runCatching { player.seekTo(skipTo) }
                            .onFailure { Timber.e(it, "periodic SponsorBlock skip failed") }
                    }
                }
                delay(250)
            }
        }

        // Mark player as initialized after successful creation
        playerInitialized.value = true
        Timber.tag(TAG).d("Player successfully initialized")

        // AutoMix must be consumed by the service rather than a particular UI.
        // This keeps TV and background playback queues populated as soon as
        // candidates arrive, and timeline changes then update every queue UI.
        scope.launch {
            automixItems.collect {
                enqueueNextAutomixItemIfNeeded()
            }
        }

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        setupAudioFocusRequest()

        mediaLibrarySessionCallback.apply {
            toggleLike = ::toggleLike
            toggleStartRadio = ::toggleStartRadio
            toggleLibrary = ::toggleLibrary
        }
        mediaSession =
            MediaLibrarySession
                .Builder(this, player, mediaLibrarySessionCallback)
                .setSessionActivity(
                    PendingIntent.getActivity(
                        this,
                        0,
                        Intent(
                            this,
                            if (isTv) {
                                try {
                                    Class.forName("com.auramusic.app.TvMainActivity")
                                } catch (_: Exception) {
                                    MainActivity::class.java
                                }
                            } else {
                                MainActivity::class.java
                            },
                        ),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                ).setBitmapLoader(CoilBitmapLoader(this, scope))
                .build()
        player.repeatMode = dataStore.get(RepeatModeKey, REPEAT_MODE_OFF)
        
        // Restore shuffle mode if remember option is enabled
        if (dataStore.get(RememberShuffleAndRepeatKey, true)) {
            player.shuffleModeEnabled = dataStore.get(ShuffleModeKey, false)
        }

        // Keep a connected controller so that notification works
        val sessionToken = SessionToken(this, ComponentName(this, MusicService::class.java))
        val controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture.addListener({ controllerFuture.get() }, MoreExecutors.directExecutor())

        connectivityManager = checkNotNull(getSystemService(ConnectivityManager::class.java)) { "ConnectivityManager unavailable" }
        connectivityObserver = NetworkConnectivityObserver(this)
        
        val screenStateFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        registerReceiver(screenStateReceiver, screenStateFilter)
        
        audioQuality = dataStore.get(AudioQualityKey).toEnum(com.auramusic.app.constants.AudioQuality.AUTO)
        playerVolume = MutableStateFlow(dataStore.get(PlayerVolumeKey, 1f).coerceIn(0f, 1f))

        // Initialize the video format preference from settings. Both are read here as
        // well as by the video player: this service resolves streams for video songs in
        // the audio player, and a quality it has not heard of would silently play at
        // whatever the last video happened to set.
        val savedVideoQuality = dataStore.get(VideoQualityKey, "QUALITY_720P")
        val savedVideoCodec = dataStore.get(VideoCodecKey, VideoCodec.CODEC_AUTO.name)
        AuraPlayerUtils.setPreferredVideoFormat(
            VideoQuality.fromName(savedVideoQuality),
            VideoCodec.fromName(savedVideoCodec),
        )
        Timber.d("Initialized video format preference: $savedVideoQuality, $savedVideoCodec")

        // Initialize Google Cast
        initializeCast()

        // 4. Watch for EQ profile changes
        scope.launch {
            eqProfileRepository.activeProfile.collect { profile ->
                if (profile != null) {
                    val result = equalizerService.applyProfile(profile)
                    if (result.isSuccess && player.playbackState == Player.STATE_READY && player.isPlaying) {
                        // Instant update: flush buffers and seek slightly to re-process audio
                        // Small seek to force re-buffer through the new EQ settings
                        // Seek to current position effectively resets the pipeline
                        player.seekTo(player.currentPosition) 
                    }
                } else {
                    equalizerService.disable()
                    if (player.playbackState == Player.STATE_READY && player.isPlaying) {
                        player.seekTo(player.currentPosition)
                    }
                }
            }
        }

        scope.launch {
            connectivityObserver.networkStatus.collect { isConnected ->
                isNetworkConnected.value = isConnected
                if (isConnected && waitingForNetworkConnection.value) {
                    triggerRetry()
                }
                // Update Discord RPC when network becomes available
                if (isConnected && discordRpcEnabled && player.isPlaying) {
                    syncDiscordState()
                }
            }
        }

        combine(playerVolume, isMuted) { volume, muted ->
            if (muted) 0f else volume
        }.collectLatest(scope) {
            player.volume = it
        }

        playerVolume.debounce(1000).collect(scope) { volume ->
            dataStore.edit { settings ->
                settings[PlayerVolumeKey] = volume
            }
        }

        currentSong.debounce(1000).collect(scope) { song ->
            updateNotification()
            updateWidgetUI(player.isPlaying)
        }

        combine(
            currentMediaMetadata.distinctUntilChangedBy { it?.id },
            dataStore.data.map { it[ShowLyricsKey] ?: false }.distinctUntilChanged(),
        ) { mediaMetadata, showLyrics ->
            mediaMetadata to showLyrics
        }.collectLatest(scope) { (mediaMetadata, showLyrics) ->
            val isTv = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
            if (!isTv && showLyrics && mediaMetadata != null && database.lyrics(mediaMetadata.id)
                    .first() == null
            ) {
                val lyricsWithProvider = lyricsHelper.getLyrics(mediaMetadata)
                // Only upsert if no lyrics were written while we were fetching (avoid race with Player.kt)
                val existingLyrics = database.lyrics(mediaMetadata.id).first()
                if (existingLyrics == null) {
                    database.query {
                        upsert(
                            LyricsEntity(
                                id = mediaMetadata.id,
                                lyrics = lyricsWithProvider.lyrics,
                                provider = lyricsWithProvider.provider,
                            ),
                        )
                    }
                }
            }
        }

        dataStore.data
            .map { (it[SkipSilenceKey] ?: false) to (it[SkipSilenceInstantKey] ?: false) }
            .distinctUntilChanged()
            .collectLatest(scope) { (skipSilence, instantSkip) ->
                player.skipSilenceEnabled = skipSilence
                secondaryPlayer?.skipSilenceEnabled = skipSilence

                val enableInstant = skipSilence && instantSkip
                instantSilenceSkipEnabled.value = enableInstant
                
                playerSilenceProcessors.values.forEach { processor ->
                    processor.instantModeEnabled = enableInstant
                    if (!enableInstant) {
                        processor.resetTracking()
                    }
                }

                if (!enableInstant) {
                    silenceSkipJob?.cancel()
                }
            }

        combine(
            currentFormat,
            dataStore.data
                .map { it[AudioNormalizationKey] ?: true }
                .distinctUntilChanged(),
        ) { format, normalizeAudio ->
            format to normalizeAudio
        }.collectLatest(scope) { (format, normalizeAudio) -> applyNormalizationGain()}

    combine(
            dataStore.data.map { it[AudioOffload] ?: false },
            dataStore.data.map { it[AutomixEnabledKey] ?: false }
        ) { offloadPref, effectiveAutomixEnabled ->
             // Force disable offload if automix is enabled to prevent volume ramp issues
             if (effectiveAutomixEnabled) false else offloadPref
        }.distinctUntilChanged()
        .collectLatest(scope) { useOffload ->
             player.setOffloadEnabled(useOffload)
             secondaryPlayer?.setOffloadEnabled(useOffload)
        }

        // Discord Rich Presence via OAuth2. The manager owns the token (persisted,
        // encrypted) and the gateway connection; here we only react to the enable
        // toggle and drive presence updates from playback state.
        if (!DiscordRpcManager.isInitialized()) {
            DiscordRpcManager.init(this@MusicService)
        }

        dataStore.data
            .map { it[EnableDiscordRPCKey] ?: true }
            .distinctUntilChanged()
            .collect(scope) { enabled ->
                discordRpcEnabled = enabled
                if (enabled) {
                    if (DiscordRpcManager.isReady()) {
                        syncDiscordState()
                    } else {
                        val token = DiscordRpcManager.getAccessToken()
                        if (token != null) {
                            if (!DiscordRpcManager.isInitialized()) DiscordRpcManager.init(this@MusicService)
                            DiscordRpcManager.reconnectWithToken(token)
                        }
                    }
                } else if (DiscordRpcManager.isReady()) {
                    DiscordRpcManager.disconnect()
                }
            }

        DiscordRpcManager.accessTokenFlow.collect(scope) { token ->
            if (token.isNullOrEmpty()) {
                if (DiscordRpcManager.isReady()) DiscordRpcManager.disconnect()
                return@collect
            }
            if (!discordRpcEnabled) return@collect
            if (!DiscordRpcManager.isInitialized()) DiscordRpcManager.init(this@MusicService)
            if (!DiscordRpcManager.isAuthorized()) {
                DiscordRpcManager.reconnectWithToken(token)
            }
        }

        DiscordRpcManager.connectionStatus.collect(scope) { status ->
            if (status == DiscordRpcManager.Status.Connected && discordRpcEnabled) {
                syncDiscordState()
            }
        }

        DiscordRpcManager.settingsChanged.collect(scope) {
            if (discordRpcEnabled && DiscordRpcManager.isReady()) {
                syncDiscordState()
            }
        }

        dataStore.data
            .map { it[LateNightModeKey] ?: false }
            .distinctUntilChanged()
            .collectLatest(scope) { enabled ->
                dynamicRangeCompressionProcessor?.enabled = enabled
            }

        // Re-sync presence when the "use details" preference changes.
        dataStore.data
            .map { it[DiscordUseDetailsKey] ?: false }
            .debounce(1000)
            .distinctUntilChanged()
            .collect(scope) {
                DiscordRpcManager.notifySettingsChanged()
            }

        // Periodic Discord presence refresh — keeps the progress bar accurate and
        // ensures presence stays visible even if a send fails or the connection blips.
        scope.launch {
            while (true) {
                delay(5000)
                if (discordRpcEnabled && player.isPlaying &&
                    player.playbackState == Player.STATE_READY) {
                    syncDiscordState()
                }
            }
        }

        dataStore.data
            .map { it[EnableLastFMScrobblingKey] ?: false }
            .debounce(300)
            .distinctUntilChanged()
            .collect(scope) { enabled ->
                if (enabled && scrobbleManager == null) {
                    val delayPercent = dataStore.get(ScrobbleDelayPercentKey, LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT)
                    val minSongDuration = dataStore.get(ScrobbleMinSongDurationKey, LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION)
                    val delaySeconds = dataStore.get(ScrobbleDelaySecondsKey, LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS)
                    scrobbleManager = ScrobbleManager(
                        scope,
                        minSongDuration = minSongDuration,
                        scrobbleDelayPercent = delayPercent,
                        scrobbleDelaySeconds = delaySeconds
                    )
                    scrobbleManager?.useNowPlaying = dataStore.get(LastFMUseNowPlaying, false)
                } else if (!enabled && scrobbleManager != null) {
                    scrobbleManager?.destroy()
                    scrobbleManager = null
                }
            }

        dataStore.data
            .map { it[LastFMUseNowPlaying] ?: false }
            .distinctUntilChanged()
            .collectLatest(scope) {
                scrobbleManager?.useNowPlaying = it
            }

        dataStore.data
            .map { prefs ->
                Triple(
                    prefs[ScrobbleDelayPercentKey] ?: LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT,
                    prefs[ScrobbleMinSongDurationKey] ?: LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION,
                    prefs[ScrobbleDelaySecondsKey] ?: LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS
                )
            }
            .distinctUntilChanged()
            .collect(scope) { (delayPercent, minSongDuration, delaySeconds) ->
                scrobbleManager?.let {
                    it.scrobbleDelayPercent = delayPercent
                    it.minSongDuration = minSongDuration
                    it.scrobbleDelaySeconds = delaySeconds
                }
            }

        dataStore.data
            .map { it[com.auramusic.app.constants.LockScreenPlayerKey] ?: false }
            .distinctUntilChanged()
            .collect(scope) { lockScreenPlayerEnabled = it }

        // Automix: configure automix settings
        dataStore.data
            .map { prefs ->
                Pair(
                    prefs[AutomixEnabledKey] ?: false,
                    prefs[AutomixBlendPercentKey] ?: 90f,
                )
            }
            .distinctUntilChanged()
            .collect(scope) { (enabled, blendPercent) ->
                automixEnabled = enabled
                automixBlendPercent = blendPercent.coerceIn(10f, 100f)
                Timber.tag(TAG).i("Automix enabled=$automixEnabled, blend=$automixBlendPercent%")
                scheduleAutomix()
            }

        dataStore.data
            .map { prefs ->
                SponsorBlockPreferences(
                    enabled = prefs[SponsorBlockEnabledKey] ?: false,
                    skipSponsor = prefs[SponsorBlockSkipSponsorKey] != false,
                    skipSelfPromo = prefs[SponsorBlockSkipSelfPromoKey] != false,
                    skipInteraction = prefs[SponsorBlockSkipInteractionKey] != false,
                    skipIntro = prefs[SponsorBlockSkipIntroKey] != false,
                    skipOutro = prefs[SponsorBlockSkipOutroKey] != false,
                    skipPreview = prefs[SponsorBlockSkipPreviewKey] != false,
                    skipMusicOffTopic = prefs[SponsorBlockSkipMusicOffTopicKey] != false,
                    skipFiller = prefs[SponsorBlockSkipFillerKey] != false,
                )
            }
            .distinctUntilChanged()
            .collect(scope) { sponsorBlockPrefs ->
                sponsorBlockManager.updateEnabled(sponsorBlockPrefs.enabled)
                if (sponsorBlockPrefs.enabled) {
                    currentSponsorBlockVideoId()?.let { videoId ->
                        sponsorBlockManager.forceReload(videoId, currentPlaybackDurationMs())
                    }
                }
            }

        // Load the persistence preference once, here where we are already blocking on DataStore,
        // and then keep a mirror of it so playback callbacks never have to.
        queuePersistenceEnabled = dataStore.get(PersistentQueueKey, true)
        scope.launch(Dispatchers.IO) {
            dataStore.data
                .map { prefs -> prefs[PersistentQueueKey] ?: true }
                .distinctUntilChanged()
                .collect { queuePersistenceEnabled = it }
        }

        if (queuePersistenceEnabled) {
            val queueFile = filesDir.resolve(PERSISTENT_QUEUE_FILE)
            if (queueFile.exists()) {
                runCatching {
                    queueFile.inputStream().use { fis ->
                        ObjectInputStream(fis).use { oos ->
                            oos.readObject() as PersistQueue
                        }
                    }
                }.onSuccess { queue ->
                    runCatching {
                        // Convert back to proper queue type
                        val restoredQueue = queue.toQueue()
                        // Wait for player initialization before playing
                        scope.launch {
                            playerInitialized.first { it }
                            if (isActive) {
                                playQueue(
                                    queue = restoredQueue,
                                    playWhenReady = false,
                                )
                            }
                        }
                    }.onFailure { error ->
                        Timber.tag(TAG).w(error, "Failed to restore persisted queue, clearing data")
                        clearPersistedQueueFiles()
                    }
                }.onFailure { error ->
                    Timber.tag(TAG).w(error, "Failed to read persisted queue, clearing data")
                    clearPersistedQueueFiles()
                }
            }

            val automixFile = filesDir.resolve(PERSISTENT_AUTOMIX_FILE)
            if (automixFile.exists()) {
                runCatching {
                    automixFile.inputStream().use { fis ->
                        ObjectInputStream(fis).use { oos ->
                            oos.readObject() as PersistQueue
                        }
                    }
                }.onSuccess { queue ->
                    runCatching {
                        automixItems.value = queue.items.map { it.toMediaItem() }
                    }.onFailure { error ->
                        Timber.tag(TAG).w(error, "Failed to restore automix queue, clearing data")
                        clearPersistedQueueFiles()
                    }
                }.onFailure { error ->
                    Timber.tag(TAG).w(error, "Failed to read automix queue, clearing data")
                    clearPersistedQueueFiles()
                }
            }

            // Restore player state
            val playerStateFile = filesDir.resolve(PERSISTENT_PLAYER_STATE_FILE)
            if (playerStateFile.exists()) {
                runCatching {
                    playerStateFile.inputStream().use { fis ->
                        ObjectInputStream(fis).use { oos ->
                            oos.readObject() as PersistPlayerState
                        }
                    }
                }.onSuccess { playerState ->
                    // Restore player settings after queue is loaded
                    scope.launch {
                        delay(1000) // Wait for queue to be loaded
                        player.repeatMode = playerState.repeatMode
                        player.shuffleModeEnabled = playerState.shuffleModeEnabled
                        playerVolume.value = playerState.volume

                        // Restore position if it's still valid
                        if (playerState.currentMediaItemIndex < player.mediaItemCount) {
                            player.seekTo(playerState.currentMediaItemIndex, playerState.currentPosition)
                        }
                    }
                }.onFailure { error ->
                    Timber.tag(TAG).w(error, "Failed to read player state, clearing data")
                    clearPersistedQueueFiles()
                }
            }
        }

        // Save queue periodically to prevent queue loss from crash or force kill
        scope.launch {
            while (isActive) {
                delay(30.seconds)
                if (queuePersistenceEnabled) {
                    saveQueueToDisk()
                }
            }
        }

        // Save queue more frequently when playing to ensure state is preserved
        scope.launch {
            while (isActive) {
                delay(10.seconds)
                if (queuePersistenceEnabled && player.isPlaying) {
                    saveQueueToDisk()
                }
                saveAudiobookResumePosition()
            }
        }
    }

    private suspend fun saveAudiobookResumePosition() {
        val metadata = player.currentMetadata ?: return
        val mediaId = metadata.id
        val durationMs = if (player.duration != C.TIME_UNSET) {
            player.duration
        } else {
            metadata.duration.takeIf { it > 0 }?.times(1000L) ?: 0L
        }
        if (durationMs <= 0L) return

        val preferences = dataStore.data.first()
        val audiobookIds = decodeAudiobookIds(preferences[AudiobookIdsKey])
        val isAudiobook = mediaId in audiobookIds || metadata.duration >= AUDIOBOOK_MIN_DURATION_SECONDS
        if (!isAudiobook) return

        val position = player.currentPosition.coerceIn(0L, durationMs)
        val shouldKeepPosition = position >= AUDIOBOOK_RESUME_THRESHOLD_MS && position < durationMs - AUDIOBOOK_RESUME_THRESHOLD_MS

        dataStore.edit { settings ->
            val positions = decodeAudiobookPositions(settings[AudiobookPositionsKey]).toMutableMap()
            if (shouldKeepPosition) {
                positions[mediaId] = position
            } else {
                positions -= mediaId
            }
            settings[AudiobookPositionsKey] = encodeAudiobookPositions(positions)
        }
    }

    private fun createExoPlayer(publishPlayer: Boolean = true): ExoPlayer {
        val eqProcessor = CustomEqualizerAudioProcessor()
        equalizerService.addAudioProcessor(eqProcessor)

        val vocalSuppressionProcessor = VocalSuppressionAudioProcessor()
        equalizerService.addVocalSuppressionProcessor(vocalSuppressionProcessor)

        val dynamicRangeCompressionProcessor = DynamicRangeCompressionAudioProcessor().also {
            this.dynamicRangeCompressionProcessor = it
        }

        val silenceProcessor = SilenceDetectorAudioProcessor { handleLongSilenceDetected() }
        val normalizationProcessor = NormalizationGainAudioProcessor()
        
        // Set initial state on a background thread. Reading settings here must
        // not block the service start on the main thread.
        scope.launch(Dispatchers.IO) {
            val skipSilence = dataStore.getOrDefault(SkipSilenceKey, false)
            val instantSkip = dataStore.getOrDefault(SkipSilenceInstantKey, false)
            silenceProcessor.instantModeEnabled = skipSilence && instantSkip
            dynamicRangeCompressionProcessor.enabled = dataStore.getOrDefault(LateNightModeKey, false)

            equalizerService.disableVocalSuppression()
        }

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(createMediaSourceFactory())
            .setRenderersFactory(createRenderersFactory(eqProcessor, vocalSuppressionProcessor, dynamicRangeCompressionProcessor, silenceProcessor, normalizationProcessor))
            .setLoadControl(createAutomixLoadControl())
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false,
            )
            .setSeekBackIncrementMs(5000)
            .setSeekForwardIncrementMs(5000)
            .setDeviceVolumeControlEnabled(true)
            .build()
        
        playerSilenceProcessors[player] = silenceProcessor
        normalizationProcessors[player] = normalizationProcessor

        // Warm the upcoming track well before a blend begins. This is what removes the
        // "cached blends fine, streamed blends late" asymmetry: the next item's extractor and
        // decoder are already open at the swap point. Set on the player rather than the builder
        // because PreloadConfiguration has no builder overload in 1.10.1.
        //
        // This only pays off alongside a custom LoadControl, since the default implementation
        // declines to preload when the app supplies its own — see createAutomixLoadControl.
        player.setPreloadConfiguration(
            ExoPlayer.PreloadConfiguration(AUTOMIX_PRELOAD_TARGET_US)
        )

        // Set default track selection to enable subtitles by default like SmartTube
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setPreferredTextLanguage("en")
            .build()

        player.apply {
                runBlocking {
                    val offload = dataStore.get(AudioOffload, false)
                    setOffloadEnabled(if (automixEnabled) false else offload)
                    skipSilenceEnabled = dataStore.get(SkipSilenceKey, false)
                }
                
                // Cleanup handled manually in onDestroy/release
            }
        // Secondary players must remain private until their streamed media has resolved and is
        // ready. Publishing here made controllers attach to a silent/buffering player.
        if (publishPlayer) _playerFlow.value = player
        return player
    }

    /**
     * Load control tuned so an automix blend can actually start on time.
     *
     * Every MediaItem carries a bare song id as its URI (see [toMediaItem]), which a
     * [ResolvingDataSource] later rewrites into a googlevideo URL. Media3 therefore classifies
     * both cached and uncached tracks as streaming, and applies the streaming defaults:
     * `DEFAULT_PRIORITIZE_TIME_OVER_SIZE_THRESHOLDS` is false, so for a high-bitrate track the
     * byte target is reached before the time target and the player stops loading with only a few
     * seconds buffered. A fresh stream must then accumulate
     * `DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS` (2000ms) before the transition to the next
     * item will go READY, which is longer than the blend window — the fade starts late, or the
     * outgoing track simply ends first.
     *
     * Cached tracks do not suffer this: a [CacheDataSource] hit makes the loader fully buffered,
     * which bypasses the buffering thresholds entirely. That asymmetry is exactly why blending
     * sounds clean from cache and glitchy on the network.
     *
     * Enabling time-priority for streaming and trimming the rebuffer threshold keeps the
     * incoming track decodable by the time the ramp begins. Local thresholds are left alone:
     * the fully-cached path already ignores them and shorter local values are correct there.
     */
    private fun createAutomixLoadControl(): LoadControl =
        DefaultLoadControl.Builder()
            .setBufferDurationsMsForStreaming(
                /* minBufferMs= */ AUTOMIX_MIN_BUFFER_MS,
                /* maxBufferMs= */ AUTOMIX_MAX_BUFFER_MS,
                /* bufferForPlaybackMs= */ 1000,
                /* bufferForPlaybackAfterRebufferMs= */ 1_500,
            )
            .setPrioritizeTimeOverSizeThresholdsForStreaming(true)
            .build()

    private fun setupAudioFocusRequest() {
        audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener { focusChange ->
                handleAudioFocusChange(focusChange)
            }
            .setAcceptsDelayedFocusGain(true)
            .build()
    }

    private fun handleAudioFocusChange(focusChange: Int) {
        when (focusChange) {

            AudioManager.AUDIOFOCUS_GAIN,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT -> {
                hasAudioFocus = true

                if (wasPlayingBeforeAudioFocusLoss && !player.isPlaying && !reentrantFocusGain) {
                    reentrantFocusGain = true
                    scope.launch {
                        delay(300)
                        if (hasAudioFocus && wasPlayingBeforeAudioFocusLoss && !player.isPlaying) {
                            // Don't start local playback if casting
                            if (castConnectionHandler?.isCasting?.value != true) {
                                player.play()
                            }
                            wasPlayingBeforeAudioFocusLoss = false
                        }
                        reentrantFocusGain = false
                    }
                }

                player.volume = if (isMuted.value) 0f else playerVolume.value
                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                // Another app took the audio for good (YouTube, a video app, the TV
                // launcher's preview). Pause and stay paused: resuming when that app
                // lets go is what brought music back underneath another player.
                hasAudioFocus = false
                if (player.isPlaying || player.playWhenReady) {
                    player.pause()
                }
                // Re-arm after pause(): ExoPlayer reports a programmatic pause as a
                // user request, which clears this flag in onPlayWhenReadyChanged.
                wasPlayingBeforeAudioFocusLoss = false
                // Drop the request too. Leaving it registered kept us a pending focus
                // client, so the system handed focus back later and we resumed alone.
                abandonAudioFocus()
                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                val wasPlaying = player.isPlaying
                hasAudioFocus = false
                if (wasPlaying) {
                    player.pause()
                }
                // Set after pause(), see the note above.
                wasPlayingBeforeAudioFocusLoss = wasPlaying
                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // Focus is still ours, only quieter. Marking it lost made the next
                // event re-request focus and pause playback while it was ducked.
                hasAudioFocus = true
                wasPlayingBeforeAudioFocusLoss = player.isPlaying
                if (player.isPlaying) {
                    player.volume = if (isMuted.value) 0f else (playerVolume.value * 0.2f)
                }
                lastAudioFocusState = focusChange
            }

            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> {
                hasAudioFocus = true
                player.volume = if (isMuted.value) 0f else playerVolume.value
                lastAudioFocusState = focusChange
            }
        }
    }

    private fun requestAudioFocus(): Boolean {
        if (hasAudioFocus) return true

        val request = audioFocusRequest ?: return false
        return when (audioManager.requestAudioFocus(request)) {
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> {
                hasAudioFocus = true
                true
            }

            AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> {
                // "You may start later", not "start now". On TV the launcher or a
                // video app often holds focus when playback starts, and playing
                // anyway is what left AuraMusic audible under other apps: a player
                // without focus never receives the LOSS that would pause it.
                Timber.tag(TAG).i("Audio focus delayed; pausing instead of playing over the other app")
                hasAudioFocus = false
                if (player.playWhenReady) {
                    player.pause()
                }
                wasPlayingBeforeAudioFocusLoss = false
                false
            }

            else -> {
                Timber.tag(TAG).w("Audio focus request denied")
                hasAudioFocus = false
                if (player.playWhenReady) {
                    player.pause()
                }
                false
            }
        }
    }

    private fun abandonAudioFocus() {
        val request = audioFocusRequest ?: return
        runCatching { audioManager.abandonAudioFocusRequest(request) }
        hasAudioFocus = false
    }

    private fun clearPersistedQueueFiles() {
        runCatching { filesDir.resolve(PERSISTENT_QUEUE_FILE).delete() }
        runCatching { filesDir.resolve(PERSISTENT_AUTOMIX_FILE).delete() }
        runCatching { filesDir.resolve(PERSISTENT_PLAYER_STATE_FILE).delete() }
    }

    fun hasAudioFocusForPlayback(): Boolean {
        return hasAudioFocus
    }

    private fun waitOnNetworkError() {
        if (waitingForNetworkConnection.value) return
        
        // Check if we've exceeded max retry attempts
        if (retryCount >= MAX_RETRY_COUNT) {
            Timber.tag(TAG).w("Max retry count ($MAX_RETRY_COUNT) reached, stopping playback")
            stopOnError()
            retryCount = 0
            return
        }
        
        waitingForNetworkConnection.value = true
        
        // Start a retry timer with exponential backoff
        retryJob?.cancel()
        retryJob = scope.launch {
            // Exponential backoff: 3s, 6s, 12s, 24s... max 30s
            val delayMs = minOf(3000L * (1 shl retryCount), 30000L)
            Timber.tag(TAG).d("Waiting ${delayMs}ms before retry attempt ${retryCount + 1}/$MAX_RETRY_COUNT")
            delay(delayMs)
            
            if (isNetworkConnected.value && waitingForNetworkConnection.value) {
                retryCount++
                triggerRetry()
            }
        }
    }

    private fun triggerRetry() {
        waitingForNetworkConnection.value = false
        retryJob?.cancel()
        
        if (player.currentMediaItem != null) {
            // After 3+ failed retries, try to refresh the stream URL by seeking to current position
            // This forces ExoPlayer to re-resolve the data source and get a fresh URL
            if (retryCount > 3) {
                Timber.tag(TAG).d("Retry count > 3, attempting to refresh stream URL")
                val currentPosition = player.currentPosition
                player.seekTo(player.currentMediaItemIndex, currentPosition)
            }
            player.prepare()
            // Don't call play() here - let the player auto-resume via playWhenReady
            // This avoids stealing audio focus during retry attempts
        }
    }

    private fun skipOnError() {
        /**
         * Auto skip to the next media item on error.
         *
         * To prevent a "runaway diesel engine" scenario, force the user to take action after
         * too many errors come up too quickly. Pause to show player "stopped" state
         */
        consecutivePlaybackErr += 2
        // A video is its own playlist, so there is nothing to skip to and the window
        // it would land on is itself - restarting a video that has just failed, in a
        // loop, rather than moving past it.
        if (_guestVideoActive.value) {
            player.pause()
            return
        }
        val nextWindowIndex = player.nextMediaItemIndex

        if (consecutivePlaybackErr <= MAX_CONSECUTIVE_ERR && nextWindowIndex != C.INDEX_UNSET) {
            try {
                // The timeline may have changed (e.g. video-mode source replacement) between
                // reading nextMediaItemIndex and seeking, which throws IllegalSeekPositionException.
                player.seekTo(nextWindowIndex, C.TIME_UNSET)
                player.prepare()
                // Don't start local playback if casting
                if (castConnectionHandler?.isCasting?.value != true) {
                    player.play()
                }
                return
            } catch (e: Exception) {
                Timber.e(e, "skipOnError: Failed to skip to next item")
            }
        }

        player.pause()
        consecutivePlaybackErr = 0
    }

    private fun stopOnError() {
        player.pause()
    }

    /**
     * Declares the extra buttons the media notification shows (like, repeat,
     * shuffle, start radio).
     *
     * These used to be registered with the deprecated
     * `MediaSession.setCustomLayout(...)`, which media3 1.10's
     * `DefaultMediaNotificationProvider` no longer reads at all - the provider
     * renders only `mediaButtonPreferences`. So none of these four buttons ever
     * reached the shade. Setting media button preferences is what actually works,
     * and is the same approach the video session's foreground service used.
     */
    private fun updateNotification() {
        val liked = currentSong.value?.song?.liked == true
        mediaSession.setMediaButtonPreferences(
            ImmutableList.of(
                CommandButton.Builder()
                    .setDisplayName(
                        getString(if (liked) R.string.action_remove_like else R.string.action_like),
                    )
                    .setIconResId(if (liked) R.drawable.ic_heart else R.drawable.ic_heart_outline)
                    .setSessionCommand(CommandToggleLike)
                    .setEnabled(currentSong.value != null)
                    .build(),
                CommandButton.Builder()
                    .setDisplayName(
                        getString(
                            when (player.repeatMode) {
                                REPEAT_MODE_OFF -> R.string.repeat_mode_off
                                REPEAT_MODE_ONE -> R.string.repeat_mode_one
                                REPEAT_MODE_ALL -> R.string.repeat_mode_all
                                else -> R.string.repeat_mode_off
                            },
                        ),
                    )
                    .setIconResId(
                        when (player.repeatMode) {
                            REPEAT_MODE_OFF -> R.drawable.repeat
                            REPEAT_MODE_ONE -> R.drawable.repeat_one_on
                            REPEAT_MODE_ALL -> R.drawable.repeat_on
                            else -> R.drawable.repeat
                        },
                    )
                    .setSessionCommand(CommandToggleRepeatMode)
                    .build(),
                // Was previously wired to CommandToggleStartRadio, so the shuffle
                // button actually started a radio instead of toggling shuffle.
                CommandButton.Builder()
                    .setDisplayName(
                        getString(
                            if (player.shuffleModeEnabled) R.string.action_shuffle_off
                            else R.string.action_shuffle_on,
                        ),
                    )
                    .setIconResId(
                        if (player.shuffleModeEnabled) R.drawable.shuffle_on else R.drawable.shuffle,
                    )
                    .setSessionCommand(CommandToggleShuffle)
                    .build(),
                CommandButton.Builder()
                    .setDisplayName(getString(R.string.start_radio))
                    .setIconResId(R.drawable.radio)
                    .setSessionCommand(CommandToggleStartRadio)
                    .setEnabled(currentSong.value != null)
                    .build(),
            ),
        )
    }

    private suspend fun recoverSong(
        mediaId: String,
        playbackData: YTPlayerUtils.PlaybackData? = null
    ) {
        val song = database.song(mediaId).first()
        val mediaMetadata = withContext(Dispatchers.Main) {
            player.findNextMediaItemById(mediaId)?.metadata
        } ?: return
        val duration = song?.song?.duration?.takeIf { it != -1 }
            ?: mediaMetadata.duration.takeIf { it != -1 }
            ?: (playbackData?.videoDetails ?: YTPlayerUtils.playerResponseForMetadata(mediaId)
                .getOrNull()?.videoDetails)?.lengthSeconds?.toInt()
            ?: -1
        database.query {
            if (song == null) insert(mediaMetadata.copy(duration = duration))
            else {
                var updatedSong = song.song
                if (song.song.duration == -1) {
                    updatedSong = updatedSong.copy(duration = duration)
                }
                // Update isVideo flag if it's different from the current value
                if (song.song.isVideo != mediaMetadata.isVideoSong) {
                    updatedSong = updatedSong.copy(isVideo = mediaMetadata.isVideoSong)
                }
                if (updatedSong != song.song) {
                    update(updatedSong)
                }
            }
        }
        if (!database.hasRelatedSongs(mediaId)) {
            val relatedEndpoint =
                YouTube.next(WatchEndpoint(videoId = mediaId)).getOrNull()?.relatedEndpoint
                    ?: return
            val relatedPage = YouTube.related(relatedEndpoint).getOrNull() ?: return
            database.query {
                relatedPage.songs
                    .map(SongItem::toMediaMetadata)
                    .onEach(::insert)
                    .map {
                        RelatedSongMap(
                            songId = mediaId,
                            relatedSongId = it.id
                        )
                    }
                    .forEach(::insert)
            }
        }
    }

    /** Set the focused-card audio owner and pause any AuraMusic playback already running. */
    fun setProjectivyPreviewFocus(focused: Boolean, title: String? = null): Boolean {
        projectivyPreviewFocused = focused
        projectivyPreviewTitle = if (focused) title else null
        return focused && pauseForProjectivyPreview()
    }

    /** Pause AuraMusic playback when a Projectivy card preview takes focus. */
    fun pauseForProjectivyPreview(): Boolean {
        return try {
            if (castConnectionHandler?.isCasting?.value == true) {
                castConnectionHandler?.pause()
                true
            } else if (playerInitialized.value && (player.playWhenReady || player.isPlaying)) {
                player.pause()
                true
            } else {
                false
            }
        } catch (error: Exception) {
            Timber.tag(TAG).w(error, "Could not pause AuraMusic for a Projectivy preview")
            false
        }
    }

    fun playQueue(
        queue: Queue,
        playWhenReady: Boolean = true,
    ) {
        if (!scope.isActive) scope = CoroutineScope(Dispatchers.Main) + Job()
        
        // Safety Check : Ensuring player is initilized
        if (!playerInitialized.value) {
            Timber.tag(TAG).w("playQueue called before player initialization, queuing request")
            scope.launch {
                playerInitialized.first { it }
                playQueue(queue, playWhenReady)
            }
            return
        }
        
        // A real queue always displaces a guest video: the guest flag comes down here,
        // before the queue swap, so the transition handlers below treat the incoming
        // items as songs again.
        if (guestVideoActive.value) endGuestVideo(restoreQueue = false)
        currentQueue = queue
        val queueGeneration = ++currentQueueGeneration
        queueTitle = null
        val persistShuffleAcrossQueues = dataStore.get(PersistentShuffleAcrossQueuesKey, false)
        val previousShuffleEnabled = player.shuffleModeEnabled
        if (!persistShuffleAcrossQueues) {
            player.shuffleModeEnabled = false
        }
        // Reset original queue size when starting a new queue
        originalQueueSize = 0
        val preloadItem = queue.preloadItem
        if (preloadItem != null) {
            player.setMediaItem(preloadItem.toMediaItem())
            player.prepare()
            player.playWhenReady = playWhenReady
        }
        scope.launch(SilentHandler) {
            val initialStatus =
                withContext(Dispatchers.IO) {
                    queue.getInitialStatus()
                        .filterExplicit(dataStore.get(HideExplicitKey, false))
                        .filterVideoSongs(dataStore.get(HideVideoSongsKey, false))
                }
            if (queueGeneration != currentQueueGeneration) return@launch
            if (queue.preloadItem != null && player.playbackState == STATE_IDLE) return@launch
            if (initialStatus.title != null) {
                queueTitle = initialStatus.title
            }
            if (initialStatus.items.isEmpty()) return@launch
            val preloadItem = queue.preloadItem
            if (preloadItem != null) {
                val preloadId = preloadItem.id
                val preloadIndex = initialStatus.items.indexOfFirst {
                    it.mediaId == preloadId || it.metadata?.id == preloadId
                }
                val itemsBeforePreload = if (preloadIndex > 0) {
                    initialStatus.items.subList(0, preloadIndex)
                } else {
                    emptyList()
                }
                val itemsAfterPreload = if (preloadIndex >= 0) {
                    initialStatus.items.subList(preloadIndex + 1, initialStatus.items.size)
                } else {
                    initialStatus.items.filterNot { it.mediaId == preloadId || it.metadata?.id == preloadId }
                }
                // Track original queue size for shuffle playlist first feature. Include the preloaded
                // item even when YouTube does not return it in the hydrated queue.
                originalQueueSize = itemsBeforePreload.size + 1 + itemsAfterPreload.size
                if (itemsBeforePreload.isNotEmpty()) {
                    player.addMediaItems(0, itemsBeforePreload)
                }
                if (itemsAfterPreload.isNotEmpty()) {
                    player.addMediaItems(itemsAfterPreload)
                }
                // Only replace the preloaded item when the hydrated queue contains the same song.
                // Some YouTube responses resolve a radio/endpoint request with the next item as the
                // current item; replacing unconditionally makes the tapped song appear to skip.
                if (preloadIndex >= 0) {
                    player.replaceMediaItem(player.currentMediaItemIndex, initialStatus.items[preloadIndex])
                }
            } else {
                // Track original queue size for shuffle playlist first feature
                originalQueueSize = initialStatus.items.size
                player.setMediaItems(
                    initialStatus.items,
                    if (initialStatus.mediaItemIndex >
                        0
                    ) {
                        initialStatus.mediaItemIndex
                    } else {
                        0
                    },
                    initialStatus.position,
                )
                player.prepare()
                player.playWhenReady = playWhenReady
            }

            // Rebuild shuffle order if shuffle is enabled
            if (player.shuffleModeEnabled) {
                val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
                applyShuffleOrder(player.currentMediaItemIndex, player.mediaItemCount, shufflePlaylistFirst)
            }
        }
    }

    /**
     * Whether a video is playing as a guest on this player.
     *
     * The video side of the app does not own a player of its own: it hands its media source
     * here and this player renders it, so audio and video share one player, one session and
     * one notification. While a guest is active every song-specific path (queue persistence,
     * automix, lyrics, scrobble, Discord, cast sync, widgets) must stand down - the guest is
     * not a song.
     */
    private val _guestVideoActive = MutableStateFlow(false)
    val guestVideoActive: StateFlow<Boolean> = _guestVideoActive.asStateFlow()

    /**
     * What the video on the player says it is, for the observers outside this class.
     *
     * A video above the merge threshold is presented as a synthetic media item that
     * carries nothing of its own, so asking the item describes nothing - which is why
     * a playing video reported "no song playing" in the player and left the top bar
     * empty. Asked of the session instead, which is right either way.
     */
    fun currentGuestMetadata(): MediaMetadata? =
        if (_guestVideoActive.value) guestVideoMetadata() else null


    /**
     * Plays a video's media source on this player, replacing whatever the music queue held.
     * The music queue is snapshotted first so [endGuestVideo] can bring it back untouched.
     */
    fun playGuestVideoSource(
        source: MediaSource,
        startPositionMs: Long = 0L,
        playWhenReady: Boolean = true,
    ) {
        if (!_guestVideoActive.value) {
            // Video mode's state describes a song that was playing as a video, and any
            // switch still running was started against the music playlist and is about
            // to rewrite whatever is on the player. Clearing it here cancels that
            // switch and drops the state together: carrying it would report video mode
            // on for a video that needs no switching, hand sponsor-block lookups the
            // wrong video's id, and let a playback error try to restore an audio item
            // that has nothing to do with this one.
            resetVideoMode()
            if (queuePersistenceEnabled) saveQueueToDiskNow()
            _guestVideoActive.value = true
        }
        player.stop()
        player.clearMediaItems()
        player.setMediaSource(source, startPositionMs)
        player.prepare()
        player.playWhenReady = playWhenReady
    }

    /**
     * Queues the next video behind the one playing. Appending (rather than swapping) makes
     * videos real playlist entries: the player advances on its own at the end of an item,
     * previous/next become native seeks, and anything reading the playlist - the Up next
     * sheet included - sees the whole video queue.
     */
    fun appendGuestVideoSource(source: MediaSource) {
        if (!_guestVideoActive.value) return
        player.addMediaSource(source)
    }

    /**
     * The video a playlist item belongs to.
     *
     * A merged video-audio source is built as two halves, so the item on the player
     * carries the video's id with a suffix on it. Reading that back as though it were
     * a video's plain id is how "the item after this one" came to mean the video
     * already playing - which is what made a skip replay it instead of moving on.
     */
    private fun MediaItem?.videoIdOf(): String? {
        val id = this?.mediaId ?: return null
        return if (id.length > 11 && (id.endsWith("_v") || id.endsWith("_a"))) {
            id.dropLast(2)
        } else {
            id
        }
    }

    /**
     * What is on the player, as far as the video pipeline is concerned.
     *
     * These live here rather than over there because this is the class that owns the
     * playlist. The video pipeline used to count its items and index into it to
     * decide what came next, which is how the two came to disagree about what the
     * playlist was - one of them rewriting it while the other was reading it, and
     * each learning of the other's half of the arrangement only afterwards.
     */
    fun hasNextQueuedVideo(): Boolean = queuedVideoBeside(offset = 1)

    fun hasPreviousQueuedVideo(): Boolean = queuedVideoBeside(offset = -1)

    private fun queuedVideoBeside(offset: Int): Boolean {
        if (!_guestVideoActive.value) return false
        val exo = player
        val currentId = VideoPlaybackManager.uiState.value.session?.videoId ?: return false
        val otherId = runCatching {
            exo.getMediaItemAt(exo.currentMediaItemIndex + offset).videoIdOf()
        }.getOrNull()
        return otherId != null && otherId != currentId
    }

    /** Moves to the next or previous queued video, answering whether it moved. */
    fun seekToQueuedVideo(next: Boolean): Boolean {
        if (next && !hasNextQueuedVideo()) return false
        if (!next && !hasPreviousQueuedVideo()) return false
        if (next) {
            player.seekToNextMediaItem()
        } else {
            // Not seekToPreviousMediaItem(): a few seconds in, that restarts the
            // current item instead of moving, and the button looks broken even
            // though an older video is waiting in the queue.
            player.seekTo(player.currentMediaItemIndex - 1, 0L)
        }
        return true
    }

    /** Empties the video playlist, leaving what is playing on the player. */
    fun clearVideoPlaylist() {
        val exo = player
        val current = exo.currentMediaItemIndex
        for (index in exo.mediaItemCount - 1 downTo 0) {
            if (index != current) runCatching { exo.removeMediaItem(index) }
        }
    }

    /**
     * Takes a video out of the playlist.
     *
     * Matched on the video rather than on the item's id, because the two halves of a
     * merged source do not carry it - which is why removing a queued video used to
     * leave it on the player, where it was reached again a moment later as though
     * nothing had happened.
     */
    fun removeQueuedVideo(videoId: String) {
        val exo = player
        val current = exo.currentMediaItemIndex
        for (index in exo.mediaItemCount - 1 downTo 0) {
            if (index == current) continue
            val isIt = runCatching { exo.getMediaItemAt(index).videoIdOf() }.getOrNull() == videoId
            if (isIt) runCatching { exo.removeMediaItem(index) }
        }
    }

    /**
     * Hands the player back to music. With [restoreQueue] the snapshot taken by
     * [playGuestVideoSource] is reloaded, paused, exactly where the listener left it.
     */
    fun endGuestVideo(restoreQueue: Boolean) {
        if (!_guestVideoActive.value) return
        _guestVideoActive.value = false
        if (restoreQueue) restorePersistedQueuePaused()
        // The video is gone: hand the widget, presence and scrobbler back to the music
        // path immediately instead of waiting for the debounced song update to emit.
        updateWidgetUI(player.isPlaying)
        syncDiscordState()
    }

    /** The same persisted-queue read the service boot path uses, replayed paused. */
    private fun restorePersistedQueuePaused() {
        if (!queuePersistenceEnabled) return
        val queueFile = filesDir.resolve(PERSISTENT_QUEUE_FILE)
        if (!queueFile.exists()) return
        runCatching {
            queueFile.inputStream().use { fis ->
                ObjectInputStream(fis).use { oos -> oos.readObject() as PersistQueue }
            }
        }.onSuccess { queue ->
            runCatching {
                val restoredQueue = queue.toQueue()
                scope.launch {
                    playerInitialized.first { it }
                    if (isActive && !_guestVideoActive.value) {
                        playQueue(queue = restoredQueue, playWhenReady = false)
                    }
                }
            }
        }
    }

    fun startRadioSeamlessly() {
        // Safety Check: Ensuring Player is initilized
        if (!playerInitialized.value) {
            Timber.tag(TAG).w("startRadioSeamlessly called before player initialization")
            return
        }
        
        val currentMediaMetadata = player.currentMetadata ?: return

        val currentIndex = player.currentMediaItemIndex
        val currentMediaId = currentMediaMetadata.id

        scope.launch(SilentHandler) {
            // Use radio playlist format for better compatibility
            val radioQueue = YouTubeQueue(
                endpoint = WatchEndpoint(
                    videoId = currentMediaId,
                    playlistId = "RDAMVM$currentMediaId",
                    params = "wAEB"
                )
            )
            
            try {
                val initialStatus = withContext(Dispatchers.IO) {
                    radioQueue.getInitialStatus()
                        .filterExplicit(dataStore.get(HideExplicitKey, false))
                        .filterVideoSongs(dataStore.get(HideVideoSongsKey, false))
                }

                if (initialStatus.title != null) {
                    queueTitle = initialStatus.title
                }

                // Keep recommendations fresh: YouTube radio can repeat the seed, queue history,
                // and even duplicate entries within the same response.
                val existingMediaIds = (0 until player.mediaItemCount)
                    .map { player.getMediaItemAt(it).mediaId }
                    .toSet()
                val radioItems = initialStatus.items
                    .distinctBy { it.mediaId }
                    .filterNot { it.mediaId in existingMediaIds }

                // Do not apply an async result after the user has changed songs/queues.
                if (player.currentMediaItem?.mediaId != currentMediaId) return@launch
                if (radioItems.isEmpty()) {
                    throw IllegalStateException("Radio returned no new recommendations")
                }
                if (radioItems.isNotEmpty()) {
                    val itemCount = player.mediaItemCount

                    if (itemCount > currentIndex + 1) {
                        player.removeMediaItems(currentIndex + 1, itemCount)
                    }

                    player.addMediaItems(currentIndex + 1, radioItems)
                    if (player.shuffleModeEnabled) {
                        val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
                        applyShuffleOrder(player.currentMediaItemIndex, player.mediaItemCount, shufflePlaylistFirst)
                    }
                }

                currentQueue = radioQueue
            } catch (e: Exception) {
                // Fallback: try with related endpoint
                try {
                    val nextResult = withContext(Dispatchers.IO) {
                        YouTube.next(WatchEndpoint(videoId = currentMediaId)).getOrNull()
                    }
                    nextResult?.relatedEndpoint?.let { relatedEndpoint ->
                        val relatedPage = withContext(Dispatchers.IO) {
                            YouTube.related(relatedEndpoint).getOrNull()
                        }
                        relatedPage?.songs?.let { songs ->
                            val existingMediaIds = (0 until player.mediaItemCount)
                                .map { player.getMediaItemAt(it).mediaId }
                                .toSet()
                            val radioItems = songs
                                .distinctBy { it.id }
                                .filterNot { it.id in existingMediaIds }
                                .map { it.toMediaItem() }
                                .filterExplicit(dataStore.get(HideExplicitKey, false))
                                .filterVideoSongs(dataStore.get(HideVideoSongsKey, false))
                            
                            if (radioItems.isNotEmpty() && player.currentMediaItem?.mediaId == currentMediaId) {
                                val itemCount = player.mediaItemCount
                                if (itemCount > currentIndex + 1) {
                                    player.removeMediaItems(currentIndex + 1, itemCount)
                                }
                                player.addMediaItems(currentIndex + 1, radioItems)
                                if (player.shuffleModeEnabled) {
                                    val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
                                    applyShuffleOrder(player.currentMediaItemIndex, player.mediaItemCount, shufflePlaylistFirst)
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Silent fail
                }
            }
        }
    }

    fun getAutomixAlbum(albumId: String) {
        scope.launch(SilentHandler) {
            YouTube
                .album(albumId)
                .onSuccess {
                    getAutomix(it.album.playlistId)
                }
        }
    }

    fun getAutomix(playlistId: String) {
        if (dataStore.get(SimilarContent, true) &&
            !(dataStore.get(DisableLoadMoreWhenRepeatAllKey, false) && player.repeatMode == REPEAT_MODE_ALL)) {
            scope.launch(SilentHandler) {
                try {
                    // Try primary method
                    YouTube.next(WatchEndpoint(playlistId = playlistId))
                        .onSuccess { firstResult ->
                            YouTube.next(WatchEndpoint(playlistId = firstResult.endpoint.playlistId))
                                .onSuccess { secondResult ->
                                    val queuedIds = (0 until player.mediaItemCount)
                                        .map { player.getMediaItemAt(it).mediaId }
                                        .toSet()
                                    automixItems.value = secondResult.items
                                        .distinctBy { it.id }
                                        .filterNot { it.id in queuedIds }
                                        .map { it.toMediaItem() }
                                }
                                .onFailure {
                                    // Fallback: use first result items
                                    if (firstResult.items.isNotEmpty()) {
                                        val queuedIds = (0 until player.mediaItemCount)
                                            .map { player.getMediaItemAt(it).mediaId }
                                            .toSet()
                                        automixItems.value = firstResult.items
                                            .distinctBy { it.id }
                                            .filterNot { it.id in queuedIds }
                                            .map { it.toMediaItem() }
                                    }
                                }
                        }
                        .onFailure {
                            // Fallback: try with radio format
                            val currentSong = player.currentMetadata
                            if (currentSong != null) {
                                YouTube.next(WatchEndpoint(
                                    videoId = currentSong.id,
                                    playlistId = "RDAMVM${currentSong.id}",
                                    params = "wAEB"
                                )).onSuccess { radioResult ->
                                    val filteredItems = radioResult.items
                                        .filter { it.id != currentSong.id }
                                        .map { it.toMediaItem() }
                                    if (filteredItems.isNotEmpty()) {
                                        automixItems.value = filteredItems
                                    }
                                }.onFailure {
                                    // Final fallback: try related endpoint
                                    YouTube.next(WatchEndpoint(videoId = currentSong.id)).getOrNull()?.relatedEndpoint?.let { relatedEndpoint ->
                                        YouTube.related(relatedEndpoint).onSuccess { relatedPage ->
                                            val relatedItems = relatedPage.songs
                                                .filter { it.id != currentSong.id }
                                                .map { it.toMediaItem() }
                                            if (relatedItems.isNotEmpty()) {
                                                automixItems.value = relatedItems

                                            }
                                        }
                                    }
                                }
                            }
                        }
                } catch (_: Exception) {
                    // Silent fail
                }
            }
        }
    }

    fun addToQueueAutomix(
        item: MediaItem,
        position: Int,
    ) {
        automixItems.value =
            automixItems.value.toMutableList().apply {
                removeAt(position)
            }
        addToQueue(listOf(item))
    }

    fun playNextAutomix(
        item: MediaItem,
        position: Int,
    ) {
        automixItems.value =
            automixItems.value.toMutableList().apply {
                removeAt(position)
            }
        playNext(listOf(item))
    }

    fun clearAutomix() {
        automixItems.value = emptyList()
    }

    private fun enqueueNextAutomixItemIfNeeded() {
        if (automixItems.value.isEmpty() || player.mediaItemCount == 0) return
        if (player.repeatMode != REPEAT_MODE_OFF || player.currentTimeline.isEmpty) return
        // On TV, automix only applies to normal (audio) songs. While a video-backed
        // song is playing it is disabled so SponsorBlock and the video queue behave
        // normally; the next video song is picked up via onMediaItemTransition instead.
        if (isTvDevice && isVideoMode) return

        val nextIndex = player.currentTimeline.getNextWindowIndex(
            player.currentMediaItemIndex,
            REPEAT_MODE_OFF,
            player.shuffleModeEnabled,
        )
        if (nextIndex == C.INDEX_UNSET) {
            // Automix must only insert regular (audio) songs. Video songs are left to
            // play natively and transition via onMediaItemTransition, where SponsorBlock
            // loads correctly. Picking the first non-video item also removes it from the
            // pool at its actual index.
            val nextItem = automixItems.value.firstOrNull { it.metadata?.isVideoSong != true }
            if (nextItem != null) {
                val index = automixItems.value.indexOf(nextItem)
                addToQueueAutomix(nextItem, index)
            }
        }
    }

    fun playNext(items: List<MediaItem>) {
        // If queue is empty or player is idle, play immediately instead
        if (player.mediaItemCount == 0 || player.playbackState == STATE_IDLE) {
            player.setMediaItems(items)
            player.prepare()
            // Don't start local playback if casting
            if (castConnectionHandler?.isCasting?.value != true) {
                player.play()
            }
            return
        }

        val insertIndex = player.currentMediaItemIndex + 1
        val shuffleEnabled = player.shuffleModeEnabled

        // Insert items immediately after the current item in the window/index space
        player.addMediaItems(insertIndex, items)
        player.prepare()

        if (shuffleEnabled) {
            // Rebuild shuffle order so that newly inserted items are played next
            val timeline = player.currentTimeline
            if (!timeline.isEmpty) {
                val size = timeline.windowCount
                val currentIndex = player.currentMediaItemIndex

                // Newly inserted indices are a contiguous range [insertIndex, insertIndex + items.size)
                val newIndices = (insertIndex until (insertIndex + items.size)).toSet()

                // Collect existing shuffle traversal order excluding current index
                val orderAfter = mutableListOf<Int>()
                var idx = currentIndex
                while (true) {
                    idx = timeline.getNextWindowIndex(idx, Player.REPEAT_MODE_OFF, /*shuffleModeEnabled=*/true)
                    if (idx == C.INDEX_UNSET) break
                    if (idx != currentIndex) orderAfter.add(idx)
                }

                val prevList = mutableListOf<Int>()
                var pIdx = currentIndex
                while (true) {
                    pIdx = timeline.getPreviousWindowIndex(pIdx, Player.REPEAT_MODE_OFF, /*shuffleModeEnabled=*/true)
                    if (pIdx == C.INDEX_UNSET) break
                    if (pIdx != currentIndex) prevList.add(pIdx)
                }
                prevList.reverse() // preserve original forward order

                val existingOrder = (prevList + orderAfter).filter { it != currentIndex && it !in newIndices }

                // Build new shuffle order: current -> newly inserted (in insertion order) -> rest
                val nextBlock = (insertIndex until (insertIndex + items.size)).toList()
                val finalOrder = IntArray(size)
                var pos = 0
                finalOrder[pos++] = currentIndex
                nextBlock.forEach { if (it in 0 until size) finalOrder[pos++] = it }
                existingOrder.forEach { if (pos < size) finalOrder[pos++] = it }

                // Fill any missing indices (safety) to ensure a full permutation
                if (pos < size) {
                    for (i in 0 until size) {
                        if (!finalOrder.contains(i)) {
                            finalOrder[pos++] = i
                            if (pos == size) break
                        }
                    }
                }

                player.setShuffleOrder(DefaultShuffleOrder(finalOrder, System.currentTimeMillis()))
            }
        }
    }

    fun addToQueue(items: List<MediaItem>) {
        player.addMediaItems(items)
        if (player.shuffleModeEnabled) {
            val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
            applyShuffleOrder(player.currentMediaItemIndex, player.mediaItemCount, shufflePlaylistFirst)
        }
        player.prepare()
    }

    fun toggleLibrary() {
        scope.launch {
            val songToToggle = currentSong.first()
            songToToggle?.let {
                val isInLibrary = it.song.inLibrary != null
                val token = if (isInLibrary) it.song.libraryRemoveToken else it.song.libraryAddToken
                
                // Call YouTube API with feedback token if available
                token?.let { feedbackToken ->
                    YouTube.feedback(listOf(feedbackToken))
                }
                
                // Update local database
                database.query {
                    update(it.song.toggleLibrary())
                }
                currentMediaMetadata.value = player.currentMetadata
            }
        }
    }

    fun toggleLike() {
        scope.launch {
            val songToToggle = currentSong.first()
            songToToggle?.let {
                val song = it.song.toggleLike()
                database.query {
                    update(song)
                    syncUtils.likeSong(song)

                    // Check if auto-download on like is enabled and the song is now liked
                    if (dataStore.get(AutoDownloadOnLikeKey, false) && song.liked) {
                        // Trigger download for the liked song
                        val downloadRequest =
                            androidx.media3.exoplayer.offline.DownloadRequest
                                .Builder(song.id, song.id.toUri())
                                .setCustomCacheKey(song.id)
                                .setData(song.title.toByteArray())
                                .build()
                        androidx.media3.exoplayer.offline.DownloadService.sendAddDownload(
                            this@MusicService,
                            ExoDownloadService::class.java,
                            downloadRequest,
                            false
                        )
                    }
                }
                currentMediaMetadata.value = player.currentMetadata
            }
        }
    }

    fun toggleStartRadio() {
        startRadioSeamlessly()
    }

    /**
     * Loudness normalization for the current player's [NormalizationGainAudioProcessor].
     *
     * - Off: 0 dB.
     * - YouTube gave the track's loudness: gain = -loudness, clamped to [MIN_GAIN_MB]..[MAX_GAIN_MB].
     * - No loudness data (YouTube does not send it for many tracks): the processor measures the
     *   track while it plays and picks the gain itself.
     *
     * Safe to call repeatedly (track change, format arrival, setting change).
     */
    private fun applyNormalizationGain() {
        val target = player
        val processor = normalizationProcessors[target] ?: return

        scope.launch {
            try {
                val mediaId = withContext(Dispatchers.Main) { target.currentMediaItem?.mediaId }
                val enabled = withContext(Dispatchers.IO) {
                    dataStore.data.map { it[AudioNormalizationKey] ?: true }.first()
                }

                if (!enabled || mediaId == null) {
                    processor.setGainDb(0f, mediaId)
                    return@launch
                }

                val loudness = loudnessCache[mediaId] ?: withContext(Dispatchers.IO) {
                    database.format(mediaId).first()?.let { it.loudnessDb ?: it.perceptualLoudnessDb }
                }?.also { loudnessCache[mediaId] = it }

                // The track changed while we were looking it up; the call for the new track wins.
                if (withContext(Dispatchers.Main) { target.currentMediaItem?.mediaId } != mediaId) return@launch

                val minGainDb = MIN_GAIN_MB / 100f
                val maxGainDb = MAX_GAIN_MB / 100f
                if (loudness == null) {
                    Timber.tag(TAG).d("No YouTube loudness for $mediaId - measuring it from the audio")
                    processor.useMeasuredLoudness(mediaId, processor.currentGainDb, minGainDb, maxGainDb)
                } else {
                    val gainDb = NormalizationGainAudioProcessor.serverGainDb(loudness, minGainDb, maxGainDb) ?: 0f
                    processor.setGainDb(gainDb, mediaId)
                    Timber.tag(TAG).d("Normalization gain for $mediaId: $gainDb dB")
                }
            } catch (e: Exception) {
                reportException(e)
            }
        }
    }

    private fun openAudioEffectSession() {
        if (isAudioEffectSessionOpened) return
        val sessionId = player.audioSessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        isAudioEffectSessionOpened = true
        audioEffectSessionId = sessionId
        applyNormalizationGain()
        sendBroadcast(
            Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            },
        )
    }

    private fun closeAudioEffectSession() {
        if (!isAudioEffectSessionOpened) return
        val sessionId = audioEffectSessionId
        isAudioEffectSessionOpened = false
        audioEffectSessionId = C.AUDIO_SESSION_ID_UNSET
        sendBroadcast(
            Intent(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION).apply {
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            },
        )
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        // Skip transitions triggered by our own MergingMediaSource injection.
        // The merged source has MediaItem.EMPTY which would cause false "new
        // song" detection and resetVideoMode(), destroying ongoing video switch
        // state (originalAudioMediaItem, currentMediaMetadata, etc.)
        if (isInjectingVideoSource) {
            Timber.d("onMediaItemTransition: Skipping - video source injection in progress")
            return
        }
        if (guestVideoActive.value) {
            // A guest video owns the player; none of the music-path bookkeeping (queue
            // paging, automix, cast) applies to it. The metadata still moves so anything
            // observing the session sees the video, the music track's scrobble window
            // closes (the video's own timer is started by syncVideoIntegrations), and
            // the widget repaints with the incoming video's title.
            //
            // Asked of the video session rather than of the media item, because a
            // merged video-audio source is presented by a synthetic media item that
            // carries no tag - so on any video above the merge threshold the item on
            // its own described nothing at all.
            currentMediaMetadata.value = guestVideoMetadata() ?: mediaItem?.metadata
            lastTransitionMediaId = mediaItem?.mediaId
            scrobbleManager?.onSongStop()
            updateWidgetUI(player.isPlaying)
            return
        }
        // Update immediately for queue transitions. Waiting for the later
        // batched onEvents update can leave TV video mode resolving streams
        // against the previous item while the next item's audio is already
        // playing, which shows a black video surface.
        currentMediaMetadata.value = mediaItem?.metadata
        runCatching { enqueueNextAutomixItemIfNeeded() }

        // Load SponsorBlock for audio-only playback here. In video mode the
        // actual YouTube video id is resolved later by setVideoMode(), so using
        // mediaItem.mediaId during transitions can query the wrong SponsorBlock id.
        if (sponsorBlockManager.enabled.value && !isVideoMode && !_isVideoSwitching.value && mediaItem?.mediaId != null) {
            val mediaId = mediaItem.mediaId
            scope.launch {
                try {
                    sponsorBlockManager.loadSegments(mediaId, currentPlaybackDurationMs())
                } catch (e: Exception) {
                    Timber.e(e, "onMediaItemTransition: SponsorBlock load failed")
                }
            }
        }

        val newMediaId = mediaItem?.mediaId

        // currentMediaMetadata was just overwritten with the incoming item's metadata,
        // whose .id is never set by our MediaItem builders — so comparing it against
        // mediaId can never detect a change. Compare against the previously-seen
        // mediaId instead. Transitions fired by our own video-mode source replacement
        // carry the SAME mediaId and are ignored, breaking the infinite re-fetch loop
        // that showed a black video surface on the next song and eventually crashed.
        val isNewSong = newMediaId != null && newMediaId != lastTransitionMediaId
        lastTransitionMediaId = newMediaId

        if (isNewSong) {
            // If we were in video mode, just clear the source tracking without
            // resetting the full video state — this avoids the black screen gap
            // where video surface has no content while we re-fetch for the new song.
            if (isVideoMode) {
                videoSwitchJob?.cancel()
                _isVideoSwitching.value = false
                sponsorBlockManager.reset()
                currentVideoUrl = null
                currentVideoSourceMediaId = null
                _currentVideoId.value = null
                _videoFetchError.value = null
                _videoModeMessage.value = null
                // Keep isVideoMode = true so the video surface stays visible
                // during the transition to the next song
            } else {
                resetVideoMode()
            }

            // Video songs in the music path always play as audio. Never
            // auto-fetch/switch to a matching video. Drop any lingering video
            // mode so playback continues as audio on every transition.
            if (isVideoMode) {
                Timber.d("onMediaItemTransition: Dropping video mode (music path plays audio)")
                resetVideoMode()
            } else {
                _isVideoSwitching.value = false
            }
        } else {
            Timber.d("onMediaItemTransition: Skipping video mode reset - currently switching")
        }

        lastPlaybackSpeed = -1.0f // force update song

        applyNormalizationGain()

        discordUpdateJob?.cancel()

        scrobbleManager?.onSongStop()
        if (player.playWhenReady && player.playbackState == Player.STATE_READY) {
            scrobbleManager?.onSongStart(player.currentMetadata, duration = player.duration)
        }

        // Ensure playback continues when transitioning to new media item (including in background)
        // This fixes autoplay not starting until app is reopened
        if (player.playWhenReady && !player.isPlaying && player.playbackState == Player.STATE_READY) {
            player.play()
        }

        // Sync Cast when media changes and Cast is connected
        // Skip if this change was triggered by Cast sync (to prevent loops)
        if (castConnectionHandler?.isCasting?.value == true && 
            castConnectionHandler?.isSyncingFromCast != true && 
            mediaItem != null) {
            val metadata = mediaItem.metadata
            if (metadata != null) {
                // Try to navigate to the item if it's already in Cast queue
                // This avoids a full reload which causes the widget to refresh
                val navigated = castConnectionHandler?.navigateToMediaIfInQueue(metadata.id) ?: false
                if (!navigated) {
                    // Item not in Cast queue, need to reload
                    castConnectionHandler?.loadMedia(metadata)
                }
            }
        }

        // Auto load more songs from queue
        if (dataStore.get(AutoLoadMoreKey, true) &&
            reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT &&
            player.mediaItemCount - player.currentMediaItemIndex <= 5 &&
            currentQueue.hasNextPage() &&
            !(dataStore.get(DisableLoadMoreWhenRepeatAllKey, false) && player.repeatMode == REPEAT_MODE_ALL)
        ) {
            scope.launch(SilentHandler) {
                val mediaItems = withContext(Dispatchers.IO) {
                    currentQueue.nextPage()
                        .filterExplicit(dataStore.get(HideExplicitKey, false))
                        .filterVideoSongs(dataStore.get(HideVideoSongsKey, false))
                }
                if (player.playbackState != STATE_IDLE && mediaItems.isNotEmpty()) {
                    val queuedIds = (0 until player.mediaItemCount)
                        .map { player.getMediaItemAt(it).mediaId }
                        .toSet()
                    val newMediaItems = mediaItems
                        .distinctBy { it.mediaId }
                        .filterNot { it.mediaId in queuedIds }
                    player.addMediaItems(newMediaItems)
                    if (player.shuffleModeEnabled) {
                        val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
                        applyShuffleOrder(player.currentMediaItemIndex, player.mediaItemCount, shufflePlaylistFirst)
                    }
                }
            }
        }

        // Save state when media item changes
        if (queuePersistenceEnabled) {
            saveQueueToDisk()
        }

        // Update TV home screen recommendations when song changes
        val isTv = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
        if (isTv) {
            try {
                val helperClass = Class.forName("com.auramusic.app.tv.TvRecommendationHelper")
                val method = helperClass.getMethod("scheduleUpdate", android.content.Context::class.java)
                method.invoke(null, this)
            } catch (_: ClassNotFoundException) {
                // TV variant not available in this build
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Failed to update TV recommendations")
            }
        }
    }

    override fun onPlaybackStateChanged(
        @Player.State playbackState: Int,
    ) {
        // If we're in video mode and playback fails, show an error but don't auto-switch
        // Let the user manually toggle back to audio
        if (isVideoMode && playbackState == Player.STATE_IDLE) {
            // Player went idle while in video mode - check if this is due to an error
            // We'll rely on onPlayerError to handle this
            Timber.d("onPlaybackStateChanged: Video mode, player went to STATE_IDLE")
        }

        // Save state when playback state changes (but not during silence skipping)
        if (queuePersistenceEnabled && !isSilenceSkipping) {
            saveQueueToDisk()
        }

        if (playbackState == Player.STATE_READY) {
            consecutivePlaybackErr = 0
            retryCount = 0
            waitingForNetworkConnection.value = false
            retryJob?.cancel()
            if (::sponsorBlockManager.isInitialized) {
                sponsorBlockManager.updateDuration(currentPlaybackDurationMs())
            }
            
            // Reset retry count for current song on successful playback
            player.currentMediaItem?.mediaId?.let { mediaId ->
                resetRetryCount(mediaId)
                Timber.tag(TAG).d("Playback successful for $mediaId, reset retry count")
            }
            // Not while a video is playing. Automix clones the playlist onto a second
            // player and then swaps that player in, and cloning a video playlist
            // carries its sources with it - while the swap detaches the very player
            // the video is on, leaving it playing on a surface nobody is showing and
            // no longer receiving the events that end it.
            if (!_guestVideoActive.value) scheduleAutomix()
        }

        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
            scrobbleManager?.onSongStop()

            // Update TV recommendations when playback stops (saves position for "Continue Watching")
            val isTv = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
            if (isTv) {
                try {
                    val helperClass = Class.forName("com.auramusic.app.tv.TvRecommendationHelper")
                    val method = helperClass.getMethod("scheduleUpdate", android.content.Context::class.java)
                    method.invoke(null, this@MusicService)
                } catch (_: ClassNotFoundException) {
                    // TV variant not available in this build
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "Failed to update TV recommendations on stop")
                }
            }
        }
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (playWhenReady && projectivyPreviewFocused) {
            Timber.tag(TAG).i(
                "Keeping AuraMusic paused while Projectivy song card is focused title=%s",
                projectivyPreviewTitle,
            )
            pauseForProjectivyPreview()
            return
        }

        // Safety net: if local player tries to start while casting, immediately pause it
        if (playWhenReady && castConnectionHandler?.isCasting?.value == true) {
            player.pause()
            return
        }

        // When the music player truly starts playing, the in-app video player (and its
        // miniplayer + notification) gives way so the music player owns the shade again:
        // the video pauses, collapses, and its media notification is removed. While the
        // video is a guest on this player the playWhenReady signal is the video's own,
        // so it must not hand the screen to music.
        if (playWhenReady && !guestVideoActive.value) {
            try {
                VideoPlaybackManager.giveWayToMusic(applicationContext)
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Video playback handoff to music failed")
            }
            // A cold start brings back whichever side played last. Music says so here,
            // where music is genuinely running rather than merely queued.
            scope.launch {
                runCatching {
                    dataStore.edit {
                        it[LastPlayedMediaKindKey] = VideoPlaybackManager.MEDIA_KIND_MUSIC
                    }
                }
            }
        }

        if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
            if (playWhenReady) {
                isPausedByVolumeMute = false
            }

            if (!playWhenReady && !isPausedByVolumeMute) {
                // A later focus gain must not undo an explicit user pause.
                wasPlayingBeforeAudioFocusLoss = false
                wasPlayingBeforeVolumeMute = false
            }
        }

        if (playWhenReady) {
            applyNormalizationGain()
        }
    }

    override fun onEvents(
        player: Player,
        events: Player.Events,
    ) {
        if (events.containsAny(
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_PLAY_WHEN_READY_CHANGED
            )
        ) {
            if (!guestVideoActive.value) scheduleAutomix()
            val isBufferingOrReady =
                player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_READY
            if (isBufferingOrReady && player.playWhenReady) {
                val focusGranted = requestAudioFocus()
                // The music EQ chain belongs to songs, not to a guest video's audio.
                if (focusGranted && !guestVideoActive.value) {
                    openAudioEffectSession()
                }
            } else {
                closeAudioEffectSession()
            }
        }
        if (events.containsAny(EVENT_TIMELINE_CHANGED, EVENT_POSITION_DISCONTINUITY)) {
            if (!isInjectingVideoSource) {
                currentMediaMetadata.value = player.currentMetadata
            }
        }

        // Widget and Discord RPC updates. Runs during a guest video too - the widget
        // funnel below branches on guestVideoActive, so a video pause still stops the
        // progress loop and clears presence exactly like a song pause does.
        if (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED)) {
            if (!guestVideoActive.value && player.isPlaying && videoTakeoverActive) {
                // Music is actually playing again: the video no longer owns the shade,
                // so allow the music media notification to be posted once more.
                clearVideoTakeover()
                promoteToForegroundWithLatestNotification()
            }
            updateWidgetUI(player.isPlaying)
            if (player.isPlaying) {
                startWidgetUpdates()
            } else {
                stopWidgetUpdates()
            }
            if (!player.isPlaying && !events.containsAny(Player.EVENT_POSITION_DISCONTINUITY, Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                if (DiscordRpcManager.isReady()) DiscordRpcManager.clear()
            }
        }

        // Update Discord RPC when media item changes or playback starts.
        // Trigger on MEDIA_ITEM_TRANSITION unconditionally: during an automatic
        // transition the player is frequently still buffering (not yet "playing"),
        // so gating on player.isPlaying would skip the update and leave the
        // previous song's text/thumbnail showing. The play-state change handler
        // (below) re-syncs once playback actually resumes. syncDiscordState picks
        // song or video data from whichever medium owns the player.
        if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION) ||
            (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED) && player.isPlaying)
        ) {
            syncDiscordState()
        }

        // Scrobbling: the video session is shaped into a track for the scrobbler, so a
        // video keeps Last.fm in step exactly like a song does.
        if (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED)) {
            val scrobbleMetadata =
                if (guestVideoActive.value) guestVideoMetadata() else player.currentMetadata
            scrobbleManager?.onPlayerStateChanged(player.isPlaying, scrobbleMetadata, duration = player.duration)
        }

    }

    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        updateNotification()
        if (shuffleModeEnabled) {
            // If queue is empty, don't shuffle
            if (player.mediaItemCount == 0) return

            val shufflePlaylistFirst = dataStore.get(ShufflePlaylistFirstKey, false)
            val currentIndex = player.currentMediaItemIndex
            val totalCount = player.mediaItemCount

            applyShuffleOrder(currentIndex, totalCount, shufflePlaylistFirst)
        }

        // Save shuffle mode to preferences
        if (dataStore.get(RememberShuffleAndRepeatKey, true)) {
            scope.launch {
                dataStore.edit { settings ->
                    settings[ShuffleModeKey] = shuffleModeEnabled
                }
            }
        }

        // Save state when shuffle mode changes
        if (queuePersistenceEnabled) {
            saveQueueToDisk()
        }
    }

    override fun onRepeatModeChanged(repeatMode: Int) {
        updateNotification()
        scheduleAutomix()
        scope.launch {
            dataStore.edit { settings ->
                settings[RepeatModeKey] = repeatMode
            }
        }

        // Save state when repeat mode changes
        if (queuePersistenceEnabled) {
            saveQueueToDisk()
        }
    }

    /**
     * Applies a new shuffle order to the player, maintaining the current item's position.
     * If `shufflePlaylistFirst` is true, it attempts to shuffle original items separately from added items.
     */
    private fun applyShuffleOrder(
        currentIndex: Int,
        totalCount: Int,
        shufflePlaylistFirst: Boolean
    ) {
        if (totalCount == 0) return

        if (shufflePlaylistFirst && originalQueueSize > 0 && originalQueueSize < totalCount) {
            // Shuffle original items and added items separately
            val originalIndices = (0 until originalQueueSize).filter { it != currentIndex }.toMutableList()
            val addedIndices = (originalQueueSize until totalCount).filter { it != currentIndex }.toMutableList()
            
            originalIndices.shuffle()
            addedIndices.shuffle()
            
            val shuffledIndices = IntArray(totalCount)
            var pos = 0
            shuffledIndices[pos++] = currentIndex
            
            if (currentIndex < originalQueueSize) {
                originalIndices.forEach { shuffledIndices[pos++] = it }
                addedIndices.forEach { shuffledIndices[pos++] = it }
            } else {
                (0 until originalQueueSize).shuffled().forEach { shuffledIndices[pos++] = it }
                addedIndices.forEach { shuffledIndices[pos++] = it }
            }
            player.setShuffleOrder(DefaultShuffleOrder(shuffledIndices, System.currentTimeMillis()))
        } else {
            val shuffledIndices = IntArray(totalCount) { it }
            shuffledIndices.shuffle()
            // Ensure current item is first in the shuffle order
            val currentItemIndexInShuffled = shuffledIndices.indexOf(currentIndex)
            if (currentItemIndexInShuffled != -1) { // Should always be true if totalCount > 0
                val temp = shuffledIndices[0]
                shuffledIndices[0] = shuffledIndices[currentItemIndexInShuffled]
                shuffledIndices[currentItemIndexInShuffled] = temp
            }
            player.setShuffleOrder(DefaultShuffleOrder(shuffledIndices, System.currentTimeMillis()))
        }
    }

    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
        super.onPlaybackParametersChanged(playbackParameters)
        if (playbackParameters.speed != lastPlaybackSpeed) {
            lastPlaybackSpeed = playbackParameters.speed
            discordUpdateJob?.cancel()

            // Playback speed changes the presence timestamps; re-sync after it settles.
            DiscordRpcManager.notifySettingsChanged()
            discordUpdateJob = scope.launch {
                delay(1000)
                if (player.playWhenReady && player.playbackState == Player.STATE_READY) {
                    syncDiscordState()
                }
            }
        }
    }

    /**
     * Extracts the HTTP response code from an error's cause chain.
     * Returns null if no HTTP response code is found.
     */
    private fun getHttpResponseCode(error: PlaybackException): Int? {
        var cause: Throwable? = error.cause
        while (cause != null) {
            if (cause is HttpDataSource.InvalidResponseCodeException) {
                return cause.responseCode
            }
            cause = cause.cause
        }
        return null
    }
    
    /**
     * Checks if the error is caused by an expired/forbidden URL (HTTP 403).
     * This typically happens when a YouTube stream URL expires.
     */
    private fun isExpiredUrlError(error: PlaybackException): Boolean {
        val responseCode = getHttpResponseCode(error)
        return responseCode == 403
    }

    /**
     * Checks if the error is YouTube/GVS throttling us (HTTP 429/503).
     * Retrying these quickly makes the block worse — they need long backoff.
     */
    private fun isRateLimitError(error: PlaybackException): Boolean {
        val responseCode = getHttpResponseCode(error)
        return responseCode == 429 || responseCode == 503
    }

    /**
     * Checks if the error is a Range Not Satisfiable error (HTTP 416).
     * This happens when cached data doesn't match the actual stream size.
     */
    private fun isRangeNotSatisfiableError(error: PlaybackException): Boolean {
        val responseCode = getHttpResponseCode(error)
        return responseCode == 416
    }
    
    /**
     * Checks if the error is a "page needs to be reloaded" error.
     * This is a YouTube-specific error that requires refreshing the stream.
     */
    private fun isPageReloadError(error: PlaybackException): Boolean {
        val errorMessage = error.message?.lowercase() ?: ""
        val causeMessage = error.cause?.message?.lowercase() ?: ""
        val innerCauseMessage = error.cause?.cause?.message?.lowercase() ?: ""
        
        val reloadKeywords = listOf(
            "page needs to be reloaded",
            "pagina deve essere ricaricata",
            "la pagina deve essere ricaricata",
            "page must be reloaded",
            "reload",
            "ricaricata"
        )
        
        return reloadKeywords.any { keyword ->
            errorMessage.contains(keyword) || 
            causeMessage.contains(keyword) || 
            innerCauseMessage.contains(keyword)
        }
    }

    /**
     * A cache file that has gone missing underneath the player. Recoverable by resolving
     * the stream again - treating it as a broken song skipped a track that plays fine.
     */
    private fun isFileNotFoundError(error: PlaybackException): Boolean =
        error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ||
            (error.cause as? PlaybackException)?.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND

    /** Cast and other remote-playback errors: the stream URL has to be resolved again. */
    private fun isRemotePlaybackError(error: PlaybackException): Boolean =
        error.errorCode == PlaybackException.ERROR_CODE_REMOTE_ERROR

    private fun isNetworkRelatedError(error: PlaybackException): Boolean {
        // Don't treat specific errors as network errors - they need special handling
        if (isExpiredUrlError(error) || isRangeNotSatisfiableError(error) || isPageReloadError(error)) {
            return false
        }
        return error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE ||
                error.cause is java.net.ConnectException ||
                error.cause is java.net.UnknownHostException ||
                (error.cause as? PlaybackException)?.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
    }

    /**
     * Checks if the stream handed to the container parser was corrupt (bad byte range),
     * which cannot be recovered by re-preparing the same item.
     */
    // Check if this is a stream/container corruption error (bad byte range handed to the
    // container parser). Deliberately does NOT match on "AudioTrack": AudioTrack init/write
    // failures are renderer problems, and skipping the song on them is wrong — they must fall
    // through to isAudioRendererError(), which retries the same position instead.
    private fun isStreamDecodingError(error: PlaybackException): Boolean {
        val message = error.message ?: ""
        val causeMessage = error.cause?.message ?: ""
        return message.contains("srcPos=") ||
                message.contains("src.length") ||
                causeMessage.contains("srcPos=") ||
                causeMessage.contains("src.length")
    }

    private fun isAudioRendererError(error: PlaybackException): Boolean {
        return error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                (error.cause as? PlaybackException)?.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ||
                (error.cause as? PlaybackException)?.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED
    }

    override fun onPlayerError(error: PlaybackException) {
        super.onPlayerError(error)
        
        // Safety check : ensuring player is still initialized
        if (!playerInitialized.value) {
            Timber.tag(TAG).e(error, "Player error occurred but player not initialized")
            return
        }
        
        val mediaId = player.currentMediaItem?.mediaId
        Timber.tag(TAG).w(error, "Player error occurred for $mediaId: errorCode=${error.errorCode}, message=${error.message}, isVideoMode=$isVideoMode")
        
        if (isVideoMode && mediaId != null) {
            Timber.tag(TAG).d("Video mode error - switching back to audio")
            currentVideoSourceMediaId?.let { videoSearchCache.remove(it) }
            _videoModeMessage.value = if (error.message?.contains("inappropriate", ignoreCase = true) == true) {
                "Video is restricted, playing audio instead"
            } else {
                "Video failed, playing audio instead"
            }
            scope.launch {
                switchToAudioMode()
            }
            return
        }
        
        reportException(error)

        // Check if this song has failed too many times
        if (mediaId != null && hasExceededRetryLimit(mediaId)) {
            Timber.tag(TAG).w("Song $mediaId has exceeded retry limit, skipping")
            markSongAsFailed(mediaId)
            handleFinalFailure()
            return
        }

        // Handle specific error types with strict strategies.
        // Audio renderer errors are checked first and deliberately skip the cache clear below:
        // a corrupt AudioTrack is a local renderer fault, so re-preparing the same position
        // fixes it. Dropping the cached URL and re-resolving just adds latency and a new
        // failure point. Renderer errors must also never reach the skip-on-error path.
        if (isAudioRendererError(error)) {
            Timber.tag(TAG).d("AudioTrack error detected (${error.errorCode}), performing safe recovery")
            handleAudioRendererError(mediaId)
            return
        }

        // Aggressive cache clearing for the remaining (stream-level) playback errors
        if (mediaId != null) {
            performAggressiveCacheClear(mediaId)
        }

        when {
            isStreamDecodingError(error) -> {
                Timber.tag(TAG).d("Stream decoding error detected, skipping to next track")
                skipOnError()
                return
            }
            isRangeNotSatisfiableError(error) -> {
                Timber.tag(TAG).d("Range Not Satisfiable (416) detected, performing strict recovery")
                handleRangeNotSatisfiableError(mediaId)
                return
            }
            isPageReloadError(error) -> {
                Timber.tag(TAG).d("Page reload error detected, performing strict recovery")
                handlePageReloadError(mediaId)
                return
            }
            isRateLimitError(error) -> {
                Timber.tag(TAG).d("Rate limit error detected (${getHttpResponseCode(error)}), performing long backoff")
                handleRateLimitError(mediaId)
                return
            }
            isExpiredUrlError(error) -> {
                Timber.tag(TAG).d("Expired URL (403) detected, refreshing stream URL")
                handleExpiredUrlError(mediaId)
                return
            }

            !isNetworkConnected.value || isNetworkRelatedError(error) -> {
                Timber.tag(TAG).d("Network-related error detected, waiting for connection")
                waitOnNetworkError()
                return
            }
        }
        
        // A cache file that vanished and a remote/cast error both mean the resolved
        // stream is stale rather than the song being broken: re-resolve and carry on.
        if (isFileNotFoundError(error) || isRemotePlaybackError(error)) {
            Timber.tag(TAG).d("Stale stream error (%s), refreshing stream URL", error.errorCode)
            handleExpiredUrlError(mediaId)
            return
        }

        // PARSING CONTAINER MALFORMED usually means the stream URL served non-media
        // bytes (expired/invalid URL, bot-check page) rather than a genuinely corrupt
        // file. Re-resolve the URL once with fresh tokens instead of stopping.
        if (error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED) {
            Timber.tag(TAG).d("Parsing container malformed error detected, refreshing stream URL")
            handleGenericIOError(mediaId)
            return
        }
        
        // For IO_UNSPECIFIED and IO_BAD_HTTP_STATUS, try recovery first
        if (error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
            Timber.tag(TAG).d("IO error detected (${error.errorCode}), attempting recovery")
            handleGenericIOError(mediaId)
            return
        }

        // Final fallback
        if (dataStore.get(AutoSkipNextOnErrorKey, true)) {
            Timber.tag(TAG).d("Auto-skipping to next track due to unrecoverable error")
            skipOnError()
        } else {
            Timber.tag(TAG).d("Stopping playback due to unrecoverable error")
            stopOnError()
        }
    }

    /**
     * Performs aggressive cache clearing for a media item.
     * Clears both player cache and download cache, plus URL cache.
     */
    private fun performAggressiveCacheClear(mediaId: String) {
        Timber.tag(TAG).d("Performing aggressive cache clear for $mediaId")
        
        // Clear URL cache
        songUrlCache.remove(mediaId)
        
        // Clear player cache
        try {
            playerCache.removeResource(mediaId)
            Timber.tag(TAG).d("Cleared player cache for $mediaId")
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to clear player cache for $mediaId")
        }
        
        // Clear decryption caches
        try {
            YTPlayerUtils.forceRefreshForVideo(mediaId)
            Timber.tag(TAG).d("Cleared decryption caches for $mediaId")
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to clear decryption caches for $mediaId")
        }
    }
    
    /**
     * Checks if a song has exceeded the retry limit.
     */
    private fun hasExceededRetryLimit(mediaId: String): Boolean {
        val currentRetries = currentMediaIdRetryCount[mediaId] ?: 0
        return currentRetries >= MAX_RETRY_PER_SONG
    }
    
    /**
     * Increments the retry count for a song.
     */
    private fun incrementRetryCount(mediaId: String) {
        val currentRetries = currentMediaIdRetryCount[mediaId] ?: 0
        currentMediaIdRetryCount[mediaId] = currentRetries + 1
        Timber.tag(TAG).d("Retry count for $mediaId: ${currentRetries + 1}/$MAX_RETRY_PER_SONG")
    }
    
    /**
     * Resets the retry count for a song (called on successful playback).
     */
    private fun resetRetryCount(mediaId: String) {
        currentMediaIdRetryCount.remove(mediaId)
        recentlyFailedSongs.remove(mediaId)
    }
    
    /**
     * Marks a song as failed to prevent further retry attempts.
     */
    private fun markSongAsFailed(mediaId: String) {
        recentlyFailedSongs.add(mediaId)
        currentMediaIdRetryCount.remove(mediaId)
        
        // Schedule cleanup of failed songs list after 5 minutes
        failedSongsClearJob?.cancel()
        failedSongsClearJob = scope.launch {
            delay(5 * 60 * 1000L) // 5 minutes
            recentlyFailedSongs.clear()
            Timber.tag(TAG).d("Cleared recently failed songs list")
        }
    }
    
    /**
     * Handles AudioTrack errors (write failed, init failed) with safe recovery.
     * These errors indicate the audio renderer is corrupted and needs careful reset.
     */
    private fun handleAudioRendererError(mediaId: String?) {
        if (mediaId == null) {
            handleFinalFailure()
            return
        }
        
        incrementRetryCount(mediaId)
        
        retryJob?.cancel()
        retryJob = scope.launch {
            try {
                // Remember whether we were actually playing before we pause. We must not use
                // wasPlayingBeforeAudioFocusLoss here: that flag is only set when audio focus
                // is lost, so on a normal error the recovery would pause and never resume.
                val wasPlayingBeforeError = player.playWhenReady

                // Pause playback immediately to stop the renderer
                player.pause()
                Timber.tag(TAG).d("Paused playback due to AudioTrack error")
                
                // Wait longer for audio renderer to settle before retry
                // This prevents the renderer from continuing to fail in a loop
                delay(RETRY_DELAY_MS * 3) // 3 seconds instead of 1 second
                
                // Check if player is still initialized before attempting recovery
                if (!playerInitialized.value) {
                    Timber.tag(TAG).w("Player no longer initialized, aborting AudioTrack recovery")
                    return@launch
                }
                
                val currentIndex = player.currentMediaItemIndex
                if (currentIndex != C.INDEX_UNSET) {
                    // Seek to current position to force a clean audio renderer reinit
                    val currentPosition = player.currentPosition
                    player.seekTo(currentIndex, currentPosition)
                    player.prepare()
                    
                    Timber.tag(TAG).d("Retrying playback for $mediaId after AudioTrack error")
                    
                    // Resume playback if it wasn't paused by user.
                    // Restore playWhenReady immediately instead of delaying: a delay here is
                    // unreliable because onPlaybackStateChanged(STATE_READY) cancels retryJob,
                    // which would abort the resume and leave the song stuck paused. Setting
                    // playWhenReady before the renderer is ready is safe — ExoPlayer starts
                    // playback on its own once preparation completes.
                    if (wasPlayingBeforeError) {
                        if (hasAudioFocus && playerInitialized.value) {
                            if (castConnectionHandler?.isCasting?.value != true) {
                                player.play()
                            }
                        }
                    }
                } else {
                    Timber.tag(TAG).w("Invalid media item index during AudioTrack recovery")
                    handleFinalFailure()
                }
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Error during AudioTrack error recovery")
                handleFinalFailure()
            }
        }
    }
    
    /**
     * Handles Range Not Satisfiable (416) errors with strict recovery.
     * This error occurs when cached data doesn't match the actual stream size.
     */
    private fun handleRangeNotSatisfiableError(mediaId: String?) {
        if (mediaId == null) {
            handleFinalFailure()
            return
        }
        
        incrementRetryCount(mediaId)
        
        retryJob?.cancel()
        retryJob = scope.launch {
            // Clear all caches aggressively
            performAggressiveCacheClear(mediaId)
            
            // Wait before retry
            delay(RETRY_DELAY_MS)

            // Force re-prepare from position 0 to avoid range issues
            val currentIndex = player.currentMediaItemIndex
            player.seekTo(currentIndex, 0)
            player.prepare()
            
            Timber.tag(TAG).d("Retrying playback for $mediaId after 416 error (from position 0)")
        }
    }
    
    /**
     * Handles "page needs to be reloaded" errors with strict recovery.
     * This requires clearing decryption caches and getting fresh stream URLs.
     */
    private fun handlePageReloadError(mediaId: String?) {
        if (mediaId == null) {
            handleFinalFailure()
            return
        }

        poTokenProvider.invalidatePoTokens(mediaId)
        
        incrementRetryCount(mediaId)
        val retryAttempt = currentMediaIdRetryCount[mediaId] ?: 1
        
        retryJob?.cancel()
        retryJob = scope.launch {
            Timber.tag(TAG).d("Handling page reload error for $mediaId")
            
            // Clear all caches including decryption caches
            performAggressiveCacheClear(mediaId)
            
            // Exponential backoff: 4s, 8s, 16s — page reload errors are often rate-limited
            val delayMs = RETRY_DELAY_MS * (1L shl (retryAttempt + 1))
            delay(delayMs)
            
            // Re-prepare the player
            val currentPosition = player.currentPosition
            val currentIndex = player.currentMediaItemIndex
            player.seekTo(currentIndex, currentPosition)
            player.prepare()
            
            Timber.tag(TAG).d("Retrying playback for $mediaId after page reload error (attempt $retryAttempt, delay ${delayMs}ms)")
        }
    }
    
    /**
     * Handles rate-limit (429/503) errors with a long backoff. Hammering
     * googlevideo/innertube while throttled extends the block, so wait
     * 15s -> 30s -> 60s before one careful retry; after MAX_RETRY_PER_SONG
     * failures the normal skip/stop path takes over.
     */
    private fun handleRateLimitError(mediaId: String?) {
        if (mediaId == null) {
            handleFinalFailure()
            return
        }

        poTokenProvider.invalidatePoTokens(mediaId)
        incrementRetryCount(mediaId)
        val retryAttempt = currentMediaIdRetryCount[mediaId] ?: 1

        songUrlCache.remove(mediaId)

        // 15s, 30s, 60s — generous on purpose.
        val delayMs = minOf(15_000L shl (retryAttempt - 1), 60_000L)

        retryJob?.cancel()
        retryJob = scope.launch {
            delay(delayMs)

            if (!playerInitialized.value) return@launch
            val currentPosition = player.currentPosition
            val currentIndex = player.currentMediaItemIndex
            player.seekTo(currentIndex, currentPosition)
            player.prepare()

            Timber.tag(TAG).d("Retrying playback for $mediaId after rate-limit backoff (attempt $retryAttempt, delay ${delayMs}ms)")
        }
    }

    /**
     * Handles expired URL (403) errors by clearing caches and retrying.
     */
    private fun handleExpiredUrlError(mediaId: String?) {
        if (mediaId == null) {
            handleFinalFailure()
            return
        }

        poTokenProvider.invalidatePoTokens(mediaId)
        
        incrementRetryCount(mediaId)
        val retryAttempt = currentMediaIdRetryCount[mediaId] ?: 1
        
        // Clear the cached URL
        songUrlCache.remove(mediaId)
        Timber.tag(TAG).d("Cleared cached URL for $mediaId")
        
        // Clear decryption caches
        try {
            YTPlayerUtils.forceRefreshForVideo(mediaId)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to clear decryption caches")
        }
        
        // Exponential backoff: 2s, 4s, 8s — YouTube rate-limit windows are 2-5s
        val delayMs = RETRY_DELAY_MS * (1L shl retryAttempt)
        
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(delayMs)
            
            // Seek to current position to force URL re-resolution
            val currentPosition = player.currentPosition
            val currentIndex = player.currentMediaItemIndex
            player.seekTo(currentIndex, currentPosition)
            player.prepare()
            
            Timber.tag(TAG).d("Retrying playback for $mediaId after 403 error (attempt $retryAttempt, delay ${delayMs}ms)")
        }
    }
    
    /**
     * Handles generic IO errors with recovery attempt.
     */
    private fun handleGenericIOError(mediaId: String?) {
        if (mediaId == null) {
            handleFinalFailure()
            return
        }

        // Invalidate any cached PO tokens — very often the cause of IO_UNSPECIFIED
        // and IO_BAD_HTTP_STATUS when using WEB_REMIX / clients that require attestation.
        poTokenProvider.invalidatePoTokens(mediaId)
        
        incrementRetryCount(mediaId)
        val retryAttempt = currentMediaIdRetryCount[mediaId] ?: 1
        
        // Exponential backoff: 2s, 4s, 8s — YouTube rate-limit windows are 2-5s
        val delayMs = RETRY_DELAY_MS * (1L shl retryAttempt)
        
        retryJob?.cancel()
        retryJob = scope.launch {
            performAggressiveCacheClear(mediaId)
            delay(delayMs)

            val currentPosition = player.currentPosition
            val currentIndex = player.currentMediaItemIndex
            player.seekTo(currentIndex, currentPosition)
            player.prepare()
            
            Timber.tag(TAG).d("Retrying playback for $mediaId after generic IO error (attempt $retryAttempt, delay ${delayMs}ms)")
        }
    }

    /**
     * Handles final failure when all recovery attempts have been exhausted.
     */
    private fun handleFinalFailure() {
        if (dataStore.get(AutoSkipNextOnErrorKey, true)) {
            Timber.tag(TAG).d("All recovery attempts exhausted, auto-skipping to next track")
            skipOnError()
        } else {
            Timber.tag(TAG).d("All recovery attempts exhausted, stopping playback")
            stopOnError()
        }
    }

    override fun onDeviceVolumeChanged(volume: Int, muted: Boolean) {
        super.onDeviceVolumeChanged(volume, muted)
        val pauseOnMute = dataStore.get(PauseOnMute, false)

        if ((volume == 0 || muted) && pauseOnMute) {
            if (player.isPlaying) {
                wasPlayingBeforeVolumeMute = true
                isPausedByVolumeMute = true
                player.pause()
            }
        } else if (volume > 0 && !muted && pauseOnMute) {
            if (wasPlayingBeforeVolumeMute && !player.isPlaying && castConnectionHandler?.isCasting?.value != true) {
                wasPlayingBeforeVolumeMute = false
                isPausedByVolumeMute = false
                player.play()
            }
        }
    }

    private fun createCacheDataSource(): CacheDataSource.Factory {
        // On TV (Leanback) we behave like Spotify TV – never write to the
        // player cache. Combined with the bounded provider in AppModule this
        // gives a true streaming-only experience with zero disk accumulation
        // beyond the small in-flight buffer required for ExoPlayer chunking.
        val isTv = packageManager.hasSystemFeature(
            android.content.pm.PackageManager.FEATURE_LEANBACK
        )
        val playerCacheBuilder = CacheDataSource
            .Factory()
            .setCache(playerCache)
            .setUpstreamDataSourceFactory(
                DefaultDataSource.Factory(
                    this,
                    OkHttpDataSource.Factory(
                        OkHttpClient
                            .Builder()
                            .proxy(YouTube.proxy)
                            .proxyAuthenticator { _, response ->
                                YouTube.proxyAuth?.let { auth ->
                                    response.request.newBuilder()
                                        .header("Proxy-Authorization", auth)
                                        .build()
                                } ?: response.request
                            }
                            .build(),
                    ),
                ),
            )
        if (isTv) {
            playerCacheBuilder.setCacheWriteDataSinkFactory(null)
        }
        return CacheDataSource
            .Factory()
            .setCache(downloadCache)
            .setUpstreamDataSourceFactory(playerCacheBuilder)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(FLAG_IGNORE_CACHE_ON_ERROR)
    }

    // Flag to prevent queue saving during silence skip operations
    private var isSilenceSkipping = false

    private fun handleLongSilenceDetected() {
        if (!instantSilenceSkipEnabled.value) return
        if (silenceSkipJob?.isActive == true) return

        silenceSkipJob = scope.launch {
            // Debounce so short fades or transitions do not trigger a jump.
            delay(200)
            performInstantSilenceSkip()
        }
    }

    private suspend fun performInstantSilenceSkip() {
        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: return
        if (duration <= INSTANT_SILENCE_SKIP_STEP_MS) return

        isSilenceSkipping = true
        try {
            var hops = 0
            val silenceProcessor = playerSilenceProcessors[player] ?: return
            while (coroutineContext.isActive && instantSilenceSkipEnabled.value && silenceProcessor.isCurrentlySilent()) {
                val current = player.currentPosition
                val target = (current + INSTANT_SILENCE_SKIP_STEP_MS).coerceAtMost(duration - 500)

                if (target <= current) break

                // Reset silence tracking before seeking to prevent immediate re-trigger
                silenceProcessor.resetTracking()
                try {
                    // seekTo can throw if the timeline changed concurrently (video-mode
                    // source replacement or auto-advance). Swallow it so a race on the
                    // next song's start never kills the app.
                    player.seekTo(target)
                } catch (e: Exception) {
                    Timber.e(e, "performInstantSilenceSkip: seekTo failed")
                    break
                }
                hops++

                if (hops >= 80 || target >= duration - 500) break

                delay(INSTANT_SILENCE_SKIP_SETTLE_MS)
            }
            if (hops > 0) {
                Timber.tag(TAG).d("Silence skip: jumped $hops times")
            }
        } finally {
            isSilenceSkipping = false
        }
    }

    private fun createDataSourceFactory(): DataSource.Factory {
        return ResolvingDataSource.Factory(createCacheDataSource()) { dataSpec ->
            val mediaId = (dataSpec.key ?: error("No media id")).removeSuffix("_video")

            // If the URI is already a resolved HTTP URL (video mode), pass through
            val uri = dataSpec.uri.toString()
            if (uri.startsWith("https://") && (uri.contains("googlevideo.com") || uri.contains("youtube.com/videoplayback"))) {
                return@Factory dataSpec
            }

            if (downloadCache.isCached(
                    mediaId,
                    dataSpec.position,
                    if (dataSpec.length >= 0) dataSpec.length else 1
                ) ||
                playerCache.isCached(mediaId, dataSpec.position, CHUNK_LENGTH)
            ) {
                scope.launch(Dispatchers.IO) { recoverSong(mediaId) }
                return@Factory dataSpec
            }

            songUrlCache[mediaId]?.takeIf { it.expiresAtMs > System.currentTimeMillis() }?.let { entry ->
                scope.launch(Dispatchers.IO) { recoverSong(mediaId) }
                return@Factory dataSpec
                    .withUri(entry.url.toUri())
                    .withRequestHeaders(entry.headers)
            }

            val playbackData = runBlocking(Dispatchers.IO) {
                YTPlayerUtils.playerResponseForPlayback(
                    mediaId,
                    audioQuality = audioQuality,
                    connectivityManager = connectivityManager,
                    poTokenProvider = poTokenProvider,
                )
            }.getOrElse { throwable ->
                when (throwable) {
                    is PlaybackException -> throw throwable

                    is java.net.ConnectException, is java.net.UnknownHostException -> {
                        throw PlaybackException(
                            getString(R.string.error_no_internet),
                            throwable,
                            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
                        )
                    }

                    is java.net.SocketTimeoutException -> {
                        throw PlaybackException(
                            getString(R.string.error_timeout),
                            throwable,
                            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                        )
                    }

                    else -> throw PlaybackException(
                        getString(R.string.error_unknown),
                        throwable,
                        PlaybackException.ERROR_CODE_REMOTE_ERROR
                    )
                }
            }

            val nonNullPlayback = requireNotNull(playbackData) {
                getString(R.string.error_unknown)
            }
            val streamUrl = nonNullPlayback.streamUrl
            val streamUri = streamUrl.toUri()
            val urlExpiresAt = streamUri.getQueryParameter("expire")
                ?.toLongOrNull()
                ?.times(1000L)
            val responseExpiresAt = System.currentTimeMillis() + (nonNullPlayback.streamExpiresInSeconds * 1000L)
            val expiresAt = minOf(urlExpiresAt ?: Long.MAX_VALUE, responseExpiresAt) - 5 * 60_000L
            songUrlCache[mediaId] = StreamUrlEntry(
                url = streamUrl,
                expiresAtMs = expiresAt,
                headers = nonNullPlayback.streamHeaders,
            )

            scope.launch(Dispatchers.IO) {
                val format = nonNullPlayback.format
                val loudnessDb = nonNullPlayback.audioConfig?.loudnessDb
                val perceptualLoudnessDb = nonNullPlayback.audioConfig?.perceptualLoudnessDb
                (loudnessDb ?: perceptualLoudnessDb)?.let { loudnessCache[mediaId] = it }

                Timber.tag(TAG).d("Storing format for $mediaId with loudnessDb: $loudnessDb, perceptualLoudnessDb: $perceptualLoudnessDb")
                if (loudnessDb == null && perceptualLoudnessDb == null) {
                    Timber.tag(TAG).w("No loudness data available from YouTube for video: $mediaId")
                }

                database.query {
                    upsert(
                        FormatEntity(
                            id = mediaId,
                            itag = format.itag,
                            mimeType = format.mimeType.substringBefore(";"),
                            codecs = format.mimeType.substringAfter("codecs=", "").removeSurrounding("\""),
                            bitrate = format.bitrate,
                            sampleRate = format.audioSampleRate,
                            contentLength = format.contentLength ?: 0L,
                            loudnessDb = loudnessDb,
                            perceptualLoudnessDb = perceptualLoudnessDb,
                            playbackUrl = nonNullPlayback.playbackTracking?.videostatsPlaybackUrl?.baseUrl
                        )
                    )
                }
                recoverSong(mediaId, nonNullPlayback)
            }

            // Subrange the resolved spec to the requested position. The old code
            // subranged at dataSpec.uriPositionOffset (always 0), so every chunked
            // re-open re-requested bytes [0, CHUNK_LENGTH) regardless of where
            // ExoPlayer actually was — the container parser then got duplicated/
            // misplaced bytes and died with PARSING CONTAINER MALFORMED (3001),
            // or the server rejected the odd request with an IO error (2000).
            val chunkLength = if (dataSpec.length == C.LENGTH_UNSET.toLong()) {
                CHUNK_LENGTH
            } else {
                minOf(CHUNK_LENGTH, dataSpec.length - dataSpec.position)
            }
            return@Factory dataSpec
                .withUri(streamUri)
                .withRequestHeaders(nonNullPlayback.streamHeaders)
                .subrange(dataSpec.position, chunkLength)
        }
    }

    private fun createMediaSourceFactory() =
        DefaultMediaSourceFactory(
            createDataSourceFactory(),
            ExtractorsFactory {
                arrayOf(MatroskaExtractor(), FragmentedMp4Extractor(), Mp4Extractor())
            },
        )

    private fun createRenderersFactory(
        eqProcessor: CustomEqualizerAudioProcessor,
        vocalSuppressionProcessor: VocalSuppressionAudioProcessor,
        dynamicRangeCompressionProcessor: DynamicRangeCompressionAudioProcessor,
        silenceProcessor: SilenceDetectorAudioProcessor,
        normalizationProcessor: NormalizationGainAudioProcessor,
    ) =
        object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ) = DefaultAudioSink
                .Builder(this@MusicService)
                .setAudioCapabilities(AudioCapabilities.getCapabilities(context))
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessorChain(
                    DefaultAudioSink.DefaultAudioProcessorChain(
                        // Normalization first, so EQ / compression see the leveled signal.
                        normalizationProcessor,
                        // 2. Inject processor into audio pipeline
                        eqProcessor,
                        vocalSuppressionProcessor,
                        dynamicRangeCompressionProcessor,
                        silenceProcessor,
                        SilenceSkippingAudioProcessor(2_000_000, 20_000, 256),
                        SonicAudioProcessor(),
                    ),
                ).build()

            /**
             * Override to disable Media3's [LoudnessCodecController] integration
             * (Android 15+). Passing `null` to the 8-arg [MediaCodecAudioRenderer]
             * constructor avoids the "Loudness controller does not contain
             * android.media.MediaCodec@..." FAILED RUNTIME CHECK (1004) crash that
             * happens during fast seeks / track switches on some devices.
             *
             * Extension renderers (Opus / FLAC / FFmpeg) are intentionally not
             * re-added because AuraMusic uses the default
             * `EXTENSION_RENDERER_MODE_OFF`, so the super implementation would
             * not have added any either.
             */
            override fun buildAudioRenderers(
                context: Context,
                extensionRendererMode: Int,
                mediaCodecSelector: MediaCodecSelector,
                enableDecoderFallback: Boolean,
                audioSink: AudioSink,
                eventHandler: android.os.Handler,
                eventListener: AudioRendererEventListener,
                out: ArrayList<Renderer>,
            ) {
                out.add(
                    MediaCodecAudioRenderer(
                        context,
                        codecAdapterFactory,
                        mediaCodecSelector,
                        enableDecoderFallback,
                        eventHandler,
                        eventListener,
                        audioSink,
                        /* loudnessCodecController = */ null,
                    )
                )
            }
        }.apply {
            // This player renders video too: a hardware codec that fails to configure must
            // degrade to the platform software codec instead of ending the playback.
            setEnableDecoderFallback(true)
        }

    override fun onPlaybackStatsReady(
        eventTime: AnalyticsListener.EventTime,
        playbackStats: PlaybackStats,
    ) {
        val mediaItem = eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window()).mediaItem
        val historyDurationMs = dataStore[HistoryDuration]?.times(1000f) ?: 30000f

        if (playbackStats.totalPlayTimeMs >= historyDurationMs &&
            !dataStore.get(PauseListenHistoryKey, false)
        ) {
            database.query {
                incrementTotalPlayTime(mediaItem.mediaId, playbackStats.totalPlayTimeMs)
                try {
                    insert(
                        Event(
                            songId = mediaItem.mediaId,
                            timestamp = LocalDateTime.now(),
                            playTime = playbackStats.totalPlayTimeMs,
                        ),
                    )
                } catch (_: SQLException) {
                }
            }
        }

        if (playbackStats.totalPlayTimeMs >= historyDurationMs) {
            CoroutineScope(Dispatchers.IO).launch {
                val playbackUrl = database.format(mediaItem.mediaId).first()?.playbackUrl
                    ?: YTPlayerUtils.playerResponseForMetadata(mediaItem.mediaId, null)
                        .getOrNull()?.playbackTracking?.videostatsPlaybackUrl?.baseUrl
                playbackUrl?.let {
                    YouTube.registerPlayback(null, playbackUrl)
                        .onFailure {
                            reportException(it)
                        }
                }
            }
        }
    }

    /**
     * Everything the three persistence files need, read on the caller's thread.
     *
     * ExoPlayer only allows its methods on the player's own thread, so the read has to happen
     * here. The expensive half - serialising the objects and writing them out - is left to
     * [writePersistSnapshot], which never runs on the main thread.
     */
    private fun buildPersistSnapshot(): PersistSnapshot? {
        if (player.mediaItemCount == 0) {
            Timber.tag(TAG).d("Skipping queue save - no media items")
            return null
        }

        return PersistSnapshot(
            queue = currentQueue.toPersistQueue(
                title = queueTitle,
                items = player.mediaItems.mapNotNull { it.metadata },
                mediaItemIndex = player.currentMediaItemIndex,
                position = player.currentPosition,
            ),
            automix = PersistQueue(
                title = "automix",
                items = automixItems.value.mapNotNull { it.metadata },
                mediaItemIndex = 0,
                position = 0,
            ),
            playerState = PersistPlayerState(
                playWhenReady = player.playWhenReady,
                repeatMode = player.repeatMode,
                shuffleModeEnabled = player.shuffleModeEnabled,
                volume = player.volume,
                currentPosition = player.currentPosition,
                currentMediaItemIndex = player.currentMediaItemIndex,
                playbackState = player.playbackState,
            ),
        )
    }

    /**
     * Serialises and writes the three persistence files. Never call this on the main thread.
     *
     * Each file is written under a temporary name and renamed into place, so a write cut short
     * by a kill leaves the previous file intact instead of a truncated one that the next launch
     * would have to throw away.
     */
    private fun writePersistSnapshot(snapshot: PersistSnapshot) {
        writePersistFile(PERSISTENT_QUEUE_FILE, snapshot.queue, "queue")
        writePersistFile(PERSISTENT_AUTOMIX_FILE, snapshot.automix, "automix")
        writePersistFile(PERSISTENT_PLAYER_STATE_FILE, snapshot.playerState, "player state")
    }

    private inline fun <reified T> writePersistFile(name: String, value: T, label: String) {
        val staging = filesDir.resolve("$name.tmp")
        runCatching {
            staging.outputStream().use { fos ->
                ObjectOutputStream(fos).use { oos -> oos.writeObject(value) }
            }
            if (!staging.renameTo(filesDir.resolve(name))) {
                error("Unable to move $name into place")
            }
        }.onFailure {
            staging.delete()
            Timber.tag(TAG).e(it, "Failed to save $label")
            reportException(it)
        }
    }

    /**
     * Persists the queue without ever blocking the caller.
     *
     * This used to serialise the whole queue and write three files inline, and it is called from
     * ExoPlayer listener callbacks - so every playback state transition, including the ones that
     * fire while a video hands audio back to music, ran file I/O on the main thread. The state is
     * still read here (the player insists on it) but the writes now happen on [Dispatchers.IO],
     * one at a time, newest save winning.
     */
    private fun saveQueueToDisk() {
        if (!queuePersistenceEnabled) return
        // While a guest video owns the player the queue on it is not the music queue;
        // persisting now would overwrite the snapshot taken before the takeover.
        if (guestVideoActive.value) return
        val snapshot = buildPersistSnapshot() ?: return
        val generation = persistGeneration.incrementAndGet()
        scope.launch(Dispatchers.IO) {
            persistMutex.withLock {
                // A newer save has already landed. Writing this one would move the persisted
                // playhead backwards.
                if (generation <= persistWrittenGeneration) return@withLock
                writePersistSnapshot(snapshot)
                persistWrittenGeneration = generation
            }
        }
    }

    /**
     * Same as [saveQueueToDisk] but does not return until the bytes are on disk. Service teardown
     * uses this: the scope is cancelled moments later, which would strand a queued write.
     */
    private fun saveQueueToDiskNow() {
        if (!queuePersistenceEnabled) return
        val snapshot = buildPersistSnapshot() ?: return
        val generation = persistGeneration.incrementAndGet()
        runBlocking {
            persistMutex.withLock {
                if (generation <= persistWrittenGeneration) return@withLock
                writePersistSnapshot(snapshot)
                persistWrittenGeneration = generation
            }
        }
    }

    private class PersistSnapshot(
        val queue: PersistQueue,
        val automix: PersistQueue,
        val playerState: PersistPlayerState,
    )

    override fun onDestroy() {
        isRunning = false

        try {
            unregisterReceiver(screenStateReceiver)
        } catch (e: Exception) {
            // Ignore
        }
        castConnectionHandler?.release()
        if (queuePersistenceEnabled) {
            saveQueueToDiskNow()
        }
        if (DiscordRpcManager.isReady()) {
            DiscordRpcManager.disconnect()
        }
        DiscordRpcManager.destroy()
        connectivityObserver.unregister()
        abandonAudioFocus()
        playerInitialized.value = false
        _playerFlow.value = null
        automixTriggerJob?.cancel()
        automixTriggerMessage?.cancel()
        automixTriggerMessage = null
        automixWarmupJob?.cancel()
        automixDeadlineJob?.cancel()
        automixJob?.cancel()
        retryJob?.cancel()
        videoSwitchJob?.cancel()
        widgetUpdateJob?.cancel()
        discordUpdateJob?.cancel()
        scope.cancel()
        mediaSession.release()
        listOfNotNull(secondaryPlayer, outgoingPlayer, player).distinct().forEach { playerToRelease ->
            playerToRelease.removeListener(this)
            playerToRelease.removeListener(sleepTimer)
            playerSilenceProcessors.remove(playerToRelease)
            playerToRelease.stop()
            playerToRelease.release()
        }
        secondaryPlayer = null
        outgoingPlayer = null
        isAutomixing = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = super.onBind(intent) ?: binder

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || !player.isPlaying) {
            player.pause()
            if (isVideoMode) {
                player.stop()
            }
            // Swiping the app away while nothing is actually playing used to leave the
            // idle service (and its notification) alive, draining battery with no audio
            // to show for it. The queue is persisted first so reopening the app restores
            // the session exactly as it was; only an active playback keeps running,
            // since background listening is the whole point of a music player.
            if (queuePersistenceEnabled) {
                saveQueueToDiskNow()
            }
            stopForeground(android.app.Service.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = mediaSession

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        // The video player is in charge of the notification shade: drop every media3
        // notification update so the music notification (and its stale "previous
        // song" content) can never resurrect behind or over the video's notification.
        if (videoTakeoverActive) return
        try {
            super.onUpdateNotification(session, startInForegroundRequired)
        } catch (e: ForegroundServiceStartNotAllowedException) {
            handleForegroundServiceStartNotAllowed(e)
        } catch (e: IllegalStateException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e.javaClass.name == ForegroundServiceStartNotAllowedException::class.java.name
            ) {
                handleForegroundServiceStartNotAllowed(e)
            } else {
                throw e
            }
        } catch (e: SecurityException) {
            Timber.tag(TAG).w(e, "onUpdateNotification: suppressed SecurityException from FGS path")
        }
    }

    private fun handleForegroundServiceStartNotAllowed(error: Throwable?) {
        Timber.tag(TAG).w(error, "Foreground service start denied during notification update")
        promoteToForegroundWithLatestNotification()
    }

    private fun promoteToForegroundWithLatestNotification() {
        // Prefer the live media card; fall back to the last card we actually rendered
        // rather than straight to the text-only bootstrap notification, which has no
        // transport controls at all. Only a service that never built a media
        // notification uses the bootstrap card.
        val rendered: Notification? = latestMediaNotification ?: previousMediaNotification
        val bootstrap: Notification? =
            if (this::foregroundNotification.isInitialized) foregroundNotification else null
        val notification = rendered ?: bootstrap
        if (notification == null) {
            Timber.tag(TAG).w("promoteToForeground: no notification has been built yet")
            return
        }
        startForegroundSafely(notification)
    }

    /**
     * The in-app video player has started, so the music miniplayer must leave the
     * notification shade. The service stays bound to the app (queued music is kept),
     * but playback is paused and the media notification is removed so the video's
     * notification is the only media notification shown.
     */
    private fun pauseForVideoTakeover() {
        videoTakeoverActive = true
        try {
            if (player.isPlaying || player.playWhenReady) {
                player.pause()
            }
            // Fall through to IDLE so Media3 stops treating the service as an ongoing
            // media session and stops re-posting the notification.
            if (player.mediaItemCount > 0) {
                player.stop()
            }
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "pauseForVideoTakeover: pause failed")
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(android.app.Service.STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "pauseForVideoTakeover: stopForeground failed")
        }
        try {
            getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "pauseForVideoTakeover: cancel notification failed")
        }
    }

    /**
     * The video miniplayer was dismissed: the music service may resume posting its
     * media notification again, and does so lazily on the next state change.
     */
    private fun clearVideoTakeover() {
        videoTakeoverActive = false
        latestMediaNotification = null
        try {
            // Force media3 to re-render the music notification from the current
            // playback state/metadata right away, instead of letting the user keep
            // seeing the stale pre-takeover card until the next state change.
            if (::mediaSession.isInitialized) onUpdateNotification(mediaSession, true)
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "clearVideoTakeover: refresh music notification failed")
        }
    }

    private fun startForegroundSafely(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: ForegroundServiceStartNotAllowedException) {
            Timber.tag(TAG).w(e, "startForeground: FGS start not allowed")
            false
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "startForeground: failed")
            false
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Never re-post the music notification while the video player owns the shade
        // (a bare start intent can otherwise resurrect it on widget/broadcast events).
        if (!videoTakeoverActive || intent?.action == ACTION_PAUSE_FOR_VIDEO) {
            promoteToForegroundWithLatestNotification()
        }

        when (intent?.action) {
            ACTION_PLAY_ALARM -> {
                handleAlarmPlay()
            }
            ACTION_PAUSE_FOR_VIDEO -> {
                pauseForVideoTakeover()
            }
            ACTION_RESUME_FROM_VIDEO -> {
                clearVideoTakeover()
            }
            MusicWidgetReceiver.ACTION_PLAY_PAUSE -> {
                if (player.isPlaying) player.pause() else player.play()
                updateWidgetUI(player.isPlaying)
            }
            MusicWidgetReceiver.ACTION_LIKE -> {
                if (guestVideoActive.value) VideoPlaybackManager.toggleLike() else toggleLike()
            }
            MusicWidgetReceiver.ACTION_NEXT -> {
                player.seekToNext()
                updateWidgetUI(player.isPlaying)
            }
            MusicWidgetReceiver.ACTION_PREVIOUS -> {
                player.seekToPrevious()
                updateWidgetUI(player.isPlaying)
            }
            MusicWidgetReceiver.ACTION_UPDATE_WIDGET -> {
                updateWidgetUI(player.isPlaying)
            }
            // Compact Square Widget
            CompactSquareWidgetReceiver.ACTION_COMPACT_SQUARE_UPDATE -> {
                updateWidgetUI(player.isPlaying)
            }
            CompactSquareWidgetReceiver.ACTION_COMPACT_SQUARE_PLAY_PAUSE -> {
                if (player.isPlaying) player.pause() else player.play()
                updateWidgetUI(player.isPlaying)
            }
            CompactSquareWidgetReceiver.ACTION_COMPACT_SQUARE_PREVIOUS -> {
                player.seekToPrevious()
                updateWidgetUI(player.isPlaying)
            }
            CompactSquareWidgetReceiver.ACTION_COMPACT_SQUARE_NEXT -> {
                player.seekToNext()
                updateWidgetUI(player.isPlaying)
            }
            // Compact Wide Widget
            CompactWideWidgetReceiver.ACTION_COMPACT_WIDE_UPDATE -> {
                updateWidgetUI(player.isPlaying)
            }
            CompactWideWidgetReceiver.ACTION_COMPACT_WIDE_PLAY_PAUSE -> {
                if (player.isPlaying) player.pause() else player.play()
                updateWidgetUI(player.isPlaying)
            }
            CompactWideWidgetReceiver.ACTION_COMPACT_WIDE_LIKE -> {
                if (guestVideoActive.value) VideoPlaybackManager.toggleLike() else toggleLike()
            }
            }

        return super.onStartCommand(intent, flags, startId)
    }

    /**
     * Updates all app widgets with current playback state.
     *
     * Serialized through [widgetUpdateMutex] so concurrent invocations (the
     * periodic 200ms loop, song changes and widget button actions) never run
     * `updateWidgets` in parallel. Without this, out-of-order album-art loads
     * could leave the widget showing a previous song's title/artwork.
     */
    private fun updateWidgetUI(isPlaying: Boolean) {
        scope.launch {
            widgetUpdateMutex.withLock {
                try {
                    if (guestVideoActive.value) {
                        // A guest video owns the player: show it instead of the (absent)
                        // song, with the same progress/like controls music uses.
                        val session = VideoPlaybackManager.uiState.value.session
                        widgetManager.updateWidgets(
                            title = session?.title ?: getString(R.string.no_song_playing),
                            artist = session?.channelName?.takeIf { it.isNotBlank() }
                                ?: getString(R.string.tap_to_open),
                            artworkUri = session?.channelThumbnail,
                            isPlaying = isPlaying,
                            isLiked = VideoPlaybackManager.uiState.value.isLiked,
                            duration = if (player.duration != C.TIME_UNSET) player.duration else 0,
                            currentPosition = player.currentPosition,
                        )
                        return@withLock
                    }
                    val songData = currentSong.value
                    val song = songData?.song
                    val songTitle = song?.title ?: getString(R.string.no_song_playing)
                    val artistName = songData?.artists?.joinToString(", ") { it.name } ?: getString(R.string.tap_to_open)
                    val isLiked = songData?.song?.liked == true

                    widgetManager.updateWidgets(
                        title = songTitle,
                        artist = artistName,
                        artworkUri = song?.thumbnailUrl,
                        isPlaying = isPlaying,
                        isLiked = isLiked,
                        duration = if (player.duration != C.TIME_UNSET) player.duration else 0,
                        currentPosition = player.currentPosition
                    )
                } catch (e: Exception) {
                    // Widget not added to home screen or other error
                }
            }
        }
    }

    private val widgetUpdateMutex = Mutex()

    private var widgetUpdateJob: Job? = null

    private fun startWidgetUpdates() {
        widgetUpdateJob?.cancel()
        widgetUpdateJob = scope.launch {
            while (isActive) {
                if (player.isPlaying) {
                    updateWidgetUI(true)
                }
                delay(200)
            }
        }
    }

    private fun stopWidgetUpdates() {
        widgetUpdateJob?.cancel()
        widgetUpdateJob = null
    }

    private fun shareSong() {
        val songData = currentSong.value
        val songId = songData?.song?.id ?: return
        
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=$songId")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(Intent.createChooser(shareIntent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    /**
     * Get the stream URL for a given media ID.
     * This is used for Google Cast to send the audio URL to Chromecast.
     */
    suspend fun getStreamUrl(mediaId: String): String? {
        return withContext(Dispatchers.IO) {
            try {
                val playbackData = YTPlayerUtils.playerResponseForPlayback(
                    videoId = mediaId,
                    audioQuality = audioQuality,
                    connectivityManager = connectivityManager,
                    poTokenProvider = poTokenProvider,
                ).getOrNull()
                playbackData?.streamUrl
            } catch (e: Exception) {
                timber.log.Timber.e(e, "Failed to get stream URL for Cast")
                null
            }
        }
    }

    private var isVideoMode = false
    private var currentVideoUrl: String? = null
    private var currentVideoSourceMediaId: String? = null
    private var originalAudioMediaItem: MediaItem? = null
    private var videoSwitchJob: Job? = null
    // The item a video switch is in flight for. TvApp and TvPlayer both ask for video mode on
    // a new song; the second ask used to restart the switch (cancelling the stream lookup
    // that was already under way and pausing the player again), turning a few seconds of
    // silence into ten.
    private var videoSwitchMediaId: String? = null
    private var isInjectingVideoSource = false
    val isInjectingVideoSourcePublic: Boolean get() = isInjectingVideoSource
    // TV builds hold playback until the video's first frame is rendered so the
    // next song's audio never starts before its video is visible. Cleared by the
    // first-frame callback, its 8s safety timeout, or resetVideoMode().
    private var videoFirstFrameListener: AnalyticsListener? = null

    private val isTvDevice: Boolean by lazy {
        packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
    }
    // Tracks the last mediaId reported by onMediaItemTransition. Used to detect a
    // REAL song change: replacing the current item with its video version (or the
    // merged source swap) fires a transition with the SAME mediaId, which must not
    // be treated as a new song (that caused an infinite video re-fetch loop).
    private var lastTransitionMediaId: String? = null
    private val _videoModeEnabled = MutableStateFlow(false)
    val videoModeEnabled: StateFlow<Boolean> = _videoModeEnabled.asStateFlow()
    private val _isVideoSwitching = MutableStateFlow(false)
    val isVideoSwitching: StateFlow<Boolean> = _isVideoSwitching.asStateFlow()
    private val _videoFetchError = MutableStateFlow<String?>(null)
    val videoFetchError: StateFlow<String?> = _videoFetchError.asStateFlow()
    private val _videoModeMessage = MutableStateFlow<String?>(null)
    val videoModeMessage: StateFlow<String?> = _videoModeMessage.asStateFlow()
    private val _isVideoAvailable = MutableStateFlow(false)
    val isVideoAvailable: StateFlow<Boolean> = _isVideoAvailable.asStateFlow()
    private val _currentVideoId = MutableStateFlow<String?>(null)
    val currentVideoId: StateFlow<String?> = _currentVideoId.asStateFlow()
    // Cache for resolved video search results to avoid re-fetching
    private val videoSearchCache = java.util.concurrent.ConcurrentHashMap<String, com.auramusic.auravideo.AuraVideo.VideoSearchResult>()
    // Cache for video captions to avoid re-fetching on player collapse/expand
    val captionCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * The video whose subtitles were last asked for, so a reply that arrives after
     * the listener has moved on can be dropped instead of being handed to the wrong
     * video.
     */
    private var subtitleLoadVideoId: String? = null
    val captionAttemptedIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val _availableSubtitles = MutableStateFlow<List<com.auramusic.app.subtitles.SubtitleInfo>>(emptyList())
    val availableSubtitles: StateFlow<List<com.auramusic.app.subtitles.SubtitleInfo>> = _availableSubtitles.asStateFlow()
    private val _selectedSubtitleIndex = MutableStateFlow(-1)
    val selectedSubtitleIndex: StateFlow<Int> = _selectedSubtitleIndex.asStateFlow()

    private val _currentPositionFlow = MutableStateFlow(0L)
    val currentPositionFlow: StateFlow<Long> = _currentPositionFlow.asStateFlow()


    private fun currentPlaybackDurationMs(): Long = if (player.duration > 0) player.duration else 0L

    private fun currentSponsorBlockVideoId(): String? {
        if (_isVideoSwitching.value) return null
        currentVideoId.value?.let { return it }
        if (isVideoMode) return null
        return player.currentMediaItem?.mediaId
    }



    fun selectSubtitle(index: Int) {
        _selectedSubtitleIndex.value = index
        applySubtitleSelection(index)
    }

    /**
     * Turns text tracks off on the player, without rebuilding anything.
     *
     * Choosing between several tracks leans on the default each track was attached
     * with, which is the same thing the phone does; what this adds is that "Off"
     * actually turns them off rather than only recording the choice.
     */
    private fun applySubtitleSelection(index: Int) {
        runCatching {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, index < 0)
                .build()
        }
    }

    /**
     * Fetches a video's subtitle tracks, offers them, and returns them so the video
     * can be built with them already attached.
     *
     * Shared by the switch to video mode and by a video played as a video from the
     * start. The latter never passes through the switch, and without this the player
     * offered no subtitles at all for exactly the videos it shows as videos - there
     * was no button, because there was never a list behind it.
     *
     * The tracks come back rather than being applied afterwards on purpose. A video's
     * item was rebuilt once they arrived, which meant a replace and a prepare in the
     * middle of the video starting: it arrived and then sat there, loaded, silent and
     * not moving. Built in from the start there is nothing to undo.
     */
    suspend fun loadSubtitlesFor(videoId: String): List<MediaItem.SubtitleConfiguration> {
        if (videoId.isBlank()) return emptyList()
        subtitleLoadVideoId = videoId
        return try {
            if (!dataStore.get(com.auramusic.app.constants.SubtitlesEnabledKey, true)) return emptyList()
            val captionResult = withContext(Dispatchers.IO) {
                YouTube.getCaptionTracksWithDuration(videoId).getOrNull()
            }
            // The video may have moved on while its tracks were being fetched.
            if (subtitleLoadVideoId != videoId) return emptyList()
            val tracks = captionResult?.first.orEmpty()
            val durationMs = captionResult?.second
            if (tracks.isEmpty()) {
                _availableSubtitles.value = emptyList()
                _selectedSubtitleIndex.value = -1
                return emptyList()
            }
            val infos = mutableListOf<SubtitleInfo>()
            val configs = mutableListOf<MediaItem.SubtitleConfiguration>()
            for (track in tracks) {
                try {
                    val text = withContext(Dispatchers.IO) {
                        YouTube.fetchSubtitleFromCaptionTrack(track.baseUrl).getOrNull()
                    }
                    if (text.isNullOrBlank()) continue
                    val vttText = YouTube.convertTimedTextToVttWithDuration(text, durationMs)
                    val file = withContext(Dispatchers.IO) {
                        File(cacheDir, "subtitle_${track.vssId}.vtt").apply { writeText(vttText) }
                    }
                    if (subtitleLoadVideoId != videoId) return emptyList()
                    configs.add(
                        MediaItem.SubtitleConfiguration.Builder(android.net.Uri.fromFile(file))
                            .setMimeType(MimeTypes.TEXT_VTT)
                            .setLanguage(track.languageCode)
                            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                            .build(),
                    )
                    infos.add(
                        SubtitleInfo(
                            url = track.baseUrl,
                            format = "vtt",
                            language = java.util.Locale(track.languageCode).displayLanguage,
                            languageCode = track.languageCode,
                            isAutoGenerated = track.kind == "asr",
                            cachedContent = vttText,
                            cachedFilePath = file.absolutePath,
                        ),
                    )
                } catch (e: Exception) {
                    Timber.e(e, "loadSubtitlesFor: failed to fetch one subtitle track")
                }
            }
            _availableSubtitles.value = infos.toList()
            if (infos.isNotEmpty()) {
                val preferred = dataStore.get(com.auramusic.app.constants.SubtitleLanguageKey, "en")
                val index = infos.indexOfFirst { it.languageCode == preferred }
                selectSubtitle(if (index >= 0) index else 0)
            }
            configs
        } catch (e: Exception) {
            Timber.e(e, "loadSubtitlesFor: error fetching caption tracks")
            emptyList()
        }
    }

    private fun resetVideoMode() {
        videoSwitchJob?.cancel()
        videoFirstFrameListener?.let { matchingListener ->
            runCatching { player.removeAnalyticsListener(matchingListener) }
        }
        videoFirstFrameListener = null
        _videoModeEnabled.value = false
        _isVideoSwitching.value = false
        isVideoMode = false
        currentVideoUrl = null
        currentVideoSourceMediaId = null
        _currentVideoId.value = null
        originalAudioMediaItem = null
        _videoFetchError.value = null
        _videoModeMessage.value = null
        _availableSubtitles.value = emptyList()
        _selectedSubtitleIndex.value = -1
    }

    /**
     * Whether anything is showing this player's video on a television right now.
     *
     * A frame is only ever rendered onto a surface, so this is the difference between
     * waiting for the picture and waiting for a picture nobody is displaying. On a
     * television the answer is often no: music plays from the home screen, the video
     * switch pauses playback, and a surface only exists once the player is opened.
     */
    @Volatile
    private var tvPlayerVisible: Boolean = false

    /** Called by the television's player screen while it is on screen. */
    fun setTvPlayerVisible(visible: Boolean) {
        tvPlayerVisible = visible
    }

    /**
     * On TV builds, once a video source has been injected and prepared, we wait
     * for its first frame to be rendered before resuming playback. This prevents
     * the "audio plays / black video" gap when starting the next video song.
     */
    private suspend fun waitForFirstVideoFrameThenResume(wasPlaying: Boolean) {
        // Nothing renders a first frame when nothing is showing one. On a television
        // the player is very often not on screen: it is paused the moment the switch
        // begins, and a surface only exists once someone opens the player. Waiting
        // for a frame that no surface can produce meant waiting for the timeout,
        // which is ten seconds of silence on every song. What is being waited for
        // here is the picture, and the picture is the optional part - the audio is
        // what the listener came for.
        if (isTvDevice && !tvPlayerVisible) {
            Timber.d("waitForFirstVideoFrameThenResume: nothing is rendering frames, resuming now")
            player.playWhenReady = wasPlaying
            return
        }
        val firstFrame = CompletableDeferred<Unit>()
        val listener = object : AnalyticsListener {
            override fun onRenderedFirstFrame(
                eventTime: AnalyticsListener.EventTime,
                surface: Any,
                renderTimeMs: Long,
            ) {
                if (!firstFrame.isCompleted) {
                    firstFrame.complete(Unit)
                }
            }
        }
        videoFirstFrameListener = listener
        runCatching { player.addAnalyticsListener(listener) }
        try {
            // Bounded short: a surface that never renders is not worth ten seconds of
            // silence to find out about.
            withTimeout(3_000L) {
                firstFrame.await()
            }
            Timber.d("waitForFirstVideoFrameThenResume: video first frame rendered, resuming playback")
        } catch (e: TimeoutCancellationException) {
            Timber.w("waitForFirstVideoFrameThenResume: no first frame, resuming anyway")
        } finally {
            runCatching { player.removeAnalyticsListener(listener) }
            if (videoFirstFrameListener === listener) {
                videoFirstFrameListener = null
            }
        }
        // Only if the player is still where the switch paused it. Whoever pressed
        // play in those three seconds was answering the silence they were hearing,
        // and being paused again at the end of it - once, right as the picture
        // arrived - reads as the app ignoring the button rather than finishing a
        // switch they never asked about.
        if (!player.playWhenReady) {
            player.playWhenReady = wasPlaying
        }
    }

    /**
     * If TV video mode paused playback (pause-until-first-frame behaviour) and it
     * turns out no video can be shown, resume the audio so the user isn't stuck silent.
     */
    private fun restoreTvPlaybackIfPaused(wasPlaying: Boolean) {
        if (isTvDevice && wasPlaying && !player.playWhenReady) {
            player.playWhenReady = true
            Timber.d("restoreTvPlaybackIfPaused: Video failed, resuming audio playback")
        }
    }

    /**
     * Safely switch to audio mode, restoring original audio stream
     */
    private suspend fun switchToAudioMode() {
        if (!isVideoMode) return

        try {
            val index = player.currentMediaItemIndex
            val position = player.currentPosition
            val wasPlaying = player.playWhenReady

            val original = originalAudioMediaItem
            if (original != null) {
                player.replaceMediaItem(index, original)
                player.prepare()
                if (position > 0) {
                    player.seekTo(index, position)
                }
                player.playWhenReady = wasPlaying
                Timber.d("switchToAudioMode: Successfully switched back to audio")
            } else {
                Timber.w("switchToAudioMode: No original audio item to restore")
            }
        } catch (e: Exception) {
            Timber.e(e, "switchToAudioMode: Failed to switch to audio")
        } finally {
            resetVideoMode()
        }
    }

    /**
     * Enable or disable video mode for current playback
     */
    fun setVideoMode(enabled: Boolean) {
        Timber.d("setVideoMode: Called with enabled = $enabled, current isVideoMode = $isVideoMode")
        android.util.Log.d("MusicService", ">>> setVideoMode called: enabled=$enabled, current isVideoMode=$isVideoMode")

        val mediaId = currentMediaMetadata.value?.id
            ?: player.currentMediaItem?.mediaId
            ?: run {
            Timber.d("setVideoMode: No current media, skipping")
            android.util.Log.d("MusicService", ">>> No current media, skipping")
            return
        }

        if (enabled == isVideoMode && (!enabled || currentVideoSourceMediaId == mediaId)) {
            Timber.d("setVideoMode: Already in requested mode for current media, skipping")
            android.util.Log.d("MusicService", ">>> Already in requested mode for current media, skipping")
            return
        }

        // A video that arrived as a video is already on the player carrying its own
        // picture. Asking the service to switch this item to video mode is asking it
        // to replace the thing that is playing with a video of the same name, and
        // there is no music item here to replace it with - so all it would do is
        // rewrite the guest video's playlist out from under it.
        if (_guestVideoActive.value) {
            Timber.d("setVideoMode: Guest video owns the player, leaving it alone")
            return
        }

        Timber.d("setVideoMode: Current mediaId: $mediaId")
        android.util.Log.d("MusicService", ">>> Current mediaId: $mediaId")

        if (enabled && _isVideoSwitching.value && videoSwitchMediaId == mediaId) {
            Timber.d("setVideoMode: Switch for $mediaId already in progress, not restarting it")
            return
        }

        videoSwitchJob?.cancel()
        _isVideoSwitching.value = true
        videoSwitchMediaId = if (enabled) mediaId else null

        videoSwitchJob = scope.launch {
            // True only once this switch has itself paused the player for the swap, so a
            // failure resumes what it stopped and never what the listener paused.
            var pausedBySwitch = false
            try {
                val index = player.currentMediaItemIndex
                val position = player.currentPosition
                val wasPlaying = player.playWhenReady
                val startItemId =
                    if (index >= 0 && index < player.mediaItemCount) player.getMediaItemAt(index).mediaId else null

                if (enabled) {
                    // Don't pause audio — let it keep playing while we load video
                    // This prevents the audio stutter/gap during video mode switch.
                    // The position and the play/pause state are read again at the moment
                    // of the swap (below), so what happened during the fetch is respected.
                    
                    // Save original item before switching.
                    // The player can be empty between stopping and the next item
                    // landing, and indexing a playlist that is not there throws -
                    // which used to end up here as a caught exception that left
                    // video mode reported as on while nothing was in video mode.
                    originalAudioMediaItem =
                        if (index >= 0 && index < player.mediaItemCount) player.getMediaItemAt(index) else null

                    // Get song info for video search fallback
                    val metadata = currentMediaMetadata.value
                        ?: player.currentMediaItem?.metadata
                    val songTitle = metadata?.title ?: ""
                    val artistName = metadata?.artists?.firstOrNull()?.name ?: ""
                    val isVideoSong = metadata?.isVideoSong == true
                    
                    Timber.d("setVideoMode: Trying video for '$songTitle' by '$artistName', isVideoSong=$isVideoSong")
                    android.util.Log.d("MusicService", ">>> Searching video for: $songTitle - $artistName, isVideoSong=$isVideoSong")
                    
                    // For video songs: try direct lookup first (they have real video content)
                    // For regular songs: skip direct lookup and search for official music video
                    // Check cache first for faster video loading
                    val cachedSearchResult = videoSearchCache[mediaId]
                    val searchResult = if (cachedSearchResult != null) {
                        Timber.d("setVideoMode: Using cached video search result for $mediaId")
                        Result.success(cachedSearchResult)
                    } else {
                        // Bounded: if the video lookup hangs (slow network, bot
                        // check, extractor stall) we must fall back to audio
                        // instead of leaving the TV paused on a black surface.
                        val timeoutResult = withContext(Dispatchers.IO) {
                            kotlinx.coroutines.withTimeoutOrNull(VIDEO_SEARCH_TIMEOUT_MS) {
                                AuraPlayerUtils.getVideoStreamUrlWithFallback(songTitle, artistName, mediaId, isVideoSong)
                            }
                        }
                        timeoutResult ?: run {
                            Timber.w("setVideoMode: Video resolution timed out for $mediaId after ${VIDEO_SEARCH_TIMEOUT_MS}ms")
                            Result.failure(Exception("Video resolution timed out"))
                        }
                    }

                    if (searchResult.isSuccess) {
                        val videoData = searchResult.getOrNull()
                        // Cache the search result for future use
                        if (videoData != null && cachedSearchResult == null) {
                            videoSearchCache[mediaId] = videoData
                        }
                        Timber.d("setVideoMode: Fallback search result: ${videoData?.videoId}")
                        android.util.Log.d("MusicService", ">>> Found video via search: ${videoData?.videoId}")
                        
                        if (videoData != null) {
                            var videoId = videoData.videoId
                            val ccEnabled = dataStore.get(com.auramusic.app.constants.SubtitlesEnabledKey, true)
                            
                            // Run stream URL fetch and caption fetching in PARALLEL
                            val subtitleConfigs = mutableListOf<MediaItem.SubtitleConfiguration>()
                            val subtitleInfos = mutableListOf<SubtitleInfo>()
                            val subtitleVideoId = videoId
                            
                            // Launch subtitle fetching in parallel with stream URL
                            val subtitleJob = if (ccEnabled) {
                                scope.launch {
                                    try {
                                        val captionResult = withContext(Dispatchers.IO) {
                                            YouTube.getCaptionTracksWithDuration(subtitleVideoId).getOrNull()
                                        }
                                        val captionTracks = captionResult?.first
                                        val videoDurationMs = captionResult?.second
                                        if (!captionTracks.isNullOrEmpty()) {
                                            Timber.d("setVideoMode: Found ${captionTracks.size} caption tracks for videoId=$subtitleVideoId")
                                            for (track in captionTracks) {
                                                try {
                                                    val subtitleText = withContext(Dispatchers.IO) {
                                                        YouTube.fetchSubtitleFromCaptionTrack(track.baseUrl).getOrNull()
                                                    }
                                                    if (!subtitleText.isNullOrBlank()) {
                                                        val vttText = YouTube.convertTimedTextToVttWithDuration(subtitleText, videoDurationMs)
                                                        val tempFile = withContext(Dispatchers.IO) {
                                                            File(cacheDir, "subtitle_${track.vssId}.vtt").apply {
                                                                writeText(vttText)
                                                            }
                                                        }
                                                        val uri = android.net.Uri.fromFile(tempFile)
                                                        val subConfig = MediaItem.SubtitleConfiguration.Builder(uri)
                                                            .setMimeType(MimeTypes.TEXT_VTT)
                                                            .setLanguage(track.languageCode)
                                                            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                                                            .build()
                                                        synchronized(subtitleConfigs) {
                                                            subtitleConfigs.add(subConfig)
                                                            subtitleInfos.add(SubtitleInfo(
                                                                url = track.baseUrl,
                                                                format = "vtt",
                                                                language = java.util.Locale(track.languageCode).displayLanguage,
                                                                languageCode = track.languageCode,
                                                                isAutoGenerated = track.kind == "asr",
                                                                cachedContent = vttText,
                                                                cachedFilePath = tempFile.absolutePath
                                                            ))
                                                        }
                                                    }
                                                } catch (e: Exception) {
                                                    Timber.e(e, "setVideoMode: Failed to fetch subtitle track")
                                                }
                                            }
                                        }
                                        _availableSubtitles.value = subtitleInfos.toList()
                                        if (subtitleInfos.isNotEmpty()) {
                                            val preferredLang = dataStore.get(com.auramusic.app.constants.SubtitleLanguageKey, "en")
                                            val preferredIndex = subtitleInfos.indexOfFirst { it.languageCode == preferredLang }
                                            selectSubtitle(if (preferredIndex >= 0) preferredIndex else 0)
                                        }
                                    } catch (e: Exception) {
                                        Timber.e(e, "setVideoMode: Error fetching caption tracks")
                                    }
                                }
                            } else null
                            
                            // Get stream source (runs in parallel with subtitle fetching).
                            // The Merged variant is returned when the preferred quality
                            // exceeds 720p, since YouTube only ships separate video-only
                            // and audio-only streams above that resolution.
                            var sourceResult = withContext(Dispatchers.IO) {
                                AuraPlayerUtils.getVideoStreamSource(videoId)
                            }

                            if (sourceResult.isFailure && isVideoSong && videoId == mediaId) {
                                subtitleJob?.cancel()
                                val fallbackVideo = withContext(Dispatchers.IO) {
                                    AuraPlayerUtils.getVideoStreamUrlWithFallback(
                                        songTitle,
                                        artistName,
                                        mediaId,
                                        isVideoSong = false
                                    ).getOrNull()
                                }
                                if (fallbackVideo != null && fallbackVideo.videoId != videoId) {
                                    Timber.d("setVideoMode: Direct video failed, trying fallback videoId=${fallbackVideo.videoId}")
                                    videoId = fallbackVideo.videoId
                                    sourceResult = withContext(Dispatchers.IO) {
                                        AuraPlayerUtils.getVideoStreamSource(videoId)
                                    }
                                }
                            }

                            if (sourceResult.isSuccess) {
                                val streamSource = sourceResult.getOrNull()
                                val primaryVideoUrl = when (streamSource) {
                                    is com.auramusic.auravideo.AuraVideo.VideoStreamSource.Single -> streamSource.url
                                    is com.auramusic.auravideo.AuraVideo.VideoStreamSource.Merged -> streamSource.videoUrl
                                    null -> ""
                                }
                                val primaryMimeType = when (streamSource) {
                                    is com.auramusic.auravideo.AuraVideo.VideoStreamSource.Single -> streamSource.mimeType
                                    is com.auramusic.auravideo.AuraVideo.VideoStreamSource.Merged -> streamSource.videoMimeType
                                    null -> "video/mp4"
                                }
                                currentVideoUrl = primaryVideoUrl

                                Timber.d("setVideoMode: Video URL: $primaryVideoUrl, MIME type: $primaryMimeType, source=${streamSource?.javaClass?.simpleName}")
                                android.util.Log.d("MusicService", ">>> Got stream URL: $primaryVideoUrl, mimeType: $primaryMimeType, source=${streamSource?.javaClass?.simpleName}")

                                if (primaryVideoUrl.isBlank() || streamSource == null) {
                                    Timber.e("setVideoMode: Video URL is blank after parsing")
                                    _videoFetchError.value = "Video URL is empty - This song may not have a video available"
                                    _videoModeMessage.value = "No video available for this song"
                                    restoreTvPlaybackIfPaused(pausedBySwitch)
                                    resetVideoMode()
                                    return@launch
                                }

                                // Everything above this point is network work, and it
                                // can take twenty seconds. In that time the listener
                                // may have started a video of their own, which clears
                                // the playlist this is about to index into. Writing to
                                // it now would splice a music item into a video and
                                // leave both on the player, so the switch is abandoned
                                // instead of finishing over whatever came next.
                                if (_guestVideoActive.value ||
                                    index < 0 ||
                                    index >= player.mediaItemCount ||
                                    player.getMediaItemAt(index).mediaId != startItemId
                                ) {
                                    Timber.d("setVideoMode: Player moved on while the video was loading, abandoning switch")
                                    restoreTvPlaybackIfPaused(pausedBySwitch)
                                    resetVideoMode()
                                    return@launch
                                }

                                val currentItem = player.getMediaItemAt(index)
                                Timber.d("setVideoMode: Current media item URI: ${currentItem.localConfiguration?.uri}")

                                val readySubtitleConfigs = synchronized(subtitleConfigs) {
                                    subtitleConfigs.toList()
                                }

                                val videoMediaItemBuilder = currentItem.buildUpon()
                                    .setUri(primaryVideoUrl)
                                    .setMimeType(primaryMimeType)
                                    .setCustomCacheKey(mediaId + "_video")

                                if (ccEnabled && readySubtitleConfigs.isNotEmpty()) {
                                    videoMediaItemBuilder.setSubtitleConfigurations(readySubtitleConfigs)
                                    Timber.d("setVideoMode: Added ${readySubtitleConfigs.size} subtitle tracks to media item")
                                }

                                val videoMediaItem = videoMediaItemBuilder.build()

                                if (ccEnabled) {
                                    player.trackSelectionParameters = player.trackSelectionParameters
                                        .buildUpon()
                                        .setPreferredTextLanguage("en")
                                        .build()
                                } else {
                                    player.trackSelectionParameters = player.trackSelectionParameters
                                        .buildUpon()
                                        .setPreferredTextLanguage(null)
                                        .build()
                                }

                                // What the listener did while the video was loading counts: the audio kept
                                // playing, so the swap carries on from where it has got to, and a pause
                                // pressed in the meantime stays a pause.
                                val resumePlaying = player.playWhenReady
                                val swapPosition = player.currentPosition
                                pausedBySwitch = resumePlaying
                                // Pause before replacing so we don't briefly play from position 0
                                player.playWhenReady = false

                                when (streamSource) {
                                    is com.auramusic.auravideo.AuraVideo.VideoStreamSource.Single -> {
                                        Timber.d("setVideoMode: Replacing media item at index $index (single source)")
                                        player.replaceMediaItem(index, videoMediaItem)
                                    }
                                    is com.auramusic.auravideo.AuraVideo.VideoStreamSource.Merged -> {
                                        // Build a MergingMediaSource of (video-only + audio-only)
                                        // so we can actually expose 1080p+ — muxed YouTube
                                        // streams cap below that.
                                        val factory = ProgressiveMediaSource.Factory(
                                            createDataSourceFactory(),
                                            ExtractorsFactory {
                                                arrayOf(
                                                    MatroskaExtractor(),
                                                    FragmentedMp4Extractor(),
                                                    Mp4Extractor()
                                                )
                                            }
                                        )
                                        val videoSource = factory.createMediaSource(videoMediaItem)
                                        val audioMediaItem = MediaItem.Builder()
                                            .setUri(streamSource.audioUrl)
                                            .setMimeType(streamSource.audioMimeType)
                                            .setCustomCacheKey(mediaId + "_video_audio")
                                            .build()
                                        val audioSource = factory.createMediaSource(audioMediaItem)
                                        val merged = MergingMediaSource(true, true, videoSource, audioSource)

                                        Timber.d("setVideoMode: Injecting MergingMediaSource at index $index (${streamSource.height}p video + audio)")
                                        // Insert the merged source AFTER the current item, then remove the
                                        // current (audio) item. ExoPlayer advances onto the merged source —
                                        // same mediaId, so NO onMediaItemTransition fires and no re-entrant
                                        // video switch is triggered. Removing the current item FIRST makes
                                        // ExoPlayer auto-advance to the NEXT song, firing a real transition
                                        // that races this job and ends up playing the wrong song or crashing.
                                        val insertIndex = (index + 1).coerceAtMost(player.mediaItemCount)
                                        isInjectingVideoSource = true
                                        try {
                                            player.addMediaSource(insertIndex, merged)
                                            player.removeMediaItem(index)
                                        } finally {
                                            isInjectingVideoSource = false
                                        }
                                    }
                                }
                                player.prepare()
                                Timber.d("setVideoMode: Called prepare(), player state: ${player.playbackState}")

                                // Seek BEFORE restoring playWhenReady to avoid playing from 0
                                if (swapPosition > 0) {
                                    player.seekTo(index, swapPosition)
                                    Timber.d("setVideoMode: Seeked to position $swapPosition")
                                }
                                if (isTvDevice && resumePlaying) {
                                    // TV: hold playback silent until the first frame is actually
                                    // rendered, so we never hear the audio before the video shows.
                                    waitForFirstVideoFrameThenResume(resumePlaying)
                                } else {
                                    player.playWhenReady = resumePlaying
                                }
                                isVideoMode = true
                                _videoModeEnabled.value = true
                                currentVideoSourceMediaId = mediaId
                                _currentVideoId.value = videoId
                                if (sponsorBlockManager.enabled.value) {
                                    sponsorBlockManager.forceReload(videoId, currentPlaybackDurationMs())
                                }
                                Timber.d("setVideoMode: SUCCESS - Video stream prepared with mimeType: $primaryMimeType, player state: ${player.playbackState}, playWhenReady: true")
                                android.util.Log.d("MusicService", ">>> SUCCESS - Video mode enabled for: ${videoData.title}")
                            } else {
                                Timber.e("setVideoMode: Failed to get stream URL from search result")
                                _videoFetchError.value = "Failed to load video stream"
                                _videoModeMessage.value = "Could not load video"
                                restoreTvPlaybackIfPaused(pausedBySwitch)
                                resetVideoMode()
                            }
                        } else {
                            _videoFetchError.value = "No video found for this song"
                            _videoModeMessage.value = "No video available for this song"
                            restoreTvPlaybackIfPaused(pausedBySwitch)
                            resetVideoMode()
                        }
                    } else {
                        val errorMsg = searchResult.exceptionOrNull()?.message ?: "Unknown error"
                        Timber.e("setVideoMode: Fallback search failed: $errorMsg")
                        _videoFetchError.value = "No video available: $errorMsg"
                        _videoModeMessage.value = "No video found for this song"
                        restoreTvPlaybackIfPaused(pausedBySwitch)
                        resetVideoMode()
                    }
                } else {
                    // Switch back to audio
                    val original = originalAudioMediaItem
                    if (original != null) {
                        // Replace current item with original audio item without clearing queue
                        player.replaceMediaItem(index, original)
                        player.seekTo(index, position)
                        player.playWhenReady = wasPlaying
                    }
                    Timber.d("setVideoMode: Switched back to audio")
                    // Cleared last so it covers the video's own state too. The subtitle
                    // list in particular outlived the video it belonged to, so a player
                    // still offering tracks for a video that was no longer loaded had
                    // nothing to select.
                    resetVideoMode()
                }
            } catch (e: Exception) {
                Timber.e(e, "setVideoMode: Failed")
                // Everything that was set on the way in is cleared together, so a
                // switch that failed half way cannot leave a video mode reported as
                // on, a subtitle list with nothing to apply it to, or a saved audio
                // item that a later playback error would try to put back.
                resetVideoMode()
                if (isTvDevice && pausedBySwitch && !player.playWhenReady) {
                    player.playWhenReady = true
                }
            } finally {
                _isVideoSwitching.value = false
                if (videoSwitchMediaId == mediaId) videoSwitchMediaId = null
            }
        }
    }

    /**
     * Check if video stream is available for current media
     */
    suspend fun checkVideoAvailability(mediaId: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val available = AuraPlayerUtils.hasVideoPlayback(mediaId)
                _isVideoAvailable.value = available
                Timber.d("checkVideoAvailability: Video available for $mediaId = $available")
                available
            } catch (e: Exception) {
                Timber.e(e, "checkVideoAvailability: Error checking availability for $mediaId")
                _isVideoAvailable.value = false
                false
            }
        }
    }

    fun clearVideoError() {
        _videoFetchError.value = null
    }

    fun clearVideoModeMessage() {
        _videoModeMessage.value = null
    }

    /**
     * Initialize Google Cast support
     */
    private fun initializeCast() {
        if (dataStore.get(com.auramusic.app.constants.EnableGoogleCastKey, true)) {
            try {
                castConnectionHandler = CastConnectionHandler(this, scope, this)
                castConnectionHandler?.initialize()
                timber.log.Timber.d("Google Cast initialized")
            } catch (e: Exception) {
                timber.log.Timber.e(e, "Failed to initialize Google Cast")
            }
        }
    }


    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int
    ) {
        if (reason == Player.DISCONTINUITY_REASON_SEEK) {
            scheduleAutomix()
        }
    }
    
    private fun scheduleAutomix() {
        automixTriggerJob?.cancel()
        automixTriggerJob = null
        automixTriggerMessage?.cancel()
        automixTriggerMessage = null
        automixWarmupJob?.cancel()
        automixWarmupJob = null
        if (!automixEnabled) return
        // Ensure the next automix item is in the queue before scheduling
        runCatching { enqueueNextAutomixItemIfNeeded() }
        // Never automix/crossfade into a video-backed song: the secondary player
        // copies the whole queue (including the injected video sources), which
        // tears down video mode and can crash the app or leave a black video
        // surface on the phone. Video songs finish naturally and let
        // onMediaItemTransition handle the switch so SponsorBlock keeps working.
        if (isVideoMode) {
            Timber.d("scheduleAutomix: Skipping automix while in video mode")
            return
        }
        // Repeat-one must finish naturally and restart the same item; blending into another
        // item would violate the user's explicit repeat command.
        if (player.repeatMode == REPEAT_MODE_ONE) return
        if (player.duration == C.TIME_UNSET || player.duration <= 4000) {
            // Duration not yet known — retry after a short delay
            if (automixEnabled && player.duration == C.TIME_UNSET && player.isPlaying) {
                automixTriggerJob = scope.launch {
                    delay(500)
                    if (player.isPlaying && player.currentMediaItem != null) {
                        scheduleAutomix()
                    }
                }
            }
            return
        }
        val nextIndex = nextAutomixMediaItemIndex()
        if (nextIndex == C.INDEX_UNSET) return
        // Never crossfade/automix into a video-backed song: it must play natively so
        // onMediaItemTransition routes it through video mode and SponsorBlock works.
        if (player.getMediaItemAt(nextIndex).metadata?.isVideoSong == true) {
            Timber.d("scheduleAutomix: Skipping automix into video song")
            return
        }

        val blendMs = resolveBlendDurationMs()

        // Automix starts the blend once the configured % of the current song has played
        // (default 90%), clamped so the whole blend fits before the track ends.
        val triggerPercent = automixBlendPercent / 100f
        val triggerOffset = (player.duration * triggerPercent).toLong()
        val triggerTime = minOf(triggerOffset, player.duration - blendMs)
        val triggerDelayMs = triggerTime - player.currentPosition
        if (triggerDelayMs <= 0) return

        val targetMediaId = player.currentMediaItem?.mediaId

        // Build and prepare the secondary player well before the trigger so a streamed track
        // has resolved its URL and buffered. Creating it at the trigger point instead is what
        // made uncached blends start late: resolution plus buffering outran the remaining track.
        val warmupDelayMs = (triggerDelayMs - AUTOMIX_WARMUP_LEAD_MS).coerceAtLeast(0L)
        if (warmupDelayMs < triggerDelayMs) {
            automixWarmupJob?.cancel()
            automixWarmupJob = scope.launch {
                delay(warmupDelayMs)
                if (isActive && player.currentMediaItem?.mediaId == targetMediaId) {
                    warmUpAutomixPlayer(nextIndex)
                }
            }
        }

        // Armed on the player's clock rather than on a timer: the message is delivered
        // when playback actually reaches the trigger, so pausing, seeking and a stalled
        // buffer all move it instead of letting it fire at the wrong moment mid-song.
        automixTriggerMessage = player.createMessage { _, _ ->
            if (player.isPlaying && player.currentMediaItem?.mediaId == targetMediaId && automixEnabled) {
                startAutomix()
            }
            automixTriggerMessage = null
        }.apply {
            setLooper(Looper.getMainLooper())
            setPosition(triggerTime)
            send()
        }
    }

    /**
     * Blend length for the upcoming transition: the runway left in the current track, capped
     * so a long tail does not turn into an endless overlap, and floored so a short one still
     * fades instead of clicking.
     */
    private fun resolveBlendDurationMs(): Long {
        val duration = player.duration
        val remaining =
            if (duration == C.TIME_UNSET || duration <= 0) Long.MAX_VALUE
            else duration - player.currentPosition
        return remaining.coerceIn(AUTOMIX_MIN_BLEND_MS, AUTOMIX_MAX_BLEND_MS)
    }

    private fun nextAutomixMediaItemIndex(): Int {
        if (player.repeatMode == REPEAT_MODE_ONE || player.mediaItemCount < 2) return C.INDEX_UNSET
        val nextIndex = player.nextMediaItemIndex
        if (nextIndex != C.INDEX_UNSET) return nextIndex
        return if (player.repeatMode == REPEAT_MODE_ALL) 0 else C.INDEX_UNSET
    }
    
    /**
     * Records the current song to history before automix swap completes.
     * This ensures the song is tracked even though playback doesn't end naturally.
     */
    private fun recordCurrentSongToHistory() {
        val mediaItem = player.currentMediaItem ?: return
        val playTimeMs = player.currentPosition
        val historyDurationMs = dataStore[HistoryDuration]?.times(1000f) ?: 30000f
        
        if (playTimeMs >= historyDurationMs && !dataStore.get(PauseListenHistoryKey, false)) {
            database.query {
                incrementTotalPlayTime(mediaItem.mediaId, playTimeMs)
                try {
                    insert(
                        Event(
                            songId = mediaItem.mediaId,
                            timestamp = LocalDateTime.now(),
                            playTime = playTimeMs,
                        ),
                    )
                } catch (_: SQLException) {
                }
            }
        }
        
        // Register playback with YouTube
        if (playTimeMs >= historyDurationMs) {
            CoroutineScope(Dispatchers.IO).launch {
                val playbackUrl = database.format(mediaItem.mediaId).first()?.playbackUrl
                    ?: YTPlayerUtils.playerResponseForMetadata(mediaItem.mediaId, null)
                        .getOrNull()?.playbackTracking?.videostatsPlaybackUrl?.baseUrl
                playbackUrl?.let {
                    YouTube.registerPlayback(null, playbackUrl)
                        .onFailure {
                            reportException(it)
                        }
                }
            }
        }
    }
    
    /**
     * Builds and prepares the secondary player ahead of the trigger, muted and paused at the
     * incoming track, so [startAutomix] only has to swap and ramp. Re-entrant: a no-op if a
     * secondary player already exists.
     */
    private fun warmUpAutomixPlayer(nextIndex: Int) {
        if (secondaryPlayer != null || isAutomixing || isVideoMode) return
        if (!automixEnabled || player.repeatMode == REPEAT_MODE_ONE) return

        val outgoingMediaId = player.currentMediaItem?.mediaId ?: return
        if (player.getMediaItemAt(nextIndex).metadata?.isVideoSong == true) return

        val warmedPlayer = createExoPlayer(publishPlayer = false)
        val items = ArrayList<MediaItem>(player.mediaItemCount)
        for (i in 0 until player.mediaItemCount) {
            items.add(player.getMediaItemAt(i))
        }
        warmedPlayer.setMediaItems(items)
        warmedPlayer.repeatMode = player.repeatMode
        warmedPlayer.shuffleModeEnabled = player.shuffleModeEnabled
        warmedPlayer.seekTo(nextIndex, 0)
        // Stay silent and paused: this only resolves the stream and fills the buffer.
        warmedPlayer.volume = 0f
        warmedPlayer.playWhenReady = false
        warmedPlayer.prepare()

        warmedPlayer.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Timber.tag(TAG).w(error, "Automix warmup failed, will fall back to a cold blend")
                releaseAutomixWarmup(warmedPlayer)
            }
        })

        // The queue may have moved on during the lead-in; discard rather than swap to the wrong song.
        if (player.currentMediaItem?.mediaId != outgoingMediaId) {
            releaseAutomixWarmup(warmedPlayer)
            return
        }
        secondaryPlayer = warmedPlayer
        warmedPlayer.addListener(secondaryPlayerListener)
        Timber.tag(TAG).d("Automix warmup ready for index $nextIndex")
    }

    private fun releaseAutomixWarmup(warmedPlayer: ExoPlayer) {
        warmedPlayer.removeListener(secondaryPlayerListener)
        playerSilenceProcessors.remove(warmedPlayer)
        runCatching {
            warmedPlayer.stop()
            warmedPlayer.clearMediaItems()
            warmedPlayer.release()
        }
        if (secondaryPlayer === warmedPlayer) secondaryPlayer = null
    }

    private fun startAutomix() {
        if (isAutomixing) return
        // Same guard as scheduleCrossfade: never crossfade a video-backed song —
        // the swap tears down video mode and leaves a black video surface.
        if (isVideoMode) {
            Timber.d("startAutomix: Skipping automix while in video mode")
            return
        }
        val nextIndex = nextAutomixMediaItemIndex()
        if (nextIndex == C.INDEX_UNSET) return
        val outgoingMediaId = player.currentMediaItem?.mediaId ?: return

        // Record current song to history before automix swap
        recordCurrentSongToHistory()

        val blendMs = resolveBlendDurationMs()

        // Reuse the player prepared during warmup so the blend starts on time. Fall back to
        // building it here if warmup did not run or already failed. Either way the player is
        // published as [secondaryPlayer] first: the ready listener below identifies its own
        // player by identity against that field.
        val warmed = secondaryPlayer
        if (warmed != null && warmed.playbackState != Player.STATE_IDLE) {
            beginAutomixSwap(warmed, nextIndex, outgoingMediaId, blendMs, isWarmed = true)
        } else {
            warmed?.let { releaseAutomixWarmup(it) }
            val fresh = createExoPlayer(publishPlayer = false)
            secondaryPlayer = fresh
            fresh.addListener(secondaryPlayerListener)
            beginAutomixSwap(fresh, nextIndex, outgoingMediaId, blendMs, isWarmed = false)
        }
    }

    private fun beginAutomixSwap(
        secPlayer: ExoPlayer,
        nextIndex: Int,
        outgoingMediaId: String,
        blendMs: Long,
        isWarmed: Boolean,
    ) {
        if (secondaryPlayer !== secPlayer) {
            // A different player won the race; don't drive it.
            return
        }
        secPlayer.volume = 0f

        if (!isWarmed) {
            val itemCount = player.mediaItemCount
            val items = mutableListOf<MediaItem>()
            // Copy entire queue history + future
            for (i in 0 until itemCount) {
                items.add(player.getMediaItemAt(i))
            }
            secPlayer.setMediaItems(items)
            // The replacement player defaults repeat to OFF. Preserve the user's command before
            // attaching MusicService as a listener, otherwise the swap persists the wrong mode.
            secPlayer.repeatMode = player.repeatMode
            secPlayer.shuffleModeEnabled = player.shuffleModeEnabled
            // Seek to next track (the one we are fading into)
            secPlayer.seekTo(nextIndex, 0)
        }
        // A warmed player already holds this queue and is parked on nextIndex with its buffer
        // filled. Re-setting media items here would throw that buffer away and defeat the
        // warmup, so only the volume and play state are touched.

        // The replacement player defaults repeat to OFF. Preserve the user's command before
        // attaching MusicService as a listener, otherwise the swap persists the wrong mode.
        secPlayer.repeatMode = player.repeatMode
        secPlayer.shuffleModeEnabled = player.shuffleModeEnabled
        secPlayer.volume = 0f
        // Deadline for the incoming track to become playable. Without one, a stream that
        // resolves slowly leaves the outgoing track to end first and the blend never happens.
        // Measured from the trigger, so warmup time counts against it.
        val deadline = System.currentTimeMillis() + AUTOMIX_BLEND_DEADLINE_MS
        val readyListener = object : Player.Listener {
            private var settled = false

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState != Player.STATE_READY || secondaryPlayer !== secPlayer) return
                settled = true
                secPlayer.removeListener(this)

                // Stream resolution can take longer than a cache hit. If playback moved while
                // waiting, discard this stale player rather than swapping to the wrong song.
                if (player.currentMediaItem?.mediaId != outgoingMediaId ||
                    player.repeatMode == REPEAT_MODE_ONE || !automixEnabled
                ) {
                    secPlayer.removeListener(secondaryPlayerListener)
                    secPlayer.stop()
                    secPlayer.clearMediaItems()
                    playerSilenceProcessors.remove(secPlayer)
                    secPlayer.release()
                    if (secondaryPlayer === secPlayer) secondaryPlayer = null
                    scheduleAutomix()
                    return
                }
                performAutomixSwap(blendMs)
            }

            override fun onPlayerError(error: PlaybackException) {
                if (settled) return
                settled = true
                secPlayer.removeListener(this)
                secPlayer.removeListener(secondaryPlayerListener)
                playerSilenceProcessors.remove(secPlayer)
                runCatching {
                    secPlayer.stop()
                    secPlayer.clearMediaItems()
                    secPlayer.release()
                }
                if (secondaryPlayer === secPlayer) secondaryPlayer = null
                Timber.tag(TAG).w(error, "Automix blend aborted, incoming track failed to start")
            }
        }
        secPlayer.addListener(readyListener)
        if (!isWarmed) {
            secPlayer.prepare()
        }
        secPlayer.playWhenReady = true

        // A warmed player is often already READY, in which case no further state change arrives
        // and the listener above would never fire. Settle immediately in that case.
        if (secPlayer.playbackState == Player.STATE_READY) {
            secPlayer.removeListener(readyListener)
            readyListener.onPlaybackStateChanged(Player.STATE_READY)
        }

        automixDeadlineJob?.cancel()
        automixDeadlineJob = scope.launch {
            while (isActive && System.currentTimeMillis() < deadline) {
                delay(200)
            }
            // Nothing to do if the player became ready first; it removes itself via the listener.
            if (!isActive || secondaryPlayer !== secPlayer) return@launch
            if (secPlayer.playbackState == Player.STATE_READY) return@launch
            // Give up on the blend. Restore secondaryPlayer bookkeeping so the next song
            // transitions naturally instead of leaving a dangling player.
            Timber.tag(TAG).w("Automix blend timed out after ${AUTOMIX_BLEND_DEADLINE_MS}ms")
            secPlayer.removeListener(secondaryPlayerListener)
            playerSilenceProcessors.remove(secPlayer)
            runCatching {
                secPlayer.stop()
                secPlayer.clearMediaItems()
                secPlayer.release()
            }
            if (secondaryPlayer === secPlayer) secondaryPlayer = null
        }
    }

    private fun performAutomixSwap(blendMs: Long = AUTOMIX_DEFAULT_BLEND_MS) {
        if (sleepTimer.pauseWhenSongEnd) {
            sleepTimer.notifySongTransition()
            secondaryPlayer?.let { pendingPlayer ->
                pendingPlayer.removeListener(secondaryPlayerListener)
                pendingPlayer.stop()
                pendingPlayer.clearMediaItems()
                playerSilenceProcessors.remove(pendingPlayer)
                pendingPlayer.release()
            }
            secondaryPlayer = null
            return
        }

        val nextPlayer = secondaryPlayer ?: return
        val oldPlayer = player
        isAutomixing = true

        nextPlayer.removeListener(secondaryPlayerListener)
        nextPlayer.addListener(this)
        nextPlayer.addListener(sleepTimer)
        nextPlayer.addAnalyticsListener(PlaybackStatsListener(false, this@MusicService))

        // Move MediaSession first. Never publish/release the old player if the session rejects
        // the replacement, otherwise controllers can retain a player that we have destroyed.
        try {
            mediaSession.player = nextPlayer
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to swap player in MediaSession")
            nextPlayer.removeListener(this)
            nextPlayer.removeListener(sleepTimer)
            nextPlayer.stop()
            nextPlayer.clearMediaItems()
            playerSilenceProcessors.remove(nextPlayer)
            nextPlayer.release()
            secondaryPlayer = null
            isAutomixing = false
            scheduleAutomix()
            return
        }

        outgoingPlayer = oldPlayer
        player = nextPlayer
        secondaryPlayer = null
        sleepTimer.player = nextPlayer

        oldPlayer.removeListener(this)
        oldPlayer.removeListener(sleepTimer)

        // Add listener to sync play/pause state
        val playbackBridge = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isAutomixing && outgoingPlayer === oldPlayer) {
                    if (isPlaying) {
                        oldPlayer.play()
                    } else {
                        oldPlayer.pause()
                    }
                } else {
                    nextPlayer.removeListener(this)
                }
            }
        }
        nextPlayer.addListener(playbackBridge)

        // Publish only after the service, session, and listeners agree on the active player.
        _playerFlow.value = nextPlayer

        // The incoming track was already playing on the secondary player while this
        // service was not attached to it, so its real transition never reached here.
        // Re-fired now that the swap is done, otherwise the track it just started is
        // missing its metadata, scrobble and stream-recovery work.
        onMediaItemTransition(nextPlayer.currentMediaItem, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        
automixDeadlineJob?.cancel()
         automixDeadlineJob = null
         automixJob = scope.launch {
             // Blend length is derived from the runway left in the outgoing track. See
             // resolveBlendDurationMs.
             val duration = blendMs.coerceIn(AUTOMIX_MIN_BLEND_MS, AUTOMIX_MAX_BLEND_MS)
             val targetVolume = if (isMuted.value) 0f else playerVolume.value
             val outgoingStartVolume = oldPlayer.volume
             nextPlayer.volume = 0f

             // Equal-power curve on a short, fixed tick. A linear ramp dips by about 3 dB in
             // the middle of the blend, and coarse steps are heard as clicks on TV audio.
             var elapsedMs = 0L
             while (isActive && elapsedMs < duration) {
                 // Hold the ramp while paused, but do not spin forever: if the incoming track
                 // never starts, stop waiting so cleanup still runs.
                 var waitedMs = 0L
                 while (!nextPlayer.isPlaying && isActive && waitedMs < AUTOMIX_PLAYBACK_WAIT_MS) {
                     delay(100)
                     waitedMs += 100
                 }
                 if (!isActive) break
                 if (!nextPlayer.isPlaying) {
                     Timber.tag(TAG).w("Incoming track never started, ending blend early")
                     break
                 }

                 delay(AUTOMIX_RAMP_TICK_MS)
                 elapsedMs += AUTOMIX_RAMP_TICK_MS
                 val angle = minOf(elapsedMs, duration) / duration.toFloat() * (PI.toFloat() / 2f)
                 try {
                     nextPlayer.volume = targetVolume * sin(angle)
                     oldPlayer.volume = outgoingStartVolume * cos(angle)
                 } catch (e: Exception) { break }
             }

            try {
                oldPlayer.volume = 0f
                nextPlayer.volume = targetVolume
                nextPlayer.removeListener(playbackBridge)
                // Let the TV AudioTrack drain its final silent buffer before releasing it.
                delay(100)
                closeAudioEffectSession()
                cleanupAutomix()
                openAudioEffectSession()
            } catch (e: Exception) { }
        }
    }
    
    private fun cleanupAutomix() {
        outgoingPlayer?.let { oldPlayer ->
            oldPlayer.stop()
            oldPlayer.clearMediaItems()
            playerSilenceProcessors.remove(oldPlayer)
            oldPlayer.release()
        }
        outgoingPlayer = null
        isAutomixing = false
    }

    /**
     * Handle alarm fire — load the user's selected alarm songs from the
     * database and start playback. This is invoked from [AlarmReceiver] via
     * `startForegroundService`, so playback begins even when the app is
     * not in the foreground.
     */
    private fun handleAlarmPlay() {
        val ds = dataStore
        val csv = ds.get(com.auramusic.app.constants.AlarmSongIdsKey, "")
        val songIds = csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (songIds.isEmpty()) {
            Timber.tag(TAG).w("Alarm fired but no songs selected")
            return
        }
        val shuffle = ds.get(com.auramusic.app.constants.AlarmShuffleKey, false)
        val volume = ds.get(com.auramusic.app.constants.AlarmVolumeKey, 0.85f)

        if (!scope.isActive) scope = CoroutineScope(Dispatchers.Main) + Job()
        scope.launch {
            val songs = withContext(Dispatchers.IO) { database.getSongsByIds(songIds) }
            val ordered = if (shuffle) songs.shuffled() else songs
            val mediaItems = ordered.map { it.toMediaItem() }
            if (mediaItems.isEmpty()) {
                Timber.tag(TAG).w("Alarm: requested song ids resolved to empty list")
                return@launch
            }
            // Force-unmute and apply alarm volume.
            setMuted(false)
            if (::playerVolume.isInitialized) {
                playerVolume.value = volume.coerceIn(0.05f, 1f)
            }
            playQueue(
                queue = com.auramusic.app.playback.queues.ListQueue(
                    title = getString(R.string.alarm_title),
                    items = mediaItems,
                    startIndex = 0,
                    position = 0L,
                ),
                playWhenReady = true,
            )
        }
    }

    companion object {
        val desiredSubtitleLanguages = setOf("en", "sw", "es", "fr", "la")

        /** Action used by AlarmReceiver to start music playback in the background. */
        const val ACTION_PLAY_ALARM = "com.auramusic.app.playback.ACTION_PLAY_ALARM"

        /**
         * Action sent when an in-app video starts playing. The video player takes
         * over the notification panel, so the music service pauses its (bound) player
         * and removes its miniplayer notification from the shade.
         */
        const val ACTION_PAUSE_FOR_VIDEO = "com.auramusic.app.playback.ACTION_PAUSE_FOR_VIDEO"

        /**
         * Action sent when the in-app video miniplayer is dismissed. Releases the
         * transparency guard so the music service may post its media notification
         * again on the next playback state change.
         */
        const val ACTION_RESUME_FROM_VIDEO = "com.auramusic.app.playback.ACTION_RESUME_FROM_VIDEO"

        fun resumeFromVideo(context: Context) {
            try {
                context.applicationContext.startService(
                    Intent(context.applicationContext, MusicService::class.java)
                        .setAction(ACTION_RESUME_FROM_VIDEO)
                )
            } catch (_: Exception) { /* service may not be running */ }
        }

        const val ROOT = "root"
        const val SONG = "song"
        const val ARTIST = "artist"
        const val ALBUM = "album"
        const val PLAYLIST = "playlist"
        const val YOUTUBE_PLAYLIST = "youtube_playlist"
        const val SEARCH = "search"
        const val SHUFFLE_ACTION = "__shuffle__"

        const val CHANNEL_ID = "music_channel_01"
        const val TV_CHANNEL_ID = "tv_now_playing"
        const val NOTIFICATION_ID = 888
        const val ERROR_CODE_NO_STREAM = 1000001
        const val CHUNK_LENGTH = 512 * 1024L
        const val PERSISTENT_QUEUE_FILE = "persistent_queue.data"
        const val PERSISTENT_AUTOMIX_FILE = "persistent_automix.data"
        const val PERSISTENT_PLAYER_STATE_FILE = "persistent_player_state.data"
        const val MAX_CONSECUTIVE_ERR = 5
        const val MAX_RETRY_COUNT = 10
        const val MAX_GAIN_MB = 300 // Maximum gain in millibels (3 dB)

        /** Hard deadline for TV/mobile video-mode stream search before falling back to audio. */
        private const val VIDEO_SEARCH_TIMEOUT_MS = 20_000L

        /**
         * Streaming buffer profile for the automix load control. Generous enough that a freshly
         * streamed track is decodable by the time the volume ramp starts, without holding an
         * unbounded amount of audio in memory. See [createAutomixLoadControl].
         */
        private const val AUTOMIX_MIN_BUFFER_MS = 30_000
        private const val AUTOMIX_MAX_BUFFER_MS = 60_000

        /**
         * How much of an upcoming track to buffer ahead of time. Must be at least the blend
         * length, since that is what has to be ready when the ramp starts.
         */
        private const val AUTOMIX_PRELOAD_TARGET_US = 12_000_000L

        /** Longest automix blend, so a long tail does not become an endless overlap. */
        private const val AUTOMIX_MAX_BLEND_MS = 8_000L

        /** Shortest blend worth fading; below this the overlap reads as a click, not a mix. */
        private const val AUTOMIX_MIN_BLEND_MS = 1_500L

        /**
         * How long before the trigger point the secondary player is built and prepared, giving a
         * streamed track time to resolve and buffer. Comfortably inside the 10s reading window.
         */
        private const val AUTOMIX_WARMUP_LEAD_MS = 20_000L

        /** Blend used when the swap is started without a runway-derived length. */
        private const val AUTOMIX_DEFAULT_BLEND_MS = 4_000L

        /** Volume ramp update interval; short enough that the fade has no audible steps. */
        private const val AUTOMIX_RAMP_TICK_MS = 50L

        /**
         * How long after the trigger the incoming track has to reach READY before the blend is
         * abandoned. Past this the outgoing track has ended and a crossfade is no longer
         * meaningful; letting the track transition naturally is the better outcome.
         */
        private const val AUTOMIX_BLEND_DEADLINE_MS = 6_000L

/**
         * Longest the ramp will wait for the incoming player to actually start playing. Bounded
         * so a track that is buffering (or was starved of focus) cannot wedge cleanup.
         */
        private const val AUTOMIX_PLAYBACK_WAIT_MS = 3_000L
        const val MIN_GAIN_MB = -1500 // Minimum gain in millibels (-15 dB)

        const val TAG = "MusicService"
        
        @Volatile
        var isRunning = false
            private set
    }
}
