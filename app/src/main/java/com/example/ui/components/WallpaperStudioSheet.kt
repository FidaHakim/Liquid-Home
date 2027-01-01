package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.BackdropTone
import com.example.model.DateHeaderStyle
import com.example.model.LockScreenProfile
import com.example.model.PresetWallpaper
import com.example.system.formatDateForStyle
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.OutfitFont
import com.example.ui.theme.SwatchRosePearl
import java.util.Date
import kotlin.math.roundToInt

/**
 * Custom iOS 27 / ColorOS 17 fluid capsule slider with 48.dp touch target,
 * tap-to-jump and drag scrubbing, and zero Material slider thumb clipping.
 */
@Composable
fun LiquidCapsuleSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    trackBrush: Brush,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.CenterStart
    ) {
        val thumbWidth = 28.dp
        val thumbHeight = 16.dp
        val trackHeight = 4.5.dp
        val thumbWidthPx = with(density) { thumbWidth.toPx() }
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val usableWidthPx = (totalWidthPx - thumbWidthPx).coerceAtLeast(1f)
        val thumbOffsetPx = (usableWidthPx * fraction).roundToInt()

        val gestureMod = Modifier
            .matchParentSize()
            .pointerInput(valueRange.start, valueRange.endInclusive, usableWidthPx) {
                detectTapGestures { pos ->
                    val nextFrac = ((pos.x - thumbWidthPx * 0.5f) / usableWidthPx).coerceIn(0f, 1f)
                    latestOnChange(valueRange.start + nextFrac * span)
                }
            }
            .pointerInput(valueRange.start, valueRange.endInclusive, usableWidthPx) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val nextFrac = ((change.position.x - thumbWidthPx * 0.5f) / usableWidthPx).coerceIn(0f, 1f)
                    latestOnChange(valueRange.start + nextFrac * span)
                }
            }

        Box(modifier = gestureMod, contentAlignment = Alignment.CenterStart) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(trackBrush)
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbOffsetPx, 0) }
                    .width(thumbWidth)
                    .height(thumbHeight)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color(0xFFFAF9FD))
                    .border(0.6.dp, Color.White, CircleShape)
            )
        }
    }
}

