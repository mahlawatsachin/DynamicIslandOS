package com.islandos.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.islandos.app.DynamicIslandApp
import com.islandos.app.data.CalibrationStore
import com.islandos.app.data.IslandStateRepository
import com.islandos.app.model.ActivityType
import com.islandos.app.model.CalibrationSettings
import com.islandos.app.model.ExpandAccentMode
import com.islandos.app.model.IslandActivity
import com.islandos.app.model.IslandState
import com.islandos.app.model.PillTapAction
import com.islandos.app.service.IslandActionBridge
import com.islandos.app.service.IslandNotificationListener
import com.islandos.app.service.IslandOverlayService
import com.islandos.app.ui.components.DynamicIslandComposable
import com.islandos.app.ui.theme.DynamicIslandTheme
import com.islandos.app.ui.theme.IslandTokens
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private lateinit var calibrationStore: CalibrationStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
        )
        calibrationStore = CalibrationStore(applicationContext)

        setContent {
            DynamicIslandTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = IslandTokens.OledBlack,
                ) {
                    DashboardScreen(calibrationStore = calibrationStore)
                }
            }
        }
    }
}

private data class PermissionStatus(
    val overlayGranted: Boolean = false,
    val notificationAccessGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val bluetoothConnectGranted: Boolean = true,
)

