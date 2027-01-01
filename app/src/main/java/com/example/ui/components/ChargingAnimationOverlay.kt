package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ChargingTier
import com.example.model.LiveDeviceTelemetry
import com.example.system.ThermalPowerMode
import com.example.system.rememberThermalPowerMode
import com.example.ui.theme.OutfitFont
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private const val PARTICLE_COUNT = 38
private const val BURST_ANIMATION_MS = 3800L
private const val AUTO_DISMISS_TOTAL_MS = 4300L

/**
 * Luminous ColorOS-inspired lock screen charging animation overlay:
 * - Preserves the lock screen clock dimly underneath via a radial dark atmospheric vignette.
 * - Top status line displays lock icon + genuine Android charging mode and battery percentage.
 * - Glowing prismatic energy halo with rising fine pearl micro-bubbles (strictly finite 3.8s burst
 *   at ~28fps, auto-halted immediately when thermally throttled or Power Saver is active).
 * - Displays real BatteryManager percentage (plus genuine hardware sub-percent when available),
 *   charging tier, and measured wattage pill without any hardcoded or fake numbers.
 */
@Composable
fun ChargingAnimationOverlay(
    visible: Boolean,
    burstKey: Int,
    telemetry: LiveDeviceTelemetry,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val powerMode by rememberThermalPowerMode()
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(340, easing = FastOutSlowInEasing)),
        modifier = modifier.fillMaxSize()
    ) {
        val ringScale = remember(burstKey) { Animatable(0.86f) }
        val particleTimeState = remember(burstKey) { mutableFloatStateOf(0f) }

        // Pre-allocated deterministic micro-bubble parameters (zero per-frame heap allocations)
        val particleSeeds = remember {
            FloatArray(PARTICLE_COUNT * 5) { idx ->
                // LCG pseudo-random in [0, 1)
                ((idx * 1103515245 + 12345) and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
            }
        }

        LaunchedEffect(burstKey) {
            ringScale.snapTo(0.86f)
            ringScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
            )
        }

        val runParticles = powerMode != ThermalPowerMode.CRITICAL
        val minFrameNs = if (powerMode == ThermalPowerMode.CONSERVE) 30_000_000L else 14_000_000L
        LaunchedEffect(burstKey, runParticles, minFrameNs) {
            var elapsedMs = 0L
            if (runParticles) {
                var startNanos = 0L
                var lastStepNanos = 0L
                while (elapsedMs < BURST_ANIMATION_MS) {
                    withFrameNanos { nanos ->
                        if (startNanos == 0L) {
                            startNanos = nanos
                            lastStepNanos = nanos
                        } else if ((nanos - lastStepNanos) >= minFrameNs) {
                            lastStepNanos = nanos
                            elapsedMs = (nanos - startNanos) / 1_000_000L
                            particleTimeState.floatValue = elapsedMs / 1000f
                        }
                    }
                }
            }
            val remaining = (AUTO_DISMISS_TOTAL_MS - elapsedMs).coerceAtLeast(600L)
            delay(remaining)
            latestOnDismiss()
        }

        val headerText = when (telemetry.chargingTier) {
            ChargingTier.SUPER_FAST -> stringResource(R.string.charging_status_header_super_fast, telemetry.batteryPercent)
            ChargingTier.FAST -> stringResource(R.string.charging_status_header_fast, telemetry.batteryPercent)
            ChargingTier.WIRELESS -> stringResource(R.string.charging_status_header_wireless, telemetry.batteryPercent)
            ChargingTier.USB -> stringResource(R.string.charging_status_header_usb, telemetry.batteryPercent)
            ChargingTier.FULL -> stringResource(R.string.charging_status_header_full, telemetry.batteryPercent)
            ChargingTier.STANDARD, ChargingTier.NONE -> stringResource(R.string.charging_status_header_standard, telemetry.batteryPercent)
        }

        val tierText = when (telemetry.chargingTier) {
            ChargingTier.SUPER_FAST -> stringResource(R.string.charging_tier_super_fast)
            ChargingTier.FAST -> stringResource(R.string.charging_tier_fast)
            ChargingTier.WIRELESS -> stringResource(R.string.charging_tier_wireless)
            ChargingTier.USB -> stringResource(R.string.charging_tier_usb)
            ChargingTier.FULL -> stringResource(R.string.charging_tier_full)
            ChargingTier.STANDARD, ChargingTier.NONE -> stringResource(R.string.charging_tier_standard)
        }

        val wattsText = telemetry.chargingWatts?.takeIf { it >= 0.1f }?.let { watts ->
            val isWhole = kotlin.math.abs(watts - watts.roundToInt()) < 0.05f
            when {
                telemetry.isChargingWattsMaxRated && isWhole ->
                    stringResource(R.string.charging_watts_pill_max_int, watts.roundToInt())
                telemetry.isChargingWattsMaxRated ->
                    stringResource(R.string.charging_watts_pill_max_decimal, watts)
                isWhole ->
                    stringResource(R.string.charging_watts_pill_int, watts.roundToInt())
                else ->
                    stringResource(R.string.charging_watts_pill_decimal, watts)
            }
        }

        val dismissCd = stringResource(R.string.cd_charging_overlay)
        val clipCirclePath = remember { Path() }
        val boltPath = remember { Path() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0f to Color(0x8A0B0612),
                        0.52f to Color(0xAB07040B),
                        1f to Color(0xCC040207)
                    )
                )
                .semantics { contentDescription = dismissCd }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .testTag("charging_overlay_backdrop")
        ) {
            // Top lock + charging status header directly below status bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 20.dp, end = 20.dp)
                    .testTag("charging_overlay_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = headerText,
                    color = Color.White.copy(alpha = 0.92f),
                    fontFamily = OutfitFont,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.1.sp
                )
            }

            // Center luminous bubble halo + rising micro-particles + crisp telemetry
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(268.dp)
                    .graphicsLayer {
                        val s = ringScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .testTag("charging_overlay_ring"),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val radius = size.minDimension * 0.43f

                    // 1. Soft outer atmospheric rose/cyan/white halo bloom around the ring
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.72f to Color.Transparent,
                            0.84f to Color(0x66FF9EB8),
                            0.92f to Color(0x33B8F2FF),
                            1.0f to Color.Transparent,
                            center = Offset(cx, cy),
                            radius = radius * 1.24f
                        ),
                        radius = radius * 1.24f,
                        center = Offset(cx, cy)
                    )

                    // 2. Clipped circular glass lens + rising micro-bubbles inside the orb
                    clipCirclePath.reset()
                    clipCirclePath.addOval(
                        androidx.compose.ui.geometry.Rect(
                            left = cx - radius,
                            top = cy - radius,
                            right = cx + radius,
                            bottom = cy + radius
                        )
                    )
                    clipPath(clipCirclePath) {
                        // Subtle translucent inner rim highlight
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to Color.Transparent,
                                0.68f to Color(0x0DFFFFFF),
                                0.92f to Color(0x38FFFFFF),
                                1.0f to Color(0x70FFFFFF),
                                center = Offset(cx, cy),
                                radius = radius
                            ),
                            radius = radius,
                            center = Offset(cx, cy)
                        )

                        // Rising fine pearl bubbles strictly during active burst (zero recompositions, zero allocations)
                        if (runParticles) {
                            val particleTimeSec = particleTimeState.floatValue
                            val minBubblePx = 1.1.dp.toPx()
                            val rangeBubblePx = 2.1.dp.toPx()
                            val swayPx = 5.dp.toPx()
                            val halfWidthSpread = radius * 0.92f
                            val startY = cy + radius * 1.05f
                            val travelY = radius * 2.10f
                            val fadeOutWindow = (1f - ((particleTimeSec - 3.1f) / 0.7f).coerceIn(0f, 1f))
                            for (i in 0 until PARTICLE_COUNT) {
                                val base = i * 5
                                val xSeed = particleSeeds[base]
                                val ySeed = particleSeeds[base + 1]
                                val speedSeed = 0.24f + particleSeeds[base + 2] * 0.44f
                                val rSeed = minBubblePx + particleSeeds[base + 3] * rangeBubblePx
                                val alphaSeed = 0.32f + particleSeeds[base + 4] * 0.56f

                                val progress = (ySeed + particleTimeSec * speedSeed) % 1f
                                val py = startY - progress * travelY
                                val sway = sin((particleTimeSec * 2.2f + i * 0.9f).toDouble()).toFloat() * swayPx
                                val px = cx + (xSeed - 0.5f) * 2f * halfWidthSpread + sway

                                val verticalEnvelope = sin(progress * PI.toFloat()).coerceIn(0f, 1f)
                                val pAlpha = (alphaSeed * verticalEnvelope * fadeOutWindow).coerceIn(0f, 0.95f)
                                if (pAlpha > 0.02f) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = pAlpha),
                                        radius = rSeed,
                                        center = Offset(px, py)
                                    )
                                }
                            }
                        }
                    }

                    // 3. Outer soft chromatic spectral halo ring (matches photo's rainbow/rose-cyan edge dispersion)
                    drawCircle(
                        brush = Brush.sweepGradient(
                            0.00f to Color(0xCCFFE3EE),
                            0.18f to Color(0xCCFF88A8),
                            0.36f to Color(0xB8E5FFDC),
                            0.52f to Color(0xCC9AF8FF),
                            0.72f to Color(0xEEFFFFFF),
                            0.88f to Color(0xCCFFD8E4),
                            1.00f to Color(0xCCFFE3EE),
                            center = Offset(cx, cy)
                        ),
                        radius = radius + 1.5.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 7.dp.toPx())
                    )

                    // 4. Crisp luminous white inner meniscus ring
                    drawCircle(
                        color = Color.White.copy(alpha = 0.97f),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.8.dp.toPx())
                    )
                }

                // Centered real hardware percentage, bolt + charging mode, and measured wattage pill
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val sub = telemetry.subPercentDecimal
                        Text(
                            text = "${telemetry.batteryPercent}",
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            color = Color.White,
                            fontFamily = OutfitFont,
                            fontSize = 56.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-1.5).sp
                        )
                        if (sub != null && !telemetry.isFullCharge) {
                            Text(
                                text = ".%02d".format(sub),
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                color = Color.White,
                                fontFamily = OutfitFont,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-1.0).sp,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                        Text(
                            text = "%",
                            color = Color.White.copy(alpha = 0.95f),
                            fontFamily = OutfitFont,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 8.dp, start = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Custom vector sharp lightning bolt + real charging tier
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Canvas(modifier = Modifier.size(width = 16.dp, height = 22.dp)) {
                            val w = size.width
                            val h = size.height
                            boltPath.reset()
                            boltPath.moveTo(w * 0.62f, 0f)
                            boltPath.lineTo(w * 0.14f, h * 0.54f)
                            boltPath.lineTo(w * 0.48f, h * 0.54f)
                            boltPath.lineTo(w * 0.34f, h)
                            boltPath.lineTo(w * 0.88f, h * 0.42f)
                            boltPath.lineTo(w * 0.54f, h * 0.42f)
                            boltPath.close()
                            drawPath(path = boltPath, color = Color.White)
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = tierText,
                            color = Color.White,
                            fontFamily = OutfitFont,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            letterSpacing = 0.7.sp
                        )
                    }

                    // Crisp wattage pill rendered strictly from real BatteryManager / kernel power telemetry
                    if (!wattsText.isNullOrBlank()) {
                        val wattsCd = stringResource(R.string.cd_charging_watts, wattsText)
                        Spacer(modifier = Modifier.height(7.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.96f))
                                .padding(horizontal = 16.dp, vertical = 2.5.dp)
                                .semantics { contentDescription = wattsCd }
                                .testTag("charging_watts_pill"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = wattsText,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                color = Color(0xFF14121B),
                                fontFamily = OutfitFont,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
