package com.example.ui

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.billing.BillingManager
import com.example.billing.BillingState
import com.example.data.ApexDatabase
import com.example.data.SettingsRepository
import com.example.data.TripEntity
import com.example.data.TripRepository
import com.example.data.UserPreferences
import com.example.engine.FilterMode
import com.example.engine.GaugeMode
import com.example.engine.SpeedTrackingEngine
import com.example.engine.SpeedUnit
import com.example.engine.TelemetrySnapshot
import com.example.engine.TransportMode
import com.example.engine.TripState
import com.example.ui.theme.SpeedometerTheme
import com.example.ui.theme.SpeedometerThemes
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppDestination {
    COCKPIT,
    ROUTE,
    TRIPS,
    TUNING
}

sealed interface UiEvent {
    data object TripSaved : UiEvent
    data object TripTooShort : UiEvent
    data object TripReset : UiEvent
    data class OverspeedAlert(val playHaptic: Boolean, val playAudio: Boolean) : UiEvent
}

data class SpeedometerUiState(
    val telemetry: TelemetrySnapshot = TelemetrySnapshot(),
    val tripState: TripState = TripState.IDLE,
    val preferences: UserPreferences = UserPreferences(),
    val savedTrips: List<TripEntity> = emptyList(),
    val hasLocationPermission: Boolean = false,
    val permissionPermanentlyDenied: Boolean = false,
    val activeDestination: AppDestination = AppDestination.COCKPIT,
    val billingState: BillingState = BillingState(),
) {
    val isPremiumUnlocked: Boolean
        get() = preferences.premiumThemesUnlocked || billingState.isPremiumUnlocked

    val activeTheme: SpeedometerTheme
        get() {
            val selected = SpeedometerThemes.byId(preferences.selectedThemeId)
            return if (selected.isPremium && !isPremiumUnlocked) {
                SpeedometerThemes.NightMinimal
            } else {
                selected
            }
        }

    val currentDisplaySpeed: Double
        get() = preferences.speedUnit.convertSpeed(telemetry.filteredSpeedMps)

    val secondaryUnit: SpeedUnit
        get() = if (preferences.speedUnit == SpeedUnit.KMH) SpeedUnit.MPH else SpeedUnit.KMH

    val secondaryDisplaySpeed: Double
        get() = secondaryUnit.convertSpeed(telemetry.filteredSpeedMps)

    val isOverSpeedLimit: Boolean
        get() = preferences.speedAlertLimitDisplay > 0 &&
            currentDisplaySpeed >= preferences.speedAlertLimitDisplay
}

class SpeedometerViewModel(application: Application) : AndroidViewModel(application) {
    private val engine = SpeedTrackingEngine(application)
    private val settingsRepository = SettingsRepository(application)
    private val tripRepository = TripRepository(ApexDatabase.getInstance(application).tripDao())
    private val billingManager = BillingManager(
        context = application,
        onPremiumUnlocked = {
            settingsRepository.setPremiumThemesUnlocked(true)
        },
    )

    private val hasLocationPermission = MutableStateFlow(false)
    private val permissionPermanentlyDenied = MutableStateFlow(false)
    private val activeDestination = MutableStateFlow(AppDestination.COCKPIT)

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var wasOverSpeedLimit = false

