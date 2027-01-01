package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.model.LiveDeviceTelemetry
import com.example.system.LockMediaState
import com.example.ui.theme.OutfitFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Full-Screen Live Space expanded music player matching OPPO ColorOS 16:
 * - Tiny dynamically blurred album-art backdrop computed once per track on IO (~18 KB RGB_565)
 * - Compact centered Date & Clock above a large rounded-square album art showcase
 * - Frosted glass control card below with source music app icon (left), Prev, solid white
 *   Play/Pause circle, Next, and collapse toggle (right)
 * - Swipe down on art or tap collapse to spring back to the lock screen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenLiveSpaceMusicPlayer(
    media: LockMediaState,
    telemetry: LiveDeviceTelemetry,
    accentFallback: Color,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpenApp: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { 64.dp.toPx() }
    val latestOnCollapse by rememberUpdatedState(onCollapse)

    val blurredBackdrop by produceState<Bitmap?>(
        initialValue = null,
        key1 = media.title,
        key2 = media.artist,
        key3 = media.albumArt
    ) {
        val source = media.albumArt ?: media.appIcon
        value = if (source != null && !source.isRecycled) {
            withContext(Dispatchers.IO) { buildTinyBlurredBackdrop(source) }
        } else {
            null
        }
    }

    var displayPosMs by remember(media.title, media.positionMs, media.isPlaying) {
        mutableLongStateOf(media.currentPositionMs())
    }
    var isSeeking by remember { mutableStateOf(false) }
    var rawDragY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(media.isPlaying, media.updatedAtElapsedMs, media.durationMs, isSeeking, lifecycleOwner) {
        if (!media.isPlaying || media.durationMs <= 0L || isSeeking) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                displayPosMs = media.currentPositionMs()
                delay(1000L)
            }
        }
    }

    val dragY by animateFloatAsState(
        targetValue = rawDragY,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        label = "fullscreen_music_drag_y"
    )
    val artPlayScale by animateFloatAsState(
        targetValue = if (media.isPlaying) 1f else 0.93f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "fullscreen_album_art_scale"
    )

    val safeDuration = media.durationMs.coerceAtLeast(0L)
    val fraction = if (safeDuration > 0L) (displayPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f) else 0f

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var dragSum = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragSum = 0f },
                    onVerticalDrag = { change, amount ->
                        if (amount > 0f || dragSum > 0f) {
                            change.consume()
                            dragSum = (dragSum + amount).coerceIn(0f, 360f)
                            rawDragY = dragSum
                        }
                    },
                    onDragEnd = {
                        if (dragSum >= collapseThresholdPx) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rawDragY = 0f
                            latestOnCollapse()
                        } else {
                            rawDragY = 0f
                        }
                    },
                    onDragCancel = { rawDragY = 0f }
                )
            }
            .testTag("fullscreen_live_space_music")
    ) {
        // Dynamically blurred full-screen album art backdrop with smooth crossfade
        Crossfade(
            targetState = blurredBackdrop,
            animationSpec = tween(420),
            label = "album_backdrop_crossfade"
        ) { bmp ->
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    accentFallback.copy(alpha = 0.85f),
                                    Color(0xFF14131D),
                                    Color(0xFF0A0A10)
                                )
                            )
                        )
                )
            }
        }

        // Subtle dark atmospheric legibility scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x6608080E),
                        0.45f to Color(0x420A0A12),
                        1f to Color(0x9E06060B)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 18.dp, bottom = 92.dp)
                .graphicsLayer {
                    translationY = dragY * 0.48f
                    val s = (1f - dragY / 1600f).coerceIn(0.92f, 1f)
                    scaleX = s
                    scaleY = s
                    alpha = (1f - dragY / 680f).coerceIn(0.55f, 1f)
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact centered Date + Clock header
            Text(
                text = telemetry.dateLabel,
                color = Color.White.copy(alpha = 0.86f),
                fontFamily = OutfitFont,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp
            )
            Text(
                text = telemetry.formattedTime,
                color = Color.White.copy(alpha = 0.96f),
                fontFamily = OutfitFont,
                fontSize = 56.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-1.5).sp,
                lineHeight = 60.sp
            )

            Spacer(modifier = Modifier.weight(1f))

            // Large rounded-square album art showcase
            val artShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .widthIn(max = 320.dp)
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = artPlayScale
                        scaleY = artPlayScale
                    }
                    .shadow(
                        elevation = 24.dp,
                        shape = artShape,
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                        spotColor = Color.Black.copy(alpha = 0.55f)
                    )
                    .clip(artShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.34f), artShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCollapse
                    )
                    .testTag("fullscreen_album_art"),
                contentAlignment = Alignment.Center
            ) {
                val art = media.albumArt
                if (art != null && !art.isRecycled) {
                    Image(
                        bitmap = art.asImageBitmap(),
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(accentFallback.copy(alpha = 0.72f), Color(0xFF1F1D2B))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = media.title,
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(72.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Frosted glass Player Control Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(30.dp),
                        darkFrost = true,
                        fillOpacity = 0.24f,
                        borderOpacity = 0.72f,
                        cornerRadiusHint = 30.dp
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = media.title,
                    color = Color.White,
                    fontFamily = OutfitFont,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(iterations = 2, repeatDelayMillis = 2200)
                )
                Spacer(modifier = Modifier.height(2.dp))
                val subtitle = buildString {
                    if (media.artist.isNotBlank()) append(media.artist)
                    if (media.album.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(media.album)
                    }
                }.ifBlank { media.appLabel }
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.74f),
                    fontFamily = OutfitFont,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (safeDuration > 0L) {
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
                            .fillMaxWidth()
                            .testTag("fullscreen_music_seek_slider")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatTrackDuration(displayPosMs),
                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                            color = Color.White.copy(alpha = 0.76f),
                            fontFamily = OutfitFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = formatTrackDuration(safeDuration),
                            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                            color = Color.White.copy(alpha = 0.76f),
                            fontFamily = OutfitFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Bottom row: Source app icon (left) · Prev · Solid White Play/Pause · Next · Collapse (right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenApp)
                            .testTag("fullscreen_music_source_app"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.44f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            val appIcon = media.appIcon
                            if (appIcon != null && !appIcon.isRecycled) {
                                Image(
                                    bitmap = appIcon.asImageBitmap(),
                                    contentDescription = media.appLabel.ifBlank { "Music app" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconButton(
                            onClick = onPrev,
                            modifier = Modifier.testTag("fullscreen_music_prev")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = stringResource(R.string.cd_prev_track),
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .shadow(10.dp, CircleShape, ambientColor = Color.White.copy(alpha = 0.25f))
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(onClick = onPlayPause)
                                .testTag("fullscreen_music_play_pause"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = Color(0xFF14121B),
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        IconButton(
                            onClick = onNext,
                            modifier = Modifier.testTag("fullscreen_music_next")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.cd_next_track),
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onCollapse,
                        modifier = Modifier.testTag("fullscreen_music_collapse")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.cd_collapse_fullscreen_music),
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatTrackDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%02d:%02d".format(mins, secs)
}

/**
 * Downsamples album art to a tiny 96×96 RGB_565 bitmap (~18 KB) and runs a fast 2-pass box blur
 * for smooth full-screen ambient atmosphere with negligible RAM & battery impact.
 */
private fun buildTinyBlurredBackdrop(source: Bitmap): Bitmap? = runCatching {
    if (source.isRecycled || source.width <= 0 || source.height <= 0) return@runCatching null
    val isHardware = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
        source.config == Bitmap.Config.HARDWARE
    val drawSource = if (isHardware) {
        source.copy(Bitmap.Config.ARGB_8888, false) ?: return@runCatching null
    } else {
        source
    }
    try {
        val size = 96
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        val canvas = AndroidCanvas(out)
        val srcSide = minOf(drawSource.width, drawSource.height).coerceAtLeast(1)
        val left = (drawSource.width - srcSide) / 2
        val top = (drawSource.height - srcSide) / 2
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(drawSource, Rect(left, top, left + srcSide, top + srcSide), Rect(0, 0, size, size), paint)

        val pixels = IntArray(size * size)
        out.getPixels(pixels, 0, size, 0, 0, size, size)
    val radius = 10
    val temp = IntArray(size * size)

    repeat(2) {
        boxBlurHorizontal(pixels, temp, size, size, radius)
        boxBlurVertical(temp, pixels, size, size, radius)
    }

    // Subtle rich darkening to keep white typography crystal clear
    for (i in pixels.indices) {
        val c = pixels[i]
        val r = (((c shr 16) and 0xFF) * 0.78f).toInt().coerceIn(0, 255)
        val g = (((c shr 8) and 0xFF) * 0.78f).toInt().coerceIn(0, 255)
        val b = ((c and 0xFF) * 0.80f).toInt().coerceIn(0, 255)
        pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

        out.setPixels(pixels, 0, size, 0, 0, size, size)
        out
    } finally {
        if (drawSource !== source && !drawSource.isRecycled) {
            drawSource.recycle()
        }
    }
}.getOrNull()

private fun boxBlurHorizontal(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
    val window = radius * 2 + 1
    for (y in 0 until height) {
        val rowOffset = y * width
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -radius..radius) {
            val c = src[rowOffset + i.coerceIn(0, width - 1)]
            rSum += (c shr 16) and 0xFF
            gSum += (c shr 8) and 0xFF
            bSum += c and 0xFF
        }
        for (x in 0 until width) {
            dst[rowOffset + x] = (0xFF shl 24) or
                ((rSum / window) shl 16) or
                ((gSum / window) shl 8) or
                (bSum / window)
            val removeC = src[rowOffset + (x - radius).coerceIn(0, width - 1)]
            val addC = src[rowOffset + (x + radius + 1).coerceIn(0, width - 1)]
            rSum += ((addC shr 16) and 0xFF) - ((removeC shr 16) and 0xFF)
            gSum += ((addC shr 8) and 0xFF) - ((removeC shr 8) and 0xFF)
            bSum += (addC and 0xFF) - (removeC and 0xFF)
        }
    }
}

private fun boxBlurVertical(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
    val window = radius * 2 + 1
    for (x in 0 until width) {
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -radius..radius) {
            val c = src[i.coerceIn(0, height - 1) * width + x]
            rSum += (c shr 16) and 0xFF
            gSum += (c shr 8) and 0xFF
            bSum += c and 0xFF
        }
        for (y in 0 until height) {
            dst[y * width + x] = (0xFF shl 24) or
                ((rSum / window) shl 16) or
                ((gSum / window) shl 8) or
                (bSum / window)
            val removeC = src[(y - radius).coerceIn(0, height - 1) * width + x]
            val addC = src[(y + radius + 1).coerceIn(0, height - 1) * width + x]
            rSum += ((addC shr 16) and 0xFF) - ((removeC shr 16) and 0xFF)
            gSum += ((addC shr 8) and 0xFF) - ((removeC shr 8) and 0xFF)
            bSum += (addC and 0xFF) - (removeC and 0xFF)
        }
    }
}
