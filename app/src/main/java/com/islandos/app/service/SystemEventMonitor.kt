package com.islandos.app.service

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.intelligence.ContextMonitor
import com.islandos.app.model.ActivityType
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.RippleKind

/**
 * Monitors native Android system events — charging/battery, Bluetooth & wired audio,
 * ringer mode (silent/vibrate/ring), volume, flashlight torch, airplane mode, and
 * network connectivity — and publishes crisp, auto-dismissing pills into [IslandStateRepository].
 */
class SystemEventMonitor(private val context: Context) : IslandActionBridge.FlashlightDelegate {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    @Volatile
    private var settings: CalibrationSettings = CalibrationSettings.DEFAULT
    private var isStarted = false

    // State trackers preventing spam on initial sticky broadcasts or duplicates.
    private var batteryInitialized = false
    private var lastPluggedState = -1
    private var lastLowAlertLevel = 100
    private var notifiedFullThisCharge = false

    private var ringerInitialized = false
    private var lastRingerMode = -1

    private var headsetInitialized = false
    private var lastHeadsetPlugState = -1

    private var lastMusicVolume = -1
    private var activeTorchCameraId: String? = null

    private var networkInitialized = false
    private var isCurrentlyOnline = true

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == Intent.ACTION_BATTERY_CHANGED) {
                handleBatteryChanged(intent)
                return
            }
            if (!settings.categorySystemEvents) return
            when (action) {
                Intent.ACTION_POWER_CONNECTED -> handlePowerChanged(connected = true)
                Intent.ACTION_POWER_DISCONNECTED -> handlePowerChanged(connected = false)
                AudioManager.RINGER_MODE_CHANGED_ACTION -> handleRingerModeChanged(intent)
                AudioManager.ACTION_HEADSET_PLUG -> handleHeadsetPlug(intent)
                BluetoothDevice.ACTION_ACL_CONNECTED -> handleBluetoothDevice(intent, connected = true)
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> handleBluetoothDevice(intent, connected = false)
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> handleAirplaneMode(intent)
                VOLUME_CHANGED_ACTION -> handleVolumeChanged(intent)
            }
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (!settings.categorySystemEvents || !settings.eventFlashlight) return
            if (!isRearFlashCamera(cameraId)) return
            if (enabled) {
                activeTorchCameraId = cameraId
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = ID_FLASHLIGHT,
                        type = ActivityType.FLASHLIGHT,
                        title = "Flashlight On",
                        subtitle = "Tap to turn off",
                        statusTag = "on",
                    )
                )
            } else if (activeTorchCameraId == cameraId || activeTorchCameraId == null) {
                activeTorchCameraId = null
                IslandStateRepository.removeActivity(ID_FLASHLIGHT)
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (activeTorchCameraId == cameraId) {
                activeTorchCameraId = null
                IslandStateRepository.removeActivity(ID_FLASHLIGHT)
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            mainHandler.post {
                if (!settings.eventConnectivity) {
                    isCurrentlyOnline = true
                    networkInitialized = true
                    return@post
                }
                if (networkInitialized && !isCurrentlyOnline) {
                    IslandStateRepository.pushActivity(
                        IslandActivity(
                            id = ID_CONNECTIVITY,
                            type = ActivityType.CONNECTIVITY,
                            title = "Back Online",
                            subtitle = "Internet restored",
                            statusTag = "online",
                            autoDismissMs = 3_000L,
                        )
                    )
                }
                isCurrentlyOnline = true
                networkInitialized = true
            }
        }

        override fun onLost(network: Network) {
            mainHandler.post {
                if (!settings.eventConnectivity) {
                    isCurrentlyOnline = false
                    networkInitialized = true
                    return@post
                }
                if (networkInitialized && isCurrentlyOnline) {
                    IslandStateRepository.pushActivity(
                        IslandActivity(
                            id = ID_CONNECTIVITY,
                            type = ActivityType.CONNECTIVITY,
                            title = "No Internet",
                            subtitle = "Connection lost",
                            statusTag = "offline",
                            autoDismissMs = 3_600L,
                        )
                    )
                }
                isCurrentlyOnline = false
                networkInitialized = true
            }
        }
    }

    fun start(initialSettings: CalibrationSettings) {
        if (isStarted) return
        isStarted = true
        settings = initialSettings
        IslandActionBridge.registerFlashlightDelegate(this)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(AudioManager.ACTION_HEADSET_PLUG)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(VOLUME_CHANGED_ACTION)
        }

        runCatching {
            ContextCompat.registerReceiver(
                context,
                systemReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED,
            )
        }

        runCatching {
            cameraManager?.registerTorchCallback(torchCallback, mainHandler)
        }

        runCatching {
            isCurrentlyOnline = connectivityManager?.activeNetwork != null
            networkInitialized = true
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        }

        lastRingerMode = runCatching { audioManager?.ringerMode ?: -1 }.getOrDefault(-1)
        lastMusicVolume = runCatching {
            audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: -1
        }.getOrDefault(-1)
    }

    fun updateSettings(newSettings: CalibrationSettings) {
        settings = newSettings
        val sysEnabled = newSettings.categorySystemEvents
        if (!sysEnabled || !newSettings.eventFlashlight) {
            IslandStateRepository.removeActivity(ID_FLASHLIGHT)
        }
        if (!sysEnabled || !newSettings.eventBattery) {
            IslandStateRepository.removeActivity(ID_BATTERY)
        }
        if (!sysEnabled || !newSettings.eventAudioDevices) {
            IslandStateRepository.removeActivity(ID_AUDIO_DEVICE)
        }
        if (!sysEnabled || !newSettings.eventRingerMode) {
            IslandStateRepository.removeActivity(ID_RINGER)
        }
        if (!sysEnabled || !newSettings.eventVolume) {
            IslandStateRepository.removeActivity(ID_VOLUME)
        }
        if (!sysEnabled || !newSettings.eventConnectivity) {
            IslandStateRepository.removeActivity(ID_CONNECTIVITY)
        }
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        IslandActionBridge.registerFlashlightDelegate(null)
        runCatching { context.unregisterReceiver(systemReceiver) }
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
        runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        mainHandler.removeCallbacksAndMessages(null)
    }

    override fun turnOffTorch() {
        val camId = activeTorchCameraId ?: findRearFlashCameraId() ?: return
        runCatching {
            cameraManager?.setTorchMode(camId, false)
        }
        activeTorchCameraId = null
    }

    override fun toggleTorch() {
        val camId = activeTorchCameraId ?: findRearFlashCameraId() ?: return
        val nextOn = activeTorchCameraId == null
        runCatching {
            cameraManager?.setTorchMode(camId, nextOn)
        }
        if (!nextOn) {
            activeTorchCameraId = null
        }
    }

    // --- Event Handlers ---

    private fun handleBatteryChanged(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val tempC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
        val isCharging = plugged != 0 || status == BatteryManager.BATTERY_STATUS_CHARGING
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL || (isCharging && pct >= 100)

        if (!batteryInitialized) {
            batteryInitialized = true
            lastPluggedState = plugged
            lastLowAlertLevel = if (pct <= 15) 15 else if (pct <= 20) 20 else 100
            notifiedFullThisCharge = isFull
            return
        }

        // Throttled thermal warning (>= 42.0°C, 10-min cooldown)
        if (tempC > 0f) {
            ContextMonitor.checkThermal(tempC, settings)
        }

        val pluggedChanged = plugged != lastPluggedState
        lastPluggedState = plugged

        if (!settings.categorySystemEvents || !settings.eventBattery) return

        val telemetrySuffix = if (settings.telemetryChargingEnabled) {
            val snap = IslandStateRepository.telemetry.value
            val parts = buildList {
                if (snap.batteryWatts >= 1f) add("%.1fW".format(snap.batteryWatts))
                if (tempC > 0f) add("%.1f°C".format(tempC))
            }
            if (parts.isNotEmpty()) " · ${parts.joinToString(" · ")}" else ""
        } else ""

        when {
            pluggedChanged && plugged != 0 -> {
                notifiedFullThisCharge = false
                lastLowAlertLevel = 100
                val mode = when (plugged) {
                    BatteryManager.BATTERY_PLUGGED_AC -> "Fast / AC charging"
                    BatteryManager.BATTERY_PLUGGED_USB -> "USB charging"
                    BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless charging"
                    else -> "Charging"
                }
                IslandStateRepository.triggerRipple(RippleKind.CHARGING)
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = ID_BATTERY,
                        type = ActivityType.BATTERY,
                        title = "$pct%",
                        subtitle = "$mode$telemetrySuffix",
                        progress = pct / 100f,
                        statusTag = "charging",
                        telemetryText = telemetrySuffix.removePrefix(" · ").ifBlank { null },
                        autoDismissMs = 4_500L,
                    )
                )
            }

            pluggedChanged && plugged == 0 -> {
                notifiedFullThisCharge = false
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = ID_BATTERY,
                        type = ActivityType.BATTERY,
                        title = "$pct%",
                        subtitle = "Unplugged",
                        progress = pct / 100f,
                        statusTag = "unplugged",
                        autoDismissMs = 2_600L,
                    )
                )
            }

            isFull && !notifiedFullThisCharge -> {
                notifiedFullThisCharge = true
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = ID_BATTERY,
                        type = ActivityType.BATTERY,
                        title = "100%",
                        subtitle = "Battery fully charged",
                        progress = 1f,
                        statusTag = "full",
                        autoDismissMs = 5_000L,
                    )
                )
            }

            !isCharging && pct <= 15 && lastLowAlertLevel > 15 -> {
                lastLowAlertLevel = 15
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = ID_BATTERY,
                        type = ActivityType.BATTERY,
                        title = "$pct%",
                        subtitle = "Low battery",
                        progress = pct / 100f,
                        statusTag = "low",
                        autoDismissMs = 5_500L,
                    )
                )
            }

            !isCharging && pct <= 20 && lastLowAlertLevel > 20 -> {
                lastLowAlertLevel = 20
                IslandStateRepository.pushActivity(
                    IslandActivity(
                        id = ID_BATTERY,
                        type = ActivityType.BATTERY,
                        title = "$pct%",
                        subtitle = "Battery low",
                        progress = pct / 100f,
                        statusTag = "low",
                        autoDismissMs = 4_500L,
                    )
                )
            }
        }
    }

    private fun handlePowerChanged(connected: Boolean) {
        if (!settings.eventBattery) return
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return
        val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100) else 0
        val plugged = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        lastPluggedState = if (connected) plugged.coerceAtLeast(BatteryManager.BATTERY_PLUGGED_AC) else 0
        val subtitle = if (connected) {
            when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> "Charging · AC"
                BatteryManager.BATTERY_PLUGGED_USB -> "Charging · USB"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless charging"
                else -> "Charging"
            }
        } else {
            "Unplugged"
        }
        IslandStateRepository.pushActivity(
            IslandActivity(
                id = ID_BATTERY,
                type = ActivityType.BATTERY,
                title = "$pct%",
                subtitle = subtitle,
                progress = pct / 100f,
                statusTag = if (connected) "charging" else "unplugged",
                autoDismissMs = if (connected) 4_500L else 2_600L,
            )
        )
    }

    private fun handleRingerModeChanged(intent: Intent) {
        val mode = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1)
        if (mode < 0) return
        if (!ringerInitialized) {
            ringerInitialized = true
            lastRingerMode = mode
            return
        }
        if (mode == lastRingerMode) return
        lastRingerMode = mode
        if (!settings.eventRingerMode) return

        val (title, subtitle, tag) = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> Triple("Silent", "All sounds muted", "silent")
            AudioManager.RINGER_MODE_VIBRATE -> Triple("Vibrate", "Haptics active", "vibrate")
            else -> Triple("Ring", "Sounds on", "ring")
        }

        IslandStateRepository.pushActivity(
            IslandActivity(
                id = ID_RINGER,
                type = ActivityType.RINGER,
                title = title,
                subtitle = subtitle,
                statusTag = tag,
                autoDismissMs = 2_800L,
            )
        )
    }

    private fun handleHeadsetPlug(intent: Intent) {
        val state = intent.getIntExtra("state", -1)
        if (state < 0) return
        if (!headsetInitialized) {
            headsetInitialized = true
            lastHeadsetPlugState = state
            return
        }
        if (state == lastHeadsetPlugState) return
        lastHeadsetPlugState = state
        if (!settings.eventAudioDevices) return

        val connected = state == 1
        IslandStateRepository.pushActivity(
            IslandActivity(
                id = ID_AUDIO_DEVICE,
                type = ActivityType.AUDIO_DEVICE,
                title = if (connected) "Headphones" else "Unplugged",
                subtitle = if (connected) "Wired audio connected" else "Audio disconnected",
                statusTag = if (connected) "connected" else "disconnected",
                autoDismissMs = 3_500L,
            )
        )
    }

    private fun handleBluetoothDevice(intent: Intent, connected: Boolean) {
        if (!settings.eventAudioDevices) return
        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

        val canReadName = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED

        val deviceName = if (canReadName && device != null) {
            runCatching { device.name?.takeIf { it.isNotBlank() } }.getOrNull()
        } else {
            null
        } ?: "Bluetooth Audio"

        IslandStateRepository.pushActivity(
            IslandActivity(
                id = ID_AUDIO_DEVICE,
                type = ActivityType.AUDIO_DEVICE,
                title = deviceName,
                subtitle = if (connected) "Connected" else "Disconnected",
                statusTag = if (connected) "connected" else "disconnected",
                autoDismissMs = 4_000L,
            )
        )
    }

    private fun handleAirplaneMode(intent: Intent) {
        if (!settings.eventConnectivity) return
        val enabled = intent.getBooleanExtra("state", false)
        IslandStateRepository.pushActivity(
            IslandActivity(
                id = ID_CONNECTIVITY,
                type = ActivityType.CONNECTIVITY,
                title = if (enabled) "Airplane On" else "Airplane Off",
                subtitle = if (enabled) "Radios disabled" else "Reconnecting",
                statusTag = if (enabled) "airplane_on" else "airplane_off",
                autoDismissMs = 3_200L,
            )
        )
    }

    private fun handleVolumeChanged(intent: Intent) {
        if (!settings.eventVolume) return
        val streamType = intent.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, -1)
        if (streamType != AudioManager.STREAM_MUSIC) return
        val manager = audioManager ?: return
        val newVolume = intent.getIntExtra(
            EXTRA_VOLUME_STREAM_VALUE,
            manager.getStreamVolume(AudioManager.STREAM_MUSIC),
        )
        if (newVolume == lastMusicVolume) return
        lastMusicVolume = newVolume
        val maxVolume = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val pct = ((newVolume * 100f) / maxVolume.toFloat()).toInt().coerceIn(0, 100)

        IslandStateRepository.pushActivity(
            IslandActivity(
                id = ID_VOLUME,
                type = ActivityType.VOLUME,
                title = "$pct%",
                subtitle = if (newVolume == 0) "Media muted" else "Media volume",
                progress = pct / 100f,
                statusTag = if (newVolume == 0) "muted" else "volume",
                autoDismissMs = 2_200L,
            )
        )
    }

    private fun isRearFlashCamera(cameraId: String): Boolean = runCatching {
        val chars = cameraManager?.getCameraCharacteristics(cameraId) ?: return@runCatching false
        val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        val facing = chars.get(CameraCharacteristics.LENS_FACING)
        hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
    }.getOrDefault(false)

    private fun findRearFlashCameraId(): String? = runCatching {
        cameraManager?.cameraIdList?.firstOrNull { isRearFlashCamera(it) }
    }.getOrNull()

    companion object {
        private const val VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION"
        private const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
        private const val EXTRA_VOLUME_STREAM_VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE"

        const val ID_BATTERY = "sys:battery"
        const val ID_AUDIO_DEVICE = "sys:audio"
        const val ID_RINGER = "sys:ringer"
        const val ID_VOLUME = "sys:volume"
        const val ID_FLASHLIGHT = "sys:flashlight"
        const val ID_CONNECTIVITY = "sys:connectivity"
    }
}
