package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Bold, high-contrast Digital Speed Gauge inspired by glowing segmented LED clusters:
 * segmented 240° dynamic progress arc, radiant comet tip dot, massive tabular readout,
 * and integrated trip stats (Max Speed, Avg Speed, Distance) directly underneath.
 */
@Composable
fun DigitalSpeedGauge(
    displaySpeed: Double,
    primaryUnit: SpeedUnit,
    secondarySpeed: Double,
    secondaryUnit: SpeedUnit,
    showDualUnit: Boolean,
    maxSpeedMps: Double,
    avgSpeedMps: Double,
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
    val targetFraction = (displaySpeed.toFloat() / maxDial).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "digital_segment_arc",
    )

    val activeColor by animateColorAsState(
        targetValue = when {
            isOverSpeedLimit -> theme.dangerAccent
            animatedFraction > 0.78f -> theme.secondaryAccent
            else -> theme.primaryAccent
        },
        animationSpec = tween(200),
        label = "digital_accent_color",
    )

    val gaugeCd = stringResource(R.string.cd_digital_gauge)
    val unlitSegmentColor = theme.dialTrackColor
    val scaleLabelStyle = TextStyle(
        fontFamily = theme.metricFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        color = theme.dialNumberColor,
    )
    val spacedUnit = rememberSpacedUnit(primaryUnit)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("digital_speed_gauge"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .aspectRatio(1.06f)
                .semantics { contentDescription = gaugeCd },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvasSize = min(size.width, size.height)
                val center = Offset(size.width / 2f, size.height * 0.54f)
                val segRadius = canvasSize * 0.445f
                val segStroke = canvasSize * 0.048f
                val startAngle = 152f
                val totalSweep = 236f

                val totalSegments = 40
                val gapDeg = 2.1f
                val segSweep = (totalSweep - gapDeg * (totalSegments - 1)) / totalSegments
                val litSegments = (animatedFraction * totalSegments).toInt()
                val partialFrac = (animatedFraction * totalSegments) - litSegments

                // Subtle ambient glow behind center digits
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeColor.copy(alpha = if (cockpit.isDark) 0.14f else 0.08f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = segRadius * 0.95f,
                    ),
                    radius = segRadius * 0.95f,
                    center = center,
                )

                val arcTopLeft = Offset(center.x - segRadius, center.y - segRadius)
                val arcSize = Size(segRadius * 2f, segRadius * 2f)

                // Draw segmented LED blocks
                for (i in 0 until totalSegments) {
                    val segStart = startAngle + i * (segSweep + gapDeg)
                    val segFrac = (i + 1).toFloat() / totalSegments
                    val isOverTick = speedAlertLimit > 0 && (segFrac * maxDial) >= speedAlertLimit
                    val isLit = i < litSegments
                    val isLeading = i == litSegments && partialFrac > 0.08f

                    val segColor = when {
                        isLit && isOverSpeedLimit -> cockpit.speedDanger
                        isLit && segFrac > 0.80f -> cockpit.speedCruise
                        isLit -> activeColor
                        isLeading -> activeColor.copy(alpha = (0.35f + partialFrac * 0.65f).coerceIn(0f, 1f))
                        isOverTick -> cockpit.speedDanger.copy(alpha = 0.25f)
                        else -> unlitSegmentColor
                    }

                    if (isLit) {
                        // Outer soft LED glow halo per lit segment
                        drawArc(
                            color = segColor.copy(alpha = if (cockpit.isDark) 0.26f else 0.16f),
                            startAngle = segStart,
                            sweepAngle = segSweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = segStroke * 1.55f, cap = StrokeCap.Butt),
                        )
                    }

                    drawArc(
                        color = segColor,
                        startAngle = segStart,
                        sweepAngle = segSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = segStroke, cap = StrokeCap.Butt),
                    )
                }

                // Scale numbers positioned neatly inside the segmented ring for the active transport mode
                val labelValues = transportMode.digitalLabels(primaryUnit)
                val labelRadius = segRadius - segStroke * 1.25f
                labelValues.forEach { value ->
                    val frac = value / maxDial
                    val rad = (startAngle + frac * totalSweep) * (PI / 180.0)
                    val measured = textMeasurer.measure(
                        text = value.toString(),
                        style = scaleLabelStyle.copy(
                            color = if (frac <= animatedFraction + 0.02f) {
                                activeColor
                            } else {
                                if (cockpit.isDark) Color(0xFF6B7C8F) else Color(0xFF64748B)
                            },
                        ),
                    )
                    val lx = center.x + (cos(rad) * labelRadius).toFloat() - measured.size.width / 2f
                    val ly = center.y + (sin(rad) * labelRadius).toFloat() - measured.size.height / 2f
                    drawText(measured, topLeft = Offset(lx, ly))
                }

                // Radiant glowing comet dot at tip of active progress arc
                val tipRad = (startAngle + animatedFraction * totalSweep) * (PI / 180.0)
                val tipPos = Offset(
                    x = center.x + (cos(tipRad) * segRadius).toFloat(),
                    y = center.y + (sin(tipRad) * segRadius).toFloat(),
                )
                drawCircle(
                    color = activeColor.copy(alpha = 0.45f),
                    radius = segStroke * 0.95f,
                    center = tipPos,
                )
                drawCircle(
                    color = Color.White,
                    radius = segStroke * 0.34f,
                    center = tipPos,
                )
            }

            // Bold, high-contrast italic-lean digital center readout
            Column(
                modifier = Modifier.padding(top = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (isOverSpeedLimit) {
                    Text(
                        text = stringResource(R.string.speed_alert_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = cockpit.speedDanger,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(cockpit.statusErrorContainer)
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    )
                }

                val formattedSpeed = if (transportMode == TransportMode.WALK) {
                    SpeedFormatters.formatSpeedOneDecimal(displaySpeed)
                } else {
                    SpeedFormatters.formatSpeedInteger(displaySpeed)
                }
                val speedFontSize = when {
                    formattedSpeed.length >= 4 -> 78.sp
                    transportMode == TransportMode.WALK -> 86.sp
                    else -> 98.sp
                }

                Text(
                    text = formattedSpeed,
                    fontFamily = theme.speedFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontStyle = if (theme.isDark) FontStyle.Italic else theme.speedFontStyle,
                    fontSize = speedFontSize,
                    lineHeight = (speedFontSize.value - 6f).sp,
                    letterSpacing = (-2).sp,
                    color = activeColor,
                    style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.testTag("speed_primary_value"),
                )

                // Spaced unit toggle button (tap to switch km/h ↔ mph)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onToggleUnit)
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("speed_unit_toggle_chip"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = spacedUnit,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 2.2.sp,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(54.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(50))
                                .background(activeColor.copy(alpha = 0.7f)),
                        )
                    }
                }

                if (showDualUnit) {
                    Text(
                        text = "${SpeedFormatters.formatSpeedOneDecimal(secondarySpeed)} ${secondaryUnit.shortLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("speed_secondary_value"),
                    )
                }
            }
        }

        // Trip stats directly underneath the Digital Gauge (Max Speed, Avg Speed, Distance)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(cockpit.podSurface)
                .border(1.dp, cockpit.bezelBorder, MaterialTheme.shapes.medium)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InlineTripStat(
                label = stringResource(R.string.metric_max_speed),
                value = SpeedFormatters.formatSpeedOneDecimal(primaryUnit.convertSpeed(maxSpeedMps)),
                unit = primaryUnit.shortLabel,
                accentColor = cockpit.speedCruise,
                modifier = Modifier
                    .weight(1f)
                    .testTag("metric_max_speed"),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(34.dp)
                    .background(cockpit.bezelBorder),
            )
            InlineTripStat(
                label = stringResource(R.string.metric_avg_speed),
                value = SpeedFormatters.formatSpeedOneDecimal(primaryUnit.convertSpeed(avgSpeedMps)),
                unit = primaryUnit.shortLabel,
                accentColor = cockpit.speedNormal,
                modifier = Modifier
                    .weight(1f)
                    .testTag("metric_avg_speed"),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(34.dp)
                    .background(cockpit.bezelBorder),
            )
            InlineTripStat(
                label = stringResource(R.string.metric_distance),
                value = SpeedFormatters.formatDistance(primaryUnit.convertDistance(tripDistanceMeters)),
                unit = primaryUnit.distanceUnitLabel(),
                accentColor = cockpit.statusGood,
                modifier = Modifier
                    .weight(1f)
                    .testTag("metric_distance"),
            )
        }
    }
}

@Composable
private fun InlineTripStat(
    label: String,
    value: String,
    unit: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = accentColor,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }
    }
}

private fun rememberSpacedUnit(unit: SpeedUnit): String = when (unit) {
    SpeedUnit.KMH -> "KM / H"
    SpeedUnit.MPH -> "MPH"
}
