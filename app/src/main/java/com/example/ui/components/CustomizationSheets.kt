package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ClockFontStyle
import com.example.model.ClockLayoutMode
import com.example.model.ClockRenderMode
import com.example.model.FocusMode
import com.example.model.GlassAppearanceMode
import com.example.model.LiveDeviceTelemetry
import com.example.model.LockScreenProfile
import com.example.model.LockWidgetType
import com.example.model.NumeralScript
import com.example.model.PresetClockSwatches
import com.example.model.PresetWallpaper
import com.example.model.ShortcutAction
import com.example.model.WidgetDockPosition
import com.example.system.SystemWidgetAppGroup
import com.example.system.SystemWidgetHost
import com.example.system.SystemWidgetProviderEntry
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.OutfitFont
import com.example.ui.theme.SwatchRosePearl

@Composable
fun FontAndColorSheet(
    profile: LockScreenProfile,
    liveTime: String,
    onSelectFont: (ClockFontStyle) -> Unit,
    onSelectScript: (NumeralScript) -> Unit,
    onWeightChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onStretchChange: (Float) -> Unit,
    onOffsetYChange: (Float) -> Unit,
    onTiltChange: (Float) -> Unit,
    onSelectColor: (Color, Boolean) -> Unit,
    onSelectSecondaryColor: (Color) -> Unit,
    onToggleDoubleColor: () -> Unit,
    onToggleSplitWidgetGrid: () -> Unit,
    onResetLayoutPositions: () -> Unit,
    onSelectRenderMode: (ClockRenderMode) -> Unit,
    onToggleSpatialBoost: () -> Unit,
    onSelectGlassMode: (GlassAppearanceMode) -> Unit,
    onGlassClarityChange: (Float) -> Unit,
    onSelectClockLayout: (ClockLayoutMode) -> Unit,
    onSelectWidgetDock: (WidgetDockPosition) -> Unit,
    onToggleSpatialParallax: () -> Unit,
    onToggleWallpaperExtend: () -> Unit,
    onOpenRainbowPicker: () -> Unit,
    onOpenSecondaryRainbowPicker: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showScripts by remember { mutableStateOf(false) }
    var showMoreOptions by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    GlassFloatingSheetContainer(
        modifier = modifier
            .navigationBarsPadding()
            .testTag("font_color_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header: Globe (left) · Font & Color (center) · Stacked layout/more icon (right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { showScripts = !showScripts },
                    modifier = Modifier.testTag("script_picker_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = stringResource(R.string.cd_numeral_script),
                        tint = if (showScripts) SwatchRosePearl else Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(21.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.label_font_and_color),
                    color = Color.White,
                    fontFamily = OutfitFont,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showMoreOptions = !showMoreOptions
                    },
                    modifier = Modifier.testTag("spatial_toggle_button")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_clock_options_stack),
                        contentDescription = stringResource(R.string.cd_clock_weight),
                        tint = if (showMoreOptions) SwatchRosePearl else Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showScripts) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(NumeralScript.entries) { script ->
                        val selected = profile.numeralScript == script
                        Column(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Color(0x44FFFFFF) else Color(0x1EFFFFFF))
                                .border(
                                    width = if (selected) 1.2.dp else 0.6.dp,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectScript(script) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("script_option_${script.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = script.sample,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = script.label,
                                color = Color.White.copy(alpha = 0.72f),
                                fontFamily = OutfitFont,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 4 clean "12" font style tiles across (scrolls smoothly for remaining styles)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                items(ClockFontStyle.entries) { font ->
                    ClockFontPreviewGlyph(
                        style = font,
                        isSelected = profile.fontStyle == font,
                        onClick = { onSelectFont(font) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ColorOS / Flux clock layout cards (Classic 21:05, Tall 2105, Stacked 21/05, Split left+2x2, Compact)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(ClockLayoutMode.entries) { layout ->
                    val selected = profile.clockLayoutMode == layout
                    val borderColor = if (selected) Color(0xFF4DA3FF) else Color.White.copy(alpha = 0.18f)
                    val sampleLines = remember(liveTime, profile.numeralScript, layout) {
                        splitClockLinesForLayout(liveTime, profile.numeralScript, layout)
                    }
                    Column(
                        modifier = Modifier
                            .width(74.dp)
                            .height(66.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) Color(0x36FFFFFF) else Color(0x1EFFFFFF))
                            .border(
                                width = if (selected) 1.6.dp else 0.7.dp,
                                color = borderColor,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectClockLayout(layout)
                            }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                            .testTag("clock_layout_card_${layout.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        when (layout) {
                            ClockLayoutMode.HERO -> Text(
                                text = sampleLines.firstOrNull().orEmpty(),
                                color = Color.White,
                                fontFamily = OutfitFont,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            ClockLayoutMode.FLUX_WIDE -> Text(
                                text = sampleLines.firstOrNull().orEmpty(),
                                color = Color.White,
                                fontFamily = OutfitFont,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-1.1).sp,
                                maxLines = 1
                            )
                            ClockLayoutMode.FLUX_STACKED -> Text(
                                text = sampleLines.joinToString("\n"),
                                color = Color.White,
                                fontFamily = OutfitFont,
                                fontSize = 15.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2
                            )
                            ClockLayoutMode.SPLIT_LEFT -> {
                                val stackedPair = remember(liveTime, profile.numeralScript) {
                                    splitClockLinesForLayout(liveTime, profile.numeralScript, ClockLayoutMode.FLUX_STACKED)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = stackedPair.getOrElse(0) { sampleLines.firstOrNull().orEmpty() },
                                            color = Color(0xFF98AD72),
                                            fontFamily = OutfitFont,
                                            fontSize = 13.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                        if (stackedPair.size > 1) {
                                            Text(
                                                text = stackedPair[1],
                                                color = Color(0xFFD2DFBE),
                                                fontFamily = OutfitFont,
                                                fontSize = 13.sp,
                                                lineHeight = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Box(Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.72f)))
                                            Box(Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.72f)))
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Box(Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.72f)))
                                            Box(Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.72f)))
                                        }
                                    }
                                }
                            }
                            ClockLayoutMode.COMPACT -> Text(
                                text = sampleLines.firstOrNull().orEmpty(),
                                color = Color.White.copy(alpha = 0.90f),
                                fontFamily = OutfitFont,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = layout.label,
                            color = if (selected) Color(0xFF90C8FF) else Color.White.copy(alpha = 0.62f),
                            fontFamily = OutfitFont,
                            fontSize = 9.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Weight / Thickness slider with capsule pill thumb
            GlassTrackSlider(
                value = profile.fontWeightFraction,
                onValueChange = onWeightChange,
                valueRange = 0f..1f,
                trackBrush = Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.42f))
                ),
                testTag = "clock_weight_slider"
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Exact Screenshot 21 swatch row: Adaptive + White + Cyan + Sky + Periwinkle + Orchid (+ extra & Rainbow on scroll)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PresetClockSwatches.forEachIndexed { idx, swatch ->
                    val isSelected = if (swatch.isAdaptive) {
                        profile.isAdaptiveColor && profile.clockColor == swatch.color
                    } else {
                        !profile.isAdaptiveColor && profile.clockColor == swatch.color
                    }
                    if (idx == 6) {
                        RainbowSwatchCircle(
                            onClick = onOpenRainbowPicker,
                            testTag = "swatch_rainbow"
                        )
                    }
                    SwatchCircle(
                        color = swatch.color,
                        isAdaptive = swatch.isAdaptive,
                        isSelected = isSelected,
                        onClick = { onSelectColor(swatch.color, swatch.isAdaptive) },
                        testTag = "swatch_${swatch.name.lowercase().replace(' ', '_')}"
                    )
                }
            }

            // Double Color toggle & secondary color swatch row for stacked/colonless clocks
            if (profile.useDoubleColor || profile.clockLayoutMode.isColonless) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.label_second_color),
                        color = Color.White.copy(alpha = if (profile.useDoubleColor) 0.88f else 0.60f),
                        fontFamily = OutfitFont,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(if (profile.useDoubleColor) Color(0x52FFFFFF) else Color(0x20FFFFFF))
                            .border(
                                width = if (profile.useDoubleColor) 1.2.dp else 0.7.dp,
                                color = if (profile.useDoubleColor) Color.White else Color.White.copy(alpha = 0.28f),
                                shape = CircleShape
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleDoubleColor()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("toggle_double_color"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.label_double_color),
                            color = Color.White,
                            fontFamily = OutfitFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                AnimatedVisibility(visible = profile.useDoubleColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val extraDoubleSwatches = listOf(
                            Color(0xFFBAC8A2),
                            Color(0xFF748557),
                            Color(0xFF9AC5F4),
                            Color(0xFFF6C6EA),
                            Color(0xFFFFD8A9)
                        )
                        RainbowSwatchCircle(
                            onClick = onOpenSecondaryRainbowPicker,
                            testTag = "second_swatch_rainbow"
                        )
                        extraDoubleSwatches.forEachIndexed { idx, col ->
                            val isSelected = profile.secondaryClockColor == col
                            SwatchCircle(
                                color = col,
                                isAdaptive = false,
                                isSelected = isSelected,
                                onClick = { onSelectSecondaryColor(col) },
                                testTag = "second_swatch_preset_$idx"
                            )
                        }
                        PresetClockSwatches.filter { !it.isAdaptive }.forEach { swatch ->
                            val isSelected = profile.secondaryClockColor == swatch.color
                            SwatchCircle(
                                color = swatch.color,
                                isAdaptive = false,
                                isSelected = isSelected,
                                onClick = { onSelectSecondaryColor(swatch.color) },
                                testTag = "second_swatch_${swatch.name.lowercase().replace(' ', '_')}"
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Opacity / Glass intensity slider with capsule pill thumb
            GlassTrackSlider(
                value = profile.glassOpacity,
                onValueChange = onOpacityChange,
                valueRange = 0.14f..0.95f,
                trackBrush = Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.88f))
                ),
                testTag = "clock_opacity_slider"
            )

            Spacer(modifier = Modifier.height(14.dp))

            GlassSolidSegmentedToggle(
                mode = profile.renderMode,
                onSelect = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectRenderMode(it)
                }
            )

            // Tapping the top-right stacked options icon reveals Size, Position, Tilt, iOS 27 Glass Tone/Frost, Layout & 3D
            AnimatedVisibility(visible = showMoreOptions) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CompactClockControlRow(
                        label = stringResource(R.string.label_clock_size),
                        valueLabel = "${((profile.clockStretchY / 1.72f) * 100).toInt()}%",
                        onReset = { onStretchChange(2.05f) },
                        value = profile.clockStretchY.coerceIn(0.60f, 3.50f),
                        onValueChange = onStretchChange,
                        valueRange = 0.60f..3.50f,
                        testTag = "clock_size_slider"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    CompactClockControlRow(
                        label = stringResource(R.string.label_clock_position),
                        valueLabel = "${(profile.clockOffsetYFraction * 100).toInt()}%",
                        onReset = { onOffsetYChange(0f) },
                        value = profile.clockOffsetYFraction.coerceIn(-0.08f, 0.52f),
                        onValueChange = onOffsetYChange,
                        valueRange = -0.08f..0.52f,
                        testTag = "clock_position_slider"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    CompactClockControlRow(
                        label = stringResource(R.string.label_clock_tilt),
                        valueLabel = "${profile.clockTiltDegrees.toInt()}°",
                        onReset = { onTiltChange(0f) },
                        value = profile.clockTiltDegrees.coerceIn(-20f, 20f),
                        onValueChange = onTiltChange,
                        valueRange = -20f..20f,
                        testTag = "clock_tilt_slider"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.label_glass_tone),
                        color = Color.White.copy(alpha = 0.80f),
                        fontFamily = OutfitFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassAppearanceMode.entries.forEach { mode ->
                            val selected = profile.glassAppearanceMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) Color(0x52FFFFFF) else Color(0x20FFFFFF))
                                    .border(
                                        width = if (selected) 1.2.dp else 0.7.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.28f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectGlassMode(mode)
                                    }
                                    .testTag("glass_mode_${mode.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    color = Color.White,
                                    fontFamily = OutfitFont,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    CompactClockControlRow(
                        label = stringResource(R.string.label_glass_frost),
                        valueLabel = "${(profile.glassClarity * 100).toInt()}%",
                        onReset = { onGlassClarityChange(0.34f) },
                        value = profile.glassClarity.coerceIn(0f, 1f),
                        onValueChange = onGlassClarityChange,
                        valueRange = 0f..1f,
                        testTag = "glass_frost_slider"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.label_widget_dock),
                            color = Color.White.copy(alpha = 0.76f),
                            fontFamily = OutfitFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 6.dp, start = 2.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WidgetDockPosition.entries.forEach { dock ->
                                val selected = profile.widgetDockPosition == dock
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) Color(0x52FFFFFF) else Color(0x1EFFFFFF))
                                        .border(
                                            width = if (selected) 1.2.dp else 0.7.dp,
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.26f),
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectWidgetDock(dock)
                                        }
                                        .testTag("widget_dock_${dock.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = dock.label,
                                        color = Color.White,
                                        fontFamily = OutfitFont,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (profile.spatialParallaxEnabled) Color(0x46FFFFFF) else Color(0x1EFFFFFF))
                                .border(
                                    width = if (profile.spatialParallaxEnabled) 1.2.dp else 0.7.dp,
                                    color = if (profile.spatialParallaxEnabled) Color.White else Color.White.copy(alpha = 0.26f),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleSpatialParallax()
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("toggle_spatial_parallax"),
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
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (profile.wallpaperExtendBlur) Color(0x46FFFFFF) else Color(0x1EFFFFFF))
                                .border(
                                    width = if (profile.wallpaperExtendBlur) 1.2.dp else 0.7.dp,
                                    color = if (profile.wallpaperExtendBlur) Color.White else Color.White.copy(alpha = 0.26f),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleWallpaperExtend()
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("toggle_wallpaper_extend"),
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

                    Spacer(modifier = Modifier.height(8.dp))

                    val hasCustomOffset = profile.clockOffsetXFraction != 0f ||
                        profile.clockOffsetYFraction != 0f ||
                        profile.widgetOffsetXFraction != 0f ||
                        profile.widgetOffsetYFraction != 0f
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (profile.useSplitWidgetGrid) Color(0x46FFFFFF) else Color(0x1EFFFFFF))
                                .border(
                                    width = if (profile.useSplitWidgetGrid) 1.2.dp else 0.7.dp,
                                    color = if (profile.useSplitWidgetGrid) Color.White else Color.White.copy(alpha = 0.26f),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleSplitWidgetGrid()
                                }
                                .testTag("toggle_split_widget_grid"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.label_widget_grid_2x2),
                                color = Color.White,
                                fontFamily = OutfitFont,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (hasCustomOffset) Color(0x36FFFFFF) else Color(0x14FFFFFF))
                                .border(
                                    width = 0.7.dp,
                                    color = Color.White.copy(alpha = if (hasCustomOffset) 0.56f else 0.18f),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable(enabled = hasCustomOffset) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onResetLayoutPositions()
                                }
                                .testTag("reset_layout_positions"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.label_reset_positions),
                                color = Color.White.copy(alpha = if (hasCustomOffset) 1f else 0.45f),
                                fontFamily = OutfitFont,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (profile.spatialDarkBoost) Color(0x46FFFFFF) else Color(0x1EFFFFFF))
                            .border(
                                width = if (profile.spatialDarkBoost) 1.2.dp else 0.7.dp,
                                color = if (profile.spatialDarkBoost) Color.White else Color.White.copy(alpha = 0.26f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleSpatialBoost()
                            }
                            .testTag("toggle_spatial_dark_boost"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "High-Contrast Spatial Shading",
                            color = Color.White,
                            fontFamily = OutfitFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun CompactClockControlRow(
    label: String,
    valueLabel: String,
    onReset: () -> Unit,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onReset)
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.80f),
                fontFamily = OutfitFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueLabel,
                color = Color.White.copy(alpha = 0.65f),
                fontFamily = OutfitFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        GlassTrackSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            trackBrush = Brush.horizontalGradient(
                listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.56f))
            ),
            testTag = testTag
        )
    }
}

