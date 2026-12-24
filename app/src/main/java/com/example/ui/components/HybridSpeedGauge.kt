package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.SpeedUnit
import com.example.engine.TransportMode
import com.example.ui.SpeedFormatters
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCockpitColors
import com.example.ui.theme.LocalSpeedometerTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Modern automotive Hybrid Cluster Gauge combining:
 * - Brushed metallic outer bezel
 * - Sweeping amber-to-crimson radial progress arc & glowing short-blade needle
 * - Left inner G-force arc & right inner GPS signal strength arc
 * - Raised central circular digital speed readout
 * - Integrated mini-compass / bearing indicator
 */
@Composable
fun HybridSpeedGauge(
    displaySpeed: Double,
    primaryUnit: SpeedUnit,
    secondarySpeed: Double,
    secondaryUnit: SpeedUnit,
    showDualUnit: Boolean,
    bearingDeg: Float?,
    longitudinalG: Double,
    satellitesUsed: Int,
    speedAlertLimit: Int,
    isOverSpeedLimit: Boolean,
    onToggleUnit: () -> Unit,
    modifier: Modifier = Modifier,
    transportMode: TransportMode = TransportMode.CAR,
) {
    val cockpit = LocalCockpitColors.current
    val theme = LocalSpeedometerTheme.current
    val textMeasurer = rememberTextMeasurer()

    val maxDial = transportMode.maxDial(primaryUnit)
    val targetFraction = (displaySpeed.toFloat() / maxDial).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "hybrid_cluster_sweep",
    )

    val animatedG by animateFloatAsState(
        targetValue = abs(longitudinalG.toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "hybrid_g_arc",
    )

    val signalStrength = (satellitesUsed / 10f).coerceIn(0f, 1f)
    val animatedSignal by animateFloatAsState(
        targetValue = signalStrength,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "hybrid_signal_arc",
    )

    val gaugeCd = stringResource(R.string.cd_hybrid_gauge)
    val dialFaceColor = theme.dialFaceColor
    val innerHubColor = theme.dialFaceCenterColor
    val tickBright = theme.dialTickMajorColor
    val tickDim = theme.dialTickMinorColor

    val amberColor = theme.secondaryAccent
    val orangeColor = theme.needleColor
    val crimsonColor = theme.dangerAccent
    val cyanColor = theme.primaryAccent

    val labelStyle = TextStyle(
        fontFamily = theme.metricFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        color = theme.dialNumberColor,
    )

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .semantics { contentDescription = gaugeCd }
            .testTag("hybrid_speed_gauge"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = min(size.width, size.height)
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = canvasSize * 0.49f
            val bezelWidth = canvasSize * 0.044f
            val faceR = outerR - bezelWidth * 0.85f
            val arcR = faceR * 0.89f
            val arcStroke = canvasSize * 0.022f
            val startAngle = 135f
            val totalSweep = 270f

            // Machined theme-styled outer bezel
            drawCircle(
                brush = Brush.linearGradient(
                    colors = theme.bezelColors,
                    start = Offset(center.x - outerR, center.y - outerR),
                    end = Offset(center.x + outerR, center.y + outerR),
                ),
                radius = outerR - bezelWidth * 0.4f,
                center = center,
                style = Stroke(width = bezelWidth),
            )

            // Recessed dial face
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (cockpit.isDark) Color(0xFF1D242E) else Color(0xFFE2E8F0),
                        dialFaceColor,
                    ),
                    center = center,
                    radius = faceR,
                ),
                radius = faceR,
                center = center,
            )

            val arcTopLeft = Offset(center.x - arcR, center.y - arcR)
            val arcSize = Size(arcR * 2f, arcR * 2f)

            // Base outer radial track
            drawArc(
                color = tickDim.copy(alpha = 0.35f),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = arcStroke, cap = StrokeCap.Round),
            )

            // Sweeping amber → orange → crimson radial progress arc
            val activeSweep = totalSweep * animatedFraction
            if (activeSweep > 0.5f) {
                // Soft glow under active arc
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(amberColor.copy(alpha = 0.30f), orangeColor.copy(alpha = 0.35f), crimsonColor.copy(alpha = 0.35f)),
                        start = Offset(center.x - arcR, center.y + arcR * 0.4f),
                        end = Offset(center.x + arcR, center.y + arcR * 0.4f),
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = arcStroke * 2.2f, cap = StrokeCap.Round),
                )

                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(amberColor, orangeColor, crimsonColor),
                        start = Offset(center.x - arcR, center.y),
                        end = Offset(center.x + arcR, center.y),
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = arcStroke, cap = StrokeCap.Round),
                )
            }

            // Outer tick marks + speed numerals scaled to the active transport mode
            val majorStep = transportMode.majorStep(primaryUnit)
            val minorStep = transportMode.minorStep(primaryUnit)
            val totalSteps = (maxDial / minorStep).toInt()
            val majorInterval = (majorStep / minorStep).toInt()
            val tickOuterR = arcR - arcStroke * 0.85f
            val labelR = faceR * 0.67f

            for (i in 0..totalSteps) {
                val valNum = i * minorStep
                val frac = valNum / maxDial
                val angleRad = (startAngle + frac * totalSweep) * (PI / 180.0)
                val isMajor = i % majorInterval == 0
                val isLit = frac <= animatedFraction + 0.005f
                val isLimitTick = speedAlertLimit > 0 && valNum >= speedAlertLimit

                val tickLen = if (isMajor) faceR * 0.075f else faceR * 0.036f
                val innerR = tickOuterR - tickLen
                val tickColor = when {
                    isLit && frac > 0.72f -> crimsonColor
                    isLit -> orangeColor
                    isLimitTick -> crimsonColor.copy(alpha = 0.6f)
                    isMajor -> tickBright.copy(alpha = 0.75f)
                    else -> tickDim.copy(alpha = 0.7f)
                }

                drawLine(
                    color = tickColor,
                    start = Offset(
                        center.x + (cos(angleRad) * innerR).toFloat(),
                        center.y + (sin(angleRad) * innerR).toFloat(),
                    ),
                    end = Offset(
                        center.x + (cos(angleRad) * tickOuterR).toFloat(),
                        center.y + (sin(angleRad) * tickOuterR).toFloat(),
                    ),
                    strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.1.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                if (isMajor) {
                    val text = valNum.toInt().toString()
                    val measured = textMeasurer.measure(
                        text = text,
                        style = labelStyle.copy(
                            fontSize = if (maxDial >= 1000f) 10.sp else 11.sp,
                            color = if (isLit) tickBright else tickBright.copy(alpha = 0.68f),
                        ),
                    )
                    val lx = center.x + (cos(angleRad) * labelR).toFloat() - measured.size.width / 2f
                    val ly = center.y + (sin(angleRad) * labelR).toFloat() - measured.size.height / 2f
                    drawText(measured, topLeft = Offset(lx, ly))
                }
            }

            // Inner side micro-arcs: Left = G-force (amber), Right = GPS satellite strength (cyan)
            val sideArcR = faceR * 0.515f
            val sideTopLeft = Offset(center.x - sideArcR, center.y - sideArcR)
            val sideSize = Size(sideArcR * 2f, sideArcR * 2f)

            // Left G-force track & active fill
            drawArc(
                color = tickDim.copy(alpha = 0.4f),
                startAngle = 148f,
                sweepAngle = 64f,
                useCenter = false,
                topLeft = sideTopLeft,
                size = sideSize,
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
            )
            if (animatedG > 0.02f) {
                drawArc(
                    color = amberColor,
                    startAngle = 148f + 64f * (1f - animatedG),
                    sweepAngle = 64f * animatedG,
                    useCenter = false,
                    topLeft = sideTopLeft,
                    size = sideSize,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Right GPS signal track & active fill
            drawArc(
                color = tickDim.copy(alpha = 0.4f),
                startAngle = 328f,
                sweepAngle = 64f,
                useCenter = false,
                topLeft = sideTopLeft,
                size = sideSize,
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
            )
            if (animatedSignal > 0.02f) {
                drawArc(
                    color = cyanColor,
                    startAngle = 328f,
                    sweepAngle = 64f * animatedSignal,
                    useCenter = false,
                    topLeft = sideTopLeft,
                    size = sideSize,
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Outer short-blade glowing hybrid needle (never covers the center digital screen!)
            val hubOuterR = faceR * 0.44f
            val needleAngleDeg = startAngle + animatedFraction * totalSweep + 90f
            rotate(degrees = needleAngleDeg, pivot = center) {
                val needleTop = center.y - arcR * 0.96f
                val needleBottom = center.y - hubOuterR * 0.94f

                drawLine(
                    color = orangeColor.copy(alpha = 0.4f),
                    start = Offset(center.x, needleBottom),
                    end = Offset(center.x, needleTop),
                    strokeWidth = 7.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFF7ED), orangeColor, crimsonColor),
                        startY = needleTop,
                        endY = needleBottom,
                    ),
                    start = Offset(center.x, needleBottom),
                    end = Offset(center.x, needleTop),
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Raised central circular carbon pod with machined rim
            drawCircle(
                color = if (cockpit.isDark) Color(0xFF06080B) else Color(0xFFCBD5E1),
                radius = hubOuterR + 4.dp.toPx(),
                center = center,
            )
            drawCircle(
                color = innerHubColor,
                radius = hubOuterR,
                center = center,
            )
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        if (cockpit.isDark) Color(0xFF7D8A99) else Color(0xFF94A3B8),
                        if (cockpit.isDark) Color(0xFF232C37) else Color(0xFFE2E8F0),
                    ),
                    start = Offset(center.x - hubOuterR, center.y - hubOuterR),
                    end = Offset(center.x + hubOuterR, center.y + hubOuterR),
                ),
                radius = hubOuterR,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        // Center crisp digital readout inside the raised circular hub
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val formattedSpeed = if (transportMode == TransportMode.WALK) {
                SpeedFormatters.formatSpeedOneDecimal(displaySpeed)
            } else {
                SpeedFormatters.formatSpeedInteger(displaySpeed)
            }
            val speedFontSize = when {
                formattedSpeed.length >= 4 -> 50.sp
                transportMode == TransportMode.WALK -> 56.sp
                else -> 68.sp
            }
            Text(
                text = formattedSpeed,
                fontFamily = theme.speedFontFamily,
                fontStyle = theme.speedFontStyle,
                fontWeight = FontWeight.Bold,
                fontSize = speedFontSize,
                lineHeight = (speedFontSize.value - 4f).sp,
                letterSpacing = (-1.5).sp,
                color = if (isOverSpeedLimit) crimsonColor else theme.textPrimary,
                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                modifier = Modifier.testTag("speed_primary_value"),
            )

            // Clickable KM/H or MPH label (amber/cyan split motif matching reference!)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onToggleUnit)
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .testTag("speed_unit_toggle_chip"),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (primaryUnit == SpeedUnit.KMH) {
                        Text(
                            text = "KM",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = amberColor,
                        )
                        Text(
                            text = "/",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "H",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = cyanColor,
                        )
                    } else {
                        Text(
                            text = "MPH",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = cyanColor,
                        )
                    }
                }
            }

            if (showDualUnit) {
                Text(
                    text = "${SpeedFormatters.formatSpeedOneDecimal(secondarySpeed)} ${secondaryUnit.shortLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("speed_secondary_value"),
                )
            }
        }

        // Integrated mini-compass / bearing indicator nestled cleanly in the bottom 90° opening
        MiniCompassBadge(
            bearingDeg = bearingDeg,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .testTag("hybrid_mini_compass"),
        )
    }
}

