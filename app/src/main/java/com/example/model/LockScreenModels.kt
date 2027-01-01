package com.example.model

import android.app.NotificationManager
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.SwatchAdaptive
import com.example.ui.theme.SwatchAmberBronze
import com.example.ui.theme.SwatchChampagne
import com.example.ui.theme.SwatchMintGlass
import com.example.ui.theme.SwatchOrchid
import com.example.ui.theme.SwatchPeriwinkle
import com.example.ui.theme.SwatchPureWhite
import com.example.ui.theme.SwatchRosePearl
import com.example.ui.theme.SwatchSkyFrost
import com.example.ui.theme.SwatchSoftLilac
import java.util.UUID

enum class AppScreen {
    LIVE_LOCK,
    COLLECTIONS,
    CUSTOMIZE,
    CREATE_THEME
}

enum class ActiveSheet {
    NONE,
    FONT_AND_COLOR,
    ADD_WIDGETS,
    SHORTCUT_LEFT,
    SHORTCUT_RIGHT,
    FOCUS_MODE,
    ADD_COLLECTION,
    RAINBOW_COLOR,
    LOCK_SETUP,
    NOTIFICATIONS,
    WALLPAPER_AND_DEPTH
}

enum class ClockFontStyle(val id: String, val label: String, @param:DrawableRes val unused: Int = 0) {
    TALL_CONDENSED("tall_condensed", "Tall"),
    ROUNDED("rounded", "Round"),
    GEOMETRIC("geometric", "Modern"),
    SERIF("serif", "Serif"),
    DISPLAY("display", "Sculpt"),
    CLEAN_SANS("clean_sans", "Clean");

    companion object {
        fun fromId(id: String): ClockFontStyle = entries.firstOrNull { it.id == id } ?: TALL_CONDENSED
    }
}

enum class NumeralScript(val id: String, val label: String, val sample: String, val digits: String) {
    LATIN("latin", "Arabic (123)", "12", "0123456789"),
    BENGALI("bengali", "বাংলা", "১২", "০১২৩৪৫৬৭৮৯"),
    DEVANAGARI("devanagari", "देवनागरी", "१२", "०१२३४५६७८९"),
    ARABIC_INDIC("arabic_indic", "العربية", "١٢", "٠١٢٣٤٥٦٧٨٩"),
    THAI("thai", "ไทย", "๑๒", "๐๑๒๓๔๕๖๗๘๙"),
    GUJARATI("gujarati", "ગુજરાતી", "૧૨", "૦૧૨૩৪৫૬૭૮૯");

    companion object {
        fun fromId(id: String): NumeralScript = entries.firstOrNull { it.id == id } ?: LATIN
    }
}

enum class ClockRenderMode(val id: String) {
    GLASS("glass"),
    SOLID("solid");

    companion object {
        fun fromId(id: String): ClockRenderMode = entries.firstOrNull { it.id == id } ?: GLASS
    }
}

enum class DateHeaderStyle(val id: String, val label: String, val pattern: String) {
    MONTH_DAY_WEEK("month_day_week", "Oct 15 Thu", "MMM d  EEE"),
    DAY_MONTH_WEEK("day_month_week", "15 Oct Thu", "d MMM  EEE"),
    WEEK_MONTH_DAY("week_month_day", "Thu, Oct 15", "EEE, MMM d"),
    COMPACT("compact", "Oct 15", "MMM d");

    companion object {
        fun fromId(id: String): DateHeaderStyle = entries.firstOrNull { it.id == id } ?: MONTH_DAY_WEEK
    }
}

enum class BackdropTone(val id: String, val label: String) {
    NATURAL("natural", "Natural"),
    WARM_BRONZE("warm_bronze", "Bronze"),
    DEEP_PLUM("deep_plum", "Plum"),
    COOL_SLATE("cool_slate", "Slate");

    fun next(): BackdropTone {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }

    companion object {
        fun fromId(id: String): BackdropTone = entries.firstOrNull { it.id == id } ?: NATURAL
    }
}

enum class GlassAppearanceMode(val id: String, val label: String) {
    CLEAR("clear", "Clear"),
    TINTED("tinted", "Tinted"),
    SUPER_LIGHT("super_light", "Light"),
    SUPER_DARK("super_dark", "Dark");