@Composable
private fun DashboardScreen(calibrationStore: CalibrationStore) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val islandState by IslandStateRepository.state.collectAsStateWithLifecycle()
    val activeActivities by IslandStateRepository.activeActivities.collectAsStateWithLifecycle()
    val calibration by calibrationStore.settings.collectAsStateWithLifecycle(
        initialValue = CalibrationSettings.DEFAULT
    )
    val serviceRunning by IslandOverlayService.isRunning.collectAsStateWithLifecycle()
    val listenerConnected by IslandNotificationListener.isConnected.collectAsStateWithLifecycle()

    val clipboardManager = LocalClipboardManager.current
    var lastCrashLog by remember { mutableStateOf(DynamicIslandApp.readLastCrashLog(context)) }
    var permissions by remember { mutableStateOf(readPermissions(context)) }

    val postNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissions = readPermissions(context)
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissions = readPermissions(context)
    }

    // Re-check permissions every time the user returns from system Settings.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissions = readPermissions(context)
                lastCrashLog = DynamicIslandApp.readLastCrashLog(context)
                if (permissions.notificationAccessGranted && !listenerConnected) {
                    IslandNotificationListener.requestRebind(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(IslandTokens.OledBlack)
            .safeDrawingPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DashboardHeader(
                serviceRunning = serviceRunning,
                activeCount = activeActivities.size,
            )
        }

        // Surface any previous uncaught crash log for effortless on-device debugging.
        lastCrashLog?.let { logText ->
            item {
                FrostedCard(contentPadding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Last Crash Log",
                            color = IslandTokens.Red,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = logText.take(1_200),
                            color = IslandTokens.InkSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 12,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(logText))
                                    Toast.makeText(context, "Crash log copied", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = IslandTokens.Lagoon),
                            ) {
                                Text("Copy Log")
                            }
                            TextButton(
                                onClick = {
                                    DynamicIslandApp.clearLastCrashLog(context)
                                    lastCrashLog = null
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = IslandTokens.InkSecondary),
                            ) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }

        // Inline Live Preview (works even before overlay permission is granted)
        item {
            LivePreviewCard(
                state = islandState,
                calibration = calibration,
                onOpenActivity = { IslandActionBridge.onOpenSourceApp(context, it) },
            )
        }

        // Master Service Toggle
        item {
            ServiceToggleCard(
                serviceRunning = serviceRunning,
                overlayGranted = permissions.overlayGranted,
                onToggle = { enabled ->
                    if (enabled) {
                        if (!permissions.overlayGranted) {
                            openOverlaySettings(context)
                        } else {
                            scope.launch { calibrationStore.setEnabled(true) }
                            runCatching {
                                IslandOverlayService.start(context)
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    "Could not start overlay: ${err.message}",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    } else {
                        scope.launch { calibrationStore.setEnabled(false) }
                        runCatching { IslandOverlayService.stop(context) }
                    }
                },
            )
        }

        // Permission Checklist
        item {
            SectionTitle(title = "Permissions")
        }

        item {
            FrostedCard {
                PermissionRow(
                    icon = Icons.Rounded.Layers,
                    title = "Display Over Other Apps",
                    subtitle = "Draws the Dynamic Island over the camera cutout",
                    granted = permissions.overlayGranted,
                    onClick = { openOverlaySettings(context) },
                )
                CardDivider()
                PermissionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Notification Access",
                    subtitle = if (listenerConnected) "Listener connected & watching media" else "Reads calls, timers, deliveries & media",
                    granted = permissions.notificationAccessGranted,
                    onClick = { openNotificationListenerSettings(context) },
                )
                CardDivider()
                PermissionRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "Unrestricted Battery",
                    subtitle = "Hardens against OriginOS 6 background kills",
                    granted = permissions.batteryUnrestricted,
                    onClick = { openBatteryOptimizationSettings(context) },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !permissions.postNotificationsGranted
                ) {
                    CardDivider()
                    PermissionRow(
                        icon = Icons.Rounded.Security,
                        title = "Foreground Service Notification",
                        subtitle = "Required on Android 13+ for persistent status",
                        granted = false,
                        onClick = {
                            postNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    !permissions.bluetoothConnectGranted
                ) {
                    CardDivider()
                    PermissionRow(
                        icon = Icons.Rounded.Bluetooth,
                        title = "Bluetooth Device Names",
                        subtitle = "Optional: shows earbud names when connected",
                        granted = false,
                        onClick = {
                            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        },
                    )
                }
            }
        }

        // Android System Events Toggles
        item {
            SectionTitle(title = "Android System Events")
        }

        item {
            FrostedCard(contentPadding = 16.dp) {
                EventToggleRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    accent = IslandTokens.Green,
                    title = "Battery & Charging",
                    subtitle = "Plug-in, fast charge, full 100%, and low battery",
                    checked = calibration.eventBattery,
                    onCheckedChange = { enabled ->
                        scope.launch { calibrationStore.setEventBattery(enabled) }
                    },
                )
                EventDivider()
                EventToggleRow(
                    icon = Icons.Rounded.Bluetooth,
                    accent = IslandTokens.Sky,
                    title = "Bluetooth & Headphones",
                    subtitle = "Earbuds, speakers & wired headset connect",
                    checked = calibration.eventAudioDevices,
                    onCheckedChange = { enabled ->
                        scope.launch { calibrationStore.setEventAudioDevices(enabled) }
                    },
                )
                EventDivider()
                EventToggleRow(
                    icon = Icons.Rounded.NotificationsOff,
                    accent = IslandTokens.Red,
                    title = "Ringer Mode Pill",
                    subtitle = "Silent, Vibrate, and Ring switch feedback",
                    checked = calibration.eventRingerMode,
                    onCheckedChange = { enabled ->
                        scope.launch { calibrationStore.setEventRingerMode(enabled) }
                    },
                )
                EventDivider()
                EventToggleRow(
                    icon = Icons.Rounded.FlashlightOn,
                    accent = IslandTokens.Yellow,
                    title = "Flashlight Indicator",
                    subtitle = "Live torch pill with one-tap Off button",
                    checked = calibration.eventFlashlight,
                    onCheckedChange = { enabled ->
                        scope.launch { calibrationStore.setEventFlashlight(enabled) }
                    },
                )
                EventDivider()
                EventToggleRow(
                    icon = Icons.Rounded.AirplanemodeActive,
                    accent = IslandTokens.Orange,
                    title = "Airplane & Network",
                    subtitle = "Airplane mode, No Internet & Back Online",
                    checked = calibration.eventConnectivity,
                    onCheckedChange = { enabled ->
                        scope.launch { calibrationStore.setEventConnectivity(enabled) }
                    },
                )
                EventDivider()
                EventToggleRow(
                    icon = Icons.Rounded.Key,
                    accent = IslandTokens.Lagoon,
                    title = "OTP Quick-Copy Pill",
                    subtitle = "Detects verification codes with Copy button",
                    checked = calibration.eventOtp,
                    onCheckedChange = { enabled ->
                        scope.launch { calibrationStore.setEventOtp(enabled) }
                    },
                )
                EventDivider()
                EventToggleRow(
                    icon = Icons.Rounded.Navigation,
                    accent = IslandTokens.Blue,
                    title = "Turn-by-Turn Navigation",
                    subtitle = "Google Maps, Waze & Mappls arrows + ETA",
                    checked = calibration.eventNavigation,
                    onCheckedChange = { enabled ->
                        scope.launch { calibrationStore.setEventNavigation(enabled) }
                    },
                )
                EventDivider()
                EventToggleRow(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    accent = IslandTokens.Blue,
                    title = "Volume Level Pill",
                    subtitle = "Optional media volume bar inside the island",
                    checked = calibration.eventVolume,
                    onCheckedChange = { enabled ->
                        scope.launch { calibrationStore.setEventVolume(enabled) }
                    },
                )
            }
        }

        // Notification Expand Bar Customization
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle(title = "Expand Bar Customization")
                TextButton(
                    onClick = { scope.launch { calibrationStore.resetExpandBarStyle() } },
                    colors = ButtonDefaults.textButtonColors(contentColor = IslandTokens.Lagoon),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            FrostedCard(contentPadding = 16.dp) {
                CalibrationSlider(
                    label = "Expanded Width",
                    value = calibration.expandedWidthDp,
                    valueRange = 280f..390f,
                    unit = "dp",
                    onValueChange = { value -> scope.launch { calibrationStore.setExpandedWidthDp(value) } },
                )
                CalibrationSlider(
                    label = "Corner Radius",
                    value = calibration.expandedCornerRadiusDp,
                    valueRange = 16f..36f,
                    unit = "dp",
                    onValueChange = { value -> scope.launch { calibrationStore.setExpandedCornerRadiusDp(value) } },
                )
                CalibrationSlider(
                    label = "Height Adjustment",
                    value = calibration.expandedHeightOffsetDp,
                    valueRange = -16f..36f,
                    unit = "dp",
                    onValueChange = { value -> scope.launch { calibrationStore.setExpandedHeightOffsetDp(value) } },
                )
                CalibrationSlider(
                    label = "Background Opacity",
                    value = calibration.expandedBgOpacityPercent,
                    valueRange = 75f..100f,
                    unit = "%",
                    onValueChange = { value -> scope.launch { calibrationStore.setExpandedBgOpacityPercent(value) } },
                )
                CalibrationSlider(
                    label = "Border Glow Opacity",
                    value = calibration.borderOpacityPercent,
                    valueRange = 0f..40f,
                    unit = "%",
                    onValueChange = { value -> scope.launch { calibrationStore.setBorderOpacityPercent(value) } },
                )

                Spacer(modifier = Modifier.height(6.dp))
                OptionSelectorRow(
                    title = "Accent Style",
                    options = ExpandAccentMode.entries.map { it.name to it.label },
                    selectedKey = calibration.expandAccentMode.name,
                    onSelect = { key ->
                        ExpandAccentMode.entries.firstOrNull { it.name == key }?.let { mode ->
                            scope.launch { calibrationStore.setExpandAccentMode(mode) }
                        }
                    },
                )

                Spacer(modifier = Modifier.height(12.dp))
                OptionSelectorRow(
                    title = "Banner Auto-Dismiss",
                    options = listOf("3" to "3s", "6" to "6s", "10" to "10s", "15" to "15s"),
                    selectedKey = calibration.notificationAutoDismissSeconds.toString(),
                    onSelect = { key ->
                        key.toIntOrNull()?.let { sec ->
                            scope.launch { calibrationStore.setNotificationAutoDismissSeconds(sec) }
                        }
                    },
                )

                Spacer(modifier = Modifier.height(12.dp))
                OptionSelectorRow(
                    title = "Pill Tap Action",
                    options = PillTapAction.entries.map { it.name to it.label },
                    selectedKey = calibration.pillTapAction.name,
                    onSelect = { key ->
                        PillTapAction.entries.firstOrNull { it.name == key }?.let { action ->
                            scope.launch { calibrationStore.setPillTapAction(action) }
                        }
                    },
                )

                EventDivider()
                CompactSwitchRow(
                    title = "Auto-Expand Notifications",
                    subtitle = "Open message & alert cards automatically",
                    checked = calibration.autoExpandNotifications,
                    onCheckedChange = { enabled ->
                        scope.launch { calibrationStore.setAutoExpandNotifications(enabled) }
                    },
                )
                EventDivider()
                CompactSwitchRow(
                    title = "Swipe Up to Collapse",
                    subtitle = "Drag expanded card upward to dismiss",
                    checked = calibration.swipeUpToCollapse,
                    onCheckedChange = { enabled ->
                        scope.launch { calibrationStore.setSwipeUpToCollapse(enabled) }
                    },
                )
                EventDivider()
                CompactSwitchRow(
                    title = "Show Secondary Split Chip",
                    subtitle = "Top-right badge to switch active tasks",
                    checked = calibration.showSecondaryChip,
                    onCheckedChange = { show ->
                        scope.launch { calibrationStore.setShowSecondaryChip(show) }
                    },
                )
            }
        }

        // Live Cutout Calibration Sliders
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle(title = "Cutout Calibration")
                TextButton(
                    onClick = { scope.launch { calibrationStore.resetCalibration() } },
                    colors = ButtonDefaults.textButtonColors(contentColor = IslandTokens.Lagoon),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            FrostedCard(contentPadding = 16.dp) {
                CalibrationSlider(
                    label = "X Offset",
                    value = calibration.offsetX,
                    valueRange = -120f..120f,
                    unit = "dp",
                    onValueChange = { value -> scope.launch { calibrationStore.setOffsetX(value) } },
                )
                CalibrationSlider(
                    label = "Y Offset",
                    value = calibration.offsetY,
                    valueRange = 0f..80f,
                    unit = "dp",
                    onValueChange = { value -> scope.launch { calibrationStore.setOffsetY(value) } },
                )
                CalibrationSlider(
                    label = "Width",
                    value = calibration.pillWidthDp,
                    valueRange = 64f..220f,
                    unit = "dp",
                    onValueChange = { value -> scope.launch { calibrationStore.setPillWidthDp(value) } },
                )
                CalibrationSlider(
                    label = "Height",
                    value = calibration.pillHeightDp,
                    valueRange = 24f..52f,
                    unit = "dp",
                    onValueChange = { value -> scope.launch { calibrationStore.setPillHeightDp(value) } },
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Idle Cutout Pill",
                            color = IslandTokens.InkPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Hide completely when no activity is running",
                            color = IslandTokens.InkSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    Switch(
                        checked = calibration.showIdleCutout,
                        onCheckedChange = { show ->
                            scope.launch { calibrationStore.setShowIdleCutout(show) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = IslandTokens.Lagoon,
                            uncheckedTrackColor = IslandTokens.SurfaceElevated,
                        ),
                    )
                }
            }
        }

        // Mock Test Triggers
        item {
            SectionTitle(title = "Mock Test Triggers")
        }

        item {
            FrostedCard(contentPadding = 12.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TestTriggerButton(
                            label = "MEDIA",
                            icon = Icons.Rounded.MusicNote,
                            accent = IslandTokens.Pink,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockMedia() },
                        )
                        TestTriggerButton(
                            label = "TIMER",
                            icon = Icons.Rounded.Timer,
                            accent = IslandTokens.Orange,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockTimer() },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TestTriggerButton(
                            label = "CALL",
                            icon = Icons.Rounded.Call,
                            accent = IslandTokens.CallGreen,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockCall() },
                        )
                        TestTriggerButton(
                            label = "SPLIT",
                            icon = Icons.Rounded.Splitscreen,
                            accent = IslandTokens.Purple,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockSplit() },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TestTriggerButton(
                            label = "DELIVERY",
                            icon = Icons.Rounded.LocalShipping,
                            accent = IslandTokens.Lagoon,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockDelivery() },
                        )
                        TestTriggerButton(
                            label = "REC",
                            icon = Icons.Rounded.Mic,
                            accent = IslandTokens.Red,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockRecording() },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TestTriggerButton(
                            label = "CHARGE",
                            icon = Icons.Rounded.BatteryChargingFull,
                            accent = IslandTokens.Green,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockBattery() },
                        )
                        TestTriggerButton(
                            label = "BT AUDIO",
                            icon = Icons.Rounded.Bluetooth,
                            accent = IslandTokens.Sky,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockBluetooth() },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TestTriggerButton(
                            label = "SILENT",
                            icon = Icons.Rounded.NotificationsOff,
                            accent = IslandTokens.Red,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockRinger() },
                        )
                        TestTriggerButton(
                            label = "TORCH",
                            icon = Icons.Rounded.FlashlightOn,
                            accent = IslandTokens.Yellow,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockFlashlight() },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TestTriggerButton(
                            label = "OTP",
                            icon = Icons.Rounded.Key,
                            accent = IslandTokens.Lagoon,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockOtp() },
                        )
                        TestTriggerButton(
                            label = "AIRPLANE",
                            icon = Icons.Rounded.AirplanemodeActive,
                            accent = IslandTokens.Orange,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockAirplane() },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TestTriggerButton(
                            label = "NAV",
                            icon = Icons.Rounded.Navigation,
                            accent = IslandTokens.Blue,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockNavigation() },
                        )
                        TestTriggerButton(
                            label = "ALERT",
                            icon = Icons.Rounded.Notifications,
                            accent = IslandTokens.Sky,
                            modifier = Modifier.weight(1f),
                            onClick = { pushMockAlert(calibration) },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TestTriggerButton(
                            label = "EXPAND / COLLAPSE",
                            icon = Icons.Rounded.OpenInFull,
                            accent = IslandTokens.Sky,
                            modifier = Modifier.weight(1.3f),
                            onClick = { IslandStateRepository.toggleExpand() },
                        )
                        TestTriggerButton(
                            label = "CLEAR",
                            icon = Icons.Rounded.ClearAll,
                            accent = IslandTokens.InkSecondary,
                            modifier = Modifier.weight(0.7f),
                            onClick = { IslandStateRepository.clearAll() },
                        )
                    }
                }
            }
        }

        // Vivo OriginOS 6 Persistence Note
        item {
            FrostedCard(contentPadding = 14.dp) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = IslandTokens.Orange,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Vivo OriginOS 6 Persistence Tip",
                            color = IslandTokens.InkPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Enable Autostart, allow High background power usage in App Info, and lock DynamicIslandOS in Recents so OriginOS never kills the overlay service.",
                            color = IslandTokens.InkSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun DashboardHeader(serviceRunning: Boolean, activeCount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "DynamicIslandOS",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "islandcn engine · $activeCount active",
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(
                    if (serviceRunning) IslandTokens.Green.copy(alpha = 0.16f)
                    else IslandTokens.SurfaceElevated
                )
                .border(
                    1.dp,
                    if (serviceRunning) IslandTokens.Green.copy(alpha = 0.40f)
                    else IslandTokens.FrostedBorder,
                    CircleShape,
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (serviceRunning) IslandTokens.Green else IslandTokens.InkTertiary),
            )
            Text(
                text = if (serviceRunning) "Live" else "Stopped",
                color = if (serviceRunning) IslandTokens.Green else IslandTokens.InkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun LivePreviewCard(
    state: IslandState,
    calibration: CalibrationSettings,
    onOpenActivity: (IslandActivity) -> Unit,
) {
    val stateLabel = when (state) {
        is IslandState.Idle -> "Idle"
        is IslandState.Compact -> "Compact · ${state.activity.type.name}"
        is IslandState.Split -> "Split · ${state.primary.type.name} + ${state.secondary.type.name}"
        is IslandState.Expanded -> "Expanded · ${state.activity.type.name}"
    }

    FrostedCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "LIVE PREVIEW",
                color = IslandTokens.InkTertiary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            Text(
                text = stateLabel,
                color = IslandTokens.Lagoon,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        val previewContext = LocalContext.current
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(
                    if (state is IslandState.Expanded) {
                        (168 + maxOf(0, calibration.expandedHeightOffsetDp)).dp
                    } else {
                        64.dp
                    }
                )
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF16161B)),
            contentAlignment = Alignment.Center,
        ) {
            DynamicIslandComposable(
                state = state,
                calibration = calibration,
                onTap = { IslandStateRepository.toggleExpand() },
                onLongPress = { IslandStateRepository.expand() },
                onSwipeUp = { IslandStateRepository.collapse() },
                onSecondaryTap = { IslandStateRepository.promoteSecondary() },
                onPlayPause = { IslandActionBridge.onPlayPause(it) },
                onSkipNext = { IslandActionBridge.onSkipNext(it) },
                onSkipPrev = { IslandActionBridge.onSkipPrev(it) },
                onAnswerCall = { IslandActionBridge.onAnswerCall(it) },
                onDeclineCall = { IslandActionBridge.onDeclineCall(it) },
                onDismiss = { IslandActionBridge.onDismiss(it) },
                onOpenActivity = onOpenActivity,
                onCopyOtp = { IslandActionBridge.onCopyOtp(previewContext, it) },
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Tap to toggle expand · Long-press to expand · Swipe up to collapse",
            color = IslandTokens.InkTertiary,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun ServiceToggleCard(
    serviceRunning: Boolean,
    overlayGranted: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    FrostedCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "System-Wide Overlay",
                    color = IslandTokens.InkPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (!overlayGranted) {
                        "Grant Display Over Other Apps to activate"
                    } else if (serviceRunning) {
                        "Foreground service running above status bar"
                    } else {
                        "Ready to launch overlay service"
                    },
                    color = IslandTokens.InkSecondary,
                    fontSize = 13.sp,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = serviceRunning,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = IslandTokens.Green,
                    uncheckedTrackColor = IslandTokens.SurfaceElevated,
                ),
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        color = IslandTokens.InkPrimary,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun FrostedCard(
    contentPadding: androidx.compose.ui.unit.Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(IslandTokens.SurfaceCard)
            .border(1.dp, IslandTokens.FrostedBorder, RoundedCornerShape(20.dp))
            .padding(contentPadding),
    ) {
        content()
    }
}

@Composable
private fun CardDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 1.dp,
        color = IslandTokens.FrostedBorder,
    )
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    if (granted) IslandTokens.Green.copy(alpha = 0.16f)
                    else IslandTokens.SurfaceElevated
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) IslandTokens.Green else IslandTokens.InkSecondary,
                modifier = Modifier.size(20.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = IslandTokens.InkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = IslandTokens.InkSecondary,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (granted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Granted",
                tint = IslandTokens.Green,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(IslandTokens.Lagoon.copy(alpha = 0.18f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Grant",
                    color = IslandTokens.Lagoon,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun CalibrationSlider(
    label: String,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    unit: String,
    onValueChange: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                color = IslandTokens.InkPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "$value $unit",
                color = IslandTokens.Lagoon,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = IslandTokens.Lagoon,
                activeTrackColor = IslandTokens.Lagoon,
                inactiveTrackColor = IslandTokens.Track,
            ),
        )
    }
}

@Composable
private fun TestTriggerButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = IslandTokens.InkPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// --- Mock Activity Generators ---

private fun pushMockMedia() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:media",
            type = ActivityType.MEDIA,
            title = "Midnight City",
            subtitle = "M83 · Hurry Up, We're Dreaming",
            progress = 0.42f,
            positionMs = 102_000L,
            durationMs = 243_000L,
            isPlaying = true,
            packageName = "com.spotify.music",
        )
    )
}

