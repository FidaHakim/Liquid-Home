package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.lerp
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.example.model.DateHeaderStyle
import com.example.model.FocusMode
import com.example.model.GlassAppearanceMode
import com.example.model.LockScreenUiState
import com.example.model.LockWidgetType
import com.example.model.NumeralScript
import com.example.model.PresetWallpaper
import com.example.model.ShortcutAction
import com.example.model.WidgetDockPosition
import com.example.system.LockNotificationItem
import com.example.system.NotificationMediaHub
import com.example.system.SystemWidgetProviderEntry
import com.example.system.formatNumeralString
import com.example.ui.components.AddWidgetsSheet
import com.example.ui.components.ChargingAnimationOverlay
import com.example.ui.components.ColorOsMusicCard
import com.example.ui.components.ColorOsNotificationCardStack
import com.example.ui.components.ColorOsTorchLiveCard
import com.example.ui.components.ColorOsWidgetColumn1x4
import com.example.ui.components.ColorOsWidgetGrid2x2
import com.example.ui.components.ColorOsWidgetRow1x4
import com.example.ui.components.FocusModeSheet
import com.example.ui.components.FontAndColorSheet
import com.example.ui.components.FullScreenLiveSpaceMusicPlayer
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
import com.example.ui.components.WallpaperAndDepthSheet
import com.example.ui.components.WallpaperWithDepthLayer
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.shortcutIconFor
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.OutfitFont
import androidx.compose.material3.minimumInteractiveComponentSize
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
    onRenameTheme: (String) -> Unit,
    onSelectDraftPreset: (PresetWallpaper) -> Unit,
    onPickDraftPhoto: (Boolean) -> Unit,
    onDetectDepthMask: () -> Unit,
    onDepthShiftChange: (Float) -> Unit,
    onSelectTone: (BackdropTone) -> Unit,
    onSelectDateStyle: (DateHeaderStyle) -> Unit,
    onToggleSquircleWidgets: () -> Unit,
    onToggleBatteryInDateRow: () -> Unit,
    onToggleShowMusicWidget: () -> Unit,
    onToggleShowNotificationPill: () -> Unit,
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
    onRequestDndAccess: () -> Unit,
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
    onTapBatteryCharging: () -> Unit = {},
    onDismissChargingOverlay: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val profile = state.displayedProfile
    val telemetry = state.telemetry
    val isSheetOpen = state.activeSheet != ActiveSheet.NONE
    val haptic = LocalHapticFeedback.current
    var isHoldingCustomize by remember { mutableStateOf(false) }
    var rainbowEditingSecondary by remember { mutableStateOf(false) }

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
    var isMusicFullscreen by remember { mutableStateOf(false) }
    var notificationsCollapsedToPill by remember { mutableStateOf(false) }
    var capsuleShowsNotification by remember { mutableStateOf(false) }
    var prevNotifCount by remember { mutableIntStateOf(totalNotifCount) }
    var prevMediaPresent by remember { mutableStateOf(mediaState != null) }

    // One-shot ColorOS 16 GPU wake/enter bloom settle (zero idle loops or battery drain)
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterProgress.snapTo(0f)
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
        )
    }

    LaunchedEffect(isCustomizeMode, profile.showMusicWidget) {
        if (isCustomizeMode || !profile.showMusicWidget) isMusicFullscreen = false
    }

    LaunchedEffect(notifications.isEmpty()) {
        if (notifications.isEmpty()) notificationsCollapsedToPill = false
    }

    LaunchedEffect(mediaState != null) {
        val nowPresent = mediaState != null
        if (!nowPresent) {
            isMusicMinimized = false
            isMusicFullscreen = false
        } else if (!prevMediaPresent) {
            isMusicMinimized = false
        }
        prevMediaPresent = nowPresent
    }

    LaunchedEffect(totalNotifCount) {
        if (totalNotifCount > prevNotifCount) {
            capsuleShowsNotification = true
            notificationsCollapsedToPill = false
        } else if (totalNotifCount == 0) {
            capsuleShowsNotification = false
            notificationsCollapsedToPill = false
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

    val isLeftSplit = profile.clockLayoutMode.isLeftSplit
    val useGrid2x2 = profile.useSplitWidgetGrid
    val showColumn1x4 = isLeftSplit && !useGrid2x2
    val moveWidgetsCd = stringResource(R.string.cd_move_widgets)
    val showFullscreenMusicNow = !isCustomizeMode && isMusicFullscreen && profile.showMusicWidget && mediaState != null
    val hasExpandedMusicOnSplit = !isCustomizeMode && !showFullscreenMusicNow && profile.showMusicWidget && mediaState != null && !isMusicMinimized
    val showLiveNotificationsOnLock = profile.showNotificationPill && notifications.isNotEmpty() && !notificationsCollapsedToPill && !isCustomizeMode && !showFullscreenMusicNow
    val showLiveTorchCard = !isCustomizeMode && !showFullscreenMusicNow && telemetry.isTorchOn
    val isExpandedLiveCards = isLeftSplit && !isCustomizeMode && !showFullscreenMusicNow &&
        (hasExpandedMusicOnSplit || showLiveNotificationsOnLock || showLiveTorchCard)
    val cardMorphProgress by animateFloatAsState(
        targetValue = if (isExpandedLiveCards) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
        label = "coloros_cards_morph"
    )

    // ColorOS 17 adaptive centered clock load: 0 (rest) -> 1 (ultra-tall) -> 2 (medium-tall) -> 3+ (compact)
    val centeredLiveCardLoad = if (!isCustomizeMode && !isLeftSplit && profile.clockLayoutMode.isFullClock && !showFullscreenMusicNow) {
        val musicCount = if (profile.showMusicWidget && mediaState != null && !isMusicMinimized) 1 else 0
        val notifCount = if (showLiveNotificationsOnLock) notifications.size.coerceAtMost(2) else 0
        val torchCount = if (showLiveTorchCard) 1 else 0
        (musicCount + notifCount + torchCount).coerceIn(0, 3)
    } else {
        0
    }

    BackHandler(enabled = (isMusicFullscreen || (isLeftSplit && showLiveNotificationsOnLock && !hasExpandedMusicOnSplit)) && !isCustomizeMode) {
        if (isMusicFullscreen) {
            isMusicFullscreen = false
        } else {
            notificationsCollapsedToPill = true
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        // Separated top Day & Date row (stays cleanly anchored near top even when clock stretches ultra-tall or moves down!)
        val topDockExtraOffset = if (!useGrid2x2 && profile.widgetDockPosition == WidgetDockPosition.TOP && profile.clockLayoutMode.isFullClock) 64.dp else 0.dp
        val baseClockTop = if (isLeftSplit) screenHeight * 0.118f else screenHeight * 0.095f + topDockExtraOffset
        val restClockTopOffset = (baseClockTop + screenHeight * profile.clockOffsetYFraction.coerceIn(-0.08f, 0.52f))
            .coerceAtLeast(68.dp)
        val expandedClockTopOffset = (screenHeight * 0.092f).coerceAtLeast(62.dp)
        val targetCenteredTopOffset = when (centeredLiveCardLoad) {
            1 -> (screenHeight * 0.098f).coerceAtLeast(78.dp)
            2 -> (screenHeight * 0.092f).coerceAtLeast(74.dp)
            3 -> (screenHeight * 0.088f).coerceAtLeast(70.dp)
            else -> restClockTopOffset
        }
        val clockTopOffset by animateDpAsState(
            targetValue = if (isLeftSplit) {
                lerp(restClockTopOffset, expandedClockTopOffset, cardMorphProgress)
            } else {
                targetCenteredTopOffset
            },
            animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
            label = "coloros17_clock_top"
        )
        val restClockBaseHeight = if (isLeftSplit) {
            (screenHeight * 0.145f).coerceIn(96.dp, 132.dp)
        } else {
            (screenHeight * 0.145f).coerceIn(96.dp, 138.dp)
        }
        val expandedClockBaseHeight = (screenHeight * 0.068f).coerceIn(48.dp, 62.dp)
        val targetCenteredBaseHeight = when (centeredLiveCardLoad) {
            1 -> (screenHeight * 0.135f).coerceIn(96.dp, 126.dp)
            2 -> (screenHeight * 0.118f).coerceIn(82.dp, 108.dp)
            3 -> (screenHeight * 0.094f).coerceIn(66.dp, 86.dp)
            else -> restClockBaseHeight
        }
        val clockBaseHeight by animateDpAsState(
            targetValue = if (isLeftSplit) {
                lerp(restClockBaseHeight, expandedClockBaseHeight, cardMorphProgress)
            } else {
                targetCenteredBaseHeight
            },
            animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
            label = "coloros17_clock_base_h"
        )
        val targetCenteredStretch = when (centeredLiveCardLoad) {
            1 -> profile.clockStretchY.coerceAtLeast(2.38f)
            2 -> 1.60f
            3 -> 0.78f
            else -> profile.clockStretchY
        }
        val effectiveSplitStretchY by animateFloatAsState(
            targetValue = if (isLeftSplit) {
                androidx.compose.ui.util.lerp(profile.clockStretchY, 0.96f, cardMorphProgress)
            } else {
                targetCenteredStretch
            },
            animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
            label = "coloros17_clock_stretch"
        )
        val density = LocalDensity.current
        val screenWidthPx = with(density) { screenWidth.toPx() }.coerceAtLeast(1f)
        val screenHeightPx = with(density) { screenHeight.toPx() }.coerceAtLeast(1f)

        WallpaperWithDepthLayer(
            profile = profile,
            isChargingOverlayVisible = state.showChargingOverlay && !isCustomizeMode,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val wakeScale = 1f + (1f - enterProgress.value) * 0.042f
                    scaleX = holdScale * wakeScale
                    scaleY = holdScale * wakeScale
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
                    // Subtle centered top lock icon matching ColorOS 16 Screenshots 22 & 23
                    if (!isCustomizeMode && !showFullscreenMusicNow) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = headerInk.copy(alpha = 0.92f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(top = 18.dp)
                                .size(20.dp)
                        )
                    }

                    // Rest state (Screenshot 23): date stack sits cleanly BELOW the tall clock on the left.
                    // Expanded state (Screenshot 22): date stack glides smoothly to TOP-RIGHT beside compact clock.
                    val restDateTop = (clockTopOffset + restClockBaseHeight * (1.02f + ((0.92f + (profile.clockStretchY - 0.60f) * 0.86f) - 0.92f).coerceAtLeast(0f) * 0.94f) + 12.dp)
                    val dateColor = if (isExpandedLiveCards) Color.White else headerInk
                    AnimatedContent(
                        targetState = isExpandedLiveCards,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInVertically(tween(240)) { if (targetState) -it / 2 else it / 2 }) togetherWith
                                (fadeOut(tween(170)) + slideOutVertically(tween(200)) { if (targetState) it / 2 else -it / 2 })
                        },
                        modifier = Modifier
                            .align(if (isExpandedLiveCards) Alignment.TopEnd else Alignment.TopStart)
                            .statusBarsPadding()
                            .padding(
                                start = if (isExpandedLiveCards) 0.dp else 22.dp,
                                end = if (isExpandedLiveCards) 22.dp else 0.dp,
                                top = if (isExpandedLiveCards) expandedClockTopOffset + 4.dp else restDateTop
                            ),
                        label = "coloros_date_morph"
                    ) { expanded ->
                        Column(
                            modifier = Modifier.then(
                                if (isCustomizeMode && !isSheetOpen) {
                                    Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                        .clickable { onOpenSheet(ActiveSheet.ADD_WIDGETS) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                } else Modifier
                            ),
                            horizontalAlignment = if (expanded) Alignment.End else Alignment.Start,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = telemetry.fullDateShort,
                                color = dateColor.copy(alpha = 0.95f),
                                fontFamily = OutfitFont,
                                fontSize = if (expanded) 16.sp else 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.1.sp
                            )
                            Text(
                                text = telemetry.weekdayShort,
                                color = dateColor.copy(alpha = 0.88f),
                                fontFamily = OutfitFont,
                                fontSize = if (expanded) 15.sp else 17.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (profile.showBatteryInDateRow) {
                                val chargingRowCd = stringResource(R.string.cd_battery_charging_status, telemetry.batteryPercent)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = if (!isCustomizeMode && telemetry.isCharging) {
                                        Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(onClick = onTapBatteryCharging)
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                            .semantics { contentDescription = chargingRowCd }
                                            .testTag("date_row_battery_charging")
                                    } else Modifier
                                ) {
                                    Icon(
                                        imageVector = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                                        contentDescription = null,
                                        tint = if (telemetry.isCharging) ActiveGreen else dateColor.copy(alpha = 0.86f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${telemetry.batteryPercent}%",
                                        color = dateColor.copy(alpha = 0.92f),
                                        fontFamily = OutfitFont,
                                        fontSize = if (expanded) 14.sp else 16.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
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
                                top = if (isCustomizeMode && !isSheetOpen) 52.dp else 14.dp
                            ),
                        horizontalAlignment = if (isCompactClock) Alignment.Start else Alignment.CenterHorizontally
                    ) {
                        if (!isCompactClock && !isCustomizeMode && !showFullscreenMusicNow) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = headerInk.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .padding(bottom = 6.dp)
                                    .size(18.dp)
                            )
                        }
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
                                val chargingRowCd = stringResource(R.string.cd_battery_charging_status, telemetry.batteryPercent)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = if (!isCustomizeMode && telemetry.isCharging) {
                                        Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(onClick = onTapBatteryCharging)
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                            .semantics { contentDescription = chargingRowCd }
                                            .testTag("date_row_battery_charging")
                                    } else Modifier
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
                            .statusBarsPadding()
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
                            stretchY = effectiveSplitStretchY,
                            layoutMode = profile.clockLayoutMode,
                            tiltDegrees = profile.clockTiltDegrees,
                            isInteractiveFrame = isCustomizeMode && !isSheetOpen,
                            showSelectionOutline = isCustomizeMode && (state.activeSheet == ActiveSheet.FONT_AND_COLOR || state.activeSheet == ActiveSheet.NONE),
                            baseHeight = clockBaseHeight,
                            modifier = Modifier
                                .then(
                                    if (isLeftSplit) {
                                        Modifier
                                            .padding(start = 16.dp)
                                            .width(lerp(screenWidth * 0.66f, screenWidth * 0.44f, cardMorphProgress))
                                    } else {
                                        Modifier.fillMaxWidth()
                                    }
                                )
                                .graphicsLayer {
                                    translationX = screenWidthPx * profile.clockOffsetXFraction
                                    translationY = (1f - enterProgress.value) * 26f
                                    alpha = if (showFullscreenMusicNow) 0f else (0.76f + 0.24f * enterProgress.value)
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

                // Soft atmospheric dim backdrop fading in behind expanded ColorOS 16 cards (Screenshot 22)
                if (cardMorphProgress > 0.01f && isLeftSplit && !showFullscreenMusicNow) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.44f * cardMorphProgress))
                            .then(
                                if (isExpandedLiveCards && showLiveNotificationsOnLock && !hasExpandedMusicOnSplit) {
                                    Modifier.clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null,
                                        onClick = { notificationsCollapsedToPill = true }
                                    )
                                } else Modifier
                            )
                    )
                }

                // ColorOS 16 vertical 1×4 frosted squircle column on right edge for split-left clock (rest state Screenshot 23)
                if (!showFullscreenMusicNow && showColumn1x4 && profile.activeWidgets.isNotEmpty() && !isExpandedLiveCards && (!isCustomizeMode || !isSheetOpen)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(end = 18.dp, top = restClockTopOffset + 6.dp)
                            .then(freeWidgetDragModifier)
                            .graphicsLayer {
                                translationY += (1f - enterProgress.value) * 22f
                                alpha = (0.72f + 0.28f * enterProgress.value) * (1f - cardMorphProgress)
                            }
                            .testTag("split_widget_column_container")
                    ) {
                        ColorOsWidgetColumn1x4(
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

                // Draggable 2×2 frosted glass widget grid (when explicitly enabled in customization)
                if (!showFullscreenMusicNow && useGrid2x2 && profile.activeWidgets.isNotEmpty() && (!isCustomizeMode || !isSheetOpen)) {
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
                    val showExpandedMusic = profile.showMusicWidget && activeMedia != null && !isMusicMinimized && !showFullscreenMusicNow
                    val minimizedMediaForCapsule = if (profile.showMusicWidget && activeMedia != null && isMusicMinimized && !showFullscreenMusicNow) activeMedia else null
                    val latestNotif = notifications.firstOrNull()
                    val showNotifInCapsule = profile.showNotificationPill && latestNotif != null
                    val alarmForCapsule = if (profile.showNotificationPill) telemetry.nextAlarmLabel else null

                    val showTopDockInOverlay = !useGrid2x2 &&
                        !showColumn1x4 &&
                        profile.widgetDockPosition == WidgetDockPosition.TOP &&
                        profile.clockLayoutMode.isFullClock &&
                        profile.activeWidgets.isNotEmpty()
                    val showBottomWidgets = !useGrid2x2 &&
                        !showColumn1x4 &&
                        profile.widgetDockPosition == WidgetDockPosition.BOTTOM &&
                        profile.activeWidgets.isNotEmpty()

                    // Full-Screen Live Space Expanded Album Art Music Mode (OPPO ColorOS 16)
                    AnimatedVisibility(
                        visible = showFullscreenMusicNow,
                        enter = fadeIn(tween(240)) + scaleIn(
                            initialScale = 0.94f,
                            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
                        ),
                        exit = fadeOut(tween(180)) + scaleOut(
                            targetScale = 0.95f,
                            animationSpec = tween(180)
                        ),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        activeMedia?.let { currentMedia ->
                            FullScreenLiveSpaceMusicPlayer(
                                media = currentMedia,
                                telemetry = telemetry,
                                accentFallback = profile.clockColor,
                                onPlayPause = NotificationMediaHub::togglePlayPause,
                                onPrev = NotificationMediaHub::skipPrevious,
                                onNext = NotificationMediaHub::skipNext,
                                onSeek = NotificationMediaHub::seekTo,
                                onOpenApp = onOpenMediaApp,
                                onCollapse = { isMusicFullscreen = false }
                            )
                        }
                    }

                    if (showTopDockInOverlay && !showExpandedMusic && !showFullscreenMusicNow) {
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

                    // ColorOS 16 Expanded Cards State (Screenshot 22): horizontal 1x4 widget row + Music card + real stacked Notifications!
                    AnimatedVisibility(
                        visible = isExpandedLiveCards,
                        enter = fadeIn(tween(220)) + slideInVertically(
                            animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                        ) { it / 6 },
                        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 6 },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(
                                start = 20.dp,
                                end = 20.dp,
                                top = expandedClockTopOffset + expandedClockBaseHeight * 1.28f + 10.dp,
                                bottom = 92.dp
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(top = 6.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (profile.activeWidgets.isNotEmpty()) {
                                ColorOsWidgetRow1x4(
                                    widgets = profile.activeWidgets,
                                    telemetry = telemetry,
                                    darkInk = false,
                                    onWidgetClick = onTriggerWidget
                                )
                            }
                            if (showExpandedMusic && activeMedia != null) {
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
                                    onExpandFullscreen = {
                                        isMusicFullscreen = true
                                    }
                                )
                            }
                            if (showLiveTorchCard) {
                                ColorOsTorchLiveCard(
                                    onTurnOff = { onTriggerShortcut(ShortcutAction.FLASHLIGHT) }
                                )
                            }
                            if (showLiveNotificationsOnLock) {
                                ColorOsNotificationCardStack(
                                    notifications = notifications,
                                    totalNotifCount = totalNotifCount,
                                    onOpenNotification = onOpenNotification,
                                    onOpenAllSheet = { onOpenSheet(ActiveSheet.NOTIFICATIONS) },
                                    onCollapse = { notificationsCollapsedToPill = true }
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, bottom = 0.dp)
                            .graphicsLayer {
                                translationY = (1f - enterProgress.value) * 20f
                                alpha = 0.80f + 0.20f * enterProgress.value
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // ColorOS 17 adaptive live-card slot: shifts clock smoothly as Music, Torch, and Notifications stack
                        if (!isLeftSplit) {
                            val hasLiveCardInSlot = (showExpandedMusic && activeMedia != null) || showLiveNotificationsOnLock || showLiveTorchCard
                            AnimatedContent(
                                targetState = hasLiveCardInSlot,
                                transitionSpec = {
                                    (fadeIn(tween(220)) + slideInVertically(tween(260)) { if (targetState) -it / 4 else it / 4 }) togetherWith
                                        (fadeOut(tween(170)) + slideOutVertically(tween(220)) { if (targetState) it / 4 else -it / 4 })
                                },
                                label = "music_notifications_widgets_morph"
                            ) { showCards ->
                                if (showCards) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = screenHeight * 0.60f)
                                            .verticalScroll(rememberScrollState())
                                            .padding(bottom = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        if (showExpandedMusic && activeMedia != null) {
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
                                                onExpandFullscreen = {
                                                    isMusicFullscreen = true
                                                }
                                            )
                                        }
                                        if (showLiveTorchCard) {
                                            ColorOsTorchLiveCard(
                                                onTurnOff = { onTriggerShortcut(ShortcutAction.FLASHLIGHT) }
                                            )
                                        }
                                        if (showLiveNotificationsOnLock) {
                                            ColorOsNotificationCardStack(
                                                notifications = notifications,
                                                totalNotifCount = totalNotifCount,
                                                onOpenNotification = onOpenNotification,
                                                onOpenAllSheet = { onOpenSheet(ActiveSheet.NOTIFICATIONS) },
                                                onCollapse = { notificationsCollapsedToPill = true }
                                            )
                                        }
                                    }
                                } else if (!showFullscreenMusicNow && (showBottomWidgets || profile.hostedAppWidgetIds.isNotEmpty())) {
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
                        }

                        // Live DND / Focus pill sits cleanly above bottom row when active (hidden in fullscreen album-art mode)
                        val liveFocusMode = if (state.hasDndAccess) state.systemFocusMode else profile.focusMode
                        if (!showFullscreenMusicNow && liveFocusMode != FocusMode.NONE) {
                            GlassPillButton(
                                text = liveFocusMode.label,
                                leadingIcon = Icons.Rounded.Link,
                                darkStyle = true,
                                onClick = { onOpenSheet(ActiveSheet.FOCUS_MODE) },
                                modifier = Modifier.padding(bottom = 12.dp),
                                testTag = "live_focus_pill"
                            )
                        }

                        // Bottom Row: Flashlight (warm amber frosted circle) — Live Space Capsule — Camera
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (profile.leftShortcut != ShortcutAction.NONE) {
                                val leftTorchActive = profile.leftShortcut == ShortcutAction.FLASHLIGHT && telemetry.isTorchOn
                                GlassCircleButton(
                                    icon = shortcutIconFor(profile.leftShortcut, telemetry.isTorchOn),
                                    contentDescription = profile.leftShortcut.label,
                                    isActive = leftTorchActive,
                                    warmAmberGlow = leftTorchActive,
                                    subtleWarmAmber = isLeftSplit && !leftTorchActive,
                                    onClick = { onTriggerShortcut(profile.leftShortcut) },
                                    visualSize = 52.dp,
                                    testTag = "live_shortcut_left"
                                )
                            } else {
                                Spacer(modifier = Modifier.size(52.dp))
                            }

                            val showNotifPillInCapsule = showNotifInCapsule && !showLiveNotificationsOnLock
                            if (!showFullscreenMusicNow && !isExpandedLiveCards && (minimizedMediaForCapsule != null || showNotifPillInCapsule || !alarmForCapsule.isNullOrBlank())) {
                                LiquidGlassMiniCapsule(
                                    minimizedMedia = minimizedMediaForCapsule,
                                    latestNotif = if (showNotifPillInCapsule) latestNotif else null,
                                    totalNotifCount = totalNotifCount,
                                    preferNotification = capsuleShowsNotification && showNotifPillInCapsule,
                                    onToggleMode = { showNotif -> capsuleShowsNotification = showNotif },
                                    onExpandMusic = { isMusicMinimized = false },
                                    onPlayPause = NotificationMediaHub::togglePlayPause,
                                    onNext = NotificationMediaHub::skipNext,
                                    onOpenNotifications = {
                                        if (notifications.isNotEmpty()) {
                                            notificationsCollapsedToPill = false
                                        } else {
                                            onOpenSheet(ActiveSheet.NOTIFICATIONS)
                                        }
                                    },
                                    nextAlarmLabel = alarmForCapsule,
                                    onOpenAlarm = { onTriggerWidget(LockWidgetType.NEXT_ALARM) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }

                            if (profile.rightShortcut != ShortcutAction.NONE) {
                                val rightTorchActive = profile.rightShortcut == ShortcutAction.FLASHLIGHT && telemetry.isTorchOn
                                GlassCircleButton(
                                    icon = shortcutIconFor(profile.rightShortcut, telemetry.isTorchOn),
                                    contentDescription = profile.rightShortcut.label,
                                    isActive = rightTorchActive,
                                    warmAmberGlow = rightTorchActive,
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
                            Box(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(horizontal = 8.dp)
                                    .heightIn(min = 48.dp)
                                    .clip(CircleShape)
                                    .clickable { onOpenSheet(ActiveSheet.WALLPAPER_AND_DEPTH) }
                                    .padding(vertical = 6.dp)
                                    .testTag("customize_theme_title_pill"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(34.dp)
                                        .liquidGlassSurface(
                                            shape = CircleShape,
                                            darkFrost = true,
                                            fillOpacity = 0.24f,
                                            borderOpacity = 0.65f,
                                            cornerRadiusHint = 17.dp
                                        )
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = profile.title.ifBlank { stringResource(R.string.label_theme_name_placeholder) },
                                        color = Color.White.copy(alpha = 0.94f),
                                        fontFamily = OutfitFont,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            GlassPillButton(
                                text = stringResource(R.string.label_done),
                                onClick = onDoneCustomize,
                                testTag = "customize_done_button"
                            )
                        }
                    }

                    if (!isSheetOpen &&
                        !useGrid2x2 &&
                        !showColumn1x4 &&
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
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(contentAlignment = Alignment.Center) {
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
                                    if (state.isGeneratingDepth) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(46.dp)
                                        )
                                    }
                                }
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
                                GlassCircleButton(
                                    icon = Icons.Rounded.Wallpaper,
                                    contentDescription = stringResource(R.string.cd_wallpaper_studio),
                                    isActive = !profile.customPhotoUri.isNullOrBlank(),
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenSheet(ActiveSheet.WALLPAPER_AND_DEPTH)
                                    },
                                    visualSize = 46.dp,
                                    testTag = "wallpaper_studio_button"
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
                                        text = profile.backdropTone.label,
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
                            liveTime = telemetry.formattedTime,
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
                            onOpenRainbowPicker = {
                                rainbowEditingSecondary = false
                                onOpenSheet(ActiveSheet.RAINBOW_COLOR)
                            },
                            onOpenSecondaryRainbowPicker = {
                                rainbowEditingSecondary = true
                                onOpenSheet(ActiveSheet.RAINBOW_COLOR)
                            },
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
                        visible = state.activeSheet == ActiveSheet.WALLPAPER_AND_DEPTH,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        WallpaperAndDepthSheet(
                            profile = profile,
                            isGeneratingDepth = state.isGeneratingDepth,
                            onRenameTheme = onRenameTheme,
                            onSelectPreset = onSelectDraftPreset,
                            onPickPhoto = onPickDraftPhoto,
                            onToggleDepth = onToggleDepth,
                            onDetectDepthMask = onDetectDepthMask,
                            onDepthShiftChange = onDepthShiftChange,
                            onSelectTone = onSelectTone,
                            onToggleSpatialParallax = onToggleSpatialParallax,
                            onToggleWallpaperExtend = onToggleWallpaperExtend,
                            onSelectDateStyle = onSelectDateStyle,
                            onToggleSquircleWidgets = onToggleSquircleWidgets,
                            onToggleBatteryInDateRow = onToggleBatteryInDateRow,
                            onToggleShowMusicWidget = onToggleShowMusicWidget,
                            onToggleShowNotificationPill = onToggleShowNotificationPill,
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
                            currentColor = if (rainbowEditingSecondary) profile.secondaryClockColor else profile.clockColor,
                            onColorSelected = { selectedColor ->
                                if (rainbowEditingSecondary) {
                                    onSelectSecondaryColor(selectedColor)
                                } else {
                                    onSelectColor(selectedColor, false)
                                }
                            },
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
                        systemMode = state.systemFocusMode,
                        hasDndAccess = state.hasDndAccess,
                        onRequestDndAccess = onRequestDndAccess,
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

                ChargingAnimationOverlay(
                    visible = !isCustomizeMode && state.activeSheet == ActiveSheet.NONE && state.showChargingOverlay && telemetry.isCharging,
                    burstKey = state.chargingBurstKey,
                    telemetry = telemetry,
                    onDismiss = onDismissChargingOverlay
                )
            }
        )
    }
}
