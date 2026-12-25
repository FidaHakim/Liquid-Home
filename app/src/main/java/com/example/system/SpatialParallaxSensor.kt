package com.example.system

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.PowerManager
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Real, battery-friendly 3D Spatial Scene parallax driven by Android gravity/accelerometer sensor.
 * - Registers ONLY while the screen is RESUMED, Spatial Parallax is enabled, and Power Saver is OFF.
 * - Caches display rotation instead of querying DisplayManager on every sensor tick.
 * - Uses batched low-overhead sampling (50ms period / 100ms FIFO latency) with deadband filtering.
 */
@Composable
fun rememberSpatialParallaxOffset(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val offsetState = remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(context, lifecycleOwner, enabled) {
        if (!enabled) {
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
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        var cachedRotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        var filteredX = 0f
        var filteredY = 0f
        var isRegistered = false

        val displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    cachedRotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                }
            }
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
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
                val alpha = 0.16f
                filteredX += (normX - filteredX) * alpha
                filteredY += (normY - filteredY) * alpha
                val cur = offsetState.value
                if (kotlin.math.abs(cur.x - filteredX) > 0.012f || kotlin.math.abs(cur.y - filteredY) > 0.012f) {
                    offsetState.value = Offset(filteredX, filteredY)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun registerIfNeeded() {
            if (isRegistered) return
            if (powerManager?.isPowerSaveMode == true) {
                offsetState.value = Offset.Zero
                return
            }
            cachedRotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
            displayManager?.registerDisplayListener(displayListener, null)
            isRegistered = sensorManager.registerListener(listener, sensor, 50_000, 100_000)
        }

        fun unregisterIfNeeded() {
            if (isRegistered) {
                sensorManager.unregisterListener(listener)
                runCatching { displayManager?.unregisterDisplayListener(displayListener) }
                isRegistered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerIfNeeded()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    unregisterIfNeeded()
                    offsetState.value = Offset.Zero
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
            offsetState.value = Offset.Zero
        }
    }

    return offsetState
}
