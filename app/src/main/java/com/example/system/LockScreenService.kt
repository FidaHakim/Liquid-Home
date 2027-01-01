package com.example.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.LockScreenMirror

import android.app.KeyguardManager
import android.os.SystemClock

/**
 * Lightweight foreground listener that silently pre-stages the Liquid Glass lock screen
 * on SCREEN_OFF (WITHOUT turning the screen on!) so the default lock screen never flashes
 * when the user wakes their phone, while strictly guarding against post-unlock relaunches.
 */
class LockScreenService : Service() {
    private var receiverRegistered = false
    @Volatile
    private var lastUnlockedAtMs: Long = -10_000L
    @Volatile
    private var lastScreenOffAtMs: Long = -10_000L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val action = intent?.action ?: return
            val now = SystemClock.elapsedRealtime()
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

            when (action) {
                Intent.ACTION_USER_PRESENT -> {
                    lastUnlockedAtMs = now
                    return
                }
                Intent.ACTION_SCREEN_OFF -> {
                    // Skip if the device is somehow already awake and unlocked during a rapid bounce
                    if (pm?.isInteractive == true && km?.isDeviceSecure == true && km.isKeyguardLocked == false) {
                        return
                    }
                    if ((now - lastScreenOffAtMs) < 900L) return
                    lastScreenOffAtMs = now
                    com.example.data.CustomWallpaperStore.trimCaches(clearAll = false)
                    NotificationMediaHub.trimCaches(clearIcons = false)
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (pm?.isInteractive != true) return
                    // Never reopen lock screen if user already unlocked or just unlocked!
                    if (km?.isDeviceSecure == true && !km.isKeyguardLocked) return
                    if (lastUnlockedAtMs > lastScreenOffAtMs && (now - lastUnlockedAtMs) < 3_500L) return
                    if ((now - lastUnlockedAtMs) < 1_800L) return
                }
                else -> return
            }

            if (!LockScreenMirror.isOverlayEnabled(context)) return
            if (!Settings.canDrawOverlays(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return

            val launch = Intent(context, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
                putExtra(EXTRA_FROM_LOCK_SCREEN, true)
                putExtra(EXTRA_PRESTAGED_ON_SLEEP, action == Intent.ACTION_SCREEN_OFF)
            }
            runCatching { context.startActivity(launch) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val notification = buildNotification()
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrDefault(false)
        if (!started) {
            stopSelf()
            return
        }
        if (LockScreenMirror.isOverlayEnabled(this)) {
            registerScreenReceiver()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !LockScreenMirror.isOverlayEnabled(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        registerScreenReceiver()
        return START_STICKY
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            com.example.data.CustomWallpaperStore.trimCaches(clearAll = true)
            SystemWidgetHost.invalidateCache()
            NotificationMediaHub.trimCaches(clearIcons = level >= TRIM_MEMORY_BACKGROUND)
        }
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            receiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerScreenReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_lock),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                description = getString(R.string.notif_lock_body)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openPending = PendingIntent.getActivity(this, 0, openIntent, piFlags)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lock)
            .setContentTitle(getString(R.string.notif_lock_title))
            .setContentText(getString(R.string.notif_lock_body))
            .setContentIntent(openPending)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "liquid_glass_lock_channel"
        const val NOTIFICATION_ID = 2701
        const val ACTION_STOP = "com.example.action.STOP_LOCK_SERVICE"
        const val EXTRA_FROM_LOCK_SCREEN = "extra_from_lock_screen"
        const val EXTRA_PRESTAGED_ON_SLEEP = "extra_prestaged_on_sleep"

        fun start(context: Context) {
            val intent = Intent(context, LockScreenService::class.java)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, LockScreenService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}

class LockScreenBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED && LockScreenMirror.isOverlayEnabled(context)) {
            if (Settings.canDrawOverlays(context)) {
                LockScreenService.start(context)
            }
        }
    }
}
