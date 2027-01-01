package com.example.system

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Parcelable
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat
import com.example.data.CustomWallpaperStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import kotlin.math.max

private const val TAG = "LiquidGlassNotifMedia"

@Immutable
data class LockNotificationItem(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postTime: Long,
    val count: Int = 1,
    val appIcon: Bitmap? = null,
    val contentIntent: PendingIntent? = null
)

@Immutable
data class LockMediaState(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumArt: Bitmap? = null,
    val appIcon: Bitmap? = null,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val updatedAtElapsedMs: Long = SystemClock.elapsedRealtime()
) {
    fun currentPositionMs(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        if (!isPlaying || durationMs <= 0L) return positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
        val elapsed = (nowElapsedMs - updatedAtElapsedMs).coerceAtLeast(0L)
        return (positionMs + elapsed).coerceIn(0L, durationMs)
    }
}

internal data class MediaNotificationFallback(
    val packageName: String,
    val token: MediaSession.Token,
    val title: String,
    val artist: String,
    val album: String,
    val art: Bitmap?,
    val appSmallIcon: Bitmap? = null,
    val postTime: Long
)

object NotificationMediaHub {
    private val _notifications = MutableStateFlow<List<LockNotificationItem>>(emptyList())
    val notifications: StateFlow<List<LockNotificationItem>> = _notifications.asStateFlow()

    private val _mediaState = MutableStateFlow<LockMediaState?>(null)
    val mediaState: StateFlow<LockMediaState?> = _mediaState.asStateFlow()

    private val _listenerConnected = MutableStateFlow(false)
    val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

    private val iconCache = LruCache<String, Bitmap>(16)
    private val labelCache = LruCache<String, String>(24)

    /**
     * Releases cached app icons and labels when the app moves to background or under memory pressure.
     * Bitmaps are evicted (not recycled) so any Compose frame still referencing them stays safe.
     */
    fun trimCaches(clearIcons: Boolean) {
        if (clearIcons) {
            iconCache.evictAll()
            labelCache.evictAll()
        } else {
            iconCache.trimToSize(8)
            labelCache.trimToSize(12)
        }
    }

    @Volatile
    private var activeController: MediaController? = null

    @Volatile
    private var listenerRef: WeakReference<LiquidGlassNotificationListener>? = null

    @Volatile
    private var lastRebindAttemptElapsedMs: Long = -10_000L

    internal fun attachListener(service: LiquidGlassNotificationListener) {
        listenerRef = WeakReference(service)
        _listenerConnected.value = true
    }

    internal fun detachListener(service: LiquidGlassNotificationListener) {
        val current = listenerRef?.get()
        if (current === service || current == null) {
            listenerRef = null
            _listenerConnected.value = false
            activeController = null
            _mediaState.value = null
            _notifications.value = emptyList()
        }
    }

