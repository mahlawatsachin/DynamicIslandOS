package com.islandos.app.extras

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.intelligence.SmartActionExtractor
import com.islandos.app.model.ActivityType
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.RippleKind
import com.islandos.app.model.TelemetrySnapshot
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import kotlin.math.abs

/**
 * Lightweight, zero-blocking telemetry collector powering:
 * - Charging wattage (`mA` / `W`) & battery temperature (`°C`)
 * - Live internet speed (`KB/s` / `MB/s`) via [TrafficStats]
 * - Best-effort hotspot client count
 * - Privacy indicator dot (Mic / Camera active)
 * - Clipboard quick-copy / Open Link / Save-to-MindSpace pill
 */
class TelemetryMonitor(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    @Volatile
    private var settings: CalibrationSettings = CalibrationSettings.DEFAULT
    private var started = false

    private var lastRxBytes: Long = TrafficStats.UNSUPPORTED.toLong()
    private var lastTxBytes: Long = TrafficStats.UNSUPPORTED.toLong()
    private var lastTickMs: Long = 0L

    private var isMicActive = false
    private var activeCameraIds = HashSet<String>()
    private var lastClipText: String = ""

    private val recordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
            isMicActive = !configs.isNullOrEmpty()
            publishPrivacyState()
        }
    }

    private val cameraCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraUnavailable(cameraId: String) {
            activeCameraIds.add(cameraId)
            publishPrivacyState()
        }

        override fun onCameraAvailable(cameraId: String) {
            activeCameraIds.remove(cameraId)
            publishPrivacyState()
        }
    }

    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (!settings.clipboardPillEnabled) return@OnPrimaryClipChangedListener
        runCatching {
            val clip = clipboardManager?.primaryClip ?: return@OnPrimaryClipChangedListener
            if (clip.itemCount == 0) return@OnPrimaryClipChangedListener
            val text = clip.getItemAt(0).coerceToText(context)?.toString()?.trim().orEmpty()
            if (text.isBlank() || text == lastClipText) return@OnPrimaryClipChangedListener
            lastClipText = text

            val url = SmartActionExtractor.extractFirstUrl(text)
            val isPrompt = SmartActionExtractor.isPromptOrRepo(text)
            val title = when {
                url != null -> "Link Copied"
                isPrompt -> "Prompt / Repo Copied"
                else -> "Copied to Clipboard"
            }
            IslandStateRepository.triggerRipple(RippleKind.ACTION)
            IslandStateRepository.pushActivity(
                IslandActivity(
                    id = ID_CLIPBOARD,
                    type = ActivityType.CLIPBOARD,
                    title = title,
                    subtitle = text.take(80),
                    clipboardText = text,
                    url = url,
                    autoDismissMs = 3_500L,
                )
            )
        }
    }

    private val telemetryTicker = object : Runnable {
        override fun run() {
            if (!started) return
            sampleTelemetry()
            mainHandler.postDelayed(this, 1_500L)
        }
    }

    fun start(initialSettings: CalibrationSettings) {
        if (started) return
        started = true
        settings = initialSettings

        lastRxBytes = TrafficStats.getTotalRxBytes()
        lastTxBytes = TrafficStats.getTotalTxBytes()
        lastTickMs = System.currentTimeMillis()

        runCatching { audioManager?.registerAudioRecordingCallback(recordingCallback, mainHandler) }
        runCatching { cameraManager?.registerAvailabilityCallback(cameraCallback, mainHandler) }
        runCatching { clipboardManager?.addPrimaryClipChangedListener(clipboardListener) }

        mainHandler.postDelayed(telemetryTicker, 1_500L)
    }

    fun updateSettings(newSettings: CalibrationSettings) {
        settings = newSettings
        if (!newSettings.telemetryPrivacyEnabled) {
            IslandStateRepository.removeActivity(ID_PRIVACY)
        }
        if (!newSettings.telemetrySpeedEnabled) {
            IslandStateRepository.removeActivity(ID_SPEED)
        }
        if (!newSettings.clipboardPillEnabled) {
            IslandStateRepository.removeActivity(ID_CLIPBOARD)
        }
    }

    fun stop() {
        if (!started) return
        started = false
        mainHandler.removeCallbacks(telemetryTicker)
        runCatching { audioManager?.unregisterAudioRecordingCallback(recordingCallback) }
        runCatching { cameraManager?.unregisterAvailabilityCallback(cameraCallback) }
        runCatching { clipboardManager?.removePrimaryClipChangedListener(clipboardListener) }
    }

    private fun sampleTelemetry() {
        val now = System.currentTimeMillis()
        val elapsedSec = ((now - lastTickMs).coerceAtLeast(100L)) / 1000f
        lastTickMs = now

        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val dlBps = if (rx >= 0L && lastRxBytes >= 0L && rx >= lastRxBytes) {
            ((rx - lastRxBytes) / elapsedSec).toLong()
        } else 0L
        val ulBps = if (tx >= 0L && lastTxBytes >= 0L && tx >= lastTxBytes) {
            ((tx - lastTxBytes) / elapsedSec).toLong()
        } else 0L
        lastRxBytes = rx
        lastTxBytes = tx

        val battIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val plugged = battIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val tempC = (battIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        val voltageMv = battIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val currentUa = runCatching {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
        }.getOrDefault(0)
        val currentMa = abs(currentUa / 1000)
        val watts = if (plugged != 0 && voltageMv > 0 && currentMa > 0) {
            ((voltageMv / 1000f) * (currentMa / 1000f))
        } else 0f

        val hotspotCount = if (settings.telemetryHotspotEnabled) readHotspotClientCount() else 0

        IslandStateRepository.updateTelemetry(
            TelemetrySnapshot(
                downloadBytesPerSec = dlBps,
                uploadBytesPerSec = ulBps,
                batteryWatts = watts,
                batteryCurrentMa = currentMa,
                batteryTempCelsius = tempC,
                isCharging = plugged != 0,
                hotspotClients = hotspotCount,
                isMicActive = isMicActive,
                isCameraActive = activeCameraIds.isNotEmpty(),
            )
        )

        // Surface live internet speed pill only during meaningful downloads/streaming (>= 250 KB/s)
        if (settings.telemetrySpeedEnabled && dlBps >= 256 * 1024L) {
            val formatted = formatSpeed(dlBps)
            IslandStateRepository.pushActivity(
                IslandActivity(
                    id = ID_SPEED,
                    type = ActivityType.SPEED,
                    title = formatted,
                    subtitle = "Live download speed",
                    telemetryText = "↓ $formatted · ↑ ${formatSpeed(ulBps)}",
                    autoDismissMs = 3_500L,
                )
            )
        }
    }

    private fun publishPrivacyState() {
        val current = IslandStateRepository.telemetry.value
        val cameraOn = activeCameraIds.isNotEmpty()
        IslandStateRepository.updateTelemetry(
            current.copy(isMicActive = isMicActive, isCameraActive = cameraOn)
        )
        if (!settings.telemetryPrivacyEnabled) return

        when {
            isMicActive && cameraOn -> pushPrivacy("Mic & Camera", "both")
            isMicActive -> pushPrivacy("Mic active", "mic")
            cameraOn -> pushPrivacy("Camera active", "camera")
            else -> IslandStateRepository.removeActivity(ID_PRIVACY)
        }
    }

    private fun pushPrivacy(label: String, tag: String) {
        IslandStateRepository.pushActivity(
            IslandActivity(
                id = ID_PRIVACY,
                type = ActivityType.PRIVACY,
                title = label,
                subtitle = "Privacy indicator",
                statusTag = tag,
            )
        )
    }

    /**
     * Best-effort ARP table client count for hotspot telemetry (gracefully returns 0 on SELinux-restricted ROMs).
     */
    private fun readHotspotClientCount(): Int = runCatching {
        val arpFile = File("/proc/net/arp")
        if (!arpFile.canRead()) return@runCatching 0
        var count = 0
        BufferedReader(FileReader(arpFile)).useLines { lines ->
            lines.drop(1).forEach { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size >= 4 && parts[2] != "0x0" && parts[3] != "00:00:00:00:00:00") {
                    count += 1
                }
            }
        }
        count
    }.getOrDefault(0)

    companion object {
        const val ID_SPEED = "sys:speed"
        const val ID_PRIVACY = "sys:privacy"
        const val ID_CLIPBOARD = "sys:clipboard"

        fun formatSpeed(bytesPerSec: Long): String {
            val kb = bytesPerSec / 1024f
            return if (kb >= 1024f) {
                "%.1f MB/s".format(kb / 1024f)
            } else {
                "%.0f KB/s".format(kb.coerceAtLeast(0f))
            }
        }
    }
}
