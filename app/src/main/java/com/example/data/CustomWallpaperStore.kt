package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.LruCache
import com.example.model.BackdropTone
import com.example.model.LockScreenProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Permanent app-private storage for user-selected wallpapers of ANY format
 * (JPEG, PNG, WebP, HEIC, HEIF, AVIF, UltraHDR, BMP, GIF, etc.) from any gallery/cloud/file provider.
 *
 * Copies the incoming stream ONCE to a local temp file before decoding so one-shot ContentProvider
 * streams never fail on a second openInputStream() call. Uses ImageDecoder on API 28+ (native
 * HEIC/HEIF/AVIF/UltraHDR + automatic EXIF orientation) with BitmapFactory & RGB_565 fallbacks.
 */
object CustomWallpaperStore {
    private const val WALLPAPER_DIR = "wallpapers"
    private const val MAX_WALLPAPER_EDGE_PX = 2160
    private const val JPEG_QUALITY = 92

    // Tiny cached softly-blurred wallpaper bitmaps for real Liquid Glass refraction (max 2, ~45 KB each in RGB_565)
    private val refractedCache = object : LruCache<String, Bitmap>(2) {}

    fun trimCaches(clearAll: Boolean) {
        if (clearAll) {
            refractedCache.evictAll()
        } else {
            refractedCache.trimToSize(1)
        }
    }

    fun wallpaperDir(context: Context): File =
        File(context.applicationContext.filesDir, WALLPAPER_DIR).apply {
            if (!exists()) mkdirs()
        }

    fun resolveLocalFile(uriString: String?): File? {
        if (uriString.isNullOrBlank()) return null
        val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        val candidate = when (parsed.scheme) {
            "file" -> parsed.path?.let { File(it) }
            null -> File(uriString)
            else -> null
        }
        return candidate?.takeIf { it.exists() && it.isFile && it.length() > 0L }
    }

