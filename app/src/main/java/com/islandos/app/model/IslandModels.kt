package com.islandos.app.model

import android.graphics.Bitmap

/**
 * Supported live activity & system event categories rendered by DynamicIslandOS.
 * Priority ordering is defined in [com.islandos.app.data.IslandStateRepository].
 */
enum class ActivityType {
    CALL,
    TIMER,
    RECORDING,
    OTP,
    UPI,
    MEETING,
    THERMAL,
    BATTERY,
    AUDIO_DEVICE,
    RINGER,
    VOLUME,
    FLASHLIGHT,
    CONNECTIVITY,
    NAVIGATION,
    SPEED,
    CLIPBOARD,
    MINDSPACE,
    PRIVACY,
    MEDIA,
    DELIVERY,
    ALERT,
}

/**
 * Accent color strategy for the Dynamic Island UI and expanded bar.
 */
enum class ExpandAccentMode(val label: String) {
    DYNAMIC("Dynamic"),
    LAGOON("Lagoon"),
    MONOCHROME("Mono"),
}

/**
 * Primary tap behavior when touching the Compact or Split pill.
 */
enum class PillTapAction(val label: String) {
    TOGGLE_EXPAND("Expand"),
    OPEN_APP("Open App"),
}

/**
 * Visual style for radial ripple animations rendered on `IslandRippleEffect`.
 */
enum class RippleStyle(val label: String) {
    WAVE("Wave"),
    PULSE("Pulse"),
    MINIMAL("Minimal"),
}

/**
 * Per-app notification filtering mode managed by `NoiseShield`.
 */
enum class FilterMode(val label: String) {
    OFF("Off"),
    WHITELIST("Allowlist"),
    BLACKLIST("Blocklist"),
}

/**
 * Shortcut assigned to idle camera cutout gestures.
 */
enum class IdleCutoutShortcut(val label: String) {
    NONE("None"),
    OPEN_APP("Open App"),
    TOGGLE_TORCH("Torch"),
    QUICK_DROP("Brain Drop"),
    TOGGLE_MUTE("Silent/Ring"),
}

/**
 * Semantic ripple animation kind triggered on the Dynamic Island surface.
 */
enum class RippleKind {
    NONE,
    CHARGING,
    UPI_CREDIT,
    UPI_DEBIT,
    ACTION,
    MINDSPACE_SAVED,
}

/**
 * Immutable event trigger pushed to the ripple overlay canvas.
 */
data class RippleTrigger(
    val id: Long = 0L,
    val kind: RippleKind = RippleKind.NONE,
)

/**
 * Live device telemetry snapshot surfaced by Out-of-Notch micro-telemetry
 * and charging/speed pills.
 */
data class TelemetrySnapshot(
    val downloadBytesPerSec: Long = 0L,
    val uploadBytesPerSec: Long = 0L,
    val batteryWatts: Float = 0f,
    val batteryCurrentMa: Int = 0,
    val batteryTempCelsius: Float = 0f,
    val isCharging: Boolean = false,
    val hotspotClients: Int = 0,
    val isMicActive: Boolean = false,
    val isCameraActive: Boolean = false,
    val bluetoothBatteryPercent: Int? = null,
)

/**
 * Immutable snapshot describing a single live activity or transient Android event
 * inside the Dynamic Island.
 */