    /**
     * Ensures the NotificationListenerService is actively bound whenever the user has
     * granted access in Settings (fixes silent disconnect after app update/reinstall/OEM kill).
     */
    fun ensureListenerBound(context: Context, forceRebind: Boolean = false) {
        val appCtx = context.applicationContext
        if (!hasNotificationAccess(appCtx)) {
            _listenerConnected.value = false
            return
        }
        val alive = listenerRef?.get()
        if (alive != null && !forceRebind) {
            _listenerConnected.value = true
            alive.forceRefresh()
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (!forceRebind && (now - lastRebindAttemptElapsedMs) < 1_500L) return
        lastRebindAttemptElapsedMs = now
        val cn = ComponentName(appCtx, LiquidGlassNotificationListener::class.java)
        runCatching {
            NotificationListenerService.requestRebind(cn)
        }.onFailure { err ->
            Log.w(TAG, "requestRebind failed: ${err.message}")
        }
        alive?.forceRefresh()
    }

    fun requestRefresh(context: Context) {
        val alive = listenerRef?.get()
        if (alive != null) {
            alive.forceRefresh()
        } else {
            ensureListenerBound(context)
        }
    }

    internal fun updateNotifications(list: List<LockNotificationItem>) {
        val prev = _notifications.value
        val unchanged = prev.size == list.size && prev.indices.all { i ->
            val a = prev[i]
            val b = list[i]
            a.key == b.key &&
                a.postTime == b.postTime &&
                a.count == b.count &&
                a.title == b.title &&
                a.text == b.text &&
                (a.appIcon != null) == (b.appIcon != null)
        }
        if (!unchanged) {
            _notifications.value = list
        }
    }

    internal fun setActiveMediaController(
        context: Context,
        controller: MediaController?,
        fallback: MediaNotificationFallback? = null
    ) {
        activeController = controller
        if (controller == null) {
            _mediaState.value = null
            return
        }
        publishMediaFromController(context, controller, fallback)
    }

    internal fun publishMediaFromController(
        context: Context,
        controller: MediaController,
        fallback: MediaNotificationFallback? = null
    ) {
        val metadata = runCatching { controller.metadata }.getOrNull()
        val pb = runCatching { controller.playbackState }.getOrNull()
        val pkg = runCatching { controller.packageName }.getOrNull().orEmpty()
            .ifBlank { fallback?.packageName.orEmpty() }

        val metaTitle = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                ?.takeIf { it.isNotBlank() }

        val title = metaTitle ?: fallback?.title?.takeIf { it.isNotBlank() }
        if (title.isNullOrBlank()) {
            // Keep existing media visible briefly if controller is actively playing/buffering
            val activeState = pb?.state
            val isStillActive = activeState == PlaybackState.STATE_PLAYING ||
                activeState == PlaybackState.STATE_BUFFERING ||
                activeState == PlaybackState.STATE_SKIPPING_TO_NEXT ||
                activeState == PlaybackState.STATE_SKIPPING_TO_PREVIOUS
            val sameActive = runCatching {
                activeController?.sessionToken == controller.sessionToken
            }.getOrDefault(false)
            if (!isStillActive && sameActive) {
                _mediaState.value = null
            }
            return
        }

        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
                ?.takeIf { it.isNotBlank() }
            ?: fallback?.artist.orEmpty()

        val album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?.takeIf { it.isNotBlank() }
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION)
                ?.takeIf { it.isNotBlank() }
            ?: fallback?.album.orEmpty()

        val rawArt = runCatching {
            metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        }.getOrNull() ?: fallback?.art

        val safeArt = rawArt?.let { toSafeSoftwareBitmap(it, maxEdge = 512) }
        val duration = (metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val pos = (pb?.position ?: 0L).coerceAtLeast(0L)
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING ||
            pb?.state == PlaybackState.STATE_BUFFERING ||
            pb?.state == PlaybackState.STATE_FAST_FORWARDING ||
            pb?.state == PlaybackState.STATE_REWINDING

        val resolvedAppIcon = if (pkg.isNotBlank()) {
            resolveAppIcon(context, pkg) ?: fallback?.appSmallIcon?.let { toSafeSoftwareBitmap(it, maxEdge = 96) }
        } else {
            fallback?.appSmallIcon?.let { toSafeSoftwareBitmap(it, maxEdge = 96) }
        }

        val prev = _mediaState.value
        if (prev != null &&
            prev.packageName == pkg &&
            prev.title == title &&
            prev.artist == artist &&
            prev.album == album &&
            prev.isPlaying == isPlaying &&
            prev.durationMs == duration &&
            (prev.positionMs / 2_000L) == (pos / 2_000L) &&
            !(prev.albumArt == null && safeArt != null) &&
            !(prev.appIcon == null && resolvedAppIcon != null)
        ) {
            return
        }

        _mediaState.value = LockMediaState(
            packageName = pkg,
            appLabel = if (pkg.isNotBlank()) resolveAppLabel(context, pkg) else "",
            title = title,
            artist = artist,
            album = album,
            albumArt = safeArt,
            appIcon = resolvedAppIcon,
            durationMs = duration,
            positionMs = pos,
            isPlaying = isPlaying,
            updatedAtElapsedMs = pb?.lastPositionUpdateTime?.takeIf { it > 0L }
                ?: SystemClock.elapsedRealtime()
        )
    }

    fun togglePlayPause() {
        val controller = activeController ?: return
        val pb = runCatching { controller.playbackState }.getOrNull()
        runCatching {
            if (pb?.state == PlaybackState.STATE_PLAYING || pb?.state == PlaybackState.STATE_BUFFERING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        }
    }

    fun skipNext() {
        runCatching { activeController?.transportControls?.skipToNext() }
    }

    fun skipPrevious() {
        runCatching { activeController?.transportControls?.skipToPrevious() }
    }

    fun seekTo(positionMs: Long) {
        val controller = activeController ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        runCatching { controller.transportControls.seekTo(clamped) }
        _mediaState.value = _mediaState.value?.copy(
            positionMs = clamped,
            updatedAtElapsedMs = SystemClock.elapsedRealtime()
        )
    }

    fun openMediaApp(context: Context): Boolean {
        val pkg = _mediaState.value?.packageName ?: return false
        val intent = runCatching { context.packageManager.getLaunchIntentForPackage(pkg) }.getOrNull()
            ?: return false
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAudioOutput(context: Context): Boolean {
        val candidates = listOf(
            Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG").apply {
                _mediaState.value?.packageName?.let { putExtra("package_name", it) }
            },
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
            Intent(Settings.ACTION_SOUND_SETTINGS)
        )
        for (intent in candidates) {
            val ok = runCatching {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    fun openNotification(item: LockNotificationItem): Boolean {
        val pi = item.contentIntent ?: return false
        return runCatching {
            pi.send()
            true
        }.getOrDefault(false)
    }

    fun hasNotificationAccess(context: Context): Boolean {
        val enabledViaCompat = runCatching {
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        }.getOrDefault(false)
        if (enabledViaCompat) return true

        val flat = runCatching {
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        }.getOrNull() ?: return false
        val myComponent = ComponentName(context, LiquidGlassNotificationListener::class.java)
        val myFull = myComponent.flattenToString()
        val myShort = myComponent.flattenToShortString()
        return flat.split(':').any { entry ->
            val trimmed = entry.trim()
            trimmed.equals(myFull, ignoreCase = true) || trimmed.equals(myShort, ignoreCase = true)
        }
    }

    fun launchNotificationAccessSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    internal fun resolveAppLabel(context: Context, pkg: String): String {
        labelCache.get(pkg)?.let { return it }
        val label = runCatching {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(appInfo).toString()
        }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })
        labelCache.put(pkg, label)
        return label
    }

    internal fun resolveAppIcon(context: Context, pkg: String): Bitmap? {
        iconCache.get(pkg)?.takeIf { !it.isRecycled }?.let { return it }
        val pm = context.packageManager
        val drawable = runCatching { pm.getApplicationIcon(pkg) }.getOrNull()
            ?: runCatching { pm.getApplicationInfo(pkg, 0).loadIcon(pm) }.getOrNull()
            ?: runCatching {
                val pkgCtx = context.createPackageContext(pkg, 0)
                pkgCtx.packageManager.getApplicationIcon(pkg)
            }.getOrNull()
        val bmp = drawable?.let { runCatching { drawableToSmallBitmap(it, 64) }.getOrNull() }
        if (bmp != null) {
            iconCache.put(pkg, bmp)
        }
        return bmp
    }

    private fun drawableToSmallBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            return toSafeSoftwareBitmap(drawable.bitmap, sizePx)
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bmp
    }

    internal fun toSafeSoftwareBitmap(src: Bitmap, maxEdge: Int): Bitmap {
        if (src.isRecycled) return src
        val working = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && src.config == Bitmap.Config.HARDWARE) {
            runCatching { src.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return src
        } else {
            src
        }
        val w = working.width
        val h = working.height
        if (w <= maxEdge && h <= maxEdge) {
            return if (working === src) {
                runCatching { src.copy(Bitmap.Config.ARGB_8888, false) }.getOrDefault(src)
            } else {
                working
            }
        }
        val ratio = maxEdge.toFloat() / max(w, h).toFloat()
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        val scaled = runCatching { Bitmap.createScaledBitmap(working, nw, nh, true) }.getOrDefault(working)
        if (working !== src && working !== scaled && !working.isRecycled) {
            working.recycle()
        }
        return scaled
    }
}

/**
 * Zero-polling Android NotificationListenerService powering real lock screen notifications
 * and live MediaSession music controls.
 *
 * Watches ALL active MediaControllers (both from MediaSessionManager.getActiveSessions and
 * directly from Notification.EXTRA_MEDIA_SESSION tokens inside activeNotifications) so music
 * works reliably across every music/video player and every OEM Android version.
 */
class LiquidGlassNotificationListener : NotificationListenerService() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaSessionManager: MediaSessionManager? = null
    private val observedControllers = mutableMapOf<MediaSession.Token, MediaController>()
    private val controllerCallbacks = mutableMapOf<MediaSession.Token, MediaController.Callback>()
    private var mediaFallbacks = mapOf<MediaSession.Token, MediaNotificationFallback>()
    private var selectedToken: MediaSession.Token? = null

    private val delayedSettleRefresh = Runnable {
        refreshAllInternal()
    }

    private val debouncedRefresh = Runnable {
        refreshAllInternal()
    }

    private fun scheduleDebouncedRefresh() {
        mainHandler.removeCallbacks(debouncedRefresh)
        mainHandler.postDelayed(debouncedRefresh, 250L)
    }

    private val sessionsChangedListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        syncControllers(controllers.orEmpty())
    }