@Composable
fun WallpaperAndDepthSheet(
    profile: LockScreenProfile,
    isGeneratingDepth: Boolean,
    onRenameTheme: (String) -> Unit,
    onSelectPreset: (PresetWallpaper) -> Unit,
    onPickPhoto: (autoDetectDepth: Boolean) -> Unit,
    onToggleDepth: () -> Unit,
    onDetectDepthMask: () -> Unit,
    onDepthShiftChange: (Float) -> Unit,
    onSelectTone: (BackdropTone) -> Unit,
    onToggleSpatialParallax: () -> Unit,
    onToggleWallpaperExtend: () -> Unit,
    onSelectDateStyle: (DateHeaderStyle) -> Unit,
    onToggleSquircleWidgets: () -> Unit,
    onToggleBatteryInDateRow: () -> Unit,
    onToggleShowMusicWidget: () -> Unit,
    onToggleShowNotificationPill: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val sampleDate = remember { Date() }

    GlassFloatingSheetContainer(
        modifier = modifier
            .navigationBarsPadding()
            .testTag("wallpaper_depth_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Wallpaper,
                        contentDescription = null,
                        tint = SwatchRosePearl,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.label_wallpaper_and_depth),
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("close_wallpaper_studio")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_sheet),
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Theme Name Input Row
            Text(
                text = stringResource(R.string.label_theme_name),
                color = Color.White.copy(alpha = 0.72f),
                fontFamily = OutfitFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 2.dp, bottom = 5.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x28FFFFFF))
                    .border(0.8.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (profile.title.isEmpty()) {
                        Text(
                            text = stringResource(R.string.label_theme_name_placeholder),
                            color = Color.White.copy(alpha = 0.42f),
                            fontFamily = OutfitFont,
                            fontSize = 14.sp
                        )
                    }
                    BasicTextField(
                        value = profile.title,
                        onValueChange = onRenameTheme,
                        singleLine = true,
                        cursorBrush = SolidColor(SwatchRosePearl),
                        textStyle = TextStyle(
                            color = Color.White,
                            fontFamily = OutfitFont,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_name_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Real Photo Picker Actions (Standard & Auto-Depth)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudioActionButton(
                    icon = Icons.Rounded.AddPhotoAlternate,
                    label = stringResource(R.string.label_choose_photo),
                    onClick = { onPickPhoto(false) },
                    modifier = Modifier.weight(1f),
                    testTag = "studio_pick_photo"
                )
                StudioActionButton(
                    icon = Icons.Rounded.Layers,
                    label = stringResource(R.string.label_depth_photo),
                    onClick = { onPickPhoto(true) },
                    modifier = Modifier.weight(1f),
                    testTag = "studio_pick_depth_photo"
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Horizontal Preset Wallpaper Strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(PresetWallpaper.entries, key = { it.id }) { preset ->
                    val isSelected = profile.customPhotoUri.isNullOrBlank() && profile.presetId == preset.id
                    val thumbReq = remember(context, preset.drawableRes) {
                        ImageRequest.Builder(context)
                            .data(preset.drawableRes)
                            .size(180, 280)
                            .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
                            .allowHardware(true)
                            .crossfade(160)
                            .build()
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(66.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectPreset(preset)
                            }
                            .testTag("studio_preset_${preset.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 64.dp, height = 96.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 0.7.dp,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                        ) {
                            AsyncImage(
                                model = thumbReq,
                                contentDescription = preset.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color(0xFF14111E),
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = preset.title,
                            color = Color.White.copy(alpha = if (isSelected) 1f else 0.72f),
                            fontFamily = OutfitFont,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Backdrop Tone Chips
            Text(
                text = stringResource(R.string.label_backdrop_tone),
                color = Color.White.copy(alpha = 0.76f),
                fontFamily = OutfitFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 2.dp, bottom = 6.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BackdropTone.entries.forEach { tone ->
                    val selected = profile.backdropTone == tone
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color(0x52FFFFFF) else Color(0x1EFFFFFF))
                            .border(
                                width = if (selected) 1.2.dp else 0.7.dp,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.24f),
                                shape = CircleShape
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTone(tone)
                            }
                            .testTag("studio_tone_${tone.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tone.label,
                            color = Color.White,
                            fontFamily = OutfitFont,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Depth Cutout Studio
            Text(
                text = stringResource(R.string.label_tab_depth),
                color = Color.White.copy(alpha = 0.76f),
                fontFamily = OutfitFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 2.dp, bottom = 6.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (profile.depthEffectEnabled) Color(0x48FFFFFF) else Color(0x1EFFFFFF))
                        .border(
                            width = if (profile.depthEffectEnabled) 1.2.dp else 0.7.dp,
                            color = if (profile.depthEffectEnabled) Color.White else Color.White.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleDepth()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("studio_depth_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = if (profile.depthEffectEnabled) SwatchRosePearl else Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.label_depth_effect),
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x28FFFFFF))
                        .border(0.7.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                        .clickable(enabled = !isGeneratingDepth) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDetectDepthMask()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("studio_detect_depth"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isGeneratingDepth) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = SwatchRosePearl,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.label_detect_depth),
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (profile.depthEffectEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDepthShiftChange(0f) }
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_depth_horizon),
                        color = Color.White.copy(alpha = 0.80f),
                        fontFamily = OutfitFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${(profile.depthShiftY * 100).roundToInt()}%",
                        color = Color.White.copy(alpha = 0.65f),
                        fontFamily = OutfitFont,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                LiquidCapsuleSlider(
                    value = profile.depthShiftY.coerceIn(-0.22f, 0.25f),
                    onValueChange = onDepthShiftChange,
                    valueRange = -0.22f..0.25f,
                    trackBrush = Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.62f))
                    ),
                    testTag = "depth_horizon_slider"
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Spatial & Extend Scene switches
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (profile.spatialParallaxEnabled) Color(0x46FFFFFF) else Color(0x1EFFFFFF))
                        .border(
                            width = if (profile.spatialParallaxEnabled) 1.2.dp else 0.7.dp,
                            color = if (profile.spatialParallaxEnabled) Color.White else Color.White.copy(alpha = 0.26f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { onToggleSpatialParallax() }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("studio_spatial_3d"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_spatial_3d),
                        contentDescription = null,
                        tint = if (profile.spatialParallaxEnabled) SwatchRosePearl else Color.White.copy(alpha = 0.76f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.label_spatial_3d),
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (profile.wallpaperExtendBlur) Color(0x46FFFFFF) else Color(0x1EFFFFFF))
                        .border(
                            width = if (profile.wallpaperExtendBlur) 1.2.dp else 0.7.dp,
                            color = if (profile.wallpaperExtendBlur) Color.White else Color.White.copy(alpha = 0.26f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { onToggleWallpaperExtend() }
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("studio_wallpaper_extend"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wallpaper,
                        contentDescription = null,
                        tint = if (profile.wallpaperExtendBlur) SwatchRosePearl else Color.White.copy(alpha = 0.76f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.label_wallpaper_extend),
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Date Header Style chips
            Text(
                text = stringResource(R.string.label_date_style),
                color = Color.White.copy(alpha = 0.76f),
                fontFamily = OutfitFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 2.dp, bottom = 6.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(DateHeaderStyle.entries, key = { it.id }) { style ->
                    val selected = profile.dateHeaderStyle == style
                    val liveSample = remember(style) { formatDateForStyle(sampleDate, style) }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color(0x52FFFFFF) else Color(0x1EFFFFFF))
                            .border(
                                width = if (selected) 1.2.dp else 0.7.dp,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.24f),
                                shape = CircleShape
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectDateStyle(style)
                            }
                            .padding(horizontal = 14.dp)
                            .testTag("date_style_${style.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = liveSample,
                            color = Color.White,
                            fontFamily = OutfitFont,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Lock Display Options (ColorOS Tiles, Date Battery, Music Card, Notification Stack)
            Text(
                text = stringResource(R.string.label_lock_display),
                color = Color.White.copy(alpha = 0.76f),
                fontFamily = OutfitFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 2.dp, bottom = 6.dp)
            )

            StudioSwitchRow(
                label = stringResource(R.string.label_squircle_widgets),
                checked = profile.useSquircleWidgets,
                onToggle = onToggleSquircleWidgets,
                testTag = "toggle_squircle_widgets"
            )
            Spacer(modifier = Modifier.height(8.dp))
            StudioSwitchRow(
                label = stringResource(R.string.label_show_battery_date),
                checked = profile.showBatteryInDateRow,
                onToggle = onToggleBatteryInDateRow,
                testTag = "toggle_battery_date"
            )
            Spacer(modifier = Modifier.height(8.dp))
            StudioSwitchRow(
                label = stringResource(R.string.label_show_music_card),
                checked = profile.showMusicWidget,
                onToggle = onToggleShowMusicWidget,
                testTag = "toggle_music_card"
            )
            Spacer(modifier = Modifier.height(8.dp))
            StudioSwitchRow(
                label = stringResource(R.string.label_show_notif_pill),
                checked = profile.showNotificationPill,
                onToggle = onToggleShowNotificationPill,
                testTag = "toggle_notif_pill"
            )
        }
    }
}

@Composable
private fun StudioActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x2EFFFFFF))
            .border(0.8.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = Color.White,
            fontFamily = OutfitFont,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StudioSwitchRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x20FFFFFF))
            .border(0.6.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = OutfitFont,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ActiveGreen,
                uncheckedThumbColor = Color.White.copy(alpha = 0.85f),
                uncheckedTrackColor = Color(0x44FFFFFF)
            )
        )
    }
}
