package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TripEntity
import com.example.engine.SpeedUnit
import com.example.ui.SpeedFormatters
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.LocalCockpitColors
import java.util.Locale

@Composable
fun TripsScreen(
    trips: List<TripEntity>,
    speedUnit: SpeedUnit,
    onDeleteTrip: (TripEntity) -> Unit,
    onClearAllTrips: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cockpit = LocalCockpitColors.current
    var tripToDelete by remember { mutableStateOf<TripEntity?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val totalDistanceMeters = remember(trips) { trips.sumOf { it.distanceMeters } }
    val allTimeMaxMps = remember(trips) { trips.maxOfOrNull { it.maxSpeedMps } ?: 0.0 }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .fillMaxSize(),
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.trips_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.trips_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (trips.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.testTag("clear_all_trips_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = stringResource(R.string.action_clear_all),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Summary strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(cockpit.podSurface)
                    .border(1.dp, cockpit.bezelBorder, MaterialTheme.shapes.medium)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SummaryMetric(
                    label = stringResource(R.string.trips_summary_count),
                    value = trips.size.toString(),
                    unit = "",
                    modifier = Modifier.weight(0.75f),
                )
                SummaryMetric(
                    label = stringResource(R.string.trips_summary_distance),
                    value = SpeedFormatters.formatDistance(speedUnit.convertDistance(totalDistanceMeters)),
                    unit = speedUnit.distanceUnitLabel(),
                    modifier = Modifier.weight(1.1f),
                )
                SummaryMetric(
                    label = stringResource(R.string.trips_summary_top_speed),
                    value = SpeedFormatters.formatSpeedOneDecimal(speedUnit.convertSpeed(allTimeMaxMps)),
                    unit = speedUnit.shortLabel,
                    accent = cockpit.speedCruise,
                    modifier = Modifier.weight(1.15f),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (trips.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(cockpit.podSurfaceElevated)
                                .border(1.dp, cockpit.bezelBorder, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Route,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.trips_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.trips_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(items = trips, key = { it.id }) { trip ->
                        TripHistoryCard(
                            trip = trip,
                            onDeleteClick = { tripToDelete = trip },
                        )
                    }
                }
            }
        }
    }

    tripToDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { tripToDelete = null },
            title = { Text(stringResource(R.string.trips_delete_confirm_title)) },
            text = { Text(stringResource(R.string.trips_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTrip(pending)
                        tripToDelete = null
                    },
                ) {
                    Text(
                        stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { tripToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.trips_clear_confirm_title)) },
            text = { Text(stringResource(R.string.trips_clear_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllTrips()
                        showClearConfirm = false
                    },
                ) {
                    Text(
                        stringResource(R.string.action_clear_all),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    accent: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                color = accent,
                maxLines = 1,
            )
            if (unit.isNotEmpty()) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun TripHistoryCard(
    trip: TripEntity,
    onDeleteClick: () -> Unit,
) {
    val cockpit = LocalCockpitColors.current
    val recordedUnit = trip.recordedUnit()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(cockpit.podSurface)
            .border(1.dp, cockpit.bezelBorder, MaterialTheme.shapes.medium)
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 12.dp)
            .testTag("trip_item_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = SpeedFormatters.formatTripDate(trip.endedAtEpochMs),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = trip.unitSystem.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = cockpit.speedCruise,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(cockpit.statusWarnContainer)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = trip.filterMode,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.testTag("delete_trip_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_trip),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TripStatChip(
                icon = Icons.Rounded.Route,
                label = stringResource(R.string.metric_distance),
                value = "${SpeedFormatters.formatDistance(recordedUnit.convertDistance(trip.distanceMeters))} ${recordedUnit.distanceUnitLabel()}",
            )
            TripStatChip(
                icon = Icons.Rounded.Timer,
                label = stringResource(R.string.metric_duration),
                value = SpeedFormatters.formatDuration(trip.durationMs),
            )
            TripStatChip(
                icon = Icons.Rounded.Speed,
                label = stringResource(R.string.metric_avg_speed),
                value = "${SpeedFormatters.formatSpeedOneDecimal(recordedUnit.convertSpeed(trip.avgSpeedMps))} ${recordedUnit.shortLabel}",
            )
            TripStatChip(
                icon = Icons.Rounded.TrendingUp,
                label = stringResource(R.string.metric_max_speed),
                value = "${SpeedFormatters.formatSpeedOneDecimal(recordedUnit.convertSpeed(trip.maxSpeedMps))} ${recordedUnit.shortLabel}",
            )
        }

        if (trip.peakGForce > 0.05 || trip.gpsFixCount > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = String.format(Locale.US, "Peak %.2f G · %d GPS fixes", trip.peakGForce, trip.gpsFixCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TripStatChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
) {
    Column(horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
