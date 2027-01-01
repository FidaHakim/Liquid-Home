package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BackdropTone
import com.example.model.ClockFontStyle
import com.example.model.ClockLayoutMode
import com.example.model.ClockRenderMode
import com.example.model.DateHeaderStyle
import com.example.model.FocusMode
import com.example.model.GlassAppearanceMode
import com.example.model.LockScreenProfile
import com.example.model.LockWidgetType
import com.example.model.NumeralScript
import com.example.model.ShortcutAction
import com.example.model.WidgetDockPosition
import com.example.model.defaultProfiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

private val Context.lockScreenDataStore by preferencesDataStore(name = "liquid_glass_prefs")

data class StoredLockState(
    val profiles: List<LockScreenProfile>,
    val activeIndex: Int,
    val showOnLockScreenEnabled: Boolean
)

/**
 * Process-wide, non-cancellable IO scope so finishing MainActivity / lock screen tasks
 * can NEVER cancel an in-flight theme save!
 */
private val repositoryPersistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private val repositorySaveMutex = Mutex()

/**
 * Synchronous, atomic, rotating SharedPreferences backup + live mirror.
 * Allows instant frame-1 loading (no default-profiles flash/overwrite race!) and
 * guarantees WallpaperService, LockScreenService, and MainActivity always recover
 * the user's real custom themes and tweaks even after force-stops or DataStore IO errors.
 */
object LockScreenMirror {
    private const val PREFS_NAME = "liquid_glass_live_mirror"
    private const val KEY_ACTIVE_JSON = "active_profile_json"
    private const val KEY_OVERLAY_ENABLED = "overlay_lock_enabled"
    private const val KEY_FULL_PROFILES_JSON = "full_profiles_backup_json"
    private const val KEY_FULL_PROFILES_PREV_JSON = "full_profiles_backup_prev_json"
    private const val KEY_ACTIVE_INDEX = "full_active_index"
    private val mirrorWriteLock = Any()
    private const val KEY_MIGRATED_IOS27_CIRCLES_V1 = "migrated_ios27_circular_widgets_v1"
    private const val KEY_MIGRATED_IOS27_TALL_GLASS_V1 = "migrated_ios27_tall_glass_clock_v1"
    private const val KEY_MIGRATED_CLEAN_DEFAULTS_V1 = "migrated_clean_defaults_no_depth_no_widgets_v1"

    fun markAllMigrationsComplete(context: Context) {
        synchronized(mirrorWriteLock) {
            runCatching {
                prefs(context).edit()
                    .putBoolean(KEY_MIGRATED_IOS27_CIRCLES_V1, true)
                    .putBoolean(KEY_MIGRATED_IOS27_TALL_GLASS_V1, true)
                    .putBoolean(KEY_MIGRATED_CLEAN_DEFAULTS_V1, true)
                    .commit()
            }
        }
    }

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun writeActiveProfile(context: Context, profile: LockScreenProfile) {
        runCatching {
            prefs(context).edit()
                .putString(KEY_ACTIVE_JSON, encodeSingleProfile(profile).toString())
                .apply()
        }
    }

    fun writeFullStateSync(
        context: Context,
        profiles: List<LockScreenProfile>,
        activeIndex: Int,
        showOnLockScreen: Boolean
    ): Boolean {
        if (profiles.isEmpty()) return false
        return synchronized(mirrorWriteLock) {
            runCatching {
                val sp = prefs(context)
                val safeIdx = activeIndex.coerceIn(0, profiles.lastIndex)
                val encodedList = encodeProfilesJson(profiles)
                val encodedActive = encodeSingleProfile(profiles[safeIdx]).toString()
                val previousGood = sp.getString(KEY_FULL_PROFILES_JSON, null)
                val editor = sp.edit()
                    .putString(KEY_FULL_PROFILES_JSON, encodedList)
                    .putInt(KEY_ACTIVE_INDEX, safeIdx)
                    .putString(KEY_ACTIVE_JSON, encodedActive)
                    .putBoolean(KEY_OVERLAY_ENABLED, showOnLockScreen)
                if (!previousGood.isNullOrBlank() && previousGood != encodedList) {
                    editor.putString(KEY_FULL_PROFILES_PREV_JSON, previousGood)
                }
                editor.commit()
            }.getOrDefault(false)
        }
    }

