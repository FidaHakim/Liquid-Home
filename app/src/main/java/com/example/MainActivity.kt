package com.example

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import com.example.data.CustomWallpaperStore
import com.example.model.ActiveSheet
import com.example.model.AppScreen
import com.example.system.LockScreenService
import com.example.system.LockScreenUnlockController
import com.example.system.NotificationMediaHub
import com.example.system.SystemWidgetHost
import com.example.system.WidgetBindResult
import com.example.ui.screens.CollectionsScreen
import com.example.ui.screens.CreateThemeScreen
import com.example.ui.screens.LockScreenView
import com.example.ui.theme.LiquidGlassTheme
import com.example.ui.theme.ObsidianBlack
import com.example.viewmodel.LockScreenViewModel

class MainActivity : ComponentActivity() {
    private val vm: LockScreenViewModel by viewModels()
    private lateinit var unlockController: LockScreenUnlockController
    private var isLockStateReceiverRegistered = false
    private var wasLockedThisSession = false
    private var sawDeviceLocked = false
    private var launchedFromLockScreen = false
    private var lastNavBarHidden: Boolean? = null

    private val lockStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    unlockController.stopSilentFingerprintListener()
                    SystemWidgetHost.stopListening(this@MainActivity)
                    vm.setTelemetryActive(false)
                    wasLockedThisSession = true
                    sawDeviceLocked = false
                }
                Intent.ACTION_SCREEN_ON -> {
                    vm.setTelemetryActive(true)
                    SystemWidgetHost.startListening(this@MainActivity)
                    if (unlockController.isDeviceLocked) {
                        sawDeviceLocked = true
                        wasLockedThisSession = true
                    }
                    suppressUnsecuredDefaultKeyguard()
                    armSilentFingerprintIfReady()
                }
                // Only auto-close on ACTION_USER_PRESENT when a real Face/Fingerprint/Passcode lock actually unlocked!
                // Never close on unsecured swipe-keyguard dismissal!
                Intent.ACTION_USER_PRESENT -> {
                    if (unlockController.isDeviceSecure &&
                        sawDeviceLocked &&
                        vm.uiState.value.screen == AppScreen.LIVE_LOCK
                    ) {
                        closeLockScreenImmediately()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        unlockController = LockScreenUnlockController(this)
        launchedFromLockScreen = intent?.getBooleanExtra(LockScreenService.EXTRA_FROM_LOCK_SCREEN, false) == true
        val prestaged = intent?.getBooleanExtra(LockScreenService.EXTRA_PRESTAGED_ON_SLEEP, false) == true
        val pm = getSystemService(PowerManager::class.java)
        if (launchedFromLockScreen && !prestaged && unlockController.isDeviceSecure && !unlockController.isDeviceLocked && pm?.isInteractive == true) {
            finishAndRemoveTask()
            return
        }
        if (launchedFromLockScreen) {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
        sawDeviceLocked = unlockController.isDeviceLocked
        wasLockedThisSession = launchedFromLockScreen || prestaged || sawDeviceLocked
        enableShowOverLockScreenOnly()
        suppressUnsecuredDefaultKeyguard()
        registerLockStateReceiver()

        setContent {
            LiquidGlassTheme {
                val state by vm.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(state.screen) {
                    val hideNav = state.screen == AppScreen.LIVE_LOCK
                    window.decorView.post {
                        if (!isFinishing && !isDestroyed) {
                            syncSystemNavBarVisibility(hideNav = hideNav)
                            if (state.screen == AppScreen.LIVE_LOCK) {
                                armSilentFingerprintIfReady()
                            } else {
                                unlockController.stopSilentFingerprintListener()
                            }
                        }
                    }
                }

                val pendingPhotoPickMode = remember { mutableStateOf(PhotoPickMode.COLLECTION) }
                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        when (pendingPhotoPickMode.value) {
                            PhotoPickMode.COLLECTION -> vm.addCustomPhotoToCollection(uri, autoDetectDepth = false)
                            PhotoPickMode.COLLECTION_DEPTH -> vm.addCustomPhotoToCollection(uri, autoDetectDepth = true)
                            PhotoPickMode.DRAFT -> vm.importPhotoIntoDraft(uri, autoDetectDepth = false)
                            PhotoPickMode.DRAFT_DEPTH -> vm.importPhotoIntoDraft(uri, autoDetectDepth = true)
                        }
                    }
                }

                val notificationPermLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { _ ->
                    vm.setShowOnLockScreen(true)
                }

                val pendingBindWidgetId = remember { androidx.compose.runtime.mutableIntStateOf(-1) }
                val bindWidgetLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    val widgetId = pendingBindWidgetId.intValue
                    pendingBindWidgetId.intValue = -1
                    if (result.resultCode == Activity.RESULT_OK && widgetId >= 0) {
                        vm.addHostedWidgetId(widgetId)
                        vm.showMessage(getString(R.string.msg_system_widget_added))
                    } else if (widgetId >= 0) {
                        SystemWidgetHost.deleteWidgetId(this@MainActivity, widgetId)
                    }
                }

                val requestToggleOverlay: (Boolean) -> Unit = { enable ->
                    if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        vm.setShowOnLockScreen(enable)
                    }
                }

                LaunchedEffect(state.snackbarMessage) {
                    val msg = state.snackbarMessage
                    if (!msg.isNullOrBlank()) {
                        snackbarHostState.showSnackbar(msg)
                        vm.consumeMessage()
                    }
                }

                // Always intercept Back — NEVER allow Back press or gesture to close the lock screen window!
                BackHandler(enabled = true) {
                    when {
                        state.activeSheet != ActiveSheet.NONE -> vm.closeSheet()
                        state.screen == AppScreen.CUSTOMIZE -> vm.cancelCustomize()
                        state.screen == AppScreen.CREATE_THEME -> vm.closeCreateTheme()
                        state.screen == AppScreen.COLLECTIONS -> vm.openLiveLock()
                        // LIVE_LOCK: intentionally absorb Back press so lock screen never closes
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBlack)
                ) {
                    Crossfade(
                        targetState = state.screen,
                        animationSpec = tween(durationMillis = 260),
                        label = "screen_crossfade"
                    ) { screen ->
                        when (screen) {
                            AppScreen.COLLECTIONS -> CollectionsScreen(
                                state = state,
                                onSelectIndex = vm::selectCollectionIndex,
                                onOpenLive = vm::openLiveLock,
                                onOpenCustomize = vm::openCustomize,
                                onDeleteProfile = vm::deleteProfile,
                                onOpenSheet = vm::openSheet,
                                onCloseSheet = vm::closeSheet,
                                onSetFocusMode = vm::setFocusMode,
                                onRequestDndAccess = vm::openDndPolicyAccessSettings,
                                onPickDevicePhoto = {
                                    pendingPhotoPickMode.value = PhotoPickMode.COLLECTION
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onAddPreset = vm::addPresetToCollection,
                                onToggleOverlayLock = requestToggleOverlay,
                                onRequestOverlayPermission = vm::openOverlayPermission,
                                onRequestNotificationAccess = vm::openNotificationAccessSettings,
                                onOpenAccessibilitySettings = vm::openAccessibilitySettings,
                                onOpenCreateTheme = vm::openCreateTheme,
                                onSetStaticWallpaper = vm::applyCurrentAsSystemLockWallpaper,
                                onOpenSecuritySettings = vm::openSystemSecuritySettings,
                                onToggleHideLauncher = vm::setHideFromHomeScreen
                            )

                            AppScreen.CREATE_THEME -> CreateThemeScreen(
                                state = state,
                                onCancel = vm::closeCreateTheme,
                                onPickPhoto = { autoDetectDepth ->
                                    pendingPhotoPickMode.value = if (autoDetectDepth) {
                                        PhotoPickMode.COLLECTION_DEPTH
                                    } else {
                                        PhotoPickMode.COLLECTION
                                    }
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onSelectGalleryPreset = vm::createAndCustomizeFromGallery
                            )

                            AppScreen.LIVE_LOCK, AppScreen.CUSTOMIZE -> LockScreenView(
                                state = state,
                                isCustomizeMode = screen == AppScreen.CUSTOMIZE,
                                onOpenCollections = {
                                    unlockController.stopSilentFingerprintListener()
                                    vm.openCollections()
                                },
                                onSwipeUpUnlock = { handleSwipeUpToPassword() },
                                onCancelCustomize = vm::cancelCustomize,
                                onDoneCustomize = vm::commitCustomize,
                                onOpenSheet = vm::openSheet,
                                onCloseSheet = vm::closeSheet,
                                onClockStretchChange = vm::setClockStretchY,
                                onClockOffsetYChange = vm::setClockOffsetY,
                                onClockOffsetChange = vm::setClockOffset,
                                onWidgetOffsetChange = vm::setWidgetOffset,
                                onClockTiltChange = vm::setClockTiltDegrees,
                                onSelectFont = vm::setClockFont,
                                onSelectScript = vm::setNumeralScript,
                                onSelectRenderMode = vm::setRenderMode,
                                onSelectColor = vm::setClockColor,
                                onSelectSecondaryColor = vm::setSecondaryClockColor,
                                onToggleDoubleColor = vm::toggleDoubleColor,
                                onToggleSplitWidgetGrid = vm::toggleSplitWidgetGrid,
                                onResetLayoutPositions = vm::resetLayoutPositions,
                                onRenameTheme = vm::renameDraftTheme,
                                onSelectDraftPreset = vm::selectDraftPresetWallpaper,
                                onPickDraftPhoto = { autoDetectDepth ->
                                    pendingPhotoPickMode.value = if (autoDetectDepth) {
                                        PhotoPickMode.DRAFT_DEPTH
                                    } else {
                                        PhotoPickMode.DRAFT
                                    }
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onDetectDepthMask = { vm.detectDepthMaskForDraft(silentIfSuccess = false) },
                                onDepthShiftChange = vm::setDepthShiftY,
                                onSelectTone = vm::setBackdropTone,
                                onSelectDateStyle = vm::setDateHeaderStyle,
                                onToggleSquircleWidgets = vm::toggleSquircleWidgets,
                                onToggleBatteryInDateRow = vm::toggleShowBatteryInDateRow,
                                onToggleShowMusicWidget = vm::toggleShowMusicWidget,
                                onToggleShowNotificationPill = vm::toggleShowNotificationPill,
                                onWeightChange = vm::setFontWeightFraction,
                                onOpacityChange = vm::setGlassOpacity,
                                onToggleDepth = vm::toggleDepthEffect,
                                onCycleTone = vm::cycleBackdropTone,
                                onToggleSpatialBoost = vm::toggleSpatialDarkBoost,
                                onSelectGlassMode = vm::setGlassAppearanceMode,
                                onGlassClarityChange = vm::setGlassClarity,
                                onSelectClockLayout = vm::setClockLayoutMode,
                                onSelectWidgetDock = vm::setWidgetDockPosition,
                                onToggleSpatialParallax = vm::toggleSpatialParallax,
                                onToggleWallpaperExtend = vm::toggleWallpaperExtend,
                                onToggleWidget = vm::toggleWidget,
                                onPinSystemWidget = { entry ->
                                    when (val res = SystemWidgetHost.allocateAndTryBind(this@MainActivity, entry.info)) {
                                        is WidgetBindResult.Bound -> {
                                            vm.addHostedWidgetId(res.appWidgetId)
                                            vm.showMessage(getString(R.string.msg_system_widget_added))
                                        }
                                        is WidgetBindResult.NeedsPermission -> {
                                            pendingBindWidgetId.intValue = res.appWidgetId
                                            runCatching {
                                                bindWidgetLauncher.launch(res.intent)
                                            }.onFailure {
                                                pendingBindWidgetId.intValue = -1
                                                SystemWidgetHost.deleteWidgetId(this@MainActivity, res.appWidgetId)
                                                vm.showMessage(getString(R.string.msg_system_widget_failed))
                                            }
                                        }
                                        WidgetBindResult.Failed -> {
                                            vm.showMessage(getString(R.string.msg_system_widget_failed))
                                        }
                                    }
                                },
                                onRemoveSystemWidget = vm::removeHostedWidgetId,
                                onSetShortcut = vm::setShortcut,
                                onSetFocusMode = vm::setFocusMode,
                                onRequestDndAccess = vm::openDndPolicyAccessSettings,
                                onTriggerShortcut = vm::triggerShortcut,
                                onTriggerWidget = vm::triggerWidgetAction,
                                onToggleOverlayLock = requestToggleOverlay,
                                onRequestOverlayPermission = vm::openOverlayPermission,
                                onRequestNotificationAccess = vm::openNotificationAccessSettings,
                                onDoubleTapScreenOff = vm::requestScreenOffByDoubleTap,
                                onOpenAccessibilitySettings = vm::openAccessibilitySettings,
                                onSetStaticWallpaper = vm::applyCurrentAsSystemLockWallpaper,
                                onOpenSecuritySettings = vm::openSystemSecuritySettings,
                                onToggleHideLauncher = vm::setHideFromHomeScreen,
                                onOpenMediaApp = { NotificationMediaHub.openMediaApp(this@MainActivity) },
                                onOpenAudioOutput = { NotificationMediaHub.openAudioOutput(this@MainActivity) },
                                onOpenNotification = { item -> NotificationMediaHub.openNotification(item) },
                                onTapBatteryCharging = vm::triggerChargingOverlayReplay,
                                onDismissChargingOverlay = vm::dismissChargingOverlay
                            )
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = Color(0xEE2B2336),
                            contentColor = Color.White,
                            shape = RoundedCornerShape(18.dp)
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val fromLock = intent.getBooleanExtra(LockScreenService.EXTRA_FROM_LOCK_SCREEN, false)
        val prestaged = intent.getBooleanExtra(LockScreenService.EXTRA_PRESTAGED_ON_SLEEP, false)
        if (fromLock) {
            val pm = getSystemService(PowerManager::class.java)
            // Guard against delayed lock-screen intents arriving right after the user unlocks!
            if (!prestaged && unlockController.isDeviceSecure && !unlockController.isDeviceLocked && pm?.isInteractive == true) {
                if (vm.uiState.value.screen == AppScreen.LIVE_LOCK && vm.uiState.value.activeSheet == ActiveSheet.NONE) {
                    closeLockScreenImmediately()
                }
                return
            }
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
            launchedFromLockScreen = true
            wasLockedThisSession = true
            if (unlockController.isDeviceLocked) sawDeviceLocked = true
            suppressUnsecuredDefaultKeyguard()
            vm.openLiveLock()
        }
    }

    override fun onStart() {
        super.onStart()
        val isScreenAwake = getSystemService(PowerManager::class.java)?.isInteractive != false
        if (isScreenAwake) {
            vm.setTelemetryActive(true)
            window.decorView.post {
                if (!isFinishing && !isDestroyed) {
                    SystemWidgetHost.startListening(this)
                }
            }
        }
    }

    override fun onStop() {
        unlockController.stopSilentFingerprintListener()
        SystemWidgetHost.stopListening(this)
        vm.setTelemetryActive(false)
        CustomWallpaperStore.trimCaches(clearAll = false)
        super.onStop()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            CustomWallpaperStore.trimCaches(clearAll = true)
            SystemWidgetHost.invalidateCache()
            NotificationMediaHub.trimCaches(clearIcons = false)
            runCatching { Coil.imageLoader(this).memoryCache?.clear() }
        }
        if (level >= TRIM_MEMORY_BACKGROUND) {
            NotificationMediaHub.trimCaches(clearIcons = true)
        }
    }

    override fun onResume() {
        super.onResume()
        enableShowOverLockScreenOnly()
        suppressUnsecuredDefaultKeyguard()
        vm.refreshPermissions()

        val pm = getSystemService(PowerManager::class.java)
        val screenAwake = pm?.isInteractive == true
        val prestaged = intent?.getBooleanExtra(LockScreenService.EXTRA_PRESTAGED_ON_SLEEP, false) == true
        if (unlockController.isDeviceLocked) {
            sawDeviceLocked = true
            wasLockedThisSession = true
        } else if (unlockController.isDeviceSecure &&
            screenAwake &&
            vm.uiState.value.screen == AppScreen.LIVE_LOCK &&
            vm.uiState.value.activeSheet == ActiveSheet.NONE &&
            ((wasLockedThisSession && sawDeviceLocked) || (launchedFromLockScreen && !prestaged))
        ) {
            closeLockScreenImmediately()
            return
        }

        val hideNav = vm.uiState.value.screen == AppScreen.LIVE_LOCK
        window.decorView.post {
            if (!isFinishing && !isDestroyed) {
                syncSystemNavBarVisibility(hideNav = hideNav)
                armSilentFingerprintIfReady()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            val pm = getSystemService(PowerManager::class.java)
            val screenAwake = pm?.isInteractive == true
            if (unlockController.isDeviceSecure &&
                screenAwake &&
                wasLockedThisSession &&
                sawDeviceLocked &&
                !unlockController.isDeviceLocked &&
                vm.uiState.value.screen == AppScreen.LIVE_LOCK &&
                vm.uiState.value.activeSheet == ActiveSheet.NONE
            ) {
                closeLockScreenImmediately()
                return
            }
            syncSystemNavBarVisibility(hideNav = vm.uiState.value.screen == AppScreen.LIVE_LOCK)
        }
    }

    override fun onPause() {
        unlockController.stopSilentFingerprintListener()
        vm.flushMirrorNow()
        super.onPause()
    }

    override fun onDestroy() {
        unlockController.stopSilentFingerprintListener()
        if (isLockStateReceiverRegistered) {
            runCatching { unregisterReceiver(lockStateReceiver) }
            isLockStateReceiverRegistered = false
        }
        super.onDestroy()
    }

    private fun armSilentFingerprintIfReady() {
        if (isFinishing || isDestroyed) return
        val isInteractive = getSystemService(PowerManager::class.java)?.isInteractive == true
        if (!isInteractive) {
            unlockController.stopSilentFingerprintListener()
            return
        }
        if (vm.uiState.value.screen == AppScreen.LIVE_LOCK &&
            vm.uiState.value.activeSheet == ActiveSheet.NONE &&
            unlockController.isDeviceSecure &&
            unlockController.isDeviceLocked
        ) {
            unlockController.startSilentFingerprintListener(
                onAuthenticated = { closeLockScreenImmediately() }
            )
        }
    }

    /**
     * When the phone has NO password/PIN/pattern (swipe lock only), forcibly dismiss the default
     * Android swipe keyguard underneath Liquid Glass so only Liquid Glass is ever shown!
     */
    @Suppress("DEPRECATION")
    private fun suppressUnsecuredDefaultKeyguard() {
        if (!unlockController.isDeviceSecure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD)
        }
    }

    private fun syncSystemNavBarVisibility(hideNav: Boolean) {
        if (lastNavBarHidden == hideNav) return
        lastNavBarHidden = hideNav
        runCatching {
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            if (hideNav) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.navigationBars())
            } else {
                controller.show(WindowInsetsCompat.Type.navigationBars())
            }
        }
    }

    private fun handleSwipeUpToPassword() {
        if (!unlockController.isDeviceSecure) {
            closeLockScreenImmediately(showUnsecuredHint = !launchedFromLockScreen)
            return
        }
        unlockController.requestSystemPasswordUnlock(
            onUnlocked = { closeLockScreenImmediately() },
            onCancelled = { armSilentFingerprintIfReady() }
        )
    }

    private fun closeLockScreenImmediately(showUnsecuredHint: Boolean = false) {
        if (isFinishing || isDestroyed) return
        unlockController.stopSilentFingerprintListener()
        wasLockedThisSession = false
        sawDeviceLocked = false
        if (showUnsecuredHint) {
            vm.showMessage(getString(R.string.msg_no_lock_configured))
        }
        if (launchedFromLockScreen) {
            launchedFromLockScreen = false
            finishAndRemoveTask()
        } else {
            finish()
        }
        @Suppress("DEPRECATION")
        overridePendingTransition(0, android.R.anim.fade_out)
    }

    private fun registerLockStateReceiver() {
        if (isLockStateReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        isLockStateReceiverRegistered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(lockStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(lockStateReceiver, filter)
            }
            true
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun enableShowOverLockScreenOnly() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
    }

    private enum class PhotoPickMode {
        COLLECTION,
        COLLECTION_DEPTH,
        DRAFT,
        DRAFT_DEPTH
    }
}