@Composable
private fun SwatchCircle(
    color: Color,
    isAdaptive: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .border(
                    width = if (isSelected) 1.9.dp else 0.dp,
                    color = if (isSelected) Color.White else Color.Transparent,
                    shape = CircleShape
                )
                .padding(if (isSelected) 3.dp else 0.dp)
                .clip(CircleShape)
                .background(
                    if (isAdaptive) {
                        Brush.sweepGradient(
                            listOf(Color(0xFF7CA5A6), Color(0xFFA8B5BA), Color(0xFF6B8A8E), Color(0xFF7CA5A6))
                        )
                    } else {
                        Brush.verticalGradient(listOf(color, color.copy(alpha = 0.90f)))
                    }
                )
                .border(0.6.dp, Color.White.copy(alpha = 0.32f), CircleShape)
        )
    }
}

@Composable
private fun RainbowSwatchCircle(onClick: () -> Unit, testTag: String) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    Brush.sweepGradient(
                        listOf(
                            Color(0xFFFF4B5C), Color(0xFFFFC107), Color(0xFF4CAF50),
                            Color(0xFF00BCD4), Color(0xFF673AB7), Color(0xFFFF4081),
                            Color(0xFFFF4B5C)
                        )
                    )
                )
                .border(0.8.dp, Color.White.copy(alpha = 0.55f), CircleShape)
        )
    }
}

