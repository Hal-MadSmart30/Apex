package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.SpeedFormatters
import com.example.ui.SpeedometerUiState
import com.example.ui.components.RouteRadarCanvas
import com.example.ui.components.iconVector
import com.example.ui.components.labelRes
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalCockpitColors
import com.example.ui.theme.LocalSpeedometerTheme

/**
 * Full-screen offline en-route tracker displaying the real GPS polyline trail,
 * auto-scaled distance milestones, active category icon puck, GNSS telemetry overlay,
 * trip summary strip, and a Collapse to Speedometer action.
 */
@Composable
fun RouteTrackerScreen(
    uiState: SpeedometerUiState,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onCollapse)

    val cockpit = LocalCockpitColors.current
    val theme = LocalSpeedometerTheme.current
    val telemetry = uiState.telemetry
    val prefs = uiState.preferences
    val mode = prefs.transportMode
    val unit = prefs.speedUnit
    val modeName = stringResource(mode.labelRes())

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (cockpit.isDark) {
                        listOf(Color(0xFF0A111A), Color(0xFF05080D))
                    } else {
                        listOf(Color(0xFFF1F5F9), Color(0xFFE2E8F0))
                    },
                )
            )
            .testTag("route_tracker_screen"),
    ) {
        // Full-bleed tactical GPS route radar canvas
        RouteRadarCanvas(
            routePoints = telemetry.routePoints,
            transportMode = mode,
            speedUnit = unit,
            tripState = uiState.tripState,
            gpsStatus = telemetry.gpsStatus,
            liveBearingDeg = telemetry.bearingDeg,
            showMilestoneLabels = true,
            maxMilestones = 6,
            paddingTopDp = 112f,
            paddingBottomDp = 248f,
            paddingHorizontalDp = 36f,
            modifier = Modifier.fillMaxSize(),
        )

        // Top header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.testTag("route_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_to_cockpit),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = stringResource(R.string.route_tracker_title_format, modeName),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Active transport category mode chip
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (cockpit.isDark) Color(0xFF102030).copy(alpha = 0.9f)
                        else Color.White.copy(alpha = 0.92f)
                    )
                    .border(1.dp, theme.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = mode.iconVector(),
                    contentDescription = null,
                    tint = theme.primaryAccent,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.route_mode_chip_format, modeName),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = theme.primaryAccent,
                )
            }
        }

        // Floating live speed pill top-right beneath header
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 64.dp, end = 16.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    if (cockpit.isDark) Color(0xFF0D151F).copy(alpha = 0.9f)
                    else Color.White.copy(alpha = 0.92f)
                )
                .border(1.dp, theme.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Speed,
                contentDescription = null,
                tint = theme.primaryAccent,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = SpeedFormatters.formatSpeedInteger(uiState.currentDisplaySpeed),
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = theme.primaryAccent,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = unit.shortLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Bottom telemetry readout + summary stats card + collapse button
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Subtle offline GNSS status lines
            Column(
                modifier = Modifier
                    .border(
                        width = 0.dp,
                        color = Color.Transparent,
                    )
                    .padding(start = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.route_signal_label),
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.route_points_format, telemetry.routePoints.size),
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        R.string.route_heading_format,
                        SpeedFormatters.formatHeading(telemetry.bearingDeg),
                    ),
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Glass telemetry summary card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (cockpit.isDark) Color(0xFF0E1621).copy(alpha = 0.94f)
                        else Color.White.copy(alpha = 0.95f)
                    )
                    .border(1.dp, cockpit.bezelBorder, RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    RouteSummaryStat(
                        icon = Icons.Rounded.Timer,
                        label = stringResource(R.string.metric_duration),
                        value = SpeedFormatters.formatDuration(telemetry.tripDurationMs),
                        modifier = Modifier.weight(1f),
                    )
                    RouteSummaryStat(
                        icon = Icons.Rounded.Route,
                        label = stringResource(R.string.metric_distance),
                        value = "${SpeedFormatters.formatDistance(unit.convertDistance(telemetry.tripDistanceMeters))} ${unit.distanceUnitLabel()}",
                        modifier = Modifier.weight(1f),
                    )
                    RouteSummaryStat(
                        icon = Icons.Rounded.Speed,
                        label = stringResource(R.string.metric_avg_speed),
                        value = "${SpeedFormatters.formatSpeedInteger(unit.convertSpeed(telemetry.averageSpeedMps))} ${unit.shortLabel}",
                        modifier = Modifier.weight(1f),
                    )
                    RouteSummaryStat(
                        icon = Icons.Rounded.TrendingUp,
                        label = stringResource(R.string.metric_max_speed),
                        value = "${SpeedFormatters.formatSpeedInteger(unit.convertSpeed(telemetry.maxSpeedMps))} ${unit.shortLabel}",
                        modifier = Modifier.weight(1f),
                    )
                }

                FilledTonalButton(
                    onClick = onCollapse,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("collapse_route_tracker_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = theme.primaryAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.route_collapse_action),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteSummaryStat(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = ChakraPetchFamily,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
