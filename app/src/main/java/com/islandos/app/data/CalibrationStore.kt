package com.islandos.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.ExpandAccentMode
import com.islandos.app.model.FilterMode
import com.islandos.app.model.IdleCutoutShortcut
import com.islandos.app.model.PillTapAction
import com.islandos.app.model.RippleStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.calibrationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "island_calibration"
)

/**
 * DataStore Preferences repository persisting cutout calibration, Android event toggles,
 * expand-bar styling, Intelligence Engine rules, visual effects, Out-of-Notch utilities,
 * and MindSpace Bridge preferences, plus JSON backup/restore.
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

        // Intelligence Engine
        val NOISE_SHIELD = booleanPreferencesKey("noise_shield_enabled")
        val UPI_FLASH = booleanPreferencesKey("upi_flash_enabled")
        val SMART_ACTIONS = booleanPreferencesKey("smart_actions_enabled")
        val MESSAGE_GROUPING = booleanPreferencesKey("message_grouping_enabled")
        val THERMAL_ALERT = booleanPreferencesKey("thermal_alert_enabled")
        val COMMUTE_LOCK = booleanPreferencesKey("commute_lock_enabled")
        val SLEEP_MODE = booleanPreferencesKey("sleep_mode_enabled")
        val SLEEP_START_HOUR = intPreferencesKey("sleep_start_hour")
        val SLEEP_START_MINUTE = intPreferencesKey("sleep_start_minute")
        val SLEEP_END_HOUR = intPreferencesKey("sleep_end_hour")
        val SLEEP_END_MINUTE = intPreferencesKey("sleep_end_minute")
        val APP_FILTER_MODE = stringPreferencesKey("app_filter_mode")
        val FILTERED_PACKAGES = stringSetPreferencesKey("filtered_packages")
        val PINNED_PRIORITY_PACKAGES = stringSetPreferencesKey("pinned_priority_packages")
        val BLOCKED_KEYWORDS = stringSetPreferencesKey("blocked_keywords")
        val ALLOWED_KEYWORDS = stringSetPreferencesKey("allowed_keywords")
        val BLOCKED_TODAY_COUNT = intPreferencesKey("blocked_today_count")
        val BLOCKED_TODAY_DATE = stringPreferencesKey("blocked_today_date")

        // Smart Category Toggles
        val CATEGORY_CALLS = booleanPreferencesKey("category_calls")
        val CATEGORY_MEDIA = booleanPreferencesKey("category_media")
        val CATEGORY_TIMERS_ALARMS = booleanPreferencesKey("category_timers_alarms")
        val CATEGORY_CHAT_MESSAGES = booleanPreferencesKey("category_chat_messages")
        val CATEGORY_UPI_BANK = booleanPreferencesKey("category_upi_bank")
        val CATEGORY_OTPS = booleanPreferencesKey("category_otps")
        val CATEGORY_DELIVERY_RIDES = booleanPreferencesKey("category_delivery_rides")
        val CATEGORY_DOWNLOADS = booleanPreferencesKey("category_downloads")
        val CATEGORY_SYSTEM_EVENTS = booleanPreferencesKey("category_system_events")

        // Ripple & Visual Effects
        val RIPPLE_ENABLED = booleanPreferencesKey("ripple_enabled")
        val RIPPLE_STYLE = stringPreferencesKey("ripple_style")
        val BURN_IN_PROTECTION = booleanPreferencesKey("burn_in_protection")
        val AUTO_DIM = booleanPreferencesKey("auto_dim_enabled")
        val FROSTED_BLUR = booleanPreferencesKey("frosted_blur_enabled")

        // Pro Extras & Out-of-Notch / Auto-Hide Rules
        val FULLSCREEN_AUTO_HIDE = booleanPreferencesKey("fullscreen_auto_hide")
        val AUTO_HIDE_CAMERA = booleanPreferencesKey("auto_hide_camera")
        val AUTO_HIDE_LOCKSCREEN = booleanPreferencesKey("auto_hide_lockscreen")
        val AUTO_HIDE_AOD = booleanPreferencesKey("auto_hide_aod")
        val IDLE_SINGLE_TAP = stringPreferencesKey("idle_single_tap")
        val IDLE_DOUBLE_TAP = stringPreferencesKey("idle_double_tap")
        val IDLE_LONG_PRESS = stringPreferencesKey("idle_long_press")
        val PALETTE_TINT = booleanPreferencesKey("palette_tint_enabled")
        val PILL_SWIPE = booleanPreferencesKey("pill_swipe_enabled")
        val TELEMETRY_CHARGING = booleanPreferencesKey("telemetry_charging")
        val TELEMETRY_SPEED = booleanPreferencesKey("telemetry_speed")
        val TELEMETRY_HOTSPOT = booleanPreferencesKey("telemetry_hotspot")
        val TELEMETRY_PRIVACY = booleanPreferencesKey("telemetry_privacy")
        val CLIPBOARD_PILL = booleanPreferencesKey("clipboard_pill")
        val EDGE_PROGRESS_BAR = booleanPreferencesKey("edge_progress_bar")
        val EDGE_LIGHTING = booleanPreferencesKey("edge_lighting")
        val DETACHABLE_CHIP = booleanPreferencesKey("detachable_chip")
        val STATUS_MICRO_TELEMETRY = booleanPreferencesKey("status_micro_telemetry")

        // MindSpace Bridge
        val MINDSPACE_ENABLED = booleanPreferencesKey("mindspace_enabled")
        val MINDSPACE_DEFAULT_FOLDER = stringPreferencesKey("mindspace_default_folder")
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
            val today = todayStamp()
            val storedDate = prefs[Keys.BLOCKED_TODAY_DATE] ?: ""
            val blockedCount = if (storedDate == today) (prefs[Keys.BLOCKED_TODAY_COUNT] ?: 0) else 0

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
                expandAccentMode = enumByName(prefs[Keys.EXPAND_ACCENT_MODE], d.expandAccentMode),
                notificationAutoDismissSeconds = prefs[Keys.NOTIF_AUTO_DISMISS_SEC] ?: d.notificationAutoDismissSeconds,
                autoExpandNotifications = prefs[Keys.AUTO_EXPAND_NOTIFS] ?: d.autoExpandNotifications,
                pillTapAction = enumByName(prefs[Keys.PILL_TAP_ACTION], d.pillTapAction),
                swipeUpToCollapse = prefs[Keys.SWIPE_UP_COLLAPSE] ?: d.swipeUpToCollapse,
                showSecondaryChip = prefs[Keys.SHOW_SECONDARY_CHIP] ?: d.showSecondaryChip,
                noiseShieldEnabled = prefs[Keys.NOISE_SHIELD] ?: d.noiseShieldEnabled,
                upiFlashEnabled = prefs[Keys.UPI_FLASH] ?: d.upiFlashEnabled,
                smartActionsEnabled = prefs[Keys.SMART_ACTIONS] ?: d.smartActionsEnabled,
                messageGroupingEnabled = prefs[Keys.MESSAGE_GROUPING] ?: d.messageGroupingEnabled,
                thermalAlertEnabled = prefs[Keys.THERMAL_ALERT] ?: d.thermalAlertEnabled,
                commuteLockEnabled = prefs[Keys.COMMUTE_LOCK] ?: d.commuteLockEnabled,
                sleepModeEnabled = prefs[Keys.SLEEP_MODE] ?: d.sleepModeEnabled,
                sleepStartHour = prefs[Keys.SLEEP_START_HOUR] ?: d.sleepStartHour,
                sleepStartMinute = prefs[Keys.SLEEP_START_MINUTE] ?: d.sleepStartMinute,
                sleepEndHour = prefs[Keys.SLEEP_END_HOUR] ?: d.sleepEndHour,
                sleepEndMinute = prefs[Keys.SLEEP_END_MINUTE] ?: d.sleepEndMinute,
                appFilterMode = enumByName(prefs[Keys.APP_FILTER_MODE], d.appFilterMode),
                filteredPackages = prefs[Keys.FILTERED_PACKAGES] ?: d.filteredPackages,
                pinnedPriorityPackages = prefs[Keys.PINNED_PRIORITY_PACKAGES] ?: d.pinnedPriorityPackages,
                blockedKeywords = prefs[Keys.BLOCKED_KEYWORDS] ?: d.blockedKeywords,
                allowedKeywords = prefs[Keys.ALLOWED_KEYWORDS] ?: d.allowedKeywords,
                categoryCalls = prefs[Keys.CATEGORY_CALLS] ?: d.categoryCalls,
                categoryMedia = prefs[Keys.CATEGORY_MEDIA] ?: d.categoryMedia,
                categoryTimersAlarms = prefs[Keys.CATEGORY_TIMERS_ALARMS] ?: d.categoryTimersAlarms,
                categoryChatMessages = prefs[Keys.CATEGORY_CHAT_MESSAGES] ?: d.categoryChatMessages,
                categoryUpiBank = prefs[Keys.CATEGORY_UPI_BANK] ?: d.categoryUpiBank,
                categoryOtps = prefs[Keys.CATEGORY_OTPS] ?: d.categoryOtps,
                categoryDeliveryRides = prefs[Keys.CATEGORY_DELIVERY_RIDES] ?: d.categoryDeliveryRides,
                categoryDownloads = prefs[Keys.CATEGORY_DOWNLOADS] ?: d.categoryDownloads,
                categorySystemEvents = prefs[Keys.CATEGORY_SYSTEM_EVENTS] ?: d.categorySystemEvents,
                blockedTodayCount = blockedCount,
                blockedTodayDate = today,
                rippleEnabled = prefs[Keys.RIPPLE_ENABLED] ?: d.rippleEnabled,
                rippleStyle = enumByName(prefs[Keys.RIPPLE_STYLE], d.rippleStyle),
                burnInProtectionEnabled = prefs[Keys.BURN_IN_PROTECTION] ?: d.burnInProtectionEnabled,
                autoDimEnabled = prefs[Keys.AUTO_DIM] ?: d.autoDimEnabled,
                frostedBlurEnabled = prefs[Keys.FROSTED_BLUR] ?: d.frostedBlurEnabled,
                fullscreenAutoHide = prefs[Keys.FULLSCREEN_AUTO_HIDE] ?: d.fullscreenAutoHide,
                autoHideCameraApp = prefs[Keys.AUTO_HIDE_CAMERA] ?: d.autoHideCameraApp,
                autoHideLockscreen = prefs[Keys.AUTO_HIDE_LOCKSCREEN] ?: d.autoHideLockscreen,
                autoHideAod = prefs[Keys.AUTO_HIDE_AOD] ?: d.autoHideAod,
                idleSingleTap = enumByName(prefs[Keys.IDLE_SINGLE_TAP], d.idleSingleTap),
                idleDoubleTap = enumByName(prefs[Keys.IDLE_DOUBLE_TAP], d.idleDoubleTap),
                idleLongPress = enumByName(prefs[Keys.IDLE_LONG_PRESS], d.idleLongPress),
                paletteTintEnabled = prefs[Keys.PALETTE_TINT] ?: d.paletteTintEnabled,
                pillSwipeEnabled = prefs[Keys.PILL_SWIPE] ?: d.pillSwipeEnabled,
                telemetryChargingEnabled = prefs[Keys.TELEMETRY_CHARGING] ?: d.telemetryChargingEnabled,
                telemetrySpeedEnabled = prefs[Keys.TELEMETRY_SPEED] ?: d.telemetrySpeedEnabled,
                telemetryHotspotEnabled = prefs[Keys.TELEMETRY_HOTSPOT] ?: d.telemetryHotspotEnabled,
                telemetryPrivacyEnabled = prefs[Keys.TELEMETRY_PRIVACY] ?: d.telemetryPrivacyEnabled,
                clipboardPillEnabled = prefs[Keys.CLIPBOARD_PILL] ?: d.clipboardPillEnabled,
                edgeProgressBarEnabled = prefs[Keys.EDGE_PROGRESS_BAR] ?: d.edgeProgressBarEnabled,
                edgeLightingEnabled = prefs[Keys.EDGE_LIGHTING] ?: d.edgeLightingEnabled,
                detachableChipEnabled = prefs[Keys.DETACHABLE_CHIP] ?: d.detachableChipEnabled,
                statusMicroTelemetryEnabled = prefs[Keys.STATUS_MICRO_TELEMETRY] ?: d.statusMicroTelemetryEnabled,
                mindSpaceEnabled = prefs[Keys.MINDSPACE_ENABLED] ?: d.mindSpaceEnabled,
                mindSpaceDefaultFolder = prefs[Keys.MINDSPACE_DEFAULT_FOLDER] ?: d.mindSpaceDefaultFolder,
            )
        }

    // --- Cutout Calibration ---
    suspend fun setOffsetX(value: Int) = edit { it[Keys.OFFSET_X] = value.coerceIn(-120, 120) }
    suspend fun setOffsetY(value: Int) = edit { it[Keys.OFFSET_Y] = value.coerceIn(0, 80) }
    suspend fun setPillWidthDp(value: Int) = edit { it[Keys.PILL_WIDTH_DP] = value.coerceIn(64, 220) }
    suspend fun setPillHeightDp(value: Int) = edit { it[Keys.PILL_HEIGHT_DP] = value.coerceIn(24, 52) }
    suspend fun setEnabled(enabled: Boolean) = edit { it[Keys.IS_ENABLED] = enabled }
    suspend fun setShowIdleCutout(show: Boolean) = edit { it[Keys.SHOW_IDLE_CUTOUT] = show }

    // --- Android System Events ---
    suspend fun setEventBattery(enabled: Boolean) = edit { it[Keys.EVENT_BATTERY] = enabled }
    suspend fun setEventAudioDevices(enabled: Boolean) = edit { it[Keys.EVENT_AUDIO_DEVICES] = enabled }
    suspend fun setEventRingerMode(enabled: Boolean) = edit { it[Keys.EVENT_RINGER_MODE] = enabled }
    suspend fun setEventFlashlight(enabled: Boolean) = edit { it[Keys.EVENT_FLASHLIGHT] = enabled }
    suspend fun setEventConnectivity(enabled: Boolean) = edit { it[Keys.EVENT_CONNECTIVITY] = enabled }
    suspend fun setEventVolume(enabled: Boolean) = edit { it[Keys.EVENT_VOLUME] = enabled }
    suspend fun setEventOtp(enabled: Boolean) = edit { it[Keys.EVENT_OTP] = enabled }
    suspend fun setEventNavigation(enabled: Boolean) = edit { it[Keys.EVENT_NAVIGATION] = enabled }

    // --- Expand Bar Customization ---
    suspend fun setExpandedWidthDp(value: Int) = edit { it[Keys.EXPANDED_WIDTH_DP] = value.coerceIn(280, 390) }
    suspend fun setExpandedCornerRadiusDp(value: Int) = edit { it[Keys.EXPANDED_CORNER_RADIUS_DP] = value.coerceIn(16, 36) }
    suspend fun setExpandedHeightOffsetDp(value: Int) = edit { it[Keys.EXPANDED_HEIGHT_OFFSET_DP] = value.coerceIn(-16, 36) }
    suspend fun setExpandedBgOpacityPercent(value: Int) = edit { it[Keys.EXPANDED_BG_OPACITY] = value.coerceIn(75, 100) }
    suspend fun setBorderOpacityPercent(value: Int) = edit { it[Keys.BORDER_OPACITY] = value.coerceIn(0, 40) }
    suspend fun setExpandAccentMode(mode: ExpandAccentMode) = edit { it[Keys.EXPAND_ACCENT_MODE] = mode.name }
    suspend fun setNotificationAutoDismissSeconds(seconds: Int) = edit { it[Keys.NOTIF_AUTO_DISMISS_SEC] = seconds.coerceIn(3, 15) }
    suspend fun setAutoExpandNotifications(enabled: Boolean) = edit { it[Keys.AUTO_EXPAND_NOTIFS] = enabled }
    suspend fun setPillTapAction(action: PillTapAction) = edit { it[Keys.PILL_TAP_ACTION] = action.name }
    suspend fun setSwipeUpToCollapse(enabled: Boolean) = edit { it[Keys.SWIPE_UP_COLLAPSE] = enabled }
    suspend fun setShowSecondaryChip(show: Boolean) = edit { it[Keys.SHOW_SECONDARY_CHIP] = show }

    // --- Intelligence Engine ---
    suspend fun setNoiseShieldEnabled(enabled: Boolean) = edit { it[Keys.NOISE_SHIELD] = enabled }
    suspend fun setUpiFlashEnabled(enabled: Boolean) = edit { it[Keys.UPI_FLASH] = enabled }
    suspend fun setSmartActionsEnabled(enabled: Boolean) = edit { it[Keys.SMART_ACTIONS] = enabled }
    suspend fun setMessageGroupingEnabled(enabled: Boolean) = edit { it[Keys.MESSAGE_GROUPING] = enabled }
    suspend fun setThermalAlertEnabled(enabled: Boolean) = edit { it[Keys.THERMAL_ALERT] = enabled }
    suspend fun setCommuteLockEnabled(enabled: Boolean) = edit { it[Keys.COMMUTE_LOCK] = enabled }
    suspend fun setSleepModeEnabled(enabled: Boolean) = edit { it[Keys.SLEEP_MODE] = enabled }
    suspend fun setSleepStartHour(hour: Int) = edit { it[Keys.SLEEP_START_HOUR] = hour.coerceIn(0, 23) }
    suspend fun setSleepEndHour(hour: Int) = edit { it[Keys.SLEEP_END_HOUR] = hour.coerceIn(0, 23) }
    suspend fun setSleepStartTime(hour: Int, minute: Int) = edit {
        it[Keys.SLEEP_START_HOUR] = hour.coerceIn(0, 23)
        it[Keys.SLEEP_START_MINUTE] = minute.coerceIn(0, 59)
    }

    suspend fun setSleepEndTime(hour: Int, minute: Int) = edit {
        it[Keys.SLEEP_END_HOUR] = hour.coerceIn(0, 23)
        it[Keys.SLEEP_END_MINUTE] = minute.coerceIn(0, 59)
    }

    suspend fun setAppFilterMode(mode: FilterMode) = edit { it[Keys.APP_FILTER_MODE] = mode.name }
    suspend fun setFilteredPackages(packages: Set<String>) = edit { it[Keys.FILTERED_PACKAGES] = packages }

    suspend fun toggleFilteredPackage(pkg: String) = edit { prefs ->
        val next = (prefs[Keys.FILTERED_PACKAGES] ?: emptySet()).toMutableSet()
        if (!next.add(pkg)) next.remove(pkg)
        prefs[Keys.FILTERED_PACKAGES] = next
    }

    suspend fun togglePinnedPriorityPackage(pkg: String) = edit { prefs ->
        val next = (prefs[Keys.PINNED_PRIORITY_PACKAGES] ?: emptySet()).toMutableSet()
        if (!next.add(pkg)) next.remove(pkg)
        prefs[Keys.PINNED_PRIORITY_PACKAGES] = next
    }

    suspend fun addBlockedKeyword(raw: String) = edit { prefs ->
        val kw = com.islandos.app.intelligence.FilterManager.normalizeKeyword(raw)
        if (kw.isBlank()) return@edit
        val next = (prefs[Keys.BLOCKED_KEYWORDS] ?: emptySet()).toMutableSet()
        next.add(kw)
        prefs[Keys.BLOCKED_KEYWORDS] = next
    }

    suspend fun removeBlockedKeyword(keyword: String) = edit { prefs ->
        val next = (prefs[Keys.BLOCKED_KEYWORDS] ?: emptySet()).toMutableSet()
        next.remove(keyword)
        prefs[Keys.BLOCKED_KEYWORDS] = next
    }

    suspend fun addAllowedKeyword(raw: String) = edit { prefs ->
        val kw = com.islandos.app.intelligence.FilterManager.normalizeKeyword(raw)
        if (kw.isBlank()) return@edit
        val next = (prefs[Keys.ALLOWED_KEYWORDS] ?: emptySet()).toMutableSet()
        next.add(kw)
        prefs[Keys.ALLOWED_KEYWORDS] = next
    }

    suspend fun removeAllowedKeyword(keyword: String) = edit { prefs ->
        val next = (prefs[Keys.ALLOWED_KEYWORDS] ?: emptySet()).toMutableSet()
        next.remove(keyword)
        prefs[Keys.ALLOWED_KEYWORDS] = next
    }

    suspend fun setCategoryEnabled(category: com.islandos.app.model.SmartCategory, enabled: Boolean) = edit { prefs ->
        when (category) {
            com.islandos.app.model.SmartCategory.CALLS -> prefs[Keys.CATEGORY_CALLS] = enabled
            com.islandos.app.model.SmartCategory.MEDIA -> prefs[Keys.CATEGORY_MEDIA] = enabled
            com.islandos.app.model.SmartCategory.TIMERS_ALARMS -> prefs[Keys.CATEGORY_TIMERS_ALARMS] = enabled
            com.islandos.app.model.SmartCategory.CHAT_MESSAGES -> prefs[Keys.CATEGORY_CHAT_MESSAGES] = enabled
            com.islandos.app.model.SmartCategory.UPI_BANK -> prefs[Keys.CATEGORY_UPI_BANK] = enabled
            com.islandos.app.model.SmartCategory.OTPS -> prefs[Keys.CATEGORY_OTPS] = enabled
            com.islandos.app.model.SmartCategory.DELIVERY_RIDES -> prefs[Keys.CATEGORY_DELIVERY_RIDES] = enabled
            com.islandos.app.model.SmartCategory.DOWNLOADS -> prefs[Keys.CATEGORY_DOWNLOADS] = enabled
            com.islandos.app.model.SmartCategory.SYSTEM_EVENTS -> prefs[Keys.CATEGORY_SYSTEM_EVENTS] = enabled
        }
    }

    suspend fun incrementBlockedToday() = edit { prefs ->
        val today = todayStamp()
        val existingDate = prefs[Keys.BLOCKED_TODAY_DATE] ?: ""
        val current = if (existingDate == today) (prefs[Keys.BLOCKED_TODAY_COUNT] ?: 0) else 0
        prefs[Keys.BLOCKED_TODAY_DATE] = today
        prefs[Keys.BLOCKED_TODAY_COUNT] = current + 1
    }

    suspend fun resetBlockedToday() = edit { prefs ->
        prefs[Keys.BLOCKED_TODAY_DATE] = todayStamp()
        prefs[Keys.BLOCKED_TODAY_COUNT] = 0
    }

    // --- Ripple & Visual Effects ---
    suspend fun setRippleEnabled(enabled: Boolean) = edit { it[Keys.RIPPLE_ENABLED] = enabled }
    suspend fun setRippleStyle(style: RippleStyle) = edit { it[Keys.RIPPLE_STYLE] = style.name }
    suspend fun setBurnInProtectionEnabled(enabled: Boolean) = edit { it[Keys.BURN_IN_PROTECTION] = enabled }
    suspend fun setAutoDimEnabled(enabled: Boolean) = edit { it[Keys.AUTO_DIM] = enabled }
    suspend fun setFrostedBlurEnabled(enabled: Boolean) = edit { it[Keys.FROSTED_BLUR] = enabled }

    // --- Pro Extras & Out-of-Notch / Auto-Hide Rules ---
    suspend fun setFullscreenAutoHide(enabled: Boolean) = edit { it[Keys.FULLSCREEN_AUTO_HIDE] = enabled }
    suspend fun setAutoHideCameraApp(enabled: Boolean) = edit { it[Keys.AUTO_HIDE_CAMERA] = enabled }
    suspend fun setAutoHideLockscreen(enabled: Boolean) = edit { it[Keys.AUTO_HIDE_LOCKSCREEN] = enabled }
    suspend fun setAutoHideAod(enabled: Boolean) = edit { it[Keys.AUTO_HIDE_AOD] = enabled }
    suspend fun setIdleSingleTap(shortcut: IdleCutoutShortcut) = edit { it[Keys.IDLE_SINGLE_TAP] = shortcut.name }
    suspend fun setIdleDoubleTap(shortcut: IdleCutoutShortcut) = edit { it[Keys.IDLE_DOUBLE_TAP] = shortcut.name }
    suspend fun setIdleLongPress(shortcut: IdleCutoutShortcut) = edit { it[Keys.IDLE_LONG_PRESS] = shortcut.name }
    suspend fun setPaletteTintEnabled(enabled: Boolean) = edit { it[Keys.PALETTE_TINT] = enabled }
    suspend fun setPillSwipeEnabled(enabled: Boolean) = edit { it[Keys.PILL_SWIPE] = enabled }
    suspend fun setTelemetryChargingEnabled(enabled: Boolean) = edit { it[Keys.TELEMETRY_CHARGING] = enabled }
    suspend fun setTelemetrySpeedEnabled(enabled: Boolean) = edit { it[Keys.TELEMETRY_SPEED] = enabled }
    suspend fun setTelemetryHotspotEnabled(enabled: Boolean) = edit { it[Keys.TELEMETRY_HOTSPOT] = enabled }
    suspend fun setTelemetryPrivacyEnabled(enabled: Boolean) = edit { it[Keys.TELEMETRY_PRIVACY] = enabled }
    suspend fun setClipboardPillEnabled(enabled: Boolean) = edit { it[Keys.CLIPBOARD_PILL] = enabled }
    suspend fun setEdgeProgressBarEnabled(enabled: Boolean) = edit { it[Keys.EDGE_PROGRESS_BAR] = enabled }
    suspend fun setEdgeLightingEnabled(enabled: Boolean) = edit { it[Keys.EDGE_LIGHTING] = enabled }
    suspend fun setDetachableChipEnabled(enabled: Boolean) = edit { it[Keys.DETACHABLE_CHIP] = enabled }
    suspend fun setStatusMicroTelemetryEnabled(enabled: Boolean) = edit { it[Keys.STATUS_MICRO_TELEMETRY] = enabled }

    // --- MindSpace Bridge ---
    suspend fun setMindSpaceEnabled(enabled: Boolean) = edit { it[Keys.MINDSPACE_ENABLED] = enabled }
    suspend fun setMindSpaceDefaultFolder(folder: String) = edit { it[Keys.MINDSPACE_DEFAULT_FOLDER] = folder }

    suspend fun resetCalibration() = edit { prefs ->
        val d = CalibrationSettings.DEFAULT
        prefs[Keys.OFFSET_X] = d.offsetX
        prefs[Keys.OFFSET_Y] = d.offsetY
        prefs[Keys.PILL_WIDTH_DP] = d.pillWidthDp
        prefs[Keys.PILL_HEIGHT_DP] = d.pillHeightDp
        prefs[Keys.SHOW_IDLE_CUTOUT] = d.showIdleCutout
    }

    suspend fun resetExpandBarStyle() = edit { prefs ->
        val d = CalibrationSettings.DEFAULT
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

    /**
     * Serializes all calibration, event, intelligence, visual, and bridge preferences to JSON.
     */
    suspend fun exportToJson(): String {
        val s = settings.first()
        return JSONObject().apply {
            put("version", 3)
            put("offsetX", s.offsetX)
            put("offsetY", s.offsetY)
            put("pillWidthDp", s.pillWidthDp)
            put("pillHeightDp", s.pillHeightDp)
            put("showIdleCutout", s.showIdleCutout)
            put("eventBattery", s.eventBattery)
            put("eventAudioDevices", s.eventAudioDevices)
            put("eventRingerMode", s.eventRingerMode)
            put("eventFlashlight", s.eventFlashlight)
            put("eventConnectivity", s.eventConnectivity)
            put("eventVolume", s.eventVolume)
            put("eventOtp", s.eventOtp)
            put("eventNavigation", s.eventNavigation)
            put("expandedWidthDp", s.expandedWidthDp)
            put("expandedCornerRadiusDp", s.expandedCornerRadiusDp)
            put("expandedHeightOffsetDp", s.expandedHeightOffsetDp)
            put("expandedBgOpacityPercent", s.expandedBgOpacityPercent)
            put("borderOpacityPercent", s.borderOpacityPercent)
            put("expandAccentMode", s.expandAccentMode.name)
            put("notificationAutoDismissSeconds", s.notificationAutoDismissSeconds)
            put("autoExpandNotifications", s.autoExpandNotifications)
            put("pillTapAction", s.pillTapAction.name)
            put("swipeUpToCollapse", s.swipeUpToCollapse)
            put("showSecondaryChip", s.showSecondaryChip)
            put("noiseShieldEnabled", s.noiseShieldEnabled)
            put("upiFlashEnabled", s.upiFlashEnabled)
            put("smartActionsEnabled", s.smartActionsEnabled)
            put("messageGroupingEnabled", s.messageGroupingEnabled)
            put("thermalAlertEnabled", s.thermalAlertEnabled)
            put("commuteLockEnabled", s.commuteLockEnabled)
            put("sleepModeEnabled", s.sleepModeEnabled)
            put("sleepStartHour", s.sleepStartHour)
            put("sleepStartMinute", s.sleepStartMinute)
            put("sleepEndHour", s.sleepEndHour)
            put("sleepEndMinute", s.sleepEndMinute)
            put("appFilterMode", s.appFilterMode.name)
            put("filteredPackages", JSONArray(s.filteredPackages.toList()))
            put("pinnedPriorityPackages", JSONArray(s.pinnedPriorityPackages.toList()))
            put("blockedKeywords", JSONArray(s.blockedKeywords.toList()))
            put("allowedKeywords", JSONArray(s.allowedKeywords.toList()))
            put("categoryCalls", s.categoryCalls)
            put("categoryMedia", s.categoryMedia)
            put("categoryTimersAlarms", s.categoryTimersAlarms)
            put("categoryChatMessages", s.categoryChatMessages)
            put("categoryUpiBank", s.categoryUpiBank)
            put("categoryOtps", s.categoryOtps)
            put("categoryDeliveryRides", s.categoryDeliveryRides)
            put("categoryDownloads", s.categoryDownloads)
            put("categorySystemEvents", s.categorySystemEvents)
            put("rippleEnabled", s.rippleEnabled)
            put("rippleStyle", s.rippleStyle.name)
            put("burnInProtectionEnabled", s.burnInProtectionEnabled)
            put("autoDimEnabled", s.autoDimEnabled)
            put("frostedBlurEnabled", s.frostedBlurEnabled)
            put("fullscreenAutoHide", s.fullscreenAutoHide)
            put("autoHideCameraApp", s.autoHideCameraApp)
            put("autoHideLockscreen", s.autoHideLockscreen)
            put("autoHideAod", s.autoHideAod)
            put("idleSingleTap", s.idleSingleTap.name)
            put("idleDoubleTap", s.idleDoubleTap.name)
            put("idleLongPress", s.idleLongPress.name)
            put("paletteTintEnabled", s.paletteTintEnabled)
            put("pillSwipeEnabled", s.pillSwipeEnabled)
            put("telemetryChargingEnabled", s.telemetryChargingEnabled)
            put("telemetrySpeedEnabled", s.telemetrySpeedEnabled)
            put("telemetryHotspotEnabled", s.telemetryHotspotEnabled)
            put("telemetryPrivacyEnabled", s.telemetryPrivacyEnabled)
            put("clipboardPillEnabled", s.clipboardPillEnabled)
            put("edgeProgressBarEnabled", s.edgeProgressBarEnabled)
            put("edgeLightingEnabled", s.edgeLightingEnabled)
            put("detachableChipEnabled", s.detachableChipEnabled)
            put("statusMicroTelemetryEnabled", s.statusMicroTelemetryEnabled)
            put("mindSpaceEnabled", s.mindSpaceEnabled)
            put("mindSpaceDefaultFolder", s.mindSpaceDefaultFolder)
        }.toString(2)
    }

    /**
     * Imports preferences from a previously exported JSON backup.
     * Returns `true` on success, `false` if JSON is malformed.
     */
    suspend fun importFromJson(rawJson: String): Boolean = runCatching {
        val obj = JSONObject(rawJson)
        fun readStringSet(key: String): Set<String> = buildSet {
            val arr = obj.optJSONArray(key)
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i)
                    if (value.isNotBlank()) add(value)
                }
            }
        }
        val pkgs = readStringSet("filteredPackages")
        val pinnedPkgs = readStringSet("pinnedPriorityPackages")
        val blockedKw = readStringSet("blockedKeywords")
        val allowedKw = readStringSet("allowedKeywords")
        val d = CalibrationSettings.DEFAULT
        edit { p ->
            p[Keys.OFFSET_X] = obj.optInt("offsetX", d.offsetX).coerceIn(-120, 120)
            p[Keys.OFFSET_Y] = obj.optInt("offsetY", d.offsetY).coerceIn(0, 80)
            p[Keys.PILL_WIDTH_DP] = obj.optInt("pillWidthDp", d.pillWidthDp).coerceIn(64, 220)
            p[Keys.PILL_HEIGHT_DP] = obj.optInt("pillHeightDp", d.pillHeightDp).coerceIn(24, 52)
            p[Keys.SHOW_IDLE_CUTOUT] = obj.optBoolean("showIdleCutout", d.showIdleCutout)
            p[Keys.EVENT_BATTERY] = obj.optBoolean("eventBattery", d.eventBattery)
            p[Keys.EVENT_AUDIO_DEVICES] = obj.optBoolean("eventAudioDevices", d.eventAudioDevices)
            p[Keys.EVENT_RINGER_MODE] = obj.optBoolean("eventRingerMode", d.eventRingerMode)
            p[Keys.EVENT_FLASHLIGHT] = obj.optBoolean("eventFlashlight", d.eventFlashlight)
            p[Keys.EVENT_CONNECTIVITY] = obj.optBoolean("eventConnectivity", d.eventConnectivity)
            p[Keys.EVENT_VOLUME] = obj.optBoolean("eventVolume", d.eventVolume)
            p[Keys.EVENT_OTP] = obj.optBoolean("eventOtp", d.eventOtp)
            p[Keys.EVENT_NAVIGATION] = obj.optBoolean("eventNavigation", d.eventNavigation)
            p[Keys.EXPANDED_WIDTH_DP] = obj.optInt("expandedWidthDp", d.expandedWidthDp).coerceIn(280, 390)
            p[Keys.EXPANDED_CORNER_RADIUS_DP] = obj.optInt("expandedCornerRadiusDp", d.expandedCornerRadiusDp).coerceIn(16, 36)
            p[Keys.EXPANDED_HEIGHT_OFFSET_DP] = obj.optInt("expandedHeightOffsetDp", d.expandedHeightOffsetDp).coerceIn(-16, 36)
            p[Keys.EXPANDED_BG_OPACITY] = obj.optInt("expandedBgOpacityPercent", d.expandedBgOpacityPercent).coerceIn(75, 100)
            p[Keys.BORDER_OPACITY] = obj.optInt("borderOpacityPercent", d.borderOpacityPercent).coerceIn(0, 40)
            p[Keys.EXPAND_ACCENT_MODE] = enumByName(obj.optString("expandAccentMode"), d.expandAccentMode).name
            p[Keys.NOTIF_AUTO_DISMISS_SEC] = obj.optInt("notificationAutoDismissSeconds", d.notificationAutoDismissSeconds).coerceIn(3, 15)
            p[Keys.AUTO_EXPAND_NOTIFS] = obj.optBoolean("autoExpandNotifications", d.autoExpandNotifications)
            p[Keys.PILL_TAP_ACTION] = enumByName(obj.optString("pillTapAction"), d.pillTapAction).name
            p[Keys.SWIPE_UP_COLLAPSE] = obj.optBoolean("swipeUpToCollapse", d.swipeUpToCollapse)
            p[Keys.SHOW_SECONDARY_CHIP] = obj.optBoolean("showSecondaryChip", d.showSecondaryChip)
            p[Keys.NOISE_SHIELD] = obj.optBoolean("noiseShieldEnabled", d.noiseShieldEnabled)
            p[Keys.UPI_FLASH] = obj.optBoolean("upiFlashEnabled", d.upiFlashEnabled)
            p[Keys.SMART_ACTIONS] = obj.optBoolean("smartActionsEnabled", d.smartActionsEnabled)
            p[Keys.MESSAGE_GROUPING] = obj.optBoolean("messageGroupingEnabled", d.messageGroupingEnabled)
            p[Keys.THERMAL_ALERT] = obj.optBoolean("thermalAlertEnabled", d.thermalAlertEnabled)
            p[Keys.COMMUTE_LOCK] = obj.optBoolean("commuteLockEnabled", d.commuteLockEnabled)
            p[Keys.SLEEP_MODE] = obj.optBoolean("sleepModeEnabled", d.sleepModeEnabled)
            p[Keys.SLEEP_START_HOUR] = obj.optInt("sleepStartHour", d.sleepStartHour).coerceIn(0, 23)
            p[Keys.SLEEP_START_MINUTE] = obj.optInt("sleepStartMinute", d.sleepStartMinute).coerceIn(0, 59)
            p[Keys.SLEEP_END_HOUR] = obj.optInt("sleepEndHour", d.sleepEndHour).coerceIn(0, 23)
            p[Keys.SLEEP_END_MINUTE] = obj.optInt("sleepEndMinute", d.sleepEndMinute).coerceIn(0, 59)
            p[Keys.APP_FILTER_MODE] = enumByName(obj.optString("appFilterMode"), d.appFilterMode).name
            p[Keys.FILTERED_PACKAGES] = pkgs
            p[Keys.PINNED_PRIORITY_PACKAGES] = pinnedPkgs
            p[Keys.BLOCKED_KEYWORDS] = blockedKw
            p[Keys.ALLOWED_KEYWORDS] = allowedKw
            p[Keys.CATEGORY_CALLS] = obj.optBoolean("categoryCalls", d.categoryCalls)
            p[Keys.CATEGORY_MEDIA] = obj.optBoolean("categoryMedia", d.categoryMedia)
            p[Keys.CATEGORY_TIMERS_ALARMS] = obj.optBoolean("categoryTimersAlarms", d.categoryTimersAlarms)
            p[Keys.CATEGORY_CHAT_MESSAGES] = obj.optBoolean("categoryChatMessages", d.categoryChatMessages)
            p[Keys.CATEGORY_UPI_BANK] = obj.optBoolean("categoryUpiBank", d.categoryUpiBank)
            p[Keys.CATEGORY_OTPS] = obj.optBoolean("categoryOtps", d.categoryOtps)
            p[Keys.CATEGORY_DELIVERY_RIDES] = obj.optBoolean("categoryDeliveryRides", d.categoryDeliveryRides)
            p[Keys.CATEGORY_DOWNLOADS] = obj.optBoolean("categoryDownloads", d.categoryDownloads)
            p[Keys.CATEGORY_SYSTEM_EVENTS] = obj.optBoolean("categorySystemEvents", d.categorySystemEvents)
            p[Keys.RIPPLE_ENABLED] = obj.optBoolean("rippleEnabled", d.rippleEnabled)
            p[Keys.RIPPLE_STYLE] = enumByName(obj.optString("rippleStyle"), d.rippleStyle).name
            p[Keys.BURN_IN_PROTECTION] = obj.optBoolean("burnInProtectionEnabled", d.burnInProtectionEnabled)
            p[Keys.AUTO_DIM] = obj.optBoolean("autoDimEnabled", d.autoDimEnabled)
            p[Keys.FROSTED_BLUR] = obj.optBoolean("frostedBlurEnabled", d.frostedBlurEnabled)
            p[Keys.FULLSCREEN_AUTO_HIDE] = obj.optBoolean("fullscreenAutoHide", d.fullscreenAutoHide)
            p[Keys.AUTO_HIDE_CAMERA] = obj.optBoolean("autoHideCameraApp", d.autoHideCameraApp)
            p[Keys.AUTO_HIDE_LOCKSCREEN] = obj.optBoolean("autoHideLockscreen", d.autoHideLockscreen)
            p[Keys.AUTO_HIDE_AOD] = obj.optBoolean("autoHideAod", d.autoHideAod)
            p[Keys.IDLE_SINGLE_TAP] = enumByName(obj.optString("idleSingleTap"), d.idleSingleTap).name
            p[Keys.IDLE_DOUBLE_TAP] = enumByName(obj.optString("idleDoubleTap"), d.idleDoubleTap).name
            p[Keys.IDLE_LONG_PRESS] = enumByName(obj.optString("idleLongPress"), d.idleLongPress).name
            p[Keys.PALETTE_TINT] = obj.optBoolean("paletteTintEnabled", d.paletteTintEnabled)
            p[Keys.PILL_SWIPE] = obj.optBoolean("pillSwipeEnabled", d.pillSwipeEnabled)
            p[Keys.TELEMETRY_CHARGING] = obj.optBoolean("telemetryChargingEnabled", d.telemetryChargingEnabled)
            p[Keys.TELEMETRY_SPEED] = obj.optBoolean("telemetrySpeedEnabled", d.telemetrySpeedEnabled)
            p[Keys.TELEMETRY_HOTSPOT] = obj.optBoolean("telemetryHotspotEnabled", d.telemetryHotspotEnabled)
            p[Keys.TELEMETRY_PRIVACY] = obj.optBoolean("telemetryPrivacyEnabled", d.telemetryPrivacyEnabled)
            p[Keys.CLIPBOARD_PILL] = obj.optBoolean("clipboardPillEnabled", d.clipboardPillEnabled)
            p[Keys.EDGE_PROGRESS_BAR] = obj.optBoolean("edgeProgressBarEnabled", d.edgeProgressBarEnabled)
            p[Keys.EDGE_LIGHTING] = obj.optBoolean("edgeLightingEnabled", d.edgeLightingEnabled)
            p[Keys.DETACHABLE_CHIP] = obj.optBoolean("detachableChipEnabled", d.detachableChipEnabled)
            p[Keys.STATUS_MICRO_TELEMETRY] = obj.optBoolean("statusMicroTelemetryEnabled", d.statusMicroTelemetryEnabled)
            p[Keys.MINDSPACE_ENABLED] = obj.optBoolean("mindSpaceEnabled", d.mindSpaceEnabled)
            p[Keys.MINDSPACE_DEFAULT_FOLDER] = obj.optString("mindSpaceDefaultFolder", d.mindSpaceDefaultFolder)
        }
        true
    }.getOrDefault(false)

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.calibrationDataStore.edit(block)
    }

    private inline fun <reified T : Enum<T>> enumByName(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }

    private fun todayStamp(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}