    fun readFullState(context: Context): StoredLockState? {
        val sp = runCatching { prefs(context) }.getOrNull() ?: return null
        val overlayEnabled = runCatching { sp.getBoolean(KEY_OVERLAY_ENABLED, false) }.getOrDefault(false)
        val primaryJson = runCatching { sp.getString(KEY_FULL_PROFILES_JSON, null) }.getOrNull()
        val prevJson = runCatching { sp.getString(KEY_FULL_PROFILES_PREV_JSON, null) }.getOrNull()

        val decoded = decodeProfilesSafely(primaryJson)
            ?: decodeProfilesSafely(prevJson)
            ?: return null

        val savedIdx = runCatching { sp.getInt(KEY_ACTIVE_INDEX, 1) }.getOrDefault(1)
            .coerceIn(0, decoded.lastIndex)
        val rawState = StoredLockState(
            profiles = decoded,
            activeIndex = savedIdx,
            showOnLockScreenEnabled = overlayEnabled
        )
        return migrateLegacySquircleDefaultOnce(context, sp, rawState, persistAsync = true)
    }

    internal fun migrateLegacySquircleDefaultOnce(
        context: Context,
        sp: SharedPreferences = prefs(context),
        state: StoredLockState,
        persistAsync: Boolean = false
    ): StoredLockState {
        var didMigrate = false
        val alreadyMigrated = runCatching { sp.getBoolean(KEY_MIGRATED_IOS27_CIRCLES_V1, false) }.getOrDefault(false)
        val afterCircles = if (alreadyMigrated) state else {
            didMigrate = true
            val migratedProfiles = if (state.profiles.any { it.useSquircleWidgets }) {
                state.profiles.map { it.copy(useSquircleWidgets = false) }
            } else {
                state.profiles
            }
            state.copy(profiles = migratedProfiles)
        }

        val clockMigrated = runCatching { sp.getBoolean(KEY_MIGRATED_IOS27_TALL_GLASS_V1, false) }.getOrDefault(false)
        val afterClock = if (clockMigrated) {
            afterCircles
        } else {
            didMigrate = true
            val unifiedProfiles = afterCircles.profiles.map { p ->
                if (!p.customPhotoUri.isNullOrBlank()) {
                    p
                } else {
                    p.copy(
                        fontStyle = ClockFontStyle.TALL_CONDENSED,
                        renderMode = ClockRenderMode.GLASS,
                        fontWeightFraction = 0.34f,
                        glassOpacity = 0.42f,
                        clockStretchY = 2.28f,
                        depthEffectEnabled = false,
                        depthMaskUri = if (p.preset.supportsDepthCurve) null else p.depthMaskUri
                    )
                }
            }
            afterCircles.copy(profiles = unifiedProfiles)
        }

        val cleanMigrated = runCatching { sp.getBoolean(KEY_MIGRATED_CLEAN_DEFAULTS_V1, false) }.getOrDefault(false)
        val finalState = if (cleanMigrated) {
            afterClock
        } else {
            didMigrate = true
            afterClock.copy(
                profiles = afterClock.profiles.map { p ->
                    p.copy(
                        depthEffectEnabled = false,
                        activeWidgets = emptyList()
                    )
                }
            )
        }

        if (didMigrate) {
            val appCtx = context.applicationContext
            val persistTask = {
                synchronized(mirrorWriteLock) {
                    writeFullStateSync(
                        context = appCtx,
                        profiles = finalState.profiles,
                        activeIndex = finalState.activeIndex,
                        showOnLockScreen = finalState.showOnLockScreenEnabled
                    )
                    runCatching {
                        sp.edit()
                            .putBoolean(KEY_MIGRATED_IOS27_CIRCLES_V1, true)
                            .putBoolean(KEY_MIGRATED_IOS27_TALL_GLASS_V1, true)
                            .putBoolean(KEY_MIGRATED_CLEAN_DEFAULTS_V1, true)
                            .commit()
                    }
                }
            }
            if (persistAsync) {
                repositoryPersistScope.launch {
                    repositorySaveMutex.withLock { persistTask() }
                }
            } else {
                persistTask()
            }
        }
        return finalState
    }

    fun readActiveProfile(context: Context): LockScreenProfile {
        val full = readFullState(context)
        if (full != null) {
            return full.profiles.getOrElse(full.activeIndex) { full.profiles.first() }
        }
        val raw = runCatching { prefs(context).getString(KEY_ACTIVE_JSON, null) }.getOrNull()
        return if (raw.isNullOrBlank()) {
            defaultProfiles()[1]
        } else {
            runCatching { decodeSingleProfile(JSONObject(raw)) }.getOrDefault(defaultProfiles()[1])
        }
    }

    fun setOverlayEnabled(context: Context, enabled: Boolean) {
        runCatching {
            prefs(context).edit().putBoolean(KEY_OVERLAY_ENABLED, enabled).apply()
        }
    }

