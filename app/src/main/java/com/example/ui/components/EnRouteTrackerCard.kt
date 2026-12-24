package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.GpsStatus
import com.example.engine.RoutePoint
import com.example.engine.SpeedUnit
import com.example.engine.TransportMode
import com.example.engine.TripState
import com.example.ui.SpeedFormatters
import com.example.ui.theme.LocalCockpitColors
import com.example.ui.theme.LocalSpeedometerTheme
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt

data class ProjectedRoutePoint(
    val x: Float,
    val y: Float,
    val distanceMeters: Double,
    val isSegmentStart: Boolean,
    val bearingDeg: Float?,
)

data class RouteMilestone(
    val x: Float,
    val y: Float,
    val label: String,
)

private const val EARTH_RADIUS_METERS = 6_371_000.0

/**
 * Pure-Kotlin equirectangular tangent-plane projection that auto-fits any real GPS route
 * (from a short neighborhood walk to a long flight) inside the available radar canvas.
 */
fun projectRoutePoints(
    points: List<RoutePoint>,
    widthPx: Float,
    heightPx: Float,
    paddingHorizontalPx: Float,
    paddingTopPx: Float,
    paddingBottomPx: Float,
): List<ProjectedRoutePoint> {
    if (points.size < 2 || widthPx <= 0f || heightPx <= 0f) return emptyList()

    val originLat = points.first().latitude
    val originLon = points.first().longitude
    val cosLat = cos(Math.toRadians(originLat)).coerceAtLeast(0.05)

    val xs = DoubleArray(points.size)
    val ys = DoubleArray(points.size)
    var minX = Double.POSITIVE_INFINITY
    var maxX = Double.NEGATIVE_INFINITY
    var minY = Double.POSITIVE_INFINITY
    var maxY = Double.NEGATIVE_INFINITY

    for (i in points.indices) {
        val p = points[i]
        val mx = Math.toRadians(p.longitude - originLon) * EARTH_RADIUS_METERS * cosLat
        val my = -Math.toRadians(p.latitude - originLat) * EARTH_RADIUS_METERS
        xs[i] = mx
        ys[i] = my
        if (mx < minX) minX = mx
        if (mx > maxX) maxX = mx
        if (my < minY) minY = my
        if (my > maxY) maxY = my
    }

    val spanX = (maxX - minX).coerceAtLeast(1.0)
    val spanY = (maxY - minY).coerceAtLeast(1.0)
    val availW = (widthPx - paddingHorizontalPx * 2f).coerceAtLeast(1f)
    val availH = (heightPx - paddingTopPx - paddingBottomPx).coerceAtLeast(1f)
    val scale = min(availW / spanX, availH / spanY)

    val offsetX = paddingHorizontalPx + (availW - spanX * scale) / 2.0
    val offsetY = paddingTopPx + (availH - spanY * scale) / 2.0

    return List(points.size) { i ->
        val p = points[i]
        ProjectedRoutePoint(
            x = (offsetX + (xs[i] - minX) * scale).toFloat(),
            y = (offsetY + (ys[i] - minY) * scale).toFloat(),
            distanceMeters = p.distanceMeters,
            isSegmentStart = p.isSegmentStart,
            bearingDeg = p.bearingDeg,
        )
    }
}

fun computeRouteMilestones(
    projected: List<ProjectedRoutePoint>,
    unit: SpeedUnit,
    maxMarkers: Int,
): List<RouteMilestone> {
    if (projected.size < 2 || maxMarkers <= 0) return emptyList()
    val totalMeters = projected.last().distanceMeters
    if (totalMeters < 80.0) return emptyList()

    val stepMeters = when (unit) {
        SpeedUnit.KMH -> {
            val candidates = doubleArrayOf(
                100.0, 250.0, 500.0, 1_000.0, 2_000.0, 5_000.0,
                10_000.0, 25_000.0, 50_000.0, 100_000.0, 250_000.0,
            )
            candidates.firstOrNull { totalMeters / it <= maxMarkers } ?: 500_000.0
        }
        SpeedUnit.MPH -> {
            val mile = SpeedUnit.METERS_PER_MILE
            val candidates = doubleArrayOf(
                0.1 * mile, 0.25 * mile, 0.5 * mile, 1.0 * mile, 2.0 * mile,
                5.0 * mile, 10.0 * mile, 25.0 * mile, 50.0 * mile, 100.0 * mile,
            )
            candidates.firstOrNull { totalMeters / it <= maxMarkers } ?: (250.0 * mile)
        }
    }

    val milestones = mutableListOf<RouteMilestone>()
    var nextTarget = stepMeters
    val headSafeThreshold = totalMeters * 0.90

    for (pt in projected) {
        if (pt.distanceMeters >= nextTarget && pt.distanceMeters < headSafeThreshold) {
            milestones.add(
                RouteMilestone(
                    x = pt.x,
                    y = pt.y,
                    label = formatMilestoneDistance(nextTarget, unit),
                )
            )
            nextTarget += stepMeters
            if (milestones.size >= maxMarkers) break
        }
    }
    return milestones
}

