package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Zero-polling hardware thermal & power-save state helper backed by
 * Android's PowerManager (isPowerSaveMode, isInteractive, and API 29+ ThermalStatus).
 * Instead of stripping features off, distinguishes FULL / CONSERVE / CRITICAL
 * so animations keep running smoothly with lower GPU/CPU frequency when warm or saving power,
 * and halt immediately when the screen turns off or hits critical thermal emergency.
 */
enum class ThermalPowerMode {
    FULL,
    CONSERVE,
    CRITICAL
}

object ThermalPowerGuard {
    fun currentMode(context: Context): ThermalPowerMode {
        val pm = context.getSystemService(PowerManager::class.java) ?: return ThermalPowerMode.FULL
        if (!pm.isInteractive) return ThermalPowerMode.CRITICAL
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val status = pm.currentThermalStatus
            if (status >= PowerManager.THERMAL_STATUS_CRITICAL) return ThermalPowerMode.CRITICAL
            if (status >= PowerManager.THERMAL_STATUS_MODERATE) return ThermalPowerMode.CONSERVE
        }
        if (pm.isPowerSaveMode) return ThermalPowerMode.CONSERVE
        return ThermalPowerMode.FULL
    }

    fun isDeviceConstrained(context: Context): Boolean =
        currentMode(context) != ThermalPowerMode.FULL

    fun isScreenInteractive(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return true
        return pm.isInteractive
    }

    fun isThermalThrottled(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
    }

    fun isPowerSaveMode(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return pm.isPowerSaveMode
    }
}

@Composable
fun rememberThermalPowerMode(): State<ThermalPowerMode> {
    val context = LocalContext.current.applicationContext
    val modeState = remember(context) {
        mutableStateOf(ThermalPowerGuard.currentMode(context))
    }

    DisposableEffect(context) {
        val pm = context.getSystemService(PowerManager::class.java)
        fun refresh() {
            modeState.value = ThermalPowerGuard.currentMode(context)
        }
        refresh()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refresh()
            }
        }
        val filter = IntentFilter().apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        val receiverRegistered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
            true
        }.getOrDefault(false)

        var thermalListener: PowerManager.OnThermalStatusChangedListener? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null) {
            val listener = PowerManager.OnThermalStatusChangedListener {
                refresh()
            }
            thermalListener = listener
            runCatching { pm.addThermalStatusListener(context.mainExecutor, listener) }
        }

        onDispose {
            if (receiverRegistered) {
                runCatching { context.unregisterReceiver(receiver) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && pm != null && thermalListener != null) {
                runCatching { pm.removeThermalStatusListener(thermalListener) }
            }
        }
    }

    return modeState
}

@Composable
fun rememberIsThermalOrPowerConstrained(): State<Boolean> {
    val modeState = rememberThermalPowerMode()
    return remember(modeState) {
        androidx.compose.runtime.derivedStateOf { modeState.value != ThermalPowerMode.FULL }
    }
}
