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
 * pill dimensions, and overlay enabled state.
 */
class CalibrationStore(private val context: Context) {

    private object Keys {
        val OFFSET_X = intPreferencesKey("offset_x")
        val OFFSET_Y = intPreferencesKey("offset_y")
        val PILL_WIDTH_DP = intPreferencesKey("pill_width_dp")
        val PILL_HEIGHT_DP = intPreferencesKey("pill_height_dp")
        val IS_ENABLED = booleanPreferencesKey("is_enabled")
        val SHOW_IDLE_CUTOUT = booleanPreferencesKey("show_idle_cutout")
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
            CalibrationSettings(
                offsetX = prefs[Keys.OFFSET_X] ?: CalibrationSettings.DEFAULT.offsetX,
                offsetY = prefs[Keys.OFFSET_Y] ?: CalibrationSettings.DEFAULT.offsetY,
                pillWidthDp = prefs[Keys.PILL_WIDTH_DP] ?: CalibrationSettings.DEFAULT.pillWidthDp,
                pillHeightDp = prefs[Keys.PILL_HEIGHT_DP] ?: CalibrationSettings.DEFAULT.pillHeightDp,
                isEnabled = prefs[Keys.IS_ENABLED] ?: CalibrationSettings.DEFAULT.isEnabled,
                showIdleCutout = prefs[Keys.SHOW_IDLE_CUTOUT] ?: CalibrationSettings.DEFAULT.showIdleCutout,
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
