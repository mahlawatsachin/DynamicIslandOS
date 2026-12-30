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
    BATTERY,
    AUDIO_DEVICE,
    RINGER,
    VOLUME,
    FLASHLIGHT,
    CONNECTIVITY,
    MEDIA,
    DELIVERY,
    ALERT,
}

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
     * Semantic status tag used by system event cards (e.g., `"charging"`, `"low"`, `"full"`,
     * `"silent"`, `"vibrate"`, `"ring"`, `"airplane_on"`, `"airplane_off"`, `"offline"`,
     * `"online"`, `"connected"`, `"disconnected"`).
     */
    val statusTag: String? = null,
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
 * User-calibrated cutout geometry and Android event toggles persisted in DataStore Preferences.
 */
data class CalibrationSettings(
    val offsetX: Int = 0,
    val offsetY: Int = 8,
    val pillWidthDp: Int = 124,
    val pillHeightDp: Int = 36,
    val isEnabled: Boolean = false,
    val showIdleCutout: Boolean = true,
    val eventBattery: Boolean = true,
    val eventAudioDevices: Boolean = true,
    val eventRingerMode: Boolean = true,
    val eventFlashlight: Boolean = true,
    val eventConnectivity: Boolean = true,
    val eventVolume: Boolean = false,
    val eventOtp: Boolean = true,
) {
    companion object {
        val DEFAULT = CalibrationSettings()
    }
}
