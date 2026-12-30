package com.islandos.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.ExpandAccentMode
import com.islandos.app.model.PillTapAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.calibrationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "island_calibration"
)

/**
 * DataStore Preferences repository persisting camera cutout calibration offsets,
 * pill dimensions, overlay enabled state, Android event toggles, and notification
 * expand bar customization.
 */
class CalibrationStore(private val context: Context) {

    private object Keys {
        val OFFSET_X = intPreferencesKey("offset_x")
        val OFFSET_Y = intPreferencesKey("offset_y")
        val PILL_WIDTH_DP = intPreferencesKey("pill_width_dp")
        val PILL_HEIGHT_DP = intPreferencesKey("pill_height_dp")
        val IS_ENABLED = booleanPreferencesKey("is_enabled")
        val SHOW_IDLE_CUTOUT = booleanPreferencesKey("show_idle_cutout")

        // Android System Events
        val EVENT_BATTERY = booleanPreferencesKey("event_battery")
        val EVENT_AUDIO_DEVICES = booleanPreferencesKey("event_audio_devices")
        val EVENT_RINGER_MODE = booleanPreferencesKey("event_ringer_mode")
        val EVENT_FLASHLIGHT = booleanPreferencesKey("event_flashlight")
        val EVENT_CONNECTIVITY = booleanPreferencesKey("event_connectivity")
        val EVENT_VOLUME = booleanPreferencesKey("event_volume")
        val EVENT_OTP = booleanPreferencesKey("event_otp")
        val EVENT_NAVIGATION = booleanPreferencesKey("event_navigation")

        // Expand Bar Customization
        val EXPANDED_WIDTH_DP = intPreferencesKey("expanded_width_dp")
        val EXPANDED_CORNER_RADIUS_DP = intPreferencesKey("expanded_corner_radius_dp")
        val EXPANDED_HEIGHT_OFFSET_DP = intPreferencesKey("expanded_height_offset_dp")
        val EXPANDED_BG_OPACITY = intPreferencesKey("expanded_bg_opacity")
        val BORDER_OPACITY = intPreferencesKey("border_opacity")
        val EXPAND_ACCENT_MODE = stringPreferencesKey("expand_accent_mode")
        val NOTIF_AUTO_DISMISS_SEC = intPreferencesKey("notif_auto_dismiss_sec")
        val AUTO_EXPAND_NOTIFS = booleanPreferencesKey("auto_expand_notifs")
        val PILL_TAP_ACTION = stringPreferencesKey("pill_tap_action")
        val SWIPE_UP_COLLAPSE = booleanPreferencesKey("swipe_up_collapse")
        val SHOW_SECONDARY_CHIP = booleanPreferencesKey("show_secondary_chip")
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
            val accentMode = prefs[Keys.EXPAND_ACCENT_MODE]?.let { raw ->
                ExpandAccentMode.entries.firstOrNull { it.name == raw }
            } ?: d.expandAccentMode
            val tapAction = prefs[Keys.PILL_TAP_ACTION]?.let { raw ->
                PillTapAction.entries.firstOrNull { it.name == raw }
            } ?: d.pillTapAction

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
                eventNavigation = prefs[Keys.EVENT_NAVIGATION] ?: d.eventNavigation,
                expandedWidthDp = prefs[Keys.EXPANDED_WIDTH_DP] ?: d.expandedWidthDp,
                expandedCornerRadiusDp = prefs[Keys.EXPANDED_CORNER_RADIUS_DP] ?: d.expandedCornerRadiusDp,
                expandedHeightOffsetDp = prefs[Keys.EXPANDED_HEIGHT_OFFSET_DP] ?: d.expandedHeightOffsetDp,
                expandedBgOpacityPercent = prefs[Keys.EXPANDED_BG_OPACITY] ?: d.expandedBgOpacityPercent,
                borderOpacityPercent = prefs[Keys.BORDER_OPACITY] ?: d.borderOpacityPercent,
                expandAccentMode = accentMode,
                notificationAutoDismissSeconds = prefs[Keys.NOTIF_AUTO_DISMISS_SEC] ?: d.notificationAutoDismissSeconds,
                autoExpandNotifications = prefs[Keys.AUTO_EXPAND_NOTIFS] ?: d.autoExpandNotifications,
                pillTapAction = tapAction,
                swipeUpToCollapse = prefs[Keys.SWIPE_UP_COLLAPSE] ?: d.swipeUpToCollapse,
                showSecondaryChip = prefs[Keys.SHOW_SECONDARY_CHIP] ?: d.showSecondaryChip,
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