    fun isOverlayEnabled(context: Context): Boolean =
        runCatching { prefs(context).getBoolean(KEY_OVERLAY_ENABLED, false) }.getOrDefault(false)
}

private fun Float.safeFiniteDouble(fallback: Double, min: Float, max: Float): Double =
    if (isFinite()) coerceIn(min, max).toDouble() else fallback

private fun Double.safeFiniteFloat(fallback: Float, min: Float, max: Float): Float =
    if (isFinite()) toFloat().coerceIn(min, max) else fallback

internal fun encodeSingleProfile(p: LockScreenProfile): JSONObject = JSONObject().apply {
    put("id", p.id.ifBlank { UUID.randomUUID().toString() })
    put("title", p.title)
    put("presetId", p.presetId)
    put("customPhotoUri", p.customPhotoUri ?: "")
    put("depthMaskUri", p.depthMaskUri ?: "")
    put("depthShiftY", p.depthShiftY.safeFiniteDouble(0.0, -0.22f, 0.25f))
    put("fontStyle", p.fontStyle.id)
    put("numeralScript", p.numeralScript.id)
    put("renderMode", p.renderMode.id)
    put("dateHeaderStyle", p.dateHeaderStyle.id)
    put("showBatteryInDateRow", p.showBatteryInDateRow)
    put("showMusicWidget", p.showMusicWidget)
    put("showNotificationPill", p.showNotificationPill)
    put("useSquircleWidgets", p.useSquircleWidgets)
    put("colorArgb", p.colorArgb)
    put("secondaryColorArgb", p.secondaryColorArgb)
    put("useDoubleColor", p.useDoubleColor)
    put("isAdaptiveColor", p.isAdaptiveColor)
    put("fontWeightFraction", p.fontWeightFraction.safeFiniteDouble(0.48, 0f, 1f))
    put("glassOpacity", p.glassOpacity.safeFiniteDouble(0.36, 0.14f, 0.95f))
    put("clockStretchY", p.clockStretchY.safeFiniteDouble(2.05, 0.60f, 3.50f))
    put("clockOffsetXFraction", p.clockOffsetXFraction.safeFiniteDouble(0.0, -0.42f, 0.42f))
    put("clockOffsetYFraction", p.clockOffsetYFraction.safeFiniteDouble(0.0, -0.08f, 0.52f))
    put("widgetOffsetXFraction", p.widgetOffsetXFraction.safeFiniteDouble(0.0, -0.42f, 0.42f))
    put("widgetOffsetYFraction", p.widgetOffsetYFraction.safeFiniteDouble(0.0, -0.68f, 0.48f))
    put("useSplitWidgetGrid", p.useSplitWidgetGrid)
    put("clockTiltDegrees", p.clockTiltDegrees.safeFiniteDouble(0.0, -20f, 20f))
    put("depthEffectEnabled", p.depthEffectEnabled)
    put("backdropTone", p.backdropTone.id)
    put("focusMode", p.focusMode.id)
    put("leftShortcut", p.leftShortcut.id)
    put("rightShortcut", p.rightShortcut.id)
    put("showSecondsDotPulse", p.showSecondsDotPulse)
    put("spatialDarkBoost", p.spatialDarkBoost)
    put("glassAppearanceMode", p.glassAppearanceMode.id)
    put("glassClarity", p.glassClarity.safeFiniteDouble(0.34, 0f, 1f))
    put("clockLayoutMode", p.clockLayoutMode.id)
    put("widgetDockPosition", p.widgetDockPosition.id)
    put("spatialParallaxEnabled", p.spatialParallaxEnabled)
    put("wallpaperExtendBlur", p.wallpaperExtendBlur)
    val widgetsArr = JSONArray()
    p.activeWidgets.forEach { w -> widgetsArr.put(w.id) }
    put("activeWidgets", widgetsArr)
    val hostedArr = JSONArray()
    p.hostedAppWidgetIds.forEach { id -> hostedArr.put(id) }
    put("hostedAppWidgetIds", hostedArr)
}