@Composable
private fun GlassTrackSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    trackBrush: Brush,
    testTag: String
) {
    LiquidCapsuleSlider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        trackBrush = trackBrush,
        testTag = testTag
    )
}

@Composable
private fun GlassSolidSegmentedToggle(
    mode: ClockRenderMode,
    onSelect: (ClockRenderMode) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .width(214.dp)
            .height(38.dp)
            .clip(CircleShape)
            .background(Color(0x1CFFFFFF))
            .padding(3.dp)
    ) {
        val halfWidth = maxWidth / 2
        val thumbOffset by animateDpAsState(
            targetValue = if (mode == ClockRenderMode.GLASS) 0.dp else halfWidth,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "render_mode_thumb"
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                .width(halfWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(Color(0x2EFFFFFF))
                .border(0.6.dp, Color.White.copy(alpha = 0.28f), CircleShape)
        )
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            listOf(
                ClockRenderMode.GLASS to stringResource(R.string.label_glass),
                ClockRenderMode.SOLID to stringResource(R.string.label_solid)
            ).forEach { (item, label) ->
                val activeColor by animateColorAsState(
                    if (mode == item) Color.White else Color.White.copy(alpha = 0.72f),
                    label = "toggle_text"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable { onSelect(item) }
                        .testTag("render_mode_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = activeColor,
                        fontFamily = OutfitFont,
                        fontSize = 13.sp,
                        fontWeight = if (mode == item) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
fun AddWidgetsSheet(
    activeWidgets: List<LockWidgetType>,
    telemetry: LiveDeviceTelemetry,
    onToggleWidget: (LockWidgetType) -> Unit,
    onPinSystemWidget: (SystemWidgetProviderEntry) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var systemGroups by remember { mutableStateOf<List<SystemWidgetAppGroup>>(emptyList()) }
    var isLoadingSystem by remember { mutableStateOf(true) }
    var expandedPkg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        isLoadingSystem = true
        systemGroups = SystemWidgetHost.loadInstalledWidgetGroups(context)
        isLoadingSystem = false
    }

    GlassSheetContainer(
        modifier = modifier
            .heightIn(max = 500.dp)
            .testTag("add_widgets_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Clean centered pill drag handle matching Screenshot 20
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.36f)
                    .height(22.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .testTag("close_widgets_sheet"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(46.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.52f))
                )
            }
            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 14.dp)
            ) {
                // Row 1: 4 circular widget tiles with corner app badges (Screenshot 20!)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Ios27PickerSquareTile(
                            widget = LockWidgetType.BATTERY,
                            telemetry = telemetry,
                            isSelected = activeWidgets.contains(LockWidgetType.BATTERY),
                            badgeIcon = Icons.Rounded.BatteryChargingFull,
                            badgeColor = Color(0xFF34C759),
                            onClick = { onToggleWidget(LockWidgetType.BATTERY) },
                            modifier = Modifier.weight(1f)
                        )
                        Ios27PickerSquareTile(
                            widget = LockWidgetType.NETWORK,
                            telemetry = telemetry,
                            isSelected = activeWidgets.contains(LockWidgetType.NETWORK),
                            badgeIcon = Icons.Rounded.Wifi,
                            badgeColor = Color(0xFF0A84FF),
                            onClick = { onToggleWidget(LockWidgetType.NETWORK) },
                            modifier = Modifier.weight(1f)
                        )
                        Ios27PickerSquareTile(
                            widget = LockWidgetType.CALENDAR,
                            telemetry = telemetry,
                            isSelected = activeWidgets.contains(LockWidgetType.CALENDAR),
                            badgeIcon = Icons.Rounded.CalendarToday,
                            badgeColor = Color(0xFFFF453A),
                            onClick = { onToggleWidget(LockWidgetType.CALENDAR) },
                            modifier = Modifier.weight(1f)
                        )
                        Ios27PickerSquareTile(
                            widget = LockWidgetType.NEXT_ALARM,
                            telemetry = telemetry,
                            isSelected = activeWidgets.contains(LockWidgetType.NEXT_ALARM),
                            badgeIcon = Icons.Rounded.Alarm,
                            badgeColor = Color(0xFFFF9F0A),
                            onClick = { onToggleWidget(LockWidgetType.NEXT_ALARM) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Row 2: 1 wide Alarm summary card + Storage + Audio gauges
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Ios27PickerWideTile(
                            title = "Next Alarm",
                            subtitle = telemetry.nextAlarmLabel ?: "No alarm set",
                            detail = telemetry.dateLabel,
                            isSelected = activeWidgets.contains(LockWidgetType.NEXT_ALARM),
                            showAccentBar = true,
                            badgeIcon = Icons.Rounded.Alarm,
                            badgeColor = Color(0xFFFF9F0A),
                            onClick = { onToggleWidget(LockWidgetType.NEXT_ALARM) },
                            modifier = Modifier.weight(2.08f)
                        )
                        Ios27PickerSquareTile(
                            widget = LockWidgetType.STORAGE,
                            telemetry = telemetry,
                            isSelected = activeWidgets.contains(LockWidgetType.STORAGE),
                            badgeIcon = Icons.Rounded.Storage,
                            badgeColor = Color(0xFF32ADE6),
                            onClick = { onToggleWidget(LockWidgetType.STORAGE) },
                            modifier = Modifier.weight(1f)
                        )
                        Ios27PickerSquareTile(
                            widget = LockWidgetType.AUDIO,
                            telemetry = telemetry,
                            isSelected = activeWidgets.contains(LockWidgetType.AUDIO),
                            badgeIcon = Icons.Rounded.VolumeUp,
                            badgeColor = Color(0xFF30D158),
                            onClick = { onToggleWidget(LockWidgetType.AUDIO) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Row 3: 3 clean quick tool & clock glass tiles (no duplicates)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Ios27PickerSquareTile(
                            widget = LockWidgetType.QUICK_CLOCK,
                            telemetry = telemetry,
                            isSelected = activeWidgets.contains(LockWidgetType.QUICK_CLOCK),
                            badgeIcon = Icons.Rounded.Schedule,
                            badgeColor = Color(0xFF0A84FF),
                            onClick = { onToggleWidget(LockWidgetType.QUICK_CLOCK) },
                            useMiniGlyphOnly = true,
                            modifier = Modifier.weight(1f)
                        )
                        Ios27PickerSquareTile(
                            widget = LockWidgetType.QUICK_CAMERA,
                            telemetry = telemetry,
                            isSelected = activeWidgets.contains(LockWidgetType.QUICK_CAMERA),
                            badgeIcon = Icons.Rounded.PhotoCamera,
                            badgeColor = Color(0xFFBF5AF2),
                            onClick = { onToggleWidget(LockWidgetType.QUICK_CAMERA) },
                            useMiniGlyphOnly = true,
                            modifier = Modifier.weight(1f)
                        )
                        Ios27PickerSquareTile(
                            widget = LockWidgetType.CALCULATOR,
                            telemetry = telemetry,
                            isSelected = activeWidgets.contains(LockWidgetType.CALCULATOR),
                            badgeIcon = Icons.Rounded.Calculate,
                            badgeColor = Color(0xFFFF9F0A),
                            onClick = { onToggleWidget(LockWidgetType.CALCULATOR) },
                            useMiniGlyphOnly = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Row 4: 2 honest single-purpose wide summary cards (Calendar & Device Storage)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Ios27PickerWideTile(
                            title = "Calendar",
                            subtitle = telemetry.fullDateShort,
                            detail = telemetry.weekdayShort,
                            isSelected = activeWidgets.contains(LockWidgetType.CALENDAR),
                            showAccentBar = false,
                            badgeIcon = Icons.Rounded.CalendarToday,
                            badgeColor = Color(0xFF5E5CE6),
                            onClick = { onToggleWidget(LockWidgetType.CALENDAR) },
                            modifier = Modifier.weight(1f)
                        )
                        Ios27PickerWideTile(
                            title = "Device Storage",
                            subtitle = if (telemetry.totalStorageGb > 0) "${telemetry.freeStorageGb} GB Free" else "Unavailable",
                            detail = if (telemetry.totalStorageGb > 0) "${telemetry.totalStorageGb} GB Total" else "",
                            isSelected = activeWidgets.contains(LockWidgetType.STORAGE),
                            showAccentBar = false,
                            leadingIcon = Icons.Rounded.Storage,
                            badgeIcon = Icons.Rounded.Settings,
                            badgeColor = Color(0xFF32ADE6),
                            onClick = { onToggleWidget(LockWidgetType.STORAGE) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Divider + Real Installed Android System App Widgets list (matches "Amazon Alexa" row in Screenshot 20!)
                item {
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.6.dp)
                            .background(Color.White.copy(alpha = 0.16f))
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.label_system_widgets),
                        color = Color.White.copy(alpha = 0.68f),
                        fontFamily = OutfitFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                if (isLoadingSystem) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color.White.copy(alpha = 0.85f),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else if (systemGroups.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.label_no_system_widgets),
                            color = Color.White.copy(alpha = 0.56f),
                            fontFamily = OutfitFont,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)
                        )
                    }
                } else {
                    items(systemGroups, key = { it.packageName }) { group ->
                        Ios27SystemAppRow(
                            group = group,
                            expanded = expandedPkg == group.packageName,
                            onToggleExpand = {
                                expandedPkg = if (expandedPkg == group.packageName) null else group.packageName
                            },
                            onPinWidget = onPinSystemWidget
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPickerTile(
    widget: LockWidgetType,
    telemetry: LiveDeviceTelemetry,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 76.dp)
            .liquidGlassSurface(
                shape = RoundedCornerShape(20.dp),
                darkFrost = !isSelected,
                fillOpacity = if (isSelected) 0.28f else 0.18f,
                borderOpacity = if (isSelected) 0.88f else 0.48f,
                cornerRadiusHint = 20.dp
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("widget_picker_${widget.id}")
    ) {
        Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxHeight()) {
            Icon(widgetIconFor(widget, telemetry), contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Column {
                Text(
                    text = widgetValueText(widget, telemetry),
                    color = Color.White,
                    fontFamily = OutfitFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = widget.title,
                    color = Color.White.copy(alpha = 0.65f),
                    fontFamily = OutfitFont,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color(0xFF1A1422), modifier = Modifier.size(12.dp))
            }
        }
    }
}

@Composable
private fun WidgetCategoryRow(
    icon: ImageVector,
    iconBg: Color,
    label: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
    iconTint: Color = Color.White
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                fillOpacity = 0.14f,
                borderOpacity = 0.46f,
                cornerRadiusHint = 18.dp,
                drawTopArc = false
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(19.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = Color.White, fontFamily = OutfitFont, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(detail, color = Color.White.copy(alpha = 0.65f), fontFamily = OutfitFont, fontSize = 12.sp)
        }
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = SwatchRosePearl, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun ShortcutPickerSheet(
    isLeft: Boolean,
    currentAction: ShortcutAction,
    onSelect: (ShortcutAction) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSheetContainer(modifier = modifier.testTag("shortcut_picker_sheet")) {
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
                    text = if (isLeft) "Left Shortcut" else "Right Shortcut",
                    color = Color.White,
                    fontFamily = OutfitFont,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close_sheet), tint = Color.White)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            ShortcutAction.entries.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { action ->
                        val selected = action == currentAction
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (selected) Color(0x4EFFFFFF) else Color(0x22FFFFFF))
                                .border(
                                    if (selected) 1.4.dp else 0.6.dp,
                                    if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                    RoundedCornerShape(18.dp)
                                )
                                .clickable {
                                    onSelect(action)
                                    onClose()
                                }
                                .padding(vertical = 12.dp)
                                .testTag("shortcut_option_${action.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(shortcutIconFor(action, false), contentDescription = action.label, tint = Color.White, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(action.label, color = Color.White, fontFamily = OutfitFont, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FocusModeSheet(
    currentMode: FocusMode,
    systemMode: FocusMode,
    hasDndAccess: Boolean,
    onRequestDndAccess: () -> Unit,
    onSelect: (FocusMode) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSheetContainer(modifier = modifier.testTag("focus_mode_sheet")) {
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
                Text(stringResource(R.string.label_focus), color = Color.White, fontFamily = OutfitFont, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close_sheet), tint = Color.White)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            if (!hasDndAccess) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0x2EFF9F0A))
                        .border(0.8.dp, Color(0x88FF9F0A), RoundedCornerShape(16.dp))
                        .clickable(onClick = onRequestDndAccess)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("grant_dnd_access_card"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.label_dnd_access_title),
                            color = Color.White,
                            fontFamily = OutfitFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.label_dnd_access_desc),
                            color = Color.White.copy(alpha = 0.78f),
                            fontFamily = OutfitFont,
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFFF9F0A))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.label_allow),
                            color = Color(0xFF1A1410),
                            fontFamily = OutfitFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Text(
                    text = "${stringResource(R.string.label_dnd_synced)} · ${if (systemMode == FocusMode.NONE) "Off" else systemMode.label}",
                    color = ActiveGreen,
                    fontFamily = OutfitFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            FocusMode.entries.forEach { mode ->
                val selected = hasDndAccess && mode == systemMode || (!hasDndAccess && mode == currentMode)
                val icon = when (mode) {
                    FocusMode.NONE -> Icons.Rounded.Notifications
                    FocusMode.PRIORITY -> Icons.Rounded.NotificationsPaused
                    FocusMode.ALARMS_ONLY -> Icons.Rounded.Alarm
                    FocusMode.DO_NOT_DISTURB -> Icons.Rounded.NotificationsOff
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) Color(0x42FFFFFF) else Color(0x1CFFFFFF))
                        .clickable { onSelect(mode) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("focus_option_${mode.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(mode.tintHex or 0xFF000000).copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = Color(mode.tintHex or 0xFF000000), modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (mode == FocusMode.NONE) "Off (Allow All)" else mode.label,
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/**
 * Real Android Lock Screen Activation sheet:
 * 1) Interactive Lock Overlay on Wake (LockScreenService + overlay/notification permission check)
 * 2) Static Lock Wallpaper (WallpaperManager.FLAG_LOCK)
 */
@Composable
fun LockScreenSetupSheet(
    overlayEnabled: Boolean,
    hasOverlayPermission: Boolean,
    hasNotificationAccess: Boolean,
    hasAccessibilityScreenOff: Boolean,
    isLauncherHidden: Boolean,
    onToggleOverlay: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onSetStaticWallpaper: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onToggleHideLauncher: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSheetContainer(modifier = modifier.testTag("lock_setup_sheet")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = SwatchRosePearl, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.label_lock_screen_setup),
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_lock_setup")) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close_sheet), tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        darkFrost = true,
                        fillOpacity = 0.22f,
                        borderOpacity = 0.58f,
                        cornerRadiusHint = 22.dp
                    )
                    .clickable {
                        if (!hasOverlayPermission && !overlayEnabled) {
                            onRequestOverlayPermission()
                        } else {
                            onToggleOverlay(!overlayEnabled)
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("toggle_overlay_lock_card"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (overlayEnabled && hasOverlayPermission) ActiveGreen.copy(alpha = 0.22f) else Color(0x30FFFFFF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = if (overlayEnabled && hasOverlayPermission) ActiveGreen else Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_overlay_lock_title),
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (!hasOverlayPermission) {
                            stringResource(R.string.label_grant_overlay)
                        } else if (overlayEnabled) {
                            stringResource(R.string.label_overlay_active)
                        } else {
                            stringResource(R.string.label_overlay_lock_desc)
                        },
                        color = if (!hasOverlayPermission) SwatchRosePearl else Color.White.copy(alpha = 0.72f),
                        fontFamily = OutfitFont,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = overlayEnabled && hasOverlayPermission,
                    onCheckedChange = { checked -> onToggleOverlay(checked) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = ActiveGreen,
                        uncheckedThumbColor = Color.White.copy(alpha = 0.85f),
                        uncheckedTrackColor = Color(0x44FFFFFF)
                    ),
                    modifier = Modifier.testTag("overlay_lock_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LockSetupActionCard(
                icon = Icons.Rounded.Notifications,
                iconTint = if (hasNotificationAccess) ActiveGreen else SwatchRosePearl,
                title = stringResource(R.string.label_notif_music_title),
                subtitle = if (hasNotificationAccess) {
                    "${stringResource(R.string.label_notif_enabled)} · ${stringResource(R.string.label_notif_music_desc)}"
                } else {
                    stringResource(R.string.label_notif_music_desc)
                },
                actionLabel = if (hasNotificationAccess) stringResource(R.string.label_notif_enabled) else "Allow",
                onClick = onRequestNotificationAccess,
                testTag = "notification_access_card"
            )

            Spacer(modifier = Modifier.height(10.dp))

            LockSetupActionCard(
                icon = Icons.Rounded.DarkMode,
                iconTint = if (hasAccessibilityScreenOff) ActiveGreen else SwatchRosePearl,
                title = stringResource(R.string.label_double_tap_sleep_title),
                subtitle = if (hasAccessibilityScreenOff) {
                    stringResource(R.string.label_double_tap_sleep_active)
                } else {
                    stringResource(R.string.label_double_tap_sleep_desc)
                },
                actionLabel = if (hasAccessibilityScreenOff) stringResource(R.string.label_notif_enabled) else "Enable",
                onClick = onOpenAccessibilitySettings,
                testTag = "accessibility_sleep_card"
            )

            Spacer(modifier = Modifier.height(10.dp))

            LockSetupActionCard(
                icon = Icons.Rounded.Settings,
                iconTint = SwatchRosePearl,
                title = stringResource(R.string.label_disable_default_lock_title),
                subtitle = stringResource(R.string.label_disable_default_lock_desc),
                actionLabel = "Open",
                onClick = onOpenSecuritySettings,
                testTag = "open_security_settings_card"
            )

            Spacer(modifier = Modifier.height(10.dp))

            LockSetupActionCard(
                icon = Icons.Rounded.Image,
                iconTint = Color.White,
                title = stringResource(R.string.label_static_lock_title),
                subtitle = stringResource(R.string.label_static_lock_desc),
                actionLabel = "Save",
                onClick = onSetStaticWallpaper,
                testTag = "apply_static_lock_wallpaper"
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Hide from Home Screen toggle card (disables LauncherAlias while keeping Lock Screen & Services active)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        darkFrost = true,
                        fillOpacity = 0.22f,
                        borderOpacity = 0.58f,
                        cornerRadiusHint = 22.dp
                    )
                    .clickable { onToggleHideLauncher(!isLauncherHidden) }
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("toggle_hide_home_card"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isLauncherHidden) SwatchRosePearl.copy(alpha = 0.22f) else Color(0x30FFFFFF)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isLauncherHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = if (isLauncherHidden) SwatchRosePearl else Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_hide_from_home_title),
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isLauncherHidden) {
                            stringResource(R.string.label_hide_from_home_active)
                        } else {
                            stringResource(R.string.label_hide_from_home_desc)
                        },
                        color = if (isLauncherHidden) SwatchRosePearl else Color.White.copy(alpha = 0.72f),
                        fontFamily = OutfitFont,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = isLauncherHidden,
                    onCheckedChange = onToggleHideLauncher,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = SwatchRosePearl,
                        uncheckedThumbColor = Color.White.copy(alpha = 0.85f),
                        uncheckedTrackColor = Color(0x44FFFFFF)
                    ),
                    modifier = Modifier.testTag("hide_home_switch")
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun LockSetupActionCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                darkFrost = true,
                fillOpacity = 0.22f,
                borderOpacity = 0.58f,
                cornerRadiusHint = 22.dp
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0x30FFFFFF)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontFamily = OutfitFont, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, color = Color.White.copy(alpha = 0.72f), fontFamily = OutfitFont, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color(0x44FFFFFF))
                .border(0.7.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Text(actionLabel, color = Color.White, fontFamily = OutfitFont, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun AddCollectionSheet(
    onPickDevicePhoto: () -> Unit,
    onSelectPreset: (PresetWallpaper) -> Unit,
    onOpenCreateTheme: () -> Unit,
    onOpenLockSetup: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassSheetContainer(modifier = modifier.testTag("add_collection_sheet")) {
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
                Text(stringResource(R.string.label_add_lock_screen), color = Color.White, fontFamily = OutfitFont, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close_sheet), tint = Color.White)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        tintColor = SwatchRosePearl,
                        fillOpacity = 0.26f,
                        borderOpacity = 0.80f,
                        cornerRadiusHint = 20.dp
                    )
                    .clickable(onClick = onOpenCreateTheme)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .testTag("open_create_theme_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.label_create_theme),
                    color = Color.White,
                    fontFamily = OutfitFont,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0x36FFFFFF))
                        .border(0.8.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .clickable(onClick = onPickDevicePhoto)
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                        .testTag("pick_photo_wallpaper"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(stringResource(R.string.label_choose_photo), color = Color.White, fontFamily = OutfitFont, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0x28FFFFFF))
                        .border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenLockSetup)
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                        .testTag("open_lock_setup_from_add"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = SwatchRosePearl, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(stringResource(R.string.label_lock_screen_setup), color = Color.White, fontFamily = OutfitFont, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text("IOS 27 & COLOROS 17 THEMES", color = Color.White.copy(alpha = 0.65f), fontFamily = OutfitFont, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            Spacer(modifier = Modifier.height(10.dp))

            val thumbCtx = LocalContext.current
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(PresetWallpaper.entries) { preset ->
                    val thumbRequest = remember(thumbCtx, preset.drawableRes) {
                        ImageRequest.Builder(thumbCtx)
                            .data(preset.drawableRes)
                            .size(220, 360)
                            .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
                            .allowHardware(true)
                            .crossfade(160)
                            .build()
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { onSelectPreset(preset) }
                            .testTag("add_preset_${preset.id}")
                    ) {
                        AsyncImage(
                            model = thumbRequest,
                            contentDescription = preset.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 86.dp, height = 142.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(0.9.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(preset.title, color = Color.White, fontFamily = OutfitFont, fontSize = 11.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun RainbowHuePickerSheet(
    currentColor: Color,
    onColorSelected: (Color) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Initialize hue & saturation once on sheet open so live drags never reset mid-gesture!
    val initialHsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(currentColor.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(if (initialHsv[0].isFinite()) initialHsv[0].coerceIn(0f, 359.99f) else 0f) }
    var sat by remember { mutableFloatStateOf(if (initialHsv[1].isFinite()) initialHsv[1].coerceIn(0.05f, 1f) else 0.5f) }
    val previewColor = remember(hue, sat) { Color.hsv(hue.coerceIn(0f, 359.99f), sat.coerceIn(0f, 1f), 0.96f) }

    GlassSheetContainer(modifier = modifier.testTag("rainbow_picker_sheet")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Custom Tint", color = Color.White, fontFamily = OutfitFont, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                GlassPillButton(
                    text = stringResource(R.string.label_done),
                    onClick = {
                        onColorSelected(previewColor)
                        onClose()
                    }
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(previewColor)
                    .border(2.dp, Color.White, CircleShape)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text("Hue", color = Color.White.copy(alpha = 0.72f), fontFamily = OutfitFont, fontSize = 12.sp, modifier = Modifier.align(Alignment.Start))
            GlassTrackSlider(
                value = hue,
                onValueChange = {
                    val safeHue = if (it.isFinite()) it.coerceIn(0f, 359.99f) else 0f
                    hue = safeHue
                    onColorSelected(Color.hsv(safeHue, sat.coerceIn(0f, 1f), 0.96f))
                },
                valueRange = 0f..359.99f,
                trackBrush = Brush.horizontalGradient(
                    listOf(
                        Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759),
                        Color(0xFF5AC8FA), Color(0xFF5856D6), Color(0xFFFF2D55), Color(0xFFFF3B30)
                    )
                ),
                testTag = "hue_slider"
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("Saturation", color = Color.White.copy(alpha = 0.72f), fontFamily = OutfitFont, fontSize = 12.sp, modifier = Modifier.align(Alignment.Start))
            GlassTrackSlider(
                value = sat,
                onValueChange = {
                    val safeSat = if (it.isFinite()) it.coerceIn(0f, 1f) else 0.5f
                    sat = safeSat
                    onColorSelected(Color.hsv(hue.coerceIn(0f, 359.99f), safeSat, 0.96f))
                },
                valueRange = 0f..1f,
                trackBrush = Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue.coerceIn(0f, 359.99f), 1f, 0.96f))),
                testTag = "sat_slider"
            )
        }
    }
}
