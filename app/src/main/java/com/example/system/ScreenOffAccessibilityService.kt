package com.example.system

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

/**
 * Minimal AccessibilityService dedicated solely to performing the real Android
 * GLOBAL_ACTION_LOCK_SCREEN system action when the user double-taps the lock screen.
 * Does NOT read window contents or monitor user activity.
 */
class ScreenOffAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally unused: this service only performs GLOBAL_ACTION_LOCK_SCREEN on user double-tap.
    }

    override fun onInterrupt() {
        // No ongoing feedback to interrupt.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<ScreenOffAccessibilityService>? = null

        val isSupportedOnDevice: Boolean
            get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

        fun isEnabled(context: Context): Boolean {
            if (!isSupportedOnDevice) return false
            val expected = ComponentName(context, ScreenOffAccessibilityService::class.java).flattenToString()
            val expectedShort = ComponentName(context, ScreenOffAccessibilityService::class.java).flattenToShortString()
            val enabledServices = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
            }.getOrNull().orEmpty()
            if (enabledServices.isBlank()) return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val entry = splitter.next()
                if (entry.equals(expected, ignoreCase = true) || entry.equals(expectedShort, ignoreCase = true)) {
                    return true
                }
            }
            return instanceRef?.get() != null
        }

        fun lockScreenNow(context: Context): Boolean {
            if (!isSupportedOnDevice) return false
            val service = instanceRef?.get() ?: return false
            return runCatching {
                service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            }.getOrDefault(false)
        }

        fun openAccessibilitySettings(context: Context) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }
}
