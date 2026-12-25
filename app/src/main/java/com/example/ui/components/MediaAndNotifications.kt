package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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
import android.os.PowerManager
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.model.LiveDeviceTelemetry
import com.example.model.LockWidgetType
import com.example.system.LockMediaState
import com.example.system.LockNotificationItem
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.OutfitFont
import com.example.ui.theme.SwatchRosePearl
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
    val cardShape = RoundedCornerShape(30.dp)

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
                darkFrost = true,
                fillOpacity = 0.20f,
                borderOpacity = 0.88f,
                cornerRadiusHint = 30.dp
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
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)
            .testTag("music_player_card")
    ) {
        // Sleek liquid glass pull-down handle (swipe down or tap to minimize to mini capsule)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .semantics { contentDescription = minimizeCd }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onMinimizeToCapsule()
                    }
                )
                .testTag("music_minimize_handle"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.50f))
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenApp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(14.dp)),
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

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.title,
                    color = Color.White,
                    fontFamily = OutfitFont,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee()
                )
                val subtitle = buildString {
                    if (media.artist.isNotBlank()) append(media.artist)
                    if (media.album.isNotBlank()) {
                        if (isNotEmpty()) append("  •  ")
                        append(media.album)
                    }
                }.ifBlank { media.appLabel }
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.72f),
                    fontFamily = OutfitFont,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Source music app icon (where the track is actively playing from)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.44f), RoundedCornerShape(9.dp))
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
                        modifier = Modifier.size(32.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = media.appLabel.ifBlank { "Music app" },
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (safeDuration > 0L) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDurationMs(displayPosMs),
                    color = Color.White.copy(alpha = 0.76f),
                    fontFamily = OutfitFont,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Slider(
                    value = fraction,
                    onValueChange = { f ->
                        isSeeking = true
                        displayPosMs = (f * safeDuration).toLong()
                    },
                    onValueChangeFinished = {
                        isSeeking = false
                        onSeek(displayPosMs)
                    },
                    thumb = {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(0.8.dp, Color(0x66DDE6FF), CircleShape)
                        )
                    },
                    track = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.24f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction.coerceIn(0.01f, 1f))
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFFE7B6BA), Color.White)
                                        )
                                    )
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(22.dp)
                        .testTag("music_seek_slider")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatDurationMs(safeDuration),
                    color = Color.White.copy(alpha = 0.76f),
                    fontFamily = OutfitFont,
                    fontSize = 11.sp
                )
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            IconButton(onClick = onPrev, modifier = Modifier.testTag("music_prev_button")) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.cd_prev_track),
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.width(20.dp))
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .liquidGlassSurface(
                        shape = CircleShape,
                        fillOpacity = 0.28f,
                        borderOpacity = 0.84f,
                        cornerRadiusHint = 26.dp
                    )
                    .clickable(onClick = onPlayPause)
                    .testTag("music_play_pause_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.width(20.dp))
            IconButton(onClick = onNext, modifier = Modifier.testTag("music_next_button")) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.cd_next_track),
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

private enum class MiniCapsuleMode {
    MUSIC,
    NOTIFICATION
}

/**
 * Shared iOS 27 pure Liquid Glass Mini Capsule sitting centered between Flashlight & Camera.
 * - When music is minimized via swipe-down, shows the compact Song Menu right here (with quick Play/Pause, Next, and swipe-up/tap to expand).
 * - When a notification is available, shows the Notification right in this exact same place (and lets the user tap a badge or swipe left/right to flip between Song Menu & Notification whenever both are active).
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
    modifier: Modifier = Modifier
) {
    val hasMusic = minimizedMedia != null
    val hasNotif = latestNotif != null
    if (!hasMusic && !hasNotif) return

    val activeMode = when {
        hasNotif && !hasMusic -> MiniCapsuleMode.NOTIFICATION
        hasMusic && !hasNotif -> MiniCapsuleMode.MUSIC
        preferNotification -> MiniCapsuleMode.NOTIFICATION
        else -> MiniCapsuleMode.MUSIC
    }
    val canSwitch = hasMusic && hasNotif
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val swipeSwitchPx = with(density) { 28.dp.toPx() }
    val swipeExpandPx = with(density) { 26.dp.toPx() }
    val latestOnToggle by rememberUpdatedState(onToggleMode)
    val latestOnExpand by rememberUpdatedState(onExpandMusic)
    val latestActiveMode by rememberUpdatedState(activeMode)
    val expandCd = stringResource(R.string.cd_expand_music)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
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
                                latestOnToggle(latestActiveMode == MiniCapsuleMode.MUSIC)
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
                            if (dragY <= -swipeExpandPx && latestActiveMode == MiniCapsuleMode.MUSIC) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnExpand()
                            }
                        }
                    )
                }
                .testTag(
                    if (activeMode == MiniCapsuleMode.MUSIC) "mini_capsule_music" else "live_notification_pill"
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
                    (fadeIn(tween(180)) + slideInVertically(tween(220)) { if (targetState == MiniCapsuleMode.NOTIFICATION) -it / 2 else it / 2 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically(tween(180)) { if (targetState == MiniCapsuleMode.NOTIFICATION) it / 2 else -it / 2 })
                },
                label = "mini_capsule_content"
            ) { mode ->
                if (mode == MiniCapsuleMode.MUSIC && minimizedMedia != null) {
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
                                    modifier = Modifier.basicMarquee()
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

                        // Compact right-aligned controls kept well clear of the left icon & title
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
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable { onToggleMode(true) }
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
                                            imageVector = Icons.Rounded.Notifications,
                                            contentDescription = stringResource(R.string.cd_switch_capsule_notif),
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
                } else if (latestNotif != null) {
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

                        if (canSwitch && minimizedMedia != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { onToggleMode(false) }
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
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tiny pill indicator dots when both Song Menu & Notification share the mini capsule
        if (canSwitch) {
            Spacer(modifier = Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = if (activeMode == MiniCapsuleMode.MUSIC) 10.dp else 4.dp, height = 3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (activeMode == MiniCapsuleMode.MUSIC) 0.88f else 0.34f))
                )
                Box(
                    modifier = Modifier
                        .size(width = if (activeMode == MiniCapsuleMode.NOTIFICATION) 10.dp else 4.dp, height = 3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (activeMode == MiniCapsuleMode.NOTIFICATION) 0.88f else 0.34f))
                )
            }
        }
    }
}

@Composable
private fun MiniEqualizerBars(isPlaying: Boolean) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    var isStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val isPowerSave = remember(context, isStarted) {
        runCatching { context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true }.getOrDefault(false)
    }

    if (!isPlaying || !isStarted || isPowerSave) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(1.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(9.dp)
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(if (isPlaying) 5.dp else 3.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) SwatchRosePearl else Color.White.copy(alpha = 0.55f))
                )
            }
        }
        return
    }
    val inf = rememberInfiniteTransition(label = "mini_eq")
    val b1 by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val b2 by inf.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(360, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val b3 by inf.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq3"
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(9.dp)
    ) {
        listOf(b1, b2, b3).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height((9f * frac).dp.coerceAtLeast(2.5.dp))
                    .clip(CircleShape)
                    .background(SwatchRosePearl)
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
