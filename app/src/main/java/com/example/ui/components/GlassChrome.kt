package com.example.ui.components

import androidx.core.net.toUri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.CustomWallpaperStore
import com.example.model.BackdropTone
import com.example.model.GlassAppearanceMode
import com.example.model.LiveDeviceTelemetry
import com.example.model.LockScreenProfile
import com.example.model.LockWidgetType
import com.example.model.PresetWallpaper
import com.example.model.ShortcutAction
import com.example.system.ThermalPowerMode
import com.example.system.rememberSpatialParallaxOffset
import com.example.system.rememberThermalPowerMode
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.OutfitFont
import com.example.ui.theme.SwatchRosePearl
import kotlin.math.roundToInt

@Stable
data class RefractedWallpaperBackdrop(
    val image: ImageBitmap,
    val rootBounds: Rect
)

@Stable
data class LiquidGlassAppearance(
    val mode: GlassAppearanceMode = GlassAppearanceMode.CLEAR,
    val clarity: Float = 0.34f,
    val tintColor: Color = Color(0xFFF4DCE2)
)

val LocalRefractedWallpaper = compositionLocalOf<RefractedWallpaperBackdrop?> { null }
val LocalLiquidGlassAppearance = compositionLocalOf { LiquidGlassAppearance() }

/**
 * Genuine optical iOS 27 Liquid Glass surface modifier:
 * 1) Samples the REAL softly-blurred wallpaper slice behind this exact control's screen coordinates
 *    with a subtle 1.08x convex-lens refraction zoom (computed once on IO -> 0% ongoing battery drain).
 * 2) Adds crystal-clear translucent meniscus wash (no flat gray sludge).
 * 3) Renders thick 3D inner dome shading + curved prismatic chromatic dispersion rim following the
 *    EXACT shape outline (cyan-white top-left entrance, faint rose-pearl bottom-right exit).
 */
fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    tintColor: Color = Color.White,
    darkFrost: Boolean = false,
    fillOpacity: Float = if (darkFrost) 0.28f else 0.16f,
    borderOpacity: Float = 0.78f,
    cornerRadiusHint: Dp = 24.dp,
    borderWidth: Dp = 1.dp,
    drawTopArc: Boolean = true
): Modifier = composed {
    val backdrop = LocalRefractedWallpaper.current
    val appearance = LocalLiquidGlassAppearance.current
    var myBounds by remember { mutableStateOf<Rect?>(null) }

    val clarity = appearance.clarity.coerceIn(0f, 1f)
    val effectiveDarkFrost = when (appearance.mode) {
        GlassAppearanceMode.SUPER_DARK -> true
        GlassAppearanceMode.SUPER_LIGHT -> false
        else -> darkFrost
    }
    val effectiveTint = when (appearance.mode) {
        GlassAppearanceMode.TINTED -> appearance.tintColor
        GlassAppearanceMode.SUPER_LIGHT -> Color(0xFFF9FBFF)
        GlassAppearanceMode.SUPER_DARK -> Color(0xFF1A1726)
        GlassAppearanceMode.CLEAR -> tintColor
    }
    // Scale optical translucency smoothly from the user's continuous iOS 27 Liquid Glass slider!
    val scaledFill = (fillOpacity + (clarity - 0.34f) * 0.42f).coerceIn(0.06f, 0.72f)
    val scaledBorder = (borderOpacity + (clarity - 0.34f) * 0.16f).coerceIn(0.45f, 0.98f)
    val backdropAlpha = (1f - clarity * 0.38f).coerceIn(0.55f, 0.98f)

    this
        .shadow(
            elevation = if (effectiveDarkFrost) 10.dp else 6.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (appearance.mode == GlassAppearanceMode.SUPER_LIGHT) 0.22f else 0.36f),
            spotColor = Color.Black.copy(alpha = if (appearance.mode == GlassAppearanceMode.SUPER_LIGHT) 0.18f else 0.30f),
            clip = false
        )
        .onGloballyPositioned { coords ->
            val r = coords.boundsInRoot()
            if (r.width > 1f && r.height > 1f) {
                val prev = myBounds
                if (prev == null ||
                    kotlin.math.abs(prev.left - r.left) > 1f ||
                    kotlin.math.abs(prev.top - r.top) > 1f ||
                    kotlin.math.abs(prev.width - r.width) > 1f ||
                    kotlin.math.abs(prev.height - r.height) > 1f
                ) {
                    myBounds = r
                }
            }
        }
        .clip(shape)
        .drawWithContent {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) {
                drawContent()
                return@drawWithContent
            }

            // 1. REAL wallpaper refraction slice behind this exact glass droplet!
            val bounds = myBounds
            val ref = backdrop
            if (ref != null && bounds != null && ref.rootBounds.width > 4f && ref.rootBounds.height > 4f) {
                val imgW = ref.image.width.toFloat()
                val imgH = ref.image.height.toFloat()
                val rootW = ref.rootBounds.width
                val rootH = ref.rootBounds.height

                // Match ContentScale.Crop exactly
                val imgAspect = imgW / imgH.coerceAtLeast(1f)
                val rootAspect = rootW / rootH.coerceAtLeast(1f)
                val cropW: Float
                val cropH: Float
                val cropX: Float
                val cropY: Float
                if (imgAspect > rootAspect) {
                    cropH = imgH
                    cropW = imgH * rootAspect
                    cropX = (imgW - cropW) / 2f
                    cropY = 0f
                } else {
                    cropW = imgW
                    cropH = imgW / rootAspect
                    cropX = 0f
                    cropY = (imgH - cropH) / 2f
                }

                // Project this control's bounds onto the wallpaper crop rect
                val relL = ((bounds.left - ref.rootBounds.left) / rootW).coerceIn(0f, 1f)
                val relT = ((bounds.top - ref.rootBounds.top) / rootH).coerceIn(0f, 1f)
                val relR = ((bounds.right - ref.rootBounds.left) / rootW).coerceIn(0f, 1f)
                val relB = ((bounds.bottom - ref.rootBounds.top) / rootH).coerceIn(0f, 1f)

                val centerSrcX = cropX + ((relL + relR) * 0.5f) * cropW
                val centerSrcY = cropY + ((relT + relB) * 0.5f) * cropH
                // 1.09x convex lens magnification makes the wallpaper visibly bend like liquid glass!
                val zoom = 1.09f
                val srcW = ((relR - relL) * cropW / zoom).coerceAtLeast(4f)
                val srcH = ((relB - relT) * cropH / zoom).coerceAtLeast(4f)
                val srcLeft = (centerSrcX - srcW * 0.5f).coerceIn(0f, (imgW - srcW).coerceAtLeast(0f))
                val srcTop = (centerSrcY - srcH * 0.5f).coerceIn(0f, (imgH - srcH).coerceAtLeast(0f))

                val srcLeftI = srcLeft.roundToInt().coerceIn(0, (ref.image.width - 1).coerceAtLeast(0))
                val srcTopI = srcTop.roundToInt().coerceIn(0, (ref.image.height - 1).coerceAtLeast(0))
                val srcWI = srcW.roundToInt().coerceIn(1, (ref.image.width - srcLeftI).coerceAtLeast(1))
                val srcHI = srcH.roundToInt().coerceIn(1, (ref.image.height - srcTopI).coerceAtLeast(1))

                drawImage(
                    image = ref.image,
                    srcOffset = IntOffset(srcLeftI, srcTopI),
                    srcSize = IntSize(srcWI, srcHI),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
                    alpha = backdropAlpha
                )
            }

            // 2. Optical liquid glass body tint driven by iOS 27 GlassAppearanceMode & Frost slider
            drawRect(
                brush = when (appearance.mode) {
                    GlassAppearanceMode.SUPER_LIGHT -> Brush.verticalGradient(
                        0f to Color.White.copy(alpha = (scaledFill * 1.48f).coerceAtMost(0.54f)),
                        0.34f to Color(0xFFF3F6FF).copy(alpha = (scaledFill * 0.92f).coerceAtMost(0.36f)),
                        0.76f to Color(0xFFDCE5F8).copy(alpha = (scaledFill * 0.85f).coerceAtMost(0.32f)),
                        1f to Color.White.copy(alpha = (scaledFill * 1.15f).coerceAtMost(0.42f))
                    )
                    GlassAppearanceMode.SUPER_DARK -> Brush.verticalGradient(
                        0f to Color.White.copy(alpha = (scaledFill * 0.34f).coerceAtMost(0.16f)),
                        0.18f to Color(0xFF14121D).copy(alpha = (scaledFill * 1.38f).coerceAtMost(0.66f)),
                        0.78f to Color(0xFF0A0812).copy(alpha = (scaledFill * 1.56f).coerceAtMost(0.76f)),
                        1f to Color(0xFFBBD2FF).copy(alpha = (scaledFill * 0.28f).coerceAtMost(0.16f))
                    )
                    GlassAppearanceMode.TINTED -> Brush.verticalGradient(
                        0f to effectiveTint.copy(alpha = (scaledFill * 1.36f).coerceAtMost(0.44f)),
                        0.32f to effectiveTint.copy(alpha = (scaledFill * 0.62f).coerceAtMost(0.24f)),
                        0.76f to Color(0xFF171422).copy(alpha = (scaledFill * 0.68f).coerceAtMost(0.28f)),
                        1f to effectiveTint.copy(alpha = (scaledFill * 0.96f).coerceAtMost(0.30f))
                    )
                    GlassAppearanceMode.CLEAR -> if (effectiveDarkFrost) {
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = (scaledFill * 0.56f).coerceAtMost(0.24f)),
                            0.18f to Color(0xFF1F1C2C).copy(alpha = (scaledFill * 1.10f).coerceAtMost(0.46f)),
                            0.72f to Color(0xFF12101D).copy(alpha = (scaledFill * 1.38f).coerceAtMost(0.58f)),
                            1f to Color(0xFFBBD2FF).copy(alpha = (scaledFill * 0.34f).coerceAtMost(0.16f))
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to effectiveTint.copy(alpha = (scaledFill * 1.32f).coerceAtMost(0.32f)),
                            0.26f to effectiveTint.copy(alpha = (scaledFill * 0.42f).coerceAtMost(0.12f)),
                            0.72f to Color(0xFF181526).copy(alpha = (scaledFill * 0.48f).coerceAtMost(0.16f)),
                            1f to Color(0xFFD6E4FF).copy(alpha = (scaledFill * 0.68f).coerceAtMost(0.18f))
                        )
                    }
                }
            )

            // 3. Soft diagonal liquid glare ribbon (subtle organic sheen across upper-left lens curvature)
            if (drawTopArc) {
                drawRect(
                    brush = Brush.linearGradient(
                        0f to Color.White.copy(alpha = if (effectiveDarkFrost) 0.14f else 0.26f),
                        0.34f to Color.White.copy(alpha = 0.04f),
                        0.68f to Color.Transparent,
                        1f to Color(0xFFFFDCEB).copy(alpha = if (effectiveDarkFrost) 0.05f else 0.10f),
                        start = Offset.Zero,
                        end = Offset(w * 0.85f, h * 0.90f)
                    )
                )
            }

            // 4. Actual foreground icons / text / album art
            drawContent()

            // 5. Curved inner 3D glass thickness bevel (follows exact circle / pill / squircle shape!)
            val outerStrokePx = borderWidth.toPx().coerceAtLeast(1f)
            val outline = shape.createOutline(size, layoutDirection, this)
            if (drawTopArc) {
                inset(horizontal = outerStrokePx * 1.45f, vertical = outerStrokePx * 1.45f) {
                    val innerOutline = shape.createOutline(size, layoutDirection, this)
                    drawOutline(
                        outline = innerOutline,
                        brush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = scaledBorder * 0.56f),
                            0.32f to Color.Transparent,
                            0.74f to Color.Black.copy(alpha = 0.16f),
                            1f to Color(0xFFD8E6FF).copy(alpha = scaledBorder * 0.34f)
                        ),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }

            // 6. Outer prismatic chromatic dispersion meniscus rim (real optical cyan->white->pearl-rose curve)
            drawOutline(
                outline = outline,
                brush = Brush.linearGradient(
                    0f to Color(0xFFDDF4FF).copy(alpha = (scaledBorder * 1.15f).coerceAtMost(0.96f)),
                    0.18f to Color.White.copy(alpha = (scaledBorder * 1.12f).coerceAtMost(0.95f)),
                    0.46f to Color.White.copy(alpha = scaledBorder * 0.22f),
                    0.74f to Color.White.copy(alpha = scaledBorder * 0.12f),
                    0.92f to Color(0xFFFFDCEB).copy(alpha = scaledBorder * 0.54f),
                    1f to Color(0xFFCDE2FF).copy(alpha = scaledBorder * 0.72f),
                    start = Offset.Zero,
                    end = Offset(w, h)
                ),
                style = Stroke(width = outerStrokePx * 1.35f)
            )
        }
}

