package com.example.system

import android.app.AlarmManager
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.example.model.LiveDeviceTelemetry
import com.example.model.LockScreenProfile
import com.example.model.NumeralScript
import com.example.model.ShortcutAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun formatNumeralString(raw: String, script: NumeralScript): String {
    if (script == NumeralScript.LATIN) return raw
    val targetDigits = script.digits
    return buildString(raw.length) {
        for (ch in raw) {
            if (ch in '0'..'9') {
                append(targetDigits[ch - '0'])
            } else {
                append(ch)
            }
        }
    }
}

fun formatDateForStyle(date: Date, style: com.example.model.DateHeaderStyle): String =
    SimpleDateFormat(style.pattern, Locale.getDefault()).format(date)

fun formatTimeParts(
    date: Date,
    is24Hour: Boolean = false,
    dateStyle: com.example.model.DateHeaderStyle = com.example.model.DateHeaderStyle.MONTH_DAY_WEEK
): Pair<String, String> {
    val timePattern = if (is24Hour) "HH:mm" else "h:mm"
    val timeStr = SimpleDateFormat(timePattern, Locale.getDefault()).format(date)
    val dateStr = formatDateForStyle(date, dateStyle)
    return timeStr to dateStr
}

fun Context.readFastClockTelemetrySnapshot(
    dateStyle: com.example.model.DateHeaderStyle = com.example.model.DateHeaderStyle.MONTH_DAY_WEEK
): LiveDeviceTelemetry {
    val now = Calendar.getInstance()
    val dateObj = now.time
    val is24 = android.text.format.DateFormat.is24HourFormat(this)
    val (timeStr, dateLabel) = formatTimeParts(dateObj, is24, dateStyle)
    return LiveDeviceTelemetry(
        formattedTime = timeStr,
        hour24 = now.get(Calendar.HOUR_OF_DAY),
        minute = now.get(Calendar.MINUTE),
        dateLabel = dateLabel,
        fullDateShort = SimpleDateFormat("MMM d", Locale.getDefault()).format(dateObj),
        dayOfMonth = SimpleDateFormat("d", Locale.getDefault()).format(dateObj),
        weekdayShort = SimpleDateFormat("EEE", Locale.getDefault()).format(dateObj)
    )
}

fun Context.readDeviceTelemetrySnapshot(
    isTorchOn: Boolean,
    hasTorch: Boolean,
    dateStyle: com.example.model.DateHeaderStyle = com.example.model.DateHeaderStyle.MONTH_DAY_WEEK,
    includeStorage: Boolean = true,
    fallbackFreeStorageGb: Long = 0L,
    fallbackTotalStorageGb: Long = 0L
): LiveDeviceTelemetry {
    val now = Calendar.getInstance()
    val dateObj = now.time
    val is24 = android.text.format.DateFormat.is24HourFormat(this)
    val (timeStr, dateLabel) = formatTimeParts(dateObj, is24, dateStyle)
    val fullDateShort = SimpleDateFormat("MMM d", Locale.getDefault()).format(dateObj)
    val dayOfMonth = SimpleDateFormat("d", Locale.getDefault()).format(dateObj)
    val weekdayShort = SimpleDateFormat("EEE", Locale.getDefault()).format(dateObj)

    // Battery
    val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

    // Network
    val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val activeNet = cm?.activeNetwork
    val caps = cm?.getNetworkCapabilities(activeNet)
    val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    val isCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
    val networkLabel = when {
        isWifi -> "Wi-Fi"
        isCellular -> "Cellular"
        hasInternet -> "Online"
        else -> "Offline"
    }

    // Next alarm
    val alarmManager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager
    val nextAlarm = runCatching { alarmManager?.nextAlarmClock?.triggerTime }.getOrNull()
    val nextAlarmLabel = nextAlarm?.let {
        val pattern = if (is24) "EEE HH:mm" else "EEE h:mm a"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(it))
    }

    // Audio / Ringer
    val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val ringerLabel = when (audioManager?.ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> "Silent"
        AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
        else -> "Sound"
    }
    val curVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
    val maxVol = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 1).coerceAtLeast(1)
    val volPct = ((curVol * 100f) / maxVol).toInt().coerceIn(0, 100)

    // Storage (only query StatFs on full refreshes to avoid unnecessary disk syscalls)
    val freeGb: Long
    val totalGb: Long
    if (includeStorage || fallbackTotalStorageGb <= 0L) {
        val statFs = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        freeGb = statFs?.let { it.availableBytes / (1024L * 1024L * 1024L) } ?: fallbackFreeStorageGb
        totalGb = statFs?.let { it.totalBytes / (1024L * 1024L * 1024L) } ?: fallbackTotalStorageGb
    } else {
        freeGb = fallbackFreeStorageGb
        totalGb = fallbackTotalStorageGb
    }

    return LiveDeviceTelemetry(
        formattedTime = timeStr,
        hour24 = now.get(Calendar.HOUR_OF_DAY),
        minute = now.get(Calendar.MINUTE),
        dateLabel = dateLabel,
        fullDateShort = fullDateShort,
        dayOfMonth = dayOfMonth,
        weekdayShort = weekdayShort,
        batteryPercent = batteryPct,
        isCharging = isCharging,
        networkLabel = networkLabel,
        isConnected = isWifi || isCellular || hasInternet,
        isWifi = isWifi,
        nextAlarmLabel = nextAlarmLabel,
        ringerModeLabel = ringerLabel,
        volumePercent = volPct,
        freeStorageGb = freeGb,
        totalStorageGb = totalGb,
        isTorchOn = isTorchOn,
        hasTorchHardware = hasTorch
    )
}

class TorchController(context: Context) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val torchCameraId: String? = runCatching {
        cameraManager?.cameraIdList?.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()

