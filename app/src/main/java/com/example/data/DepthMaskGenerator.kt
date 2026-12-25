package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.example.model.LockScreenProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Real on-device, zero-battery-overhead depth mask generator for custom wallpapers and presets.
 * Analyzes a compact thumbnail ONCE on Dispatchers.IO:
 * - Estimates upper sky/background RGB & noise profile (handling pure black, bright misty sky,
 *   blue clouds, night starfields, and studio backgrounds)
 * - Detects sustained foreground ridge contours column by column using color distance,
 *   vertical edge gradient, and chroma/saturation contrast
 * - Applies multi-pass horizontal smoothing and anti-aliased soft feathering
 * - Caches preset masks once per preset ID and cleans up stale custom photo masks
 */
object DepthMaskGenerator {
    private const val MAX_ANALYSIS_EDGE = 280
    const val PRESET_MASK_VERSION = "v4"

    fun cachedPresetMaskFile(context: Context, presetId: String): File {
        val dir = CustomWallpaperStore.wallpaperDir(context.applicationContext)
        return File(dir, "mask_preset_${presetId}_$PRESET_MASK_VERSION.png")
    }

    suspend fun generateDepthMaskForProfile(
        context: Context,
        profile: LockScreenProfile
    ): String? = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val dir = CustomWallpaperStore.wallpaperDir(appCtx)
        val isPresetOnly = profile.customPhotoUri.isNullOrBlank()

        // Reuse cached preset depth mask if already generated on-device
        if (isPresetOnly) {
            val cachedFile = cachedPresetMaskFile(appCtx, profile.preset.id)
            if (cachedFile.exists() && cachedFile.length() > 128L) {
                return@withContext Uri.fromFile(cachedFile).toString()
            }
        }