@Composable
private fun MiniCompassBadge(
    bearingDeg: Float?,
    modifier: Modifier = Modifier,
) {
    val cockpit = LocalCockpitColors.current
    val animatedBearing by animateFloatAsState(
        targetValue = bearingDeg ?: 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessLow,
        ),
        label = "compass_needle_rotation",
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (cockpit.isDark) Color(0xFF10151C).copy(alpha = 0.94f)
                else Color(0xFFFFFFFF).copy(alpha = 0.95f)
            )
            .border(1.dp, cockpit.bezelBorder, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (cockpit.isDark) Color(0xFF18202A) else Color(0xFFE2E8F0)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * 0.36f
                rotate(degrees = if (bearingDeg != null) -animatedBearing else 0f, pivot = c) {
                    // North tip (crimson/orange)
                    drawLine(
                        color = if (bearingDeg != null) Color(0xFFEF4444) else Color(0xFF64748B),
                        start = c,
                        end = Offset(c.x, c.y - r),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    // South tail (muted cyan/slate)
                    drawLine(
                        color = Color(0xFF94A3B8),
                        start = c,
                        end = Offset(c.x, c.y + r * 0.85f),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                drawCircle(color = Color.White, radius = 1.4.dp.toPx(), center = c)
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = SpeedFormatters.formatHeading(bearingDeg),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (bearingDeg != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