private fun pushMockTimer() {
    val now = System.currentTimeMillis()
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:timer",
            type = ActivityType.TIMER,
            title = "Espresso Timer",
            subtitle = "Counting down",
            startedAtMs = now,
            chronometerEndTime = now + 185_000L,
            isCountDown = true,
            packageName = "com.google.android.deskclock",
        )
    )
}

private fun pushMockCall() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:call",
            type = ActivityType.CALL,
            title = "Aarav Sharma",
            subtitle = "Mobile · Incoming",
            isIncomingCall = true,
            packageName = "com.google.android.dialer",
        ),
        autoExpand = true,
    )
}

private fun pushMockDelivery() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:delivery",
            type = ActivityType.DELIVERY,
            title = "Order arriving in 6 min",
            subtitle = "6 min",
            progress = 0.72f,
            packageName = "in.swiggy.android",
        )
    )
}

private fun pushMockRecording() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:recording",
            type = ActivityType.RECORDING,
            title = "Voice Memo",
            subtitle = "Recording",
            startedAtMs = System.currentTimeMillis(),
            packageName = "com.islandos.app",
        )
    )
}

@Composable
private fun EventToggleRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = IslandTokens.InkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = IslandTokens.InkSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = accent,
                uncheckedTrackColor = IslandTokens.SurfaceElevated,
            ),
        )
    }
}