        var src: Bitmap? = null
        var scaled: Bitmap? = null
        var maskBmp: Bitmap? = null
        try {
            src = CustomWallpaperStore.decodeSafeWallpaperBitmap(
                context = appCtx,
                profile = profile,
                maxEdgePx = 420,
                preferRgb565 = true
            ) ?: return@withContext null

            // Preserve TRUE source aspect ratio so mask maps 1:1 with ContentScale.Crop on every display!
            val longest = max(src.width, src.height).coerceAtLeast(1)
            val ratio = (MAX_ANALYSIS_EDGE.toFloat() / longest.toFloat()).coerceAtMost(1f)
            val analysisW = (src.width * ratio).toInt().coerceAtLeast(48)
            val analysisH = (src.height * ratio).toInt().coerceAtLeast(48)

            scaled = Bitmap.createScaledBitmap(src, analysisW, analysisH, true)
            val pixels = IntArray(analysisW * analysisH)
            scaled.getPixels(pixels, 0, analysisW, 0, 0, analysisW, analysisH)

            // 1. Sample upper sky/background band (top 14% of image) for mean RGB, chroma & noise
            val sampleRows = (analysisH * 0.14f).toInt().coerceAtLeast(8)
            var sumR = 0.0
            var sumG = 0.0
            var sumB = 0.0
            var count = 0
            for (y in 0 until sampleRows) {
                val rowOff = y * analysisW
                for (x in 0 until analysisW step 2) {
                    val c = pixels[rowOff + x]
                    sumR += Color.red(c)
                    sumG += Color.green(c)
                    sumB += Color.blue(c)
                    count++
                }
            }
            val bgR = (sumR / count.coerceAtLeast(1)).toFloat()
            val bgG = (sumG / count.coerceAtLeast(1)).toFloat()
            val bgB = (sumB / count.coerceAtLeast(1)).toFloat()
            val bgLuma = 0.299f * bgR + 0.587f * bgG + 0.114f * bgB

            var varSum = 0.0
            for (y in 0 until sampleRows) {
                val rowOff = y * analysisW
                for (x in 0 until analysisW step 2) {
                    val c = pixels[rowOff + x]
                    val dr = Color.red(c) - bgR
                    val dg = Color.green(c) - bgG
                    val db = Color.blue(c) - bgB
                    varSum += sqrt(dr * dr + dg * dg + db * db)
                }
            }
            val avgNoise = (varSum / count.coerceAtLeast(1)).toFloat()

            // Adaptive thresholds: tighter on clean black/solid skies, tolerant of clouds/stars
            val isVeryDarkBg = bgLuma < 18f && avgNoise < 18f
            val colorThreshold = when {
                isVeryDarkBg -> 22f
                else -> (avgNoise * 1.90f + 26f).coerceIn(28f, 92f)
            }
            val edgeThreshold = if (isVeryDarkBg) 16f else 25f
            val streakRequired = if (isVeryDarkBg) 3 else 5

            // 2. Scan downward per column from 14% to 84% height for the first sustained foreground ridge
            val rawRidge = FloatArray(analysisW)
            val startY = (analysisH * 0.14f).toInt()
            val maxY = (analysisH * 0.84f).toInt()
            for (x in 0 until analysisW) {
                var foundY = maxY.toFloat()
                var streak = 0
                for (y in startY until maxY) {
                    val c = pixels[y * analysisW + x]
                    val prev = pixels[(y - 2).coerceAtLeast(0) * analysisW + x]
                    val r = Color.red(c).toFloat()
                    val g = Color.green(c).toFloat()
                    val b = Color.blue(c).toFloat()
                    val dr = r - bgR
                    val dg = g - bgG
                    val db = b - bgB
                    val distBg = sqrt(dr * dr + dg * dg + db * db)

                    val er = abs(r - Color.red(prev))
                    val eg = abs(g - Color.green(prev))
                    val eb = abs(b - Color.blue(prev))
                    val edgeStrength = (er + eg + eb) / 3f

                    // Ignore wispy white clouds against bright blue sky when luminance is high & low saturation
                    val maxCh = max(r, max(g, b))
                    val minCh = min(r, min(g, b))
                    val sat = if (maxCh > 1f) (maxCh - minCh) / maxCh else 0f
                    val isBrightCloud = (bgB > bgR + 28f) && (r > 190f && g > 195f && b > 205f) && sat < 0.22f

                    val isForeground = !isBrightCloud && (distBg > colorThreshold || edgeStrength > edgeThreshold)
                    if (isForeground) {
                        streak++
                        if (streak >= streakRequired) {
                            foundY = (y - (streakRequired - 1)).toFloat()
                            break
                        }
                    } else {
                        streak = 0
                    }
                }
                rawRidge[x] = foundY
            }

            // 3. Multi-pass smoothing for clean silk/peak/subject silhouettes without noisy spikes
            val smooth1 = smoothArray(rawRidge, radius = 3)
            val smoothRidge = smoothArray(smooth1, radius = 2)

            // 4. Render crisp anti-aliased alpha mask (above ridge transparent, below opaque)
            val maskPixels = IntArray(analysisW * analysisH)
            val feather = if (isVeryDarkBg) 2.2f else 2.8f
            for (y in 0 until analysisH) {
                val rowOff = y * analysisW
                for (x in 0 until analysisW) {
                    val ridgeY = smoothRidge[x]
                    val delta = y - ridgeY
                    val alpha = when {
                        delta <= -feather -> 0
                        delta >= feather -> 255
                        else -> (((delta + feather) / (2f * feather)) * 255f).toInt().coerceIn(0, 255)
                    }
                    maskPixels[rowOff + x] = Color.argb(alpha, 255, 255, 255)
                }
            }

            maskBmp = Bitmap.createBitmap(analysisW, analysisH, Bitmap.Config.ARGB_8888)
            maskBmp.setPixels(maskPixels, 0, analysisW, 0, 0, analysisW, analysisH)

            val maskFile = if (isPresetOnly) {
                // Remove older versioned masks for this preset
                dir.listFiles()?.forEach { f ->
                    if (f.name.startsWith("mask_preset_${profile.preset.id}_") && !f.name.endsWith("_$PRESET_MASK_VERSION.png")) {
                        runCatching { f.delete() }
                    }
                }
                File(dir, "mask_preset_${profile.preset.id}_$PRESET_MASK_VERSION.png")
            } else {
                val next = File(dir, "mask_${profile.id}_${System.currentTimeMillis()}.png")
                dir.listFiles()?.forEach { f ->
                    if (f.name.startsWith("mask_${profile.id}_") && f.name != next.name) {
                        runCatching { f.delete() }
                    }
                }
                next
            }

            FileOutputStream(maskFile).use { out ->
                if (!maskBmp.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    maskFile.delete()
                    return@withContext null
                }
                out.flush()
            }
            Uri.fromFile(maskFile).toString()
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Throwable) {
            null
        } finally {
            if (maskBmp != null && !maskBmp.isRecycled) maskBmp.recycle()
            if (scaled != null && scaled !== src && !scaled.isRecycled) scaled.recycle()
            if (src != null && !src.isRecycled) src.recycle()
        }
    }

    private fun smoothArray(input: FloatArray, radius: Int): FloatArray {
        val n = input.size
        val out = FloatArray(n)
        for (i in 0 until n) {
            var sum = 0f
            var cnt = 0
            val lo = max(0, i - radius)
            val hi = min(n - 1, i + radius)
            for (j in lo..hi) {
                sum += input[j]
                cnt++
            }
            out[i] = sum / cnt.coerceAtLeast(1)
        }
        return out
    }
}
