package com.islandos.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.islandos.app.model.CalibrationSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.calibrationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "island_calibration"
)

/**
 * DataStore Preferences repository persisting camera cutout calibration offsets,
 * pill dimensions, overlay enabled state, and Android event toggles.
 */
class CalibrationStore(private val context: Context) {

    private object Keys {
        val OFFSET_X = intPreferencesKey("offset_x")
        val OFFSET_Y = intPreferencesKey("offset_y")
        val PILL_WIDTH_DP = intPreferencesKey("pill_width_dp")
        val PILL_HEIGHT_DP = intPreferencesKey("pill_height_dp")
        val IS_ENABLED = booleanPreferencesKey("is_enabled")
        val SHOW_IDLE_CUTOUT = booleanPreferencesKey("show_idle_cutout")
        val EVENT_BATTERY = booleanPreferencesKey("event_battery")
        val EVENT_AUDIO_DEVICES = booleanPreferencesKey("event_audio_devices")
        val EVENT_RINGER_MODE = booleanPreferencesKey("event_ringer_mode")
        val EVENT_FLASHLIGHT = booleanPreferencesKey("event_flashlight")
        val EVENT_CONNECTIVITY = booleanPreferencesKey("event_connectivity")
        val EVENT_VOLUME = booleanPreferencesKey("event_volume")
        val EVENT_OTP = booleanPreferencesKey("event_otp")
    }

    val settings: Flow<CalibrationSettings> = context.calibrationDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val d = CalibrationSettings.DEFAULT
            CalibrationSettings(
                offsetX = prefs[Keys.OFFSET_X] ?: d.offsetX,
                offsetY = prefs[Keys.OFFSET_Y] ?: d.offsetY,
                pillWidthDp = prefs[Keys.PILL_WIDTH_DP] ?: d.pillWidthDp,
                pillHeightDp = prefs[Keys.PILL_HEIGHT_DP] ?: d.pillHeightDp,
                isEnabled = prefs[Keys.IS_ENABLED] ?: d.isEnabled,
                showIdleCutout = prefs[Keys.SHOW_IDLE_CUTOUT] ?: d.showIdleCutout,
                eventBattery = prefs[Keys.EVENT_BATTERY] ?: d.eventBattery,
                eventAudioDevices = prefs[Keys.EVENT_AUDIO_DEVICES] ?: d.eventAudioDevices,
                eventRingerMode = prefs[Keys.EVENT_RINGER_MODE] ?: d.eventRingerMode,
                eventFlashlight = prefs[Keys.EVENT_FLASHLIGHT] ?: d.eventFlashlight,
                eventConnectivity = prefs[Keys.EVENT_CONNECTIVITY] ?: d.eventConnectivity,
                eventVolume = prefs[Keys.EVENT_VOLUME] ?: d.eventVolume,
                eventOtp = prefs[Keys.EVENT_OTP] ?: d.eventOtp,
            )
        }

    suspend fun setOffsetX(value: Int) {
        context.calibrationDataStore.edit { it[Keys.OFFSET_X] = value.coerceIn(-120, 120) }
    }

    suspend fun setOffsetY(value: Int) {
        context.calibrationDataStore.edit { it[Keys.OFFSET_Y] = value.coerceIn(0, 80) }
    }

    suspend fun setPillWidthDp(value: Int) {
        context.calibrationDataStore.edit { it[Keys.PILL_WIDTH_DP] = value.coerceIn(64, 220) }
    }

    suspend fun setPillHeightDp(value: Int) {
        context.calibrationDataStore.edit { it[Keys.PILL_HEIGHT_DP] = value.coerceIn(24, 52) }
    }

    suspend fun setEnabled(enabled: Boolean) {
        context.calibrationDataStore.edit { it[Keys.IS_ENABLED] = enabled }
    }

    suspend fun setShowIdleCutout(show: Boolean) {
        context.calibrationDataStore.edit { it[Keys.SHOW_IDLE_CUTOUT] = show }
    }

    suspend fun setEventBattery(enabled: Boolean) {
        context.calibrationDataStore.edit { it[Keys.EVENT_BATTERY] = enabled }
    }

    suspend fun setEventAudioDevices(enabled: Boolean) {
        context.calibrationDataStore.edit { it[Keys.EVENT_AUDIO_DEVICES] = enabled }
    }

    suspend fun setEventRingerMode(enabled: Boolean) {
        context.calibrationDataStore.edit { it[Keys.EVENT_RINGER_MODE] = enabled }
    }

    suspend fun setEventFlashlight(enabled: Boolean) {
        context.calibrationDataStore.edit { it[Keys.EVENT_FLASHLIGHT] = enabled }
    }

    suspend fun setEventConnectivity(enabled: Boolean) {
        context.calibrationDataStore.edit { it[Keys.EVENT_CONNECTIVITY] = enabled }
    }

    suspend fun setEventVolume(enabled: Boolean) {
        context.calibrationDataStore.edit { it[Keys.EVENT_VOLUME] = enabled }
    }

    suspend fun setEventOtp(enabled: Boolean) {
        context.calibrationDataStore.edit { it[Keys.EVENT_OTP] = enabled }
    }

    suspend fun resetCalibration() {
        context.calibrationDataStore.edit { prefs ->
            prefs[Keys.OFFSET_X] = CalibrationSettings.DEFAULT.offsetX
            prefs[Keys.OFFSET_Y] = CalibrationSettings.DEFAULT.offsetY
            prefs[Keys.PILL_WIDTH_DP] = CalibrationSettings.DEFAULT.pillWidthDp
            prefs[Keys.PILL_HEIGHT_DP] = CalibrationSettings.DEFAULT.pillHeightDp
            prefs[Keys.SHOW_IDLE_CUTOUT] = CalibrationSettings.DEFAULT.showIdleCutout
        }
    }
}
