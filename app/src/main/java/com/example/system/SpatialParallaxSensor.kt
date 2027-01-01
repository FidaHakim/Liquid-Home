package com.example.system

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs

/**
 * Full-fluidity 3D Spatial Scene parallax driven by Android gravity/accelerometer sensor
 * with automatic motion-idle power saving:
 * - Active in hand: crisp ~30Hz (CONSERVE: ~16Hz) with zero-lag filtering & cached rotation.
 * - Stationary on a table (>1.5s still): shifts sensor to low-power 140ms batched idle monitor
 *   with zero UI draw invalidations until movement resumes, then wakes instantly.
 * - Never turns off Spatial Parallax unless off-screen, paused, or ThermalPowerMode.CRITICAL.
 */
@Composable
fun rememberSpatialParallaxOffset(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val powerMode by rememberThermalPowerMode()
    val effectiveEnabled = enabled && powerMode != ThermalPowerMode.CRITICAL
    val conserveMode = powerMode == ThermalPowerMode.CONSERVE
    val offsetState = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(context, lifecycleOwner, effectiveEnabled, conserveMode) {
        if (!effectiveEnabled) {
            offsetState.value = Offset.Zero
            return@DisposableEffect onDispose { }
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || sensor == null) {
            offsetState.value = Offset.Zero
            return@DisposableEffect onDispose { }
        }

        val displayManager = context.getSystemService(DisplayManager::class.java)
        var cachedRotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        var filteredX = offsetState.value.x
        var filteredY = offsetState.value.y
        var lastMotionMs = SystemClock.elapsedRealtime()
        var isRegistered = false
        var isIdleRate = false

        val activePeriodUs = if (conserveMode) 60_000 else 33_000
        val idlePeriodUs = 140_000

        val displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    cachedRotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                }
            }
        }

        lateinit var listener: SensorEventListener

        fun switchSensorRate(idle: Boolean) {
            if (!isRegistered || isIdleRate == idle) return
            sensorManager.unregisterListener(listener)
            val period = if (idle) idlePeriodUs else activePeriodUs
            val batch = if (idle) 200_000 else 0
            isRegistered = runCatching {
                sensorManager.registerListener(listener, sensor, period, batch)
            }.getOrDefault(false)
            isIdleRate = idle
        }

        listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 2) return
                val rawX = event.values[0]
                val rawY = event.values[1]
                val (rotX, rotY) = when (cachedRotation) {
                    Surface.ROTATION_90 -> -rawY to rawX
                    Surface.ROTATION_180 -> -rawX to -rawY
                    Surface.ROTATION_270 -> rawY to -rawX
                    else -> rawX to rawY
                }
                val normX = (rotX / 6.5f).coerceIn(-1f, 1f)
                val normY = ((rotY - 4.2f) / 6.5f).coerceIn(-1f, 1f)
                val alpha = if (conserveMode) 0.18f else 0.24f
                val prevFx = filteredX
                val prevFy = filteredY
                filteredX += (normX - filteredX) * alpha
                filteredY += (normY - filteredY) * alpha

                val nowMs = SystemClock.elapsedRealtime()
                val deltaMotion = abs(normX - prevFx) + abs(normY - prevFy)
                if (deltaMotion > 0.014f) {
                    lastMotionMs = nowMs
                    if (isIdleRate) {
                        switchSensorRate(idle = false)
                    }
                } else if (!isIdleRate && (nowMs - lastMotionMs) > 1500L) {
                    switchSensorRate(idle = true)
                }

                val deadband = if (isIdleRate) 0.016f else 0.006f
                val cur = offsetState.value
                if (abs(cur.x - filteredX) > deadband || abs(cur.y - filteredY) > deadband) {
                    offsetState.value = Offset(filteredX, filteredY)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun registerIfNeeded() {
            if (isRegistered) return
            if (!ThermalPowerGuard.isScreenInteractive(context)) {
                offsetState.value = Offset.Zero
                return
            }
            cachedRotation = runCatching {
                displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
            }.getOrNull() ?: Surface.ROTATION_0
            lastMotionMs = SystemClock.elapsedRealtime()
            isIdleRate = false
            runCatching { displayManager?.registerDisplayListener(displayListener, null) }
            isRegistered = runCatching {
                sensorManager.registerListener(listener, sensor, activePeriodUs, 0)
            }.getOrDefault(false)
        }

        fun unregisterIfNeeded() {
            if (isRegistered) {
                sensorManager.unregisterListener(listener)
                runCatching { displayManager?.unregisterDisplayListener(displayListener) }
                isRegistered = false
                isIdleRate = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerIfNeeded()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    unregisterIfNeeded()
                }
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registerIfNeeded()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregisterIfNeeded()
        }
    }

    return offsetState
}