data class IslandActivity(
    val id: String,
    val type: ActivityType,
    val title: String,
    val subtitle: String = "",
    val progress: Float? = null,
    val chronometerEndTime: Long? = null,
    val isPlaying: Boolean = false,
    val packageName: String = "",
    val isCountDown: Boolean = true,
    val isIncomingCall: Boolean = false,
    val startedAtMs: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val artwork: Bitmap? = null,
    val notificationKey: String? = null,
    val answerLabel: String = "Answer",
    val declineLabel: String = "Decline",
    val otpCode: String? = null,
    val autoDismissMs: Long? = null,
    /**
     * Semantic status tag used by system event and navigation cards (e.g., `"charging"`,
     * `"low"`, `"full"`, `"silent"`, `"vibrate"`, `"ring"`, `"airplane_on"`, `"offline"`,
     * `"online"`, `"turn_left"`, `"turn_right"`, `"uturn"`, `"roundabout"`, `"straight"`,
     * `"arrive"`, `"merge"`, `"exit"`, `"credit"`, `"debit"`, `"mic"`, `"camera"`, `"both"`).
     */
    val statusTag: String? = null,
    /** Optional short ETA/distance pill text shown in Compact navigation view (e.g. `"250m"` or `"8 min"`). */
    val navDistance: String? = null,
    /** Optional full ETA summary shown inside Expanded navigation card (e.g. `"12 min · 4.2 km"`). */
    val navEta: String? = null,
    // --- Pro / Intelligence / Bridge extensions ---
    val upiAmount: String? = null,
    val meetingUrl: String? = null,
    val trackingId: String? = null,
    val clipboardText: String? = null,
    val quickReplies: List<String> = emptyList(),
    val groupCount: Int = 1,
    val groupKey: String? = null,
    val accentColorArgb: Int? = null,
    val savedFolder: String? = null,
    val telemetryText: String? = null,
    val mindSpaceFolderHint: String? = null,
    val url: String? = null,
) {
    /** Normalized progress clamped to 0..1 when available. */
    val clampedProgress: Float?
        get() = progress?.coerceIn(0f, 1f)
}

/**
 * Four-state presentation machine ported from `polishedsh/islandcn`:
 * - [Idle]: minimal pill/dot resting over the camera cutout.
 * - [Compact]: single active pill with leading + trailing slots.
 * - [Split]: primary pill plus a secondary mini circular bubble.
 * - [Expanded]: full floating card with metadata and interactive actions.
 */
sealed interface IslandState {
    data object Idle : IslandState
    data class Compact(val activity: IslandActivity) : IslandState
    data class Split(
        val primary: IslandActivity,
        val secondary: IslandActivity,
    ) : IslandState

    data class Expanded(
        val activity: IslandActivity,
        val secondary: IslandActivity? = null,
    ) : IslandState
}

/**
 * User-calibrated cutout geometry, Android event toggles, expand-bar styling,
 * Intelligence Engine, Visual Effects, Out-of-Notch utilities, and MindSpace Bridge
 * settings persisted in DataStore Preferences.
 */