    override fun onCreate() {
        super.onCreate()
        if (NotificationMediaHub.hasNotificationAccess(applicationContext)) {
            NotificationMediaHub.attachListener(this)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationMediaHub.attachListener(this)
        startObservingMedia()
        refreshAllInternal()
        // OEM ROMs sometimes finish populating activeNotifications/sessions shortly after bind
        mainHandler.removeCallbacks(delayedSettleRefresh)
        mainHandler.postDelayed(delayedSettleRefresh, 550L)
    }

    override fun onListenerDisconnected() {
        mainHandler.removeCallbacks(delayedSettleRefresh)
        mainHandler.removeCallbacks(debouncedRefresh)
        stopObservingMedia()
        NotificationMediaHub.detachListener(this)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        scheduleDebouncedRefresh()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        scheduleDebouncedRefresh()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            CustomWallpaperStore.trimCaches(clearAll = true)
            NotificationMediaHub.trimCaches(clearIcons = level >= TRIM_MEMORY_BACKGROUND)
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(delayedSettleRefresh)
        mainHandler.removeCallbacks(debouncedRefresh)
        stopObservingMedia()
        NotificationMediaHub.detachListener(this)
        super.onDestroy()
    }

    fun forceRefresh() {
        mainHandler.post {
            if (mediaSessionManager == null) {
                startObservingMedia()
            }
            refreshAllInternal()
        }
    }

    private fun refreshAllInternal() {
        val active = runCatching { activeNotifications }.onFailure { err ->
            Log.w(TAG, "activeNotifications failed: ${err.message}")
        }.getOrNull() ?: emptyArray()

        // 1. Extract live MediaSession tokens & fallback metadata from active media notifications
        val extractedFallbacks = linkedMapOf<MediaSession.Token, MediaNotificationFallback>()
        for (sbn in active) {
            if (sbn.packageName == packageName) continue
            val n = sbn.notification ?: continue
            val extras = n.extras ?: continue
            val token = extractMediaToken(extras) ?: continue
            val title = extractTitle(extras, n).orEmpty()
            val artist = extractText(extras, n).orEmpty()
            val album = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
            val prev = extractedFallbacks[token]
            if (prev == null || sbn.postTime >= prev.postTime) {
                val cached = mediaFallbacks[token]
                val canReuseBitmaps = cached != null &&
                    cached.packageName == sbn.packageName &&
                    cached.title == title &&
                    cached.artist == artist &&
                    cached.postTime == sbn.postTime &&
                    (cached.art == null || !cached.art.isRecycled) &&
                    (cached.appSmallIcon == null || !cached.appSmallIcon.isRecycled)
                val art = if (canReuseBitmaps) cached?.art else extractMediaArt(applicationContext, n, extras)
                val smallIconBmp = if (canReuseBitmaps) cached?.appSmallIcon else extractSmallIconBitmap(applicationContext, n)
                extractedFallbacks[token] = MediaNotificationFallback(
                    packageName = sbn.packageName,
                    token = token,
                    title = title,
                    artist = artist,
                    album = album,
                    art = art,
                    appSmallIcon = smallIconBmp,
                    postTime = sbn.postTime
                )
            }
        }
        mediaFallbacks = extractedFallbacks

        // 2. Refresh standard lock screen notifications (grouped per app)
        refreshNotificationsFrom(active)

        // 3. Reconcile active MediaSessions from BOTH MediaSessionManager and EXTRA_MEDIA_SESSION tokens
        val mgrControllers = runCatching {
            val cn = ComponentName(this, LiquidGlassNotificationListener::class.java)
            mediaSessionManager?.getActiveSessions(cn).orEmpty()
        }.onFailure { err ->
            Log.w(TAG, "getActiveSessions failed: ${err.message}")
        }.getOrDefault(emptyList())

        syncControllers(mgrControllers)
    }

    private fun refreshNotificationsFrom(active: Array<StatusBarNotification>) {
        val nonSummaryGroupKeys = active.asSequence()
            .filter { sbn ->
                val n = sbn.notification ?: return@filter false
                sbn.packageName != packageName && (n.flags and Notification.FLAG_GROUP_SUMMARY) == 0
            }
            .map { "${it.packageName}|${it.groupKey}" }
            .toSet()

        val filtered = active.filter { sbn ->
            val n = sbn.notification ?: return@filter false
            if (sbn.packageName == packageName) return@filter false

            val extras = n.extras
            val isMediaSessionNotif = extras != null && extractMediaToken(extras) != null
            if (isMediaSessionNotif) return@filter false

            val isGroupSummary = (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (isGroupSummary && "${sbn.packageName}|${sbn.groupKey}" in nonSummaryGroupKeys) {
                return@filter false
            }

            // Skip silent ongoing background-service notifications (e.g. "Running in background")
            val isOngoingService = sbn.isOngoing &&
                (n.category == Notification.CATEGORY_SERVICE || n.category == Notification.CATEGORY_STATUS)
            if (isOngoingService) return@filter false

            val title = extractTitle(extras, n)
            val text = extractText(extras, n)
            !title.isNullOrBlank() || !text.isNullOrBlank()
        }

        val grouped = filtered.groupBy { it.packageName }
            .map { (pkg, items) ->
                val latest = items.maxByOrNull { it.postTime } ?: items.first()
                val n = latest.notification
                val extras = n.extras
                val appLabel = NotificationMediaHub.resolveAppLabel(applicationContext, pkg)
                val title = extractTitle(extras, n).orEmpty().ifBlank { appLabel }
                val text = extractText(extras, n).orEmpty()
                LockNotificationItem(
                    key = latest.key,
                    packageName = pkg,
                    appLabel = appLabel,
                    title = title,
                    text = text,
                    postTime = latest.postTime,
                    count = items.size,
                    appIcon = NotificationMediaHub.resolveAppIcon(applicationContext, pkg),
                    contentIntent = n.contentIntent ?: n.publicVersion?.contentIntent
                )
            }
            .sortedByDescending { it.postTime }

        NotificationMediaHub.updateNotifications(grouped)
    }

    private fun startObservingMedia() {
        runCatching {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            mediaSessionManager = msm
            val cn = ComponentName(this, LiquidGlassNotificationListener::class.java)
            runCatching { msm.removeOnActiveSessionsChangedListener(sessionsChangedListener) }
            msm.addOnActiveSessionsChangedListener(sessionsChangedListener, cn, mainHandler)
        }.onFailure { err ->
            Log.w(TAG, "startObservingMedia failed: ${err.message}")
        }
    }

    private fun syncControllers(fromManager: List<MediaController>) {
        // Merge MediaSessionManager controllers + notification-embedded MediaSession.Tokens
        val merged = linkedMapOf<MediaSession.Token, MediaController>()
        for (ctrl in fromManager) {
            val token = runCatching { ctrl.sessionToken }.getOrNull() ?: continue
            merged[token] = ctrl
        }
        for ((token, _) in mediaFallbacks) {
            if (!merged.containsKey(token)) {
                val existing = observedControllers[token]
                val created = existing ?: runCatching { MediaController(applicationContext, token) }.getOrNull()
                if (created != null) {
                    merged[token] = created
                }
            }
        }

        // Unregister callbacks for controllers no longer active
        val staleTokens = observedControllers.keys.filter { it !in merged.keys }
        for (token in staleTokens) {
            val oldCtrl = observedControllers.remove(token)
            val oldCb = controllerCallbacks.remove(token)
            if (oldCtrl != null && oldCb != null) {
                runCatching { oldCtrl.unregisterCallback(oldCb) }
            }
        }

        // Register callbacks on ALL active controllers so switching apps is instant
        for ((token, ctrl) in merged) {
            if (!observedControllers.containsKey(token)) {
                val cb = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        selectAndPublishBestController()
                    }

                    override fun onMetadataChanged(metadata: MediaMetadata?) {
                        selectAndPublishBestController()
                    }

                    override fun onSessionDestroyed() {
                        refreshAllInternal()
                    }
                }
                observedControllers[token] = ctrl
                controllerCallbacks[token] = cb
                runCatching { ctrl.registerCallback(cb, mainHandler) }
            }
        }

        selectAndPublishBestController()
    }

