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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Path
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
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCockpitColors
import com.example.ui.theme.LocalSpeedometerTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Classic circular automotive Analogue Gauge (0 to 240 km/h, or 0 to 150 mph)
 * featuring a brushed metallic bezel, precision major/medium/minor tick marks,
 * redline danger zone, and a physics-interpolated rotating needle.
 */
@Composable
fun AnalogueSpeedGauge(
    displaySpeed: Double,
    primaryUnit: SpeedUnit,
    tripDistanceMeters: Double,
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
    val majorStep = transportMode.majorStep(primaryUnit)
    val minorStep = transportMode.minorStep(primaryUnit)
    val startAngle = 135f
    val sweepAngle = 270f

    val targetAngle = ((displaySpeed.toFloat() / maxDial).coerceIn(0f, 1f)) * sweepAngle
    val needleSweep by animateFloatAsState(
        targetValue = targetAngle,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessLow,
        ),
        label = "analogue_needle_physics",
    )

    val gaugeCd = stringResource(R.string.cd_analogue_gauge)
    val dialFaceColor = theme.dialFaceColor
    val dialCenterColor = theme.dialFaceCenterColor
    val tickColorMajor = theme.dialTickMajorColor
    val tickColorMinor = theme.dialTickMinorColor
    val redlineColor = theme.dangerAccent
    val amberColor = theme.secondaryAccent
    val needleColor = if (isOverSpeedLimit) theme.dangerAccent else theme.needleColor
    val needleGlow = if (isOverSpeedLimit) theme.dangerAccent else theme.needleGlowColor

    val numberStyle = TextStyle(
        fontFamily = theme.metricFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        color = theme.dialNumberColor,
    )

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .semantics { contentDescription = gaugeCd }
            .testTag("analogue_speed_gauge"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = min(size.width, size.height)
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = canvasSize * 0.49f
            val bezelWidth = canvasSize * 0.048f
            val faceR = outerR - bezelWidth * 0.85f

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

            // Recessed inner bezel lip shadow
            drawCircle(
                color = if (cockpit.isDark) Color(0xFF050709) else Color(0xFF94A3B8),
                radius = faceR + 2.dp.toPx(),
                center = center,
                style = Stroke(width = 3.dp.toPx()),
            )

            // Deep dial face with subtle radial vignette
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(dialCenterColor, dialFaceColor),
                    center = Offset(center.x, center.y - faceR * 0.12f),
                    radius = faceR * 1.15f,
                ),
                radius = faceR,
                center = center,
            )

            // Fine subtle inner decorative concentric track
            val trackR = faceR * 0.90f
            drawArc(
                color = tickColorMinor.copy(alpha = 0.25f),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(center.x - trackR, center.y - trackR),
                size = Size(trackR * 2f, trackR * 2f),
                style = Stroke(width = 1.5.dp.toPx()),
            )

            // Redline high-speed zone band (last 25% of dial, or starting at user speed alert)
            val redStartValue = if (speedAlertLimit in 1..maxDial.toInt()) {
                speedAlertLimit.toFloat()
            } else {
                maxDial * 0.75f
            }
            val redStartFrac = (redStartValue / maxDial).coerceIn(0f, 1f)
            val redZoneR = faceR * 0.93f
            drawArc(
                brush = Brush.sweepGradient(
                    colorStops = arrayOf(
                        0.0f to amberColor,
                        0.6f to redlineColor,
                        1.0f to redlineColor,
                    ),
                    center = center,
                ),
                startAngle = startAngle + redStartFrac * sweepAngle,
                sweepAngle = (1f - redStartFrac) * sweepAngle,
                useCenter = false,
                topLeft = Offset(center.x - redZoneR, center.y - redZoneR),
                size = Size(redZoneR * 2f, redZoneR * 2f),
                style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Butt),
            )

            // Precision ticks & crisp scale numbers
            val totalSteps = (maxDial / minorStep).toInt()
            val tickOuterR = faceR * 0.90f
            val labelR = faceR * 0.67f
            val majorInterval = (majorStep / minorStep).toInt()
            val mediumInterval = (majorInterval / 2).coerceAtLeast(1)

            for (i in 0..totalSteps) {
                val value = i * minorStep
                val frac = value / maxDial
                val angleDeg = startAngle + frac * sweepAngle
                val angleRad = angleDeg * (PI / 180.0)
                val isMajor = i % majorInterval == 0
                val isMedium = !isMajor && i % mediumInterval == 0
                val isRed = value >= redStartValue

                val tickLen = when {
                    isMajor -> faceR * 0.11f
                    isMedium -> faceR * 0.072f
                    else -> faceR * 0.042f
                }
                val innerR = tickOuterR - tickLen
                drawLine(
                    color = when {
                        isRed && isMajor -> redlineColor
                        isRed -> redlineColor.copy(alpha = 0.72f)
                        isMajor -> tickColorMajor
                        isMedium -> tickColorMajor.copy(alpha = 0.75f)
                        else -> tickColorMinor.copy(alpha = 0.65f)
                    },
                    start = Offset(
                        center.x + (cos(angleRad) * innerR).toFloat(),
                        center.y + (sin(angleRad) * innerR).toFloat(),
                    ),
                    end = Offset(
                        center.x + (cos(angleRad) * tickOuterR).toFloat(),
                        center.y + (sin(angleRad) * tickOuterR).toFloat(),
                    ),
                    strokeWidth = when {
                        isMajor -> 2.8.dp.toPx()
                        isMedium -> 1.8.dp.toPx()
                        else -> 1.1.dp.toPx()
                    },
                    cap = StrokeCap.Round,
                )

                if (isMajor) {
                    val text = value.toInt().toString()
                    val measured = textMeasurer.measure(
                        text = text,
                        style = numberStyle.copy(
                            fontSize = if (maxDial >= 1000f) 11.sp else 12.sp,
                            color = if (isRed) redlineColor else tickColorMajor,
                        ),
                    )
                    val lx = center.x + (cos(angleRad) * labelR).toFloat() - measured.size.width / 2f
                    val ly = center.y + (sin(angleRad) * labelR).toFloat() - measured.size.height / 2f
                    drawText(measured, topLeft = Offset(lx, ly))
                }
            }

            // Needle drop shadow + glowing tapered motorsport pointer
            val totalNeedleRotation = startAngle + needleSweep + 90f
            val needleLength = faceR * 0.80f
            val tailLength = faceR * 0.18f

            rotate(degrees = totalNeedleRotation, pivot = center) {
                // Soft shadow offset
                val shadowPath = Path().apply {
                    moveTo(center.x + 2.dp.toPx(), center.y - needleLength + 3.dp.toPx())
                    lineTo(center.x + 5.5.dp.toPx(), center.y + tailLength + 3.dp.toPx())
                    lineTo(center.x - 1.5.dp.toPx(), center.y + tailLength + 3.dp.toPx())
                    close()
                }
                drawPath(shadowPath, color = Color.Black.copy(alpha = 0.42f))

                // Subtle needle glow aura
                drawLine(
                    color = needleGlow.copy(alpha = 0.34f),
                    start = Offset(center.x, center.y + tailLength * 0.4f),
                    end = Offset(center.x, center.y - needleLength),
                    strokeWidth = 7.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // Crisp tapered blade
                val needlePath = Path().apply {
                    moveTo(center.x, center.y - needleLength)
                    lineTo(center.x + 4.dp.toPx(), center.y + 4.dp.toPx())
                    lineTo(center.x + 5.dp.toPx(), center.y + tailLength)
                    lineTo(center.x - 5.dp.toPx(), center.y + tailLength)
                    lineTo(center.x - 4.dp.toPx(), center.y + 4.dp.toPx())
                    close()
                }
                drawPath(
                    path = needlePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White, needleColor, needleColor.copy(alpha = 0.72f)),
                        startY = center.y - needleLength,
                        endY = center.y + tailLength,
                    ),
                )
            }

            // Machined center hub cap
            drawCircle(
                color = if (cockpit.isDark) Color(0xFF0A0D12) else Color(0xFF334155),
                radius = faceR * 0.135f,
                center = center,
            )
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF94A3B8), Color(0xFF1E293B), Color(0xFF64748B)),
                    start = Offset(center.x - faceR * 0.12f, center.y - faceR * 0.12f),
                    end = Offset(center.x + faceR * 0.12f, center.y + faceR * 0.12f),
                ),
                radius = faceR * 0.12f,
                center = center,
                style = Stroke(width = 2.5.dp.toPx()),
            )
            drawCircle(
                color = needleColor,
                radius = faceR * 0.032f,
                center = center,
            )
        }

        // Authentic lower dial odometer + clickable unit toggle pill
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (cockpit.isDark) Color(0xFF141A22).copy(alpha = 0.9f)
                        else Color(0xFFE2E8F0)
                    )
                    .border(1.dp, cockpit.bezelBorder, RoundedCornerShape(50))
                    .clickable(onClick = onToggleUnit)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("speed_unit_toggle_chip"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = primaryUnit.shortLabel.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isOverSpeedLimit) redlineColor else cockpit.speedCruise,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "ODO ${SpeedFormatters.formatDistance(primaryUnit.convertDistance(tripDistanceMeters))} ${primaryUnit.distanceUnitLabel()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("speed_primary_value"),
            )
        }
    }
}
