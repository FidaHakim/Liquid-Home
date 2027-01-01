package com.example.system

import android.app.AlarmManager
import android.app.NotificationManager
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
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.example.model.ChargingTier
import com.example.model.FocusMode
import com.example.model.LiveDeviceTelemetry
import com.example.model.LockScreenProfile
import com.example.model.NumeralScript
import com.example.model.ShortcutAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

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

private object RealChargingPrecisionTracker {
    private var lastLevel: Int = -1
    private var anchorElapsedMs: Long = 0L
    private var anchorCounterUah: Long = -1L

    @Synchronized
    fun compute(
        isCharging: Boolean,
        isFull: Boolean,
        levelPct: Int,
        chargeCounterUah: Long,
        currentUaAbs: Double?
    ): Int? {
        if (!isCharging || isFull || levelPct !in 1..99) {
            lastLevel = -1
            anchorCounterUah = -1L
            return null
        }
        if (chargeCounterUah <= 10_000L && (currentUaAbs == null || currentUaAbs <= 50_000.0)) {
            return null
        }
        val now = SystemClock.elapsedRealtime()
        if (levelPct != lastLevel || anchorElapsedMs == 0L) {
            lastLevel = levelPct
            anchorElapsedMs = now
            anchorCounterUah = chargeCounterUah
            return 0
        }
        val estOnePercentUah = if (chargeCounterUah > 10_000L) {
            (chargeCounterUah.toDouble() / levelPct.toDouble()).coerceIn(10_000.0, 150_000.0)
        } else {
            45_000.0
        }
        val counterGainUah = if (chargeCounterUah > 10_000L && anchorCounterUah > 10_000L) {
            (chargeCounterUah - anchorCounterUah).coerceAtLeast(0L).toDouble()
        } else {
            0.0
        }
        val dtHours = ((now - anchorElapsedMs).coerceAtLeast(0L)) / 3_600_000.0
        val integratedGainUah = if (currentUaAbs != null && currentUaAbs > 50_000.0) {
            currentUaAbs * dtHours
        } else {
            0.0
        }
        val effectiveGain = maxOf(counterGainUah, integratedGainUah)
        return ((effectiveGain / estOnePercentUah) * 100.0).toInt().coerceIn(0, 99)
    }
}

private object HardwarePowerReader {
    private val blockedSysfsPaths = ConcurrentHashMap.newKeySet<String>()

    private val powerNowPaths = arrayOf(
        "/sys/class/power_supply/battery/power_now",
        "/sys/class/power_supply/usb/power_now",
        "/sys/class/power_supply/main/power_now",
        "/sys/class/power_supply/bms/power_now"
    )

    private val currentVoltagePairs = arrayOf(
        "/sys/class/power_supply/usb/current_now" to "/sys/class/power_supply/usb/voltage_now",
        "/sys/class/power_supply/battery/current_now" to "/sys/class/power_supply/battery/voltage_now",
        "/sys/class/power_supply/main/current_now" to "/sys/class/power_supply/main/voltage_now",
        "/sys/class/power_supply/bms/current_now" to "/sys/class/power_supply/bms/voltage_now"
    )

    private const val EXTRA_MAX_CHARGING_CURRENT = "max_charging_current"
    private const val EXTRA_MAX_CHARGING_VOLTAGE = "max_charging_voltage"

    data class PowerReading(
        val watts: Float?,
        val currentUaAbs: Double?,
        val isMaxRated: Boolean
    )

    fun normalizeVoltageVolts(raw: Long): Double = when {
        raw in 2L..25L -> raw.toDouble()
        raw in 2_500L..25_000L -> raw / 1_000.0
        raw in 2_500_000L..25_000_000L -> raw / 1_000_000.0
        else -> 0.0
    }

    fun normalizeCurrentAmps(raw: Long, voltageVolts: Double): Double? {
        if (raw == Long.MIN_VALUE || raw == Int.MIN_VALUE.toLong() || raw == 0L) return null
        val absVal = abs(raw)
        if (absVal > 45_000_000L) return null
        val amps = if (absVal < 20_000L) {
            val asMaAmps = absVal / 1_000.0
            if (voltageVolts > 0.0 && (voltageVolts * asMaAmps) > 240.0) {
                absVal / 1_000_000.0
            } else {
                asMaAmps
            }
        } else {
            absVal / 1_000_000.0
        }
        return amps.takeIf { it in 0.01..35.0 }
    }

    private fun readSysfsLong(path: String): Long? {
        if (blockedSysfsPaths.contains(path)) return null
        return try {
            val file = File(path)
            if (!file.exists() || !file.canRead()) {
                blockedSysfsPaths.add(path)
                return null
            }
            val text = file.bufferedReader().use { it.readLine()?.trim() } ?: return null
            text.toLongOrNull()
        } catch (_: Throwable) {
            blockedSysfsPaths.add(path)
            null
        }
    }

    private fun roundOneDecimal(watts: Float): Float = (watts * 10f).roundToInt() / 10f

