package com.example.system

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.roundToInt

@Immutable
data class SystemWidgetProviderEntry(
    val providerKey: String,
    val info: AppWidgetProviderInfo,
    val label: String,
    val packageName: String,
    val minWidthDp: Int,
    val minHeightDp: Int,
    val spanLabel: String,
    val previewBitmap: ImageBitmap?
)

@Immutable
data class SystemWidgetAppGroup(
    val packageName: String,
    val appLabel: String,
    val appIcon: ImageBitmap?,
    val widgets: List<SystemWidgetProviderEntry>
)

sealed class WidgetBindResult {
    data class Bound(val appWidgetId: Int) : WidgetBindResult()
    data class NeedsPermission(val intent: Intent, val appWidgetId: Int) : WidgetBindResult()
    data object Failed : WidgetBindResult()
}

/**
 * Genuine Android system widget catalog and AppWidgetHost manager.
 * Discovers real installed app widgets via AppWidgetManager.installedProviders
 * (no QUERY_ALL_PACKAGES permission needed on Android 11+) and binds/hosts them
 * safely with lifecycle-gated listening for zero idle battery drain.
 */
object SystemWidgetHost {
    private const val APPWIDGET_HOST_ID = 2701

    @Volatile
    private var hostInstance: AppWidgetHost? = null

    @Volatile
    private var cachedGroups: List<SystemWidgetAppGroup>? = null

    fun getHost(context: Context): AppWidgetHost {
        return hostInstance ?: synchronized(this) {
            hostInstance ?: AppWidgetHost(context.applicationContext, APPWIDGET_HOST_ID).also {
                hostInstance = it
            }
        }
    }

    fun startListening(context: Context) {
        runCatching { getHost(context).startListening() }
    }

    fun stopListening(context: Context) {
        runCatching { getHost(context).stopListening() }
    }

