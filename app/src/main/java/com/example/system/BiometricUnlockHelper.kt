package com.example.system

import android.annotation.SuppressLint
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.HapticFeedbackConstants
import androidx.core.hardware.fingerprint.FingerprintManagerCompat
import androidx.core.os.CancellationSignal

/**
 * Standard lock screen authentication controller:
 * - Silent, ZERO-POPUP hardware fingerprint sensor listening via FingerprintManagerCompat
 *   (no dialog/modal UI — matches native phone lock screen behavior; gracefully no-ops on
 *   devices where legacy FingerprintManager is absent).
 * - Direct system password/PIN/pattern/face/fingerprint handoff via KeyguardManager.requestDismissKeyguard
 *   when the user swipes up or taps the custom home nav bar.
 */
@Suppress("DEPRECATION")
class LockScreenUnlockController(private val activity: Activity) {
    private var silentFpSignal: CancellationSignal? = null
    private val keyguardManager: KeyguardManager?
        get() = activity.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

    val isDeviceLocked: Boolean
        get() = keyguardManager?.isKeyguardLocked == true

    val isDeviceSecure: Boolean
        get() = keyguardManager?.isDeviceSecure == true

    /**
     * Listens silently on the device's physical fingerprint sensor with ZERO popup UI or dialog.
     * Matching finger unlocks immediately; mismatch gives gentle haptic feedback and keeps listening.
     */
    @SuppressLint("RestrictedApi")
    fun startSilentFingerprintListener(
        onAuthenticated: () -> Unit,
        onRetryHaptic: () -> Unit = {}
    ) {
        stopSilentFingerprintListener()
        val km = keyguardManager ?: return
        if (!km.isDeviceSecure) return
        val pm = activity.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm?.isInteractive == false) return

        val fpManager = runCatching {
            FingerprintManagerCompat.from(activity)
        }.getOrNull() ?: return

        val ready = runCatching {
            fpManager.isHardwareDetected && fpManager.hasEnrolledFingerprints()
        }.getOrDefault(false)
        if (!ready) return

        val signal = CancellationSignal()
        silentFpSignal = signal

        runCatching {
            fpManager.authenticate(
                null,
                0,
                signal,
                object : FingerprintManagerCompat.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: FingerprintManagerCompat.AuthenticationResult) {
                        silentFpSignal = null
                        val feedback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            HapticFeedbackConstants.CONFIRM
                        } else {
                            HapticFeedbackConstants.LONG_PRESS
                        }
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            runCatching { activity.window.decorView.performHapticFeedback(feedback) }
                        }
                        dismissKeyguardAfterAuth(onAuthenticated)
                    }

                    override fun onAuthenticationFailed() {
                        val feedback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            HapticFeedbackConstants.REJECT
                        } else {
                            HapticFeedbackConstants.CLOCK_TICK
                        }
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            runCatching { activity.window.decorView.performHapticFeedback(feedback) }
                        }
                        onRetryHaptic()
                    }

                    override fun onAuthenticationError(errMsgId: Int, errString: CharSequence) {
                        // Fail silently — never show any popup dialog or error toast over the lock screen
                        silentFpSignal = null
                    }
                },
                Handler(Looper.getMainLooper())
            )
        }.onFailure {
            silentFpSignal = null
        }
    }

    private fun dismissKeyguardAfterAuth(onUnlocked: () -> Unit) {
        if (activity.isFinishing || activity.isDestroyed) return
        val km = keyguardManager
        if (km != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && km.isKeyguardLocked) {
            runCatching {
                km.requestDismissKeyguard(
                    activity,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() = onUnlocked()
                        override fun onDismissCancelled() = Unit
                        override fun onDismissError() = onUnlocked()
                    }
                )
            }.onFailure { onUnlocked() }
        } else {
            onUnlocked()
        }
    }

    /**
     * Swipe-up / custom home nav pill action: hands directly off to Android's system
     * password / PIN / pattern / face / fingerprint unlock section.
     */
    fun requestSystemPasswordUnlock(
        onUnlocked: () -> Unit,
        onCancelled: () -> Unit
    ) {
        stopSilentFingerprintListener()
        if (activity.isFinishing || activity.isDestroyed) {
            onCancelled()
            return
        }
        val km = keyguardManager
        if (km == null || !km.isDeviceSecure) {
            onUnlocked()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                km.requestDismissKeyguard(
                    activity,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() = onUnlocked()
                        override fun onDismissCancelled() = onCancelled()
                        override fun onDismissError() = onCancelled()
                    }
                )
            }.onFailure { onCancelled() }
        } else {
            @Suppress("DEPRECATION")
            val intent = km.createConfirmDeviceCredentialIntent(null, null)
            if (intent != null) {
                runCatching { activity.startActivity(intent) }.onFailure { onCancelled() }
            } else {
                onUnlocked()
            }
        }
    }

    fun stopSilentFingerprintListener() {
        runCatching { silentFpSignal?.cancel() }
        silentFpSignal = null
    }
}