    private fun selectAndPublishBestController() {
        val candidates = observedControllers.values.toList()
        val chosen = candidates.firstOrNull { ctrl ->
            val st = runCatching { ctrl.playbackState?.state }.getOrNull()
            st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
        } ?: candidates.firstOrNull { ctrl ->
            val meta = runCatching { ctrl.metadata }.getOrNull()
            val token = runCatching { ctrl.sessionToken }.getOrNull()
            val hasMetaTitle = !meta?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() ||
                !meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).isNullOrBlank()
            hasMetaTitle || (token != null && !mediaFallbacks[token]?.title.isNullOrBlank())
        } ?: candidates.firstOrNull { ctrl ->
            val token = runCatching { ctrl.sessionToken }.getOrNull()
            token != null && mediaFallbacks.containsKey(token)
        }

        if (chosen == null) {
            selectedToken = null
            NotificationMediaHub.setActiveMediaController(applicationContext, null, null)
            return
        }

        val chosenToken = runCatching { chosen.sessionToken }.getOrNull()
        val fallback = chosenToken?.let { mediaFallbacks[it] }
        val changed = selectedToken != chosenToken
        selectedToken = chosenToken
        if (changed) {
            NotificationMediaHub.setActiveMediaController(applicationContext, chosen, fallback)
        } else {
            NotificationMediaHub.publishMediaFromController(applicationContext, chosen, fallback)
        }
    }

    private fun stopObservingMedia() {
        for ((token, ctrl) in observedControllers) {
            val cb = controllerCallbacks[token]
            if (cb != null) {
                runCatching { ctrl.unregisterCallback(cb) }
            }
        }
        observedControllers.clear()
        controllerCallbacks.clear()
        selectedToken = null
        mediaFallbacks = emptyMap()
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener) }
        mediaSessionManager = null
    }

    private fun extractMediaToken(extras: Bundle): MediaSession.Token? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable<MediaSession.Token>(Notification.EXTRA_MEDIA_SESSION)
            }
        }.getOrNull()
    }

    private fun extractTitle(extras: Bundle?, notification: Notification): String? = runCatching {
        val primary = extras?.let {
            it.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { s -> s.isNotBlank() }
                ?: it.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.takeIf { s -> s.isNotBlank() }
                ?: it.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString()?.takeIf { s -> s.isNotBlank() }
        }
        if (!primary.isNullOrBlank()) return@runCatching primary
        val pubExtras = notification.publicVersion?.extras
        pubExtras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun extractText(extras: Bundle?, notification: Notification): String? = runCatching {
        if (extras != null) {
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() }?.let { return@runCatching it }
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.takeIf { it.isNotBlank() }?.let { return@runCatching it }

            // MessagingStyle notifications (WhatsApp, Telegram, Messages, Instagram)
            val messages = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    extras.getParcelableArray(Notification.EXTRA_MESSAGES, Parcelable::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                }
            }.getOrNull()
            val lastMsgText = messages?.lastOrNull()?.let { p ->
                (p as? Bundle)?.getCharSequence("text")?.toString()?.takeIf { it.isNotBlank() }
            }
            if (!lastMsgText.isNullOrBlank()) return@runCatching lastMsgText

            // InboxStyle notifications (Gmail, bundled chats)
            val lines = runCatching { extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES) }.getOrNull()
            lines?.lastOrNull { !it.isNullOrBlank() }?.toString()?.let { return@runCatching it }

            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.takeIf { it.isNotBlank() }?.let { return@runCatching it }
        }
        notification.tickerText?.toString()?.takeIf { it.isNotBlank() }?.let { return@runCatching it }
        notification.publicVersion?.extras
            ?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun extractMediaArt(context: Context, notification: Notification, extras: Bundle): Bitmap? {
        val pic = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_PICTURE, Bitmap::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable<Bitmap>(Notification.EXTRA_PICTURE)
            }
        }.getOrNull()
        if (pic != null && !pic.isRecycled) {
            return NotificationMediaHub.toSafeSoftwareBitmap(pic, maxEdge = 512)
        }

        val largeIconObj: Icon? = runCatching { notification.getLargeIcon() }.getOrNull()
        if (largeIconObj != null) {
            val loaded = runCatching { largeIconObj.loadDrawable(context) }.getOrNull()
            if (loaded is BitmapDrawable && loaded.bitmap != null && !loaded.bitmap.isRecycled) {
                return NotificationMediaHub.toSafeSoftwareBitmap(loaded.bitmap, maxEdge = 512)
            } else if (loaded != null) {
                return runCatching {
                    val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    loaded.setBounds(0, 0, 512, 512)
                    loaded.draw(canvas)
                    bmp
                }.getOrNull()
            }
        }
        @Suppress("DEPRECATION")
        return notification.largeIcon?.takeIf { !it.isRecycled }?.let {
            NotificationMediaHub.toSafeSoftwareBitmap(it, maxEdge = 512)
        }
    }

    private fun extractSmallIconBitmap(context: Context, notification: Notification): Bitmap? {
        val iconObj: Icon = runCatching { notification.smallIcon }.getOrNull() ?: return null
        val loaded = runCatching { iconObj.loadDrawable(context) }.getOrNull() ?: return null
        return runCatching {
            val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            loaded.setBounds(12, 12, 84, 84)
            loaded.draw(canvas)
            bmp
        }.getOrNull()
    }
}
