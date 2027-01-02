package com.islandos.app.intelligence

import com.islandos.app.data.IslandStateRepository
import com.islandos.app.model.ActivityType
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.IslandActivity

/**
 * Context-aware intelligence helpers:
 * - Thermal overheating warning (`>= 42.0°C` with 10-minute cooldown throttle).
 * - Commute / Ride Lock priority mode.
 * - Sleep / Night quiet window detection (handles overnight wrap like `23 -> 7`).
 */
object ContextMonitor {

    const val THERMAL_THRESHOLD_C = 42.0f
    private const val THERMAL_COOLDOWN_MS = 10 * 60 * 1_000L

    @Volatile
    private var lastThermalAlertMs: Long = 0L

    fun checkThermal(tempCelsius: Float, settings: CalibrationSettings) {
        if (!settings.thermalAlertEnabled) return
        if (tempCelsius < THERMAL_THRESHOLD_C) return
        val now = System.currentTimeMillis()
        if ((now - lastThermalAlertMs) < THERMAL_COOLDOWN_MS) return
        lastThermalAlertMs = now

        val formatted = "%.1f°C".format(tempCelsius)
        IslandStateRepository.pushActivity(
            IslandActivity(
                id = "sys:thermal",
                type = ActivityType.THERMAL,
                title = formatted,
                subtitle = "Device warming up · Pause heavy tasks",
                statusTag = "hot",
                autoDismissMs = 7_000L,
            ),
            autoExpand = !isNightWindowActive(settings),
        )
    }

    fun isNightWindowActive(settings: CalibrationSettings): Boolean =
        FilterManager.isInQuietHours(settings)
}
