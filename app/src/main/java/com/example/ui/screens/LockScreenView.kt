package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.ActiveSheet
import com.example.model.BackdropTone
import com.example.model.ClockFontStyle
import com.example.model.ClockLayoutMode
import com.example.model.ClockRenderMode
import com.example.model.FocusMode
import com.example.model.GlassAppearanceMode
import com.example.model.LockScreenUiState
import com.example.model.LockWidgetType
import com.example.model.NumeralScript
import com.example.model.ShortcutAction
import com.example.model.WidgetDockPosition
import com.example.system.LockNotificationItem
import com.example.system.NotificationMediaHub
import com.example.system.SystemWidgetProviderEntry
import com.example.system.formatNumeralString
import com.example.ui.components.AddWidgetsSheet
import com.example.ui.components.ColorOsMusicCard
import com.example.ui.components.ColorOsWidgetGrid2x2
import com.example.ui.components.FocusModeSheet
import com.example.ui.components.FontAndColorSheet
import com.example.ui.components.GlassCircleButton
import com.example.ui.components.GlassPillButton
import com.example.ui.components.HostedSystemWidgetsStrip
import com.example.ui.components.Ios27WidgetFramePreview
import com.example.ui.components.LiquidGlassClock
import com.example.ui.components.LiquidGlassMiniCapsule
import com.example.ui.components.LockScreenSetupSheet
import com.example.ui.components.LockScreenWidgetsDockRow
import com.example.ui.components.NotificationsSheet
import com.example.ui.components.RainbowHuePickerSheet
import com.example.ui.components.ShortcutPickerSheet
import com.example.ui.components.WallpaperWithDepthLayer
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.shortcutIconFor
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.OutfitFont
import kotlin.math.abs

private const val CUSTOMIZE_HOLD_DURATION_MS = 1150L
private const val HOLD_VISUAL_DELAY_MS = 180L

