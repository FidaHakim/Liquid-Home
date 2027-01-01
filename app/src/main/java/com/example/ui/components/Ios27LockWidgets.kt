package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LiveDeviceTelemetry
import com.example.model.LockWidgetType
import com.example.system.SystemAppWidgetHostContainer
import com.example.system.SystemWidgetAppGroup
import com.example.system.SystemWidgetProviderEntry
import com.example.ui.theme.ActiveGreen
import com.example.ui.theme.OutfitFont
import kotlin.math.cos
import kotlin.math.sin

/**
 * Exact iOS 27 circular Liquid Glass widget glyphs matching the reference video screenshots:
 * 1) Open-bottom circular arc gauge (Battery %, Storage %, Audio %)
 * 2) Circular glass progress ring with glowing indicator pill + centered glyph (Network, Clock, Camera, Calc)
 * 3) Circular translucent glass badge with top mini icon + centered value (Alarm, Calendar)
 */
@Composable
fun Ios27CircularWidget(
    widget: LockWidgetType,
    telemetry: LiveDeviceTelemetry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 56.dp,
    showRemoveBadge: Boolean = false
) {
    val activeAccent = when {
        widget == LockWidgetType.BATTERY && telemetry.isCharging -> ActiveGreen
        else -> Color.White
    }

    Box(
        modifier = modifier
            .size(width = (diameter + 10.dp).coerceAtLeast(48.dp), height = (diameter + 10.dp).coerceAtLeast(48.dp))
            .clickable(onClick = onClick)
            .testTag("ios27_widget_${widget.id}"),
        contentAlignment = Alignment.Center
    ) {
        when (widget) {
            LockWidgetType.BATTERY,
            LockWidgetType.STORAGE,
            LockWidgetType.AUDIO -> {
                val (progress, centerText, leftSub, rightSub) = when (widget) {
                    LockWidgetType.BATTERY -> Quad(
                        telemetry.batteryPercent / 100f,
                        "${telemetry.batteryPercent}",
                        if (telemetry.isCharging) "CHG" else "BAT",
                        "%"
                    )
                    LockWidgetType.STORAGE -> {
                        val usedFrac = if (telemetry.totalStorageGb > 0) {
                            (1f - telemetry.freeStorageGb.toFloat() / telemetry.totalStorageGb.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Quad(
                            usedFrac,
                            if (telemetry.totalStorageGb > 0) "${telemetry.freeStorageGb}" else "--",
                            "GB",
                            if (telemetry.totalStorageGb > 0) "${telemetry.totalStorageGb}" else "TOT"
                        )
                    }
                    else -> Quad(
                        telemetry.volumePercent / 100f,
                        "${telemetry.volumePercent}",
                        if (telemetry.ringerModeLabel == "Silent") "MUTE" else "VOL",
                        "%"
                    )
                }
                ArcGaugeCircle(
                    diameter = diameter,
                    progress = if (widget == LockWidgetType.STORAGE && telemetry.totalStorageGb <= 0L) 0f else progress.coerceIn(0.03f, 1f),
                    accentColor = activeAccent,
                    centerText = centerText,
                    leftLabel = leftSub,
                    rightLabel = rightSub
                )
            }

            LockWidgetType.NETWORK,
            LockWidgetType.QUICK_CAMERA,
            LockWidgetType.CALCULATOR,
            LockWidgetType.QUICK_CLOCK -> {
                val ringProgress: Float? = when (widget) {
                    LockWidgetType.NETWORK -> if (telemetry.isConnected) 0.85f else 0.14f
                    LockWidgetType.QUICK_CLOCK -> ((telemetry.minute % 60) / 60f)
                    else -> null
                }
                RingIndicatorCircle(
                    diameter = diameter,
                    progress = ringProgress,
                    icon = widgetIconFor(widget, telemetry),
                    iconTint = if (widget == LockWidgetType.NETWORK && !telemetry.isConnected) {
                        Color.White.copy(alpha = 0.55f)
                    } else {
                        Color.White
                    }
                )
            }

            LockWidgetType.NEXT_ALARM,
            LockWidgetType.CALENDAR -> {
                val topIcon = if (widget == LockWidgetType.NEXT_ALARM) {
                    Icons.Rounded.Alarm
                } else {
                    Icons.Rounded.CalendarToday
                }
                val primaryText = when (widget) {
                    LockWidgetType.NEXT_ALARM -> {
                        val raw = telemetry.nextAlarmLabel?.trim().orEmpty()
                        if (raw.isBlank()) "None" else raw.substringBefore(" ")
                    }
                    else -> telemetry.dayOfMonth
                }
                val secondaryText = when (widget) {
                    LockWidgetType.NEXT_ALARM -> {
                        val raw = telemetry.nextAlarmLabel?.trim().orEmpty()
                        when {
                            raw.isBlank() -> "Alarm"
                            raw.contains(" ") -> raw.substringAfter(" ")
                            else -> "Alarm"
                        }
                    }
                    else -> telemetry.weekdayShort.uppercase()
                }
                FilledGlassBadgeCircle(
                    diameter = diameter,
                    topIcon = topIcon,
                    primaryText = primaryText,
                    secondaryText = secondaryText
                )
            }
        }

        if (showRemoveBadge) {
            RemoveMinusBadge(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = 1.dp, y = 1.dp)
            )
        }
    }
}

private data class Quad(
    val progress: Float,
    val center: String,
    val left: String,
    val right: String
)

@Composable
private fun ArcGaugeCircle(
    diameter: Dp,
    progress: Float,
    accentColor: Color,
    centerText: String,
    leftLabel: String,
    rightLabel: String
) {
    Box(
        modifier = Modifier
            .size(diameter)
            .clip(CircleShape)
            .background(Color(0x360C0B12)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            val strokePx = 4.2.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val startAngle = 135f
            val sweepMax = 270f

            // Track
            drawArc(
                color = Color.White.copy(alpha = 0.24f),
                startAngle = startAngle,
                sweepAngle = sweepMax,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Value arc
            drawArc(
                color = accentColor.copy(alpha = 0.94f),
                startAngle = startAngle,
                sweepAngle = (sweepMax * progress.coerceIn(0f, 1f)).coerceAtLeast(6f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Text(
            text = centerText,
            color = Color.White,
            fontFamily = OutfitFont,
            fontSize = if (centerText.length >= 3) 14.sp else 17.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp,
            modifier = Modifier.offset(y = (-2).dp),
            maxLines = 1
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = leftLabel,
                color = Color.White.copy(alpha = 0.72f),
                fontFamily = OutfitFont,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = rightLabel,
                color = Color.White.copy(alpha = 0.88f),
                fontFamily = OutfitFont,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RingIndicatorCircle(
    diameter: Dp,
    progress: Float?,
    icon: ImageVector,
    iconTint: Color
) {
    Box(
        modifier = Modifier
            .size(diameter)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(Color(0x521C1A28), Color(0x360C0B12))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
            val strokePx = 4.2.dp.toPx()
            val inset = strokePx / 2f
            val r = (size.minDimension - strokePx) / 2f
            val cx = size.width / 2f
            val cy = size.height / 2f

            // Glass outer ring track
            drawCircle(
                color = Color.White.copy(alpha = 0.24f),
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = strokePx)
            )
            if (progress != null) {
                val clamped = progress.coerceIn(0f, 1f)
                val sweep = 270f * clamped
                drawArc(
                    color = Color.White.copy(alpha = 0.58f),
                    startAngle = -90f,
                    sweepAngle = sweep.coerceAtLeast(10f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
                val tipAngleDeg = -90.0 + sweep
                val angleRad = Math.toRadians(tipAngleDeg)
                val dotX = cx + (r * cos(angleRad)).toFloat()
                val dotY = cy + (r * sin(angleRad)).toFloat()
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 0.68f,
                    center = Offset(dotX, dotY)
                )
            }
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size((diameter * 0.36f).coerceIn(16.dp, 24.dp))
        )
    }
}

@Composable
private fun FilledGlassBadgeCircle(
    diameter: Dp,
    topIcon: ImageVector,
    primaryText: String,
    secondaryText: String
) {
    Column(
        modifier = Modifier
            .size(diameter)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0x66403C46), Color(0x521F1D26))
                )
            )
            .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = topIcon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.90f),
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = primaryText,
            color = Color.White,
            fontFamily = OutfitFont,
            fontSize = if (primaryText.length > 4) 10.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            lineHeight = 13.sp
        )
        Text(
            text = secondaryText,
            color = Color.White.copy(alpha = 0.78f),
            fontFamily = OutfitFont,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            lineHeight = 9.sp
        )
    }
}

@Composable
fun RemoveMinusBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(Color(0xEBE8E5EC))
            .border(0.7.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(8.dp)
                .height(1.8.dp)
                .clip(CircleShape)
                .background(Color(0xFF282430))
        )
    }
}

