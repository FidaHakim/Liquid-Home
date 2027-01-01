package com.example.ui.components

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.ClockFontStyle
import com.example.model.ClockLayoutMode
import com.example.model.ClockRenderMode
import com.example.model.NumeralScript
import com.example.system.formatNumeralString
import kotlin.math.abs
import kotlin.math.roundToInt

fun resolveClockTypeface(context: Context, style: ClockFontStyle): Typeface {
    val resId = when (style) {
        ClockFontStyle.TALL_CONDENSED -> R.font.barlow_condensed
        ClockFontStyle.ROUNDED -> R.font.fredoka
        ClockFontStyle.GEOMETRIC -> R.font.space_grotesk
        ClockFontStyle.SERIF -> R.font.playfair_display
        ClockFontStyle.DISPLAY -> R.font.syne
        ClockFontStyle.CLEAN_SANS -> R.font.outfit
    }
    return ResourcesCompat.getFont(context, resId) ?: Typeface.DEFAULT_BOLD
}

/** Formats raw clock time ("10:39" or "9:05") according to the active ClockLayoutMode. */
fun splitClockLinesForLayout(rawTime: String, script: NumeralScript, layoutMode: ClockLayoutMode): List<String> {
    val formatted = formatNumeralString(rawTime, script)
    val digitsOnly = formatted.filter { it != ':' && it != ' ' && it != '.' }
    return when (layoutMode) {
        ClockLayoutMode.FLUX_WIDE,
        ClockLayoutMode.SPLIT_LEFT -> {
            if (formatted.contains(':')) {
                val parts = formatted.split(':')
                val hh = parts.getOrNull(0).orEmpty().let { if (it.length == 1) formatNumeralString("0", script) + it else it }
                val mm = parts.getOrNull(1).orEmpty().padStart(2, formatNumeralString("0", script).firstOrNull() ?: '0')
                listOf(hh + mm)
            } else {
                listOf(digitsOnly.ifBlank { formatted })
            }
        }
        ClockLayoutMode.FLUX_STACKED -> {
            if (formatted.contains(':')) {
                val parts = formatted.split(':')
                val hh = parts.getOrNull(0).orEmpty().let { if (it.length == 1) formatNumeralString("0", script) + it else it }
                val mm = parts.getOrNull(1).orEmpty().padStart(2, formatNumeralString("0", script).firstOrNull() ?: '0')
                listOf(hh, mm)
            } else if (digitsOnly.length >= 4) {
                listOf(digitsOnly.substring(0, 2), digitsOnly.substring(2, 4))
            } else {
                listOf(formatted)
            }
        }
        else -> listOf(formatted)
    }
}

internal fun blendArgb(c1: Int, c2: Int, ratio: Float): Int {
    val r = ratio.coerceIn(0f, 1f)
    val inv = 1f - r
    val a = (android.graphics.Color.alpha(c1) * inv + android.graphics.Color.alpha(c2) * r).roundToInt().coerceIn(0, 255)
    val red = (android.graphics.Color.red(c1) * inv + android.graphics.Color.red(c2) * r).roundToInt().coerceIn(0, 255)
    val g = (android.graphics.Color.green(c1) * inv + android.graphics.Color.green(c2) * r).roundToInt().coerceIn(0, 255)
    val b = (android.graphics.Color.blue(c1) * inv + android.graphics.Color.blue(c2) * r).roundToInt().coerceIn(0, 255)
    return android.graphics.Color.argb(a, red, g, b)
}