    val hasTorch: Boolean get() = torchCameraId != null

    fun observeTorchState(): Flow<Boolean> = callbackFlow {
        val manager = cameraManager
        val id = torchCameraId
        if (manager == null || id == null) {
            trySend(false)
            awaitClose { }
            return@callbackFlow
        }
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == id) trySend(enabled)
            }

            override fun onTorchModeUnavailable(cameraId: String) {
                if (cameraId == id) trySend(false)
            }
        }
        try {
            manager.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
        } catch (_: Throwable) {
            trySend(false)
        }
        awaitClose {
            runCatching { manager.unregisterTorchCallback(callback) }
        }
    }

    fun setTorchEnabled(enabled: Boolean): Boolean {
        val manager = cameraManager ?: return false
        val id = torchCameraId ?: return false
        return runCatching {
            manager.setTorchMode(id, enabled)
            true
        }.getOrDefault(false)
    }
}

fun Context.observeSystemTelemetryChanges(): Flow<Boolean> = callbackFlow {
    // Emit true = full refresh, false = lightweight tick/battery update (saves CPU & battery)
    trySend(true)
    val receiver = object : BroadcastReceiver() {
        private var lastBatteryPct = -1
        private var lastCharging: Boolean? = null

        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_BATTERY_CHANGED) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else -1
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                if (pct == lastBatteryPct && charging == lastCharging) return
                lastBatteryPct = pct
                lastCharging = charging
                trySend(false)
                return
            }
            val fullRefresh = action == Intent.ACTION_SCREEN_ON ||
                action == Intent.ACTION_TIME_CHANGED ||
                action == Intent.ACTION_TIMEZONE_CHANGED ||
                action == AudioManager.RINGER_MODE_CHANGED_ACTION ||
                action == AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED
            trySend(fullRefresh)
        }
    }
    val filter = IntentFilter().apply {
        addAction(Intent.ACTION_TIME_TICK)
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_BATTERY_CHANGED)
        addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
    } else {
        registerReceiver(receiver, filter)
    }

    val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val netCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            trySend(true)
        }

        override fun onLost(network: Network) {
            trySend(true)
        }
    }
    runCatching { cm?.registerDefaultNetworkCallback(netCallback) }

    awaitClose {
        runCatching { unregisterReceiver(receiver) }
        runCatching { cm?.unregisterNetworkCallback(netCallback) }
    }
}

fun Context.launchRealShortcut(action: ShortcutAction, toggleFlashlight: () -> Boolean): Boolean? {
    return when (action) {
        ShortcutAction.FLASHLIGHT -> toggleFlashlight()
        ShortcutAction.CAMERA -> startSafeIntent(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        ShortcutAction.ALARM -> startSafeIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS))
        ShortcutAction.TIMER -> startSafeIntent(Intent(AlarmClock.ACTION_SET_TIMER))
        ShortcutAction.CALCULATOR -> startSafeIntent(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
        )
        ShortcutAction.PHONE -> startSafeIntent(Intent(Intent.ACTION_DIAL))
        ShortcutAction.SETTINGS -> startSafeIntent(Intent(Settings.ACTION_SETTINGS))
        ShortcutAction.NONE -> null
    }
}

fun Context.launchCalendarApp(): Boolean = startSafeIntent(
    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
)

fun Context.launchBatterySettings(): Boolean = startSafeIntent(
    Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
)

fun Context.launchWifiSettings(): Boolean = startSafeIntent(
    Intent(Settings.ACTION_WIFI_SETTINGS)
)

fun Context.launchSoundSettings(): Boolean = startSafeIntent(
    Intent(Settings.ACTION_SOUND_SETTINGS)
)

fun Context.launchStorageSettings(): Boolean = startSafeIntent(
    Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
)

private fun Context.startSafeIntent(intent: Intent): Boolean {
    return runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        true
    }.getOrDefault(false)
}

suspend fun applyProfileAsDeviceLockWallpaper(context: Context, profile: LockScreenProfile): Boolean =
    withContext(Dispatchers.IO) {
        var bitmap: Bitmap? = null
        try {
            bitmap = com.example.data.CustomWallpaperStore.decodeSafeWallpaperBitmap(
                context = context,
                profile = profile,
                maxEdgePx = 2160
            ) ?: return@withContext false
            val wm = WallpaperManager.getInstance(context)
            wm.setBitmap(bitmap, null, true, WallpaperManager.FLAG_LOCK)
            true
        } catch (_: OutOfMemoryError) {
            false
        } catch (_: Throwable) {
            false
        } finally {
            if (bitmap != null && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

fun Context.launchOverlayPermissionSettings(): Boolean {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:$packageName")
    )
    return startSafeIntent(intent)
}

fun Context.launchSystemSecuritySettings(): Boolean {
    return startSafeIntent(Intent(Settings.ACTION_SECURITY_SETTINGS)) ||
        startSafeIntent(Intent(Settings.ACTION_SETTINGS))
}

fun Context.launcherAliasComponent(): android.content.ComponentName =
    android.content.ComponentName(packageName, "com.example.LauncherAlias")

fun Context.isAppHiddenFromLauncher(): Boolean {
    return runCatching {
        val state = packageManager.getComponentEnabledSetting(launcherAliasComponent())
        state == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }.getOrDefault(false)
}

fun Context.setAppHiddenFromLauncher(hidden: Boolean): Boolean {
    return runCatching {
        val targetState = if (hidden) {
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        } else {
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        packageManager.setComponentEnabledSetting(
            launcherAliasComponent(),
            targetState,
            android.content.pm.PackageManager.DONT_KILL_APP
        )
        true
    }.getOrDefault(false)
}