data class CalibrationSettings(
    val offsetX: Int = 0,
    val offsetY: Int = 8,
    val pillWidthDp: Int = 124,
    val pillHeightDp: Int = 36,
    val isEnabled: Boolean = false,
    val showIdleCutout: Boolean = true,
    // Android System Events
    val eventBattery: Boolean = true,
    val eventAudioDevices: Boolean = true,
    val eventRingerMode: Boolean = true,
    val eventFlashlight: Boolean = true,
    val eventConnectivity: Boolean = true,
    val eventVolume: Boolean = false,
    val eventOtp: Boolean = true,
    val eventNavigation: Boolean = true,
    // Notification Expand Bar Customization
    val expandedWidthDp: Int = 356,
    val expandedCornerRadiusDp: Int = 28,
    val expandedHeightOffsetDp: Int = 0,
    val expandedBgOpacityPercent: Int = 100,
    val borderOpacityPercent: Int = 12,
    val expandAccentMode: ExpandAccentMode = ExpandAccentMode.DYNAMIC,
    val notificationAutoDismissSeconds: Int = 6,
    val autoExpandNotifications: Boolean = false,
    val pillTapAction: PillTapAction = PillTapAction.TOGGLE_EXPAND,
    val swipeUpToCollapse: Boolean = true,
    val showSecondaryChip: Boolean = true,
    // Intelligence Engine
    val noiseShieldEnabled: Boolean = true,
    val upiFlashEnabled: Boolean = true,
    val smartActionsEnabled: Boolean = true,
    val messageGroupingEnabled: Boolean = true,
    val thermalAlertEnabled: Boolean = true,
    val commuteLockEnabled: Boolean = false,
    val sleepModeEnabled: Boolean = true,
    val sleepStartHour: Int = 23,
    val sleepStartMinute: Int = 0,
    val sleepEndHour: Int = 7,
    val sleepEndMinute: Int = 0,
    val appFilterMode: FilterMode = FilterMode.BLACKLIST,
    val filteredPackages: Set<String> = emptySet(),
    val pinnedPriorityPackages: Set<String> = emptySet(),
    val blockedKeywords: Set<String> = emptySet(),
    val allowedKeywords: Set<String> = emptySet(),
    // Smart Category Toggles
    val categoryCalls: Boolean = true,
    val categoryMedia: Boolean = true,
    val categoryTimersAlarms: Boolean = true,
    val categoryChatMessages: Boolean = true,
    val categoryUpiBank: Boolean = true,
    val categoryOtps: Boolean = true,
    val categoryDeliveryRides: Boolean = true,
    val categoryDownloads: Boolean = true,
    val categorySystemEvents: Boolean = true,
    val blockedTodayCount: Int = 0,
    val blockedTodayDate: String = "",
    // Ripple & Visual Effects
    val rippleEnabled: Boolean = true,
    val rippleStyle: RippleStyle = RippleStyle.WAVE,
    val burnInProtectionEnabled: Boolean = true,
    val autoDimEnabled: Boolean = true,
    val frostedBlurEnabled: Boolean = true,
    // Pro Extras & Out-of-Notch / Auto-Hide Rules
    val fullscreenAutoHide: Boolean = true,
    val autoHideCameraApp: Boolean = false,
    val autoHideLockscreen: Boolean = false,
    val autoHideAod: Boolean = false,
    val idleSingleTap: IdleCutoutShortcut = IdleCutoutShortcut.OPEN_APP,
    val idleDoubleTap: IdleCutoutShortcut = IdleCutoutShortcut.TOGGLE_TORCH,
    val idleLongPress: IdleCutoutShortcut = IdleCutoutShortcut.QUICK_DROP,
    val paletteTintEnabled: Boolean = true,
    val pillSwipeEnabled: Boolean = true,
    val telemetryChargingEnabled: Boolean = true,
    val telemetrySpeedEnabled: Boolean = true,
    val telemetryHotspotEnabled: Boolean = true,
    val telemetryPrivacyEnabled: Boolean = true,
    val clipboardPillEnabled: Boolean = true,
    val edgeProgressBarEnabled: Boolean = true,
    val edgeLightingEnabled: Boolean = true,
    val detachableChipEnabled: Boolean = true,
    val statusMicroTelemetryEnabled: Boolean = false,
    // MindSpace Bridge
    val mindSpaceEnabled: Boolean = true,
    val mindSpaceDefaultFolder: String = "Ideas & Voice",
) {
    companion object {
        val DEFAULT = CalibrationSettings()
    }
}

/**
 * Granular smart notification categories managed on the Filters & Rules screen.
 */
enum class SmartCategory(val label: String, val subtitle: String) {
    CALLS("Calls", "Incoming & ongoing phone or VoIP calls"),
    MEDIA("Media", "Active music, video & podcast sessions"),
    TIMERS_ALARMS("Timers & Alarms", "Countdowns, stopwatches & alarm rings"),
    CHAT_MESSAGES("Chat Messages", "Messaging & social reply alerts"),
    UPI_BANK("UPI & Bank Alerts", "INR credit/debit transaction flashes"),
    OTPS("OTPs", "One-time passwords with Quick Copy"),
    DELIVERY_RIDES("Delivery & Rides", "Food, parcel ETAs & ride tracking"),
    DOWNLOADS("Downloads", "Progress bars for active downloads"),
    SYSTEM_EVENTS("System Events", "Charging, BT, ringer, torch & network"),
}
