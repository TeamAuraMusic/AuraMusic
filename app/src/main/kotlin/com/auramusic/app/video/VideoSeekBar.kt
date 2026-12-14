/**
 * Auramusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.app.video

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.auramusic.app.LocalPlayerAwareWindowInsets
import com.auramusic.app.R
import com.auramusic.app.constants.SubtitleLanguageKey
import com.auramusic.app.constants.SubtitlesEnabledKey
import com.auramusic.app.constants.VideoCodec
import com.auramusic.app.constants.VideoQuality
import com.auramusic.app.subtitles.SubtitleLanguageOptions
import com.auramusic.app.ui.component.BottomSheetMenu
import com.auramusic.app.ui.component.ChannelAvatarStack
import com.auramusic.app.ui.component.ChannelPickerDialog
import com.auramusic.app.ui.component.MenuState
import com.auramusic.app.ui.menu.YouTubeVideoMenu
import com.auramusic.app.utils.AuraPlayerUtils
import com.auramusic.app.video.VideoDownloadStore
import com.auramusic.app.utils.linkifiedText
import com.auramusic.app.utils.rememberPreference
import com.auramusic.app.video.VideoPlaybackManager.CommentItem
import com.auramusic.app.video.VideoPlaybackManager.RecommendationItem
import com.auramusic.innertube.YouTube
import com.auramusic.innertube.models.PlaylistItem
import com.auramusic.innertube.models.Thumbnail
import com.auramusic.innertube.models.YouTubeVideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Slim progress bar: a thin track with a small thumb that can be
 * tapped or dragged to seek. While it is being dragged the track thickens and the
 * thumb grows a halo, so the control under the finger is plainly the one moving.
 */