/**
 * Single source of truth for the Lock Screen & Edit Screen widget dock row.
 * Guarantees Edit mode, Live Lock Screen, Collections, and Theme Creator render identical
 * widget shapes, sizes, spacing, and styles.
 */
@Composable
fun LockScreenWidgetsDockRow(
    widgets: List<LockWidgetType>,
    telemetry: LiveDeviceTelemetry,
    useSquircle: Boolean,
    onWidgetClick: (LockWidgetType) -> Unit,
    modifier: Modifier = Modifier,
    circularDiameter: Dp = 56.dp,
    squircleHeight: Dp = 74.dp,
    squircleSpacing: Dp = 10.dp,
    showRemoveBadge: Boolean = false
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (useSquircle) {
            Arrangement.spacedBy(squircleSpacing, Alignment.CenterHorizontally)
        } else {
            Arrangement.SpaceEvenly
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        widgets.take(4).forEach { widget ->
            if (useSquircle) {
                Box(modifier = Modifier.weight(1f)) {
                    ColorOsSquircleWidgetTile(
                        widget = widget,
                        telemetry = telemetry,
                        onClick = { onWidgetClick(widget) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(squircleHeight)
                    )
                    if (showRemoveBadge) {
                        RemoveMinusBadge(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = (-3).dp, y = (-3).dp)
                        )
                    }
                }
            } else {
                Ios27CircularWidget(
                    widget = widget,
                    telemetry = telemetry,
                    diameter = circularDiameter,
                    showRemoveBadge = showRemoveBadge,
                    onClick = { onWidgetClick(widget) }
                )
            }
        }
    }
}