    companion object {
        fun fromId(id: String): GlassAppearanceMode = entries.firstOrNull { it.id == id } ?: CLEAR
    }
}

enum class ClockLayoutMode(val id: String, val label: String) {
    HERO("hero", "Classic"),
    FLUX_WIDE("flux_wide", "Tall"),
    FLUX_STACKED("flux_stacked", "Stacked"),
    SPLIT_LEFT("split_left", "Split"),
    COMPACT("compact", "Compact");

    val isColonless: Boolean get() = this == FLUX_WIDE || this == FLUX_STACKED || this == SPLIT_LEFT
    val isStacked: Boolean get() = this == FLUX_STACKED || this == SPLIT_LEFT
    val isLeftSplit: Boolean get() = this == SPLIT_LEFT
    val isFullClock: Boolean get() = this != COMPACT

    companion object {
        fun fromId(id: String): ClockLayoutMode = entries.firstOrNull { it.id == id } ?: HERO
    }
}

enum class WidgetDockPosition(val id: String, val label: String) {
    BOTTOM("bottom", "Bottom"),
    TOP("top", "Top");

    companion object {
        fun fromId(id: String): WidgetDockPosition = entries.firstOrNull { it.id == id } ?: BOTTOM
    }
}

enum class FocusMode(
    val id: String,
    val label: String,
    val tintHex: Long,
    val interruptionFilter: Int
) {
    NONE("none", "Focus", 0xFFF4DCE2, NotificationManager.INTERRUPTION_FILTER_ALL),
    PRIORITY("priority", "Priority Only", 0xFFB5B8EA, NotificationManager.INTERRUPTION_FILTER_PRIORITY),
    ALARMS_ONLY("alarms", "Alarms Only", 0xFFAAD2F0, NotificationManager.INTERRUPTION_FILTER_ALARMS),
    DO_NOT_DISTURB("dnd", "Do Not Disturb", 0xFFCD8AE2, NotificationManager.INTERRUPTION_FILTER_NONE);

    companion object {
        fun fromId(id: String): FocusMode = when (id) {
            "none", "" -> NONE
            "priority", "personal", "work", "fitness" -> PRIORITY
            "alarms", "sleep" -> ALARMS_ONLY
            "dnd" -> DO_NOT_DISTURB
            else -> entries.firstOrNull { it.id == id } ?: NONE
        }

        fun fromInterruptionFilter(filter: Int): FocusMode = when (filter) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY -> PRIORITY
            NotificationManager.INTERRUPTION_FILTER_ALARMS -> ALARMS_ONLY
            NotificationManager.INTERRUPTION_FILTER_NONE -> DO_NOT_DISTURB
            else -> NONE
        }
    }
}

enum class ShortcutAction(val id: String, val label: String) {
    FLASHLIGHT("flashlight", "Flashlight"),
    CAMERA("camera", "Camera"),
    ALARM("alarm", "Alarms"),
    CALCULATOR("calculator", "Calculator"),
    TIMER("timer", "Timer"),
    PHONE("phone", "Phone"),
    SETTINGS("settings", "Settings"),
    NONE("none", "None");