    suspend fun importPhotoToAppStorage(context: Context, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            val appCtx = context.applicationContext
            val dir = wallpaperDir(appCtx)
            val rawTemp = File(dir, "import_${UUID.randomUUID()}.raw")
            var decoded: Bitmap? = null
            var rotated: Bitmap? = null
            var destFile: File? = null
            try {
                // Best-effort persistable permission (some providers throw SecurityException — ignore safely)
                runCatching {
                    appCtx.contentResolver.takePersistableUriPermission(
                        sourceUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }

                // 1. Copy stream ONCE to local temp file (supports cloud, Google Photos, Photo Picker, file://)
                val copied = copyUriToTempFile(appCtx, sourceUri, rawTemp)
                if (!copied || !rawTemp.exists() || rawTemp.length() <= 0L) {
                    return@withContext null
                }

                // 2. Decode using every reliable Android strategy:
                //    a) ImageDecoder on API 28+ (HEIC, HEIF, AVIF, WebP, PNG, JPEG, GIF, BMP, UltraHDR + auto EXIF)
                //    b) BitmapFactory ARGB_8888 (downsampled safely) + manual EXIF rotation
                //    c) BitmapFactory RGB_565 lower-res fallback if memory is tight
                val (bitmap, exifHandled) = decodeAnyImageFile(rawTemp, MAX_WALLPAPER_EDGE_PX)
                    ?: decodeAnyImageUriDirect(appCtx, sourceUri, MAX_WALLPAPER_EDGE_PX)
                    ?: return@withContext null

                decoded = bitmap

                val softwareBmp = ensureSoftwareBitmap(decoded)
                if (softwareBmp !== decoded) {
                    decoded.recycle()
                    decoded = softwareBmp
                }

                rotated = if (exifHandled) {
                    decoded
                } else {
                    val orientation = readExifOrientation(rawTemp)
                    applyExifRotation(decoded, orientation)
                }

                // 3. Preserve alpha for PNG/cutouts, otherwise save crisp high-quality JPEG atomically
                val saveAsPng = rotated.hasAlpha()
                val ext = if (saveAsPng) "png" else "jpg"
                destFile = File(dir, "custom_${UUID.randomUUID()}.$ext")
                val tmpOut = File(dir, "${destFile.name}.tmp")
                FileOutputStream(tmpOut).use { out ->
                    val format = if (saveAsPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                    val quality = if (saveAsPng) 100 else JPEG_QUALITY
                    if (!rotated.compress(format, quality, out)) {
                        tmpOut.delete()
                        return@withContext null
                    }
                    out.flush()
                }
                if (!tmpOut.renameTo(destFile)) {
                    tmpOut.copyTo(destFile, overwrite = true)
                    tmpOut.delete()
                }
                Uri.fromFile(destFile).toString()
            } catch (_: OutOfMemoryError) {
                runCatching { destFile?.delete() }
                null
            } catch (_: Throwable) {
                runCatching { destFile?.delete() }
                null
            } finally {
                runCatching { rawTemp.delete() }
                if (rotated != null && rotated !== decoded && !rotated.isRecycled) {
                    rotated.recycle()
                }
                if (decoded != null && !decoded.isRecycled) {
                    decoded.recycle()
                }
            }
        }

    private fun copyUriToTempFile(context: Context, uri: Uri, dest: File): Boolean {
        // Primary: ContentResolver.openInputStream (handles content://, file://, android.resource://)
        val okStream = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        total += read
                    }
                    output.flush()
                    total > 0L
                }
            } ?: false
        }.getOrDefault(false)
        if (okStream) return true

        // Secondary: openAssetFileDescriptor (works for some virtual/cloud gallery providers)
        val okAfd = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.createInputStream().use { input ->
                    FileOutputStream(dest).use { output ->
                        val copied = input.copyTo(output)
                        output.flush()
                        copied > 0L
                    }
                }
            } ?: false
        }.getOrDefault(false)
        if (okAfd) return true

        // Tertiary: openFileDescriptor
        val okPfd = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input ->
                    FileOutputStream(dest).use { output ->
                        val copied = input.copyTo(output)
                        output.flush()
                        copied > 0L
                    }
                }
            } ?: false
        }.getOrDefault(false)
        if (okPfd) return true

        // Final fallback: direct file path if uri is a raw file path
        return runCatching {
            val local = resolveLocalFile(uri.toString()) ?: return@runCatching false
            local.copyTo(dest, overwrite = true)
            dest.length() > 0L
        }.getOrDefault(false)
    }

    /** Returns Pair(bitmap, exifAlreadyApplied). */
    private fun decodeAnyImageFile(file: File, maxEdgePx: Int): Pair<Bitmap, Boolean>? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val viaImageDecoder = runCatching {
                val source = ImageDecoder.createSource(file)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > maxEdgePx && longest > 0) {
                        val scale = maxEdgePx.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
            if (viaImageDecoder != null && viaImageDecoder.width > 0 && viaImageDecoder.height > 0) {
                return viaImageDecoder to true
            }
        }

        // BitmapFactory ARGB_8888 fallback
        val viaFactory = decodeSampledFromPath(file.absolutePath, maxEdgePx, Bitmap.Config.ARGB_8888)
        if (viaFactory != null) return viaFactory to false

        // Lower-memory RGB_565 fallback (handles huge 108MP–200MP photos on RAM-limited devices)
        val viaLowMem = decodeSampledFromPath(file.absolutePath, 1440, Bitmap.Config.RGB_565)
        if (viaLowMem != null) return viaLowMem to false

        return null
    }

    private fun decodeAnyImageUriDirect(context: Context, uri: Uri, maxEdgePx: Int): Pair<Bitmap, Boolean>? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val viaImageDecoder = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val longest = max(info.size.width, info.size.height)
                    if (longest > maxEdgePx && longest > 0) {
                        val scale = maxEdgePx.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).roundToInt().coerceAtLeast(1),
                            (info.size.height * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
            if (viaImageDecoder != null && viaImageDecoder.width > 0 && viaImageDecoder.height > 0) {
                return viaImageDecoder to true
            }
        }
        val viaUri = decodeSampledFromUri(context, uri, maxEdgePx)
        return viaUri?.let { it to false }
    }

    private fun ensureSoftwareBitmap(src: Bitmap): Bitmap {
        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && src.config == Bitmap.Config.HARDWARE
        if (!isHardware) return src
        return runCatching { src.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: src
    }

    private fun readExifOrientation(file: File): Int {
        return runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    }

    fun decodeSafeWallpaperBitmap(
        context: Context,
        profile: LockScreenProfile,
        maxEdgePx: Int = MAX_WALLPAPER_EDGE_PX,
        preferRgb565: Boolean = false
    ): Bitmap? {
        val appCtx = context.applicationContext
        val uriStr = profile.customPhotoUri
        if (!uriStr.isNullOrBlank()) {
            val localFile = resolveLocalFile(uriStr)
            if (localFile != null) {
                val pair = decodeAnyImageFile(localFile, maxEdgePx)
                if (pair != null) {
                    val bmp = pair.first
                    return if (pair.second) bmp else applyExifRotation(bmp, readExifOrientation(localFile))
                }
            } else {
                val parsed = runCatching { Uri.parse(uriStr) }.getOrNull()
                if (parsed != null) {
                    val pair = decodeAnyImageUriDirect(appCtx, parsed, maxEdgePx)
                    if (pair != null) return pair.first
                }
            }
        }
        return decodeSampledFromResource(appCtx, profile.preset.drawableRes, maxEdgePx, preferRgb565)
    }

    /**
     * Generates (once on IO, then caches in memory) a softly blurred, subtly vibrancy-boosted
     * miniature backdrop bitmap used by every Liquid Glass surface to show real optical
     * wallpaper refraction with ZERO ongoing CPU/GPU/battery cost.
     */
    suspend fun getOrBuildRefractedWallpaper(
        context: Context,
        profile: LockScreenProfile
    ): Bitmap? = withContext(Dispatchers.IO) {
        val key = "${profile.customPhotoUri ?: profile.presetId}|${profile.backdropTone.id}"
        refractedCache.get(key)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        var src: Bitmap? = null
        var small: Bitmap? = null
        try {
            src = decodeSafeWallpaperBitmap(context.applicationContext, profile, maxEdgePx = 220, preferRgb565 = true)
                ?: return@withContext null
            val targetW = 108
            val aspect = (src.height.toFloat() / src.width.coerceAtLeast(1).toFloat()).coerceIn(0.6f, 2.6f)
            val targetH = (targetW * aspect).roundToInt().coerceIn(72, 260)
            small = Bitmap.createScaledBitmap(src, targetW, targetH, true)

            // Fast optical saturation + soft Gaussian-like stack blur (gives true Apple Liquid Glass color bleed!)
            val blurred = fastBoxBlur(small, radius = 7, passes = 2)
            val vibrant = applyGlassVibrancyAndTone(blurred, profile.backdropTone)
            if (vibrant !== blurred && !blurred.isRecycled) blurred.recycle()

            refractedCache.put(key, vibrant)
            vibrant
        } catch (_: Throwable) {
            null
        } finally {
            if (small != null && small !== src && !small.isRecycled) small.recycle()
            if (src != null && !src.isRecycled) src.recycle()
        }
    }

    private fun applyGlassVibrancyAndTone(src: Bitmap, tone: BackdropTone): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.RGB_565)
        val canvas = android.graphics.Canvas(out)
        val cm = ColorMatrix().apply { setSaturation(1.38f) }
        val lift = ColorMatrix(
            floatArrayOf(
                1.08f, 0f, 0f, 0f, 10f,
                0f, 1.08f, 0f, 0f, 10f,
                0f, 0f, 1.12f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(lift)
        when (tone) {
            BackdropTone.NATURAL -> Unit
            BackdropTone.WARM_BRONZE -> cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1.06f, 0f, 0f, 0f, 6f,
                        0f, 0.97f, 0f, 0f, 0f,
                        0f, 0f, 0.88f, 0f, -4f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            BackdropTone.DEEP_PLUM -> cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        0.96f, 0f, 0f, 0f, 4f,
                        0f, 0.86f, 0f, 0f, -2f,
                        0f, 0f, 1.12f, 0f, 10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            BackdropTone.COOL_SLATE -> cm.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        0.90f, 0f, 0f, 0f, -2f,
                        0f, 0.97f, 0f, 0f, 3f,
                        0f, 0f, 1.14f, 0f, 10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /** Multi-pass separable sliding-window box blur approximates a smooth Gaussian kernel in O(W*H). */
    private fun fastBoxBlur(src: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 4 || h < 4) return src
        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && src.config == Bitmap.Config.HARDWARE
        if (isHardware) {
            val soft = runCatching { src.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return src
            return fastBoxBlur(soft, radius, passes).also {
                if (it !== soft && !soft.isRecycled) soft.recycle()
            }
        }
        val safeRadius = radius.coerceIn(1, (min(w, h) / 2 - 1).coerceAtLeast(1))
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        val div = safeRadius * 2 + 1

        repeat(passes) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (dx in -safeRadius..safeRadius) {
                    val c = pix[rowOff + dx.coerceIn(0, w - 1)]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (x in 0 until w) {
                    tmp[rowOff + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                    val outIdx = (x - safeRadius).coerceIn(0, w - 1)
                    val inIdx = (x + safeRadius + 1).coerceIn(0, w - 1)
                    val cOut = pix[rowOff + outIdx]
                    val cIn = pix[rowOff + inIdx]
                    rSum += ((cIn shr 16) and 0xFF) - ((cOut shr 16) and 0xFF)
                    gSum += ((cIn shr 8) and 0xFF) - ((cOut shr 8) and 0xFF)
                    bSum += (cIn and 0xFF) - (cOut and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (dy in -safeRadius..safeRadius) {
                    val c = tmp[dy.coerceIn(0, h - 1) * w + x]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (y in 0 until h) {
                    pix[y * w + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                    val outIdx = (y - safeRadius).coerceIn(0, h - 1)
                    val inIdx = (y + safeRadius + 1).coerceIn(0, h - 1)
                    val cOut = tmp[outIdx * w + x]
                    val cIn = tmp[inIdx * w + x]
                    rSum += ((cIn shr 16) and 0xFF) - ((cOut shr 16) and 0xFF)
                    gSum += ((cIn shr 8) and 0xFF) - ((cOut shr 8) and 0xFF)
                    bSum += (cIn and 0xFF) - (cOut and 0xFF)
                }
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun decodeSampledFromPath(
        path: String,
        maxEdgePx: Int,
        config: Bitmap.Config
    ): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxEdgePx)
                inPreferredConfig = config
            }
            BitmapFactory.decodeFile(path, opts)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeSampledFromUri(context: Context, uri: Uri, maxEdgePx: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return null
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxEdgePx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeSampledFromResource(
        context: Context,
        resId: Int,
        maxEdgePx: Int,
        preferRgb565: Boolean = false
    ): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                inScaled = false
            }
            BitmapFactory.decodeResource(context.resources, resId, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxEdgePx)
                inPreferredConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
                inScaled = false
            }
            BitmapFactory.decodeResource(context.resources, resId, opts)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxEdgePx: Int): Int {
        var inSampleSize = 1
        val maxSide = max(width, height)
        if (maxSide > maxEdgePx) {
            while ((maxSide / inSampleSize) > maxEdgePx) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: OutOfMemoryError) {
            bitmap
        }
    }
}