class DepthWaveCrestShape(private val crestOffsetRatio: Float = 0f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val shift = h * crestOffsetRatio
        val path = Path().apply {
            // Exact sweeping silk-fold ridge matched to the 1:2 wave wallpapers (tucks bottom of tall clock cleanly)
            moveTo(0f, h * 0.495f + shift)
            cubicTo(
                w * 0.060f, h * 0.474f + shift,
                w * 0.135f, h * 0.468f + shift,
                w * 0.235f, h * 0.478f + shift
            )
            cubicTo(
                w * 0.365f, h * 0.491f + shift,
                w * 0.560f, h * 0.528f + shift,
                w * 0.725f, h * 0.534f + shift
            )
            cubicTo(
                w * 0.840f, h * 0.538f + shift,
                w * 0.935f, h * 0.498f + shift,
                w, h * 0.450f + shift
            )
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        return Outline.Generic(path)
    }
}

private fun backdropColorFilter(tone: BackdropTone): ColorFilter? {
    return when (tone) {
        BackdropTone.NATURAL -> null
        BackdropTone.WARM_BRONZE -> {
            val base = ColorMatrix().apply { setToSaturation(1.16f) }
            val tint = ColorMatrix(
                floatArrayOf(
                    1.08f, 0f, 0f, 0f, 6f,
                    0f, 0.96f, 0f, 0f, 0f,
                    0f, 0f, 0.86f, 0f, -4f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            base.timesAssign(tint)
            ColorFilter.colorMatrix(base)
        }
        BackdropTone.DEEP_PLUM -> {
            val base = ColorMatrix().apply { setToSaturation(1.04f) }
            val tint = ColorMatrix(
                floatArrayOf(
                    0.94f, 0f, 0f, 0f, 4f,
                    0f, 0.84f, 0f, 0f, -2f,
                    0f, 0f, 1.10f, 0f, 8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            base.timesAssign(tint)
            ColorFilter.colorMatrix(base)
        }
        BackdropTone.COOL_SLATE -> {
            val base = ColorMatrix().apply { setToSaturation(0.72f) }
            val tint = ColorMatrix(
                floatArrayOf(
                    0.88f, 0f, 0f, 0f, -2f,
                    0f, 0.95f, 0f, 0f, 2f,
                    0f, 0f, 1.12f, 0f, 8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            base.timesAssign(tint)
            ColorFilter.colorMatrix(base)
        }
    }
}

@Composable
fun WallpaperWithDepthLayer(
    profile: LockScreenProfile,
    modifier: Modifier = Modifier,
    depthEnabledOverride: Boolean? = null,
    isCardPreview: Boolean = false,
    isChargingOverlayVisible: Boolean = false,
    topDateContent: @Composable BoxScope.() -> Unit = {},
    clockContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit = {}
) {
    val context = LocalContext.current
    val powerMode by rememberThermalPowerMode()
    val depthEnabled = depthEnabledOverride ?: profile.depthEffectEnabled
    val directMaskFile = remember(profile.depthMaskUri) {
        CustomWallpaperStore.resolveLocalFile(profile.depthMaskUri)
    }
    var autoPresetMaskFile by remember(profile.presetId, profile.customPhotoUri, depthEnabled) {
        mutableStateOf<java.io.File?>(null)
    }
    LaunchedEffect(profile.presetId, profile.customPhotoUri, depthEnabled, directMaskFile) {
        if (depthEnabled && directMaskFile == null && profile.customPhotoUri.isNullOrBlank() && !profile.preset.supportsDepthCurve) {
            val uriStr = com.example.data.DepthMaskGenerator.generateDepthMaskForProfile(context, profile)
            autoPresetMaskFile = CustomWallpaperStore.resolveLocalFile(uriStr)
        } else {
            autoPresetMaskFile = null
        }
    }
    val resolvedMaskFile = if (profile.customPhotoUri.isNullOrBlank() && profile.preset.supportsDepthCurve) null else (directMaskFile ?: autoPresetMaskFile)
    val showPresetCurve = depthEnabled &&
        resolvedMaskFile == null &&
        profile.customPhotoUri.isNullOrBlank() &&
        profile.preset.supportsDepthCurve
    val showCustomMask = depthEnabled && resolvedMaskFile != null

    val toneFilter = remember(profile.backdropTone) { backdropColorFilter(profile.backdropTone) }
    val depthShape = remember(profile.depthShiftY) {
        DepthWaveCrestShape(crestOffsetRatio = profile.depthShiftY.coerceIn(-0.22f, 0.25f))
    }

    // Real 3D Spatial Scene parallax driven by adaptive idle-sleeping gravity sensor.
    // Reads offsetState.value strictly inside graphicsLayer so tilt runs in the draw phase with ZERO recompositions!
    val parallaxEnabled = !isCardPreview && powerMode != ThermalPowerMode.CRITICAL && profile.spatialParallaxEnabled
    val parallaxOffsetState = rememberSpatialParallaxOffset(enabled = parallaxEnabled)

    // Provide global Liquid Glass Tone + Clarity across every pill/button/widget/card/sheet inside
    val appearance = remember(profile.glassAppearanceMode, profile.glassClarity, profile.clockColor) {
        LiquidGlassAppearance(
            mode = profile.glassAppearanceMode,
            clarity = profile.glassClarity,
            tintColor = profile.clockColor
        )
    }

    // Build ONE softly-blurred, vibrancy-boosted backdrop per wallpaper/tone for real Liquid Glass refraction
    // (skip on preview cards to save memory & IO while scrolling Collections).
    var refractedImage by remember { mutableStateOf<ImageBitmap?>(null) }
    var rootBounds by remember { mutableStateOf(Rect.Zero) }
    LaunchedEffect(profile.customPhotoUri, profile.presetId, profile.backdropTone, isCardPreview) {
        if (isCardPreview) {
            refractedImage = null
            return@LaunchedEffect
        }
        val bmp = CustomWallpaperStore.getOrBuildRefractedWallpaper(context, profile)
        if (bmp != null && !bmp.isRecycled) {
            refractedImage = bmp.asImageBitmap()
        }
    }
    val refractedState = remember(refractedImage, rootBounds) {
        refractedImage?.takeIf { rootBounds.width > 4f && rootBounds.height > 4f }?.let { img ->
            RefractedWallpaperBackdrop(image = img, rootBounds = rootBounds)
        }
    }

    val bgParallaxMod = if (parallaxEnabled) {
        Modifier.graphicsLayer {
            val offset = parallaxOffsetState.value
            scaleX = 1.07f
            scaleY = 1.07f
            translationX = -offset.x * 10.dp.toPx()
            translationY = -offset.y * 7.dp.toPx()
        }
    } else Modifier

    val clockParallaxMod = if (parallaxEnabled) {
        Modifier.graphicsLayer {
            val offset = parallaxOffsetState.value
            translationX = offset.x * 10.dp.toPx()
            translationY = offset.y * 7.dp.toPx()
            rotationY = offset.x * 5.2f
            rotationX = -offset.y * 3.8f
            cameraDistance = 16f * density
        }
    } else Modifier

    // Keep foreground subject tightly locked to the background scene (3.5dp cohesive depth pop, ZERO double-edge ghosting!)
    val fgParallaxMod = if (parallaxEnabled) {
        Modifier.graphicsLayer {
            val offset = parallaxOffsetState.value
            scaleX = 1.072f
            scaleY = 1.072f
            translationX = -offset.x * 6.5.dp.toPx()
            translationY = -offset.y * 4.5.dp.toPx()
        }
    } else Modifier

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                if (b.width > 4f && b.height > 4f) {
                    val prev = rootBounds
                    if (kotlin.math.abs(prev.left - b.left) > 1f ||
                        kotlin.math.abs(prev.top - b.top) > 1f ||
                        kotlin.math.abs(prev.width - b.width) > 1f ||
                        kotlin.math.abs(prev.height - b.height) > 1f
                    ) {
                        rootBounds = b
                    }
                }
            }
            .clip(RoundedCornerShape(if (isCardPreview) 30.dp else 0.dp))
    ) {
        // Optional iOS 27 Wallpaper Extend: softly blurred ambient extension filling edge borders behind Fit image
        val refImg = refractedImage
        if (profile.wallpaperExtendBlur && refImg != null) {
            Image(
                bitmap = refImg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.14f))
            )
        }

        WallpaperImage(
            profile = profile,
            colorFilter = toneFilter,
            context = context,
            isCardPreview = isCardPreview,
            contentDescription = stringResource(R.string.cd_wallpaper_bg),
            contentScale = if (profile.wallpaperExtendBlur) ContentScale.Fit else ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .then(bgParallaxMod)
        )

        val upperScrimAlpha = when {
            profile.spatialDarkBoost -> 0.50f
            profile.preset == PresetWallpaper.PEARL_WAVE -> 0.05f
            profile.preset == PresetWallpaper.DEPTH_PEAKS -> 0.05f
            profile.preset == PresetWallpaper.DEPTH_GT3 -> 0.05f
            profile.preset == PresetWallpaper.IOS27_ORBS -> 0.08f
            profile.preset == PresetWallpaper.ICE_WAVE -> 0.14f
            profile.preset == PresetWallpaper.SAGE_WAVE -> 0.16f
            profile.preset == PresetWallpaper.GOLD_WAVE -> 0.16f
            profile.preset == PresetWallpaper.DEPTH_MILKYWAY -> 0.14f
            else -> 0.22f
        }
        val scrimBaseColor = when (profile.preset) {
            PresetWallpaper.IOS27_ORBS -> Color(0xFF06040A)
            PresetWallpaper.OCEAN_WAVE -> Color(0xFF0A1D33)
            PresetWallpaper.ICE_WAVE -> Color(0xFF162A42)
            PresetWallpaper.SAGE_WAVE -> Color(0xFF1E2B19)
            PresetWallpaper.GOLD_WAVE -> Color(0xFF2B1C08)
            PresetWallpaper.CRIMSON_WAVE -> Color(0xFF2E0B16)
            PresetWallpaper.PEARL_WAVE -> Color(0xFF423E47)
            PresetWallpaper.TITANIUM_WAVE -> Color(0xFF1F1915)
            PresetWallpaper.DEPTH_PEAKS -> Color(0xFF21374D)
            PresetWallpaper.DEPTH_LAKE -> Color(0xFF0B2A4A)
            PresetWallpaper.DEPTH_MILKYWAY -> Color(0xFF080E1E)
            PresetWallpaper.DEPTH_CANOPY -> Color(0xFF0A325C)
            PresetWallpaper.DEPTH_BRIDGE -> Color(0xFF13221D)
            PresetWallpaper.DEPTH_GT3 -> Color(0xFF262A30)
            PresetWallpaper.DEPTH_HERO -> Color(0xFF1D1A1C)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to scrimBaseColor.copy(alpha = upperScrimAlpha),
                        0.32f to scrimBaseColor.copy(alpha = upperScrimAlpha * 0.55f),
                        0.68f to Color.Transparent,
                        1f to Color(0xFF0E0D14).copy(alpha = 0.28f)
                    )
                )
        )

        CompositionLocalProvider(
            LocalRefractedWallpaper provides refractedState,
            LocalLiquidGlassAppearance provides appearance
        ) {
            Box(modifier = Modifier.fillMaxSize().then(clockParallaxMod)) {
                clockContent()
            }

            if (showCustomMask) {
                val activeMaskFile = resolvedMaskFile
                val maskBitmap by produceState<android.graphics.Bitmap?>(
                    initialValue = null,
                    activeMaskFile?.absolutePath,
                    activeMaskFile?.lastModified()
                ) {
                    value = if (activeMaskFile == null) {
                        null
                    } else {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val path = activeMaskFile.absolutePath
                                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                android.graphics.BitmapFactory.decodeFile(path, bounds)
                                var sample = 1
                                val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                                while (maxSide / sample > 360) sample *= 2
                                val opts = android.graphics.BitmapFactory.Options().apply {
                                    inSampleSize = sample
                                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                                }
                                android.graphics.BitmapFactory.decodeFile(path, opts)
                            }.getOrNull()
                        }
                    }
                }
                val loadedMask = maskBitmap
                if (loadedMask != null && !loadedMask.isRecycled) {
                    val shiftRatio = profile.depthShiftY.coerceIn(-0.22f, 0.25f)
                    val maskImage = remember(loadedMask) { loadedMask.asImageBitmap() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(fgParallaxMod)
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                if (loadedMask.isRecycled) return@drawWithContent
                                val shiftPx = size.height * shiftRatio
                                // Match ContentScale.Crop exactly so the mask aligns pixel-for-pixel with the wallpaper!
                                val imgW = maskImage.width.toFloat().coerceAtLeast(1f)
                                val imgH = maskImage.height.toFloat().coerceAtLeast(1f)
                                val dstAspect = size.width / size.height.coerceAtLeast(1f)
                                val srcAspect = imgW / imgH
                                val srcW: Float
                                val srcH: Float
                                val srcX: Float
                                val srcY: Float
                                if (srcAspect > dstAspect) {
                                    srcH = imgH
                                    srcW = imgH * dstAspect
                                    srcX = (imgW - srcW) * 0.5f
                                    srcY = 0f
                                } else {
                                    srcW = imgW
                                    srcH = imgW / dstAspect
                                    srcX = 0f
                                    srcY = (imgH - srcH) * 0.5f
                                }
                                drawImage(
                                    image = maskImage,
                                    srcOffset = IntOffset(srcX.roundToInt().coerceAtLeast(0), srcY.roundToInt().coerceAtLeast(0)),
                                    srcSize = IntSize(srcW.roundToInt().coerceIn(1, maskImage.width), srcH.roundToInt().coerceIn(1, maskImage.height)),
                                    dstOffset = IntOffset(0, shiftPx.roundToInt()),
                                    dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                                    blendMode = BlendMode.DstIn
                                )
                                // Prevent hard opaque top strip when shifting the mask downward!
                                if (shiftPx > 0.5f) {
                                    drawRect(
                                        color = Color.Transparent,
                                        topLeft = Offset.Zero,
                                        size = Size(size.width, shiftPx),
                                        blendMode = BlendMode.Clear
                                    )
                                }
                            }
                    ) {
                        WallpaperImage(
                            profile = profile,
                            colorFilter = toneFilter,
                            context = context,
                            isCardPreview = isCardPreview,
                            contentDescription = stringResource(R.string.cd_wallpaper_fg),
                            contentScale = if (profile.wallpaperExtendBlur) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else if (showPresetCurve) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(fgParallaxMod)
                        .clip(depthShape)
                ) {
                    WallpaperImage(
                        profile = profile,
                        colorFilter = toneFilter,
                        context = context,
                        isCardPreview = isCardPreview,
                        contentDescription = stringResource(R.string.cd_wallpaper_fg),
                        contentScale = if (profile.wallpaperExtendBlur) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.22f to Color.Transparent,
                                    0.72f to Color.Transparent,
                                    1f to Color(0xFF0E0D14).copy(alpha = if (profile.spatialDarkBoost) 0.34f else 0.20f)
                                )
                            )
                    )
                }
            }

            topDateContent()
            overlayContent()
        }
    }
}