    companion object {
        fun fromId(id: String): ShortcutAction = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class LockWidgetType(val id: String, val title: String, val category: String, val isWide: Boolean = false) {
    BATTERY("battery", "Battery", "Batteries", isWide = false),
    CALENDAR("calendar", "Calendar", "Calendar", isWide = false),
    NEXT_ALARM("next_alarm", "Alarm", "Clock", isWide = true),
    NETWORK("network", "Network", "System", isWide = false),
    AUDIO("audio", "Sound", "System", isWide = false),
    STORAGE("storage", "Device", "System", isWide = false),
    QUICK_CAMERA("quick_camera", "Camera", "Actions", isWide = false),
    CALCULATOR("calculator", "Calc", "Actions", isWide = false),
    QUICK_CLOCK("quick_clock", "Clock", "Clock", isWide = false);

    companion object {
        fun fromId(id: String): LockWidgetType? = entries.firstOrNull { it.id == id }
    }
}

enum class ThemeFamily(val id: String, val label: String) {
    IOS27("ios27", "iOS 27"),
    COLOROS("coloros", "ColorOS 17"),
    DEPTH_SCENES("depth_scenes", "Depth Scenes")
}

enum class PresetWallpaper(
    val id: String,
    val title: String,
    @param:DrawableRes val drawableRes: Int,
    val supportsDepthCurve: Boolean = false,
    val autoDepth: Boolean = false,
    val accentHex: Long = 0xFFC5A88F,
    val defaultClockArgb: Long = 0xFFFFFFFF,
    val darkHeaderInk: Boolean = false,
    val family: ThemeFamily = ThemeFamily.IOS27,
    val defaultSquircleWidgets: Boolean = false
) {
    // iOS 27 Flagship & Liquid Silk Waves
    IOS27_ORBS(
        id = "preset_orbs",
        title = "Solar Eclipse",
        drawableRes = R.drawable.img_preset_orbs,
        autoDepth = true,
        accentHex = 0xFF9F7BFF,
        defaultClockArgb = 0xFFF4ECFF,
        family = ThemeFamily.IOS27,
        defaultSquircleWidgets = false
    ),
    TITANIUM_WAVE(
        id = "wave_titanium",
        title = "Titanium",
        drawableRes = R.drawable.img_wave_titanium,
        supportsDepthCurve = true,
        accentHex = 0xFFC5A88F,
        defaultClockArgb = 0xFFF7E5D4,
        family = ThemeFamily.IOS27,
        defaultSquircleWidgets = false
    ),
    OCEAN_WAVE(
        id = "wave_ocean",
        title = "Deep Ocean",
        drawableRes = R.drawable.img_wave_ocean,
        supportsDepthCurve = true,
        accentHex = 0xFF5FA3DC,
        defaultClockArgb = 0xFFD9EEFF,
        family = ThemeFamily.IOS27,
        defaultSquircleWidgets = false
    ),
    ICE_WAVE(
        id = "wave_ice",
        title = "Glacier Blue",
        drawableRes = R.drawable.img_wave_ice,
        autoDepth = true,
        accentHex = 0xFF8FB4DE,
        defaultClockArgb = 0xFFFFFFFF,
        family = ThemeFamily.IOS27,
        defaultSquircleWidgets = false
    ),
    SAGE_WAVE(
        id = "wave_sage",
        title = "Sage Silk",
        drawableRes = R.drawable.img_wave_sage,
        supportsDepthCurve = true,
        accentHex = 0xFF8FB07C,
        defaultClockArgb = 0xFFEFF8E9,
        family = ThemeFamily.IOS27,
        defaultSquircleWidgets = false
    ),

    // ColorOS 17 Light Field & Glass Tile Waves
    GOLD_WAVE(
        id = "wave_gold",
        title = "Liquid Gold",
        drawableRes = R.drawable.img_wave_gold,
        supportsDepthCurve = true,
        accentHex = 0xFFE5B35C,
        defaultClockArgb = 0xFFFFEFC2,
        family = ThemeFamily.COLOROS,
        defaultSquircleWidgets = true
    ),
    CRIMSON_WAVE(
        id = "wave_crimson",
        title = "Crimson Silk",
        drawableRes = R.drawable.img_wave_crimson,
        supportsDepthCurve = true,
        accentHex = 0xFFE05C7D,
        defaultClockArgb = 0xFFFFDDE6,
        family = ThemeFamily.COLOROS,
        defaultSquircleWidgets = true
    ),
    PEARL_WAVE(
        id = "wave_pearl",
        title = "Pearl Silver",
        drawableRes = R.drawable.img_wave_pearl,
        autoDepth = true,
        accentHex = 0xFFCFCBD2,
        defaultClockArgb = 0xFF4F4A54,
        darkHeaderInk = true,
        family = ThemeFamily.COLOROS,
        defaultSquircleWidgets = true
    ),

    // Depth & Scenic Collection (automatic on-device foreground depth masking)
    DEPTH_PEAKS(
        id = "preset_peaks",
        title = "Alpine Mist",
        drawableRes = R.drawable.img_preset_peaks,
        autoDepth = true,
        accentHex = 0xFF7CA4C7,
        defaultClockArgb = 0xFF21374D,
        darkHeaderInk = true,
        family = ThemeFamily.DEPTH_SCENES,
        defaultSquircleWidgets = false
    ),
    DEPTH_LAKE(
        id = "preset_lake",
        title = "Emerald Lake",
        drawableRes = R.drawable.img_preset_lake,
        autoDepth = true,
        accentHex = 0xFF429AD1,
        defaultClockArgb = 0xFFFFFFFF,
        family = ThemeFamily.DEPTH_SCENES,
        defaultSquircleWidgets = false
    ),
    DEPTH_MILKYWAY(
        id = "preset_milkyway",
        title = "Milky Way",
        drawableRes = R.drawable.img_preset_milkyway,
        autoDepth = true,
        accentHex = 0xFF6B8DD6,
        defaultClockArgb = 0xFFEAF0FF,
        family = ThemeFamily.DEPTH_SCENES,
        defaultSquircleWidgets = false
    ),
    DEPTH_CANOPY(
        id = "preset_canopy",
        title = "Sky Canopy",
        drawableRes = R.drawable.img_preset_canopy,
        autoDepth = true,
        accentHex = 0xFF48A5E8,
        defaultClockArgb = 0xFFFFFFFF,
        family = ThemeFamily.DEPTH_SCENES,
        defaultSquircleWidgets = false
    ),
    DEPTH_BRIDGE(
        id = "preset_bridge",
        title = "Forest Bridge",
        drawableRes = R.drawable.img_preset_bridge,
        autoDepth = true,
        accentHex = 0xFF4E7364,
        defaultClockArgb = 0xFFEBF5EF,
        family = ThemeFamily.DEPTH_SCENES,
        defaultSquircleWidgets = false
    ),
    DEPTH_GT3(
        id = "preset_gt3",
        title = "Track RS",
        drawableRes = R.drawable.img_preset_gt3,
        autoDepth = true,
        accentHex = 0xFFB0B6BC,
        defaultClockArgb = 0xFF20242A,
        darkHeaderInk = true,
        family = ThemeFamily.DEPTH_SCENES,
        defaultSquircleWidgets = false
    ),
    DEPTH_HERO(
        id = "preset_hero",
        title = "Crimson Hero",
        drawableRes = R.drawable.img_preset_hero,
        autoDepth = true,
        accentHex = 0xFFD93F3B,
        defaultClockArgb = 0xFFFFEFEA,
        family = ThemeFamily.DEPTH_SCENES,
        defaultSquircleWidgets = false
    );

    companion object {
        fun fromId(id: String): PresetWallpaper = when (id) {
            "preset_orbs" -> IOS27_ORBS
            "wave_titanium", "ios27_wave", "ios27_silk", "coloros_desert" -> TITANIUM_WAVE
            "wave_ocean", "ios27_sky", "coloros_aurora" -> OCEAN_WAVE
            "wave_ice", "silver_blue" -> ICE_WAVE
            "wave_sage" -> SAGE_WAVE
            "wave_gold", "coloros_amber", "obsidian_gold" -> GOLD_WAVE
            "wave_crimson", "ios27_dusk", "rose_gold" -> CRIMSON_WAVE
            "wave_pearl" -> PEARL_WAVE
            "preset_peaks" -> DEPTH_PEAKS
            "preset_lake" -> DEPTH_LAKE
            "preset_milkyway" -> DEPTH_MILKYWAY
            "preset_canopy" -> DEPTH_CANOPY
            "preset_bridge" -> DEPTH_BRIDGE
            "preset_gt3" -> DEPTH_GT3
            "preset_hero" -> DEPTH_HERO
            else -> entries.firstOrNull { it.id == id } ?: IOS27_ORBS
        }
    }
}

@Immutable
data class ClockSwatch(val name: String, val color: Color, val isAdaptive: Boolean = false)

val PresetClockSwatches = listOf(
    ClockSwatch("Adaptive", SwatchAdaptive, isAdaptive = true),
    ClockSwatch("White", SwatchPureWhite),
    ClockSwatch("Cyan Frost", Color(0xFF72E2F5)),
    ClockSwatch("Sky Frost", Color(0xFF8FB8FF)),
    ClockSwatch("Periwinkle", SwatchPeriwinkle),
    ClockSwatch("Orchid", SwatchOrchid),
    ClockSwatch("Soft Lilac", SwatchSoftLilac),
    ClockSwatch("Rose Pearl", SwatchRosePearl),
    ClockSwatch("Champagne", SwatchChampagne),
    ClockSwatch("Mint Glass", SwatchMintGlass),
    ClockSwatch("Bronze", SwatchAmberBronze)
)

@Immutable
data class LockScreenProfile(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Solar Eclipse",
    val presetId: String = PresetWallpaper.IOS27_ORBS.id,
    val customPhotoUri: String? = null,
    val depthMaskUri: String? = null,
    val depthShiftY: Float = 0.0f,
    val fontStyle: ClockFontStyle = ClockFontStyle.TALL_CONDENSED,
    val numeralScript: NumeralScript = NumeralScript.LATIN,
    val renderMode: ClockRenderMode = ClockRenderMode.GLASS,
    val dateHeaderStyle: DateHeaderStyle = DateHeaderStyle.MONTH_DAY_WEEK,
    val showBatteryInDateRow: Boolean = true,
    val showMusicWidget: Boolean = true,
    val showNotificationPill: Boolean = true,
    val useSquircleWidgets: Boolean = false,
    val colorArgb: Long = 0xFFE8EDFF,
    val secondaryColorArgb: Long = 0xFFBAC8A2,
    val useDoubleColor: Boolean = false,
    val isAdaptiveColor: Boolean = true,
    val fontWeightFraction: Float = 0.34f,
    val glassOpacity: Float = 0.42f,
    val clockStretchY: Float = 2.28f,
    val clockOffsetXFraction: Float = 0.0f,
    val clockOffsetYFraction: Float = 0.0f,
    val widgetOffsetXFraction: Float = 0.0f,
    val widgetOffsetYFraction: Float = 0.0f,
    val useSplitWidgetGrid: Boolean = false,
    val clockTiltDegrees: Float = 0.0f,
    val depthEffectEnabled: Boolean = false,
    val backdropTone: BackdropTone = BackdropTone.NATURAL,
    val focusMode: FocusMode = FocusMode.NONE,
    val leftShortcut: ShortcutAction = ShortcutAction.FLASHLIGHT,
    val rightShortcut: ShortcutAction = ShortcutAction.CAMERA,
    val activeWidgets: List<LockWidgetType> = emptyList(),
    val hostedAppWidgetIds: List<Int> = emptyList(),
    val showSecondsDotPulse: Boolean = false,
    val spatialDarkBoost: Boolean = false,
    val glassAppearanceMode: GlassAppearanceMode = GlassAppearanceMode.CLEAR,
    val glassClarity: Float = 0.34f,
    val clockLayoutMode: ClockLayoutMode = ClockLayoutMode.HERO,
    val widgetDockPosition: WidgetDockPosition = WidgetDockPosition.BOTTOM,
    val spatialParallaxEnabled: Boolean = true,
    val wallpaperExtendBlur: Boolean = false
) {
    val preset: PresetWallpaper
        get() = PresetWallpaper.fromId(presetId)

    val clockColor: Color
        get() = Color(
            alpha = ((colorArgb shr 24) and 0xFF).toInt(),
            red = ((colorArgb shr 16) and 0xFF).toInt(),
            green = ((colorArgb shr 8) and 0xFF).toInt(),
            blue = (colorArgb and 0xFF).toInt()
        )

    val secondaryClockColor: Color
        get() = Color(
            alpha = ((secondaryColorArgb shr 24) and 0xFF).toInt(),
            red = ((secondaryColorArgb shr 16) and 0xFF).toInt(),
            green = ((secondaryColorArgb shr 8) and 0xFF).toInt(),
            blue = (secondaryColorArgb and 0xFF).toInt()
        )
}

enum class ChargingTier {
    NONE,
    STANDARD,
    USB,
    WIRELESS,
    FAST,
    SUPER_FAST,
    FULL
}

@Immutable
data class LiveDeviceTelemetry(
    val formattedTime: String = "10:39",
    val hour24: Int = 10,
    val minute: Int = 39,
    val dateLabel: String = "Oct 15  Thu",
    val fullDateShort: String = "Oct 15",
    val dayOfMonth: String = "15",
    val weekdayShort: String = "Thu",
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val isFullCharge: Boolean = false,
    val pluggedSource: Int = 0,
    val chargingWatts: Float? = null,
    val isChargingWattsMaxRated: Boolean = false,
    val chargingTier: ChargingTier = ChargingTier.NONE,
    val subPercentDecimal: Int? = null,
    val batteryTempCelsius: Float? = null,
    val isThermalThrottled: Boolean = false,
    val isPowerSaveMode: Boolean = false,
    val networkLabel: String = "Offline",
    val isConnected: Boolean = false,
    val isWifi: Boolean = false,
    val nextAlarmLabel: String? = null,
    val ringerModeLabel: String = "Sound",
    val volumePercent: Int = 50,
    val freeStorageGb: Long = 0,
    val totalStorageGb: Long = 0,
    val isTorchOn: Boolean = false,
    val hasTorchHardware: Boolean = false
)

@Immutable
data class LockScreenUiState(
    val screen: AppScreen = AppScreen.LIVE_LOCK,
    val activeSheet: ActiveSheet = ActiveSheet.NONE,
    val profiles: List<LockScreenProfile> = emptyList(),
    val activeProfileIndex: Int = 0,
    val draftProfile: LockScreenProfile? = null,
    val telemetry: LiveDeviceTelemetry = LiveDeviceTelemetry(),
    val isClockSelected: Boolean = false,
    val snackbarMessage: String? = null,
    val isApplyingWallpaper: Boolean = false,
    val showOnLockScreenEnabled: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val hasDndAccess: Boolean = false,
    val systemFocusMode: FocusMode = FocusMode.NONE,
    val hasAccessibilityScreenOff: Boolean = false,
    val isLauncherHidden: Boolean = false,
    val isGeneratingDepth: Boolean = false,
    val isLoaded: Boolean = false,
    val isCreatingNewProfile: Boolean = false,
    val showChargingOverlay: Boolean = false,
    val chargingBurstKey: Int = 0
) {
    val activeProfile: LockScreenProfile
        get() = profiles.getOrElse(activeProfileIndex) { defaultProfiles().first() }

    val displayedProfile: LockScreenProfile
        get() = if ((screen == AppScreen.CUSTOMIZE || screen == AppScreen.CREATE_THEME) && draftProfile != null) {
            draftProfile
        } else {
            activeProfile
        }
}

fun defaultProfiles(): List<LockScreenProfile> = listOf(
    LockScreenProfile(
        id = "wave_titanium",
        title = "Titanium",
        presetId = PresetWallpaper.TITANIUM_WAVE.id,
        fontStyle = ClockFontStyle.TALL_CONDENSED,
        colorArgb = 0xFFF7E5D4,
        isAdaptiveColor = true,
        fontWeightFraction = 0.34f,
        glassOpacity = 0.42f,
        clockStretchY = 2.28f,
        depthEffectEnabled = false,
        useSquircleWidgets = false,
        backdropTone = BackdropTone.NATURAL,
        glassAppearanceMode = GlassAppearanceMode.CLEAR
    ),
    LockScreenProfile(
        id = "preset_orbs",
        title = "Solar Eclipse",
        presetId = PresetWallpaper.IOS27_ORBS.id,
        fontStyle = ClockFontStyle.TALL_CONDENSED,
        colorArgb = 0xFFF4ECFF,
        isAdaptiveColor = true,
        fontWeightFraction = 0.34f,
        glassOpacity = 0.42f,
        clockStretchY = 2.28f,
        depthEffectEnabled = false,
        useSquircleWidgets = false,
        backdropTone = BackdropTone.NATURAL,
        glassAppearanceMode = GlassAppearanceMode.CLEAR
    ),
    LockScreenProfile(
        id = "wave_ocean",
        title = "Deep Ocean",
        presetId = PresetWallpaper.OCEAN_WAVE.id,
        fontStyle = ClockFontStyle.TALL_CONDENSED,
        colorArgb = 0xFFD9EEFF,
        isAdaptiveColor = true,
        fontWeightFraction = 0.34f,
        glassOpacity = 0.42f,
        clockStretchY = 2.28f,
        depthEffectEnabled = false,
        useSquircleWidgets = false,
        backdropTone = BackdropTone.NATURAL,
        glassAppearanceMode = GlassAppearanceMode.CLEAR
    ),
    LockScreenProfile(
        id = "wave_sage",
        title = "Sage Silk",
        presetId = PresetWallpaper.SAGE_WAVE.id,
        fontStyle = ClockFontStyle.TALL_CONDENSED,
        colorArgb = 0xFFEFF8E9,
        isAdaptiveColor = true,
        fontWeightFraction = 0.34f,
        glassOpacity = 0.42f,
        clockStretchY = 2.28f,
        depthEffectEnabled = false,
        useSquircleWidgets = false,
        backdropTone = BackdropTone.NATURAL,
        glassAppearanceMode = GlassAppearanceMode.CLEAR
    ),
    LockScreenProfile(
        id = "preset_peaks",
        title = "Alpine Mist",
        presetId = PresetWallpaper.DEPTH_PEAKS.id,
        fontStyle = ClockFontStyle.TALL_CONDENSED,
        colorArgb = 0xFF21374D,
        isAdaptiveColor = false,
        fontWeightFraction = 0.34f,
        glassOpacity = 0.44f,
        clockStretchY = 2.28f,
        depthEffectEnabled = false,
        useSquircleWidgets = false,
        backdropTone = BackdropTone.NATURAL,
        glassAppearanceMode = GlassAppearanceMode.SUPER_LIGHT
    ),
    LockScreenProfile(
        id = "preset_milkyway",
        title = "Milky Way",
        presetId = PresetWallpaper.DEPTH_MILKYWAY.id,
        fontStyle = ClockFontStyle.TALL_CONDENSED,
        colorArgb = 0xFFEAF0FF,
        isAdaptiveColor = true,
        fontWeightFraction = 0.34f,
        glassOpacity = 0.42f,
        clockStretchY = 2.28f,
        depthEffectEnabled = false,
        useSquircleWidgets = false,
        backdropTone = BackdropTone.NATURAL,
        glassAppearanceMode = GlassAppearanceMode.SUPER_DARK
    ),
    LockScreenProfile(
        id = "wave_gold",
        title = "Liquid Gold",
        presetId = PresetWallpaper.GOLD_WAVE.id,
        fontStyle = ClockFontStyle.TALL_CONDENSED,
        colorArgb = 0xFFFFEFC2,
        isAdaptiveColor = false,
        fontWeightFraction = 0.34f,
        glassOpacity = 0.42f,
        clockStretchY = 2.28f,
        depthEffectEnabled = false,
        useSquircleWidgets = true,
        backdropTone = BackdropTone.NATURAL,
        glassAppearanceMode = GlassAppearanceMode.TINTED
    ),
    LockScreenProfile(
        id = "wave_crimson",
        title = "Crimson Silk",
        presetId = PresetWallpaper.CRIMSON_WAVE.id,
        fontStyle = ClockFontStyle.TALL_CONDENSED,
        colorArgb = 0xFFFFDDE6,
        isAdaptiveColor = false,
        fontWeightFraction = 0.34f,
        glassOpacity = 0.42f,
        clockStretchY = 2.28f,
        depthEffectEnabled = false,
        useSquircleWidgets = true,
        backdropTone = BackdropTone.NATURAL,
        glassAppearanceMode = GlassAppearanceMode.TINTED
    ),
    LockScreenProfile(
        id = "wave_pearl",
        title = "Pearl Silver",
        presetId = PresetWallpaper.PEARL_WAVE.id,
        fontStyle = ClockFontStyle.TALL_CONDENSED,
        colorArgb = 0xFF4F4A54,
        isAdaptiveColor = false,
        fontWeightFraction = 0.34f,
        glassOpacity = 0.44f,
        clockStretchY = 2.28f,
        depthEffectEnabled = false,
        useSquircleWidgets = true,
        backdropTone = BackdropTone.NATURAL,
        glassAppearanceMode = GlassAppearanceMode.SUPER_LIGHT
    )
)
