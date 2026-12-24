package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationDisabled
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.GaugeMode
import com.example.engine.GpsStatus
import com.example.engine.SpeedUnit
import com.example.engine.TransportMode
import com.example.engine.TripState
import com.example.ui.SpeedFormatters
import com.example.ui.SpeedometerUiState
import com.example.ui.components.AnalogueSpeedGauge
import com.example.ui.components.DigitalSpeedGauge
import com.example.ui.components.EnRouteTrackerCard
import com.example.ui.components.GaugeModeSelector
import com.example.ui.components.GpsStatusPill
import com.example.ui.components.HybridSpeedGauge
import com.example.ui.components.TelemetryPod
import com.example.ui.components.TransportModeBar
import com.example.ui.theme.LocalCockpitColors
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CockpitScreen(
    uiState: SpeedometerUiState,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onSelectGaugeMode: (GaugeMode) -> Unit,
    onSelectTransportMode: (TransportMode) -> Unit,
    onSetSpeedAlertLimit: (Int) -> Unit,
    onSetAudioAlert: (Boolean) -> Unit,
    onSetHapticAlert: (Boolean) -> Unit,
    onToggleUnit: () -> Unit,
    onToggleHudMirror: () -> Unit,
    onToggleDarkMode: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenRouteTracker: () -> Unit,
    onStartTrip: () -> Unit,
    onPauseTrip: () -> Unit,
    onResumeTrip: () -> Unit,
    onSaveTrip: () -> Unit,
    onResetTrip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cockpit = LocalCockpitColors.current
    val haptic = LocalHapticFeedback.current
    val telemetry = uiState.telemetry
    val prefs = uiState.preferences
    val activeGaugeMode = prefs.gaugeMode
    var showLimitSheet by remember { mutableStateOf(false) }

    // Smooth flashing red alert pulse when exceeding the configured speed limit
    val flashTransition = rememberInfiniteTransition(label = "overspeed_flash")
    val flashAlpha by flashTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.36f,
        animationSpec = infiniteRepeatable(
            animation = tween(420),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "overspeed_flash_alpha",
    )
    val overspeedGlowAlpha = if (uiState.isOverSpeedLimit) flashAlpha else 0f
    val dangerColor = cockpit.speedDanger

    // Pitch-black background in HUD Mirror mode minimizes windshield backlight reflection at night
    val hudBackground = if (prefs.hudMirror) Color.Black else Color.Transparent
    val mirrorModifier = if (prefs.hudMirror) {
        Modifier.graphicsLayer { scaleX = -1f }
    } else {
        Modifier
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(hudBackground)
            .drawBehind {
                if (overspeedGlowAlpha > 0f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                dangerColor.copy(alpha = overspeedGlowAlpha),
                            ),
                            radius = size.maxDimension * 0.72f,
                        ),
                    )
                }
            }
            .then(mirrorModifier),
    ) {
        val isWide = maxWidth >= 680.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top cockpit status bar + driving utility actions (HUD Mirror, Theme)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 920.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GpsStatusPill(
                    status = telemetry.gpsStatus,
                    satellitesUsed = telemetry.satellitesUsed,
                    satellitesInView = telemetry.satellitesInView,
                    accuracyMeters = telemetry.gpsAccuracyMeters,
                    modifier = Modifier.weight(1f, fill = false),
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenThemes()
                        },
                        modifier = Modifier.testTag("open_themes_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = stringResource(R.string.cd_open_themes),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleHudMirror()
                        },
                        modifier = Modifier.testTag("hud_mirror_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flip,
                            contentDescription = stringResource(R.string.cd_hud_mirror),
                            tint = if (prefs.hudMirror) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleDarkMode()
                        },
                        modifier = Modifier.testTag("theme_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (prefs.darkMode) {
                                Icons.Rounded.LightMode
                            } else {
                                Icons.Rounded.DarkMode
                            },
                            contentDescription = stringResource(R.string.cd_theme_toggle),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // Quick driving utilities bar (Speed Limit Alert pill + HUD / Keep-Awake indicators)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 920.dp)
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val limitSet = prefs.speedAlertLimitDisplay > 0
                val limitLabel = if (limitSet) {
                    "${prefs.speedAlertLimitDisplay} ${prefs.speedUnit.shortLabel.uppercase()}"
                } else {
                    stringResource(R.string.limit_chip_off)
                }
                val limitAccent = when {
                    uiState.isOverSpeedLimit -> cockpit.speedDanger
                    limitSet -> cockpit.speedCruise
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val limitBg = when {
                    uiState.isOverSpeedLimit -> cockpit.speedDanger.copy(alpha = (0.18f + overspeedGlowAlpha * 0.6f).coerceAtMost(0.45f))
                    limitSet -> cockpit.statusWarnContainer
                    else -> cockpit.podSurface
                }

                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .background(limitBg)
                        .border(1.dp, limitAccent.copy(alpha = if (limitSet) 0.55f else 0.25f), RoundedCornerShape(50))
                        .clickable { showLimitSheet = true }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("speed_limit_chip"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (limitSet) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        contentDescription = stringResource(R.string.setting_speed_alert),
                        tint = limitAccent,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = limitLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = limitAccent,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (prefs.hudMirror) {
                        StatusChip(
                            icon = Icons.Rounded.Flip,
                            label = stringResource(R.string.hud_active_badge),
                            accent = MaterialTheme.colorScheme.primary,
                            container = MaterialTheme.colorScheme.primaryContainer,
                        )
                    }
                    if (prefs.keepScreenOn || uiState.tripState == TripState.TRACKING) {
                        StatusChip(
                            icon = Icons.Rounded.WbSunny,
                            label = stringResource(R.string.screen_awake_label),
                            accent = cockpit.statusGood,
                            container = cockpit.statusGoodContainer,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Transport mode selector bar positioned directly above Analogue | Hybrid | Digital
            TransportModeBar(
                selectedMode = prefs.transportMode,
                onSelectMode = { mode ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectTransportMode(mode)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Clean top segmented switcher for Analogue | Hybrid | Digital
            GaugeModeSelector(
                selectedMode = activeGaugeMode,
                onSelectMode = { mode ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectGaugeMode(mode)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
            )

            // Actionable permission or GPS-disabled banner
            AnimatedVisibility(
                visible = !uiState.hasLocationPermission || telemetry.gpsStatus == GpsStatus.GPS_DISABLED,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 920.dp)
                        .padding(top = 10.dp),
                ) {
                    if (!uiState.hasLocationPermission) {
                        ActionBannerCard(
                            icon = Icons.Rounded.LocationDisabled,
                            title = stringResource(R.string.permission_title),
                            body = stringResource(
                                if (uiState.permissionPermanentlyDenied) {
                                    R.string.permission_denied_permanent
                                } else {
                                    R.string.permission_rationale
                                }
                            ),
                            buttonLabel = stringResource(
                                if (uiState.permissionPermanentlyDenied) {
                                    R.string.action_open_settings
                                } else {
                                    R.string.action_grant_permission
                                }
                            ),
                            accentColor = cockpit.statusError,
                            containerColor = cockpit.statusErrorContainer,
                            buttonTestTag = "grant_permission_button",
                            onAction = if (uiState.permissionPermanentlyDenied) {
                                onOpenAppSettings
                            } else {
                                onRequestPermission
                            },
                        )
                    } else if (telemetry.gpsStatus == GpsStatus.GPS_DISABLED) {
                        ActionBannerCard(
                            icon = Icons.Rounded.GpsOff,
                            title = stringResource(R.string.gps_disabled_title),
                            body = stringResource(R.string.gps_disabled_desc),
                            buttonLabel = stringResource(R.string.action_enable_gps),
                            accentColor = cockpit.statusWarn,
                            containerColor = cockpit.statusWarnContainer,
                            buttonTestTag = "enable_gps_button",
                            onAction = onOpenLocationSettings,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val gaugeSlot: @Composable (Modifier) -> Unit = { gaugeModifier ->
                Box(
                    modifier = gaugeModifier
                        .clip(CircleShape)
                        .then(
                            if (uiState.isOverSpeedLimit) {
                                Modifier.border(
                                    width = 3.dp,
                                    color = cockpit.speedDanger.copy(alpha = (overspeedGlowAlpha * 2.4f).coerceIn(0.2f, 1f)),
                                    shape = CircleShape,
                                )
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = activeGaugeMode,
                        transitionSpec = {
                            (fadeIn(tween(240)) + scaleIn(initialScale = 0.94f, animationSpec = tween(240))) togetherWith
                                (fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)))
                        },
                        label = "gauge_mode_transition",
                        modifier = Modifier.fillMaxWidth(),
                    ) { mode ->
                        when (mode) {
                            GaugeMode.ANALOGUE -> AnalogueSpeedGauge(
                                displaySpeed = uiState.currentDisplaySpeed,
                                primaryUnit = prefs.speedUnit,
                                tripDistanceMeters = telemetry.tripDistanceMeters,
                                speedAlertLimit = prefs.speedAlertLimitDisplay,
                                isOverSpeedLimit = uiState.isOverSpeedLimit,
                                onToggleUnit = onToggleUnit,
                                transportMode = prefs.transportMode,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            GaugeMode.HYBRID -> HybridSpeedGauge(
                                displaySpeed = uiState.currentDisplaySpeed,
                                primaryUnit = prefs.speedUnit,
                                secondarySpeed = uiState.secondaryDisplaySpeed,
                                secondaryUnit = uiState.secondaryUnit,
                                showDualUnit = prefs.showDualUnit,
                                bearingDeg = telemetry.bearingDeg,
                                longitudinalG = telemetry.currentGForce,
                                satellitesUsed = telemetry.satellitesUsed,
                                speedAlertLimit = prefs.speedAlertLimitDisplay,
                                isOverSpeedLimit = uiState.isOverSpeedLimit,
                                onToggleUnit = onToggleUnit,
                                transportMode = prefs.transportMode,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            GaugeMode.DIGITAL -> DigitalSpeedGauge(
                                displaySpeed = uiState.currentDisplaySpeed,
                                primaryUnit = prefs.speedUnit,
                                secondarySpeed = uiState.secondaryDisplaySpeed,
                                secondaryUnit = uiState.secondaryUnit,
                                showDualUnit = prefs.showDualUnit,
                                maxSpeedMps = telemetry.maxSpeedMps,
                                avgSpeedMps = telemetry.averageSpeedMps,
                                tripDistanceMeters = telemetry.tripDistanceMeters,
                                speedAlertLimit = prefs.speedAlertLimitDisplay,
                                isOverSpeedLimit = uiState.isOverSpeedLimit,
                                onToggleUnit = onToggleUnit,
                                transportMode = prefs.transportMode,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 960.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    gaugeSlot(
                        Modifier
                            .weight(1f)
                            .widthIn(max = 380.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        EnRouteTrackerCard(
                            routePoints = telemetry.routePoints,
                            transportMode = prefs.transportMode,
                            speedUnit = prefs.speedUnit,
                            tripDistanceMeters = telemetry.tripDistanceMeters,
                            tripState = uiState.tripState,
                            gpsStatus = telemetry.gpsStatus,
                            bearingDeg = telemetry.bearingDeg,
                            onExpand = onOpenRouteTracker,
                        )
                        if (activeGaugeMode != GaugeMode.DIGITAL) {
                            TelemetryGrid(uiState = uiState)
                        } else {
                            DigitalComplementPods(uiState = uiState)
                        }
                        SecondaryTelemetryStrip(uiState = uiState)
                        Spacer(modifier = Modifier.height(4.dp))
                        TripControlBar(
                            tripState = uiState.tripState,
                            hasData = telemetry.tripDurationMs >= 1000L || telemetry.tripDistanceMeters > 1.0,
                            onStart = onStartTrip,
                            onPause = onPauseTrip,
                            onResume = onResumeTrip,
                            onSave = onSaveTrip,
                            onReset = onResetTrip,
                        )
                    }
                }
            } else {
                gaugeSlot(
                    Modifier
                        .fillMaxWidth(if (activeGaugeMode == GaugeMode.DIGITAL) 1f else 0.92f)
                        .widthIn(max = if (activeGaugeMode == GaugeMode.DIGITAL) 420.dp else 350.dp),
                )

                AnimatedVisibility(
                    visible = uiState.hasLocationPermission && telemetry.gpsStatus == GpsStatus.SEARCHING,
                ) {
                    Text(
                        text = stringResource(R.string.gps_searching_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EnRouteTrackerCard(
                        routePoints = telemetry.routePoints,
                        transportMode = prefs.transportMode,
                        speedUnit = prefs.speedUnit,
                        tripDistanceMeters = telemetry.tripDistanceMeters,
                        tripState = uiState.tripState,
                        gpsStatus = telemetry.gpsStatus,
                        bearingDeg = telemetry.bearingDeg,
                        onExpand = onOpenRouteTracker,
                    )
                    if (activeGaugeMode != GaugeMode.DIGITAL) {
                        TelemetryGrid(uiState = uiState)
                    } else {
                        DigitalComplementPods(uiState = uiState)
                    }
                    SecondaryTelemetryStrip(uiState = uiState)
                    Spacer(modifier = Modifier.height(4.dp))
                    TripControlBar(
                        tripState = uiState.tripState,
                        hasData = telemetry.tripDurationMs >= 1000L || telemetry.tripDistanceMeters > 1.0,
                        onStart = onStartTrip,
                        onPause = onPauseTrip,
                        onResume = onResumeTrip,
                        onSave = onSaveTrip,
                        onReset = onResetTrip,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    // Quick Speed Limit Alert ModalBottomSheet (keeps adjustment one tap away on the Cockpit)
    if (showLimitSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val unit = prefs.speedUnit
        val maxLimit = if (unit == SpeedUnit.KMH) 220f else 140f
        val currentLimit = prefs.speedAlertLimitDisplay
        val limitText = if (currentLimit <= 0) {
            stringResource(R.string.setting_speed_alert_off)
        } else {
            "$currentLimit ${unit.shortLabel}"
        }

        ModalBottomSheet(
            onDismissRequest = { showLimitSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.limit_sheet_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.limit_sheet_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = limitText,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (currentLimit > 0) cockpit.speedDanger else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Slider(
                    value = currentLimit.toFloat().coerceIn(0f, maxLimit),
                    onValueChange = { raw ->
                        val snapped = (raw / 5f).roundToInt() * 5
                        onSetSpeedAlertLimit(snapped)
                    },
                    valueRange = 0f..maxLimit,
                    modifier = Modifier.testTag("cockpit_speed_limit_slider"),
                )

                // Quick preset buttons for common speed limits
                val presets = if (unit == SpeedUnit.KMH) listOf(0, 60, 80, 100, 120) else listOf(0, 35, 55, 65, 75)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { preset ->
                        val selected = currentLimit == preset
                        val label = if (preset == 0) stringResource(R.string.setting_speed_alert_off) else preset.toString()
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) cockpit.statusErrorContainer else cockpit.podSurfaceElevated
                                )
                                .border(
                                    1.dp,
                                    if (selected) cockpit.speedDanger else cockpit.bezelBorder,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable { onSetSpeedAlertLimit(preset) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) cockpit.speedDanger else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.setting_audio_alert),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.setting_audio_alert_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = prefs.audioAlert, onCheckedChange = onSetAudioAlert)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.setting_haptic_alert),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.setting_haptic_alert_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = prefs.hapticAlert, onCheckedChange = onSetHapticAlert)
                }
            }
        }
    }
}

@Composable
private fun StatusChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    container: Color,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(12.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
        )
    }
}

@Composable
private fun DigitalComplementPods(uiState: SpeedometerUiState) {
    val cockpit = LocalCockpitColors.current
    val unit = uiState.preferences.speedUnit
    val telemetry = uiState.telemetry
    val altitudeText = telemetry.altitudeMeters?.let {
        String.format(Locale.US, "%.0f", unit.convertAltitude(it))
    } ?: stringResource(R.string.metric_no_fix)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TelemetryPod(
            label = stringResource(R.string.metric_duration),
            value = SpeedFormatters.formatDuration(telemetry.tripDurationMs),
            unit = "",
            icon = Icons.Rounded.Timer,
            accentColor = cockpit.statusGood,
            modifier = Modifier
                .weight(1f)
                .testTag("metric_duration"),
        )
        TelemetryPod(
            label = stringResource(R.string.metric_altitude),
            value = altitudeText,
            unit = unit.altitudeUnitLabel(),
            icon = Icons.Rounded.Terrain,
            accentColor = cockpit.speedNormal,
            modifier = Modifier
                .weight(1f)
                .testTag("metric_altitude"),
        )
    }
}

@Composable
private fun TelemetryGrid(uiState: SpeedometerUiState) {
    val cockpit = LocalCockpitColors.current
    val unit = uiState.preferences.speedUnit
    val telemetry = uiState.telemetry

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TelemetryPod(
                label = stringResource(R.string.metric_max_speed),
                value = SpeedFormatters.formatSpeedOneDecimal(unit.convertSpeed(telemetry.maxSpeedMps)),
                unit = unit.shortLabel,
                icon = Icons.Rounded.TrendingUp,
                accentColor = cockpit.speedCruise,
                modifier = Modifier
                    .weight(1f)
                    .testTag("metric_max_speed"),
            )
            TelemetryPod(
                label = stringResource(R.string.metric_avg_speed),
                value = SpeedFormatters.formatSpeedOneDecimal(unit.convertSpeed(telemetry.averageSpeedMps)),
                unit = unit.shortLabel,
                icon = Icons.Rounded.Speed,
                accentColor = cockpit.speedNormal,
                modifier = Modifier
                    .weight(1f)
                    .testTag("metric_avg_speed"),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TelemetryPod(
                label = stringResource(R.string.metric_distance),
                value = SpeedFormatters.formatDistance(unit.convertDistance(telemetry.tripDistanceMeters)),
                unit = unit.distanceUnitLabel(),
                icon = Icons.Rounded.Route,
                accentColor = cockpit.speedNormal,
                modifier = Modifier
                    .weight(1f)
                    .testTag("metric_distance"),
            )
            TelemetryPod(
                label = stringResource(R.string.metric_duration),
                value = SpeedFormatters.formatDuration(telemetry.tripDurationMs),
                unit = "",
                icon = Icons.Rounded.Timer,
                accentColor = cockpit.statusGood,
                modifier = Modifier
                    .weight(1f)
                    .testTag("metric_duration"),
            )
        }
    }
}

@Composable
private fun SecondaryTelemetryStrip(uiState: SpeedometerUiState) {
    val cockpit = LocalCockpitColors.current
    val telemetry = uiState.telemetry
    val unit = uiState.preferences.speedUnit

    val altitudeText = telemetry.altitudeMeters?.let {
        "${String.format(Locale.US, "%.0f", unit.convertAltitude(it))} ${unit.altitudeUnitLabel()}"
    } ?: stringResource(R.string.metric_no_fix)

    val peakGText = String.format(Locale.US, "%.2f G", telemetry.peakGForce)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(cockpit.podSurfaceElevated.copy(alpha = 0.7f))
            .border(1.dp, cockpit.bezelBorder, MaterialTheme.shapes.medium)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniStat(
            icon = Icons.Rounded.Explore,
            label = stringResource(R.string.metric_heading),
            value = SpeedFormatters.formatHeading(telemetry.bearingDeg),
            modifier = Modifier.weight(1f),
        )
        MiniStat(
            icon = Icons.Rounded.Terrain,
            label = stringResource(R.string.metric_altitude),
            value = altitudeText,
            modifier = Modifier.weight(1f),
        )
        MiniStat(
            icon = Icons.Rounded.Speed,
            label = stringResource(R.string.metric_peak_g),
            value = peakGText,
            modifier = Modifier.weight(0.9f),
        )
    }
}

@Composable
private fun MiniStat(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun TripControlBar(
    tripState: TripState,
    hasData: Boolean,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val buttonShape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (tripState) {
            TripState.IDLE -> {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onStart()
                    },
                    shape = buttonShape,
                    contentPadding = PaddingValues(vertical = 15.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("start_trip_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_start).uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            TripState.TRACKING -> {
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPause()
                    },
                    shape = buttonShape,
                    contentPadding = PaddingValues(vertical = 15.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("pause_trip_button"),
                ) {
                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_pause).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSave()
                    },
                    shape = buttonShape,
                    contentPadding = PaddingValues(vertical = 15.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_trip_button"),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_save_trip).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onReset()
                    },
                    shape = buttonShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 15.dp),
                    modifier = Modifier.testTag("reset_trip_button"),
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_reset),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            TripState.PAUSED -> {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onResume()
                    },
                    shape = buttonShape,
                    contentPadding = PaddingValues(vertical = 15.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("resume_trip_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_resume).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSave()
                    },
                    enabled = hasData,
                    shape = buttonShape,
                    contentPadding = PaddingValues(vertical = 15.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_trip_button"),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_save_trip).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onReset()
                    },
                    shape = buttonShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 15.dp),
                    modifier = Modifier.testTag("reset_trip_button"),
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_reset),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionBannerCard(
    icon: ImageVector,
    title: String,
    body: String,
    buttonLabel: String,
    accentColor: Color,
    containerColor: Color,
    buttonTestTag: String,
    onAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(containerColor)
            .border(1.dp, accentColor.copy(alpha = 0.45f), MaterialTheme.shapes.medium)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = MaterialTheme.colorScheme.background,
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag(buttonTestTag),
        ) {
            Text(
                text = buttonLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
        }
    }
}