@Composable
private fun WallpaperImage(
    profile: LockScreenProfile,
    colorFilter: ColorFilter?,
    context: android.content.Context,
    isCardPreview: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val modelData: Any = remember(profile.customPhotoUri, profile.preset.drawableRes) {
        if (!profile.customPhotoUri.isNullOrBlank()) {
            CustomWallpaperStore.resolveLocalFile(profile.customPhotoUri)
                ?: runCatching { profile.customPhotoUri.toUri() }.getOrDefault(profile.preset.drawableRes)
        } else {
            profile.preset.drawableRes
        }
    }
    val (targetW, targetH) = remember(context, isCardPreview) {
        if (isCardPreview) {
            480 to 960
        } else {
            val dm = context.resources.displayMetrics
            dm.widthPixels.coerceIn(720, 1440) to dm.heightPixels.coerceIn(1280, 3200)
        }
    }
    val request = remember(context, modelData, targetW, targetH, isCardPreview) {
        ImageRequest.Builder(context)
            .data(modelData)
            .size(targetW, targetH)
            .bitmapConfig(
                if (isCardPreview) android.graphics.Bitmap.Config.RGB_565
                else android.graphics.Bitmap.Config.ARGB_8888
            )
            .allowHardware(true)
            .crossfade(if (isCardPreview) 140 else 220)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
        colorFilter = colorFilter,
        modifier = modifier
    )
}