    fun read(
        bm: BatteryManager?,
        batteryIntent: Intent?,
        batteryVoltageVolts: Double
    ): PowerReading {
        var bestCurrentUaAbs: Double? = null

        // 1. Live BatteryManager CURRENT_NOW (preferred standard Android source)
        if (bm != null) {
            val rawNow = runCatching {
                bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            }.getOrDefault(Long.MIN_VALUE)
            val ampsNow = normalizeCurrentAmps(rawNow, batteryVoltageVolts)
            if (ampsNow != null) {
                bestCurrentUaAbs = ampsNow * 1_000_000.0
                if (batteryVoltageVolts > 2.5) {
                    val watts = (batteryVoltageVolts * ampsNow).toFloat()
                    if (watts in 0.1f..240f) {
                        return PowerReading(
                            watts = roundOneDecimal(watts),
                            currentUaAbs = bestCurrentUaAbs,
                            isMaxRated = false
                        )
                    }
                }
            }

            // 2. Live BatteryManager CURRENT_AVERAGE (fixes devices where CURRENT_NOW returns 0)
            val rawAvg = runCatching {
                bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
            }.getOrDefault(Long.MIN_VALUE)
            val ampsAvg = normalizeCurrentAmps(rawAvg, batteryVoltageVolts)
            if (ampsAvg != null) {
                bestCurrentUaAbs = ampsAvg * 1_000_000.0
                if (batteryVoltageVolts > 2.5) {
                    val watts = (batteryVoltageVolts * ampsAvg).toFloat()
                    if (watts in 0.1f..240f) {
                        return PowerReading(
                            watts = roundOneDecimal(watts),
                            currentUaAbs = bestCurrentUaAbs,
                            isMaxRated = false
                        )
                    }
                }
            }
        }

        // 3. Direct readable kernel power_supply sysfs power_now (µW or mW)
        for (path in powerNowPaths) {
            val rawPower = readSysfsLong(path) ?: continue
            val absPower = abs(rawPower)
            if (absPower <= 0L) continue
            val watts = when {
                absPower >= 100_000L -> absPower / 1_000_000f // µW
                absPower >= 100L -> absPower / 1_000f         // mW
                else -> continue
            }
            if (watts in 0.1f..240f) {
                return PowerReading(
                    watts = roundOneDecimal(watts),
                    currentUaAbs = bestCurrentUaAbs,
                    isMaxRated = false
                )
            }
        }

        // 4. Direct readable kernel power_supply sysfs current_now * voltage_now
        for ((curPath, voltPath) in currentVoltagePairs) {
            val rawCur = readSysfsLong(curPath) ?: continue
            val rawVolt = readSysfsLong(voltPath) ?: continue
            val volts = normalizeVoltageVolts(rawVolt)
            if (volts <= 2.5) continue
            val amps = normalizeCurrentAmps(rawCur, volts) ?: continue
            val ua = amps * 1_000_000.0
            if (bestCurrentUaAbs == null) bestCurrentUaAbs = ua
            val watts = (volts * amps).toFloat()
            if (watts in 0.1f..240f) {
                return PowerReading(
                    watts = roundOneDecimal(watts),
                    currentUaAbs = ua,
                    isMaxRated = false
                )
            }
        }

        // 5. Fallback: kernel-reported negotiated max adapter rating from ACTION_BATTERY_CHANGED
        if (batteryIntent != null) {
            val maxCur = batteryIntent.getIntExtra(EXTRA_MAX_CHARGING_CURRENT, -1).toLong()
            val maxVolt = batteryIntent.getIntExtra(EXTRA_MAX_CHARGING_VOLTAGE, -1).toLong()
            if (maxCur > 0L && maxVolt > 0L) {
                val volts = normalizeVoltageVolts(maxVolt)
                val amps = normalizeCurrentAmps(maxCur, volts)
                if (volts > 2.5 && amps != null) {
                    val watts = (volts * amps).toFloat()
                    if (watts in 0.5f..240f) {
                        return PowerReading(
                            watts = roundOneDecimal(watts),
                            currentUaAbs = bestCurrentUaAbs,
                            isMaxRated = true
                        )
                    }
                }
            }
        }

        return PowerReading(
            watts = null,
            currentUaAbs = bestCurrentUaAbs,
            isMaxRated = false
        )
    }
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