@Composable
private fun EventDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 6.dp),
        thickness = 1.dp,
        color = IslandTokens.FrostedBorder,
    )
}

private fun pushMockSplit() {
    IslandStateRepository.clearAll()
    pushMockMedia()
    pushMockTimer()
}

private fun pushMockBattery() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:battery",
            type = ActivityType.BATTERY,
            title = "84%",
            subtitle = "Fast / AC charging",
            progress = 0.84f,
            statusTag = "charging",
            autoDismissMs = 5_000L,
        )
    )
}

private fun pushMockBluetooth() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:bt",
            type = ActivityType.AUDIO_DEVICE,
            title = "OnePlus Buds",
            subtitle = "Connected",
            statusTag = "connected",
            autoDismissMs = 4_500L,
        )
    )
}

private fun pushMockRinger() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:ringer",
            type = ActivityType.RINGER,
            title = "Silent",
            subtitle = "All sounds muted",
            statusTag = "silent",
            autoDismissMs = 3_200L,
        )
    )
}

private fun pushMockFlashlight() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:torch",
            type = ActivityType.FLASHLIGHT,
            title = "Flashlight On",
            subtitle = "Tap Off to turn off",
            statusTag = "on",
        )
    )
}

private fun pushMockOtp() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:otp",
            type = ActivityType.OTP,
            title = "482910",
            subtitle = "Bank verification code",
            otpCode = "482910",
            autoDismissMs = 15_000L,
        ),
        autoExpand = true,
    )
}

