package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engine.SpeedUnit
import com.example.engine.TripState
import com.example.ui.AppDestination
import com.example.ui.OverspeedAudioAlert
import com.example.ui.SpeedometerViewModel
import com.example.ui.UiEvent
import com.example.ui.components.ThemeSelectorSheet
import com.example.ui.screens.CockpitScreen
import com.example.ui.screens.RouteTrackerScreen
import com.example.ui.screens.TripsScreen
import com.example.ui.screens.TuningScreen
import com.example.ui.theme.ApexTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ApexApp()
        }
    }
}

private data class NavItem(
    val destination: AppDestination,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val navItems = listOf(
    NavItem(
        destination = AppDestination.COCKPIT,
        labelRes = R.string.nav_cockpit,
        selectedIcon = Icons.Rounded.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        testTag = "nav_cockpit",
    ),
    NavItem(
        destination = AppDestination.TRIPS,
        labelRes = R.string.nav_trips,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_trips",
    ),
    NavItem(
        destination = AppDestination.TUNING,
        labelRes = R.string.nav_tuning,
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_tuning",
    ),
)

@Composable
private fun ApexApp(
    viewModel: SpeedometerViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val overspeedAudioAlert = remember { OverspeedAudioAlert() }

    DisposableEffect(Unit) {
        onDispose { overspeedAudioAlert.release() }
    }

    var hasRequestedPermissionOnce by rememberSaveable { mutableStateOf(false) }
    var showThemeSheet by rememberSaveable { mutableStateOf(false) }

    val savedMessage = stringResource(R.string.trips_saved_snackbar)
    val tooShortMessage = stringResource(R.string.trips_nothing_to_save_snackbar)
    val resetMessage = stringResource(R.string.trips_reset_snackbar)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val permanentlyDenied = !fineGranted && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.ACCESS_FINE_LOCATION,
            )
        viewModel.onPermissionStateChanged(
            granted = fineGranted,
            permanentlyDenied = permanentlyDenied,
        )
    }

    fun requestLocationPermission() {
        hasRequestedPermissionOnce = true
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            )
        )
    }

    // Sync system bar icon contrast with Night Cockpit / Daylight mode
    LaunchedEffect(uiState.preferences.darkMode) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !uiState.preferences.darkMode
        controller.isAppearanceLightNavigationBars = !uiState.preferences.darkMode
    }

    // Keep screen awake whenever user enables Keep Screen On OR while actively tracking a trip
    val shouldKeepAwake = uiState.preferences.keepScreenOn || uiState.tripState == TripState.TRACKING
    DisposableEffect(shouldKeepAwake, activity) {
        val window = activity?.window
        if (shouldKeepAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Lifecycle-aware foreground GPS registration (zero background location permission needed)
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val granted = hasFineLocationPermission(context)
                    val permanentlyDenied = !granted && hasRequestedPermissionOnce &&
                        activity != null &&
                        !ActivityCompat.shouldShowRequestPermissionRationale(
                            activity,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        )
                    viewModel.onPermissionStateChanged(granted, permanentlyDenied)
                }

                Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppStopped()
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // One-shot snackbar, haptic pulse, and ToneGenerator audio beep events
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                UiEvent.TripSaved -> snackbarHostState.showSnackbar(savedMessage)
                UiEvent.TripTooShort -> snackbarHostState.showSnackbar(tooShortMessage)
                UiEvent.TripReset -> snackbarHostState.showSnackbar(resetMessage)
                is UiEvent.OverspeedAlert -> {
                    if (event.playHaptic) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    if (event.playAudio) {
                        overspeedAudioAlert.triggerBeepIfAllowed()
                    }
                }
            }
        }
    }

    // Return to Cockpit when pressing system Back on secondary tabs
    BackHandler(enabled = uiState.activeDestination != AppDestination.COCKPIT) {
        viewModel.navigateTo(AppDestination.COCKPIT)
    }

    ApexTheme(speedometerTheme = uiState.activeTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 680.dp

                val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
                    Crossfade(
                        targetState = uiState.activeDestination,
                        animationSpec = tween(220),
                        label = "destination_crossfade",
                        modifier = contentModifier,
                    ) { destination ->
                        when (destination) {
                            AppDestination.COCKPIT -> CockpitScreen(
                                uiState = uiState,
                                onRequestPermission = { requestLocationPermission() },
                                onOpenAppSettings = { openAppSettings(context) },
                                onOpenLocationSettings = { openLocationSettings(context) },
                                onSelectGaugeMode = viewModel::setGaugeMode,
                                onSelectTransportMode = viewModel::setTransportMode,
                                onSetSpeedAlertLimit = viewModel::setSpeedAlertLimit,
                                onSetAudioAlert = viewModel::setAudioAlert,
                                onSetHapticAlert = viewModel::setHapticAlert,
                                onToggleUnit = {
                                    val next = if (uiState.preferences.speedUnit == SpeedUnit.KMH) {
                                        SpeedUnit.MPH
                                    } else {
                                        SpeedUnit.KMH
                                    }
                                    viewModel.setSpeedUnit(next)
                                },
                                onToggleHudMirror = viewModel::toggleHudMirror,
                                onToggleDarkMode = viewModel::toggleDarkMode,
                                onOpenThemes = { showThemeSheet = true },
                                onOpenRouteTracker = { viewModel.navigateTo(AppDestination.ROUTE) },
                                onStartTrip = viewModel::startTrip,
                                onPauseTrip = viewModel::pauseTrip,
                                onResumeTrip = viewModel::resumeTrip,
                                onSaveTrip = viewModel::saveCurrentTrip,
                                onResetTrip = viewModel::resetTrip,
                            )

                            AppDestination.ROUTE -> RouteTrackerScreen(
                                uiState = uiState,
                                onCollapse = { viewModel.navigateTo(AppDestination.COCKPIT) },
                            )

                            AppDestination.TRIPS -> TripsScreen(
                                trips = uiState.savedTrips,
                                speedUnit = uiState.preferences.speedUnit,
                                onDeleteTrip = viewModel::deleteTrip,
                                onClearAllTrips = viewModel::clearAllTrips,
                            )

                            AppDestination.TUNING -> TuningScreen(
                                uiState = uiState,
                                onSelectUnit = viewModel::setSpeedUnit,
                                onSetDualUnit = viewModel::setShowDualUnit,
                                onSetDarkMode = viewModel::setDarkMode,
                                onOpenThemes = { showThemeSheet = true },
                                onSetHudMirror = viewModel::setHudMirror,
                                onSetKeepScreenOn = viewModel::setKeepScreenOn,
                                onSetSpeedAlertLimit = viewModel::setSpeedAlertLimit,
                                onSetHapticAlert = viewModel::setHapticAlert,
                                onSetAudioAlert = viewModel::setAudioAlert,
                                onSelectFilterMode = viewModel::setFilterMode,
                                onSetProcessNoiseQ = viewModel::setProcessNoiseQ,
                                onSetMeasurementNoiseR = viewModel::setMeasurementNoiseR,
                                onSetEmaAlpha = viewModel::setEmaAlpha,
                                onRestoreFilterDefaults = viewModel::restoreFilterDefaults,
                            )
                        }
                    }
                }

                if (useNavRail) {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            if (uiState.activeDestination != AppDestination.ROUTE) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight(),
                                ) {
                                    Spacer(modifier = Modifier.weight(1f))
                                    navItems.forEach { item ->
                                        val selected = uiState.activeDestination == item.destination
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { viewModel.navigateTo(item.destination) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = stringResource(item.labelRes),
                                                )
                                            },
                                            label = { Text(stringResource(item.labelRes)) },
                                            modifier = Modifier.testTag(item.testTag),
                                        )
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                            mainContent(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                } else {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            if (uiState.activeDestination != AppDestination.ROUTE) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp,
                                ) {
                                    navItems.forEach { item ->
                                        val selected = uiState.activeDestination == item.destination
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.navigateTo(item.destination) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = stringResource(item.labelRes),
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(item.labelRes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            },
                                            modifier = Modifier.testTag(item.testTag),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        mainContent(
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        )
                    }
                }
            }

            if (showThemeSheet) {
                ThemeSelectorSheet(
                    activeThemeId = uiState.activeTheme.id,
                    isPremiumUnlocked = uiState.isPremiumUnlocked,
                    billingState = uiState.billingState,
                    onSelectTheme = { theme ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectTheme(theme)
                    },
                    onUnlockAllThemes = {
                        activity?.let { viewModel.unlockAllThemes(it) }
                    },
                    onRestorePurchases = viewModel::restorePurchases,
                    onDismiss = {
                        viewModel.clearBillingMessage()
                        showThemeSheet = false
                    },
                )
            }
        }
    }
}

private fun hasFineLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

private fun openLocationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