internal fun decodeSingleProfile(obj: JSONObject): LockScreenProfile {
    val customUri = obj.optString("customPhotoUri").takeIf { it.isNotBlank() }
    val maskUri = obj.optString("depthMaskUri").takeIf { it.isNotBlank() }
    val widgets = buildList {
        val wArr = obj.optJSONArray("activeWidgets")
        if (wArr != null) {
            for (j in 0 until wArr.length()) {
                LockWidgetType.fromId(wArr.optString(j))?.let { add(it) }
            }
        }
    }
    val hostedIds = buildList {
        val hArr = obj.optJSONArray("hostedAppWidgetIds")
        if (hArr != null) {
            for (j in 0 until hArr.length()) {
                val id = hArr.optInt(j, -1)
                if (id >= 0) add(id)
            }
        }
    }
    return LockScreenProfile(
        id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
        title = obj.optString("title", "Liquid Silk"),
        presetId = obj.optString("presetId", "ios27_wave"),
        customPhotoUri = customUri,
        depthMaskUri = maskUri,
        depthShiftY = obj.optDouble("depthShiftY", 0.0).safeFiniteFloat(0f, -0.22f, 0.25f),
        fontStyle = ClockFontStyle.fromId(obj.optString("fontStyle")),
        numeralScript = NumeralScript.fromId(obj.optString("numeralScript")),
        renderMode = ClockRenderMode.fromId(obj.optString("renderMode")),
        dateHeaderStyle = DateHeaderStyle.fromId(obj.optString("dateHeaderStyle")),
        showBatteryInDateRow = obj.optBoolean("showBatteryInDateRow", true),
        showMusicWidget = obj.optBoolean("showMusicWidget", true),
        showNotificationPill = obj.optBoolean("showNotificationPill", true),
        useSquircleWidgets = obj.optBoolean("useSquircleWidgets", false),
        colorArgb = obj.optLong("colorArgb", 0xFFE8EDFF),
        secondaryColorArgb = obj.optLong("secondaryColorArgb", 0xFFBAC8A2),
        useDoubleColor = obj.optBoolean("useDoubleColor", false),
        isAdaptiveColor = obj.optBoolean("isAdaptiveColor", true),
        fontWeightFraction = obj.optDouble("fontWeightFraction", 0.48).safeFiniteFloat(0.48f, 0f, 1f),
        glassOpacity = obj.optDouble("glassOpacity", 0.36).safeFiniteFloat(0.36f, 0.14f, 0.95f),
        clockStretchY = obj.optDouble("clockStretchY", 2.05).safeFiniteFloat(2.05f, 0.60f, 3.50f),
        clockOffsetXFraction = obj.optDouble("clockOffsetXFraction", 0.0).safeFiniteFloat(0f, -0.42f, 0.42f),
        clockOffsetYFraction = obj.optDouble("clockOffsetYFraction", 0.0).safeFiniteFloat(0f, -0.08f, 0.52f),
        widgetOffsetXFraction = obj.optDouble("widgetOffsetXFraction", 0.0).safeFiniteFloat(0f, -0.42f, 0.42f),
        widgetOffsetYFraction = obj.optDouble("widgetOffsetYFraction", 0.0).safeFiniteFloat(0f, -0.68f, 0.48f),
        useSplitWidgetGrid = obj.optBoolean("useSplitWidgetGrid", false),
        clockTiltDegrees = obj.optDouble("clockTiltDegrees", 0.0).safeFiniteFloat(0f, -20f, 20f),
        depthEffectEnabled = obj.optBoolean("depthEffectEnabled", false),
        backdropTone = BackdropTone.fromId(obj.optString("backdropTone")),
        focusMode = FocusMode.fromId(obj.optString("focusMode")),
        leftShortcut = ShortcutAction.fromId(obj.optString("leftShortcut", "flashlight")),
        rightShortcut = ShortcutAction.fromId(obj.optString("rightShortcut", "camera")),
        activeWidgets = widgets,
        hostedAppWidgetIds = hostedIds,
        showSecondsDotPulse = obj.optBoolean("showSecondsDotPulse", false),
        spatialDarkBoost = obj.optBoolean("spatialDarkBoost", false),
        glassAppearanceMode = GlassAppearanceMode.fromId(obj.optString("glassAppearanceMode")),
        glassClarity = obj.optDouble("glassClarity", 0.34).safeFiniteFloat(0.34f, 0f, 1f),
        clockLayoutMode = ClockLayoutMode.fromId(obj.optString("clockLayoutMode")),
        widgetDockPosition = WidgetDockPosition.fromId(obj.optString("widgetDockPosition")),
        spatialParallaxEnabled = obj.optBoolean("spatialParallaxEnabled", true),
        wallpaperExtendBlur = obj.optBoolean("wallpaperExtendBlur", false)
    )
}

internal fun encodeProfilesJson(profiles: List<LockScreenProfile>): String {
    val array = JSONArray()
    profiles.forEach { p -> array.put(encodeSingleProfile(p)) }
    return array.toString()
}

/**
 * Decodes each profile individually so one malformed entry can NEVER wipe out the user's
 * remaining custom themes or tweaks. Returns null only when JSON is missing or completely empty.
 */