private fun pushMockAirplane() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:airplane",
            type = ActivityType.CONNECTIVITY,
            title = "Airplane On",
            subtitle = "Radios disabled",
            statusTag = "airplane_on",
            autoDismissMs = 3_500L,
        )
    )
}

private fun pushMockNavigation() {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:nav",
            type = ActivityType.NAVIGATION,
            title = "Turn right in 250 m",
            subtitle = "MG Road · Keep middle lane",
            statusTag = "turn_right",
            navDistance = "250 m",
            navEta = "12 min · 4.2 km",
            packageName = "com.google.android.apps.maps",
        )
    )
}

private fun pushMockAlert(calibration: CalibrationSettings) {
    IslandStateRepository.pushActivity(
        IslandActivity(
            id = "mock:alert",
            type = ActivityType.ALERT,
            title = "Rohan",
            subtitle = "Reaching metro gate in 5 mins!",
            packageName = "com.whatsapp",
            autoDismissMs = calibration.notificationAutoDismissSeconds.coerceIn(3, 15) * 1_000L,
        ),
        autoExpand = calibration.autoExpandNotifications,
    )
}

@Composable
private fun OptionSelectorRow(
    title: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            color = IslandTokens.InkPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (key, label) ->
                val selected = key == selectedKey
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (selected) IslandTokens.Lagoon.copy(alpha = 0.20f)
                            else IslandTokens.SurfaceElevated
                        )
                        .border(
                            1.dp,
                            if (selected) IslandTokens.Lagoon.copy(alpha = 0.65f)
                            else IslandTokens.FrostedBorder,
                            RoundedCornerShape(10.dp),
                        )
                        .clickable { onSelect(key) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (selected) IslandTokens.Lagoon else IslandTokens.InkSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = IslandTokens.InkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                color = IslandTokens.InkSecondary,
                fontSize = 12.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = IslandTokens.Lagoon,
                uncheckedTrackColor = IslandTokens.SurfaceElevated,
            ),
        )
    }
}

// --- Permission Checks & System Intents ---

private fun readPermissions(context: Context): PermissionStatus {
    val overlay = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
    val notifListener = runCatching { isNotificationListenerEnabled(context) }.getOrDefault(false)
    val battery = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
    }.getOrDefault(false)
    val postNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    } else {
        true
    }
    val btConnect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    } else {
        true
    }
    return PermissionStatus(
        overlayGranted = overlay,
        notificationAccessGranted = notifListener,
        batteryUnrestricted = battery,
        postNotificationsGranted = postNotif,
        bluetoothConnectGranted = btConnect,
    )
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners",
    ).orEmpty()
    val component = ComponentName(context, IslandNotificationListener::class.java).flattenToString()
    return enabled.contains(component, ignoreCase = true)
}

private fun openOverlaySettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun openNotificationListenerSettings(context: Context) {
    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@SuppressLint("BatteryLife")
private fun openBatteryOptimizationSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure {
            val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(fallback) }
        }
}