@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    darkStyle: Boolean = false,
    pillHeight: Dp = 38.dp,
    leadingIcon: ImageVector? = null,
    testTag: String = ""
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .height(pillHeight)
                .liquidGlassSurface(
                    shape = CircleShape,
                    darkFrost = darkStyle,
                    fillOpacity = if (darkStyle) 0.30f else 0.18f,
                    borderOpacity = if (darkStyle) 0.62f else 0.86f,
                    cornerRadiusHint = pillHeight / 2
                )
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = Color.White,
                fontFamily = OutfitFont,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun GlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 50.dp,
    isActive: Boolean = false,
    warmAmberGlow: Boolean = false,
    subtleWarmAmber: Boolean = false,
    showMinusBadge: Boolean = false,
    testTag: String = ""
) {
    val tint = if (isActive && !warmAmberGlow) Color(0xFF14111E) else Color.White
    val outerSize = if (visualSize < 48.dp) 48.dp else visualSize

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(outerSize)
            .semantics { this.contentDescription = contentDescription }
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (isActive && warmAmberGlow) {
            Box(
                modifier = Modifier
                    .size(visualSize + 18.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0x99FFB74D),
                                Color(0x44FF9F0A),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )
        }
        Box(
            modifier = Modifier
                .size(visualSize)
                .then(
                    if (isActive && warmAmberGlow) {
                        Modifier
                            .shadow(14.dp, CircleShape, ambientColor = Color(0xFFFFB74D).copy(alpha = 0.65f), spotColor = Color(0xFFFF9F0A).copy(alpha = 0.65f))
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xF5FFDF9E), Color(0xE0FFA726), Color(0xCCF57C00))
                                )
                            )
                            .border(1.2.dp, Color(0xFFFFF3E0), CircleShape)
                    } else if (isActive) {
                        Modifier
                            .shadow(10.dp, CircleShape, ambientColor = Color.White.copy(alpha = 0.25f), spotColor = Color.White.copy(alpha = 0.25f))
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(listOf(Color(0xFAFFFFFF), Color(0xDCEAF0FF)))
                            )
                            .border(1.1.dp, Color.White, CircleShape)
                    } else if (subtleWarmAmber) {
                        Modifier
                            .shadow(10.dp, CircleShape, ambientColor = Color(0xFFFFB74D).copy(alpha = 0.28f), spotColor = Color(0xFFFF9F0A).copy(alpha = 0.28f))
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0x99F3C98B), Color(0x66B78548), Color(0x555E4326))
                                )
                            )
                            .border(1.0.dp, Color(0xBBFFE4BC), CircleShape)
                    } else {
                        Modifier.liquidGlassSurface(
                            shape = CircleShape,
                            darkFrost = false,
                            fillOpacity = 0.17f,
                            borderOpacity = 0.84f,
                            cornerRadiusHint = visualSize / 2
                        )
                    }
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(visualSize * 0.45f)
            )
        }
        if (showMinusBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-2).dp, y = (-2).dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(0xE8E2DCE6))
                    .border(0.9.dp, Color.White, CircleShape)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(9.dp)
                        .height(1.8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF282030))
                )
            }
        }
    }
}