    // Battery & real hardware charging telemetry
    val batteryIntent = runCatching {
        registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isFullCharge = status == BatteryManager.BATTERY_STATUS_FULL
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || isFullCharge
    val pluggedSource = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
    val batteryTempCelsius = if (tempTenths > 0) tempTenths / 10f else null

    val rawVoltage = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.toLong() ?: -1L
    val voltageVolts = HardwarePowerReader.normalizeVoltageVolts(rawVoltage)

    val bm = runCatching { getSystemService(Context.BATTERY_SERVICE) as? BatteryManager }.getOrNull()
    var chargingWatts: Float? = null
    var isChargingWattsMaxRated = false
    var subPercentDecimal: Int? = null
    if (isCharging) {
        val powerReading = HardwarePowerReader.read(
            bm = bm,
            batteryIntent = batteryIntent,
            batteryVoltageVolts = voltageVolts
        )
        chargingWatts = powerReading.watts
        isChargingWattsMaxRated = powerReading.isMaxRated
        val chargeCounterUah = if (bm != null) {
            runCatching {
                bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            }.getOrDefault(-1L)
        } else {
            -1L
        }
        subPercentDecimal = RealChargingPrecisionTracker.compute(
            isCharging = isCharging,
            isFull = isFullCharge,
            levelPct = batteryPct,
            chargeCounterUah = chargeCounterUah,
            currentUaAbs = powerReading.currentUaAbs
        )
    } else {
        RealChargingPrecisionTracker.compute(false, false, batteryPct, -1L, null)
    }

    val chargingTier = when {
        !isCharging -> ChargingTier.NONE
        isFullCharge -> ChargingTier.FULL
        chargingWatts != null && !isChargingWattsMaxRated && chargingWatts >= 25f -> ChargingTier.SUPER_FAST
        chargingWatts != null && !isChargingWattsMaxRated && chargingWatts >= 12f -> ChargingTier.FAST
        pluggedSource == BatteryManager.BATTERY_PLUGGED_WIRELESS -> ChargingTier.WIRELESS
        pluggedSource == BatteryManager.BATTERY_PLUGGED_USB -> ChargingTier.USB
        chargingWatts != null && chargingWatts >= 25f -> ChargingTier.SUPER_FAST
        pluggedSource == BatteryManager.BATTERY_PLUGGED_AC -> ChargingTier.FAST
        else -> ChargingTier.STANDARD
    }

    // Network
    val cm = runCatching { getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }.getOrNull()
    val caps = runCatching { cm?.getNetworkCapabilities(cm.activeNetwork) }.getOrNull()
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
    val alarmManager = runCatching { getSystemService(Context.ALARM_SERVICE) as? AlarmManager }.getOrNull()
    val nextAlarm = runCatching { alarmManager?.nextAlarmClock?.triggerTime }.getOrNull()
    val nextAlarmLabel = nextAlarm?.let {
        val pattern = if (is24) "EEE HH:mm" else "EEE h:mm a"
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(it))
    }

    // Audio / Ringer
    val audioManager = runCatching { getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    val ringerLabel = when (runCatching { audioManager?.ringerMode }.getOrNull()) {
        AudioManager.RINGER_MODE_SILENT -> "Silent"
        AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
        else -> "Sound"
    }
    val curVol = runCatching { audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) }.getOrNull() ?: 0
    val maxVol = (runCatching { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }.getOrNull() ?: 1).coerceAtLeast(1)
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
        isFullCharge = isFullCharge,
        pluggedSource = pluggedSource,
        chargingWatts = chargingWatts,
        isChargingWattsMaxRated = isChargingWattsMaxRated,
        chargingTier = chargingTier,
        subPercentDecimal = subPercentDecimal,
        batteryTempCelsius = batteryTempCelsius,
        isThermalThrottled = ThermalPowerGuard.isThermalThrottled(this),
        isPowerSaveMode = ThermalPowerGuard.isPowerSaveMode(this),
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
        private var lastPlugged = -1
        private var lastChargeEmitMs = 0L

        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_BATTERY_CHANGED) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else -1
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                val nowMs = SystemClock.elapsedRealtime()
                val importantChanged = pct != lastBatteryPct || charging != lastCharging || plugged != lastPlugged
                if (!importantChanged && (!charging || (nowMs - lastChargeEmitMs) < 1500L)) {
                    return
                }
                lastBatteryPct = pct
                lastCharging = charging
                lastPlugged = plugged
                lastChargeEmitMs = nowMs
                trySend(false)
                return
            }
            if (action == Intent.ACTION_POWER_CONNECTED || action == Intent.ACTION_POWER_DISCONNECTED) {
                lastChargeEmitMs = SystemClock.elapsedRealtime()
                trySend(false)
                return
            }
            val fullRefresh = action == Intent.ACTION_SCREEN_ON ||
                action == Intent.ACTION_TIME_CHANGED ||
                action == Intent.ACTION_TIMEZONE_CHANGED ||
                action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED ||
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
        addAction(Intent.ACTION_POWER_CONNECTED)
        addAction(Intent.ACTION_POWER_DISCONNECTED)
        addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
    }
    val receiverRegistered = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
        true
    }.getOrDefault(false)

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
        if (receiverRegistered) runCatching { unregisterReceiver(receiver) }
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

fun Context.isDndPolicyAccessGranted(): Boolean {
    return runCatching {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.isNotificationPolicyAccessGranted == true
    }.getOrDefault(false)
}

fun Context.readSystemFocusMode(): FocusMode {
    return runCatching {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        FocusMode.fromInterruptionFilter(
            nm?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        )
    }.getOrDefault(FocusMode.NONE)
}

fun Context.applySystemFocusMode(mode: FocusMode): Boolean {
    return runCatching {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false
        nm.setInterruptionFilter(mode.interruptionFilter)
        true
    }.getOrDefault(false)
}

fun Context.launchDndPolicyAccessSettings(): Boolean {
    return startSafeIntent(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
}