/**
 * 2×2 frosted rounded-square glass widget grid matching the ColorOS split-left lock screen layout.
 * Uses real device telemetry and scales down cleanly for Collection preview cards.
 */
@Composable
fun ColorOsWidgetGrid2x2(
    widgets: List<LockWidgetType>,
    telemetry: LiveDeviceTelemetry,
    onWidgetClick: (LockWidgetType) -> Unit,
    modifier: Modifier = Modifier,
    tileSize: Dp = 66.dp,
    spacing: Dp = 9.dp,
    darkInk: Boolean = false,
    showFrame: Boolean = false,
    isCompactPreview: Boolean = false
) {
    val gridWidgets = widgets.distinct().take(4)
    if (gridWidgets.isEmpty()) return

    val row1 = gridWidgets.take(2)
    val row2 = gridWidgets.drop(2).take(2)
    val cornerRadius = (tileSize * 0.27f).coerceAtLeast(8.dp)

    Column(
        modifier = modifier
            .then(
                if (showFrame) {
                    Modifier
                        .clip(RoundedCornerShape(cornerRadius + 6.dp))
                        .border(1.1.dp, Color.White.copy(alpha = 0.62f), RoundedCornerShape(cornerRadius + 6.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(6.dp)
                } else Modifier
            ),
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        listOf(row1, row2).filter { it.isNotEmpty() }.forEach { rowItems ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rowItems.forEach { widget ->
                    SplitGridGlassTile(
                        widget = widget,
                        telemetry = telemetry,
                        tileSize = tileSize,
                        cornerRadius = cornerRadius,
                        darkInk = darkInk,
                        isCompactPreview = isCompactPreview,
                        onClick = { onWidgetClick(widget) }
                    )
                }
            }
        }
    }
}

/**
 * Vertical 1×4 column of frosted rounded-square glass widget tiles aligned along the right edge
 * beside the left-split tall condensed clock (matching ColorOS 16 lock screen layout).
 */
@Composable
fun ColorOsWidgetColumn1x4(
    widgets: List<LockWidgetType>,
    telemetry: LiveDeviceTelemetry,
    onWidgetClick: (LockWidgetType) -> Unit,
    modifier: Modifier = Modifier,
    tileSize: Dp = 56.dp,
    spacing: Dp = 9.dp,
    darkInk: Boolean = false,
    showFrame: Boolean = false
) {
    val items = widgets.distinct().take(4)
    if (items.isEmpty()) return
    val cornerRadius = (tileSize * 0.28f).coerceAtLeast(10.dp)

    Column(
        modifier = modifier
            .then(
                if (showFrame) {
                    Modifier
                        .clip(RoundedCornerShape(cornerRadius + 6.dp))
                        .border(1.1.dp, Color.White.copy(alpha = 0.62f), RoundedCornerShape(cornerRadius + 6.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(6.dp)
                } else Modifier
            )
            .testTag("coloros_widget_column_1x4"),
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items.forEach { widget ->
            SplitGridGlassTile(
                widget = widget,
                telemetry = telemetry,
                tileSize = tileSize,
                cornerRadius = cornerRadius,
                darkInk = darkInk,
                isCompactPreview = false,
                onClick = { onWidgetClick(widget) }
            )
        }
    }
}

/**
 * Horizontal 1×4 row of frosted rounded-square glass widget tiles spanning cleanly underneath the
 * morphed compact clock + date header (matching ColorOS 16 expanded notifications/music state).
 */
@Composable
fun ColorOsWidgetRow1x4(
    widgets: List<LockWidgetType>,
    telemetry: LiveDeviceTelemetry,
    onWidgetClick: (LockWidgetType) -> Unit,
    modifier: Modifier = Modifier,
    tileSize: Dp = 62.dp,
    darkInk: Boolean = false
) {
    val items = widgets.distinct().take(4)
    if (items.isEmpty()) return
    val cornerRadius = (tileSize * 0.28f).coerceAtLeast(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("coloros_widget_row_1x4"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { widget ->
            SplitGridGlassTile(
                widget = widget,
                telemetry = telemetry,
                tileSize = tileSize,
                cornerRadius = cornerRadius,
                darkInk = darkInk,
                isCompactPreview = false,
                onClick = { onWidgetClick(widget) }
            )
        }
    }
}

@Composable
private fun SplitGridGlassTile(
    widget: LockWidgetType,
    telemetry: LiveDeviceTelemetry,
    tileSize: Dp,
    cornerRadius: Dp,
    darkInk: Boolean,
    isCompactPreview: Boolean,
    onClick: () -> Unit
) {
    val ink = if (darkInk) Color(0xFF1F241D) else Color.White
    val subtleInk = ink.copy(alpha = if (darkInk) 0.68f else 0.78f)
    val bgBrush = if (darkInk) {
        Brush.verticalGradient(
            listOf(Color(0x66FFFFFF), Color(0x46E8ECE5))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0x3DFFFFFF), Color(0x261B1A24))
        )
    }
    val borderColor = if (darkInk) Color(0x88FFFFFF) else Color.White.copy(alpha = 0.34f)
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = Modifier
            .size(tileSize)
            .clip(shape)
            .background(bgBrush)
            .border(0.85.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .testTag("split_grid_widget_${widget.id}"),
        contentAlignment = Alignment.Center
    ) {
        when (widget) {
            LockWidgetType.BATTERY,
            LockWidgetType.STORAGE,
            LockWidgetType.AUDIO -> {
                val (progress, valueText, subIcon) = when (widget) {
                    LockWidgetType.BATTERY -> Triple(
                        telemetry.batteryPercent / 100f,
                        "${telemetry.batteryPercent}",
                        Icons.Rounded.BatteryChargingFull
                    )
                    LockWidgetType.STORAGE -> Triple(
                        if (telemetry.totalStorageGb > 0) {
                            (1f - telemetry.freeStorageGb.toFloat() / telemetry.totalStorageGb.toFloat()).coerceIn(0f, 1f)
                        } else 0f,
                        if (telemetry.totalStorageGb > 0) "${telemetry.freeStorageGb}" else "--",
                        Icons.Rounded.Storage
                    )
                    else -> Triple(
                        telemetry.volumePercent / 100f,
                        "${telemetry.volumePercent}",
                        if (telemetry.ringerModeLabel == "Silent") Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp
                    )
                }
                val accent = if (widget == LockWidgetType.BATTERY && telemetry.isCharging) {
                    ActiveGreen
                } else {
                    ink.copy(alpha = 0.90f)
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding((tileSize * 0.12f).coerceAtLeast(4.dp))
                ) {
                    val strokePx = if (isCompactPreview) 2.2.dp.toPx() else 4.0.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = ink.copy(alpha = 0.20f),
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = accent,
                        startAngle = 135f,
                        sweepAngle = (270f * progress.coerceIn(0.05f, 1f)),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.offset(y = if (isCompactPreview) 0.dp else 1.dp)
                ) {
                    Text(
                        text = valueText,
                        color = ink,
                        fontFamily = OutfitFont,
                        fontSize = if (isCompactPreview) 8.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        lineHeight = if (isCompactPreview) 9.sp else 15.sp
                    )
                    if (!isCompactPreview) {
                        Icon(
                            imageVector = subIcon,
                            contentDescription = null,
                            tint = subtleInk,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            LockWidgetType.CALCULATOR -> {
                if (isCompactPreview) {
                    Icon(
                        imageVector = Icons.Rounded.Calculate,
                        contentDescription = widget.title,
                        tint = ink,
                        modifier = Modifier.size(15.dp)
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy((-3).dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("+", color = ink, fontFamily = OutfitFont, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Text("−", color = ink, fontFamily = OutfitFont, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("×", color = ink, fontFamily = OutfitFont, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Text("=", color = ink, fontFamily = OutfitFont, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            LockWidgetType.NEXT_ALARM -> {
                val alarmShort = telemetry.nextAlarmLabel?.trim().takeIf { !it.isNullOrBlank() }?.substringBefore(" ")
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = widget.title,
                        tint = ink,
                        modifier = Modifier.size(if (isCompactPreview) 13.dp else 21.dp)
                    )
                    if (!isCompactPreview) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = alarmShort ?: "Alarm",
                            color = subtleInk,
                            fontFamily = OutfitFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            LockWidgetType.CALENDAR -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = telemetry.dayOfMonth,
                        color = ink,
                        fontFamily = OutfitFont,
                        fontSize = if (isCompactPreview) 11.sp else 20.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = if (isCompactPreview) 12.sp else 21.sp
                    )
                    if (!isCompactPreview) {
                        Text(
                            text = telemetry.weekdayShort,
                            color = subtleInk,
                            fontFamily = OutfitFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            else -> {
                val label = when (widget) {
                    LockWidgetType.NETWORK -> if (telemetry.isWifi) "Wi-Fi" else if (telemetry.isConnected) "Data" else "Off"
                    LockWidgetType.QUICK_CAMERA -> "Cam"
                    LockWidgetType.QUICK_CLOCK -> "Clock"
                    else -> widget.title
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = widgetIconFor(widget, telemetry),
                        contentDescription = widget.title,
                        tint = ink,
                        modifier = Modifier.size(if (isCompactPreview) 13.dp else 21.dp)
                    )
                    if (!isCompactPreview) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = label,
                            color = subtleInk,
                            fontFamily = OutfitFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}


/**
 * Translucent iOS 27 horizontal rounded-rect widget slot frame (exact match to Screenshot 19 & Screenshot 20).
 * Uses LockScreenWidgetsDockRow at exact Live Lock Screen dimensions so tapping Done causes zero jump or style shift.
 */
@Composable
fun Ios27WidgetFramePreview(
    widgets: List<LockWidgetType>,
    telemetry: LiveDeviceTelemetry,
    useSquircle: Boolean,
    onTapFrame: () -> Unit,
    onRemoveWidget: ((LockWidgetType) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = if (useSquircle) 86.dp else 78.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.62f), Color.White.copy(alpha = 0.34f))
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onTapFrame)
            .padding(horizontal = if (useSquircle) 8.dp else 0.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (widgets.isEmpty()) {
            Text(
                text = stringResource(R.string.label_add_widgets),
                color = Color.White.copy(alpha = 0.90f),
                fontFamily = OutfitFont,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
        } else {
            LockScreenWidgetsDockRow(
                widgets = widgets,
                telemetry = telemetry,
                useSquircle = useSquircle,
                circularDiameter = 56.dp,
                squircleHeight = 74.dp,
                showRemoveBadge = onRemoveWidget != null,
                onWidgetClick = { widget ->
                    if (onRemoveWidget != null) {
                        onRemoveWidget(widget)
                    } else {
                        onTapFrame()
                    }
                }
            )
        }
    }
}

/**
 * Square glass widget picker tile with tiny rounded app-source icon badge peeking at bottom-right
 * (exact visual match to Screenshot 20's 4-column top widget grid).
 */
@Composable
fun Ios27PickerSquareTile(
    widget: LockWidgetType,
    telemetry: LiveDeviceTelemetry,
    isSelected: Boolean,
    badgeIcon: ImageVector,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    useMiniGlyphOnly: Boolean = false
) {
    Box(
        modifier = modifier
            .height(78.dp)
            .clickable(onClick = onClick)
            .testTag("widget_picker_${widget.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = 2.dp, bottom = 2.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (isSelected) Color(0x463B384A) else Color(0x36201C28)
                )
                .border(
                    width = if (isSelected) 1.3.dp else 0.6.dp,
                    color = if (isSelected) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(18.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (useMiniGlyphOnly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = widgetIconFor(widget, telemetry),
                        contentDescription = widget.title,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = widget.title,
                        color = Color.White.copy(alpha = 0.88f),
                        fontFamily = OutfitFont,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            } else {
                Ios27CircularWidget(
                    widget = widget,
                    telemetry = telemetry,
                    diameter = 50.dp,
                    onClick = onClick
                )
            }
        }

        // Tiny app source icon badge peeking at bottom-right corner (Screenshot 20!)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(19.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(badgeColor)
                .border(0.7.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = badgeIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

/**
 * Wide 2-column glass widget picker card with optional left vertical accent bar and bottom-right badge
 * (exact visual match to Screenshot 20's "Calendar / Partly Cloudy / Event" rectangular glass cards).
 */
@Composable
fun Ios27PickerWideTile(
    title: String,
    subtitle: String,
    detail: String,
    isSelected: Boolean,
    showAccentBar: Boolean,
    badgeIcon: ImageVector,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    Box(
        modifier = modifier
            .height(78.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = 2.dp, bottom = 2.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (isSelected) Color(0x463B384A) else Color(0x36201C28))
                .border(
                    width = if (isSelected) 1.3.dp else 0.6.dp,
                    color = if (isSelected) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showAccentBar) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.85f))
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = title,
                        color = Color.White,
                        fontFamily = OutfitFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.88f),
                    fontFamily = OutfitFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (detail.isNotBlank()) {
                    Text(
                        text = detail,
                        color = Color.White.copy(alpha = 0.58f),
                        fontFamily = OutfitFont,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(19.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(badgeColor)
                .border(0.7.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = badgeIcon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

/**
 * Expandable row representing a real installed Android app that provides system widgets
 * (matches the bottom "Amazon Alexa" row style in Screenshot 20!).
 */
@Composable
fun Ios27SystemAppRow(
    group: SystemWidgetAppGroup,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onPinWidget: (SystemWidgetProviderEntry) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 6.dp, vertical = 8.dp)
                .testTag("system_widget_app_${group.packageName}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                val icon = group.appIcon
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = group.appLabel,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Widgets,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = group.appLabel,
                color = Color.White.copy(alpha = 0.96f),
                fontFamily = OutfitFont,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${group.widgets.size}",
                color = Color.White.copy(alpha = 0.56f),
                fontFamily = OutfitFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(end = 6.dp)
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                group.widgets.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { entry ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0x3C1C1924))
                                    .border(0.7.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
                                    .clickable { onPinWidget(entry) }
                                    .padding(10.dp)
                                    .testTag("system_widget_entry_${entry.providerKey}"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White.copy(alpha = 0.06f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val preview = entry.previewBitmap ?: group.appIcon
                                    if (preview != null) {
                                        Image(
                                            bitmap = preview,
                                            contentDescription = entry.label,
                                            contentScale = if (entry.previewBitmap != null) ContentScale.Fit else ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(if (entry.previewBitmap != null) 4.dp else 14.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Widgets,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.72f),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = entry.label,
                                    color = Color.White,
                                    fontFamily = OutfitFont,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = entry.spanLabel,
                                    color = Color.White.copy(alpha = 0.56f),
                                    fontFamily = OutfitFont,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Displays the user's real pinned Android system AppWidgets hosted via AppWidgetHost.
 */
@Composable
fun HostedSystemWidgetsStrip(
    widgetIds: List<Int>,
    isCustomizeMode: Boolean,
    onRemoveWidgetId: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (widgetIds.isEmpty()) return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        widgetIds.take(2).forEach { id ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            darkFrost = true,
                            fillOpacity = 0.24f,
                            borderOpacity = 0.56f,
                            cornerRadiusHint = 22.dp
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    SystemAppWidgetHostContainer(
                        appWidgetId = id,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (isCustomizeMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = (-4).dp, y = (-4).dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onRemoveWidgetId(id) },
                        contentAlignment = Alignment.TopStart
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(0xEBE8E5EC))
                                .border(0.8.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_remove_system_widget),
                                tint = Color(0xFF282430),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