@Composable
fun GlassSheetContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val appearance = LocalLiquidGlassAppearance.current
    val sheetShape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = sheetShape,
                darkFrost = true,
                fillOpacity = 0.44f,
                borderOpacity = 0.78f,
                cornerRadiusHint = 36.dp,
                borderWidth = 1.1.dp
            )
            .then(
                if (appearance.mode == GlassAppearanceMode.SUPER_LIGHT) {
                    Modifier.background(Color(0x8814121E))
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        content()
    }
}

@Composable
fun GlassFloatingSheetContainer(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val appearance = LocalLiquidGlassAppearance.current
    val cardShape = RoundedCornerShape(34.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .liquidGlassSurface(
                shape = cardShape,
                darkFrost = true,
                fillOpacity = 0.30f,
                borderOpacity = 0.72f,
                cornerRadiusHint = 34.dp,
                borderWidth = 1.dp
            )
            .then(
                if (appearance.mode == GlassAppearanceMode.SUPER_LIGHT) {
                    Modifier.background(Color(0x7614121E))
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        content()
    }
}

fun shortcutIconFor(action: ShortcutAction, isTorchOn: Boolean): ImageVector {
    return when (action) {
        ShortcutAction.FLASHLIGHT -> if (isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff
        ShortcutAction.CAMERA -> Icons.Rounded.PhotoCamera
        ShortcutAction.ALARM -> Icons.Rounded.Alarm
        ShortcutAction.CALCULATOR -> Icons.Rounded.Calculate
        ShortcutAction.TIMER -> Icons.Rounded.Timer
        ShortcutAction.PHONE -> Icons.Rounded.Call
        ShortcutAction.SETTINGS -> Icons.Rounded.Settings
        ShortcutAction.NONE -> Icons.Rounded.Close
    }
}

fun widgetIconFor(widget: LockWidgetType, telemetry: LiveDeviceTelemetry): ImageVector {
    return when (widget) {
        LockWidgetType.BATTERY -> if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd
        LockWidgetType.CALENDAR -> Icons.Rounded.CalendarToday
        LockWidgetType.NEXT_ALARM -> Icons.Rounded.Alarm
        LockWidgetType.NETWORK -> if (telemetry.isConnected) {
            if (telemetry.isWifi) Icons.Rounded.Wifi else Icons.Rounded.SignalCellularAlt
        } else Icons.Rounded.WifiOff
        LockWidgetType.AUDIO -> if (telemetry.ringerModeLabel == "Silent") Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp
        LockWidgetType.STORAGE -> Icons.Rounded.Storage
        LockWidgetType.QUICK_CAMERA -> Icons.Rounded.PhotoCamera
        LockWidgetType.CALCULATOR -> Icons.Rounded.Calculate
        LockWidgetType.QUICK_CLOCK -> Icons.Rounded.Schedule
    }
}

fun widgetValueText(widget: LockWidgetType, telemetry: LiveDeviceTelemetry): String {
    return when (widget) {
        LockWidgetType.BATTERY -> "${telemetry.batteryPercent}%"
        LockWidgetType.CALENDAR -> telemetry.fullDateShort
        LockWidgetType.NEXT_ALARM -> telemetry.nextAlarmLabel ?: "No alarm"
        LockWidgetType.NETWORK -> telemetry.networkLabel
        LockWidgetType.AUDIO -> "${telemetry.volumePercent}%"
        LockWidgetType.STORAGE -> if (telemetry.totalStorageGb > 0) "${telemetry.freeStorageGb} GB" else "Device"
        LockWidgetType.QUICK_CAMERA -> "Camera"
        LockWidgetType.CALCULATOR -> "Calc"
        LockWidgetType.QUICK_CLOCK -> telemetry.formattedTime
    }
}

@Composable
fun LiveLockWidgetChip(
    widget: LockWidgetType,
    telemetry: LiveDeviceTelemetry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .liquidGlassSurface(
                shape = RoundedCornerShape(20.dp),
                fillOpacity = 0.16f,
                borderOpacity = 0.78f,
                cornerRadiusHint = 20.dp
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .testTag("live_widget_${widget.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val iconTint = when {
            widget == LockWidgetType.BATTERY && telemetry.isCharging -> ActiveGreen
            widget == LockWidgetType.NETWORK && telemetry.isConnected -> Color.White
            else -> SwatchRosePearl
        }
        Icon(
            imageVector = widgetIconFor(widget, telemetry),
            contentDescription = widget.title,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = widgetValueText(widget, telemetry),
            color = Color.White,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