@Composable
fun LockScreenView(
    state: LockScreenUiState,
    isCustomizeMode: Boolean,
    onOpenCollections: () -> Unit,
    onSwipeUpUnlock: () -> Unit,
    onCancelCustomize: () -> Unit,
    onDoneCustomize: () -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit,
    onCloseSheet: () -> Unit,
    onClockStretchChange: (Float) -> Unit,
    onClockOffsetYChange: (Float) -> Unit,
    onClockOffsetChange: (Float, Float) -> Unit,
    onWidgetOffsetChange: (Float, Float) -> Unit,
    onClockTiltChange: (Float) -> Unit,
    onSelectFont: (ClockFontStyle) -> Unit,
    onSelectScript: (NumeralScript) -> Unit,
    onSelectRenderMode: (ClockRenderMode) -> Unit,
    onSelectColor: (Color, Boolean) -> Unit,
    onSelectSecondaryColor: (Color) -> Unit,
    onToggleDoubleColor: () -> Unit,
    onToggleSplitWidgetGrid: () -> Unit,
    onResetLayoutPositions: () -> Unit,
    onWeightChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onToggleDepth: () -> Unit,
    onCycleTone: () -> Unit,
    onToggleSpatialBoost: () -> Unit,
    onSelectGlassMode: (GlassAppearanceMode) -> Unit,
    onGlassClarityChange: (Float) -> Unit,
    onSelectClockLayout: (ClockLayoutMode) -> Unit,
    onSelectWidgetDock: (WidgetDockPosition) -> Unit,
    onToggleSpatialParallax: () -> Unit,
    onToggleWallpaperExtend: () -> Unit,
    onToggleWidget: (LockWidgetType) -> Unit,
    onPinSystemWidget: (SystemWidgetProviderEntry) -> Unit,
    onRemoveSystemWidget: (Int) -> Unit,
    onSetShortcut: (Boolean, ShortcutAction) -> Unit,
    onSetFocusMode: (FocusMode) -> Unit,
    onTriggerShortcut: (ShortcutAction) -> Unit,
    onTriggerWidget: (LockWidgetType) -> Unit,
    onToggleOverlayLock: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onDoubleTapScreenOff: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onSetStaticWallpaper: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onToggleHideLauncher: (Boolean) -> Unit,
    onOpenMediaApp: () -> Unit,
    onOpenAudioOutput: () -> Unit,
    onOpenNotification: (LockNotificationItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = state.displayedProfile
    val telemetry = state.telemetry
    val isSheetOpen = state.activeSheet != ActiveSheet.NONE
    val haptic = LocalHapticFeedback.current
    var isHoldingCustomize by remember { mutableStateOf(false) }

    val notifications by NotificationMediaHub.notifications.collectAsStateWithLifecycle()
    val mediaState by NotificationMediaHub.mediaState.collectAsStateWithLifecycle()
    val isListenerConnected by NotificationMediaHub.listenerConnected.collectAsStateWithLifecycle()
    val totalNotifCount = remember(notifications) { notifications.sumOf { it.count } }
    val localContext = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(state.hasNotificationAccess, state.activeSheet) {
        if (state.hasNotificationAccess) {
            NotificationMediaHub.requestRefresh(localContext)
        }
    }

    var isMusicMinimized by remember { mutableStateOf(false) }
    var capsuleShowsNotification by remember { mutableStateOf(false) }
    var prevNotifCount by remember { mutableIntStateOf(totalNotifCount) }
    var prevMediaPresent by remember { mutableStateOf(mediaState != null) }

    LaunchedEffect(mediaState != null) {
        val nowPresent = mediaState != null
        if (!nowPresent) {
            isMusicMinimized = false
        } else if (!prevMediaPresent) {
            isMusicMinimized = false
        }
        prevMediaPresent = nowPresent
    }

    LaunchedEffect(totalNotifCount) {
        if (totalNotifCount > prevNotifCount) {
            capsuleShowsNotification = true
        } else if (totalNotifCount == 0) {
            capsuleShowsNotification = false
        }
        prevNotifCount = totalNotifCount
    }

    val latestOnOpenCollections by rememberUpdatedState(onOpenCollections)
    val latestOnSwipeUpUnlock by rememberUpdatedState(onSwipeUpUnlock)
    val latestOnDoubleTapScreenOff by rememberUpdatedState(onDoubleTapScreenOff)
    val latestClockOffsetX by rememberUpdatedState(profile.clockOffsetXFraction)
    val latestClockOffsetY by rememberUpdatedState(profile.clockOffsetYFraction)
    val latestOnClockOffsetChange by rememberUpdatedState(onClockOffsetChange)
    val latestWidgetOffsetX by rememberUpdatedState(profile.widgetOffsetXFraction)
    val latestWidgetOffsetY by rememberUpdatedState(profile.widgetOffsetYFraction)
    val latestOnWidgetOffsetChange by rememberUpdatedState(onWidgetOffsetChange)

    val holdScale by animateFloatAsState(
        targetValue = if (isHoldingCustomize) 0.962f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "hold_customize_scale"
    )

    val useGrid2x2 = profile.useSplitWidgetGrid || profile.clockLayoutMode.isLeftSplit
    val isLeftSplit = profile.clockLayoutMode.isLeftSplit
    val moveWidgetsCd = stringResource(R.string.cd_move_widgets)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        // Separated top Day & Date row (stays cleanly anchored near top even when clock stretches ultra-tall or moves down!)
        val topDockExtraOffset = if (!useGrid2x2 && profile.widgetDockPosition == WidgetDockPosition.TOP && profile.clockLayoutMode.isFullClock) 64.dp else 0.dp
        val baseClockTop = if (isLeftSplit) screenHeight * 0.145f else screenHeight * 0.132f + topDockExtraOffset
        val clockTopOffset = (baseClockTop + screenHeight * profile.clockOffsetYFraction.coerceIn(-0.08f, 0.52f))
            .coerceAtLeast(56.dp)
        val clockBaseHeight = if (isLeftSplit) {
            (screenHeight * 0.175f).coerceIn(112.dp, 162.dp)
        } else {
            (screenHeight * 0.145f).coerceIn(96.dp, 138.dp)
        }
        val density = LocalDensity.current
        val screenWidthPx = with(density) { screenWidth.toPx() }.coerceAtLeast(1f)
        val screenHeightPx = with(density) { screenHeight.toPx() }.coerceAtLeast(1f)

        WallpaperWithDepthLayer(
            profile = profile,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = holdScale
                    scaleY = holdScale
                }
                .then(
                    if (!isCustomizeMode && !isSheetOpen) {
                        Modifier.pointerInput(Unit) {
                            val touchSlop = viewConfiguration.touchSlop
                            val swipeUnlockPx = 110.dp.toPx()
                            val doubleTapMaxDistPx = 64.dp.toPx()
                            val doubleTapWindowMs = 310L
                            var lastTapUpTimeMs = 0L
                            var lastTapX = 0f
                            var lastTapY = 0f
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = true)
                                val downPos = down.position
                                val startTime = System.currentTimeMillis()
                                var totalDragY = 0f
                                var totalDragAbs = 0f
                                var holdTriggered = false
                                var visualShown = false

                                while (true) {
                                    val elapsed = System.currentTimeMillis() - startTime
                                    val remaining = (CUSTOMIZE_HOLD_DURATION_MS - elapsed).coerceAtLeast(0L)
                                    val nextTimeout = if (!visualShown) {
                                        (HOLD_VISUAL_DELAY_MS - elapsed).coerceAtLeast(1L).coerceAtMost(remaining.coerceAtLeast(1L))
                                    } else {
                                        remaining.coerceAtLeast(1L)
                                    }

                                    val event = withTimeoutOrNull(nextTimeout) {
                                        awaitPointerEvent()
                                    }

                                    if (event == null) {
                                        val nowElapsed = System.currentTimeMillis() - startTime
                                        if (totalDragAbs < touchSlop * 1.5f) {
                                            if (nowElapsed >= CUSTOMIZE_HOLD_DURATION_MS) {
                                                holdTriggered = true
                                                isHoldingCustomize = false
                                                lastTapUpTimeMs = 0L
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                latestOnOpenCollections()
                                                break
                                            } else if (nowElapsed >= HOLD_VISUAL_DELAY_MS && !visualShown) {
                                                visualShown = true
                                                isHoldingCustomize = true
                                            }
                                        }
                                        continue
                                    }

                                    val pointer = event.changes.firstOrNull { it.id == down.id }
                                    if (pointer == null || !pointer.pressed) {
                                        val upTime = System.currentTimeMillis()
                                        val tapDuration = upTime - startTime
                                        isHoldingCustomize = false
                                        if (!holdTriggered && totalDragY < -swipeUnlockPx) {
                                            lastTapUpTimeMs = 0L
                                            latestOnSwipeUpUnlock()
                                        } else if (!holdTriggered && totalDragAbs < touchSlop * 1.5f && tapDuration < 340L) {
                                            val dt = upTime - lastTapUpTimeMs
                                            val dx = downPos.x - lastTapX
                                            val dy = downPos.y - lastTapY
                                            if (lastTapUpTimeMs > 0L && dt in 45L..doubleTapWindowMs &&
                                                (dx * dx + dy * dy) <= doubleTapMaxDistPx * doubleTapMaxDistPx
                                            ) {
                                                lastTapUpTimeMs = 0L
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                latestOnDoubleTapScreenOff()
                                            } else {
                                                lastTapUpTimeMs = upTime
                                                lastTapX = downPos.x
                                                lastTapY = downPos.y
                                            }
                                        } else {
                                            lastTapUpTimeMs = 0L
                                        }
                                        break
                                    }

                                    val delta = pointer.positionChange()
                                    totalDragY += delta.y
                                    totalDragAbs += abs(delta.x) + abs(delta.y)
                                    if (totalDragAbs > touchSlop * 1.5f && isHoldingCustomize) {
                                        isHoldingCustomize = false
                                    }
                                }
                                isHoldingCustomize = false
                            }
                        }
                    } else if (isSheetOpen) {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures(onTap = { onCloseSheet() })
                        }
                    } else {
                        Modifier.pointerInput(Unit) {
                            var accumulated = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { accumulated = 0f },
                                onHorizontalDrag = { _, dragAmount -> accumulated += dragAmount },
                                onDragEnd = {
                                    if (abs(accumulated) > 90f) {
                                        onCycleTone()
                                    }
                                }
                            )
                        }
                    }
                ),
            topDateContent = {
                val isCompactClock = profile.clockLayoutMode == ClockLayoutMode.COMPACT
                val headerInk = if (profile.preset.darkHeaderInk) Color(0xFF1F241D) else Color.White
                val compactFormattedTime = remember(telemetry.formattedTime, profile.numeralScript) {
                    formatNumeralString(telemetry.formattedTime, profile.numeralScript)
                }
                if (isLeftSplit) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(
                                end = 24.dp,
                                top = if (isCustomizeMode && !isSheetOpen) screenHeight * 0.125f else screenHeight * 0.115f
                            )
                            .then(
                                if (isCustomizeMode && !isSheetOpen) {
                                    Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                        .clickable { onOpenSheet(ActiveSheet.ADD_WIDGETS) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                } else Modifier
                            ),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = telemetry.dateLabel,
                            color = headerInk.copy(alpha = 0.94f),
                            fontFamily = OutfitFont,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.2.sp
                        )
                        if (profile.showBatteryInDateRow) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                    contentDescription = null,
                                    tint = if (telemetry.isCharging) ActiveGreen else headerInk.copy(alpha = 0.80f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${telemetry.batteryPercent}%",
                                    color = headerInk.copy(alpha = 0.86f),
                                    fontFamily = OutfitFont,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(
                                start = if (isCompactClock) 20.dp else 0.dp,
                                end = if (isCompactClock) 20.dp else 0.dp,
                                top = if (isCustomizeMode && !isSheetOpen) 52.dp else 28.dp
                            ),
                        horizontalAlignment = if (isCompactClock) Alignment.Start else Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier
                                .then(
                                    if (isCustomizeMode && !isSheetOpen) {
                                        Modifier
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(16.dp))
                                            .clickable {
                                                if (isCompactClock) {
                                                    onOpenSheet(ActiveSheet.FONT_AND_COLOR)
                                                } else {
                                                    onOpenSheet(ActiveSheet.ADD_WIDGETS)
                                                }
                                            }
                                            .padding(horizontal = if (isCompactClock) 12.dp else 16.dp, vertical = 6.dp)
                                    } else {
                                        Modifier.padding(horizontal = if (isCompactClock) 4.dp else 14.dp, vertical = 4.dp)
                                    }
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (isCompactClock) {
                                Text(
                                    text = compactFormattedTime,
                                    color = Color.White,
                                    fontFamily = OutfitFont,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp
                                )
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(18.dp)
                                        .background(Color.White.copy(alpha = 0.45f))
                                )
                            }
                            Text(
                                text = telemetry.dateLabel,
                                color = Color.White.copy(alpha = 0.96f),
                                fontFamily = OutfitFont,
                                fontSize = if (isCompactClock) 16.sp else 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.3.sp
                            )
                            if (profile.showBatteryInDateRow) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                        contentDescription = null,
                                        tint = if (telemetry.isCharging) ActiveGreen else Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${telemetry.batteryPercent}%",
                                        color = Color.White.copy(alpha = 0.92f),
                                        fontFamily = OutfitFont,
                                        fontSize = if (isCompactClock) 14.sp else 16.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        // Optional iOS 27 Top Widget Dock right below compact date/clock row
                        if (!useGrid2x2 && isCompactClock && profile.widgetDockPosition == WidgetDockPosition.TOP) {
                            val widgetDragMod = Modifier
                                .graphicsLayer {
                                    translationX = screenWidthPx * profile.widgetOffsetXFraction
                                    translationY = screenHeightPx * profile.widgetOffsetYFraction
                                }
                                .then(
                                    if (isCustomizeMode && !isSheetOpen) {
                                        Modifier.pointerInput(Unit) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                val nx = (latestWidgetOffsetX + drag.x / screenWidthPx).coerceIn(-0.42f, 0.42f)
                                                val ny = (latestWidgetOffsetY + drag.y / screenHeightPx).coerceIn(-0.68f, 0.48f)
                                                latestOnWidgetOffsetChange(nx, ny)
                                            }
                                        }
                                    } else Modifier
                                )
                            if (!isCustomizeMode && profile.activeWidgets.isNotEmpty()) {
                                LockScreenWidgetsDockRow(
                                    widgets = profile.activeWidgets,
                                    telemetry = telemetry,
                                    useSquircle = profile.useSquircleWidgets,
                                    onWidgetClick = onTriggerWidget,
                                    modifier = widgetDragMod.padding(vertical = 14.dp)
                                )
                            } else if (isCustomizeMode && !isSheetOpen) {
                                Ios27WidgetFramePreview(
                                    widgets = profile.activeWidgets,
                                    telemetry = telemetry,
                                    useSquircle = profile.useSquircleWidgets,
                                    onTapFrame = { onOpenSheet(ActiveSheet.ADD_WIDGETS) },
                                    onRemoveWidget = null,
                                    modifier = widgetDragMod
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp)
                                        .testTag("add_widgets_slot_top")
                                )
                            }
                        }
                    }
                }
            },
            clockContent = {
                if (profile.clockLayoutMode.isFullClock) {
                    val stackedTopShift = if (profile.clockLayoutMode.isStacked && !isLeftSplit) {
                        (clockTopOffset * 0.90f).coerceAtLeast(56.dp)
                    } else {
                        clockTopOffset
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = stackedTopShift),
                        contentAlignment = if (isLeftSplit) Alignment.TopStart else Alignment.TopCenter
                    ) {
                        LiquidGlassClock(
                            rawTime = telemetry.formattedTime,
                            fontStyle = profile.fontStyle,
                            numeralScript = profile.numeralScript,
                            renderMode = profile.renderMode,
                            tintColor = profile.clockColor,
                            useDoubleColor = profile.useDoubleColor,
                            secondaryTintColor = profile.secondaryClockColor,
                            horizontalAlign = if (isLeftSplit) Alignment.Start else Alignment.CenterHorizontally,
                            fontWeightFraction = profile.fontWeightFraction,
                            glassOpacity = profile.glassOpacity,
                            stretchY = profile.clockStretchY,
                            layoutMode = profile.clockLayoutMode,
                            tiltDegrees = profile.clockTiltDegrees,
                            isInteractiveFrame = isCustomizeMode && !isSheetOpen,
                            showSelectionOutline = isCustomizeMode && (state.activeSheet == ActiveSheet.FONT_AND_COLOR || state.activeSheet == ActiveSheet.NONE),
                            baseHeight = clockBaseHeight,
                            modifier = Modifier
                                .then(
                                    if (isLeftSplit) {
                                        Modifier
                                            .padding(start = 10.dp)
                                            .width(screenWidth * 0.50f)
                                    } else {
                                        Modifier.fillMaxWidth()
                                    }
                                )
                                .graphicsLayer {
                                    translationX = screenWidthPx * profile.clockOffsetXFraction
                                },
                            onTapClock = if (isCustomizeMode) {
                                {
                                    if (state.activeSheet == ActiveSheet.FONT_AND_COLOR) {
                                        onCloseSheet()
                                    } else {
                                        onOpenSheet(ActiveSheet.FONT_AND_COLOR)
                                    }
                                }
                            } else null,
                            onStretchChange = onClockStretchChange,
                            onOffsetDrag = if (isCustomizeMode && !isSheetOpen) {
                                { dragX, dragY ->
                                    val nextX = (latestClockOffsetX + (dragX / screenWidthPx)).coerceIn(-0.42f, 0.42f)
                                    val nextY = (latestClockOffsetY + (dragY / screenHeightPx)).coerceIn(-0.08f, 0.52f)
                                    latestOnClockOffsetChange(nextX, nextY)
                                }
                            } else null
                        )
                    }
                }
            },
            overlayContent = {
                val freeWidgetDragModifier = Modifier
                    .graphicsLayer {
                        translationX = screenWidthPx * profile.widgetOffsetXFraction
                        translationY = screenHeightPx * profile.widgetOffsetYFraction
                    }
                    .then(
                        if (isCustomizeMode && !isSheetOpen) {
                            Modifier.pointerInput(Unit) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    val nx = (latestWidgetOffsetX + drag.x / screenWidthPx).coerceIn(-0.42f, 0.42f)
                                    val ny = (latestWidgetOffsetY + drag.y / screenHeightPx).coerceIn(-0.68f, 0.48f)
                                    latestOnWidgetOffsetChange(nx, ny)
                                }
                            }
                        } else Modifier
                    )

                // Draggable 2×2 frosted glass widget grid (matches ColorOS split-left photo!)
                if (useGrid2x2 && profile.activeWidgets.isNotEmpty() && (!isCustomizeMode || !isSheetOpen)) {
                    val defaultGridAlign = if (isLeftSplit) Alignment.TopEnd else Alignment.TopCenter
                    val defaultGridTop = if (isLeftSplit) screenHeight * 0.215f else screenHeight * 0.43f
                    val defaultGridEnd = if (isLeftSplit) 20.dp else 0.dp
                    Box(
                        modifier = Modifier
                            .align(defaultGridAlign)
                            .statusBarsPadding()
                            .padding(end = defaultGridEnd, top = defaultGridTop)
                            .then(freeWidgetDragModifier)
                            .testTag("split_widget_grid_container")
                    ) {
                        ColorOsWidgetGrid2x2(
                            widgets = profile.activeWidgets,
                            telemetry = telemetry,
                            darkInk = profile.preset.darkHeaderInk,
                            showFrame = isCustomizeMode && !isSheetOpen,
                            onWidgetClick = { w ->
                                if (isCustomizeMode) {
                                    onOpenSheet(ActiveSheet.ADD_WIDGETS)
                                } else {
                                    onTriggerWidget(w)
                                }
                            }
                        )
                    }
                }

                if (!isCustomizeMode) {
                    val activeMedia = mediaState
                    val showExpandedMusic = profile.showMusicWidget && activeMedia != null && !isMusicMinimized
                    val minimizedMediaForCapsule = if (profile.showMusicWidget && activeMedia != null && isMusicMinimized) activeMedia else null
                    val latestNotif = notifications.firstOrNull()
                    val showNotifInCapsule = profile.showNotificationPill && latestNotif != null

                    val showTopDockInOverlay = !useGrid2x2 &&
                        profile.widgetDockPosition == WidgetDockPosition.TOP &&
                        profile.clockLayoutMode.isFullClock &&
                        profile.activeWidgets.isNotEmpty()
                    val showBottomWidgets = !useGrid2x2 &&
                        profile.widgetDockPosition == WidgetDockPosition.BOTTOM &&
                        profile.activeWidgets.isNotEmpty()

                    if (showTopDockInOverlay && !showExpandedMusic) {
                        LockScreenWidgetsDockRow(
                            widgets = profile.activeWidgets,
                            telemetry = telemetry,
                            useSquircle = profile.useSquircleWidgets,
                            onWidgetClick = onTriggerWidget,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 64.dp)
                                .then(freeWidgetDragModifier)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, bottom = 0.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Smooth morph between expanded Liquid Glass Music Player Card and 4 Squircle Widgets
                        AnimatedContent(
                            targetState = showExpandedMusic,
                            transitionSpec = {
                                (fadeIn(tween(220)) + slideInVertically(tween(260)) { if (targetState) -it / 3 else it / 3 }) togetherWith
                                    (fadeOut(tween(170)) + slideOutVertically(tween(220)) { if (targetState) it / 3 else -it / 3 })
                            },
                            label = "music_widgets_morph"
                        ) { showMusicCard ->
                            if (showMusicCard && activeMedia != null) {
                                ColorOsMusicCard(
                                    media = activeMedia,
                                    onPlayPause = NotificationMediaHub::togglePlayPause,
                                    onPrev = NotificationMediaHub::skipPrevious,
                                    onNext = NotificationMediaHub::skipNext,
                                    onSeek = NotificationMediaHub::seekTo,
                                    onOpenApp = onOpenMediaApp,
                                    onOpenOutput = onOpenAudioOutput,
                                    onMinimizeToCapsule = {
                                        isMusicMinimized = true
                                        capsuleShowsNotification = false
                                    },
                                    modifier = Modifier.padding(bottom = 18.dp)
                                )
                            } else if (showBottomWidgets || profile.hostedAppWidgetIds.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 22.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (profile.hostedAppWidgetIds.isNotEmpty()) {
                                        HostedSystemWidgetsStrip(
                                            widgetIds = profile.hostedAppWidgetIds,
                                            isCustomizeMode = false,
                                            onRemoveWidgetId = {}
                                        )
                                    }
                                    if (showBottomWidgets) {
                                        LockScreenWidgetsDockRow(
                                            widgets = profile.activeWidgets,
                                            telemetry = telemetry,
                                            useSquircle = profile.useSquircleWidgets,
                                            onWidgetClick = onTriggerWidget,
                                            modifier = freeWidgetDragModifier
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(0.dp))
                            }
                        }

                        // Focus pill sits cleanly above bottom row when active
                        if (profile.focusMode != FocusMode.NONE) {
                            GlassPillButton(
                                text = profile.focusMode.label,
                                leadingIcon = Icons.Rounded.Link,
                                darkStyle = true,
                                onClick = { onOpenSheet(ActiveSheet.FOCUS_MODE) },
                                modifier = Modifier.padding(bottom = 12.dp),
                                testTag = "live_focus_pill"
                            )
                        }

                        // Bottom Row: Flashlight — Shared Liquid Glass Mini Capsule (Song Menu / Notification) — Camera
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (profile.leftShortcut != ShortcutAction.NONE) {
                                GlassCircleButton(
                                    icon = shortcutIconFor(profile.leftShortcut, telemetry.isTorchOn),
                                    contentDescription = profile.leftShortcut.label,
                                    isActive = profile.leftShortcut == ShortcutAction.FLASHLIGHT && telemetry.isTorchOn,
                                    onClick = { onTriggerShortcut(profile.leftShortcut) },
                                    visualSize = 52.dp,
                                    testTag = "live_shortcut_left"
                                )
                            } else {
                                Spacer(modifier = Modifier.size(52.dp))
                            }

                            if (minimizedMediaForCapsule != null || showNotifInCapsule) {
                                LiquidGlassMiniCapsule(
                                    minimizedMedia = minimizedMediaForCapsule,
                                    latestNotif = if (showNotifInCapsule) latestNotif else null,
                                    totalNotifCount = totalNotifCount,
                                    preferNotification = capsuleShowsNotification,
                                    onToggleMode = { showNotif -> capsuleShowsNotification = showNotif },
                                    onExpandMusic = { isMusicMinimized = false },
                                    onPlayPause = NotificationMediaHub::togglePlayPause,
                                    onNext = NotificationMediaHub::skipNext,
                                    onOpenNotifications = { onOpenSheet(ActiveSheet.NOTIFICATIONS) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }

                            if (profile.rightShortcut != ShortcutAction.NONE) {
                                GlassCircleButton(
                                    icon = shortcutIconFor(profile.rightShortcut, telemetry.isTorchOn),
                                    contentDescription = profile.rightShortcut.label,
                                    isActive = profile.rightShortcut == ShortcutAction.FLASHLIGHT && telemetry.isTorchOn,
                                    onClick = { onTriggerShortcut(profile.rightShortcut) },
                                    visualSize = 52.dp,
                                    testTag = "live_shortcut_right"
                                )
                            } else {
                                Spacer(modifier = Modifier.size(52.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Sleek low-slung custom home nav gesture pill (system Android nav buttons hidden on lock screen)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.60f)
                                .height(18.dp)
                                .testTag("home_gesture_bar"),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 5.dp)
                                    .width(138.dp)
                                    .height(4.5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.92f))
                            )
                        }
                    }
                }

                // Customize Mode Overlay
                if (isCustomizeMode) {
                    if (!isSheetOpen) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassPillButton(
                                text = stringResource(R.string.label_cancel),
                                onClick = onCancelCustomize,
                                testTag = "customize_cancel_button"
                            )
                            GlassPillButton(
                                text = stringResource(R.string.label_done),
                                onClick = onDoneCustomize,
                                testTag = "customize_done_button"
                            )
                        }
                    }

                    if (!isSheetOpen &&
                        !useGrid2x2 &&
                        profile.widgetDockPosition == WidgetDockPosition.TOP &&
                        profile.clockLayoutMode.isFullClock
                    ) {
                        Ios27WidgetFramePreview(
                            widgets = profile.activeWidgets,
                            telemetry = telemetry,
                            useSquircle = profile.useSquircleWidgets,
                            onTapFrame = { onOpenSheet(ActiveSheet.ADD_WIDGETS) },
                            onRemoveWidget = null,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 88.dp)
                                .then(freeWidgetDragModifier)
                                .testTag("add_widgets_slot")
                        )
                    }

                    AnimatedVisibility(
                        visible = !isSheetOpen,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassCircleButton(
                                    icon = Icons.Rounded.Layers,
                                    contentDescription = stringResource(R.string.cd_depth_effect),
                                    isActive = profile.depthEffectEnabled,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleDepth()
                                    },
                                    visualSize = 46.dp,
                                    testTag = "depth_effect_toggle"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleSpatialParallax()
                                        }
                                        .testTag("spatial_3d_quick_toggle"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .liquidGlassSurface(
                                                shape = CircleShape,
                                                darkFrost = !profile.spatialParallaxEnabled,
                                                fillOpacity = if (profile.spatialParallaxEnabled) 0.44f else 0.16f,
                                                borderOpacity = if (profile.spatialParallaxEnabled) 0.92f else 0.72f,
                                                cornerRadiusHint = 23.dp
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_spatial_3d),
                                            contentDescription = stringResource(R.string.cd_spatial_3d),
                                            tint = if (profile.spatialParallaxEnabled) Color.White else Color.White.copy(alpha = 0.88f),
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                                GlassCircleButton(
                                    icon = Icons.Rounded.Contrast,
                                    contentDescription = stringResource(R.string.cd_contrast_mode),
                                    isActive = profile.spatialDarkBoost,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleSpatialBoost()
                                    },
                                    visualSize = 46.dp,
                                    testTag = "contrast_toggle"
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            if (profile.hostedAppWidgetIds.isNotEmpty()) {
                                HostedSystemWidgetsStrip(
                                    widgetIds = profile.hostedAppWidgetIds,
                                    isCustomizeMode = true,
                                    onRemoveWidgetId = onRemoveSystemWidget,
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )
                            }

                            if (!useGrid2x2 && profile.widgetDockPosition == WidgetDockPosition.BOTTOM) {
                                Ios27WidgetFramePreview(
                                    widgets = profile.activeWidgets,
                                    telemetry = telemetry,
                                    useSquircle = profile.useSquircleWidgets,
                                    onTapFrame = { onOpenSheet(ActiveSheet.ADD_WIDGETS) },
                                    onRemoveWidget = null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(freeWidgetDragModifier)
                                        .testTag("add_widgets_slot")
                                )

                                Spacer(modifier = Modifier.height(16.dp))
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                GlassCircleButton(
                                    icon = shortcutIconFor(profile.leftShortcut, telemetry.isTorchOn),
                                    contentDescription = stringResource(R.string.cd_remove_shortcut),
                                    onClick = { onOpenSheet(ActiveSheet.SHORTCUT_LEFT) },
                                    visualSize = 54.dp,
                                    showMinusBadge = true,
                                    testTag = "customize_shortcut_left"
                                )

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clickable(onClick = onCycleTone)
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .testTag("cycle_backdrop_tone")
                                ) {
                                    Text(
                                        text = stringResource(R.string.label_ios_27),
                                        color = Color.White,
                                        fontFamily = OutfitFont,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        BackdropTone.entries.forEach { tone ->
                                            val selected = tone == profile.backdropTone
                                            Box(
                                                modifier = Modifier
                                                    .size(if (selected) 7.dp else 6.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (selected) Color.White else Color.White.copy(alpha = 0.42f)
                                                    )
                                            )
                                        }
                                    }
                                }

                                GlassCircleButton(
                                    icon = shortcutIconFor(profile.rightShortcut, telemetry.isTorchOn),
                                    contentDescription = stringResource(R.string.cd_remove_shortcut),
                                    onClick = { onOpenSheet(ActiveSheet.SHORTCUT_RIGHT) },
                                    visualSize = 54.dp,
                                    showMinusBadge = true,
                                    testTag = "customize_shortcut_right"
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = state.activeSheet == ActiveSheet.FONT_AND_COLOR,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        FontAndColorSheet(
                            profile = profile,
                            onSelectFont = onSelectFont,
                            onSelectScript = onSelectScript,
                            onWeightChange = onWeightChange,
                            onOpacityChange = onOpacityChange,
                            onStretchChange = onClockStretchChange,
                            onOffsetYChange = onClockOffsetYChange,
                            onTiltChange = onClockTiltChange,
                            onSelectColor = onSelectColor,
                            onSelectSecondaryColor = onSelectSecondaryColor,
                            onToggleDoubleColor = onToggleDoubleColor,
                            onToggleSplitWidgetGrid = onToggleSplitWidgetGrid,
                            onResetLayoutPositions = onResetLayoutPositions,
                            onSelectRenderMode = onSelectRenderMode,
                            onToggleSpatialBoost = onToggleSpatialBoost,
                            onSelectGlassMode = onSelectGlassMode,
                            onGlassClarityChange = onGlassClarityChange,
                            onSelectClockLayout = onSelectClockLayout,
                            onSelectWidgetDock = onSelectWidgetDock,
                            onToggleSpatialParallax = onToggleSpatialParallax,
                            onToggleWallpaperExtend = onToggleWallpaperExtend,
                            onOpenRainbowPicker = { onOpenSheet(ActiveSheet.RAINBOW_COLOR) },
                            onClose = onCloseSheet
                        )
                    }

                    AnimatedVisibility(
                        visible = state.activeSheet == ActiveSheet.ADD_WIDGETS,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Ios27WidgetFramePreview(
                                widgets = profile.activeWidgets,
                                telemetry = telemetry,
                                useSquircle = profile.useSquircleWidgets,
                                onTapFrame = onCloseSheet,
                                onRemoveWidget = onToggleWidget,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            AddWidgetsSheet(
                                activeWidgets = profile.activeWidgets,
                                telemetry = telemetry,
                                onToggleWidget = onToggleWidget,
                                onPinSystemWidget = onPinSystemWidget,
                                onClose = onCloseSheet
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = state.activeSheet == ActiveSheet.SHORTCUT_LEFT,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        ShortcutPickerSheet(
                            isLeft = true,
                            currentAction = profile.leftShortcut,
                            onSelect = { onSetShortcut(true, it) },
                            onClose = onCloseSheet
                        )
                    }

                    AnimatedVisibility(
                        visible = state.activeSheet == ActiveSheet.SHORTCUT_RIGHT,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        ShortcutPickerSheet(
                            isLeft = false,
                            currentAction = profile.rightShortcut,
                            onSelect = { onSetShortcut(false, it) },
                            onClose = onCloseSheet
                        )
                    }

                    AnimatedVisibility(
                        visible = state.activeSheet == ActiveSheet.RAINBOW_COLOR,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        RainbowHuePickerSheet(
                            currentColor = profile.clockColor,
                            onColorSelected = { onSelectColor(it, false) },
                            onClose = { onOpenSheet(ActiveSheet.FONT_AND_COLOR) }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !isCustomizeMode && state.activeSheet == ActiveSheet.FOCUS_MODE,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    FocusModeSheet(
                        currentMode = profile.focusMode,
                        onSelect = onSetFocusMode,
                        onClose = onCloseSheet
                    )
                }

                AnimatedVisibility(
                    visible = !isCustomizeMode && state.activeSheet == ActiveSheet.NOTIFICATIONS,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    NotificationsSheet(
                        notifications = notifications,
                        hasAccess = state.hasNotificationAccess,
                        isListenerConnected = isListenerConnected,
                        onOpenItem = onOpenNotification,
                        onGrantAccess = onRequestNotificationAccess,
                        onReconnect = {
                            NotificationMediaHub.ensureListenerBound(localContext, forceRebind = true)
                        },
                        onClose = onCloseSheet
                    )
                }

                AnimatedVisibility(
                    visible = state.activeSheet == ActiveSheet.LOCK_SETUP,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    LockScreenSetupSheet(
                        overlayEnabled = state.showOnLockScreenEnabled,
                        hasOverlayPermission = state.hasOverlayPermission,
                        hasNotificationAccess = state.hasNotificationAccess,
                        hasAccessibilityScreenOff = state.hasAccessibilityScreenOff,
                        isLauncherHidden = state.isLauncherHidden,
                        onToggleOverlay = onToggleOverlayLock,
                        onRequestOverlayPermission = onRequestOverlayPermission,
                        onRequestNotificationAccess = onRequestNotificationAccess,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onSetStaticWallpaper = onSetStaticWallpaper,
                        onOpenSecuritySettings = onOpenSecuritySettings,
                        onToggleHideLauncher = onToggleHideLauncher,
                        onClose = onCloseSheet
                    )
                }
            }
        )
    }
}