    suspend fun setEventNavigation(enabled: Boolean) {
        context.calibrationDataStore.edit { it[Keys.EVENT_NAVIGATION] = enabled }
    }

    suspend fun setExpandedWidthDp(value: Int) {
        context.calibrationDataStore.edit { it[Keys.EXPANDED_WIDTH_DP] = value.coerceIn(280, 390) }
    }

    suspend fun setExpandedCornerRadiusDp(value: Int) {
        context.calibrationDataStore.edit { it[Keys.EXPANDED_CORNER_RADIUS_DP] = value.coerceIn(16, 36) }
    }

    suspend fun setExpandedHeightOffsetDp(value: Int) {
        context.calibrationDataStore.edit { it[Keys.EXPANDED_HEIGHT_OFFSET_DP] = value.coerceIn(-16, 36) }
    }

    suspend fun setExpandedBgOpacityPercent(value: Int) {
        context.calibrationDataStore.edit { it[Keys.EXPANDED_BG_OPACITY] = value.coerceIn(75, 100) }
    }

    suspend fun setBorderOpacityPercent(value: Int) {
        context.calibrationDataStore.edit { it[Keys.BORDER_OPACITY] = value.coerceIn(0, 40) }
    }

    suspend fun setExpandAccentMode(mode: ExpandAccentMode) {
        context.calibrationDataStore.edit { it[Keys.EXPAND_ACCENT_MODE] = mode.name }
    }

    suspend fun setNotificationAutoDismissSeconds(seconds: Int) {
        context.calibrationDataStore.edit { it[Keys.NOTIF_AUTO_DISMISS_SEC] = seconds.coerceIn(3, 15) }
    }

    suspend fun setAutoExpandNotifications(enabled: Boolean) {
        context.calibrationDataStore.edit { it[Keys.AUTO_EXPAND_NOTIFS] = enabled }
    }

    suspend fun setPillTapAction(action: PillTapAction) {
        context.calibrationDataStore.edit { it[Keys.PILL_TAP_ACTION] = action.name }
    }

    suspend fun setSwipeUpToCollapse(enabled: Boolean) {
        context.calibrationDataStore.edit { it[Keys.SWIPE_UP_COLLAPSE] = enabled }
    }

    suspend fun setShowSecondaryChip(show: Boolean) {
        context.calibrationDataStore.edit { it[Keys.SHOW_SECONDARY_CHIP] = show }
    }

    suspend fun resetCalibration() {
        val d = CalibrationSettings.DEFAULT
        context.calibrationDataStore.edit { prefs ->
            prefs[Keys.OFFSET_X] = d.offsetX
            prefs[Keys.OFFSET_Y] = d.offsetY
            prefs[Keys.PILL_WIDTH_DP] = d.pillWidthDp
            prefs[Keys.PILL_HEIGHT_DP] = d.pillHeightDp
            prefs[Keys.SHOW_IDLE_CUTOUT] = d.showIdleCutout
        }
    }

    suspend fun resetExpandBarStyle() {
        val d = CalibrationSettings.DEFAULT
        context.calibrationDataStore.edit { prefs ->
            prefs[Keys.EXPANDED_WIDTH_DP] = d.expandedWidthDp
            prefs[Keys.EXPANDED_CORNER_RADIUS_DP] = d.expandedCornerRadiusDp
            prefs[Keys.EXPANDED_HEIGHT_OFFSET_DP] = d.expandedHeightOffsetDp
            prefs[Keys.EXPANDED_BG_OPACITY] = d.expandedBgOpacityPercent
            prefs[Keys.BORDER_OPACITY] = d.borderOpacityPercent
            prefs[Keys.EXPAND_ACCENT_MODE] = d.expandAccentMode.name
            prefs[Keys.NOTIF_AUTO_DISMISS_SEC] = d.notificationAutoDismissSeconds
            prefs[Keys.AUTO_EXPAND_NOTIFS] = d.autoExpandNotifications
            prefs[Keys.PILL_TAP_ACTION] = d.pillTapAction.name
            prefs[Keys.SWIPE_UP_COLLAPSE] = d.swipeUpToCollapse
            prefs[Keys.SHOW_SECONDARY_CHIP] = d.showSecondaryChip
        }
    }
}
