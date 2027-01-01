package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.model.LiveDeviceTelemetry
import com.example.model.LockWidgetType
import com.example.system.LockMediaState
import com.example.system.LockNotificationItem
import com.example.system.ThermalPowerMode
import com.example.system.rememberThermalPowerMode
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.OutfitFont
import com.example.ui.theme.SwatchRosePearl
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.text.TextStyle
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Pure iOS 27 Liquid Glass live music player card.
 * Swipe down (or tap the top glass handle) to collapse directly into the bottom Mini Capsule song menu.
 * Progress ticks ONLY when media is actively playing AND app is in STARTED state (zero idle battery drain).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorOsMusicCard(
    media: LockMediaState,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenApp: () -> Unit,
    onOpenOutput: () -> Unit,
    onMinimizeToCapsule: () -> Unit,
    onExpandFullscreen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val minimizeThresholdPx = with(density) { 46.dp.toPx() }
    val minimizeCd = stringResource(R.string.cd_minimize_music)
    val latestOnMinimize by rememberUpdatedState(onMinimizeToCapsule)

    var displayPosMs by remember(media.title, media.positionMs, media.isPlaying) {
        mutableLongStateOf(media.currentPositionMs())
    }
    var isSeeking by remember { mutableStateOf(false) }
    var rawDragY by remember { mutableFloatStateOf(0f) }

    val animatedDragY by animateFloatAsState(
        targetValue = rawDragY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "music_swipe_down_y"
    )
    val dragScale = (1f - (animatedDragY / 680f).coerceIn(0f, 0.08f))
    val dragAlpha = (1f - (animatedDragY / 360f).coerceIn(0f, 0.42f))

    LaunchedEffect(media.isPlaying, media.updatedAtElapsedMs, media.durationMs, isSeeking, lifecycleOwner) {
        if (!media.isPlaying || media.durationMs <= 0L || isSeeking) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                displayPosMs = media.currentPositionMs()
                delay(1000L)
            }
        }
    }

    val safeDuration = media.durationMs.coerceAtLeast(0L)
    val fraction = if (safeDuration > 0L) (displayPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f) else 0f
    val cardShape = RoundedCornerShape(26.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = animatedDragY.coerceAtLeast(0f)
                scaleX = dragScale
                scaleY = dragScale
                alpha = dragAlpha
            }
            .liquidGlassSurface(
                shape = cardShape,
                tintColor = Color(0xFF28224A),
                darkFrost = true,
                fillOpacity = 0.42f,
                borderOpacity = 0.56f,
                cornerRadiusHint = 26.dp,
                borderWidth = 0.85.dp
            )
            .pointerInput(Unit) {
                var dragSum = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragSum = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        if (dragAmount > 0f || dragSum > 0f) {
                            change.consume()
                            dragSum = (dragSum + dragAmount).coerceIn(0f, 220f)
                            rawDragY = dragSum
                        }
                    },
                    onDragEnd = {
                        if (dragSum >= minimizeThresholdPx) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rawDragY = 0f
                            latestOnMinimize()
                        } else {
                            rawDragY = 0f
                        }
                    },
                    onDragCancel = { rawDragY = 0f }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp)
            .testTag("music_player_card")
    ) {
        val expandFullscreenCd = stringResource(R.string.cd_expand_fullscreen_music)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.34f), RoundedCornerShape(12.dp))
                    .semantics {
                        if (onExpandFullscreen != null) contentDescription = expandFullscreenCd
                    }
                    .clickable(onClick = { onExpandFullscreen?.invoke() ?: onOpenApp() })
                    .testTag("music_album_art_expand"),
                contentAlignment = Alignment.Center
            ) {
                val art = media.albumArt
                if (art != null && !art.isRecycled) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(48.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenApp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = media.title,
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .basicMarquee(iterations = 2, repeatDelayMillis = 2200)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    // Real source music app icon badge (rounded-square ColorOS 17 style)
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color.White.copy(alpha = 0.18f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.38f), RoundedCornerShape(7.dp))
                            .clickable(onClick = onOpenApp)
                            .testTag("music_source_app_icon"),
                        contentAlignment = Alignment.Center
                    ) {
                        val appIcon = media.appIcon
                        if (appIcon != null && !appIcon.isRecycled) {
                            Image(
                                bitmap = appIcon.asImageBitmap(),
                                contentDescription = media.appLabel.ifBlank { "Music app" },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(26.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = media.appLabel.ifBlank { "Music app" },
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                val subtitle = buildString {
                    if (media.artist.isNotBlank()) append(media.artist)
                    if (media.album.isNotBlank()) {
                        if (isNotEmpty()) append(", ")
                        append(media.album)
                    }
                }.ifBlank { media.appLabel }
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.78f),
                    fontFamily = OutfitFont,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // ColorOS 17 compact timeline row with inline tabular timestamps & Android 17 Expressive wavy seek bar
        if (safeDuration > 0L) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = formatDurationMs(displayPosMs),
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    color = Color.White.copy(alpha = 0.78f),
                    fontFamily = OutfitFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Android17WavySeekBar(
                    fraction = fraction,
                    isPlaying = media.isPlaying,
                    onSeekChange = { f ->
                        isSeeking = true
                        displayPosMs = (f * safeDuration).toLong()
                    },
                    onSeekFinished = { f ->
                        val target = (f * safeDuration).toLong()
                        displayPosMs = target
                        isSeeking = false
                        onSeek(target)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("music_seek_slider")
                )
                Text(
                    text = formatDurationMs(safeDuration),
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    color = Color.White.copy(alpha = 0.78f),
                    fontFamily = OutfitFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        } else {
            Spacer(modifier = Modifier.height(6.dp))
        }

        // ColorOS 17 balanced transport row: Minimize (left) · Prev · Frosted White Play/Pause · Next · Output/Headphones (right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onMinimizeToCapsule()
                },
                modifier = Modifier
                    .semantics { contentDescription = minimizeCd }
                    .testTag("music_minimize_handle")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(22.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(onClick = onPrev, modifier = Modifier.testTag("music_prev_button")) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_prev_track),
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .padding(2.dp)
                        .shadow(10.dp, CircleShape, ambientColor = Color.White.copy(alpha = 0.28f))
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.90f))
                        .clickable(onClick = onPlayPause)
                        .testTag("music_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color(0xFF191628),
                        modifier = Modifier.size(26.dp)
                    )
                }

                IconButton(onClick = onNext, modifier = Modifier.testTag("music_next_button")) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            IconButton(
                onClick = onOpenOutput,
                modifier = Modifier.testTag("music_output_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = stringResource(R.string.cd_audio_output),
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

/**
 * Modern Android 17 / Material 3 Expressive wavy media seek bar:
 * - Animated sine-wave played track that smoothly flattens when paused or dragging
 * - Clean gap around a vertical pill thumb that subtly grows while seeking
 * - Straight translucent unplayed track
 * - Battery-safe: advances animation frames ONLY while actively playing, visible (STARTED), and Power Saver OFF
 */
@Composable
fun Android17WavySeekBar(
    fraction: Float,
    isPlaying: Boolean,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White,
    inactiveColor: Color = Color.White.copy(alpha = 0.28f)
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val powerMode by rememberThermalPowerMode()
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(fraction.coerceIn(0f, 1f)) }
    val phaseState = remember { mutableFloatStateOf(0f) }

    val latestOnSeekChange by rememberUpdatedState(onSeekChange)
    val latestOnSeekFinished by rememberUpdatedState(onSeekFinished)

    val animateWave = isPlaying && !isDragging && powerMode != ThermalPowerMode.CRITICAL
    val minFrameGapNs = if (powerMode == ThermalPowerMode.CONSERVE) 31_000_000L else 14_000_000L
    LaunchedEffect(animateWave, minFrameGapNs, lifecycleOwner) {
        if (!animateWave) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastTickNanos = 0L
            while (true) {
                withFrameNanos { nanos ->
                    if (lastTickNanos == 0L) {
                        lastTickNanos = nanos
                    } else {
                        val elapsedNs = nanos - lastTickNanos
                        if (elapsedNs >= minFrameGapNs) {
                            val dtSec = (elapsedNs.coerceAtMost(80_000_000L)) / 1_000_000_000f
                            phaseState.floatValue = (phaseState.floatValue + dtSec * 4.4f) % (2f * PI.toFloat())
                            lastTickNanos = nanos
                        }
                    }
                }
            }
        }
    }

    val displayFraction = (if (isDragging) dragFraction else fraction).coerceIn(0f, 1f)
    val waveAmplitudeScale by animateFloatAsState(
        targetValue = if (isPlaying && !isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "a17_wave_amp"
    )
    val thumbWidthDp by animateFloatAsState(
        targetValue = if (isDragging) 5.2f else 4.0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "a17_thumb_w"
    )
    val thumbHeightDp by animateFloatAsState(
        targetValue = if (isDragging) 20f else 15f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
        label = "a17_thumb_h"
    )
    val wavePath = remember { Path() }

    Box(
        modifier = modifier
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val pad = 6.dp.toPx()
                    val usable = (w - pad * 2f).coerceAtLeast(1f)
                    val target = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                    dragFraction = target
                    latestOnSeekFinished(target)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val pad = 6.dp.toPx()
                        val usable = (w - pad * 2f).coerceAtLeast(1f)
                        val target = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                        dragFraction = target
                        latestOnSeekChange(target)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val pad = 6.dp.toPx()
                        val usable = (w - pad * 2f).coerceAtLeast(1f)
                        val target = ((change.position.x - pad) / usable).coerceIn(0f, 1f)
                        dragFraction = target
                        latestOnSeekChange(target)
                    },
                    onDragEnd = {
                        val finalTarget = dragFraction
                        isDragging = false
                        latestOnSeekFinished(finalTarget)
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val h = size.height
            val w = size.width
            val cy = h * 0.5f
            val hPad = 6.dp.toPx()
            val usableW = (w - hPad * 2f).coerceAtLeast(1f)
            val trackStroke = 3.4.dp.toPx()
            val thumbW = thumbWidthDp.dp.toPx()
            val thumbH = thumbHeightDp.dp.toPx()
            val thumbGap = 5.5.dp.toPx() + thumbW * 0.5f
            val thumbX = (hPad + usableW * displayFraction).coerceIn(hPad, w - hPad)

            // 1. Played track: smooth animated Android 17 sine wave (draw-phase-only reads -> zero recompositions)
            val playedEndX = (thumbX - thumbGap).coerceAtLeast(hPad)
            if (playedEndX > hPad + 1f) {
                val wavelengthPx = 24.dp.toPx()
                val twoPiOverWave = (2f * PI.toFloat()) / wavelengthPx
                val amplitudePx = 2.7.dp.toPx() * waveAmplitudeScale
                val stepPx = if (powerMode == ThermalPowerMode.CONSERVE) 3.6.dp.toPx() else 2.2.dp.toPx()
                val edgeFadePx = 10.dp.toPx()
                val phase = phaseState.floatValue
                wavePath.reset()
                var x = hPad
                val firstY = if (amplitudePx > 0.05f) {
                    cy + sin((x - hPad) * twoPiOverWave - phase) * amplitudePx
                } else {
                    cy
                }
                wavePath.moveTo(x, firstY)
                if (amplitudePx > 0.05f) {
                    while (x < playedEndX) {
                        x = (x + stepPx).coerceAtMost(playedEndX)
                        // Subtle amplitude taper near start/thumb for ultra-clean rounded joins
                        val edgeFade = minOf((x - hPad) / edgeFadePx, (playedEndX - x) / edgeFadePx, 1f).coerceIn(0f, 1f)
                        val y = cy + sin((x - hPad) * twoPiOverWave - phase) * amplitudePx * edgeFade
                        wavePath.lineTo(x, y)
                    }
                } else {
                    wavePath.lineTo(playedEndX, cy)
                }
                drawPath(
                    path = wavePath,
                    color = activeColor.copy(alpha = 0.96f),
                    style = Stroke(width = trackStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // 2. Unplayed straight track with crisp gap past the pill thumb
            val unplayedStartX = (thumbX + thumbGap).coerceAtMost(w - hPad)
            if (unplayedStartX < w - hPad - 1f) {
                drawLine(
                    color = inactiveColor,
                    start = Offset(unplayedStartX, cy),
                    end = Offset(w - hPad, cy),
                    strokeWidth = trackStroke * 0.92f,
                    cap = StrokeCap.Round
                )
            }

            // 3. Android 17 Expressive vertical rounded pill thumb
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(thumbX - thumbW * 0.5f, cy - thumbH * 0.5f),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbW * 0.5f, thumbW * 0.5f)
            )
        }
    }
}

private fun formatRelativeNotificationTime(postTimeMs: Long, justNowLabel: String): String {
    if (postTimeMs <= 0L) return justNowLabel
    val diffMs = (System.currentTimeMillis() - postTimeMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    return when {
        minutes < 1L -> justNowLabel
        minutes < 60L -> "${minutes}m"
        minutes < 1_440L -> "${minutes / 60L}h"
        else -> "${minutes / 1_440L}d"
    }
}

/**
 * Live hardware Flashlight glass card matching ColorOS 17 middle panel.
 * Displayed strictly when the real device torch is turned ON (zero mock state).
 */
@Composable
fun ColorOsTorchLiveCard(
    onTurnOff: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(24.dp)
    val turnOffCd = stringResource(R.string.cd_turn_off_torch)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = cardShape,
                tintColor = Color(0xFF28224A),
                darkFrost = true,
                fillOpacity = 0.40f,
                borderOpacity = 0.52f,
                cornerRadiusHint = 24.dp,
                borderWidth = 0.85.dp
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("coloros_torch_live_card"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FlashlightOn,
                contentDescription = stringResource(R.string.label_torch_title),
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.label_torch_on),
                color = Color.White,
                fontFamily = OutfitFont,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = stringResource(R.string.label_torch_title),
                color = Color.White.copy(alpha = 0.72f),
                fontFamily = OutfitFont,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
        IconButton(
            onClick = onTurnOff,
            modifier = Modifier
                .semantics { contentDescription = turnOffCd }
                .testTag("coloros_torch_power_button")
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.42f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * ColorOS 17 translucent frosted glass notification cards.
 * Displays up to 2 crisp real notifications cleanly separated, with real relative timestamps
 * ("Just now", "4m", "2h") and a frosted summary pill when additional notifications exist.
 * Powered strictly by real NotificationMediaHub items — never fake/mock cards.
 */
@Composable
fun ColorOsNotificationCardStack(
    notifications: List<LockNotificationItem>,
    totalNotifCount: Int,
    onOpenNotification: (LockNotificationItem) -> Unit,
    onOpenAllSheet: () -> Unit,
    modifier: Modifier = Modifier,
    onCollapse: (() -> Unit)? = null
) {
    if (notifications.isEmpty()) return
    val visibleItems = notifications.take(2)
    val visibleCountSum = visibleItems.sumOf { it.count }
    val remainingApps = notifications.drop(visibleItems.size).map { it.appLabel.ifBlank { it.packageName } }.distinct()
    val remainingCount = (totalNotifCount - visibleCountSum).coerceAtLeast(notifications.size - visibleItems.size)
    val cardShape = RoundedCornerShape(24.dp)
    val collapseCd = stringResource(R.string.cd_collapse_notifications)
    val justNowLabel = stringResource(R.string.label_just_now)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("coloros_notification_card_stack"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        visibleItems.forEachIndexed { index, item ->
            val relativeTime = remember(item.postTime, justNowLabel) {
                formatRelativeNotificationTime(item.postTime, justNowLabel)
            }
            val isFirst = index == 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = cardShape,
                        tintColor = if (isFirst) Color(0xFF28224A) else Color(0xFF332D46),
                        darkFrost = true,
                        fillOpacity = if (isFirst) 0.40f else 0.34f,
                        borderOpacity = 0.50f,
                        cornerRadiusHint = 24.dp,
                        borderWidth = 0.85.dp
                    )
                    .clickable {
                        if (item.contentIntent != null) {
                            onOpenNotification(item)
                        } else {
                            onOpenAllSheet()
                        }
                    }
                    .padding(start = 14.dp, end = if (isFirst && onCollapse != null) 4.dp else 14.dp, top = 12.dp, bottom = 12.dp)
                    .testTag(if (isFirst) "coloros_notification_front_card" else "coloros_notification_second_card"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val iconBmp = item.appIcon
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (iconBmp != null && !iconBmp.isRecycled) {
                        Image(
                            bitmap = iconBmp.asImageBitmap(),
                            contentDescription = item.appLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(40.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = item.appLabel,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.appLabel.ifBlank { item.title },
                            color = Color.White.copy(alpha = 0.84f),
                            fontFamily = OutfitFont,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = relativeTime,
                            color = Color.White.copy(alpha = 0.68f),
                            fontFamily = OutfitFont,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = item.title.ifBlank { item.appLabel },
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )
                    val body = item.text.trim()
                    if (body.isNotEmpty() && body != item.title.trim()) {
                        Text(
                            text = body,
                            color = Color.White.copy(alpha = 0.78f),
                            fontFamily = OutfitFont,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 15.5.sp
                        )
                    }
                }
                if (isFirst && onCollapse != null) {
                    IconButton(
                        onClick = onCollapse,
                        modifier = Modifier
                            .semantics { contentDescription = collapseCd }
                            .testTag("coloros_notification_collapse")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Translucent frosted summary pill below stack when additional notifications exist
        if (remainingCount > 0 && remainingApps.isNotEmpty()) {
            val appSummary = remainingApps.take(2).joinToString(" and ")
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .heightIn(min = 32.dp)
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        tintColor = Color(0xFF28224A),
                        darkFrost = true,
                        fillOpacity = 0.32f,
                        borderOpacity = 0.38f,
                        cornerRadiusHint = 16.dp,
                        borderWidth = 0.7.dp,
                        drawTopArc = false
                    )
                    .clickable(onClick = onOpenAllSheet)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("coloros_notification_more_pill"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.label_more_notifications, remainingCount, appSummary),
                    color = Color.White.copy(alpha = 0.86f),
                    fontFamily = OutfitFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private enum class MiniCapsuleMode {
    MUSIC,
    NOTIFICATION,
    ALARM
}

/**
 * ColorOS 16 Live Space Mini Capsule centered between Flashlight & Camera.
 * - Shows curved translucent stack-bracket arcs `(` and `)` on the outer pill edges whenever
 *   multiple live activities (Music, Notifications, Next Alarm) are queued behind it.
 * - Fluid horizontal spring carousel switching on swipe left/right or right-side badge tap.
 * - Uses only real system data (MediaSession, NotificationListener, AlarmManager).
 */
@Composable
fun LiquidGlassMiniCapsule(
    minimizedMedia: LockMediaState?,
    latestNotif: LockNotificationItem?,
    totalNotifCount: Int,
    preferNotification: Boolean,
    onToggleMode: (Boolean) -> Unit,
    onExpandMusic: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenNotifications: () -> Unit,
    nextAlarmLabel: String? = null,
    onOpenAlarm: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hasMusic = minimizedMedia != null
    val hasNotif = latestNotif != null
    val hasAlarm = !nextAlarmLabel.isNullOrBlank()
    val availableModes = remember(hasMusic, hasNotif, hasAlarm) {
        buildList {
            if (hasMusic) add(MiniCapsuleMode.MUSIC)
            if (hasNotif) add(MiniCapsuleMode.NOTIFICATION)
            if (hasAlarm) add(MiniCapsuleMode.ALARM)
        }
    }
    if (availableModes.isEmpty()) return

    var alarmFocused by remember { mutableStateOf(false) }
    LaunchedEffect(hasAlarm) {
        if (!hasAlarm) alarmFocused = false
    }

    val activeMode = when {
        alarmFocused && hasAlarm -> MiniCapsuleMode.ALARM
        preferNotification && hasNotif -> MiniCapsuleMode.NOTIFICATION
        hasMusic -> MiniCapsuleMode.MUSIC
        hasNotif -> MiniCapsuleMode.NOTIFICATION
        else -> MiniCapsuleMode.ALARM
    }

    val currentIndex = availableModes.indexOf(activeMode).coerceAtLeast(0)
    val canSwitch = availableModes.size > 1
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeSwitchPx = with(density) { 26.dp.toPx() }
    val swipeExpandPx = with(density) { 26.dp.toPx() }
    val latestOnToggle by rememberUpdatedState(onToggleMode)
    val latestOnExpand by rememberUpdatedState(onExpandMusic)
    val latestModes by rememberUpdatedState(availableModes)
    val latestIndex by rememberUpdatedState(currentIndex)
    val expandCd = stringResource(R.string.cd_expand_music)

    fun switchToMode(target: MiniCapsuleMode) {
        when (target) {
            MiniCapsuleMode.MUSIC -> {
                alarmFocused = false
                latestOnToggle(false)
            }
            MiniCapsuleMode.NOTIFICATION -> {
                alarmFocused = false
                latestOnToggle(true)
            }
            MiniCapsuleMode.ALARM -> {
                alarmFocused = true
            }
        }
    }

    fun cycleMode(step: Int) {
        val list = latestModes
        if (list.size <= 1) return
        val nextIdx = (latestIndex + step + list.size) % list.size
        switchToMode(list[nextIdx])
    }

    val bracketReserve = if (canSwitch) 10.dp else 0.dp

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            contentAlignment = Alignment.Center
        ) {
            // ColorOS 16 signature curved translucent stack-bracket arcs `(` and `)` on outer edges
            if (canSwitch) {
                val hasThreeOrMore = availableModes.size >= 3
                Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                    val strokePx = 1.6.dp.toPx()
                    val arcWidth = 10.dp.toPx()
                    val verticalInset = 9.dp.toPx()
                    val arcHeight = size.height - verticalInset * 2f

                    // Inner left bracket `(`
                    drawArc(
                        color = Color.White.copy(alpha = 0.56f),
                        startAngle = 112f,
                        sweepAngle = 136f,
                        useCenter = false,
                        topLeft = Offset(2.dp.toPx(), verticalInset),
                        size = Size(arcWidth, arcHeight),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    // Inner right bracket `)`
                    drawArc(
                        color = Color.White.copy(alpha = 0.56f),
                        startAngle = -68f,
                        sweepAngle = 136f,
                        useCenter = false,
                        topLeft = Offset(size.width - arcWidth - 2.dp.toPx(), verticalInset),
                        size = Size(arcWidth, arcHeight),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    if (hasThreeOrMore) {
                        val outerInset = 13.dp.toPx()
                        val outerH = size.height - outerInset * 2f
                        drawArc(
                            color = Color.White.copy(alpha = 0.30f),
                            startAngle = 118f,
                            sweepAngle = 124f,
                            useCenter = false,
                            topLeft = Offset(-2.dp.toPx(), outerInset),
                            size = Size(arcWidth, outerH),
                            style = Stroke(width = strokePx * 0.9f, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = Color.White.copy(alpha = 0.30f),
                            startAngle = -62f,
                            sweepAngle = 124f,
                            useCenter = false,
                            topLeft = Offset(size.width - arcWidth + 2.dp.toPx(), outerInset),
                            size = Size(arcWidth, outerH),
                            style = Stroke(width = strokePx * 0.9f, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = bracketReserve)
                    .height(54.dp)
                    .liquidGlassSurface(
                        shape = CircleShape,
                        fillOpacity = 0.14f,
                        borderOpacity = 0.90f,
                        cornerRadiusHint = 27.dp
                    )
                    .pointerInput(canSwitch) {
                        if (!canSwitch) return@pointerInput
                        var dragX = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dragX = 0f },
                            onHorizontalDrag = { _, amount -> dragX += amount },
                            onDragEnd = {
                                if (abs(dragX) >= swipeSwitchPx) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    cycleMode(if (dragX < 0f) 1 else -1)
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        var dragY = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragY = 0f },
                            onVerticalDrag = { _, amount -> dragY += amount },
                            onDragEnd = {
                                if (dragY <= -swipeExpandPx && activeMode == MiniCapsuleMode.MUSIC) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    latestOnExpand()
                                }
                            }
                        )
                    }
                    .testTag(
                        when (activeMode) {
                            MiniCapsuleMode.MUSIC -> "mini_capsule_music"
                            MiniCapsuleMode.NOTIFICATION -> "live_notification_pill"
                            MiniCapsuleMode.ALARM -> "mini_capsule_alarm"
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = activeMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(CircleShape),
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val enterSlide = slideInHorizontally(
                            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
                        ) { if (forward) it / 2 else -it / 2 }
                        val exitSlide = slideOutHorizontally(
                            animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                        ) { if (forward) -it / 2 else it / 2 }
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)) + enterSlide) togetherWith
                            (fadeOut(tween(130)) + scaleOut(targetScale = 0.94f, animationSpec = tween(160)) + exitSlide)
                    },
                    label = "mini_capsule_content"
                ) { mode ->
                    when (mode) {
                        MiniCapsuleMode.MUSIC -> if (minimizedMedia != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .padding(start = 9.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics { contentDescription = expandCd }
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = onExpandMusic
                                        )
                                        .padding(end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Concentric CircleShape matches the 27dp capsule endcap (27 - 18 = 9dp exact inset)
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.16f))
                                            .border(0.8.dp, Color.White.copy(alpha = 0.48f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val art = minimizedMedia.albumArt ?: minimizedMedia.appIcon
                                        if (art != null && !art.isRecycled) {
                                            Image(
                                                bitmap = art.asImageBitmap(),
                                                contentDescription = minimizedMedia.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(36.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.MusicNote,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = minimizedMedia.title,
                                            color = Color.White,
                                            fontFamily = OutfitFont,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            modifier = Modifier.basicMarquee(iterations = 2, repeatDelayMillis = 2200)
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            MiniEqualizerBars(isPlaying = minimizedMedia.isPlaying)
                                            Text(
                                                text = minimizedMedia.artist.ifBlank { minimizedMedia.appLabel },
                                                color = Color.White.copy(alpha = 0.72f),
                                                fontFamily = OutfitFont,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onPlayPause)
                                            .testTag("mini_capsule_play_pause"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (minimizedMedia.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = stringResource(R.string.cd_play_pause),
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    if (canSwitch) {
                                        val nextTarget = availableModes[(availableModes.indexOf(MiniCapsuleMode.MUSIC) + 1) % availableModes.size]
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .clickable { switchToMode(nextTarget) }
                                                .testTag("mini_capsule_to_notif"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.22f))
                                                    .border(0.7.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (nextTarget == MiniCapsuleMode.ALARM) Icons.Rounded.Alarm else Icons.Rounded.Notifications,
                                                    contentDescription = stringResource(
                                                        if (nextTarget == MiniCapsuleMode.ALARM) R.string.cd_switch_capsule_alarm else R.string.cd_switch_capsule_notif
                                                    ),
                                                    tint = SwatchRosePearl,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .clickable(onClick = onNext)
                                                .testTag("mini_capsule_next"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.SkipNext,
                                                contentDescription = stringResource(R.string.cd_next_track),
                                                tint = Color.White.copy(alpha = 0.90f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        MiniCapsuleMode.NOTIFICATION -> if (latestNotif != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .padding(start = 9.dp, end = if (canSwitch) 6.dp else 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = onOpenNotifications
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f))
                                            .border(0.8.dp, Color.White.copy(alpha = 0.48f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val bmp = latestNotif.appIcon
                                        if (bmp != null && !bmp.isRecycled) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = latestNotif.appLabel,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(36.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Notifications,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = latestNotif.appLabel,
                                            color = Color.White,
                                            fontFamily = OutfitFont,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val countLabel = if (totalNotifCount == 1) {
                                            "1 notification"
                                        } else {
                                            "$totalNotifCount notifications"
                                        }
                                        Text(
                                            text = countLabel,
                                            color = Color.White.copy(alpha = 0.80f),
                                            fontFamily = OutfitFont,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }

                                if (canSwitch) {
                                    val nextTarget = availableModes[(availableModes.indexOf(MiniCapsuleMode.NOTIFICATION) + 1) % availableModes.size]
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable { switchToMode(nextTarget) }
                                            .testTag("mini_capsule_to_music"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.22f))
                                                .border(0.8.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (nextTarget == MiniCapsuleMode.MUSIC && minimizedMedia != null) {
                                                val art = minimizedMedia.albumArt ?: minimizedMedia.appIcon
                                                if (art != null && !art.isRecycled) {
                                                    Image(
                                                        bitmap = art.asImageBitmap(),
                                                        contentDescription = stringResource(R.string.cd_switch_capsule_music),
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .size(26.dp)
                                                            .clip(CircleShape)
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Rounded.MusicNote,
                                                        contentDescription = stringResource(R.string.cd_switch_capsule_music),
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.Alarm,
                                                    contentDescription = stringResource(R.string.cd_switch_capsule_alarm),
                                                    tint = SwatchRosePearl,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        MiniCapsuleMode.ALARM -> if (hasAlarm) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .padding(start = 9.dp, end = if (canSwitch) 6.dp else 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = onOpenAlarm
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x55FF9F0A))
                                            .border(0.8.dp, Color(0x99FFD599), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Alarm,
                                            contentDescription = stringResource(R.string.label_next_alarm_live),
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = stringResource(R.string.label_next_alarm_live),
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontFamily = OutfitFont,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = nextAlarmLabel.orEmpty(),
                                            color = Color.White,
                                            fontFamily = OutfitFont,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (canSwitch) {
                                    val nextTarget = availableModes[(availableModes.indexOf(MiniCapsuleMode.ALARM) + 1) % availableModes.size]
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .clickable { switchToMode(nextTarget) }
                                            .testTag("mini_capsule_from_alarm"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.22f))
                                                .border(0.8.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (nextTarget == MiniCapsuleMode.MUSIC) Icons.Rounded.MusicNote else Icons.Rounded.Notifications,
                                                contentDescription = stringResource(
                                                    if (nextTarget == MiniCapsuleMode.MUSIC) R.string.cd_switch_capsule_music else R.string.cd_switch_capsule_notif
                                                ),
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tiny pill indicator dots reflecting all active Live Space activities
        if (canSwitch) {
            Spacer(modifier = Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                availableModes.forEach { mode ->
                    val isCurrent = mode == activeMode
                    Box(
                        modifier = Modifier
                            .size(width = if (isCurrent) 10.dp else 4.dp, height = 3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (isCurrent) 0.90f else 0.34f))
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniEqualizerBars(isPlaying: Boolean) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val powerMode by rememberThermalPowerMode()
    val phaseState = remember { mutableFloatStateOf(0f) }

    val animateBars = isPlaying && powerMode != ThermalPowerMode.CRITICAL
    val minFrameGapNs = if (powerMode == ThermalPowerMode.CONSERVE) 40_000_000L else 22_000_000L
    LaunchedEffect(animateBars, minFrameGapNs, lifecycleOwner) {
        if (!animateBars) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastTickNanos = 0L
            while (true) {
                withFrameNanos { nanos ->
                    if (lastTickNanos == 0L) {
                        lastTickNanos = nanos
                    } else {
                        val elapsedNs = nanos - lastTickNanos
                        if (elapsedNs >= minFrameGapNs) {
                            val dtSec = (elapsedNs.coerceAtMost(90_000_000L)) / 1_000_000_000f
                            phaseState.floatValue = (phaseState.floatValue + dtSec * 5.2f) % (2f * PI.toFloat())
                            lastTickNanos = nanos
                        }
                    }
                }
            }
        }
    }

    val barColor = if (isPlaying) SwatchRosePearl else Color.White.copy(alpha = 0.55f)
    Canvas(modifier = Modifier.size(width = 9.dp, height = 9.dp)) {
        val barW = 2.dp.toPx()
        val gap = 1.5.dp.toPx()
        val h = size.height
        val corner = CornerRadius(barW * 0.5f, barW * 0.5f)
        val p = phaseState.floatValue

        for (i in 0 until 3) {
            val frac = if (isPlaying) {
                0.30f + 0.70f * ((sin(p + i * 2.1f) + 1f) * 0.5f)
            } else {
                0.34f
            }
            val barH = (h * frac).coerceAtLeast(2.5.dp.toPx())
            val x = i * (barW + gap)
            val y = (h - barH) * 0.5f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = corner
            )
        }
    }
}

/**
 * Pure iOS 27 Liquid Glass rounded-square widget tile (replaces flat frosted fills).
 */
@Composable
fun ColorOsSquircleWidgetTile(
    widget: LockWidgetType,
    telemetry: LiveDeviceTelemetry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(74.dp)
            .liquidGlassSurface(
                shape = RoundedCornerShape(24.dp),
                fillOpacity = 0.13f,
                borderOpacity = 0.88f,
                cornerRadiusHint = 24.dp
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag("squircle_widget_${widget.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        val iconTint = when {
            widget == LockWidgetType.BATTERY && telemetry.isCharging -> ActiveGreen
            widget == LockWidgetType.NETWORK && telemetry.isConnected -> Color.White
            else -> Color.White.copy(alpha = 0.96f)
        }
        Icon(
            imageVector = widgetIconFor(widget, telemetry),
            contentDescription = widget.title,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = when (widget) {
                LockWidgetType.BATTERY -> "${telemetry.batteryPercent}%"
                LockWidgetType.STORAGE -> "Device"
                LockWidgetType.NEXT_ALARM -> telemetry.nextAlarmLabel ?: "Alarm"
                LockWidgetType.CALCULATOR -> "Calc"
                else -> widgetValueText(widget, telemetry)
            },
            color = Color.White.copy(alpha = 0.96f),
            fontFamily = OutfitFont,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NotificationsSheet(
    notifications: List<LockNotificationItem>,
    hasAccess: Boolean,
    isListenerConnected: Boolean = true,
    onOpenItem: (LockNotificationItem) -> Unit,
    onGrantAccess: () -> Unit,
    onReconnect: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSheetContainer(
        modifier = modifier
            .heightIn(max = 460.dp)
            .testTag("notifications_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.label_notifications),
                    color = Color.White,
                    fontFamily = OutfitFont,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_notifications_sheet")) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_sheet),
                        tint = Color.White
                    )
                }
            }

            if (!hasAccess) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            darkFrost = true,
                            fillOpacity = 0.24f,
                            borderOpacity = 0.62f,
                            cornerRadiusHint = 22.dp
                        )
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = SwatchRosePearl,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.label_notif_music_desc),
                        color = Color.White.copy(alpha = 0.88f),
                        fontFamily = OutfitFont,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassPillButton(
                        text = stringResource(R.string.label_grant_notif_access),
                        onClick = onGrantAccess,
                        testTag = "grant_notif_access_btn"
                    )
                }
            } else if (notifications.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isListenerConnected) {
                            stringResource(R.string.label_no_notifications)
                        } else {
                            stringResource(R.string.label_notif_reconnecting)
                        },
                        color = Color.White.copy(alpha = 0.78f),
                        fontFamily = OutfitFont,
                        fontSize = 14.sp
                    )
                    if (!isListenerConnected) {
                        GlassPillButton(
                            text = stringResource(R.string.label_reconnect_notif),
                            onClick = onReconnect,
                            testTag = "reconnect_notif_listener_btn"
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications, key = { it.key }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    fadeInSpec = tween(220),
                                    placementSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
                                    fadeOutSpec = tween(160)
                                )
                                .liquidGlassSurface(
                                    shape = RoundedCornerShape(20.dp),
                                    fillOpacity = 0.16f,
                                    borderOpacity = 0.56f,
                                    cornerRadiusHint = 20.dp
                                )
                                .clickable { onOpenItem(item) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .border(0.7.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                val bmp = item.appIcon
                                if (bmp != null && !bmp.isRecycled) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = item.appLabel,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(38.dp)
                                    )
                                } else {
                                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = Color.White)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.title.ifBlank { item.appLabel },
                                        color = Color.White,
                                        fontFamily = OutfitFont,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (item.count > 1) {
                                        Text(
                                            text = "${item.count}",
                                            color = SwatchRosePearl,
                                            fontFamily = OutfitFont,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (item.text.isNotBlank()) {
                                    Text(
                                        text = item.text,
                                        color = Color.White.copy(alpha = 0.78f),
                                        fontFamily = OutfitFont,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}
