package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.FilterMode
import com.example.engine.ImuSource
import com.example.engine.SpeedUnit
import com.example.ui.SpeedFormatters
import com.example.ui.SpeedometerUiState
import com.example.ui.components.SpeedComparisonChart
import com.example.ui.theme.LocalCockpitColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TuningScreen(
    uiState: SpeedometerUiState,
    onSelectUnit: (SpeedUnit) -> Unit,
    onSetDualUnit: (Boolean) -> Unit,
    onSetDarkMode: (Boolean) -> Unit,
    onOpenThemes: () -> Unit,
    onSetHudMirror: (Boolean) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetSpeedAlertLimit: (Int) -> Unit,
    onSetHapticAlert: (Boolean) -> Unit,
    onSetAudioAlert: (Boolean) -> Unit,
    onSelectFilterMode: (FilterMode) -> Unit,
    onSetProcessNoiseQ: (Double) -> Unit,
    onSetMeasurementNoiseR: (Double) -> Unit,
    onSetEmaAlpha: (Double) -> Unit,
    onRestoreFilterDefaults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prefs = uiState.preferences
    val telemetry = uiState.telemetry
    val unit = prefs.speedUnit
    val filterConfig = prefs.filterConfig
    val cockpit = LocalCockpitColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.tuning_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.tuning_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Live Sensor Diagnostics Card (Raw vs Filtered Sparkline + Hardware Readouts)
            SectionCard(title = stringResource(R.string.section_diagnostics)) {
                SpeedComparisonChart(
                    samples = telemetry.speedHistory,
                    unit = unit,
                )
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = cockpit.bezelBorder)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DiagnosticValue(
                        label = stringResource(R.string.diag_raw_speed),
                        value = "${SpeedFormatters.formatSpeedOneDecimal(unit.convertSpeed(telemetry.rawSpeedMps))} ${unit.shortLabel}",
                        modifier = Modifier.weight(1f),
                    )
                    DiagnosticValue(
                        label = stringResource(R.string.diag_filtered_speed),
                        value = "${SpeedFormatters.formatSpeedOneDecimal(unit.convertSpeed(telemetry.filteredSpeedMps))} ${unit.shortLabel}",
                        modifier = Modifier.weight(1f),
                    )
                    DiagnosticValue(
                        label = stringResource(R.string.diag_jitter_delta),
                        value = "${SpeedFormatters.formatSpeedOneDecimal(unit.convertSpeed(telemetry.filterDeltaMps))}",
                        modifier = Modifier.weight(0.85f),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DiagnosticValue(
                        label = stringResource(R.string.diag_accel_vec),
                        value = String.format(Locale.US, "%.2f m/s²", telemetry.linearAccelMps2),
                        modifier = Modifier.weight(1f),
                    )
                    DiagnosticValue(
                        label = stringResource(R.string.diag_variance),
                        value = String.format(Locale.US, "%.2f", telemetry.kalmanVarianceP),
                        modifier = Modifier.weight(1f),
                    )
                    DiagnosticValue(
                        label = stringResource(R.string.diag_gps_fixes),
                        value = telemetry.gpsFixCount.toString(),
                        modifier = Modifier.weight(0.85f),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val imuLabel = when (telemetry.imuSource) {
                        ImuSource.LINEAR_ACCELERATION -> stringResource(R.string.diag_sensor_linear)
                        ImuSource.ACCELEROMETER_HPF -> stringResource(R.string.diag_sensor_accel_hpf)
                        ImuSource.UNAVAILABLE -> stringResource(R.string.diag_sensor_unavailable)
                    }
                    DiagnosticValue(
                        label = stringResource(R.string.diag_imu_source),
                        value = imuLabel,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(
                            if (telemetry.isStandstillLocked) R.string.diag_zupt_active else R.string.diag_zupt_inactive
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (telemetry.isStandstillLocked) cockpit.statusGood else cockpit.speedNormal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (telemetry.isStandstillLocked) cockpit.statusGoodContainer else MaterialTheme.colorScheme.primaryContainer
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                DiagnosticValue(
                    label = stringResource(R.string.metric_coordinates),
                    value = SpeedFormatters.formatCoordinate(telemetry.latitude, telemetry.longitude),
                )
            }

            // Speed Filter Engine Tuning Card
            SectionCard(title = stringResource(R.string.section_filter)) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("filter_mode_selector"),
                ) {
                    val modes = listOf(
                        FilterMode.KALMAN to stringResource(R.string.filter_kalman),
                        FilterMode.EMA to stringResource(R.string.filter_ema),
                        FilterMode.RAW to stringResource(R.string.filter_raw),
                    )
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = filterConfig.mode == mode,
                            onClick = { onSelectFilterMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (filterConfig.mode) {
                    FilterMode.KALMAN -> {
                        TuningSlider(
                            label = stringResource(R.string.tuning_process_noise),
                            description = stringResource(R.string.tuning_process_noise_desc),
                            valueText = String.format(Locale.US, "%.2f", filterConfig.processNoiseQ),
                            value = filterConfig.processNoiseQ.toFloat(),
                            valueRange = 0.05f..3.0f,
                            onValueChange = { onSetProcessNoiseQ(it.toDouble()) },
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TuningSlider(
                            label = stringResource(R.string.tuning_measurement_noise),
                            description = stringResource(R.string.tuning_measurement_noise_desc),
                            valueText = String.format(Locale.US, "%.2f", filterConfig.measurementNoiseR),
                            value = filterConfig.measurementNoiseR.toFloat(),
                            valueRange = 0.2f..8.0f,
                            onValueChange = { onSetMeasurementNoiseR(it.toDouble()) },
                        )
                    }

                    FilterMode.EMA -> {
                        TuningSlider(
                            label = stringResource(R.string.tuning_ema_alpha),
                            description = stringResource(R.string.tuning_ema_alpha_desc),
                            valueText = String.format(Locale.US, "%.2f", filterConfig.emaAlpha),
                            value = filterConfig.emaAlpha.toFloat(),
                            valueRange = 0.05f..0.90f,
                            onValueChange = { onSetEmaAlpha(it.toDouble()) },
                        )
                    }

                    FilterMode.RAW -> {
                        Text(
                            text = stringResource(R.string.filter_raw_full),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onRestoreFilterDefaults,
                        modifier = Modifier.testTag("restore_filter_defaults_button"),
                    ) {
                        Text(stringResource(R.string.tuning_restore_defaults))
                    }
                }
            }

            // Display & Units Card
            SectionCard(title = stringResource(R.string.section_display)) {
                Text(
                    text = stringResource(R.string.setting_speed_unit),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unit_selector"),
                ) {
                    val units = listOf(
                        SpeedUnit.KMH to stringResource(R.string.unit_kmh),
                        SpeedUnit.MPH to stringResource(R.string.unit_mph),
                    )
                    units.forEachIndexed { index, (speedUnit, label) ->
                        SegmentedButton(
                            selected = unit == speedUnit,
                            onClick = { onSelectUnit(speedUnit) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = units.size),
                        ) {
                            Text(label.uppercase(), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                ToggleSettingRow(
                    title = stringResource(R.string.setting_dual_unit),
                    description = stringResource(R.string.setting_dual_unit_desc),
                    checked = prefs.showDualUnit,
                    onCheckedChange = onSetDualUnit,
                )
                ToggleSettingRow(
                    title = stringResource(R.string.setting_dark_mode),
                    description = stringResource(R.string.setting_dark_mode_desc),
                    checked = prefs.darkMode,
                    onCheckedChange = onSetDarkMode,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenThemes)
                        .padding(vertical = 8.dp)
                        .testTag("tuning_open_themes_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.setting_cluster_theme),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = uiState.activeTheme.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(uiState.activeTheme.primaryAccent),
                        )
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(uiState.activeTheme.secondaryAccent),
                        )
                    }
                }
                ToggleSettingRow(
                    title = stringResource(R.string.setting_hud_mode),
                    description = stringResource(R.string.setting_hud_mode_desc),
                    checked = prefs.hudMirror,
                    onCheckedChange = onSetHudMirror,
                )
            }

            // Safety Alerts & Power Card
            SectionCard(title = stringResource(R.string.section_safety)) {
                val maxLimit = if (unit == SpeedUnit.KMH) 200f else 120f
                val stepValue = if (unit == SpeedUnit.KMH) 5 else 5
                val currentLimit = prefs.speedAlertLimitDisplay
                val limitText = if (currentLimit <= 0) {
                    stringResource(R.string.setting_speed_alert_off)
                } else {
                    "$currentLimit ${unit.shortLabel}"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.setting_speed_alert),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = limitText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (currentLimit > 0) cockpit.speedDanger else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Slider(
                    value = currentLimit.toFloat().coerceIn(0f, maxLimit),
                    onValueChange = { raw ->
                        val snapped = ((raw / stepValue).roundToInt() * stepValue)
                        onSetSpeedAlertLimit(snapped)
                    },
                    valueRange = 0f..maxLimit,
                    modifier = Modifier.testTag("speed_alert_slider"),
                )

                ToggleSettingRow(
                    title = stringResource(R.string.setting_haptic_alert),
                    description = stringResource(R.string.setting_haptic_alert_desc),
                    checked = prefs.hapticAlert,
                    onCheckedChange = onSetHapticAlert,
                )
                ToggleSettingRow(
                    title = stringResource(R.string.setting_audio_alert),
                    description = stringResource(R.string.setting_audio_alert_desc),
                    checked = prefs.audioAlert,
                    onCheckedChange = onSetAudioAlert,
                )
                ToggleSettingRow(
                    title = stringResource(R.string.setting_keep_screen_on),
                    description = stringResource(R.string.setting_keep_screen_on_desc),
                    checked = prefs.keepScreenOn,
                    onCheckedChange = onSetKeepScreenOn,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val cockpit = LocalCockpitColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(cockpit.podSurface)
            .border(1.dp, cockpit.bezelBorder, MaterialTheme.shapes.medium)
            .padding(16.dp),
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun DiagnosticValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun TuningSlider(
    label: String,
    description: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
