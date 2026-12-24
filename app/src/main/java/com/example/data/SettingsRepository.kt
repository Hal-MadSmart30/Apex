package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.engine.FilterConfig
import com.example.engine.FilterMode
import com.example.engine.GaugeMode
import com.example.engine.SpeedUnit
import com.example.engine.TransportMode
import com.example.ui.theme.SpeedometerThemes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "apex_settings"
)

data class UserPreferences(
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val gaugeMode: GaugeMode = GaugeMode.HYBRID,
    val transportMode: TransportMode = TransportMode.CAR,
    val selectedThemeId: String = SpeedometerThemes.NightMinimal.id,
    val premiumThemesUnlocked: Boolean = false,
    val showDualUnit: Boolean = true,
    val darkMode: Boolean = true,
    val hudMirror: Boolean = false,
    val keepScreenOn: Boolean = true,
    val speedAlertLimitDisplay: Int = 0, // 0 = disabled, otherwise in current SpeedUnit
    val hapticAlert: Boolean = true,
    val audioAlert: Boolean = true,
    val filterConfig: FilterConfig = FilterConfig(),
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val GAUGE_MODE = stringPreferencesKey("gauge_mode")
        val TRANSPORT_MODE = stringPreferencesKey("transport_mode")
        val SELECTED_THEME_ID = stringPreferencesKey("selected_theme_id")
        val PREMIUM_THEMES_UNLOCKED = booleanPreferencesKey("premium_themes_unlocked")
        val SHOW_DUAL_UNIT = booleanPreferencesKey("show_dual_unit")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val HUD_MIRROR = booleanPreferencesKey("hud_mirror")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val SPEED_ALERT_LIMIT = intPreferencesKey("speed_alert_limit")
        val HAPTIC_ALERT = booleanPreferencesKey("haptic_alert")
        val AUDIO_ALERT = booleanPreferencesKey("audio_alert")
        val FILTER_MODE = stringPreferencesKey("filter_mode")
        val PROCESS_NOISE_Q = doublePreferencesKey("process_noise_q")
        val MEASUREMENT_NOISE_R = doublePreferencesKey("measurement_noise_r")
        val EMA_ALPHA = doublePreferencesKey("ema_alpha")
    }

    val preferencesFlow: Flow<UserPreferences> = context.settingsDataStore.data.map { prefs ->
        val unit = runCatching {
            SpeedUnit.valueOf(prefs[Keys.SPEED_UNIT] ?: SpeedUnit.KMH.name)
        }.getOrDefault(SpeedUnit.KMH)

        val gaugeMode = runCatching {
            GaugeMode.valueOf(prefs[Keys.GAUGE_MODE] ?: GaugeMode.HYBRID.name)
        }.getOrDefault(GaugeMode.HYBRID)

        val transportMode = runCatching {
            TransportMode.valueOf(prefs[Keys.TRANSPORT_MODE] ?: TransportMode.CAR.name)
        }.getOrDefault(TransportMode.CAR)

        val filterMode = runCatching {
            FilterMode.valueOf(prefs[Keys.FILTER_MODE] ?: FilterMode.KALMAN.name)
        }.getOrDefault(FilterMode.KALMAN)

        val darkMode = prefs[Keys.DARK_MODE] ?: true
        val savedThemeId = prefs[Keys.SELECTED_THEME_ID] ?: if (darkMode) {
            SpeedometerThemes.NightMinimal.id
        } else {
            SpeedometerThemes.DaylightWhite.id
        }

        UserPreferences(
            speedUnit = unit,
            gaugeMode = gaugeMode,
            transportMode = transportMode,
            selectedThemeId = savedThemeId,
            premiumThemesUnlocked = prefs[Keys.PREMIUM_THEMES_UNLOCKED] ?: false,
            showDualUnit = prefs[Keys.SHOW_DUAL_UNIT] ?: true,
            darkMode = SpeedometerThemes.byId(savedThemeId).isDark,
            hudMirror = prefs[Keys.HUD_MIRROR] ?: false,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            speedAlertLimitDisplay = prefs[Keys.SPEED_ALERT_LIMIT] ?: 0,
            hapticAlert = prefs[Keys.HAPTIC_ALERT] ?: true,
            audioAlert = prefs[Keys.AUDIO_ALERT] ?: true,
            filterConfig = FilterConfig(
                mode = filterMode,
                processNoiseQ = (prefs[Keys.PROCESS_NOISE_Q] ?: 0.65).coerceIn(0.05, 3.0),
                measurementNoiseR = (prefs[Keys.MEASUREMENT_NOISE_R] ?: 1.6).coerceIn(0.2, 8.0),
                emaAlpha = (prefs[Keys.EMA_ALPHA] ?: 0.35).coerceIn(0.05, 0.90),
            ),
        )
    }

    suspend fun setSpeedUnit(unit: SpeedUnit) {
        context.settingsDataStore.edit { it[Keys.SPEED_UNIT] = unit.name }
    }

    suspend fun setGaugeMode(mode: GaugeMode) {
        context.settingsDataStore.edit { it[Keys.GAUGE_MODE] = mode.name }
    }

    suspend fun setTransportMode(mode: TransportMode) {
        context.settingsDataStore.edit { it[Keys.TRANSPORT_MODE] = mode.name }
    }

    suspend fun setSelectedThemeId(themeId: String) {
        val theme = SpeedometerThemes.byId(themeId)
        context.settingsDataStore.edit {
            it[Keys.SELECTED_THEME_ID] = theme.id
            it[Keys.DARK_MODE] = theme.isDark
        }
    }

    suspend fun setPremiumThemesUnlocked(unlocked: Boolean) {
        context.settingsDataStore.edit { it[Keys.PREMIUM_THEMES_UNLOCKED] = unlocked }
    }

    suspend fun setShowDualUnit(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_DUAL_UNIT] = enabled }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.settingsDataStore.edit {
            it[Keys.DARK_MODE] = enabled
            val currentId = it[Keys.SELECTED_THEME_ID] ?: SpeedometerThemes.NightMinimal.id
            val current = SpeedometerThemes.byId(currentId)
            if (current.isDark != enabled) {
                it[Keys.SELECTED_THEME_ID] = if (enabled) {
                    SpeedometerThemes.NightMinimal.id
                } else {
                    SpeedometerThemes.DaylightWhite.id
                }
            }
        }
    }

    suspend fun setHudMirror(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HUD_MIRROR] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setSpeedAlertLimit(limit: Int) {
        context.settingsDataStore.edit { it[Keys.SPEED_ALERT_LIMIT] = limit.coerceAtLeast(0) }
    }

    suspend fun setHapticAlert(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAPTIC_ALERT] = enabled }
    }

    suspend fun setAudioAlert(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUDIO_ALERT] = enabled }
    }

    suspend fun setFilterMode(mode: FilterMode) {
        context.settingsDataStore.edit { it[Keys.FILTER_MODE] = mode.name }
    }

    suspend fun setProcessNoiseQ(q: Double) {
        context.settingsDataStore.edit { it[Keys.PROCESS_NOISE_Q] = q.coerceIn(0.05, 3.0) }
    }

    suspend fun setMeasurementNoiseR(r: Double) {
        context.settingsDataStore.edit { it[Keys.MEASUREMENT_NOISE_R] = r.coerceIn(0.2, 8.0) }
    }

    suspend fun setEmaAlpha(alpha: Double) {
        context.settingsDataStore.edit { it[Keys.EMA_ALPHA] = alpha.coerceIn(0.05, 0.90) }
    }

    suspend fun restoreFilterDefaults() {
        context.settingsDataStore.edit {
            it[Keys.FILTER_MODE] = FilterMode.KALMAN.name
            it[Keys.PROCESS_NOISE_Q] = 0.65
            it[Keys.MEASUREMENT_NOISE_R] = 1.6
            it[Keys.EMA_ALPHA] = 0.35
        }
    }
}