private fun formatMilestoneDistance(meters: Double, unit: SpeedUnit): String = when (unit) {
    SpeedUnit.KMH -> {
        if (meters < 1_000.0) {
            "${meters.roundToInt()} m"
        } else {
            val km = meters / 1_000.0
            if (km % 1.0 == 0.0) "${km.toInt()} km" else String.format(Locale.US, "%.1f km", km)
        }
    }
    SpeedUnit.MPH -> {
        val mi = meters / SpeedUnit.METERS_PER_MILE
        if (mi < 1.0) {
            String.format(Locale.US, "%.2f mi", mi)
        } else if (mi % 1.0 == 0.0) {
            "${mi.toInt()} mi"
        } else {
            String.format(Locale.US, "%.1f mi", mi)
        }
    }
}

/**
 * Compact Cockpit card showing the live offline GPS route trail with the chosen category icon
 * (Walk, Cycle, Bike, Car, Train, Flight) positioned right at the head of the track.
 * Tapping opens the full-screen Route Tracker.
 */
@Composable
fun EnRouteTrackerCard(
    routePoints: List<RoutePoint>,
    transportMode: TransportMode,
    speedUnit: SpeedUnit,
    tripDistanceMeters: Double,
    tripState: TripState,
    gpsStatus: GpsStatus,
    bearingDeg: Float?,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cockpit = LocalCockpitColors.current
    val theme = LocalSpeedometerTheme.current
    val badgeText = stringResource(transportMode.trackerBadgeRes())
    val expandCd = stringResource(R.string.cd_expand_route_tracker)
    val tripLabel = stringResource(
        R.string.route_trip_chip_format,
        SpeedFormatters.formatDistance(speedUnit.convertDistance(tripDistanceMeters)),
        speedUnit.distanceUnitLabel(),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(168.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = if (cockpit.isDark) {
                        listOf(Color(0xFF0A1017), Color(0xFF060A0F))
                    } else {
                        listOf(Color(0xFFF1F5F9), Color(0xFFE2E8F0))
                    },
                )
            )
            .border(1.dp, cockpit.bezelBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onExpand)
            .semantics { contentDescription = expandCd }
            .testTag("en_route_tracker_card"),
    ) {
        RouteRadarCanvas(
            routePoints = routePoints,
            transportMode = transportMode,
            speedUnit = speedUnit,
            tripState = tripState,
            gpsStatus = gpsStatus,
            liveBearingDeg = bearingDeg,
            showMilestoneLabels = false,
            maxMilestones = 3,
            paddingTopDp = 42f,
            paddingBottomDp = 24f,
            paddingHorizontalDp = 28f,
            modifier = Modifier.fillMaxSize(),
        )

        // Top overlay: category tracker badge + trip distance chip + expand icon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (cockpit.isDark) Color(0xFF141E28).copy(alpha = 0.88f)
                        else Color.White.copy(alpha = 0.88f)
                    )
                    .border(1.dp, cockpit.bezelBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (tripState == TripState.TRACKING && gpsStatus == GpsStatus.LOCKED) {
                                theme.primaryAccent
                            } else {
                                theme.textMuted
                            }
                        ),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tripLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (cockpit.isDark) Color(0xFF141E28).copy(alpha = 0.88f)
                            else Color.White.copy(alpha = 0.88f)
                        )
                        .border(1.dp, cockpit.bezelBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(
                            if (cockpit.isDark) Color(0xFF141E28).copy(alpha = 0.88f)
                            else Color.White.copy(alpha = 0.88f)
                        )
                        .border(1.dp, cockpit.bezelBorder, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = null,
                        tint = theme.primaryAccent,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

/**
 * Reusable tactical radar grid + glowing polyline route canvas with live category icon puck.
 * Renders strictly real GPS coordinates; when fewer than 2 points are recorded yet, displays a
 * clean pulsing origin radar with the active category icon and an honest standby hint.
 */
@Composable
fun RouteRadarCanvas(
    routePoints: List<RoutePoint>,
    transportMode: TransportMode,
    speedUnit: SpeedUnit,
    tripState: TripState,
    gpsStatus: GpsStatus,
    liveBearingDeg: Float?,
    showMilestoneLabels: Boolean,
    maxMilestones: Int,
    paddingTopDp: Float,
    paddingBottomDp: Float,
    paddingHorizontalDp: Float,
    modifier: Modifier = Modifier,
) {
    val cockpit = LocalCockpitColors.current
    val theme = LocalSpeedometerTheme.current
    val density = LocalDensity.current
    val modeLabel = stringResource(transportMode.labelRes())
    val iconCd = stringResource(R.string.cd_route_icon_format, modeLabel)

    val pulseTransition = rememberInfiniteTransition(label = "route_radar_pulse")
    val pulseFraction by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_ring",
    )

    val gridLineColor = if (cockpit.isDark) {
        theme.primaryAccent.copy(alpha = 0.08f)
    } else {
        Color(0xFF64748B).copy(alpha = 0.14f)
    }
    val radarRingColor = if (cockpit.isDark) {
        theme.primaryAccent.copy(alpha = 0.13f)
    } else {
        theme.primaryAccent.copy(alpha = 0.18f)
    }
    val accentStart = theme.primaryAccent
    val accentEnd = theme.secondaryAccent

    BoxWithConstraints(modifier = modifier) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val padH = with(density) { paddingHorizontalDp.dp.toPx() }
        val padT = with(density) { paddingTopDp.dp.toPx() }
        val padB = with(density) { paddingBottomDp.dp.toPx() }

        val projected = remember(routePoints, widthPx, heightPx, padH, padT, padB) {
            projectRoutePoints(routePoints, widthPx, heightPx, padH, padT, padB)
        }
        val milestones = remember(projected, speedUnit, maxMilestones) {
            computeRouteMilestones(projected, speedUnit, maxMilestones)
        }

        val hasRoute = projected.size >= 2
        val headPoint = projected.lastOrNull()
        val headX = headPoint?.x ?: (widthPx / 2f)
        val headY = headPoint?.y ?: (heightPx * if (showMilestoneLabels) 0.45f else 0.56f)

        // Compute directional heading angle in degrees (0° = North/Up) from latest segment or GPS bearing
        val headingDeg = remember(projected, liveBearingDeg) {
            if (projected.size >= 2) {
                val p2 = projected.last()
                val p1 = projected[projected.lastIndex - 1]
                val dx = p2.x - p1.x
                val dy = p2.y - p1.y
                if (dx * dx + dy * dy > 1f) {
                    (Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0).toFloat()
                } else {
                    liveBearingDeg ?: 0f
                }
            } else {
                liveBearingDeg ?: 0f
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h * if (showMilestoneLabels) 0.45f else 0.56f)

            // Tactical grid lines
            val gridStep = 28.dp.toPx()
            var gx = center.x % gridStep
            while (gx < w) {
                drawLine(gridLineColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                gx += gridStep
            }
            var gy = center.y % gridStep
            while (gy < h) {
                drawLine(gridLineColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                gy += gridStep
            }

            // Concentric radar range rings & crosshairs
            val maxRingR = min(w, h) * 0.48f
            for (rFrac in floatArrayOf(0.35f, 0.68f, 1.0f)) {
                drawCircle(
                    color = radarRingColor,
                    radius = maxRingR * rFrac,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            drawLine(
                color = radarRingColor,
                start = Offset(center.x - maxRingR * 1.05f, center.y),
                end = Offset(center.x + maxRingR * 1.05f, center.y),
                strokeWidth = 0.8.dp.toPx(),
            )
            drawLine(
                color = radarRingColor,
                start = Offset(center.x, center.y - maxRingR * 1.05f),
                end = Offset(center.x, center.y + maxRingR * 1.05f),
                strokeWidth = 0.8.dp.toPx(),
            )

            // Pulsing radar ring at the live head position
            val pulseRadius = (18.dp.toPx() + pulseFraction * 30.dp.toPx())
            drawCircle(
                color = accentStart.copy(alpha = (1f - pulseFraction) * 0.36f),
                radius = pulseRadius,
                center = Offset(headX, headY),
                style = Stroke(width = 1.8.dp.toPx()),
            )

            if (hasRoute) {
                // Build glowing route path (breaking cleanly across pause/resume segments)
                val path = Path()
                projected.forEachIndexed { idx, pt ->
                    if (idx == 0 || pt.isSegmentStart) {
                        path.moveTo(pt.x, pt.y)
                    } else {
                        path.lineTo(pt.x, pt.y)
                    }
                }

                // Wide ambient glow trail
                drawPath(
                    path = path,
                    color = accentStart.copy(alpha = if (cockpit.isDark) 0.22f else 0.16f),
                    style = Stroke(
                        width = if (showMilestoneLabels) 16.dp.toPx() else 12.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
                // Medium neon halo
                drawPath(
                    path = path,
                    color = accentStart.copy(alpha = 0.48f),
                    style = Stroke(
                        width = if (showMilestoneLabels) 7.dp.toPx() else 5.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
                // Crisp luminous inner route line
                drawPath(
                    path = path,
                    brush = Brush.linearGradient(
                        colors = listOf(accentStart, accentEnd),
                        start = Offset(projected.first().x, projected.first().y),
                        end = Offset(headX, headY),
                    ),
                    style = Stroke(
                        width = if (showMilestoneLabels) 3.2.dp.toPx() else 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Origin pin dot
                val startPt = projected.first()
                drawCircle(
                    color = accentStart.copy(alpha = 0.35f),
                    radius = 7.dp.toPx(),
                    center = Offset(startPt.x, startPt.y),
                )
                drawCircle(
                    color = Color.White,
                    radius = 3.2.dp.toPx(),
                    center = Offset(startPt.x, startPt.y),
                )

                // Milestone dots along the route
                milestones.forEach { ms ->
                    drawCircle(
                        color = accentStart.copy(alpha = 0.4f),
                        radius = 5.5.dp.toPx(),
                        center = Offset(ms.x, ms.y),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 2.6.dp.toPx(),
                        center = Offset(ms.x, ms.y),
                    )
                }

                // Subtle directional headlight/radar cone pointing along travel heading
                rotate(degrees = headingDeg, pivot = Offset(headX, headY)) {
                    val coneSize = 42.dp.toPx()
                    drawArc(
                        brush = Brush.radialGradient(
                            colors = listOf(accentStart.copy(alpha = 0.35f), Color.Transparent),
                            center = Offset(headX, headY),
                            radius = coneSize,
                        ),
                        startAngle = -112f,
                        sweepAngle = 44f,
                        useCenter = true,
                        topLeft = Offset(headX - coneSize, headY - coneSize),
                        size = Size(coneSize * 2f, coneSize * 2f),
                    )
                }
            }
        }

        // Milestone pill labels (expanded route tracker)
        if (showMilestoneLabels && milestones.isNotEmpty()) {
            milestones.forEach { ms ->
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (ms.x + 12f).roundToInt(),
                                y = (ms.y - 26f).roundToInt().coerceAtLeast(0),
                            )
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (cockpit.isDark) Color(0xFF0E1722).copy(alpha = 0.9f)
                            else Color.White.copy(alpha = 0.92f)
                        )
                        .border(1.dp, accentStart.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = ms.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Live category icon puck positioned at the exact route head (or center in standby)
        val puckSize = if (showMilestoneLabels) 46.dp else 36.dp
        val puckSizePx = with(density) { puckSize.toPx() }
        val iconSize = if (showMilestoneLabels) 26.dp else 20.dp

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (headX - puckSizePx / 2f).roundToInt(),
                        y = (headY - puckSizePx / 2f).roundToInt(),
                    )
                }
                .size(puckSize)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentStart.copy(alpha = if (cockpit.isDark) 0.36f else 0.22f),
                            if (cockpit.isDark) Color(0xFF0C141D) else Color.White,
                        )
                    )
                )
                .border(
                    width = 1.6.dp,
                    brush = Brush.linearGradient(colors = listOf(accentStart, accentEnd)),
                    shape = CircleShape,
                )
                .semantics { contentDescription = iconCd }
                .testTag("route_category_icon"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = transportMode.iconVector(),
                contentDescription = null,
                tint = accentStart,
                modifier = Modifier
                    .size(iconSize)
                    .then(
                        if (transportMode.rotatesWithBearing()) {
                            Modifier.graphicsLayer { rotationZ = headingDeg }
                        } else {
                            Modifier
                        }
                    ),
            )
        }

        // Honest standby hint when no movement path has been recorded yet
        if (!hasRoute) {
            val hintText = when {
                gpsStatus != GpsStatus.LOCKED -> stringResource(R.string.route_standby_no_gps)
                tripState == TripState.TRACKING -> stringResource(R.string.route_standby_tracking)
                else -> stringResource(R.string.route_standby_idle)
            }
            Text(
                text = hintText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (showMilestoneLabels) 20.dp else 10.dp),
            )
        }
    }
}