    fun allocateAndTryBind(context: Context, info: AppWidgetProviderInfo): WidgetBindResult {
        val appCtx = context.applicationContext
        val manager = AppWidgetManager.getInstance(appCtx) ?: return WidgetBindResult.Failed
        val host = getHost(appCtx)
        val widgetId = runCatching { host.allocateAppWidgetId() }.getOrElse {
            return WidgetBindResult.Failed
        }

        val bound = runCatching {
            manager.bindAppWidgetIdIfAllowed(widgetId, info.provider)
        }.getOrDefault(false)

        if (bound) {
            return WidgetBindResult.Bound(widgetId)
        }

        val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
        }
        return WidgetBindResult.NeedsPermission(bindIntent, widgetId)
    }

    fun deleteWidgetId(context: Context, appWidgetId: Int) {
        runCatching { getHost(context).deleteAppWidgetId(appWidgetId) }
    }

    fun getProviderInfo(context: Context, appWidgetId: Int): AppWidgetProviderInfo? {
        return runCatching {
            AppWidgetManager.getInstance(context.applicationContext)?.getAppWidgetInfo(appWidgetId)
        }.getOrNull()
    }

    fun invalidateCache() {
        cachedGroups = null
    }

    suspend fun loadInstalledWidgetGroups(context: Context): List<SystemWidgetAppGroup> {
        cachedGroups?.let { if (it.isNotEmpty()) return it }
        return withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            val manager = runCatching { AppWidgetManager.getInstance(appCtx) }.getOrNull()
                ?: return@withContext emptyList()
            val pm = appCtx.packageManager
            val densityDpi = appCtx.resources.displayMetrics.densityDpi.coerceAtLeast(DisplayMetrics.DENSITY_MEDIUM)
            val providers = runCatching { manager.installedProviders }.getOrElse { emptyList() }

            val byPkg = LinkedHashMap<String, MutableList<AppWidgetProviderInfo>>()
            for (info in providers) {
                val pkg = info.provider?.packageName ?: continue
                if (pkg == appCtx.packageName) continue
                byPkg.getOrPut(pkg) { mutableListOf() }.add(info)
            }

            val groups = byPkg.mapNotNull { (pkg, list) ->
                val appLabel = runCatching {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(appInfo).toString()
                }.getOrElse { pkg.substringAfterLast('.') }.trim().ifBlank { pkg }

                val appIcon = runCatching {
                    pm.getApplicationIcon(pkg).toSafeImageBitmap(maxPx = 64)
                }.getOrNull()

                val entries = list.mapNotNull { info ->
                    val provider = info.provider ?: return@mapNotNull null
                    val label = runCatching {
                        info.loadLabel(pm)
                    }.getOrNull().orEmpty().ifBlank { appLabel }

                    val minW = pxToDp(appCtx, info.minWidth).coerceAtLeast(40)
                    val minH = pxToDp(appCtx, info.minHeight).coerceAtLeast(40)
                    val spanW = ceil((minW + 30) / 70.0).toInt().coerceIn(1, 5)
                    val spanH = ceil((minH + 30) / 70.0).toInt().coerceIn(1, 5)

                    val preview = runCatching {
                        info.loadPreviewImage(appCtx, densityDpi)?.toSafeImageBitmap(maxPx = 220)
                    }.getOrNull()

                    SystemWidgetProviderEntry(
                        providerKey = provider.flattenToShortString(),
                        info = info,
                        label = label,
                        packageName = pkg,
                        minWidthDp = minW,
                        minHeightDp = minH,
                        spanLabel = "${spanW}×${spanH}",
                        previewBitmap = preview
                    )
                }.sortedBy { it.label.lowercase() }

                if (entries.isEmpty()) null else SystemWidgetAppGroup(
                    packageName = pkg,
                    appLabel = appLabel,
                    appIcon = appIcon,
                    widgets = entries
                )
            }.sortedBy { it.appLabel.lowercase() }

            if (groups.isNotEmpty()) {
                cachedGroups = groups
            }
            groups
        }
    }

    private fun pxToDp(context: Context, px: Int): Int {
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        return (px / density).roundToInt()
    }

    private fun Drawable.toSafeImageBitmap(maxPx: Int): ImageBitmap? {
        return runCatching {
            if (this is BitmapDrawable && bitmap != null && !bitmap.isRecycled) {
                val src = bitmap
                val scale = minOf(1f, maxPx.toFloat() / maxOf(src.width, src.height).coerceAtLeast(1))
                val out = if (scale < 0.99f) {
                    Bitmap.createScaledBitmap(
                        src,
                        (src.width * scale).roundToInt().coerceAtLeast(1),
                        (src.height * scale).roundToInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    src
                }
                return out.asImageBitmap()
            }
            val rawW = intrinsicWidth.takeIf { it > 0 } ?: maxPx
            val rawH = intrinsicHeight.takeIf { it > 0 } ?: maxPx
            val scale = minOf(1f, maxPx.toFloat() / maxOf(rawW, rawH).coerceAtLeast(1))
            val w = (rawW * scale).roundToInt().coerceIn(1, maxPx)
            val h = (rawH * scale).roundToInt().coerceIn(1, maxPx)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            setBounds(0, 0, w, h)
            draw(canvas)
            bmp.asImageBitmap()
        }.getOrNull()
    }
}

@Composable
fun SystemAppWidgetHostContainer(
    appWidgetId: Int,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val container = FrameLayout(ctx)
            val info = SystemWidgetHost.getProviderInfo(ctx, appWidgetId)
            if (info != null) {
                runCatching {
                    val hostView: AppWidgetHostView =
                        SystemWidgetHost.getHost(ctx).createView(ctx, appWidgetId, info)
                    hostView.setAppWidget(appWidgetId, info)
                    val opts = Bundle().apply {
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160)
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 64)
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 380)
                        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160)
                    }
                    runCatching { hostView.updateAppWidgetOptions(opts) }
                    container.addView(
                        hostView,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            }
            container
        },
        update = { container ->
            if (container.childCount == 0) {
                val ctx = container.context
                val info = SystemWidgetHost.getProviderInfo(ctx, appWidgetId)
                if (info != null) {
                    runCatching {
                        val hostView = SystemWidgetHost.getHost(ctx).createView(ctx, appWidgetId, info)
                        hostView.setAppWidget(appWidgetId, info)
                        container.addView(
                            hostView,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                }
            }
        }
    )
}