internal fun decodeProfilesSafely(json: String?): List<LockScreenProfile>? {
    if (json.isNullOrBlank()) return null
    return runCatching {
        val array = JSONArray(json)
        val result = buildList {
            for (i in 0 until array.length()) {
                runCatching { decodeSingleProfile(array.getJSONObject(i)) }
                    .getOrNull()
                    ?.let { add(it) }
            }
        }
        result.takeIf { it.isNotEmpty() }
    }.getOrNull()
}

class LockScreenRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val keyProfilesJson = stringPreferencesKey("profiles_json")
    private val keyActiveIndex = intPreferencesKey("active_profile_index")
    private val keyOverlayEnabled = booleanPreferencesKey("show_on_lock_screen")

    /**
     * Loads from the atomic rotating SharedPreferences backup first, falling back to DataStore
     * (so upgrades from earlier installs automatically migrate all custom themes into the backup).
     * Returns defaults ONLY on a genuinely fresh install with zero prior data in either store.
     */
    suspend fun loadInitial(): StoredLockState {
        val mirrorState = LockScreenMirror.readFullState(appContext)
        val dataStoreState = readFromDataStoreOrNull()

        val chosen = when {
            mirrorState != null -> mirrorState
            dataStoreState != null -> {
                // Migrate legacy DataStore state into the synchronous rotating backup right away!
                val upgraded = LockScreenMirror.migrateLegacySquircleDefaultOnce(
                    context = appContext,
                    state = dataStoreState
                )
                LockScreenMirror.writeFullStateSync(
                    appContext,
                    upgraded.profiles,
                    upgraded.activeIndex,
                    upgraded.showOnLockScreenEnabled
                )
                upgraded
            }
            else -> {
                val defaults = defaultProfiles()
                LockScreenMirror.markAllMigrationsComplete(appContext)
                StoredLockState(
                    profiles = defaults,
                    activeIndex = 1,
                    showOnLockScreenEnabled = LockScreenMirror.isOverlayEnabled(appContext)
                )
            }
        }
        return chosen
    }

    private suspend fun readFromDataStoreOrNull(): StoredLockState? = runCatching {
        val prefs = appContext.lockScreenDataStore.data.first()
        val json = prefs[keyProfilesJson]
        val parsed = decodeProfilesSafely(json) ?: return@runCatching null
        val savedIdx = (prefs[keyActiveIndex] ?: 1).coerceIn(0, parsed.lastIndex)
        val overlayEnabled = prefs[keyOverlayEnabled] ?: LockScreenMirror.isOverlayEnabled(appContext)
        StoredLockState(
            profiles = parsed,
            activeIndex = savedIdx,
            showOnLockScreenEnabled = overlayEnabled
        )
    }.getOrNull()

    /**
     * Saves immediately on the non-cancellable process scope to BOTH:
     * 1) Atomic rotating SharedPreferences backup (via synchronous commit())
     * 2) Preferences DataStore
     */
    fun saveAsync(profiles: List<LockScreenProfile>, activeIndex: Int, showOnLockScreen: Boolean) {
        if (profiles.isEmpty()) return
        val snapshot = profiles.toList()
        val safeIdx = activeIndex.coerceIn(0, snapshot.lastIndex)
        repositoryPersistScope.launch {
            LockScreenMirror.writeFullStateSync(appContext, snapshot, safeIdx, showOnLockScreen)
            saveToDataStore(snapshot, safeIdx, showOnLockScreen)
        }
    }

    suspend fun save(profiles: List<LockScreenProfile>, activeIndex: Int, showOnLockScreen: Boolean) {
        if (profiles.isEmpty()) return
        val snapshot = profiles.toList()
        val safeIdx = activeIndex.coerceIn(0, snapshot.lastIndex)
        LockScreenMirror.writeFullStateSync(appContext, snapshot, safeIdx, showOnLockScreen)
        saveToDataStore(snapshot, safeIdx, showOnLockScreen)
    }

    private suspend fun saveToDataStore(
        profiles: List<LockScreenProfile>,
        safeIdx: Int,
        showOnLockScreen: Boolean
    ) {
        repositorySaveMutex.withLock {
            val encoded = runCatching { encodeProfilesJson(profiles) }.getOrNull() ?: return@withLock
            runCatching {
                appContext.lockScreenDataStore.edit { prefs ->
                    prefs[keyProfilesJson] = encoded
                    prefs[keyActiveIndex] = safeIdx
                    prefs[keyOverlayEnabled] = showOnLockScreen
                }
            }
        }
    }
}
