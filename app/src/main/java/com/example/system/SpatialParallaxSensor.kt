package com.example.system

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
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
 * Registers ONLY while the screen is RESUMED and Spatial Parallax is enabled; uses low-pass
 * filtering and rotation remapping via DisplayManager for smooth API 24-37 operation.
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
        var filteredX = 0f
        var filteredY = 0f
        var isRegistered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawX = event.values[0]
                val rawY = event.values[1]
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                val (rotX, rotY) = when (rotation) {
                    Surface.ROTATION_90 -> -rawY to rawX
                    Surface.ROTATION_180 -> -rawX to -rawY
                    Surface.ROTATION_270 -> rawY to -rawX
                    else -> rawX to rawY
                }
                // Normalize around natural handheld tilt (~35° vertical bias) into -1f..1f
                val normX = (rotX / 6.5f).coerceIn(-1f, 1f)
                val normY = ((rotY - 4.2f) / 6.5f).coerceIn(-1f, 1f)
                val alpha = 0.14f
                filteredX += (normX - filteredX) * alpha
                filteredY += (normY - filteredY) * alpha
                // Deadband threshold prevents useless recompositions when resting flat on a table
                val cur = offsetState.value
                if (kotlin.math.abs(cur.x - filteredX) > 0.008f || kotlin.math.abs(cur.y - filteredY) > 0.008f) {
                    offsetState.value = Offset(filteredX, filteredY)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun registerIfNeeded() {
            if (!isRegistered) {
                isRegistered = sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        fun unregisterIfNeeded() {
            if (isRegistered) {
                sensorManager.unregisterListener(listener)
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
