package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.CustomWallpaperStore
import com.example.data.DepthMaskGenerator
import com.example.data.LockScreenMirror
import com.example.data.LockScreenRepository
import com.example.model.ActiveSheet
import com.example.model.AppScreen
import com.example.model.BackdropTone
import com.example.model.ClockFontStyle
import com.example.model.ClockLayoutMode
import com.example.model.ClockRenderMode
import com.example.model.DateHeaderStyle
import com.example.model.FocusMode
import com.example.model.GlassAppearanceMode
import com.example.model.LockScreenProfile
import com.example.model.LockScreenUiState
import com.example.model.LockWidgetType
import com.example.model.NumeralScript
import com.example.model.PresetWallpaper
import com.example.model.ThemeFamily
import com.example.model.ShortcutAction
import com.example.model.WidgetDockPosition
import com.example.model.defaultProfiles
import com.example.system.LockScreenService
import com.example.system.NotificationMediaHub
import com.example.system.ScreenOffAccessibilityService
import com.example.system.TorchController
import com.example.system.applyProfileAsDeviceLockWallpaper
import com.example.system.applySystemFocusMode
import com.example.system.isAppHiddenFromLauncher
import com.example.system.isDndPolicyAccessGranted
import com.example.system.launchBatterySettings
import com.example.system.launchCalendarApp
import com.example.system.launchDndPolicyAccessSettings
import com.example.system.launchOverlayPermissionSettings
import com.example.system.launchRealShortcut
import com.example.system.launchSoundSettings
import com.example.system.launchStorageSettings
import com.example.system.launchSystemSecuritySettings
import com.example.system.launchWifiSettings
import com.example.system.observeSystemTelemetryChanges
import com.example.system.readDeviceTelemetrySnapshot
import com.example.system.readFastClockTelemetrySnapshot
import com.example.system.readSystemFocusMode
import com.example.system.setAppHiddenFromLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LockScreenViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = LockScreenRepository(appContext)
    @Volatile
    private var torchControllerInstance: TorchController? = null
    private var telemetryJob: Job? = null
    private var chargingBurstJob: Job? = null
    private var lastObservedCharging: Boolean? = null

    private fun getOrCreateTorchController(): TorchController {
        return torchControllerInstance ?: synchronized(this) {
            torchControllerInstance ?: TorchController(appContext).also {
                torchControllerInstance = it
            }
        }
    }

    private val initialMirror = LockScreenMirror.readFullState(appContext)

    private val _uiState = MutableStateFlow(
        LockScreenUiState(
            profiles = initialMirror?.profiles ?: defaultProfiles(),
            activeProfileIndex = initialMirror?.activeIndex ?: 1,
            hasOverlayPermission = false,
            hasNotificationAccess = false,
            showOnLockScreenEnabled = initialMirror?.showOnLockScreenEnabled
                ?: LockScreenMirror.isOverlayEnabled(appContext),
            isLoaded = initialMirror != null,
            telemetry = appContext.readFastClockTelemetrySnapshot(
                dateStyle = (initialMirror?.profiles?.getOrNull(initialMirror.activeIndex)
                    ?: defaultProfiles()[1]).dateHeaderStyle
            )
        )
    )
    val uiState: StateFlow<LockScreenUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            if (initialMirror == null) {
                val stored = withContext(Dispatchers.IO) { repository.loadInitial() }
                val canOverlay = withContext(Dispatchers.IO) { Settings.canDrawOverlays(appContext) }
                val hasNotif = withContext(Dispatchers.IO) { NotificationMediaHub.hasNotificationAccess(appContext) }
                _uiState.update { state ->
                    if (state.isLoaded) return@update state
                    val safeList = stored.profiles.ifEmpty { defaultProfiles() }
                    val safeIdx = stored.activeIndex.coerceIn(0, safeList.lastIndex)
                    state.copy(
                        profiles = safeList,
                        activeProfileIndex = safeIdx,
                        showOnLockScreenEnabled = stored.showOnLockScreenEnabled,
                        hasOverlayPermission = canOverlay,
                        hasNotificationAccess = hasNotif,
                        isLoaded = true
                    )
                }
                withContext(Dispatchers.IO) {
                    val state = _uiState.value
                    if (state.profiles.isNotEmpty()) {
                        LockScreenMirror.writeFullStateSync(
                            appContext,
                            state.profiles,
                            state.activeProfileIndex.coerceIn(0, state.profiles.lastIndex),
                            state.showOnLockScreenEnabled
                        )
                    }
                }
            }
            warmUpPresetDepthMasks()
        }
    }

    private fun warmUpPresetDepthMasks() {
        val snapshot = _uiState.value.profiles
        val hasPending = snapshot.any { p ->
            p.depthEffectEnabled && p.depthMaskUri.isNullOrBlank() && p.customPhotoUri.isNullOrBlank() && !p.preset.supportsDepthCurve
        }
        if (!hasPending) return
        viewModelScope.launch(Dispatchers.IO) {
            delay(1400L)
            val current = _uiState.value.profiles
            var changed = false
            val updated = current.map { p ->
                if (p.depthEffectEnabled && p.depthMaskUri.isNullOrBlank() && p.customPhotoUri.isNullOrBlank() && !p.preset.supportsDepthCurve) {
                    val uri = DepthMaskGenerator.generateDepthMaskForProfile(appContext, p)
                    if (uri != null) {
                        changed = true
                        p.copy(depthMaskUri = uri)
                    } else p
                } else p
            }
            if (changed) {
                _uiState.update { state ->
                    if (state.profiles.size == updated.size) {
                        state.copy(profiles = updated)
                    } else state
                }
                persistCurrent()
            }
        }
    }

    /**
     * Battery-saving lifecycle gate: only listens to battery/network/torch/time broadcasts
     * while the UI is actively visible in the foreground.
     */
    fun setTelemetryActive(active: Boolean) {
        if (active) {
            if (telemetryJob?.isActive == true) return
            refreshPermissions()
            telemetryJob = viewModelScope.launch {
                val torchCtrl = withContext(Dispatchers.IO) { getOrCreateTorchController() }
                combine(
                    appContext.observeSystemTelemetryChanges(),
                    torchCtrl.observeTorchState()
                ) { fullRefresh, torchOn ->
                    val current = _uiState.value
                    val style = current.displayedProfile.dateHeaderStyle
                    val prevTel = current.telemetry
                    appContext.readDeviceTelemetrySnapshot(
                        isTorchOn = torchOn,
                        hasTorch = torchCtrl.hasTorch,
                        dateStyle = style,
                        includeStorage = fullRefresh || prevTel.totalStorageGb <= 0L,
                        fallbackFreeStorageGb = prevTel.freeStorageGb,
                        fallbackTotalStorageGb = prevTel.totalStorageGb
                    )
                }.flowOn(Dispatchers.IO)
                    .distinctUntilChanged()
                    .collect { snapshot ->
                        val prevCharging = lastObservedCharging
                        lastObservedCharging = snapshot.isCharging
                        val pluggedInNow = prevCharging == false && snapshot.isCharging
                        _uiState.update { state ->
                            val canShowOnLock = state.screen == AppScreen.LIVE_LOCK && state.activeSheet == ActiveSheet.NONE
                            val nextShowCharging = when {
                                !snapshot.isCharging -> false
                                pluggedInNow && canShowOnLock -> true
                                else -> state.showChargingOverlay && canShowOnLock
                            }
                            state.copy(
                                telemetry = snapshot,
                                showChargingOverlay = nextShowCharging,
                                chargingBurstKey = if (pluggedInNow && canShowOnLock) state.chargingBurstKey + 1 else state.chargingBurstKey
                            )
                        }
                        if (pluggedInNow) {
                            startShortChargingTelemetryPulse()
                        } else if (!snapshot.isCharging) {
                            chargingBurstJob?.cancel()
                            chargingBurstJob = null
                        }
                    }
            }
        } else {
            telemetryJob?.cancel()
            telemetryJob = null
            chargingBurstJob?.cancel()
            chargingBurstJob = null
            _uiState.update { it.copy(showChargingOverlay = false) }
        }
    }

    fun triggerChargingOverlayReplay() {
        val state = _uiState.value
        if (!state.telemetry.isCharging || state.screen != AppScreen.LIVE_LOCK || state.activeSheet != ActiveSheet.NONE) return
        _uiState.update {
            it.copy(
                showChargingOverlay = true,
                chargingBurstKey = it.chargingBurstKey + 1
            )
        }
        startShortChargingTelemetryPulse(immediateFirstRead = true)
    }

    fun dismissChargingOverlay() {
        chargingBurstJob?.cancel()
        chargingBurstJob = null
        _uiState.update { it.copy(showChargingOverlay = false) }
    }

    private fun startShortChargingTelemetryPulse(immediateFirstRead: Boolean = false) {
        chargingBurstJob?.cancel()
        chargingBurstJob = viewModelScope.launch(Dispatchers.IO) {
            val sampleDelaysMs = if (immediateFirstRead) {
                longArrayOf(0L, 450L, 700L, 900L, 1000L, 1000L)
            } else {
                longArrayOf(350L, 650L, 900L, 1000L, 1000L)
            }
            for (waitMs in sampleDelaysMs) {
                if (waitMs > 0L) delay(waitMs)
                val current = _uiState.value
                if (!current.showChargingOverlay || !current.telemetry.isCharging) return@launch
                val torchCtrl = getOrCreateTorchController()
                val prevTel = current.telemetry
                val updated = appContext.readDeviceTelemetrySnapshot(
                    isTorchOn = prevTel.isTorchOn,
                    hasTorch = torchCtrl.hasTorch,
                    dateStyle = current.displayedProfile.dateHeaderStyle,
                    includeStorage = false,
                    fallbackFreeStorageGb = prevTel.freeStorageGb,
                    fallbackTotalStorageGb = prevTel.totalStorageGb
                )
                _uiState.update { it.copy(telemetry = updated) }
            }
        }
    }

    fun refreshPermissions() {
        viewModelScope.launch {
            val perms = withContext(Dispatchers.IO) {
                PermSnapshot(
                    hasOverlay = Settings.canDrawOverlays(appContext),
                    hasNotif = NotificationMediaHub.hasNotificationAccess(appContext),
                    hasDnd = appContext.isDndPolicyAccessGranted(),
                    systemFocus = appContext.readSystemFocusMode(),
                    isHidden = appContext.isAppHiddenFromLauncher(),
                    hasScreenOff = ScreenOffAccessibilityService.isEnabled(appContext)
                )
            }
            _uiState.update {
                it.copy(
                    hasOverlayPermission = perms.hasOverlay,
                    hasNotificationAccess = perms.hasNotif,
                    hasDndAccess = perms.hasDnd,
                    systemFocusMode = perms.systemFocus,
                    isLauncherHidden = perms.isHidden,
                    hasAccessibilityScreenOff = perms.hasScreenOff
                )
            }
            if (perms.hasNotif) {
                NotificationMediaHub.ensureListenerBound(appContext)
            }
            if (perms.hasOverlay && _uiState.value.showOnLockScreenEnabled) {
                LockScreenService.start(appContext)
            }
        }
    }

    private data class PermSnapshot(
        val hasOverlay: Boolean,
        val hasNotif: Boolean,
        val hasDnd: Boolean,
        val systemFocus: FocusMode,
        val isHidden: Boolean,
        val hasScreenOff: Boolean
    )

    fun requestScreenOffByDoubleTap() {
        if (!ScreenOffAccessibilityService.isSupportedOnDevice) {
            showMessage(appContext.getString(R.string.msg_sleep_requires_android_9))
            return
        }
        val locked = ScreenOffAccessibilityService.lockScreenNow(appContext)
        if (!locked) {
            showMessage(appContext.getString(R.string.msg_enable_accessibility_sleep))
            ScreenOffAccessibilityService.openAccessibilitySettings(appContext)
        }
    }

    fun openAccessibilitySettings() {
        if (!ScreenOffAccessibilityService.isSupportedOnDevice) {
            showMessage(appContext.getString(R.string.msg_sleep_requires_android_9))
            return
        }
        ScreenOffAccessibilityService.openAccessibilitySettings(appContext)
    }

    fun setHideFromHomeScreen(hidden: Boolean) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                appContext.setAppHiddenFromLauncher(hidden)
            }
            if (ok) {
                _uiState.update {
                    it.copy(
                        isLauncherHidden = hidden,
                        snackbarMessage = appContext.getString(
                            if (hidden) R.string.msg_app_hidden else R.string.msg_app_shown
                        )
                    )
                }
            } else {
                showMessage(appContext.getString(R.string.msg_hide_app_failed))
            }
        }
    }

    fun refreshOverlayPermission() = refreshPermissions()

    fun openCollections() {
        _uiState.update {
            it.copy(
                screen = AppScreen.COLLECTIONS,
                activeSheet = ActiveSheet.NONE,
                isClockSelected = false,
                isCreatingNewProfile = false
            )
        }
    }

    fun openCreateTheme() {
        _uiState.update {
            it.copy(
                screen = AppScreen.CREATE_THEME,
                draftProfile = null,
                activeSheet = ActiveSheet.NONE,
                isClockSelected = false,
                isCreatingNewProfile = false
            )
        }
    }

    fun closeCreateTheme() {
        _uiState.update {
            it.copy(
                screen = AppScreen.COLLECTIONS,
                draftProfile = null,
                activeSheet = ActiveSheet.NONE,
                isClockSelected = false,
                isCreatingNewProfile = false
            )
        }
    }

    fun createAndCustomizeFromGallery(
        title: String,
        preset: PresetWallpaper = PresetWallpaper.IOS27_ORBS,
        tone: BackdropTone = BackdropTone.NATURAL,
        glassMode: GlassAppearanceMode = GlassAppearanceMode.CLEAR,
        colorArgb: Long = 0xFFE8EDFF,
        isAdaptiveColor: Boolean = true,
        fontStyle: ClockFontStyle = ClockFontStyle.TALL_CONDENSED,
        stretchY: Float = 2.28f,
        customPhotoUri: String? = null,
        depthMaskUri: String? = null,
        clockLayoutMode: ClockLayoutMode = ClockLayoutMode.HERO,
        useSquircleWidgets: Boolean = preset.defaultSquircleWidgets
    ) {
        val base = _uiState.value.activeProfile
        val draft = LockScreenProfile(
            title = title,
            presetId = preset.id,
            customPhotoUri = customPhotoUri,
            depthMaskUri = depthMaskUri,
            depthShiftY = 0f,
            fontStyle = fontStyle,
            numeralScript = base.numeralScript,
            renderMode = ClockRenderMode.GLASS,
            dateHeaderStyle = base.dateHeaderStyle,
            showBatteryInDateRow = true,
            showMusicWidget = true,
            showNotificationPill = true,
            useSquircleWidgets = useSquircleWidgets,
            colorArgb = colorArgb,
            isAdaptiveColor = isAdaptiveColor,
            fontWeightFraction = 0.34f,
            glassOpacity = 0.42f,
            clockStretchY = stretchY,
            depthEffectEnabled = false,
            backdropTone = tone,
            glassAppearanceMode = glassMode,
            clockLayoutMode = clockLayoutMode,
            activeWidgets = emptyList()
        )
        _uiState.update {
            it.copy(
                screen = AppScreen.CUSTOMIZE,
                draftProfile = draft,
                activeSheet = ActiveSheet.NONE,
                isClockSelected = true,
                isCreatingNewProfile = true
            )
        }
    }

    fun saveCreatedTheme() {
        val state = _uiState.value
        val draft = state.draftProfile ?: return
        if (!state.isLoaded) {
            viewModelScope.launch {
                val base = repository.loadInitial()
                val updated = base.profiles + draft
                val newIndex = updated.lastIndex
                _uiState.update {
                    it.copy(
                        profiles = updated,
                        activeProfileIndex = newIndex,
                        draftProfile = null,
                        screen = AppScreen.LIVE_LOCK,
                        activeSheet = ActiveSheet.NONE,
                        isClockSelected = false,
                        isCreatingNewProfile = false,
                        showOnLockScreenEnabled = base.showOnLockScreenEnabled,
                        isLoaded = true
                    )
                }
                repository.saveAsync(updated, newIndex, base.showOnLockScreenEnabled)
            }
            return
        }
        val updated = state.profiles + draft
        val newIndex = updated.lastIndex
        _uiState.update {
            it.copy(
                profiles = updated,
                activeProfileIndex = newIndex,
                draftProfile = null,
                screen = AppScreen.LIVE_LOCK,
                activeSheet = ActiveSheet.NONE,
                isClockSelected = false,
                isCreatingNewProfile = false
            )
        }
        repository.saveAsync(updated, newIndex, state.showOnLockScreenEnabled)
    }

    fun openLiveLock(profileIndex: Int? = null) {
        val current = _uiState.value
        val maxIdx = (current.profiles.size - 1).coerceAtLeast(0)
        val nextIndex = profileIndex?.coerceIn(0, maxIdx) ?: current.activeProfileIndex.coerceIn(0, maxIdx)
        _uiState.update {
            it.copy(
                screen = AppScreen.LIVE_LOCK,
                activeSheet = ActiveSheet.NONE,
                activeProfileIndex = nextIndex,
                draftProfile = null,
                isClockSelected = false,
                isCreatingNewProfile = false
            )
        }
        persistCurrent()
    }

    fun selectCollectionIndex(index: Int) {
        val state = _uiState.value
        val maxIdx = (state.profiles.size - 1).coerceAtLeast(0)
        val clamped = index.coerceIn(0, maxIdx)
        if (state.activeProfileIndex == clamped) return
        _uiState.update { it.copy(activeProfileIndex = clamped) }
        if (state.isLoaded) {
            persistCurrent()
        }
    }

    fun deleteProfile(index: Int) {
        val state = _uiState.value
        if (state.profiles.size <= 1 || index !in state.profiles.indices) return
        val removed = state.profiles[index]
        val updated = state.profiles.toMutableList().apply { removeAt(index) }
        val nextIndex = when {
            state.activeProfileIndex > index -> state.activeProfileIndex - 1
            state.activeProfileIndex >= updated.size -> updated.lastIndex
            else -> state.activeProfileIndex
        }.coerceIn(0, updated.lastIndex)

        _uiState.update {
            it.copy(
                profiles = updated,
                activeProfileIndex = nextIndex,
                snackbarMessage = appContext.getString(R.string.msg_theme_deleted)
            )
        }
        persistCurrent()

        // Safely prune unreferenced local wallpaper/mask files in background
        viewModelScope.launch(Dispatchers.IO) {
            removed.hostedAppWidgetIds.forEach { id ->
                com.example.system.SystemWidgetHost.deleteWidgetId(appContext, id)
            }
            val remainingPhotos = updated.mapNotNull { it.customPhotoUri }.toSet()
            val remainingMasks = updated.mapNotNull { it.depthMaskUri }.toSet()
            removed.customPhotoUri?.takeIf { it !in remainingPhotos }?.let { uri ->
                runCatching { CustomWallpaperStore.resolveLocalFile(uri)?.delete() }
            }
            removed.depthMaskUri?.takeIf { it !in remainingMasks }?.let { uri ->
                runCatching { CustomWallpaperStore.resolveLocalFile(uri)?.delete() }
            }
        }
    }

    fun openCustomize(profileIndex: Int? = null) {
        val current = _uiState.value
        val maxIdx = (current.profiles.size - 1).coerceAtLeast(0)
        val targetIndex = profileIndex?.coerceIn(0, maxIdx) ?: current.activeProfileIndex.coerceIn(0, maxIdx)
        val seed = current.profiles.getOrElse(targetIndex) { defaultProfiles().first() }
        _uiState.update {
            it.copy(
                activeProfileIndex = targetIndex,
                screen = AppScreen.CUSTOMIZE,
                draftProfile = seed,
                activeSheet = ActiveSheet.NONE,
                isClockSelected = true,
                isCreatingNewProfile = false
            )
        }
    }

    fun cancelCustomize() {
        val wasNew = _uiState.value.isCreatingNewProfile
        _uiState.update {
            it.copy(
                screen = if (wasNew) AppScreen.CREATE_THEME else AppScreen.LIVE_LOCK,
                draftProfile = null,
                activeSheet = ActiveSheet.NONE,
                isClockSelected = false,
                isCreatingNewProfile = false
            )
        }
    }

    fun commitCustomize() {
        val state = _uiState.value
        val draft = state.draftProfile ?: return
        if (state.isCreatingNewProfile) {
            val updated = state.profiles + draft
            val newIndex = updated.lastIndex
            _uiState.update {
                it.copy(
                    profiles = updated,
                    activeProfileIndex = newIndex,
                    draftProfile = null,
                    screen = AppScreen.LIVE_LOCK,
                    activeSheet = ActiveSheet.NONE,
                    isClockSelected = false,
                    isCreatingNewProfile = false
                )
            }
            persistCurrent()
            return
        }
        val updated = if (state.profiles.isEmpty()) {
            listOf(draft)
        } else {
            val safeIdx = state.activeProfileIndex.coerceIn(0, state.profiles.lastIndex)
            state.profiles.toMutableList().apply { set(safeIdx, draft) }
        }
        val nextIdx = state.activeProfileIndex.coerceIn(0, updated.lastIndex)
        _uiState.update {
            it.copy(
                profiles = updated,
                activeProfileIndex = nextIdx,
                draftProfile = null,
                screen = AppScreen.LIVE_LOCK,
                activeSheet = ActiveSheet.NONE,
                isClockSelected = false,
                isCreatingNewProfile = false
            )
        }
        persistCurrent()
    }

    fun openSheet(sheet: ActiveSheet) {
        _uiState.update {
            it.copy(
                activeSheet = sheet,
                isClockSelected = sheet == ActiveSheet.FONT_AND_COLOR || it.isClockSelected
            )
        }
    }

    fun closeSheet() {
        _uiState.update { it.copy(activeSheet = ActiveSheet.NONE) }
    }

    private fun updateDraft(transform: (LockScreenProfile) -> LockScreenProfile) {
        _uiState.update { state ->
            val currentDraft = state.draftProfile ?: state.activeProfile
            state.copy(draftProfile = transform(currentDraft))
        }
    }

    fun renameDraftTheme(title: String) = updateDraft {
        val clean = title.take(28)
        it.copy(title = clean)
    }

    fun setClockFont(font: ClockFontStyle) = updateDraft { it.copy(fontStyle = font) }
    fun setNumeralScript(script: NumeralScript) = updateDraft { it.copy(numeralScript = script) }
    fun setRenderMode(mode: ClockRenderMode) = updateDraft { it.copy(renderMode = mode) }
    fun setClockColor(color: Color, isAdaptive: Boolean) = updateDraft {
        it.copy(colorArgb = color.toArgb().toLong() and 0xFFFFFFFFL, isAdaptiveColor = isAdaptive)
    }
    fun setSecondaryClockColor(color: Color) = updateDraft {
        it.copy(
            secondaryColorArgb = color.toArgb().toLong() and 0xFFFFFFFFL,
            useDoubleColor = true
        )
    }
    fun toggleDoubleColor() = updateDraft { current ->
        val next = !current.useDoubleColor
        val nextSecondary = if (next && current.secondaryColorArgb == current.colorArgb) {
            0xFFBAC8A2L
        } else {
            current.secondaryColorArgb
        }
        current.copy(useDoubleColor = next, secondaryColorArgb = nextSecondary)
    }
    fun toggleSplitWidgetGrid() = updateDraft { current ->
        current.copy(
            useSplitWidgetGrid = !current.useSplitWidgetGrid,
            widgetOffsetXFraction = 0f,
            widgetOffsetYFraction = 0f
        )
    }
    fun resetLayoutPositions() = updateDraft {
        it.copy(
            clockOffsetXFraction = 0f,
            clockOffsetYFraction = 0f,
            widgetOffsetXFraction = 0f,
            widgetOffsetYFraction = 0f
        )
    }
    fun setFontWeightFraction(value: Float) = updateDraft { it.copy(fontWeightFraction = value.coerceIn(0f, 1f)) }
    fun setGlassOpacity(value: Float) = updateDraft { it.copy(glassOpacity = value.coerceIn(0.14f, 0.95f)) }
    fun setClockStretchY(value: Float) = updateDraft { it.copy(clockStretchY = value.coerceIn(0.60f, 3.50f)) }
    fun setClockOffsetY(value: Float) = updateDraft { it.copy(clockOffsetYFraction = value.coerceIn(-0.08f, 0.52f)) }
    fun setClockOffset(xFraction: Float, yFraction: Float) = updateDraft {
        it.copy(
            clockOffsetXFraction = xFraction.coerceIn(-0.42f, 0.42f),
            clockOffsetYFraction = yFraction.coerceIn(-0.08f, 0.52f)
        )
    }
    fun setWidgetOffset(xFraction: Float, yFraction: Float) = updateDraft {
        it.copy(
            widgetOffsetXFraction = xFraction.coerceIn(-0.42f, 0.42f),
            widgetOffsetYFraction = yFraction.coerceIn(-0.68f, 0.48f)
        )
    }
    fun setClockTiltDegrees(value: Float) = updateDraft { it.copy(clockTiltDegrees = value.coerceIn(-20f, 20f)) }
    fun setDepthShiftY(value: Float) = updateDraft { it.copy(depthShiftY = value.coerceIn(-0.22f, 0.25f)) }
    fun cycleBackdropTone() = updateDraft { it.copy(backdropTone = it.backdropTone.next()) }
    fun setBackdropTone(tone: BackdropTone) = updateDraft { it.copy(backdropTone = tone) }
    fun toggleSpatialDarkBoost() = updateDraft { it.copy(spatialDarkBoost = !it.spatialDarkBoost) }
    fun toggleShowBatteryInDateRow() = updateDraft { it.copy(showBatteryInDateRow = !it.showBatteryInDateRow) }
    fun toggleShowMusicWidget() = updateDraft { it.copy(showMusicWidget = !it.showMusicWidget) }
    fun toggleShowNotificationPill() = updateDraft { it.copy(showNotificationPill = !it.showNotificationPill) }
    fun toggleSquircleWidgets() = updateDraft { it.copy(useSquircleWidgets = !it.useSquircleWidgets) }
    fun setGlassAppearanceMode(mode: GlassAppearanceMode) = updateDraft { it.copy(glassAppearanceMode = mode) }
    fun setGlassClarity(value: Float) = updateDraft { it.copy(glassClarity = value.coerceIn(0f, 1f)) }
    fun setClockLayoutMode(mode: ClockLayoutMode) = updateDraft { current ->
        if (mode == ClockLayoutMode.SPLIT_LEFT) {
            val companion = if (current.secondaryColorArgb == current.colorArgb) {
                0xFFBAC8A2L
            } else {
                current.secondaryColorArgb
            }
            current.copy(
                clockLayoutMode = mode,
                useDoubleColor = true,
                secondaryColorArgb = companion,
                useSplitWidgetGrid = true,
                clockOffsetXFraction = 0f,
                clockOffsetYFraction = 0f,
                widgetOffsetXFraction = 0f,
                widgetOffsetYFraction = 0f
            )
        } else {
            current.copy(
                clockLayoutMode = mode,
                useSplitWidgetGrid = if (current.clockLayoutMode == ClockLayoutMode.SPLIT_LEFT) false else current.useSplitWidgetGrid,
                clockOffsetXFraction = 0f,
                widgetOffsetXFraction = 0f,
                widgetOffsetYFraction = 0f
            )
        }
    }
    fun setWidgetDockPosition(pos: WidgetDockPosition) = updateDraft { it.copy(widgetDockPosition = pos) }
    fun toggleSpatialParallax() = updateDraft { it.copy(spatialParallaxEnabled = !it.spatialParallaxEnabled) }
    fun toggleWallpaperExtend() = updateDraft { it.copy(wallpaperExtendBlur = !it.wallpaperExtendBlur) }

    fun setDateHeaderStyle(style: DateHeaderStyle) {
        updateDraft { it.copy(dateHeaderStyle = style) }
        val fastSnap = appContext.readFastClockTelemetrySnapshot(dateStyle = style)
        _uiState.update {
            it.copy(telemetry = it.telemetry.copy(dateLabel = fastSnap.dateLabel))
        }
        viewModelScope.launch(Dispatchers.IO) {
            val torchCtrl = getOrCreateTorchController()
            val snap = appContext.readDeviceTelemetrySnapshot(
                isTorchOn = _uiState.value.telemetry.isTorchOn,
                hasTorch = torchCtrl.hasTorch,
                dateStyle = style
            )
            _uiState.update { it.copy(telemetry = snap) }
        }
    }

    fun selectDraftPresetWallpaper(preset: PresetWallpaper) {
        updateDraft {
            val nextTitle = if (it.title == it.preset.title || it.title == "Photo" || it.title.isBlank()) {
                preset.title
            } else {
                it.title
            }
            it.copy(
                title = nextTitle,
                presetId = preset.id,
                customPhotoUri = null,
                depthMaskUri = null,
                depthShiftY = 0f,
                colorArgb = preset.defaultClockArgb,
                isAdaptiveColor = preset.family == ThemeFamily.IOS27 ||
                    preset == PresetWallpaper.DEPTH_LAKE ||
                    preset == PresetWallpaper.DEPTH_MILKYWAY,
                depthEffectEnabled = false
            )
        }
    }

    fun toggleDepthEffect() {
        val current = _uiState.value.displayedProfile
        val nextEnabled = !current.depthEffectEnabled
        updateDraft { it.copy(depthEffectEnabled = nextEnabled) }
        // Automatically generate a real on-device foreground subject mask for custom photos or non-curve presets!
        val needsMask = nextEnabled &&
            current.depthMaskUri.isNullOrBlank() &&
            (!current.customPhotoUri.isNullOrBlank() || !current.preset.supportsDepthCurve)
        if (needsMask) {
            detectDepthMaskForDraft(silentIfSuccess = true)
        }
    }

    fun detectDepthMaskForDraft(silentIfSuccess: Boolean = false) {
        val profile = _uiState.value.draftProfile ?: _uiState.value.activeProfile
        if (_uiState.value.isGeneratingDepth) return
        _uiState.update { it.copy(isGeneratingDepth = true) }
        viewModelScope.launch {
            val maskUri = DepthMaskGenerator.generateDepthMaskForProfile(appContext, profile)
            _uiState.update { state ->
                if (maskUri != null) {
                    val base = state.draftProfile ?: state.activeProfile
                    state.copy(
                        isGeneratingDepth = false,
                        draftProfile = base.copy(depthMaskUri = maskUri, depthEffectEnabled = true),
                        snackbarMessage = if (silentIfSuccess) null else appContext.getString(R.string.msg_depth_ready)
                    )
                } else {
                    state.copy(
                        isGeneratingDepth = false,
                        snackbarMessage = appContext.getString(R.string.msg_depth_failed)
                    )
                }
            }
        }
    }

    fun importPhotoIntoDraft(uri: Uri, autoDetectDepth: Boolean = false) {
        viewModelScope.launch {
            val permanentUri = CustomWallpaperStore.importPhotoToAppStorage(appContext, uri)
            if (permanentUri.isNullOrBlank()) {
                showMessage(appContext.getString(R.string.msg_photo_import_failed))
                return@launch
            }
            val current = _uiState.value.draftProfile ?: _uiState.value.activeProfile
            val updatedDraft = current.copy(
                title = if (current.title == current.preset.title) "Photo" else current.title,
                customPhotoUri = permanentUri,
                depthMaskUri = null,
                depthShiftY = 0f,
                depthEffectEnabled = false
            )
            _uiState.update {
                it.copy(draftProfile = updatedDraft, isGeneratingDepth = false)
            }
            if (autoDetectDepth) {
                detectDepthMaskForDraft(silentIfSuccess = false)
            }
        }
    }

    fun setShortcut(isLeft: Boolean, action: ShortcutAction) = updateDraft {
        if (isLeft) it.copy(leftShortcut = action) else it.copy(rightShortcut = action)
    }

    fun toggleWidget(widget: LockWidgetType) = updateDraft { profile ->
        val next = if (profile.activeWidgets.contains(widget)) {
            profile.activeWidgets - widget
        } else {
            (profile.activeWidgets + widget).take(4)
        }
        profile.copy(activeWidgets = next)
    }

    fun addHostedWidgetId(appWidgetId: Int) = updateDraft { profile ->
        val next = (profile.hostedAppWidgetIds + appWidgetId).distinct().take(2)
        profile.copy(hostedAppWidgetIds = next)
    }

    fun removeHostedWidgetId(appWidgetId: Int) {
        com.example.system.SystemWidgetHost.deleteWidgetId(appContext, appWidgetId)
        updateDraft { profile ->
            profile.copy(hostedAppWidgetIds = profile.hostedAppWidgetIds - appWidgetId)
        }
    }

    fun setFocusMode(mode: FocusMode) {
        if (!appContext.isDndPolicyAccessGranted()) {
            _uiState.update {
                it.copy(
                    hasDndAccess = false,
                    snackbarMessage = appContext.getString(R.string.msg_dnd_permission_needed)
                )
            }
            appContext.launchDndPolicyAccessSettings()
            return
        }

        val applied = appContext.applySystemFocusMode(mode)
        val systemNow = if (applied) mode else appContext.readSystemFocusMode()
        val state = _uiState.value
        if (state.screen == AppScreen.CUSTOMIZE || state.screen == AppScreen.CREATE_THEME) {
            updateDraft { it.copy(focusMode = mode) }
            _uiState.update { it.copy(hasDndAccess = true, systemFocusMode = systemNow) }
        } else {
            val updated = state.profiles.toMutableList().apply {
                if (state.activeProfileIndex in indices) {
                    set(state.activeProfileIndex, get(state.activeProfileIndex).copy(focusMode = mode))
                }
            }
            _uiState.update {
                it.copy(
                    profiles = updated,
                    hasDndAccess = true,
                    systemFocusMode = systemNow
                )
            }
            persistCurrent()
        }
        closeSheet()
    }

    fun openDndPolicyAccessSettings() {
        appContext.launchDndPolicyAccessSettings()
    }

    fun addPresetToCollection(preset: PresetWallpaper) {
        val newProfile = LockScreenProfile(
            title = preset.title,
            presetId = preset.id,
            depthEffectEnabled = false,
            useSquircleWidgets = preset.defaultSquircleWidgets,
            colorArgb = preset.defaultClockArgb,
            fontStyle = ClockFontStyle.TALL_CONDENSED,
            fontWeightFraction = 0.34f,
            glassOpacity = 0.42f,
            clockStretchY = 2.28f,
            activeWidgets = emptyList(),
            isAdaptiveColor = preset.family == ThemeFamily.IOS27 || preset == PresetWallpaper.DEPTH_LAKE || preset == PresetWallpaper.DEPTH_MILKYWAY
        )
        _uiState.update {
            it.copy(
                activeSheet = ActiveSheet.NONE,
                screen = AppScreen.CUSTOMIZE,
                draftProfile = newProfile,
                isClockSelected = true,
                isCreatingNewProfile = true
            )
        }
    }

    fun addCustomPhotoToCollection(uri: Uri, autoDetectDepth: Boolean = false) {
        viewModelScope.launch {
            val permanentUri = CustomWallpaperStore.importPhotoToAppStorage(appContext, uri)
            if (permanentUri.isNullOrBlank()) {
                showMessage(appContext.getString(R.string.msg_photo_import_failed))
                return@launch
            }
            val newProfile = LockScreenProfile(
                title = if (autoDetectDepth) "Depth Photo" else "Photo",
                presetId = PresetWallpaper.IOS27_ORBS.id,
                customPhotoUri = permanentUri,
                depthMaskUri = null,
                depthEffectEnabled = false,
                colorArgb = 0xFFE8EDFF,
                clockStretchY = 2.05f,
                useSquircleWidgets = false,
                activeWidgets = emptyList()
            )

            if (_uiState.value.screen == AppScreen.CREATE_THEME) {
                _uiState.update { state ->
                    state.copy(
                        activeSheet = ActiveSheet.NONE,
                        screen = AppScreen.CUSTOMIZE,
                        draftProfile = newProfile,
                        isClockSelected = true,
                        isCreatingNewProfile = true
                    )
                }
                if (autoDetectDepth) {
                    detectDepthMaskForDraft(silentIfSuccess = false)
                }
                return@launch
            }

            val baseProfiles = if (_uiState.value.isLoaded) {
                _uiState.value.profiles
            } else {
                repository.loadInitial().profiles
            }
            val updated = baseProfiles + newProfile
            val newIndex = updated.lastIndex
            val savedOverlay = _uiState.value.showOnLockScreenEnabled
            _uiState.update { state ->
                state.copy(
                    profiles = updated,
                    activeProfileIndex = newIndex,
                    activeSheet = ActiveSheet.NONE,
                    screen = AppScreen.CUSTOMIZE,
                    draftProfile = newProfile,
                    isClockSelected = true,
                    isLoaded = true
                )
            }
            repository.saveAsync(updated, newIndex, savedOverlay)
            if (autoDetectDepth) {
                detectDepthMaskForDraft(silentIfSuccess = false)
            }
        }
    }

    fun syncMirror() = flushMirrorNow()

    fun flushMirrorNow() {
        val state = _uiState.value
        if (!state.isLoaded || state.profiles.isEmpty()) return
        val safeIdx = state.activeProfileIndex.coerceIn(0, state.profiles.lastIndex)
        LockScreenMirror.writeFullStateSync(
            appContext,
            state.profiles,
            safeIdx,
            state.showOnLockScreenEnabled
        )
    }

    fun setShowOnLockScreen(enabled: Boolean) {
        if (enabled && !Settings.canDrawOverlays(appContext)) {
            _uiState.update {
                it.copy(
                    hasOverlayPermission = false,
                    showOnLockScreenEnabled = false,
                    snackbarMessage = appContext.getString(R.string.msg_overlay_permission_needed)
                )
            }
            appContext.launchOverlayPermissionSettings()
            return
        }
        LockScreenMirror.setOverlayEnabled(appContext, enabled)
        LockScreenMirror.writeActiveProfile(appContext, _uiState.value.activeProfile)
        if (enabled) {
            LockScreenService.start(appContext)
        } else {
            LockScreenService.stop(appContext)
        }
        _uiState.update {
            it.copy(
                showOnLockScreenEnabled = enabled,
                hasOverlayPermission = Settings.canDrawOverlays(appContext),
                snackbarMessage = appContext.getString(
                    if (enabled) R.string.msg_overlay_enabled else R.string.msg_overlay_disabled
                )
            )
        }
        persistCurrent()
    }

    fun openOverlayPermission() = appContext.launchOverlayPermissionSettings()
    fun openNotificationAccessSettings() = NotificationMediaHub.launchNotificationAccessSettings(appContext)
    fun openSystemSecuritySettings() = appContext.launchSystemSecuritySettings()

    fun triggerShortcut(action: ShortcutAction) {
        val result = appContext.launchRealShortcut(action) { toggleTorchInternal() }
        if (result == false) {
            val msgRes = when (action) {
                ShortcutAction.FLASHLIGHT -> R.string.msg_no_flashlight
                ShortcutAction.CAMERA -> R.string.msg_no_camera
                else -> R.string.msg_no_intent_app
            }
            showMessage(appContext.getString(msgRes))
        }
    }

    fun triggerWidgetAction(widget: LockWidgetType) {
        val ok = when (widget) {
            LockWidgetType.BATTERY -> appContext.launchBatterySettings()
            LockWidgetType.CALENDAR -> appContext.launchCalendarApp()
            LockWidgetType.NEXT_ALARM, LockWidgetType.QUICK_CLOCK ->
                appContext.launchRealShortcut(ShortcutAction.ALARM) { false } ?: false
            LockWidgetType.NETWORK -> appContext.launchWifiSettings()
            LockWidgetType.AUDIO -> appContext.launchSoundSettings()
            LockWidgetType.STORAGE -> appContext.launchStorageSettings()
            LockWidgetType.QUICK_CAMERA ->
                appContext.launchRealShortcut(ShortcutAction.CAMERA) { false } ?: false
            LockWidgetType.CALCULATOR ->
                appContext.launchRealShortcut(ShortcutAction.CALCULATOR) { false } ?: false
        }
        if (!ok) showMessage(appContext.getString(R.string.msg_no_intent_app))
    }

    private fun toggleTorchInternal(): Boolean {
        val torchCtrl = getOrCreateTorchController()
        if (!torchCtrl.hasTorch) return false
        val target = !_uiState.value.telemetry.isTorchOn
        val ok = torchCtrl.setTorchEnabled(target)
        if (ok) {
            _uiState.update { it.copy(telemetry = it.telemetry.copy(isTorchOn = target)) }
        }
        return ok
    }

    fun applyCurrentAsSystemLockWallpaper() {
        val profile = _uiState.value.activeProfile
        if (_uiState.value.isApplyingWallpaper) return
        _uiState.update { it.copy(isApplyingWallpaper = true) }
        viewModelScope.launch {
            LockScreenMirror.writeActiveProfile(appContext, profile)
            val ok = applyProfileAsDeviceLockWallpaper(appContext, profile)
            _uiState.update {
                it.copy(
                    isApplyingWallpaper = false,
                    snackbarMessage = appContext.getString(
                        if (ok) R.string.msg_wallpaper_applied else R.string.msg_wallpaper_failed
                    )
                )
            }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun persistCurrent() {
        val state = _uiState.value
        if (!state.isLoaded || state.profiles.isEmpty()) return
        repository.saveAsync(state.profiles, state.activeProfileIndex, state.showOnLockScreenEnabled)
    }
}
