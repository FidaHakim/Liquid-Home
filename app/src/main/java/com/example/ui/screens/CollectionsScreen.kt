package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.model.ActiveSheet
import com.example.model.ClockLayoutMode
import com.example.model.FocusMode
import com.example.model.LockScreenUiState
import com.example.model.PresetWallpaper
import com.example.model.WidgetDockPosition
import com.example.system.formatNumeralString
import com.example.ui.components.AddCollectionSheet
import com.example.ui.components.ColorOsWidgetColumn1x4
import com.example.ui.components.ColorOsWidgetGrid2x2
import com.example.ui.components.FocusModeSheet
import com.example.ui.components.GlassCircleButton
import com.example.ui.components.GlassPillButton
import com.example.ui.components.LiquidGlassClock
import com.example.ui.components.LockScreenSetupSheet
import com.example.ui.components.LockScreenWidgetsDockRow
import com.example.ui.components.WallpaperWithDepthLayer
import com.example.ui.components.liquidGlassSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OutfitFont
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.absoluteValue

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CollectionsScreen(
    state: LockScreenUiState,
    onSelectIndex: (Int) -> Unit,
    onOpenLive: (Int) -> Unit,
    onOpenCustomize: (Int) -> Unit,
    onDeleteProfile: (Int) -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit,
    onCloseSheet: () -> Unit,
    onSetFocusMode: (FocusMode) -> Unit,
    onRequestDndAccess: () -> Unit,
    onPickDevicePhoto: () -> Unit,
    onAddPreset: (PresetWallpaper) -> Unit,
    onToggleOverlayLock: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationAccess: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenCreateTheme: () -> Unit,
    onSetStaticWallpaper: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onToggleHideLauncher: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val profiles = state.profiles
    var deleteDialogIndex by remember { mutableStateOf<Int?>(null) }
    val pagerState = rememberPagerState(
        initialPage = state.activeProfileIndex.coerceIn(0, (profiles.size - 1).coerceAtLeast(0)),
        pageCount = { profiles.size + 1 }
    )

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                if (page in profiles.indices) {
                    onSelectIndex(page)
                }
            }
    }

    LaunchedEffect(state.activeProfileIndex, profiles.size) {
        if (profiles.isNotEmpty() &&
            state.activeProfileIndex in profiles.indices &&
            pagerState.currentPage != state.activeProfileIndex
        ) {
            runCatching { pagerState.animateScrollToPage(state.activeProfileIndex) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .testTag("collections_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: centered COLLECTIONS + active theme title & Lock setup button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (pagerState.currentPage == profiles.size) {
                            stringResource(R.string.label_add_new)
                        } else {
                            stringResource(R.string.label_collections)
                        },
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                    val activeTitle = profiles.getOrNull(pagerState.currentPage)?.title
                    if (pagerState.currentPage < profiles.size && !activeTitle.isNullOrBlank()) {
                        Text(
                            text = activeTitle,
                            color = Color.White.copy(alpha = 0.62f),
                            fontFamily = OutfitFont,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
                GlassCircleButton(
                    icon = Icons.Rounded.Lock,
                    contentDescription = stringResource(R.string.cd_lock_setup),
                    isActive = state.showOnLockScreenEnabled && state.hasOverlayPermission,
                    onClick = { onOpenSheet(ActiveSheet.LOCK_SETUP) },
                    visualSize = 36.dp,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    testTag = "collections_lock_setup_button"
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Responsive HorizontalPager so cards never clip on short screens or tablets
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val sidePad = (maxWidth * 0.14f).coerceIn(32.dp, 88.dp)
                val maxCardW = (maxWidth - sidePad * 2).coerceAtLeast(120.dp)
                val maxCardH = (maxHeight * 0.96f).coerceAtLeast(220.dp)
                val targetCardW = minOf(maxCardW, maxCardH * 0.49f)
                val targetCardH = minOf(maxCardH, targetCardW / 0.49f)
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 0,
                    contentPadding = PaddingValues(horizontal = sidePad),
                    pageSpacing = 14.dp,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    if (page == profiles.size) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(width = targetCardW, height = targetCardH)
                                    .graphicsLayer {
                                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
                                        val scale = lerp(0.91f, 1.0f, 1f - pageOffset.coerceIn(0f, 1f))
                                        scaleX = scale
                                        scaleY = scale
                                        alpha = lerp(0.76f, 1.0f, 1f - pageOffset.coerceIn(0f, 1f))
                                    }
                                    .clip(RoundedCornerShape(32.dp))
                                    .background(Color(0xFF1F1F23))
                                    .border(1.dp, Color(0xFF424248), RoundedCornerShape(32.dp))
                                    .clickable { onOpenCreateTheme() }
                                    .testTag("collection_add_new_card"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = targetCardH * 0.11f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = state.telemetry.dateLabel,
                                        color = Color(0xFF9C9CA6),
                                        fontFamily = OutfitFont,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = state.telemetry.formattedTime,
                                        color = Color(0xFFC2C2CA),
                                        fontFamily = OutfitFont,
                                        fontSize = 44.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-1).sp
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0A84FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.cd_add_collection),
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                        return@HorizontalPager
                    }

                    val profile = profiles.getOrNull(page) ?: return@HorizontalPager

                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .size(width = targetCardW, height = targetCardH)
                                .graphicsLayer {
                                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
                                    val scale = lerp(0.91f, 1.0f, 1f - pageOffset.coerceIn(0f, 1f))
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = lerp(0.76f, 1.0f, 1f - pageOffset.coerceIn(0f, 1f))
                                }
                                .clip(RoundedCornerShape(32.dp))
                                .border(
                                    width = 1.1.dp,
                                    brush = androidx.compose.ui.graphics.Brush.linearGradient(
                                        0f to Color.White.copy(alpha = 0.72f),
                                        0.45f to Color.White.copy(alpha = 0.16f),
                                        1f to Color(0xFFDCE8FF).copy(alpha = 0.48f)
                                    ),
                                    shape = RoundedCornerShape(32.dp)
                                )
                                .clickable { onOpenLive(page) }
                                .testTag("collection_card_$page")
                        ) {
                            val cardW = maxWidth
                            val cardH = maxHeight
                            val density = androidx.compose.ui.platform.LocalDensity.current
                            val cardWPx = with(density) { cardW.toPx() }
                            val cardHPx = with(density) { cardH.toPx() }
                            val isSplitCard = profile.clockLayoutMode.isLeftSplit
                            val showColumn1x4Card = isSplitCard && !profile.useSplitWidgetGrid
                            val useGrid2x2Card = profile.useSplitWidgetGrid
                            WallpaperWithDepthLayer(
                                profile = profile,
                                isCardPreview = true,
                                modifier = Modifier.fillMaxSize(),
                                topDateContent = {
                                    if (isSplitCard) {
                                        Text(
                                            text = state.telemetry.dateLabel,
                                            color = (if (profile.preset.darkHeaderInk) Color(0xFF1F241D) else Color.White).copy(alpha = 0.92f),
                                            fontFamily = OutfitFont,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(end = 12.dp, top = cardH * 0.095f)
                                        )
                                    } else if (profile.clockLayoutMode == ClockLayoutMode.COMPACT) {
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(start = 16.dp, end = 12.dp, top = cardH * 0.085f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = formatNumeralString(state.telemetry.formattedTime, profile.numeralScript),
                                                color = Color.White,
                                                fontFamily = OutfitFont,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = (-0.4).sp
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .width(1.dp)
                                                    .height(11.dp)
                                                    .background(Color.White.copy(alpha = 0.45f))
                                            )
                                            Text(
                                                text = state.telemetry.dateLabel,
                                                color = Color.White.copy(alpha = 0.94f),
                                                fontFamily = OutfitFont,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = state.telemetry.dateLabel,
                                            color = Color.White.copy(alpha = 0.94f),
                                            fontFamily = OutfitFont,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .padding(top = cardH * 0.088f)
                                        )
                                    }
                                },
                                clockContent = {
                                    if (profile.clockLayoutMode.isFullClock) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = cardH * (0.128f + profile.clockOffsetYFraction.coerceIn(-0.08f, 0.52f))),
                                            contentAlignment = if (isSplitCard) Alignment.TopStart else Alignment.TopCenter
                                        ) {
                                            LiquidGlassClock(
                                                rawTime = state.telemetry.formattedTime,
                                                fontStyle = profile.fontStyle,
                                                numeralScript = profile.numeralScript,
                                                renderMode = profile.renderMode,
                                                tintColor = profile.clockColor,
                                                useDoubleColor = profile.useDoubleColor,
                                                secondaryTintColor = profile.secondaryClockColor,
                                                horizontalAlign = if (isSplitCard) Alignment.Start else Alignment.CenterHorizontally,
                                                fontWeightFraction = profile.fontWeightFraction,
                                                glassOpacity = profile.glassOpacity,
                                                stretchY = profile.clockStretchY,
                                                layoutMode = profile.clockLayoutMode,
                                                tiltDegrees = profile.clockTiltDegrees,
                                                isInteractiveFrame = false,
                                                showSelectionOutline = false,
                                                baseHeight = (cardH * (if (isSplitCard) 0.165f else 0.145f)).coerceIn(58.dp, 98.dp),
                                                maxTextSizePxFactor = 0.92f,
                                                modifier = Modifier
                                                    .then(
                                                        if (isSplitCard) {
                                                            Modifier
                                                                .padding(start = 6.dp)
                                                                .width(cardW * 0.50f)
                                                        } else {
                                                            Modifier.fillMaxWidth()
                                                        }
                                                    )
                                                    .graphicsLayer {
                                                        translationX = cardWPx * profile.clockOffsetXFraction
                                                    }
                                            )
                                        }
                                    }
                                },
                                overlayContent = {
                                    if (showColumn1x4Card && profile.activeWidgets.isNotEmpty()) {
                                        ColorOsWidgetColumn1x4(
                                            widgets = profile.activeWidgets,
                                            telemetry = state.telemetry,
                                            tileSize = 26.dp,
                                            spacing = 4.dp,
                                            darkInk = profile.preset.darkHeaderInk,
                                            onWidgetClick = { onOpenLive(page) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(end = 12.dp, top = cardH * 0.175f)
                                                .graphicsLayer {
                                                    translationX = cardWPx * profile.widgetOffsetXFraction
                                                    translationY = cardHPx * profile.widgetOffsetYFraction
                                                }
                                        )
                                    } else if (useGrid2x2Card && profile.activeWidgets.isNotEmpty()) {
                                        ColorOsWidgetGrid2x2(
                                            widgets = profile.activeWidgets,
                                            telemetry = state.telemetry,
                                            tileSize = 32.dp,
                                            spacing = 5.dp,
                                            darkInk = profile.preset.darkHeaderInk,
                                            isCompactPreview = true,
                                            onWidgetClick = { onOpenLive(page) },
                                            modifier = Modifier
                                                .align(if (isSplitCard) Alignment.TopEnd else Alignment.TopCenter)
                                                .padding(
                                                    end = if (isSplitCard) 12.dp else 0.dp,
                                                    top = cardH * (if (isSplitCard) 0.175f else 0.42f)
                                                )
                                                .graphicsLayer {
                                                    translationX = cardWPx * profile.widgetOffsetXFraction
                                                    translationY = cardHPx * profile.widgetOffsetYFraction
                                                }
                                        )
                                    } else if (profile.activeWidgets.isNotEmpty()) {
                                        val dockTop = profile.widgetDockPosition == WidgetDockPosition.TOP
                                        LockScreenWidgetsDockRow(
                                            widgets = profile.activeWidgets,
                                            telemetry = state.telemetry,
                                            useSquircle = profile.useSquircleWidgets,
                                            circularDiameter = 34.dp,
                                            squircleHeight = 42.dp,
                                            squircleSpacing = 6.dp,
                                            onWidgetClick = { onOpenLive(page) },
                                            modifier = Modifier
                                                .align(if (dockTop) Alignment.TopCenter else Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .padding(
                                                    start = 12.dp,
                                                    end = 12.dp,
                                                    top = if (dockTop) {
                                                        if (profile.clockLayoutMode == ClockLayoutMode.COMPACT) cardH * 0.16f else cardH * 0.28f
                                                    } else 0.dp,
                                                    bottom = if (dockTop) 0.dp else 68.dp
                                                )
                                                .graphicsLayer {
                                                    translationX = cardWPx * profile.widgetOffsetXFraction
                                                    translationY = cardHPx * profile.widgetOffsetYFraction
                                                }
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 20.dp)
                                    ) {
                                        val effectiveFocus = if (state.hasDndAccess && page == state.activeProfileIndex) {
                                            state.systemFocusMode
                                        } else {
                                            profile.focusMode
                                        }
                                        GlassPillButton(
                                            text = if (effectiveFocus == FocusMode.NONE) {
                                                stringResource(R.string.label_focus)
                                            } else {
                                                effectiveFocus.label
                                            },
                                            leadingIcon = Icons.Rounded.Link,
                                            darkStyle = effectiveFocus == FocusMode.NONE,
                                            onClick = {
                                                onSelectIndex(page)
                                                onOpenSheet(ActiveSheet.FOCUS_MODE)
                                            },
                                            testTag = "collection_focus_pill"
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                profiles.forEachIndexed { idx, _ ->
                    val selected = idx == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(if (selected) 7.dp else 5.5.dp)
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color.White.copy(alpha = 0.35f))
                    )
                }
                val addNewSelected = pagerState.currentPage == profiles.size
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = if (addNewSelected) Color.White else Color.White.copy(alpha = 0.42f),
                    modifier = Modifier.size(if (addNewSelected) 12.dp else 10.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (pagerState.currentPage < profiles.size) {
                    if (profiles.size > 1) {
                        GlassCircleButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_theme),
                            onClick = { deleteDialogIndex = pagerState.currentPage },
                            visualSize = 46.dp,
                            testTag = "collections_delete_button"
                        )
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    GlassPillButton(
                        text = stringResource(R.string.label_customize),
                        onClick = { onOpenCustomize(pagerState.currentPage) },
                        darkStyle = true,
                        pillHeight = 44.dp,
                        modifier = Modifier.width(148.dp),
                        testTag = "collections_customize_button"
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    GlassCircleButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_add_collection),
                        onClick = onOpenCreateTheme,
                        visualSize = 46.dp,
                        testTag = "collections_add_button"
                    )
                } else {
                    GlassPillButton(
                        text = stringResource(R.string.label_add_new_wallpaper),
                        onClick = onOpenCreateTheme,
                        darkStyle = false,
                        pillHeight = 44.dp,
                        modifier = Modifier.width(196.dp),
                        testTag = "collections_add_button"
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state.activeSheet == ActiveSheet.FOCUS_MODE,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            FocusModeSheet(
                currentMode = state.activeProfile.focusMode,
                systemMode = state.systemFocusMode,
                hasDndAccess = state.hasDndAccess,
                onRequestDndAccess = onRequestDndAccess,
                onSelect = onSetFocusMode,
                onClose = onCloseSheet
            )
        }

        AnimatedVisibility(
            visible = state.activeSheet == ActiveSheet.ADD_COLLECTION,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            AddCollectionSheet(
                onPickDevicePhoto = onPickDevicePhoto,
                onSelectPreset = onAddPreset,
                onOpenCreateTheme = onOpenCreateTheme,
                onOpenLockSetup = { onOpenSheet(ActiveSheet.LOCK_SETUP) },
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

        val pendingDeleteIdx = deleteDialogIndex
        val pendingDeleteProfile = pendingDeleteIdx?.let { profiles.getOrNull(it) }
        if (pendingDeleteIdx != null && pendingDeleteProfile != null) {
            AlertDialog(
                onDismissRequest = { deleteDialogIndex = null },
                containerColor = Color(0xFF1F1D26),
                titleContentColor = Color.White,
                textContentColor = Color.White.copy(alpha = 0.82f),
                title = {
                    Text(
                        text = stringResource(R.string.label_delete_theme),
                        fontFamily = OutfitFont,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                text = {
                    Text(
                        text = stringResource(
                            R.string.label_delete_theme_confirm,
                            pendingDeleteProfile.title.ifBlank { stringResource(R.string.label_theme_name_placeholder) }
                        ),
                        fontFamily = OutfitFont
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDeleteProfile(pendingDeleteIdx)
                            deleteDialogIndex = null
                        },
                        modifier = Modifier.testTag("confirm_delete_theme")
                    ) {
                        Text(
                            text = stringResource(R.string.label_delete),
                            color = Color(0xFFFF5F56),
                            fontFamily = OutfitFont,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { deleteDialogIndex = null },
                        modifier = Modifier.testTag("cancel_delete_theme")
                    ) {
                        Text(
                            text = stringResource(R.string.label_cancel),
                            color = Color.White.copy(alpha = 0.86f),
                            fontFamily = OutfitFont
                        )
                    }
                }
            )
        }
    }
}
