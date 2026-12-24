package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.SpeedSamplePoint
import com.example.engine.SpeedUnit
import com.example.ui.theme.LocalCockpitColors
import kotlin.math.max

@Composable
fun SpeedComparisonChart(
    samples: List<SpeedSamplePoint>,
    unit: SpeedUnit,
    modifier: Modifier = Modifier,
) {
    val cockpit = LocalCockpitColors.current
    val filteredColor = cockpit.speedNormal
    val rawColor = cockpit.speedCruise
    val gridColor = cockpit.bezelBorder.copy(alpha = 0.55f)
    val chartCd = stringResource(R.string.cd_speed_chart)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.diag_chart_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                LegendDot(color = filteredColor, label = stringResource(R.string.diag_legend_filtered))
                Spacer(modifier = Modifier.width(12.dp))
                LegendDot(color = rawColor, label = stringResource(R.string.diag_legend_raw))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .semantics { contentDescription = chartCd },
            contentAlignment = Alignment.Center,
        ) {
            if (samples.size < 2) {
                Text(
                    text = stringResource(R.string.gps_status_searching),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val padY = 8.dp.toPx()
                    val usableH = h - padY * 2f

                    // Subtle horizontal gridlines
                    for (i in 0..3) {
                        val y = padY + (usableH * i / 3f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    val maxVal = max(
                        10.0,
                        samples.maxOf {
                            max(unit.convertSpeed(it.rawSpeedMps), unit.convertSpeed(it.filteredSpeedMps))
                        } * 1.15,
                    )

                    val rawPath = Path()
                    val filtPath = Path()
                    val fillPath = Path()
                    val stepX = w / (samples.size - 1).coerceAtLeast(1)

                    samples.forEachIndexed { idx, pt ->
                        val x = idx * stepX
                        val rawY = padY + usableH * (1f - (unit.convertSpeed(pt.rawSpeedMps) / maxVal).toFloat().coerceIn(0f, 1f))
                        val filtY = padY + usableH * (1f - (unit.convertSpeed(pt.filteredSpeedMps) / maxVal).toFloat().coerceIn(0f, 1f))

                        if (idx == 0) {
                            rawPath.moveTo(x, rawY)
                            filtPath.moveTo(x, filtY)
                            fillPath.moveTo(x, h - padY)
                            fillPath.lineTo(x, filtY)
                        } else {
                            rawPath.lineTo(x, rawY)
                            filtPath.lineTo(x, filtY)
                            fillPath.lineTo(x, filtY)
                        }
                        if (idx == samples.lastIndex) {
                            fillPath.lineTo(x, h - padY)
                            fillPath.close()
                        }
                    }

                    // Soft gradient beneath filtered curve
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                filteredColor.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                            startY = padY,
                            endY = h - padY,
                        ),
                    )

                    // Raw GPS dashed line
                    drawPath(
                        path = rawPath,
                        color = rawColor.copy(alpha = 0.85f),
                        style = Stroke(
                            width = 1.6.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        ),
                    )

                    // Filtered speed crisp solid line
                    drawPath(
                        path = filtPath,
                        color = filteredColor,
                        style = Stroke(
                            width = 2.6.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