    val uiState: StateFlow<SpeedometerUiState> = combine(
        combine(engine.telemetry, engine.tripState, settingsRepository.preferencesFlow) { t, ts, p ->
            Triple(t, ts, p)
        },
        combine(tripRepository.allTrips, hasLocationPermission, permissionPermanentlyDenied, activeDestination) { trips, perm, denied, dest ->
            Quadruple(trips, perm, denied, dest)
        },
        billingManager.billingState,
    ) { (telemetry, tripState, prefs), (trips, perm, denied, dest), billing ->
        SpeedometerUiState(
            telemetry = telemetry,
            tripState = tripState,
            preferences = prefs,
            savedTrips = trips,
            hasLocationPermission = perm,
            permissionPermanentlyDenied = denied,
            activeDestination = dest,
            billingState = billing,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SpeedometerUiState(),
    )

    init {
        // Keep engine filter config & persisted offline premium unlock synced with DataStore
        viewModelScope.launch {
            settingsRepository.preferencesFlow.collect { prefs ->
                engine.updateFilterConfig(prefs.filterConfig)
                engine.updateMaxPlausibleSpeed(prefs.transportMode.maxPlausibleSpeedMps)
                billingManager.syncPersistedUnlock(prefs.premiumThemesUnlocked)
            }
        }

        // Emit one-shot haptic and/or audio beep when crossing overspeed threshold upward
        viewModelScope.launch {
            uiState.collect { state ->
                val isOver = state.isOverSpeedLimit
                if (isOver && !wasOverSpeedLimit &&
                    (state.preferences.hapticAlert || state.preferences.audioAlert)
                ) {
                    _events.tryEmit(
                        UiEvent.OverspeedAlert(
                            playHaptic = state.preferences.hapticAlert,
                            playAudio = state.preferences.audioAlert,
                        )
                    )
                }
                wasOverSpeedLimit = isOver
            }
        }
    }

    fun onPermissionStateChanged(granted: Boolean, permanentlyDenied: Boolean = false) {
        hasLocationPermission.value = granted
        permissionPermanentlyDenied.value = !granted && permanentlyDenied
        engine.startSensorsAndGps(granted)
    }

    fun refreshGpsStatus() {
        engine.startSensorsAndGps(hasLocationPermission.value)
    }

    fun onAppResumed() {
        engine.startSensorsAndGps(hasLocationPermission.value)
    }

    fun onAppStopped() {
        // Stop GPS updates when backgrounded unless strictly needed — keeps app foreground-only
        // and Play Creator Program compliant without ACCESS_BACKGROUND_LOCATION.
        engine.stopAll()
    }

    fun navigateTo(destination: AppDestination) {
        activeDestination.value = destination
    }

    fun startTrip() {
        engine.startTrip()
    }

    fun pauseTrip() {
        engine.pauseTrip()
    }

    fun resumeTrip() {
        engine.resumeTrip()
    }

    fun resetTrip() {
        engine.resetTrip()
        _events.tryEmit(UiEvent.TripReset)
    }

    fun saveCurrentTrip() {
        val state = uiState.value
        val telemetry = state.telemetry
        if (telemetry.tripDurationMs < 2_000L && telemetry.tripDistanceMeters < 5.0 && telemetry.maxSpeedMps < 0.5) {
            _events.tryEmit(UiEvent.TripTooShort)
            return
        }

        val entity = TripEntity(
            endedAtEpochMs = System.currentTimeMillis(),
            durationMs = telemetry.tripDurationMs,
            distanceMeters = telemetry.tripDistanceMeters,
            maxSpeedMps = telemetry.maxSpeedMps,
            avgSpeedMps = telemetry.averageSpeedMps,
            unitSystem = state.preferences.speedUnit.shortLabel,
            peakGForce = telemetry.peakGForce,
            filterMode = state.preferences.filterConfig.mode.name,
            gpsFixCount = telemetry.gpsFixCount,
        )

        viewModelScope.launch {
            tripRepository.saveTrip(entity)
            engine.resetTrip()
            _events.tryEmit(UiEvent.TripSaved)
        }
    }

    fun deleteTrip(trip: TripEntity) {
        viewModelScope.launch {
            tripRepository.deleteTrip(trip)
        }
    }

    fun clearAllTrips() {
        viewModelScope.launch {
            tripRepository.clearAllTrips()
        }
    }

    fun setSpeedUnit(unit: SpeedUnit) {
        viewModelScope.launch {
            settingsRepository.setSpeedUnit(unit)
        }
    }

    fun setGaugeMode(mode: GaugeMode) {
        viewModelScope.launch {
            settingsRepository.setGaugeMode(mode)
        }
    }

    fun setTransportMode(mode: TransportMode) {
        engine.updateMaxPlausibleSpeed(mode.maxPlausibleSpeedMps)
        viewModelScope.launch {
            settingsRepository.setTransportMode(mode)
        }
    }

    fun setShowDualUnit(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setShowDualUnit(enabled)
        }
    }

    fun toggleDarkMode() {
        val next = !uiState.value.preferences.darkMode
        viewModelScope.launch { settingsRepository.setDarkMode(next) }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDarkMode(enabled) }
    }

    fun toggleHudMirror() {
        val next = !uiState.value.preferences.hudMirror
        viewModelScope.launch { settingsRepository.setHudMirror(next) }
    }

    fun setHudMirror(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHudMirror(enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setKeepScreenOn(enabled) }
    }

    fun setSpeedAlertLimit(limit: Int) {
        viewModelScope.launch { settingsRepository.setSpeedAlertLimit(limit) }
    }

    fun setHapticAlert(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticAlert(enabled) }
    }

    fun setAudioAlert(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAudioAlert(enabled) }
    }

    fun setFilterMode(mode: FilterMode) {
        viewModelScope.launch { settingsRepository.setFilterMode(mode) }
    }

    fun setProcessNoiseQ(q: Double) {
        viewModelScope.launch { settingsRepository.setProcessNoiseQ(q) }
    }

    fun setMeasurementNoiseR(r: Double) {
        viewModelScope.launch { settingsRepository.setMeasurementNoiseR(r) }
    }

    fun setEmaAlpha(alpha: Double) {
        viewModelScope.launch { settingsRepository.setEmaAlpha(alpha) }
    }

    fun restoreFilterDefaults() {
        viewModelScope.launch { settingsRepository.restoreFilterDefaults() }
    }

    fun selectTheme(theme: SpeedometerTheme) {
        if (theme.isPremium && !uiState.value.isPremiumUnlocked) return
        viewModelScope.launch {
            settingsRepository.setSelectedThemeId(theme.id)
        }
    }

    fun unlockAllThemes(activity: Activity) {
        billingManager.launchPurchaseFlow(activity)
    }

    fun restorePurchases() {
        billingManager.restorePurchases()
    }

    fun clearBillingMessage() {
        billingManager.clearMessage()
    }

    override fun onCleared() {
        billingManager.release()
        engine.release()
        super.onCleared()
    }

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
    )
}