@Composable
internal fun SlimSeekBar(
    positionMs: () -> Long,
    durationMs: () -> Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    chapters: List<com.auramusic.innertube.VideoChapters.Chapter> = emptyList(),
    sponsorSegments: List<com.auramusic.app.sponsorblock.SeekBarSegment> = emptyList(),
) {
    var scrub by remember { mutableFloatStateOf(-1f) }
    val trackWidthPx = remember { mutableIntStateOf(0) }
    // Sized off the composition: the track width only changes on rotation or resize, and the
    // thumb reads it in the draw phase rather than recomposing on every progress tick.
    // Rounded to whole seconds so a second-long position tick does not invalidate this bar on
    // every publish. At a visible thumb size the sub-second movement is not perceptible, and
    // the thumb still tracks smoothly because scrubbing overrides with a continuous value.
    val positionSeconds = remember { derivedStateOf { positionMs() / 1000L } }.value
    val durationSeconds = remember { derivedStateOf { (durationMs() / 1000L).toFloat().coerceAtLeast(1f) } }.value
    // Scrub, seek and preview positions are all milliseconds.
    val durationMsF = durationSeconds * 1000f
    val effective = if (scrub >= 0f) scrub else positionSeconds * 1000f
    val progress = (effective / durationMsF).coerceIn(0f, 1f)

    val scrubbing = scrub >= 0f
    val trackHeight by animateDpAsState(
        targetValue = if (scrubbing) 6.dp else 4.dp,
        animationSpec = tween(150),
        label = "seekTrackHeight",
    )
    val thumbSize by animateDpAsState(
        targetValue = if (scrubbing) 18.dp else 12.dp,
        animationSpec = tween(150),
        label = "seekThumbSize",
    )
    val haloSize by animateDpAsState(
        targetValue = if (scrubbing) 28.dp else 12.dp,
        animationSpec = tween(150),
        label = "seekHaloSize",
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (scrubbing) 0.3f else 0f,
        animationSpec = tween(150),
        label = "seekHaloAlpha",
    )
    val activeColor = MaterialTheme.colorScheme.primary

    // While scrubbing, what is under the finger: the chapter being moved into, and a
    // thumbnail of that moment when this video has a storyboard.
    var previewAt by remember { mutableStateOf(-1L) }

    val seekLabel = stringResource(R.string.video_seek_bar, formatTime(effective.toLong()), formatTime(durationMsF.toLong()))
    Box(
        modifier = modifier
            .height(28.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = seekLabel
                progressBarRangeInfo = ProgressBarRangeInfo(current = progress, range = 0f..1f)
            }
            .onSizeChanged { trackWidthPx.intValue = it.width }
            .pointerInput(durationSeconds) {
                detectDragGestures(
                    onDragStart = { offset ->
                        scrub = (offset.x / size.width * durationMsF).coerceIn(0f, durationMsF)
                    },
                    onDrag = { change, _ ->
                        scrub = (change.position.x / size.width * durationMsF).coerceIn(0f, durationMsF)
                        previewAt = scrub.toLong()
                        change.consume()
                    },
                    onDragEnd = {
                        scrub.takeIf { it >= 0f }?.let {
                            onSeek(it.toLong())
                            scrub = -1f
                        }
                        previewAt = -1L
                    },
                    onDragCancel = { scrub = -1f; previewAt = -1L },
                )
            }
            .pointerInput(durationSeconds) {
                detectTapGestures { offset ->
                    onSeek((offset.x / size.width * durationMsF).coerceIn(0f, durationMsF).toLong())
                }
            }
    ) {
        // Unplayed track, a touch thinner than the played part so the progress reads as
        // the stronger line.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .height(trackHeight - 1.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.28f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .align(Alignment.CenterStart)
                .height(trackHeight)
                .clip(CircleShape)
                .background(activeColor)
        )
        // SponsorBlock skip segments, drawn over the played fill as well as over the
        // unplayed line, so a segment that has been watched or skipped keeps its own
        // color instead of being covered by the fill. Tiny segments get a minimum
        // width so they stay visible, like on the desktop bar.
        sponsorSegments.forEach { segment ->
            val startFraction = segment.startProgress.coerceIn(0f, 1f)
            var endFraction = segment.endProgress.coerceIn(0f, 1f)
            if (endFraction - startFraction < 0.004f) {
                endFraction = (startFraction + 0.004f).coerceAtMost(1f)
            }
            val segmentColor = Color(segment.color)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer { translationX = trackWidthPx.intValue * startFraction }
                    .fillMaxWidth((endFraction - startFraction).coerceAtLeast(0f))
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(segmentColor),
            )
        }
        // Chapter boundaries, so the shape of the video is visible before scrubbing it.
        // Drawn as small gaps cut across the track.
        chapters.forEach { chapter ->
            if (chapter.startMs <= 0L || durationSeconds <= 0f) return@forEach
            val fraction = (chapter.startMs / (durationSeconds * 1000f)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer { translationX = (trackWidthPx.intValue * fraction) - 1.dp.toPx() }
                    .size(width = 2.dp, height = trackHeight + 2.dp)
                    .background(Color.Black.copy(alpha = 0.7f)),
            )
        }
        // Halo around the thumb, only while scrubbing.
        if (haloAlpha > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        translationX = ((trackWidthPx.intValue - thumbSize.toPx()) * progress) -
                            (haloSize - thumbSize).toPx() / 2f
                    }
                    .size(haloSize)
                    .clip(CircleShape)
                    .background(activeColor.copy(alpha = haloAlpha))
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                // Thumb-center tracks the fill edge; subtracting the thumb size
                // keeps it fully on the track from 0% to 100% instead of being
                // parked mid-bar (Center + progress offset was off by half the
                // bar width) or sliding off either end.
                //
                // Translated in the layer rather than laid out with .offset(), and
                // without the blur shadow: this moves on every progress tick, and
                // re-measuring plus re-blurring a shadow at 2Hz for a 13dp dot is
                // not a good trade.
                .graphicsLayer { translationX = ((trackWidthPx.intValue - thumbSize.toPx()) * progress) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(Color.White)
        )

        // Preview bubble, riding above the bar and following the scrubbed position.
        androidx.compose.animation.AnimatedVisibility(
            visible = previewAt >= 0L,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut(),
            // The bar is only 28dp tall; measure the bubble without that limit and let it
            // rise above the track instead of being squashed inside it.
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .wrapContentHeight(align = Alignment.Bottom, unbounded = true),
        ) {
            val at = previewAt
            val chapterTitle = com.auramusic.innertube.VideoChapters.chapterAt(chapters, at)?.title
            val previewUrl = remember(at, durationSeconds) {
                if (at < 0L || durationSeconds <= 0f) null
                else com.auramusic.innertube.VideoChapters.storyboardUrl(
                    spec = VideoPlaybackManager.uiState.value.storyboardSpec.orEmpty(),
                    timeMs = at,
                    durationMs = (durationSeconds * 1000f).toLong(),
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 30.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(4.dp),
                    ) {
                        if (previewUrl != null) {
                            AsyncImage(
                                model = previewUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(160.dp)
                                    .height(90.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        }
                        Text(
                            text = formatTime(at),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        chapterTitle?.let { title ->
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SeekHintBadge(
    hint: String,
    isForward: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "seekHint")
    val scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(300), RepeatMode.Reverse),
        label = "seekScale"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
        ) {
            Icon(
                painter = painterResource(if (isForward) R.drawable.fast_forward else R.drawable.replay),
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = Color.White
            )
        }
        Text(
            text = hint,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
internal fun SeekPreviewBadge(
    previewMs: Long,
    positionMs: Long,
    isForward: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(horizontal = 22.dp, vertical = 12.dp)
    ) {
        Text(
            text = formatTime(previewMs),
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
        )
        val deltaSec = (previewMs - positionMs) / 1000L
        if (deltaSec != 0L) {
            Text(
                text = (if (deltaSec > 0) "+" else "") + "${deltaSec}s",
                color = if (isForward) Color(0xFF8BC34A) else Color(0xFFFF8A65),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** How long the controls stay up after the last touch on the video. */
internal const val AUTO_HIDE_CONTROLS_MS = 3_000L

internal enum class DragMode { NONE, BRIGHTNESS, VOLUME, COLLAPSE }

internal data class AdjustPreview(
    val mode: DragMode,
    val fraction: Float,
)

@Composable
internal fun AdjustPreviewBadge(
    mode: DragMode,
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    val label = when (mode) {
        DragMode.BRIGHTNESS -> stringResource(R.string.video_player_brightness)
        else -> stringResource(R.string.video_player_volume)
    }
    val icon = when (mode) {
        DragMode.BRIGHTNESS -> R.drawable.contrast
        else -> R.drawable.volume_up
    }
    val level = fraction.coerceIn(0f, 1f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .width(136.dp)
            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = label,
            modifier = Modifier.size(28.dp),
            tint = Color.White,
        )
        Text(
            text = "${(level * 100).toInt()}%",
            color = Color.White,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.25f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(level)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

internal fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "$minutes:${seconds.toString().padStart(2, '0')}"
    }
}