internal fun withAlphaArgb(color: Int, alphaFraction: Float): Int {
    val a = (alphaFraction.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
    return android.graphics.Color.argb(
        a,
        android.graphics.Color.red(color),
        android.graphics.Color.green(color),
        android.graphics.Color.blue(color)
    )
}

/**
 * Renders the studio-grade Liquid Glass and Solid lock screen clocks:
 * - Supports Classic (HERO), ColorOS/Flux colonless Tall (FLUX_WIDE: "2105"),
 *   and Stacked colonless (FLUX_STACKED: "21" / "05")
 * - True clipped inner glass sheen (zero muddy blur bleed outside glyph edges)
 * - Crisp true-color satin Solid finish with smooth stroke weight scaling (no blob distortion)
 */
@Composable
fun LiquidGlassClock(
    rawTime: String,
    fontStyle: ClockFontStyle,
    numeralScript: NumeralScript,
    renderMode: ClockRenderMode,
    tintColor: Color,
    fontWeightFraction: Float,
    glassOpacity: Float,
    stretchY: Float,
    isInteractiveFrame: Boolean,
    showSelectionOutline: Boolean,
    modifier: Modifier = Modifier,
    layoutMode: ClockLayoutMode = ClockLayoutMode.HERO,
    tiltDegrees: Float = 0f,
    baseHeight: Dp = 118.dp,
    maxTextSizePxFactor: Float = 0.92f,
    useDoubleColor: Boolean = false,
    secondaryTintColor: Color = tintColor,
    horizontalAlign: Alignment.Horizontal = Alignment.CenterHorizontally,
    onTapClock: (() -> Unit)? = null,
    onStretchChange: ((Float) -> Unit)? = null,
    onOffsetYDrag: ((Float) -> Unit)? = null,
    onOffsetDrag: ((Float, Float) -> Unit)? = null
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lines = remember(rawTime, numeralScript, layoutMode) {
        splitClockLinesForLayout(rawTime, numeralScript, layoutMode)
    }
    val effectiveFontStyle = fontStyle
    val typeface = remember(context, effectiveFontStyle) {
        resolveClockTypeface(context, effectiveFontStyle)
    }
    val safeStretch = if (stretchY.isFinite()) stretchY.coerceIn(0.60f, 3.50f) else 2.28f
    val safeTilt = if (tiltDegrees.isFinite()) tiltDegrees.coerceIn(-20f, 20f) else 0f
    val latestStretch by rememberUpdatedState(safeStretch)
    val latestOnStretchChange by rememberUpdatedState(onStretchChange)
    val latestOnOffsetYDrag by rememberUpdatedState(onOffsetYDrag)
    val latestOnOffsetDrag by rememberUpdatedState(onOffsetDrag)

    val isStacked = layoutMode.isStacked && lines.size >= 2
    val isSplitLeft = layoutMode.isLeftSplit
    val isLeftAligned = horizontalAlign == Alignment.Start || isSplitLeft
    val isFluxWide = layoutMode == ClockLayoutMode.FLUX_WIDE
    val isWideScript = numeralScript != NumeralScript.LATIN

    val verticalScale = when {
        isSplitLeft -> if (isWideScript) 0.88f + (safeStretch - 0.60f) * 0.44f else 0.92f + (safeStretch - 0.60f) * 0.86f
        isStacked -> if (isWideScript) 0.78f + (safeStretch - 0.60f) * 0.28f else 0.86f + (safeStretch - 0.60f) * 0.36f
        isWideScript -> 0.74f + (safeStretch - 0.60f) * 0.56f
        isFluxWide -> 0.84f + (safeStretch - 0.60f) * 0.76f
        else -> 0.74f + (safeStretch - 0.60f) * 0.84f
    }
    val tiltExtraHeightFactor = 1f + (abs(safeTilt) / 20f) * 0.30f
    val heightMultiplier = when {
        isSplitLeft -> (1.02f + (verticalScale - 0.92f).coerceAtLeast(0f) * 0.94f) * tiltExtraHeightFactor
        isStacked -> (2.18f + (verticalScale - 0.86f).coerceAtLeast(0f) * 1.15f) * tiltExtraHeightFactor
        isFluxWide -> (1.28f + (verticalScale - 0.84f).coerceAtLeast(0f) * 1.05f) * tiltExtraHeightFactor
        else -> (1.24f + (verticalScale - 0.74f).coerceAtLeast(0f) * 1.05f) * tiltExtraHeightFactor
    }
    val borderPadV = if (showSelectionOutline || isInteractiveFrame) 18.dp else if (isSplitLeft) 4.dp else 12.dp
    val borderPadH = if (showSelectionOutline || isInteractiveFrame) 16.dp else if (isSplitLeft) 4.dp else 10.dp
    val clockHeight = (baseHeight * heightMultiplier) + (borderPadV * 2)

    val shadowPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    val fillPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    val bevelPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    val rimPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    val srcAtopPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
    }
    val clearInnerPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = android.graphics.Color.BLACK
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }
    }
    val layerBounds = remember { android.graphics.RectF() }
    val probeBounds = remember { android.graphics.Rect() }
    val glassShadowBlur = remember { BlurMaskFilter(11f, BlurMaskFilter.Blur.NORMAL) }
    val solidShadowBlur = remember { BlurMaskFilter(13f, BlurMaskFilter.Blur.NORMAL) }
    val bevelInnerBlur = remember { BlurMaskFilter(3.2f, BlurMaskFilter.Blur.NORMAL) }
    val resizeCd = stringResource(R.string.cd_resize_clock)
    val moveCd = stringResource(R.string.cd_move_clock)
    val paintAlign = if (isLeftAligned) Paint.Align.LEFT else Paint.Align.CENTER

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (isFluxWide || isSplitLeft) 6.dp else 14.dp)
            .height(clockHeight)
            .then(
                if (isInteractiveFrame && onOffsetDrag != null) {
                    Modifier
                        .semantics { contentDescription = moveCd }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    latestOnOffsetDrag?.invoke(dragAmount.x, dragAmount.y)
                                }
                            )
                        }
                } else if (isInteractiveFrame && onOffsetYDrag != null) {
                    Modifier
                        .semantics { contentDescription = moveCd }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    latestOnOffsetYDrag?.invoke(dragAmount)
                                }
                            )
                        }
                } else Modifier
            )
            .then(
                if (onTapClock != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTapClock
                    )
                } else Modifier
            )
            .testTag("liquid_glass_clock"),
        contentAlignment = if (isLeftAligned) Alignment.CenterStart else Alignment.Center
    ) {
        if (showSelectionOutline) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.3.dp, Color.White.copy(alpha = 0.68f), RoundedCornerShape(22.dp))
            )
        }

        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = borderPadH, vertical = borderPadV)) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f || lines.isEmpty() || lines.first().isEmpty()) return@Canvas

            val isCondensed = effectiveFontStyle == ClockFontStyle.TALL_CONDENSED || layoutMode.isColonless
            val weightSafe = fontWeightFraction.coerceIn(0f, 1f)
            val tintArgb = tintColor.toArgb()
            val secondArgb = if (useDoubleColor) secondaryTintColor.toArgb() else tintArgb
            val whiteArgb = android.graphics.Color.WHITE
            val blackArgb = android.graphics.Color.BLACK
            val cyanPearlArgb = 0xFFD9EEFF.toInt()
            val rosePearlArgb = 0xFFFFE0EC.toInt()

            val letterTrack = when {
                isSplitLeft -> -0.015f + weightSafe * 0.020f
                isStacked -> 0.006f + weightSafe * 0.022f
                isFluxWide -> -0.010f + weightSafe * 0.024f
                isCondensed -> 0.010f + weightSafe * 0.026f
                else -> 0.006f + weightSafe * 0.022f
            }

            fillPaint.apply {
                this.typeface = typeface
                textSize = 160f
                textAlign = paintAlign
                letterSpacing = letterTrack
                isFakeBoldText = false
                this.style = Paint.Style.FILL
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }

            val widestLine = lines.maxByOrNull { fillPaint.measureText(it) } ?: lines.first()
            val measuredW = fillPaint.measureText(widestLine).coerceAtLeast(1f)
            val widthTarget = w * when {
                isSplitLeft -> if (isWideScript) 0.90f else 0.98f
                isStacked -> if (isWideScript) 0.58f else 0.64f
                isFluxWide -> if (isWideScript) 0.86f else 0.92f
                else -> if (isWideScript) 0.84f else maxTextSizePxFactor
            }
            val baseHeightTarget = baseHeight.toPx() * when {
                isSplitLeft -> 1.12f
                isStacked -> 0.90f
                isWideScript -> 0.84f
                isFluxWide -> 1.04f
                else -> 1.00f
            }
            val tiltFitFactor = 1f - (abs(safeTilt) / 20f) * 0.16f
            var computedTextSize = (((widthTarget / measuredW) * 160f)
                .coerceAtMost(baseHeightTarget * (if (isSplitLeft) 1.38f else if (isStacked) 1.04f else 1.18f)) * tiltFitFactor)
                .coerceAtLeast(12f)

            val horizontalScale = when {
                isSplitLeft -> 0.98f
                isStacked && effectiveFontStyle == ClockFontStyle.TALL_CONDENSED -> 0.92f
                isFluxWide && effectiveFontStyle == ClockFontStyle.TALL_CONDENSED -> 0.90f
                effectiveFontStyle == ClockFontStyle.TALL_CONDENSED -> 0.88f
                effectiveFontStyle == ClockFontStyle.CLEAN_SANS -> 0.90f
                else -> 0.97f
            }

            // Guarantee EVERY clock design (even tall/stacked/tilted/thick-stroked) fits 100% INSIDE the edit border!
            fillPaint.textSize = computedTextSize
            var maxInkW = 1f
            var minInkTop = 0f
            var maxInkBot = 0f
            val probeMetrics = fillPaint.fontMetrics
            val probeLineH = (probeMetrics.descent - probeMetrics.ascent) * (if (isSplitLeft) 0.78f else 0.84f)
            val probeTopBase = -(probeMetrics.ascent + probeMetrics.descent) / 2f - probeLineH * 0.44f
            val probeBotBase = -(probeMetrics.ascent + probeMetrics.descent) / 2f + probeLineH * 0.44f
            val probeSingleBase = -(probeMetrics.ascent + probeMetrics.descent) / 2f
            lines.forEachIndexed { idx, line ->
                val baseY = if (isStacked) (if (idx == 0) probeTopBase else probeBotBase) else probeSingleBase
                fillPaint.getTextBounds(line, 0, line.length, probeBounds)
                val lineW = maxOf(fillPaint.measureText(line), probeBounds.width().toFloat())
                if (lineW > maxInkW) maxInkW = lineW
                val topY = baseY + probeBounds.top
                val botY = baseY + probeBounds.bottom
                if (idx == 0 || topY < minInkTop) minInkTop = topY
                if (idx == 0 || botY > maxInkBot) maxInkBot = botY
            }
            val approxStrokePad = computedTextSize * (0.045f + weightSafe * 0.048f) + 6f
            val rawScaledW = (maxInkW + approxStrokePad) * horizontalScale
            val rawScaledH = ((maxInkBot - minInkTop) + approxStrokePad) * verticalScale
            val tiltRad = Math.toRadians(safeTilt.toDouble())
            val cosT = abs(kotlin.math.cos(tiltRad)).toFloat()
            val sinT = abs(kotlin.math.sin(tiltRad)).toFloat()
            val rotW = (rawScaledW * cosT + rawScaledH * sinT).coerceAtLeast(1f)
            val rotH = (rawScaledW * sinT + rawScaledH * cosT).coerceAtLeast(1f)
            val maxAllowedW = w * (if (isLeftAligned) 0.94f else 0.96f)
            val maxAllowedH = h * 0.94f
            val containRatio = minOf(1f, maxAllowedW / rotW, maxAllowedH / rotH)
            computedTextSize = (computedTextSize * containRatio).coerceAtLeast(12f)

            val native = drawContext.canvas.nativeCanvas
            native.save()
            val anchorX = if (isLeftAligned) (w * 0.02f).coerceAtLeast(4f) else w / 2f
            native.translate(anchorX, h / 2f)
            if (safeTilt != 0f) {
                native.rotate(safeTilt)
            }
            native.scale(horizontalScale, verticalScale)

            fillPaint.textSize = computedTextSize
            fillPaint.textAlign = paintAlign
            val metrics = fillPaint.fontMetrics
            val glyphTop = metrics.ascent
            val glyphBottom = metrics.descent.coerceAtLeast(glyphTop + 1f)
            val lineHeight = (glyphBottom - glyphTop) * (if (isSplitLeft) 0.78f else 0.84f)
            val topBaseline = -(metrics.ascent + metrics.descent) / 2f - lineHeight * 0.44f
            val botBaseline = -(metrics.ascent + metrics.descent) / 2f + lineHeight * 0.44f
            val singleBaseline = -(metrics.ascent + metrics.descent) / 2f
            val boundsLeft = if (isLeftAligned) -w * 0.2f else -w * 0.95f
            val boundsRight = if (isLeftAligned) w * 1.25f else w * 0.95f

            val drawSingleLine: (Paint, Int, Float, Float) -> Unit = { p, idx, dx, dy ->
                p.textAlign = paintAlign
                val y = if (isStacked) {
                    (if (idx == 0) topBaseline else botBaseline) + dy
                } else {
                    singleBaseline + dy
                }
                native.drawText(lines[idx], dx, y, p)
            }

            val drawLines: (Paint, Float, Float) -> Unit = { p, dx, dy ->
                p.textAlign = paintAlign
                if (isStacked) {
                    native.drawText(lines[0], dx, topBaseline + dy, p)
                    native.drawText(lines[1], dx, botBaseline + dy, p)
                } else {
                    native.drawText(lines[0], dx, singleBaseline + dy, p)
                }
            }

            val splitWideParts = isFluxWide && useDoubleColor && lines.size == 1 && lines[0].length == 4
            val wideHourText = if (splitWideParts) lines[0].substring(0, 2) else ""
            val wideMinText = if (splitWideParts) lines[0].substring(2, 4) else ""
            val wideFullW = if (splitWideParts) fillPaint.measureText(lines[0]) else 0f
            val wideHourW = if (splitWideParts) fillPaint.measureText(wideHourText) else 0f
            val wideHourX = if (isLeftAligned) 0f else -wideFullW / 2f + wideHourW / 2f
            val wideMinX = if (isLeftAligned) wideHourW else wideFullW / 2f - (wideFullW - wideHourW) / 2f

            val gradTop = if (isStacked) glyphTop - lineHeight * 0.44f else glyphTop
            val gradBottom = if (isStacked) glyphBottom + lineHeight * 0.44f else glyphBottom
            val gradLeft = if (isLeftAligned) 0f else -w * 0.34f
            val gradRight = if (isLeftAligned) w * 0.92f else w * 0.36f
            val maxStrokeCap = when (effectiveFontStyle) {
                ClockFontStyle.SERIF -> 0.022f
                ClockFontStyle.DISPLAY -> 0.028f
                else -> 0.044f
            }
            val weightStrokeWidth = computedTextSize * (weightSafe * maxStrokeCap)
            val rimStrokeWidth = (computedTextSize * (0.011f + weightSafe * 0.010f)).coerceIn(1.2f, 4.2f)

            val buildGlassFillShader: (Int, Float, Float) -> Shader = { colorArgb, yTop, yBot ->
                val effectiveFillAlpha = glassOpacity.coerceIn(0.14f, 0.88f)
                val topCrest = blendArgb(colorArgb, whiteArgb, 0.68f)
                val opticalWaist = blendArgb(colorArgb, 0xFF1A2236.toInt(), 0.16f)
                val lowerBounce = blendArgb(colorArgb, whiteArgb, 0.46f)
                LinearGradient(
                    gradLeft, yTop, gradRight, yBot,
                    intArrayOf(
                        withAlphaArgb(topCrest, (effectiveFillAlpha * 1.24f).coerceAtMost(0.92f)),
                        withAlphaArgb(colorArgb, (effectiveFillAlpha * 0.72f).coerceAtMost(0.76f)),
                        withAlphaArgb(opticalWaist, (effectiveFillAlpha * 0.34f).coerceAtMost(0.48f)),
                        withAlphaArgb(lowerBounce, (effectiveFillAlpha * 0.98f).coerceAtMost(0.84f)),
                        withAlphaArgb(colorArgb, (effectiveFillAlpha * 0.62f).coerceAtMost(0.68f))
                    ),
                    floatArrayOf(0f, 0.27f, 0.54f, 0.80f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            val buildSolidFillShader: (Int, Float, Float) -> Shader = { colorArgb, yTop, yBot ->
                val alphaSolid = (0.76f + glassOpacity * 0.24f).coerceIn(0.68f, 1f)
                val c = Color(colorArgb)
                val luma = (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue)
                val satinTop = blendArgb(colorArgb, whiteArgb, if (luma < 0.25f) 0.22f else 0.14f)
                val satinBot = blendArgb(colorArgb, blackArgb, if (luma < 0.25f) 0.0f else 0.10f)
                LinearGradient(
                    0f, yTop, 0f, yBot,
                    intArrayOf(
                        withAlphaArgb(satinTop, alphaSolid),
                        withAlphaArgb(colorArgb, alphaSolid),
                        withAlphaArgb(satinBot, alphaSolid)
                    ),
                    floatArrayOf(0f, 0.44f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            if (renderMode == ClockRenderMode.GLASS) {
                // 1. Clean soft ambient depth shadow
                shadowPaint.apply {
                    this.typeface = typeface
                    textSize = computedTextSize
                    textAlign = paintAlign
                    letterSpacing = letterTrack
                    isFakeBoldText = false
                    this.style = if (weightStrokeWidth > 0.5f) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
                    strokeWidth = weightStrokeWidth
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    color = withAlphaArgb(blackArgb, if (isFluxWide) 0.20f else 0.26f)
                    shader = null
                    maskFilter = glassShadowBlur
                }
                drawLines(shadowPaint, 0f, 3.5f)

                // 2. Clipped offscreen composite so internal bevel sheen stays inside glyphs
                layerBounds.set(
                    boundsLeft, gradTop - computedTextSize * 0.5f,
                    boundsRight, gradBottom + computedTextSize * 0.5f
                )
                val safeLayerBounds = layerBounds.width().isFinite() &&
                    layerBounds.height().isFinite() &&
                    layerBounds.width() > 1f &&
                    layerBounds.height() > 1f
                if (!safeLayerBounds) return@Canvas
                val layer = native.saveLayer(layerBounds, null)

                fillPaint.apply {
                    this.style = if (weightStrokeWidth > 0.5f) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
                    strokeWidth = weightStrokeWidth
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    maskFilter = null
                }

                if (isStacked && useDoubleColor) {
                    fillPaint.shader = buildGlassFillShader(tintArgb, topBaseline + glyphTop, topBaseline + glyphBottom)
                    drawSingleLine(fillPaint, 0, 0f, 0f)
                    fillPaint.shader = buildGlassFillShader(secondArgb, botBaseline + glyphTop, botBaseline + glyphBottom)
                    drawSingleLine(fillPaint, 1, 0f, 0f)
                } else if (splitWideParts) {
                    fillPaint.textAlign = paintAlign
                    fillPaint.shader = buildGlassFillShader(tintArgb, gradTop, gradBottom)
                    native.drawText(wideHourText, wideHourX, singleBaseline, fillPaint)
                    fillPaint.shader = buildGlassFillShader(secondArgb, gradTop, gradBottom)
                    native.drawText(wideMinText, wideMinX, singleBaseline, fillPaint)
                } else {
                    fillPaint.shader = buildGlassFillShader(tintArgb, gradTop, gradBottom)
                    drawLines(fillPaint, 0f, 0f)
                }

                // 3. Internal curved-glass thickness highlight clipped strictly INSIDE the digit silhouette
                bevelPaint.apply {
                    this.typeface = typeface
                    textSize = computedTextSize
                    textAlign = paintAlign
                    letterSpacing = letterTrack
                    isFakeBoldText = false
                    this.style = Paint.Style.STROKE
                    strokeWidth = (weightStrokeWidth + rimStrokeWidth * 2.8f).coerceAtLeast(3.5f)
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    maskFilter = bevelInnerBlur
                    xfermode = srcAtopPaint.xfermode
                    shader = LinearGradient(
                        gradLeft, gradTop, gradRight, gradBottom,
                        intArrayOf(
                            withAlphaArgb(whiteArgb, 0.90f),
                            withAlphaArgb(cyanPearlArgb, 0.46f),
                            withAlphaArgb(tintArgb, 0.14f),
                            withAlphaArgb(rosePearlArgb, 0.62f)
                        ),
                        floatArrayOf(0f, 0.34f, 0.68f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                drawLines(bevelPaint, -1.0f, -1.0f)
                bevelPaint.xfermode = null
                native.restoreToCount(layer)

                // 4. Unified outer liquid-crystal meniscus rim (DST_OUT punch eliminates ALL internal joins/crossings!)
                val rimLayer = native.saveLayer(layerBounds, null)
                val outerRimStroke = weightStrokeWidth + rimStrokeWidth * 2f
                rimPaint.apply {
                    this.typeface = typeface
                    textSize = computedTextSize
                    textAlign = paintAlign
                    letterSpacing = letterTrack
                    isFakeBoldText = false
                    this.style = Paint.Style.FILL_AND_STROKE
                    strokeWidth = outerRimStroke
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    maskFilter = null
                    shader = LinearGradient(
                        gradLeft, gradTop, gradRight, gradBottom,
                        intArrayOf(
                            withAlphaArgb(whiteArgb, 0.96f),
                            withAlphaArgb(cyanPearlArgb, 0.80f),
                            withAlphaArgb(if (useDoubleColor) secondArgb else tintArgb, 0.52f),
                            withAlphaArgb(whiteArgb, 0.90f),
                            withAlphaArgb(rosePearlArgb, 0.74f)
                        ),
                        floatArrayOf(0f, 0.22f, 0.52f, 0.78f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                drawLines(rimPaint, 0f, 0f)

                clearInnerPaint.apply {
                    this.typeface = typeface
                    textSize = computedTextSize
                    textAlign = paintAlign
                    letterSpacing = letterTrack
                    isFakeBoldText = false
                    this.style = if (weightStrokeWidth > 0.6f) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
                    strokeWidth = (weightStrokeWidth - 0.5f).coerceAtLeast(0f)
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                }
                drawLines(clearInnerPaint, 0f, 0f)
                native.restoreToCount(rimLayer)
            } else {
                // SOLID mode: Rich true-color satin pigment with double-color support!
                val luma = (0.299f * tintColor.red + 0.587f * tintColor.green + 0.114f * tintColor.blue)
                val shadowAlpha = if (luma < 0.35f) 0.16f else if (isFluxWide || isSplitLeft) 0.22f else 0.28f

                shadowPaint.apply {
                    this.typeface = typeface
                    textSize = computedTextSize
                    textAlign = paintAlign
                    letterSpacing = letterTrack
                    isFakeBoldText = false
                    this.style = if (weightStrokeWidth > 0.5f) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
                    strokeWidth = weightStrokeWidth
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    color = withAlphaArgb(if (luma < 0.35f) whiteArgb else blackArgb, shadowAlpha)
                    shader = null
                    maskFilter = solidShadowBlur
                }
                drawLines(shadowPaint, 0f, 3.5f)

                fillPaint.apply {
                    this.style = if (weightStrokeWidth > 0.5f) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
                    strokeWidth = weightStrokeWidth
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    maskFilter = null
                }

                if (isStacked && useDoubleColor) {
                    fillPaint.shader = buildSolidFillShader(tintArgb, topBaseline + glyphTop, topBaseline + glyphBottom)
                    drawSingleLine(fillPaint, 0, 0f, 0f)
                    fillPaint.shader = buildSolidFillShader(secondArgb, botBaseline + glyphTop, botBaseline + glyphBottom)
                    drawSingleLine(fillPaint, 1, 0f, 0f)
                } else if (splitWideParts) {
                    fillPaint.textAlign = paintAlign
                    fillPaint.shader = buildSolidFillShader(tintArgb, gradTop, gradBottom)
                    native.drawText(wideHourText, wideHourX, singleBaseline, fillPaint)
                    fillPaint.shader = buildSolidFillShader(secondArgb, gradTop, gradBottom)
                    native.drawText(wideMinText, wideMinX, singleBaseline, fillPaint)
                } else {
                    fillPaint.shader = buildSolidFillShader(tintArgb, gradTop, gradBottom)
                    drawLines(fillPaint, 0f, 0f)
                }
            }

            native.restore()
        }

        if (isInteractiveFrame && onStretchChange != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 10.dp, y = 10.dp)
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .semantics { contentDescription = resizeCd }
                    .testTag("clock_resize_handle")
                    .pointerInput(Unit) {
                        var dragCurrent = latestStretch
                        var crossedSnap = false
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragCurrent = latestStretch
                                crossedSnap = false
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val delta = dragAmount / 140f
                                val next = (dragCurrent + delta).coerceIn(0.60f, 3.50f)
                                if ((next <= 0.62f || next >= 3.48f) && !crossedSnap) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    crossedSnap = true
                                } else if (next in 0.70f..3.38f) {
                                    crossedSnap = false
                                }
                                dragCurrent = next
                                latestOnStretchChange?.invoke(next)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(22.dp)) {
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width * 0.14f, size.height * 0.86f)
                        lineTo(size.width * 0.56f, size.height * 0.86f)
                        quadraticTo(
                            size.width * 0.86f, size.height * 0.86f,
                            size.width * 0.86f, size.height * 0.56f
                        )
                        lineTo(size.width * 0.86f, size.height * 0.14f)
                    }
                    drawPath(
                        path = path,
                        color = Color.White.copy(alpha = 0.96f),
                        style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}

@Composable
fun ClockFontPreviewGlyph(
    style: ClockFontStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val typeface = remember(context, style) { resolveClockTypeface(context, style) }
    val fillPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }

    Box(
        modifier = modifier
            .size(width = 70.dp, height = 52.dp)
            .border(
                width = if (isSelected) 1.3.dp else 0.dp,
                color = if (isSelected) Color.White.copy(alpha = 0.86f) else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("font_option_${style.id}"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val native = drawContext.canvas.nativeCanvas
            fillPaint.apply {
                this.typeface = typeface
                textSize = when (style) {
                    ClockFontStyle.TALL_CONDENSED -> size.height * 0.66f
                    ClockFontStyle.SERIF -> size.height * 0.56f
                    else -> size.height * 0.54f
                }
                color = Color.White.copy(alpha = if (isSelected) 1f else 0.78f).toArgb()
                this.style = Paint.Style.FILL
            }
            val metrics = fillPaint.fontMetrics
            val y = size.height / 2f - (metrics.ascent + metrics.descent) / 2f
            native.drawText("12", size.width / 2f, y, fillPaint)
        }
    }
}
